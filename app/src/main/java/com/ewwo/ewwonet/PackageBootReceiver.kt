package com.ewwo.ewwonet

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.util.Log
import com.ewwo.ewwonet.service.EwwoVpnService

/**
 * Automatically starts the VPN service after an APK upgrade (MY_PACKAGE_REPLACED) or
 * device reboot (BOOT_COMPLETED) whenever OS VPN consent has already been granted.
 */
class PackageBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        val ctx = context ?: return
        val action = intent?.action ?: return
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stopped = prefs.getBoolean(KEY_USER_MANUALLY_STOPPED, false)
        if (!shouldAutoStart(action, stopped)) {
            return
        }
        if (action == ACTION_MY_PACKAGE_REPLACED) {
            prefs.edit().putBoolean(KEY_USER_MANUALLY_STOPPED, false).apply()
        }
        val needsConsent = runCatching { VpnService.prepare(ctx) != null }.getOrDefault(true)
        if (needsConsent) {
            return
        }
        runCatching {
            EwwoVpnService.start(ctx.applicationContext)
        }.onFailure { err ->
            Log.w("EwwoNetBoot", "Auto-start after $action deferred by OS: ${err.message}")
        }
    }

    companion object {
        const val PREFS_NAME = "ewwonet_prefs"
        const val KEY_USER_MANUALLY_STOPPED = "user_manually_stopped"
        const val ACTION_MY_PACKAGE_REPLACED = Intent.ACTION_MY_PACKAGE_REPLACED
        const val ACTION_BOOT_COMPLETED = Intent.ACTION_BOOT_COMPLETED
        const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"

        fun shouldAutoStart(action: String?, userManuallyStopped: Boolean): Boolean {
            return when (action) {
                ACTION_MY_PACKAGE_REPLACED -> true
                ACTION_BOOT_COMPLETED, ACTION_QUICKBOOT_POWERON -> !userManuallyStopped
                else -> false
            }
        }
    }
}
