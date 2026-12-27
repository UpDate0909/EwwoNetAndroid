package com.ewwo.ewwonet.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import com.ewwo.ewwonet.BuildConfig
import java.io.File

/**
 * Launches Android system installation for locally SHA-256-verified APK packages stored inside
 * app-private `filesDir/updates/` using scoped FileProvider grants.
 */
object ApkUpdateController {

    private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

    fun needsUnknownSourcesPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()

    fun buildUnknownSourcesIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        )

    fun buildInstallApkIntent(context: Context, apkPath: String): Intent {
        val file = File(apkPath)
        require(file.isFile && file.length() > 0L) {
            "Проверенный файл обновления APK не найден"
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun launchVerifiedApkInstall(
        activity: ComponentActivity,
        apkPath: String,
        permissionLauncher: ActivityResultLauncher<Intent>,
        onPendingPermission: () -> Unit,
        onError: (String) -> Unit
    ) {
        val file = File(apkPath)
        if (!file.isFile || file.length() <= 0L) {
            onError("Проверенный файл APK отсутствует. Запустите проверку обновления заново.")
            return
        }

        if (needsUnknownSourcesPermission(activity)) {
            onPendingPermission()
            AlertDialog.Builder(activity)
                .setTitle("Разрешение на установку обновлений")
                .setMessage(
                    "Чтобы EwwoNet мог устанавливать проверенные обновления напрямую, разрешите установку из этого источника в настройках Android."
                )
                .setPositiveButton("Открыть настройки") { _, _ ->
                    runCatching {
                        permissionLauncher.launch(buildUnknownSourcesIntent(activity))
                    }.onFailure { err ->
                        onError("Не удалось открыть настройки установки: ${err.message}")
                    }
                }
                .setNegativeButton("Позже", null)
                .show()
            return
        }

        runCatching {
            val intent = buildInstallApkIntent(activity, apkPath)
            activity.startActivity(intent)
        }.onFailure { err ->
            onError("Не удалось запустить установщик Android: ${err.message}")
        }
    }
}
