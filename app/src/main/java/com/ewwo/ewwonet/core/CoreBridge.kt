package com.ewwo.ewwonet.core

import android.content.Context
import mobilecore.Mobilecore
import mobilecore.SocketProtector
import java.util.concurrent.Executors

/**
 * Thread-safe bridge between Android services/UI and EwwoNet Go mobilecore AAR.
 */
object CoreBridge {
    private val lifecycleExec = Executors.newSingleThreadExecutor()

    @Volatile
    private var initialized = false

    fun ensureInitialized(context: Context) {
        if (initialized) return
        val appCtx = context.applicationContext
        val future = lifecycleExec.submit<Unit> {
            if (initialized) return@submit
            AssetBootstrap.syncIfNeeded(appCtx)
            Mobilecore.initCore(appCtx.filesDir.absolutePath)
            initialized = true
        }
        future.get()
    }

    fun ensureInitializedAsync(context: Context, onReady: ((Throwable?) -> Unit)? = null) {
        val appCtx = context.applicationContext
        lifecycleExec.execute {
            try {
                if (!initialized) {
                    AssetBootstrap.syncIfNeeded(appCtx)
                    Mobilecore.initCore(appCtx.filesDir.absolutePath)
                    initialized = true
                }
                onReady?.invoke(null)
            } catch (t: Throwable) {
                onReady?.invoke(t)
            }
        }
    }

    fun startVpnWithFd(context: Context, tunFd: Int, mtu: Int, protector: SocketProtector) {
        val appCtx = context.applicationContext
        val future = lifecycleExec.submit<Unit> {
            if (!initialized) {
                AssetBootstrap.syncIfNeeded(appCtx)
                Mobilecore.initCore(appCtx.filesDir.absolutePath)
                initialized = true
            }
            Mobilecore.startVPNWithFD(tunFd, mtu, protector)
        }
        future.get()
    }

    fun stopVpn() {
        val future = lifecycleExec.submit<Unit> {
            if (initialized) {
                Mobilecore.stopVPN()
            }
        }
        future.get()
    }

    fun stopVpnAsync(onDone: (() -> Unit)? = null) {
        lifecycleExec.execute {
            try {
                if (initialized) {
                    Mobilecore.stopVPN()
                }
            } catch (_: Throwable) {
            } finally {
                onDone?.invoke()
            }
        }
    }

    fun isVpnRunning(): Boolean = try {
        initialized && Mobilecore.isVPNRunning()
    } catch (_: Throwable) {
        false
    }

    fun coreVersion(): String = try {
        Mobilecore.coreVersion()
    } catch (_: Throwable) {
        ""
    }

    fun getStatusJson(): String? = if (!initialized) null else runCatching { Mobilecore.getStatusJSON() }.getOrNull()

    fun getLogsJson(): String? = if (!initialized) null else runCatching { Mobilecore.getLogsJSON() }.getOrNull()

    fun triggerScan(): String = Mobilecore.triggerScan()

    fun getCustomProxiesJson(): String = Mobilecore.getCustomProxiesJSON()

    fun addCustomProxies(rawText: String): String = Mobilecore.addCustomProxies(rawText)

    fun removeCustomProxy(target: String): String = Mobilecore.removeCustomProxy(target)

    fun selectCountry(countryCode: String): String = Mobilecore.selectCountry(countryCode)

    fun toggleSetting(feature: String): String = Mobilecore.toggleSetting(feature)

    fun setSetting(feature: String, enabled: Boolean): String = Mobilecore.setSetting(feature, enabled)

    fun invokeApi(method: String, path: String, jsonBody: String = ""): String =
        Mobilecore.invokeAPI(method, path, jsonBody)

    fun triggerUpdateCheck(async: Boolean = true): String {
        if (!initialized) throw IllegalStateException("Ядро ещё не инициализировано")
        return Mobilecore.triggerUpdateCheck(async)
    }

    fun verifiedUpdateFilePath(): String {
        if (!initialized) throw IllegalStateException("Ядро ещё не инициализировано")
        return Mobilecore.verifiedUpdateFilePath()
    }
}
