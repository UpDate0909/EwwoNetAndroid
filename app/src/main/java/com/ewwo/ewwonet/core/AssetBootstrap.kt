package com.ewwo.ewwonet.core

import android.content.Context
import com.ewwo.ewwonet.BuildConfig
import java.io.File
import java.io.FileOutputStream

/**
 * Unpacks default EwwoNet seed JSON databases (knowledge base, sources, DNS, desync pool)
 * into app-private filesDir/data once without overwriting live runtime updates.
 */
object AssetBootstrap {
    private val lock = Any()
    private val seedRefreshFiles = setOf(
        "knowledge_base.json",
        "verified_overseas_pool.json",
        "working_sources.json",
        "working_dns_pool.json",
        "working_desync_strategies.json"
    )

    @Volatile
    private var synced = false

    fun syncIfNeeded(context: Context) {
        if (synced) return
        synchronized(lock) {
            if (synced) return
            val dataDir = File(context.filesDir, "data")
            if (!dataDir.exists()) {
                dataDir.mkdirs()
            }

            val versionFile = File(dataDir, ".seed_version")
            val currentVer = BuildConfig.VERSION_NAME
            val prevVer = try {
                if (versionFile.exists()) versionFile.readText().trim() else ""
            } catch (_: Exception) {
                ""
            }
            val upgraded = prevVer != currentVer

            val assetFiles = try {
                context.assets.list("data")?.toList().orEmpty()
            } catch (_: Exception) {
                emptyList()
            }

            for (name in assetFiles) {
                if (!name.endsWith(".json")) continue
                val dest = File(dataDir, name)
                val shouldRefreshOnUpgrade = upgraded && seedRefreshFiles.contains(name)
                // Preserve user/runtime pools within same version; refresh bundled seed pools on app upgrade.
                if (dest.exists() && dest.length() > 0L && !shouldRefreshOnUpgrade) continue
                val tmp = File(dataDir, "$name.tmp")
                try {
                    context.assets.open("data/$name").use { input ->
                        FileOutputStream(tmp).use { output ->
                            input.copyTo(output)
                        }
                    }
                    if (!tmp.renameTo(dest)) {
                        tmp.copyTo(dest, overwrite = true)
                        tmp.delete()
                    }
                } catch (_: Exception) {
                    try { tmp.delete() } catch (_: Exception) {}
                }
            }
            if (upgraded) {
                try {
                    versionFile.writeText(currentVer)
                } catch (_: Exception) {
                }
            }
            synced = true
        }
    }
}
