package com.cleankets.app.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.net.toUri
import com.cleankets.app.accessibility.AccessibilityBridge
import com.cleankets.app.accessibility.CleanketsAccessibilityService
import com.cleankets.app.data.InstalledApp

/** Boundary between Compose UI and the accessibility service process. */
object CleanupController {
    fun isServiceEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ).orEmpty()
        val id = ComponentName(context, CleanketsAccessibilityService::class.java).flattenToString()
        return enabled.split(':').any { it.equals(id, ignoreCase = true) }
    }

    fun openAccessibilitySettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Shortcut for the Android 13+ "Allow restricted settings" flow. */
    fun openOwnAppInfo(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = "package:${context.packageName}".toUri()
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }

    fun start(
        targets: List<InstalledApp>,
        onProgress: (CleanResult) -> Unit,
        onFinished: (List<CleanResult>) -> Unit,
    ): Boolean {
        val service = AccessibilityBridge.service ?: run {
            DebugLogger.log("start() called while the accessibility service is not connected")
            return false
        }
        return service.begin(targets, onProgress, onFinished)
    }

    fun stop() {
        AccessibilityBridge.service?.stopCurrent()
    }

    fun isServiceConnected(): Boolean = AccessibilityBridge.service != null
}
