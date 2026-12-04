package com.cleankets.app.data

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import android.provider.Settings
import com.cleankets.app.accessibility.CacheSizeProvider
import com.cleankets.app.core.DebugLogger

/** Read-only cache size lookup. This class never deletes anything. */
class CacheScanner(private val context: Context) : CacheSizeProvider {
    fun hasUsageAccess(): Boolean {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        return ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        ) == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings() {
        context.startActivity(
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /**
     * Null means the size is unknown. It is deliberately different from zero:
     * a hidden size must never be reported as an empty cache.
     */
    override fun cacheBytes(packageName: String): Long? {
        if (!hasUsageAccess() || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val stats = context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
        return try {
            @SuppressLint("MissingPermission") // PACKAGE_USAGE_STATS checked above.
            stats.queryStatsForPackage(
                StorageManager.UUID_DEFAULT,
                packageName,
                Process.myUserHandle(),
            ).cacheBytes
        } catch (error: Exception) {
            DebugLogger.log("cache size failed for $packageName: ${error.message}")
            null
        }
    }

    fun scan(apps: List<InstalledApp>): List<AppCacheInfo> =
        CacheScanFilter.excludeKnownZero(apps.map { app ->
            AppCacheInfo(app, cacheBytes(app.packageName) ?: UNKNOWN_SIZE)
        })

    private companion object {
        const val UNKNOWN_SIZE = -1L
    }
}
