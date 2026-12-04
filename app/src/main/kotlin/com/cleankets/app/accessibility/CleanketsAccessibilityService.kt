package com.cleankets.app.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import com.cleankets.app.MainActivity
import com.cleankets.app.R
import java.lang.ref.WeakReference
import com.cleankets.app.core.CleanResult
import com.cleankets.app.core.DebugLogger
import com.cleankets.app.data.CacheScanner
import com.cleankets.app.data.InstalledApp
import com.cleankets.app.data.SettingsLabels

class CleanketsAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var scanner: CacheScanner? = null
    private var engine: CleanupEngine? = null
    private var lastRoot: AccessibilityNodeInfo? = null

    private var overlayView: View? = null
    private var overlayText: TextView? = null

    // Emergency only. It is not a per-app timer and never decides success.
    private val watchdog = Runnable {
        if (engine != null) {
            DebugLogger.log("Batch watchdog reached ${BATCH_WATCHDOG_MS / 1000}s - stopping safely")
            engine?.stop()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        scanner = CacheScanner(applicationContext)
        AccessibilityBridge.service = this
        DebugLogger.log("Accessibility service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // No work at all while idle. During a batch every event is processed:
        // dropping one could lose the exact signal that proves completion.
        val activeEngine = engine ?: return
        val rootForFilter = rootInActiveWindow
        val fromSettings = SettingsLabels.isSettingsPackage(event.packageName) ||
            SettingsLabels.isSettingsPackage(rootForFilter?.packageName)
        if (!fromSettings) return
        val type = event.eventType
        if (
            type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            return
        }

        val root = rootForFilter ?: event.source ?: return
        lastRoot = root
        val snapshot = ScreenClassifier.classify(NodeGuard.snapshot(root))
        activeEngine.onScreen(
            snapshot,
            isWindowStateChanged = type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
        )
    }

    override fun onInterrupt() {
        if (engine != null) {
            engine?.stop()
        } else {
            hideOverlay()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        engine = null
        lastRoot = null
        hideOverlay()
        if (AccessibilityBridge.service === this) AccessibilityBridge.service = null
        DebugLogger.log("Accessibility service disconnected")
        super.onDestroy()
    }

    fun begin(
        targets: List<InstalledApp>,
        onProgress: (CleanResult) -> Unit,
        onFinished: (List<CleanResult>) -> Unit,
    ): Boolean {
        if (engine != null) return false
        val cacheScanner = scanner ?: return false

        engine = CleanupEngine(
            openAppInfo = { packageName -> openAppInfo(packageName) },
            press = { packageName, node -> press(packageName, node) },
            seek = { packageName -> scrollToFindControl(packageName) },
            cacheSize = { packageName -> cacheScanner.cacheBytes(packageName) },
            // One result means the engine advanced (or finished). Give the next
            // app its own emergency window instead of letting a slow first app
            // consume the whole batch budget. This never marks success; it only
            // keeps the 120s brake per app.
            onProgress = { result ->
                handler.removeCallbacks(watchdog)
                handler.postDelayed(watchdog, BATCH_WATCHDOG_MS)
                onProgress(result)
            },
            onFinished = { results -> finishBatch(results, onFinished) },
            onStatus = { status -> showOverlay(status) },
            onDiagnostic = { line -> DebugLogger.log(line) },
        )
        handler.removeCallbacks(watchdog)
        handler.postDelayed(watchdog, BATCH_WATCHDOG_MS)
        engine?.start(targets)
        return true
    }

    fun stopCurrent() {
        engine?.stop()
    }

    /**
     * Click-time safety: re-read a fresh tree, re-match by identity when the
     * path moved, then check the live node's ACTION_CLICK before pressing.
     * `performAction` is never treated as success by itself; the engine still
     * has to observe a concrete post-press Settings state.
     */
    @Suppress("DEPRECATION") // recycle() is still useful on the older APIs we support.
    private fun press(packageName: String, expected: UiNode): Boolean {
        val root = rootInActiveWindow ?: lastRoot ?: run {
            DebugLogger.log("No live Settings root for $packageName")
            return false
        }
        val freshTree = NodeGuard.snapshot(root)
        val atPath = freshTree[expected.path]
        val candidate = atPath?.takeIf { target ->
            ControlMatcher.isClickableTarget(target) &&
                ControlMatcher.matchesSnapshotIdentity(expected, target)
        } ?: ControlMatcher.findClickableMatch(freshTree, expected)

        if (candidate == null) {
            DebugLogger.log("No safe click candidate for $packageName: ${describe(expected)}")
            DebugLogger.log(NodeGuard.describe(root))
            return false
        }

        val live = NodeGuard.resolve(root, candidate) ?: run {
            DebugLogger.log("Stale click path for $packageName: ${candidate.path.joinToString("/")}")
            return false
        }
        val facts = NodeGuard.facts(live)
        if (!ClickGuard.accepted(expected, facts)) {
            DebugLogger.log("Click gate rejected $packageName: ${ClickGuard.describe(facts)}")
            DebugLogger.log(NodeGuard.describe(root))
            live.recycle()
            return false
        }
        return click(live, expected, packageName, facts)
    }

    @Suppress("DEPRECATION") // recycle() is still useful on the older APIs we support.
    private fun click(
        target: AccessibilityNodeInfo,
        expected: UiNode,
        packageName: String,
        facts: ClickGuard.Facts,
    ): Boolean {
        val accepted = try {
            target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } catch (error: Exception) {
            DebugLogger.log("Click failed for $packageName: ${error.message}")
            false
        } finally {
            target.recycle()
        }
        DebugLogger.log(
            "click path=${expected.path.joinToString("/")} for $packageName accepted=$accepted " +
                "(${ClickGuard.describe(facts)})",
        )
        return accepted
    }

    private fun describe(node: UiNode): String =
        "id=${node.id ?: "-"} text='${node.text ?: ""}' " +
            "desc='${node.contentDescription ?: ""}' path=${node.path.joinToString("/")}"

    /**
     * Scrolls the real scrollable container once. This is a safe navigation
     * action only: no control is pressed here and the following accessibility
     * event decides whether the Storage row is now visible.
     */
    @Suppress("DEPRECATION") // recycle() is still useful on the older APIs we support.
    private fun scrollToFindControl(packageName: String): Boolean {
        val root = rootInActiveWindow ?: lastRoot ?: return false
        val scrollable = NodeGuard.findScrollable(root) ?: run {
            DebugLogger.log("No scrollable Settings area for $packageName")
            DebugLogger.log(NodeGuard.describe(root))
            return false
        }
        val accepted = try {
            scrollable.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
        } catch (error: Exception) {
            DebugLogger.log("Scroll failed for $packageName: ${error.message}")
            false
        } finally {
            scrollable.recycle()
        }
        DebugLogger.log("scroll forward for $packageName accepted=$accepted")
        if (!accepted) {
            DebugLogger.log("Scroll action rejected for $packageName (list likely at its end)")
            DebugLogger.log(NodeGuard.describe(root))
        }
        return accepted
    }

    /**
     * Accessibility overlay: a dimmed screen with a light progress card.
     *
     * TYPE_ACCESSIBILITY_OVERLAY is tied to this service, so it does not need
     * SYSTEM_ALERT_WINDOW ("draw over other apps"). FLAG_NOT_FOCUSABLE keeps
     * Settings as the active window; FLAG_NOT_TOUCHABLE keeps the card from
     * stealing touches from the controls we drive with accessibility actions.
     */
    private fun showOverlay(status: CleanupStatus) {
        if (overlayView == null) createOverlay()
        overlayText?.text = overlayLabel(status)
    }

    private fun createOverlay() {
        val container = FrameLayout(this)
        val scrim = View(this).apply {
            setBackgroundColor("#99000000".toColorInt())
        }
        container.addView(
            scrim,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val card = TextView(this).apply {
            text = getString(R.string.app_name)
            setTextColor(Color.BLACK)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            gravity = Gravity.CENTER
            val padding = dp(24)
            setPadding(padding, padding, padding, padding)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()
                setColor("#D6B4FC".toColorInt())
            }
        }
        overlayText = card
        container.addView(
            card,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ),
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }

        try {
            val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            windowManager.addView(container, params)
            overlayView = container
            DebugLogger.log("Cleanup overlay shown")
        } catch (error: Exception) {
            overlayText = null
            DebugLogger.log("Could not show cleanup overlay: ${error.message}")
        }
    }

    private fun hideOverlay() {
        val view = overlayView ?: return
        overlayView = null
        overlayText = null
        try {
            val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            windowManager.removeViewImmediate(view)
            DebugLogger.log("Cleanup overlay removed")
        } catch (error: Exception) {
            DebugLogger.log("Could not remove cleanup overlay: ${error.message}")
        }
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics,
    ).toInt()

    private fun finishBatch(
        results: List<CleanResult>,
        onFinished: (List<CleanResult>) -> Unit,
    ) {
        handler.removeCallbacks(watchdog)
        engine = null
        lastRoot = null
        hideOverlay()
        bringAppToFront()
        onFinished(results)
    }

    /** The user must never be left stranded inside Android Settings. */
    private fun bringAppToFront() {
        try {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP,
                    )
                },
            )
            DebugLogger.log("Returned to Cleankets after cleanup")
        } catch (error: Exception) {
            DebugLogger.log("Could not return to Cleankets: ${error.message}")
        }
    }

    private fun openAppInfo(packageName: String): Boolean = try {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = "package:$packageName".toUri()
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
        )
        true
    } catch (error: Exception) {
        DebugLogger.log("Could not open App info for $packageName: ${error.message}")
        false
    }

    private companion object {
        const val BATCH_WATCHDOG_MS = 120_000L
    }
}

/**
 * In-process handle used by the UI to reach the running service.
 *
 * A process death intentionally cancels the batch: no deferred actions are
 * replayed after the app comes back.
 */
object AccessibilityBridge {
    @Volatile
    private var serviceRef: WeakReference<CleanketsAccessibilityService>? = null

    var service: CleanketsAccessibilityService?
        get() = serviceRef?.get()
        set(value) {
            serviceRef = value?.let(::WeakReference)
        }
}
