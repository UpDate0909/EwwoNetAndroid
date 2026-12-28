package com.ewwo.ewwonet

import android.Manifest
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.ewwo.ewwonet.core.CoreBridge
import com.ewwo.ewwonet.databinding.ActivityMainBinding
import com.ewwo.ewwonet.service.EwwoVpnService
import com.ewwo.ewwonet.ui.EwwoStatusState
import com.ewwo.ewwonet.ui.PillTone
import com.ewwo.ewwonet.ui.StatusFormatter
import com.ewwo.ewwonet.update.ApkUpdateController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var browserDegradedTicks = 0
    private var aiDegradedTicks = 0
    private var lastStatusState: EwwoStatusState? = null
    private var dismissedUpdateVersion: String = ""
    private var pendingApkInstallAfterPermission = false
    private var autoStartAttempted = false
    private var pendingRequestVpn = false

    private val vpnPrepareLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            startVpnServiceNow()
        } else {
            toast("Разрешение на VPN не выдано")
        }
    }

    private val installPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { _ ->
        if (!pendingApkInstallAfterPermission) return@registerForActivityResult
        pendingApkInstallAfterPermission = false
        if (!ApkUpdateController.needsUnknownSourcesPermission(this)) {
            installDownloadedUpdate()
        } else {
            toast("Разрешение на установку APK не выдано")
        }
    }

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    private val vpnStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val err = intent?.getStringExtra(EwwoVpnService.EXTRA_ERROR)
            if (!err.isNullOrBlank()) {
                toast(err)
            }
            refreshStatusOnce()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.tvVersionBadge.text = "v${BuildConfig.VERSION_NAME}"

        setupActions()
        maybeRequestNotifications()

        if (intent?.getBooleanExtra(EXTRA_REQUEST_VPN, false) == true) {
            pendingRequestVpn = true
        }

        CoreBridge.ensureInitializedAsync(this) { err ->
            if (err != null) {
                runOnUiThread {
                    pendingRequestVpn = false
                    toast("Ошибка ядра: ${err.message}")
                }
            } else {
                refreshStatusOnce()
                runOnUiThread {
                    if (pendingRequestVpn) {
                        pendingRequestVpn = false
                        autoStartAttempted = true
                        onPowerClicked()
                    } else {
                        maybeAutoEnableVpnOnLaunch()
                    }
                }
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    refreshStatusSuspended()
                    delay(1000L)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(
            this,
            vpnStateReceiver,
            IntentFilter(EwwoVpnService.ACTION_VPN_STATE),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onStop() {
        super.onStop()
        try {
            unregisterReceiver(vpnStateReceiver)
        } catch (_: Exception) {
        }
    }

    private fun setupActions() {
        binding.btnPower.setOnClickListener { onPowerClicked() }
        binding.btnRescan.setOnClickListener { triggerScan() }
        binding.btnAbout.setOnClickListener { openUrl(getString(R.string.site_url)) }
        binding.btnShareApp.setOnClickListener { shareApkInstaller() }
        binding.btnDonate.setOnClickListener { openUrl(getString(R.string.donate_url)) }
        binding.tvFooterSite.setOnClickListener { openUrl(getString(R.string.site_url)) }
        binding.btnHomeInstallUpdate.setOnClickListener { onHomeUpdateButtonClicked() }
        binding.btnHomeDismissUpdate.setOnClickListener {
            val ver = lastStatusState?.updateVersion.orEmpty()
            if (ver.isNotBlank()) {
                dismissedUpdateVersion = ver
            }
            binding.cardHomeUpdate.visibility = View.GONE
        }
    }

    private fun maybeRequestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun maybeAutoEnableVpnOnLaunch() {
        if (autoStartAttempted || isFinishing || isDestroyed) return
        autoStartAttempted = true
        if (CoreBridge.isVpnRunning()) return
        val prefs = getSharedPreferences(PackageBootReceiver.PREFS_NAME, MODE_PRIVATE)
        if (prefs.getBoolean(PackageBootReceiver.KEY_USER_MANUALLY_STOPPED, false)) return
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            vpnPrepareLauncher.launch(prepareIntent)
        } else {
            startVpnServiceNow()
        }
    }

    private fun onPowerClicked() {
        if (CoreBridge.isVpnRunning()) {
            getSharedPreferences(PackageBootReceiver.PREFS_NAME, MODE_PRIVATE)
                .edit()
                .putBoolean(PackageBootReceiver.KEY_USER_MANUALLY_STOPPED, true)
                .apply()
            EwwoVpnService.stop(this)
            toast("Отключение защиты...")
            return
        }
        getSharedPreferences(PackageBootReceiver.PREFS_NAME, MODE_PRIVATE)
            .edit()
            .putBoolean(PackageBootReceiver.KEY_USER_MANUALLY_STOPPED, false)
            .apply()
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            vpnPrepareLauncher.launch(prepareIntent)
        } else {
            startVpnServiceNow()
        }
    }

    private fun startVpnServiceNow() {
        EwwoVpnService.start(this)
        toast("Запуск защиты EwwoNet...")
    }

    private fun refreshStatusOnce() {
        lifecycleScope.launch {
            refreshStatusSuspended()
        }
    }

    private suspend fun refreshStatusSuspended() {
        val (statusJson, vpnOn) = withContext(Dispatchers.IO) {
            val raw = CoreBridge.getStatusJson()
            val running = CoreBridge.isVpnRunning()
            raw to running
        }
        if (statusJson.isNullOrBlank()) {
            renderPowerButton(vpnOn)
            return
        }
        val parsed = runCatching { StatusFormatter.parseStatus(statusJson) }.getOrNull() ?: return
        lastStatusState = parsed
        renderStatus(parsed, vpnOn)
    }

    private fun renderPowerButton(vpnOn: Boolean) {
        if (vpnOn) {
            binding.btnPower.text = getString(R.string.btn_disconnect)
            binding.btnPower.setBackgroundColor(getColor(R.color.ewwo_red))
            binding.btnPower.setTextColor(getColor(R.color.ewwo_text_primary))
        } else {
            binding.btnPower.text = getString(R.string.btn_connect)
            binding.btnPower.setBackgroundColor(getColor(R.color.ewwo_primary))
            binding.btnPower.setTextColor(getColor(R.color.ewwo_bg))
        }
    }

    private fun renderStatus(st: EwwoStatusState, vpnOn: Boolean) {
        renderPowerButton(vpnOn)

        binding.pillBrowser.text = "Браузер: ${st.browserNodesCount}"
        binding.pillAI.text = "ИИ: ${st.aiNodesCount}"
        binding.pillYouTube.text = StatusFormatter.formatYouTubePill(st)

        val browserTone = applyHysteresisTone(
            StatusFormatter.classifyReadinessTone(st, st.readyBrowser, vpnOn),
            isBrowser = true
        )
        val aiTone = applyHysteresisTone(
            StatusFormatter.classifyReadinessTone(st, st.readyAI, vpnOn),
            isBrowser = false
        )
        val ytTone = when {
            !vpnOn -> PillTone.NEUTRAL
            st.youtube4kCapable || st.youtubeMediaRoute == "overseas_fast" || st.youtubeDesync -> PillTone.HEALTHY
            else -> PillTone.TRANSIENT
        }

        stylePill(binding.pillBrowser, browserTone)
        stylePill(binding.pillAI, aiTone)
        stylePill(binding.pillYouTube, ytTone)

        renderUpdateUi(st)
    }

    private fun renderUpdateUi(st: EwwoStatusState) {
        val showBanner = StatusFormatter.shouldShowHomeUpdateBanner(
            st,
            BuildConfig.VERSION_NAME,
            dismissedUpdateVersion
        )
        if (showBanner) {
            binding.cardHomeUpdate.visibility = View.VISIBLE
            binding.tvHomeUpdateTitle.text = StatusFormatter.formatUpdateBannerTitle(st)
            binding.tvHomeUpdateSubtitle.text = StatusFormatter.formatUpdateBannerSubtitle(st)
            val isDownloading = st.updateDownloading && !st.updateReady
            binding.progressHomeUpdate.visibility = if (isDownloading) View.VISIBLE else View.GONE
            binding.btnHomeInstallUpdate.isEnabled = st.updateReady || st.updateError.isNotBlank()
            binding.btnHomeInstallUpdate.text = when {
                st.updateReady -> "Установить v${st.updateVersion}"
                isDownloading -> "Загрузка..."
                else -> "Повторить v${st.updateVersion}"
            }
        } else {
            binding.cardHomeUpdate.visibility = View.GONE
        }
    }

    private fun applyHysteresisTone(rawTone: PillTone, isBrowser: Boolean): PillTone {
        if (rawTone == PillTone.DEGRADED) {
            val count = if (isBrowser) ++browserDegradedTicks else ++aiDegradedTicks
            if (count < 4) return PillTone.TRANSIENT
        } else {
            if (isBrowser) browserDegradedTicks = 0 else aiDegradedTicks = 0
        }
        return rawTone
    }

    private fun stylePill(view: TextView, tone: PillTone) {
        when (tone) {
            PillTone.HEALTHY -> {
                view.setTextColor(getColor(R.color.ewwo_primary))
                view.setBackgroundColor(getColor(R.color.ewwo_primary_dim))
            }
            PillTone.TRANSIENT -> {
                view.setTextColor(getColor(R.color.ewwo_amber))
                view.setBackgroundColor(getColor(R.color.ewwo_amber_bg))
            }
            PillTone.DEGRADED -> {
                view.setTextColor(getColor(R.color.ewwo_red))
                view.setBackgroundColor(getColor(R.color.ewwo_red_bg))
            }
            PillTone.NEUTRAL -> {
                view.setTextColor(getColor(R.color.ewwo_text_secondary))
                view.setBackgroundColor(getColor(R.color.ewwo_surface_elevated))
            }
        }
    }

    private fun triggerScan() {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { CoreBridge.triggerScan() }
            }
            if (result.isSuccess) {
                toast("Обновление пула узлов запущено")
                refreshStatusSuspended()
            } else {
                toast("Ошибка сканирования: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    private fun onHomeUpdateButtonClicked() {
        val st = lastStatusState
        if (st != null && st.updateReady && StatusFormatter.isUpdateNewer(st.updateVersion, BuildConfig.VERSION_NAME)) {
            installDownloadedUpdate()
        } else {
            triggerCoreUpdateCheck()
        }
    }

    private fun triggerCoreUpdateCheck() {
        dismissedUpdateVersion = ""
        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching { CoreBridge.triggerUpdateCheck(async = true) }
            }
            res.onSuccess {
                refreshStatusSuspended()
            }.onFailure { err ->
                toast("Ошибка обновления: ${err.message}")
            }
        }
    }

    private fun installDownloadedUpdate() {
        lifecycleScope.launch {
            val pathRes = withContext(Dispatchers.IO) {
                runCatching { CoreBridge.verifiedUpdateFilePath() }
            }
            pathRes.onSuccess { apkPath ->
                ApkUpdateController.launchVerifiedApkInstall(
                    activity = this@MainActivity,
                    apkPath = apkPath,
                    permissionLauncher = installPermissionLauncher,
                    onPendingPermission = { pendingApkInstallAfterPermission = true },
                    onError = { msg -> toast(msg) }
                )
            }.onFailure { err ->
                toast("Пакет обновления ещё не готов: ${err.message}")
                refreshStatusSuspended()
            }
        }
    }

    private fun shareApkInstaller() {
        binding.btnShareApp.isEnabled = false
        lifecycleScope.launch {
            try {
                val apkRes = withContext(Dispatchers.IO) {
                    runCatching { resolveShareableApkFile() }
                }
                apkRes.onSuccess { apkFile ->
                    val uri = FileProvider.getUriForFile(
                        this@MainActivity,
                        "${packageName}.fileprovider",
                        apkFile
                    )
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/vnd.android.package-archive"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "EwwoNet v${BuildConfig.VERSION_NAME} для Android")
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "EwwoNet v${BuildConfig.VERSION_NAME} — установщик для Android (.apk). Официальный сайт: ${getString(R.string.site_url)}"
                        )
                        clipData = ClipData.newUri(contentResolver, "EwwoNet APK", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(sendIntent, getString(R.string.btn_share_app)))
                }.onFailure { err ->
                    toast("Не удалось подготовить установщик: ${err.message ?: "файл недоступен"}")
                }
            } finally {
                binding.btnShareApp.isEnabled = true
            }
        }
    }

    private fun resolveShareableApkFile(): File {
        val verifiedPath = runCatching { CoreBridge.verifiedUpdateFilePath() }.getOrNull().orEmpty()
        if (verifiedPath.isNotBlank()) {
            val verifiedFile = File(verifiedPath)
            if (isValidApkFile(verifiedFile) && verifiedFile.name.contains(BuildConfig.VERSION_NAME)) {
                return verifiedFile
            }
        }

        val sourcePath = applicationInfo.publicSourceDir?.takeIf { it.isNotBlank() }
            ?: applicationInfo.sourceDir
            ?: throw IllegalStateException("APK источника не найден")
        val sourceFile = File(sourcePath)
        if (!isValidApkFile(sourceFile)) {
            throw IllegalStateException("Базовый APK повреждён")
        }

        val shareDir = File(cacheDir, "shared_apk").apply { mkdirs() }
        val target = File(shareDir, "EwwoNet_v${BuildConfig.VERSION_NAME}.apk")
        if (target.exists() && target.length() == sourceFile.length() && isValidApkFile(target)) {
            return target
        }

        val tmp = File(shareDir, "EwwoNet_v${BuildConfig.VERSION_NAME}.apk.tmp")
        FileInputStream(sourceFile).use { input ->
            FileOutputStream(tmp).use { output ->
                input.copyTo(output)
            }
        }
        if (target.exists()) {
            target.delete()
        }
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        if (!isValidApkFile(target)) {
            throw IllegalStateException("Ошибка проверки копии APK")
        }
        return target
    }

    private fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() < 100_000L) {
            return false
        }
        val hdr = ByteArray(4)
        FileInputStream(file).use { input ->
            if (input.read(hdr) != 4) return false
        }
        return hdr[0] == 0x50.toByte() && hdr[1] == 0x4B.toByte() && hdr[2] == 0x03.toByte() && hdr[3] == 0x04.toByte()
    }

    private fun openUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }.onFailure {
            toast("Не удалось открыть ссылку")
        }
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val EXTRA_REQUEST_VPN = "request_vpn"
    }
}
