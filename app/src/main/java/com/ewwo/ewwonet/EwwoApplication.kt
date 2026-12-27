package com.ewwo.ewwonet

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.ewwo.ewwonet.core.CoreBridge
import com.ewwo.ewwonet.service.EwwoVpnService

class EwwoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        createVpnNotificationChannel()
        CoreBridge.ensureInitializedAsync(this)
    }

    private fun createVpnNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                EwwoVpnService.CHANNEL_ID,
                getString(R.string.vpn_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.vpn_channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }
}
