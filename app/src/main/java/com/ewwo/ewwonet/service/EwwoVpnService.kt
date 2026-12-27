package com.ewwo.ewwonet.service

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.ewwo.ewwonet.MainActivity
import com.ewwo.ewwonet.R
import com.ewwo.ewwonet.VpnTileService
import com.ewwo.ewwonet.core.CoreBridge
import mobilecore.SocketProtector
import java.util.concurrent.Executors

class EwwoVpnService : VpnService() {

    private val worker = Executors.newSingleThreadExecutor()

    @Volatile
    private var transitionBusy = false

    @Volatile
    private var cancelRequested = false

    @Volatile
    private var scanWakeLock: PowerManager.WakeLock? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                cancelRequested = true
                stopVpnAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                cancelRequested = false
                promoteForeground("Подключение защиты EwwoNet...")
                worker.execute { startVpnSession() }
                return START_STICKY
            }
            else -> return START_NOT_STICKY
        }
    }

    private fun promoteForeground(text: String) {
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openIntent = Intent(this, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(this, 1, openIntent, pendingFlags)

        val stopIntent = Intent(this, EwwoVpnService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(this, 2, stopIntent, pendingFlags)

        val notif: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_vpn)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.btn_disconnect), stopPending)
            .build()

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notif, fgsType)
    }

    private fun startVpnSession() {
        if (transitionBusy) return
        if (cancelRequested) {
            stopVpnAndSelfInternal()
            return
        }
        transitionBusy = true
        try {
            if (CoreBridge.isVpnRunning()) {
                promoteForeground("Защита EwwoNet активна")
                notifyUiAndTile()
                return
            }

            CoreBridge.ensureInitialized(this)
            if (cancelRequested) {
                stopVpnAndSelfInternal()
                return
            }

            val builder = Builder()
                .setSession("EwwoNet")
                .setMtu(DEFAULT_MTU)
                .addAddress("198.18.0.2", 24)
                .addRoute("0.0.0.0", 0)
                .addDnsServer("198.18.0.1")
                // Trap IPv6 inside TUN so dual-stack LTE/Wi-Fi cannot leak outside VPN while Netstack drops IPv6 cleanly.
                .addAddress("fdfe:ed10:9090::2", 64)
                .addRoute("::", 0)

            try {
                builder.addDisallowedApplication(packageName)
            } catch (_: Exception) {
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setMetered(false)
            }

            val pfd = builder.establish()
            if (pfd == null) {
                broadcastError("Не выдано разрешение VPN или туннель занят")
                stopVpnAndSelfInternal()
                return
            }
            if (cancelRequested) {
                try {
                    pfd.close()
                } catch (_: Exception) {
                }
                stopVpnAndSelfInternal()
                return
            }

            val detachedFd = pfd.detachFd()
            val protector = SocketProtector { fd -> protect(fd) }
            acquireBoundedWarmupWakeLock()
            try {
                CoreBridge.startVpnWithFd(this, detachedFd, DEFAULT_MTU, protector)
            } catch (t: Throwable) {
                releaseWarmupWakeLock()
                try {
                    ParcelFileDescriptor.adoptFd(detachedFd).close()
                } catch (_: Exception) {
                }
                broadcastError("Ошибка запуска ядра VPN: ${t.message ?: "неизвестно"}")
                stopVpnAndSelfInternal()
                return
            }
            if (cancelRequested) {
                stopVpnAndSelfInternal()
                return
            }

            promoteForeground("Защита EwwoNet активна")
            notifyUiAndTile()
        } catch (t: Throwable) {
            broadcastError("Сбой VPN: ${t.message ?: "неизвестно"}")
            stopVpnAndSelfInternal()
        } finally {
            transitionBusy = false
        }
    }

    private fun stopVpnAndSelf() {
        worker.execute {
            stopVpnAndSelfInternal()
        }
    }

    private fun stopVpnAndSelfInternal() {
        releaseWarmupWakeLock()
        try {
            CoreBridge.stopVpn()
        } catch (_: Throwable) {
        }
        notifyUiAndTile()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        super.onRevoke()
        cancelRequested = true
        stopVpnAndSelf()
    }

    override fun onDestroy() {
        cancelRequested = true
        releaseWarmupWakeLock()
        try {
            if (CoreBridge.isVpnRunning()) {
                // Never block the Android main thread waiting on Go/JNI teardown (prevents ANR).
                CoreBridge.stopVpnAsync()
            }
        } catch (_: Throwable) {
        }
        worker.shutdown()
        notifyUiAndTile()
        super.onDestroy()
    }

    private fun acquireBoundedWarmupWakeLock() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val existing = scanWakeLock
            val wl = existing ?: pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "EwwoNet:WarmupVpn").apply {
                setReferenceCounted(false)
                scanWakeLock = this
            }
            wl.acquire(180_000L)
        } catch (_: Throwable) {
        }
    }

    private fun releaseWarmupWakeLock() {
        try {
            val wl = scanWakeLock
            if (wl != null && wl.isHeld) {
                wl.release()
            }
        } catch (_: Throwable) {
        }
    }

    private fun notifyUiAndTile() {
        sendBroadcast(Intent(ACTION_VPN_STATE).setPackage(packageName))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                TileService.requestListeningState(this, ComponentName(this, VpnTileService::class.java))
            } catch (_: Exception) {
            }
        }
    }

    private fun broadcastError(message: String) {
        sendBroadcast(
            Intent(ACTION_VPN_STATE)
                .setPackage(packageName)
                .putExtra(EXTRA_ERROR, message)
        )
    }

    companion object {
        const val CHANNEL_ID = "ewwonet_vpn_channel"
        const val NOTIFICATION_ID = 1090
        const val DEFAULT_MTU = 1500
        const val ACTION_START = "com.ewwo.ewwonet.action.START_VPN"
        const val ACTION_STOP = "com.ewwo.ewwonet.action.STOP_VPN"
        const val ACTION_VPN_STATE = "com.ewwo.ewwonet.action.VPN_STATE"
        const val EXTRA_ERROR = "error"

        fun start(context: Context) {
            val intent = Intent(context, EwwoVpnService::class.java).apply { action = ACTION_START }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, EwwoVpnService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }
    }
}
