package com.ewwo.ewwonet.core

import android.content.Context
import com.ewwo.ewwonet.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

/**
 * Unpacks default EwwoNet seed JSON databases (knowledge base, sources, DNS, desync pool,
 * verified overseas pool) into app-private filesDir/data without overwriting discovered
 * runtime pools on version upgrades.
 */
object AssetBootstrap {
    private val lock = Any()
    private const val MIN_NON_EMPTY_JSON_BYTES = 3L

    @Volatile
    private var synced = false

    fun syncIfNeeded(context: Context) {
        if (synced) return
        synchronized(lock) {
            if (synced) return
            val dataDir = File(context.filesDir, "data")
            val assetFiles = try {
                context.assets.list("data")?.toList().orEmpty()
            } catch (_: Exception) {
                emptyList()
            }
            syncDataFiles(dataDir, BuildConfig.VERSION_NAME, assetFiles) { name ->
                context.assets.open("data/$name")
            }
            synced = true
        }
    }

    internal fun shouldSeedFile(dest: File): Boolean {
        return !dest.exists() || dest.length() < MIN_NON_EMPTY_JSON_BYTES
    }

    internal fun syncDataFiles(
        dataDir: File,
        currentVer: String,
        assetFiles: List<String>,
        openAsset: (String) -> InputStream
    ): Int {
        if (!dataDir.exists()) {
            dataDir.mkdirs()
        }
        val versionFile = File(dataDir, ".seed_version")
        val prevVer = try {
            if (versionFile.exists()) versionFile.readText().trim() else ""
        } catch (_: Exception) {
            ""
        }
        var written = 0
        for (name in assetFiles) {
            if (!name.endsWith(".json")) continue
            val dest = File(dataDir, name)
            // Always preserve discovered runtime pools (verified_overseas_pool.json, sources, DNS, desync, KB)
            // across upgrades; only seed missing or truncated files.
            if (!shouldSeedFile(dest)) continue
            val tmp = File(dataDir, "$name.tmp")
            try {
                openAsset(name).use { input ->
                    FileOutputStream(tmp).use { output ->
                        input.copyTo(output)
                    }
                }
                if (!tmp.renameTo(dest)) {
                    tmp.copyTo(dest, overwrite = true)
                    tmp.delete()
                }
                written++
            } catch (_: Exception) {
                try { tmp.delete() } catch (_: Exception) {}
            }
        }
        if (prevVer != currentVer) {
            try {
                versionFile.writeText(currentVer)
            } catch (_: Exception) {
            }
        }
        return written
    }
}
