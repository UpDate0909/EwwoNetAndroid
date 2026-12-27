package com.ewwo.ewwonet

import com.ewwo.ewwonet.ui.EwwoStatusState
import com.ewwo.ewwonet.ui.PillTone
import com.ewwo.ewwonet.ui.StatusFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusFormatterTest {

    @Test
    fun parseStatusPreservesZeroMetricsAndRussianNodeFormatting() {
        val raw = """
            {
              "version": "2.10.226",
              "master_enabled": true,
              "tun_running": true,
              "active_country_name": "Нидерланды",
              "active_flag": "🇳🇱",
              "active_proto": "vless",
              "active_host": "nl.example.net",
              "active_ping": 0,
              "active_speed": 0,
              "browser_nodes_count": 5,
              "ai_nodes_count": 4,
              "ready_browser": true,
              "ready_ai": false,
              "readiness_reason": "Идёт фоновый прогрев пула",
              "doh_alive_count": 7,
              "smartdns_alive_count": 3,
              "bytes_up": "1.2 MB",
              "bytes_down": "4.8 MB"
            }
        """.trimIndent()

        val st = StatusFormatter.parseStatus(raw)
        assertEquals("2.10.226", st.version)
        assertTrue(st.masterEnabled)
        assertEquals(7, st.dohAliveCount)
        assertEquals(3, st.smartDnsAliveCount)
        assertEquals("🇳🇱 Нидерланды · VLESS", StatusFormatter.formatActiveNodeTitle(st))
        assertEquals("Пинг: 0 мс · Скорость: 0.0 Мбит/с", StatusFormatter.formatActiveMetrics(st))
        assertEquals(PillTone.HEALTHY, StatusFormatter.classifyReadinessTone(st, st.readyBrowser, true))
        assertEquals(PillTone.TRANSIENT, StatusFormatter.classifyReadinessTone(st, st.readyAI, true))
    }

    @Test
    fun parseTopCountriesAndLogsConsumeRealRootJsonArrays() {
        val topJson = """
            [
              {"country_code":"NL","code":"NL","country_name":"Нидерланды","name":"Нидерланды","flag":"🇳🇱","best_ping_ms":64,"node_count":5,"speed_mbps":22.4}
            ]
        """.trimIndent()
        val countries = StatusFormatter.parseTopCountries(topJson)
        assertEquals(1, countries.size)
        assertEquals("NL", countries[0].code)
        assertEquals("Нидерланды", countries[0].nameRu)
        assertEquals(64, countries[0].avgPingMs)
        assertEquals(5, countries[0].aliveCount)

        val logsJson = """["[CORE] started","[TUN] active"]"""
        assertEquals("[CORE] started\n[TUN] active", StatusFormatter.parseLogs(logsJson))
        assertEquals("Журнал пуст.", StatusFormatter.parseLogs("[]"))
    }

    @Test
    fun parseLatestAndroidReleaseHandlesAvailableAndEmptyStates() {
        val unpub = """{"ok":true,"android":{"available":false,"version":null,"url":null}}"""
        val r0 = StatusFormatter.parseLatestAndroidRelease(unpub)
        assertFalse(r0.available)

        val pub = """{"ok":true,"android":{"available":true,"version":"2.10.226","url":"/downloads/EwwoNet_v2.10.226_debug.apk","notes":"Автообновление APK"}}"""
        val r1 = StatusFormatter.parseLatestAndroidRelease(pub)
        assertTrue(r1.available)
        assertEquals("2.10.226", r1.version)
        assertEquals("/downloads/EwwoNet_v2.10.226_debug.apk", r1.url)
    }

    @Test
    fun formatYouTubePillDistinguishes4kAndOverseasProxy() {
        val proxyOnly = EwwoStatusState(
            youtubeMediaRoute = "overseas_fast",
            youtube4kCapable = false,
            youtubeSpeedMbps = 3.8,
            youtubeDesync = true
        )
        assertEquals("YouTube: Прокси", StatusFormatter.formatYouTubePill(proxyOnly))

        val proxyNoSpeed = EwwoStatusState(
            youtubeMediaRoute = "overseas_fast",
            youtube4kCapable = false,
            youtubeSpeedMbps = 0.0
        )
        assertEquals("YouTube: Прокси", StatusFormatter.formatYouTubePill(proxyNoSpeed))

        val capable4k = EwwoStatusState(
            youtubeMediaRoute = "overseas_fast",
            youtube4kCapable = true,
            youtubeSpeedMbps = 22.4
        )
        assertEquals("YouTube: 4K", StatusFormatter.formatYouTubePill(capable4k))

        val desyncOnly = EwwoStatusState(youtubeMediaRoute = "desync", youtubeDesync = true)
        assertEquals("YouTube: Десинк", StatusFormatter.formatYouTubePill(desyncOnly))

        val offState = EwwoStatusState(youtubeMediaRoute = "direct", youtubeDesync = false)
        assertEquals("YouTube: Выкл", StatusFormatter.formatYouTubePill(offState))
    }

    @Test
    fun updaterHelpersCompareVersionsAndFormatVerifiedState() {
        assertEquals(1, StatusFormatter.compareVersions("2.10.227", "2.10.226"))
        assertEquals(0, StatusFormatter.compareVersions("v2.10.226", "2.10.226"))
        assertEquals(-1, StatusFormatter.compareVersions("2.10.224", "2.10.226"))
        assertEquals(null, StatusFormatter.compareVersions("bad", "2.10.226"))

        assertTrue(StatusFormatter.isUpdateNewer("2.10.227", "2.10.226"))
        assertFalse(StatusFormatter.isUpdateNewer("2.10.226", "2.10.226"))
        assertFalse(StatusFormatter.isUpdateNewer("2.10.224", "2.10.226"))

        val readyJson = """
            {
              "version": "2.10.226",
              "update_available": true,
              "update_ready": true,
              "update_checking": false,
              "update_downloading": false,
              "update_version": "2.10.227",
              "update_notes": "Автообновление APK",
              "update_file_name": "EwwoNet_v2.10.227_debug.apk",
              "update_size_bytes": 20971520,
              "update_error": ""
            }
        """.trimIndent()
        val stReady = StatusFormatter.parseStatus(readyJson)
        assertTrue(stReady.updateReady)
        assertEquals("2.10.227", stReady.updateVersion)
        assertTrue(StatusFormatter.shouldShowHomeUpdateBanner(stReady, "2.10.226", ""))
        assertFalse(StatusFormatter.shouldShowHomeUpdateBanner(stReady, "2.10.226", "2.10.227"))
        assertEquals("Готово обновление v2.10.227 (20.0 МБ)", StatusFormatter.formatUpdateBannerTitle(stReady))
        assertEquals("Автообновление APK", StatusFormatter.formatUpdateBannerSubtitle(stReady))
        assertEquals(
            "Готово обновление v2.10.227 (20.0 МБ) (проверено по SHA-256)",
            StatusFormatter.formatSettingsUpdateSummary(stReady, "2.10.226")
        )

        val errState = EwwoStatusState(updateError = "direct timeout")
        assertFalse(StatusFormatter.shouldShowHomeUpdateBanner(errState, "2.10.226", ""))
        assertEquals(
            "Текущая версия: 2.10.226 · ошибка проверки (direct timeout)",
            StatusFormatter.formatSettingsUpdateSummary(errState, "2.10.226")
        )
    }
}
