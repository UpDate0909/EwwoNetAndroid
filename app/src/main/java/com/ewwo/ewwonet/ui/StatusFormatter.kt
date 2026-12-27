package com.ewwo.ewwonet.ui

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class EwwoStatusState(
    val version: String = "",
    val masterEnabled: Boolean = false,
    val tunRunning: Boolean = false,
    val overseasEnabled: Boolean = true,
    val youtubeDesync: Boolean = true,
    val aiRouting: Boolean = true,
    val smartAutoDetect: Boolean = true,
    val autoSmartDns: Boolean = true,
    val selectedCountry: String = "",
    val activeCountryName: String = "",
    val activeFlag: String = "",
    val activeProto: String = "",
    val activeHost: String = "",
    val activePingMs: Int = 0,
    val activeSpeedMbps: Double = 0.0,
    val isScanning: Boolean = false,
    val warmupDone: Boolean = false,
    val warmupProgress: Int = 0,
    val warmupStatus: String = "",
    val browserNodesCount: Int = 0,
    val aiNodesCount: Int = 0,
    val readyBrowser: Boolean = false,
    val readyAI: Boolean = false,
    val readinessReason: String = "",
    val udpNodesVerified: Int = 0,
    val cfCleanNodes: Int = 0,
    val dohAliveCount: Int = 0,
    val smartDnsAliveCount: Int = 0,
    val activeUdp: Int = 0,
    val bytesUp: String = "0 B",
    val bytesDown: String = "0 B",
    val youtubeMediaRoute: String = "desync",
    val youtube4kCapable: Boolean = false,
    val youtubeSpeedMbps: Double = 0.0,
    val updateAvailable: Boolean = false,
    val updateReady: Boolean = false,
    val updateChecking: Boolean = false,
    val updateDownloading: Boolean = false,
    val updateVersion: String = "",
    val updateNotes: String = "",
    val updateFileName: String = "",
    val updateSizeBytes: Long = 0L,
    val updateError: String = ""
)

data class CountryOption(
    val code: String,
    val nameRu: String,
    val flag: String,
    val avgPingMs: Int,
    val aliveCount: Int
)

data class CustomProxyEntry(
    val key: String,
    val url: String,
    val protocol: String,
    val host: String,
    val port: Int,
    val pingMs: Int,
    val countryName: String,
    val flag: String,
    val isAlive: Boolean,
    val parseError: Boolean,
    val isActive: Boolean
)

data class AndroidLatestRelease(
    val available: Boolean,
    val version: String,
    val url: String,
    val notes: String
)

enum class PillTone { NEUTRAL, HEALTHY, TRANSIENT, DEGRADED }

object StatusFormatter {

    fun parseStatus(rawJson: String): EwwoStatusState {
        val obj = JSONObject(rawJson)
        return EwwoStatusState(
            version = obj.optString("version", ""),
            masterEnabled = obj.optBoolean("master_enabled", false),
            tunRunning = obj.optBoolean("tun_running", false),
            overseasEnabled = obj.optBoolean("overseas_enabled", true),
            youtubeDesync = obj.optBoolean("youtube_desync", true),
            aiRouting = obj.optBoolean("ai_routing", true),
            smartAutoDetect = obj.optBoolean("smart_auto_detect", true),
            autoSmartDns = obj.optBoolean("auto_smart_dns", true),
            selectedCountry = obj.optString("selected_country", ""),
            activeCountryName = obj.optString("active_country_name", ""),
            activeFlag = obj.optString("active_flag", ""),
            activeProto = obj.optString("active_proto", "").uppercase(Locale.ROOT),
            activeHost = obj.optString("active_host", ""),
            activePingMs = obj.optInt("active_ping", 0),
            activeSpeedMbps = obj.optDouble("active_speed", 0.0),
            isScanning = obj.optBoolean("is_scanning", false),
            warmupDone = obj.optBoolean("warmup_done", false),
            warmupProgress = obj.optInt("warmup_progress", 0),
            warmupStatus = obj.optString("warmup_status", ""),
            browserNodesCount = obj.optInt("browser_nodes_count", 0),
            aiNodesCount = obj.optInt("ai_nodes_count", 0),
            readyBrowser = obj.optBoolean("ready_browser", false),
            readyAI = obj.optBoolean("ready_ai", false),
            readinessReason = obj.optString("readiness_reason", ""),
            udpNodesVerified = obj.optInt("udp_nodes_verified", 0),
            cfCleanNodes = obj.optInt("cf_clean_nodes", 0),
            dohAliveCount = obj.optInt("doh_alive_count", 0),
            smartDnsAliveCount = obj.optInt(
                "smartdns_alive_count",
                obj.optInt("alive_smart_dns_count", 0)
            ),
            activeUdp = obj.optInt("active_udp", 0),
            bytesUp = obj.optString("bytes_up", "0 B").ifBlank { "0 B" },
            bytesDown = obj.optString("bytes_down", "0 B").ifBlank { "0 B" },
            youtubeMediaRoute = obj.optString("youtube_media_route", "desync"),
            youtube4kCapable = obj.optBoolean("youtube_4k_capable", false),
            youtubeSpeedMbps = obj.optDouble("youtube_speed_mbps", 0.0),
            updateAvailable = obj.optBoolean("update_available", false),
            updateReady = obj.optBoolean("update_ready", false),
            updateChecking = obj.optBoolean("update_checking", false),
            updateDownloading = obj.optBoolean("update_downloading", false),
            updateVersion = obj.optString("update_version", "").trim(),
            updateNotes = obj.optString("update_notes", "").trim(),
            updateFileName = obj.optString("update_file_name", "").trim(),
            updateSizeBytes = obj.optLong("update_size_bytes", 0L),
            updateError = obj.optString("update_error", "").trim()
        )
    }

