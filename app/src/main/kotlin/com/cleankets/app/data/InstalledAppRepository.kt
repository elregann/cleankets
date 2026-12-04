package com.cleankets.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import com.cleankets.app.core.DebugLogger

class InstalledAppRepository(private val context: Context) {
    /**
     * Lists launchable user apps without QUERY_ALL_PACKAGES.
     *
     * A launcher-intent <queries> entry in the manifest is enough to see these
     * packages, and it avoids a Play-restricted permission that a cache cleaner
     * does not actually need.
     */
    fun listUserApps(): List<InstalledApp> {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val packageManager = context.packageManager

        return packageManager.queryIntentActivities(launcher, 0)
            .asSequence()
            .map { it.activityInfo.applicationInfo }
            .filter { it.enabled }
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
            .filterNot { it.packageName == context.packageName }
            .filterNot { it.packageName == SettingsLabels.SETTINGS_PACKAGE }
            .distinctBy { it.packageName }
            .map { info ->
                InstalledApp(
                    packageName = info.packageName,
                    label = info.loadLabel(packageManager).toString(),
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()
            .also { DebugLogger.log("listUserApps(): ${it.size} targets") }
    }
}