    fun parseTopCountries(rawJson: String): List<CountryOption> {
        val trimmed = rawJson.trim()
        val arr = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            trimmed.startsWith("{") -> JSONObject(trimmed).optJSONArray("countries") ?: return emptyList()
            else -> return emptyList()
        }
        val list = ArrayList<CountryOption>(arr.length())
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val code = item.optString("code", item.optString("country_code", "")).trim()
            if (code.isEmpty()) continue
            val nameRu = item.optString("name", item.optString("country_name", "")).ifBlank { "Зарубежный узел" }
            val flag = item.optString("flag", "")
            val ping = item.optInt("best_ping_ms", item.optInt("avg_ping_ms", 0))
            val alive = item.optInt("node_count", item.optInt("alive_count", 0))
            list.add(CountryOption(code, nameRu, flag, ping, alive))
        }
        return list
    }

    fun parseLogs(rawJson: String): String {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return "Журнал пуст."
        val arr = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            trimmed.startsWith("{") -> JSONObject(trimmed).optJSONArray("logs")
            else -> null
        } ?: return trimmed
        if (arr.length() == 0) return "Журнал пуст."
        val sb = StringBuilder()
        for (i in 0 until arr.length()) {
            sb.append(arr.optString(i)).append('\n')
        }
        return sb.toString().trimEnd()
    }

    fun parseCustomProxies(rawJson: String): List<CustomProxyEntry> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("proxies") ?: return emptyList()
        val list = ArrayList<CustomProxyEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val rawCountry = obj.optString("country_name", "").ifBlank {
                if (obj.optString("country_code", "").isNotBlank()) "Зарубежный узел" else "Ожидает проверки"
            }
            list.add(
                CustomProxyEntry(
                    key = obj.optString("key", ""),
                    url = obj.optString("url", ""),
                    protocol = obj.optString("protocol", "").uppercase(Locale.ROOT),
                    host = obj.optString("host", ""),
                    port = obj.optInt("port", 0),
                    pingMs = obj.optInt("ping_ms", 0),
                    countryName = rawCountry,
                    flag = obj.optString("flag", ""),
                    isAlive = obj.optBoolean("is_alive", false),
                    parseError = obj.optBoolean("parse_error", false),
                    isActive = obj.optBoolean("is_active", false)
                )
            )
        }
        return list
    }

    fun parseLatestAndroidRelease(rawJson: String): AndroidLatestRelease {
        val root = JSONObject(rawJson)
        val androidObj = root.optJSONObject("android")
            ?: return AndroidLatestRelease(available = false, version = "", url = "", notes = "")
        val available = androidObj.optBoolean("available", false)
        val version = androidObj.optString("version", "").trim()
        val url = androidObj.optString("url", "").trim()
        val notes = androidObj.optString("notes", "").trim()
        return AndroidLatestRelease(
            available = available && url.isNotEmpty(),
            version = version,
            url = url,
            notes = notes
        )
    }

    fun formatActiveNodeTitle(st: EwwoStatusState): String {
        if (st.activeHost.isBlank()) {
            return if (st.isScanning) "Поиск оптимального зарубежного узла..." else "Нет активного узла"
        }
        val country = st.activeCountryName.ifBlank { "Зарубежный узел" }
        val prefix = if (st.activeFlag.isNotBlank()) "${st.activeFlag} " else ""
        val proto = if (st.activeProto.isNotBlank()) " · ${st.activeProto}" else ""
        return "$prefix$country$proto"
    }

    fun formatActiveMetrics(st: EwwoStatusState): String {
        val speedStr = String.format(Locale.US, "%.1f", st.activeSpeedMbps.coerceAtLeast(0.0))
        return "Пинг: ${st.activePingMs.coerceAtLeast(0)} мс · Скорость: $speedStr Мбит/с"
    }

    fun formatPoolMetrics(st: EwwoStatusState): String {
        return "UDP: ${st.udpNodesVerified} · CF чистых: ${st.cfCleanNodes} · DoH: ${st.dohAliveCount} · SmartDNS: ${st.smartDnsAliveCount}"
    }

    fun isTransientReadinessReason(reason: String): Boolean {
        val lower = reason.lowercase(Locale.ROOT)
        return lower.contains("прогрев") ||
            lower.contains("обновл") ||
            lower.contains("подключ") ||
            lower.contains("поиск") ||
            lower.contains("ожидан") ||
            lower.contains("кулдаун") ||
            lower.contains("недоступн")
    }

    fun classifyReadinessTone(st: EwwoStatusState, ready: Boolean, vpnActive: Boolean): PillTone {
        if (!vpnActive) return PillTone.NEUTRAL
        if (ready) return PillTone.HEALTHY
        if (st.isScanning || !st.warmupDone || isTransientReadinessReason(st.readinessReason)) {
            return PillTone.TRANSIENT
        }
        return PillTone.DEGRADED
    }

    fun formatYouTubePill(st: EwwoStatusState): String {
        return when {
            st.youtube4kCapable -> "YouTube: 4K"
            st.youtubeMediaRoute == "overseas_fast" -> "YouTube: Прокси"
            st.youtubeDesync -> "YouTube: Десинк"
            else -> "YouTube: Выкл"
        }
    }

    fun compareVersions(a: String, b: String): Int? {
        val pa = parseDottedVersion(a) ?: return null
        val pb = parseDottedVersion(b) ?: return null
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = if (i < pa.size) pa[i] else 0
            val vb = if (i < pb.size) pb[i] else 0
            if (va > vb) return 1
            if (va < vb) return -1
        }
        return 0
    }

    private fun parseDottedVersion(raw: String): List<Int>? {
        val clean = raw.trim().removePrefix("v").removePrefix("V")
        if (clean.isEmpty()) return null
        val parts = clean.split('.')
        if (parts.size > 6) return null
        val nums = ArrayList<Int>(parts.size)
        for (part in parts) {
            if (part.isEmpty() || !part.all { it in '0'..'9' }) return null
            val num = part.toIntOrNull() ?: return null
            if (num < 0) return null
            nums.add(num)
        }
        return nums
    }

    fun isUpdateNewer(remoteVersion: String, currentVersion: String): Boolean {
        val cmp = compareVersions(remoteVersion, currentVersion) ?: return false
        return cmp > 0
    }

    fun formatMegabytes(sizeBytes: Long): String {
        if (sizeBytes <= 0L) return ""
        val mb = sizeBytes.toDouble() / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f МБ", mb)
    }

    fun shouldShowHomeUpdateBanner(
        st: EwwoStatusState,
        currentVersion: String,
        dismissedVersion: String
    ): Boolean {
        if (!st.updateAvailable || !isUpdateNewer(st.updateVersion, currentVersion)) return false
        val normVer = st.updateVersion.trim().removePrefix("v").removePrefix("V")
        val normDismissed = dismissedVersion.trim().removePrefix("v").removePrefix("V")
        if (normDismissed.isNotEmpty() && normVer == normDismissed) return false
        return st.updateReady || st.updateDownloading || st.updateError.isNotBlank()
    }

    fun formatUpdateBannerTitle(st: EwwoStatusState): String {
        val ver = st.updateVersion.trim().removePrefix("v").removePrefix("V")
        val sizeStr = formatMegabytes(st.updateSizeBytes)
        val sizeSuffix = if (sizeStr.isNotEmpty()) " ($sizeStr)" else ""
        return when {
            st.updateReady -> "Готово обновление v$ver$sizeSuffix"
            st.updateDownloading -> "Загрузка обновления v$ver$sizeSuffix..."
            st.updateError.isNotBlank() -> "Доступна версия v$ver · ошибка загрузки"
            else -> "Доступна версия v$ver"
        }
    }

    fun formatUpdateBannerSubtitle(st: EwwoStatusState): String {
        return when {
            st.updateDownloading -> "Скачивание APK и проверка SHA-256..."
            st.updateReady && st.updateNotes.isNotBlank() -> st.updateNotes
            st.updateReady -> "Файл APK проверен по SHA-256 и готов к установке."
            st.updateError.isNotBlank() -> st.updateError
            else -> st.updateNotes
        }
    }

    fun formatSettingsUpdateSummary(st: EwwoStatusState, currentVersion: String): String {
        val ver = st.updateVersion.trim().removePrefix("v").removePrefix("V")
        val newer = st.updateAvailable && isUpdateNewer(ver, currentVersion)
        val sizeStr = formatMegabytes(st.updateSizeBytes)
        val sizeSuffix = if (sizeStr.isNotEmpty()) " ($sizeStr)" else ""
        return when {
            st.updateDownloading && newer ->
                "Загрузка обновления v$ver$sizeSuffix..."
            st.updateChecking ->
                "Текущая версия: $currentVersion · проверка обновлений..."
            st.updateReady && newer ->
                "Готово обновление v$ver$sizeSuffix (проверено по SHA-256)"
            newer && st.updateError.isNotBlank() ->
                "Доступна v$ver · ошибка загрузки (${st.updateError})"
            st.updateError.isNotBlank() ->
                "Текущая версия: $currentVersion · ошибка проверки (${st.updateError})"
            else ->
                "Текущая версия: $currentVersion"
        }
    }
}
