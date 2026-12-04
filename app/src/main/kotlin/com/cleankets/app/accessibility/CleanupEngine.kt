package com.cleankets.app.accessibility

import com.cleankets.app.core.CleanOutcome
import com.cleankets.app.core.CleanResult
import com.cleankets.app.data.InstalledApp

/** Read-only cache lookup. Null means "unknown", never zero. */
fun interface CacheSizeProvider {
    fun cacheBytes(packageName: String): Long?
}

/** Live state for the accessibility overlay while a batch is running. */
data class CleanupStatus(
    val current: Int,
    val total: Int,
    val label: String,
    val message: String,
)

/** Pure label used by the accessibility overlay; kept testable on the JVM. */
internal fun overlayLabel(status: CleanupStatus): String =
    "Cleankets ${status.current}/${status.total}\n${status.label}\n${status.message}"

/**
 * Event-driven, user-started cleanup state machine.
 *
 * There is no per-app sleep and no timer that decides success. An app is done
 * only when Settings shows a concrete post-press state (Clear cache disabled,
 * or navigation back to App info) or the cache size actually drops. The
 * device's own speed therefore determines the pace.
 *
 * Android Settings can place the Storage row below the fold. [seek] asks the
 * Android layer to scroll once; the following accessibility event, not the
 * scroll call, decides what happens next. Seeking is bounded so a Settings
 * screen that never exposes a safe control is reported instead of hanging.
 */
class CleanupEngine(
    private val openAppInfo: (String) -> Boolean,
    private val press: (String, UiNode) -> Boolean,
    private val seek: (String) -> Boolean,
    private val cacheSize: CacheSizeProvider,
    private val onProgress: (CleanResult) -> Unit,
    private val onFinished: (List<CleanResult>) -> Unit,
    private val onStatus: (CleanupStatus) -> Unit = {},
    /** Local-only trace line for Diagnostics. Never carries user data off-device. */
    private val onDiagnostic: (String) -> Unit = {},
) {
    private enum class Phase { IDLE, NAVIGATING, EXPECT_STORAGE, EXPECT_DIALOG, VERIFYING }

    private val results = mutableListOf<CleanResult>()
    private var targets: List<InstalledApp> = emptyList()
    private var index = 0
    private var current: InstalledApp? = null
    private var phase = Phase.IDLE
    private var baseline: Long? = null
    private var sawTargetScreenAfterPress = false
    // Fingerprints from before a navigation/cache press. An App info frame with
    // one of these identities is stale and can never prove completion.
    private var preNavigationFingerprint: String? = null
    private var cacheClickFingerprint: String? = null
    private var entryPressed = false
    private var seekAttempts = 0
    private var seekExhausted = false
    private var dialogSnapshots = 0
    private var finished = false

    // A batch advances inside onScreen(). Settings can still deliver events from
    // the previous screen until its activity actually changes. This is used both
    // after opening a new app and after pressing a navigation entry such as
    // Storage: the next CONTENT_CHANGED can still describe the old screen, where
    // an immediate seek would report "no scrollable area" before Storage arrives.
    private var awaitingWindowChange = false

    // One scroll produces several CONTENT_CHANGED events. Only a changed tree
    // authorizes another scroll; identical snapshots are ignored.
    private var lastSeekFingerprint: String? = null

    fun start(apps: List<InstalledApp>) {
        if (apps.isEmpty() || phase != Phase.IDLE || finished) return
        targets = apps
        results.clear()
        index = 0
        advance()
    }

    fun onScreen(screen: ScreenSnapshot, isWindowStateChanged: Boolean = true) {
        if (finished || phase == Phase.IDLE) return
        if (!acceptNavigationEvidence(screen, isWindowStateChanged)) return
        when (phase) {
            Phase.NAVIGATING,
            Phase.EXPECT_STORAGE,
            -> {
                // A dialog is never scrolled and never treated as App info.
                if (screen.kind != ScreenKind.DIALOG) handleAppInfo(screen)
            }

            Phase.EXPECT_DIALOG -> {
                when (screen.kind) {
                    ScreenKind.DIALOG -> {
                        if (screen.dialogCacheOption != null) {
                            val app = current ?: return
                            if (press(app.packageName, screen.dialogCacheOption)) {
                                phase = Phase.VERIFYING
                                sawTargetScreenAfterPress = true
                                cacheClickFingerprint = screen.treeFingerprint
                                onDiagnostic("${app.packageName}: dialog cache option pressed; verifying")
                            } else {
                                record(CleanOutcome.FAILED, "Settings rejected the dialog click")
                            }
                        } else {
                            dialogSnapshots++
                            if (dialogSnapshots >= MAX_DIALOG_SNAPSHOTS) {
                                record(CleanOutcome.FAILED, "Settings dialog did not offer Clear cache")
                            }
                        }
                    }

                    else -> handleAppInfo(screen)
                }
            }

            Phase.VERIFYING -> verify(screen)
            Phase.IDLE -> Unit
        }
    }

    fun stop() {
        if (finished || phase == Phase.IDLE) return
        current?.let { app ->
            appendResult(app, CleanOutcome.CANCELLED, "Stopped before verification finished")
        }
        for (i in index + 1 until targets.size) {
            appendResult(targets[i], CleanOutcome.CANCELLED, "Stopped by user")
        }
        current = null
        phase = Phase.IDLE
        finish()
    }

    /**
     * A navigation press must not be judged from a stale CONTENT_CHANGED event.
     * Most Settings builds send WINDOW_STATE_CHANGED, but a vendor may keep the
     * same activity and only swap fragments. In that case a visible cache/dialog
     * control is enough proof that the new screen is live.
     */
    private fun acceptNavigationEvidence(
        screen: ScreenSnapshot,
        isWindowStateChanged: Boolean,
    ): Boolean {
        if (!awaitingWindowChange) return true
        if (isWindowStateChanged) {
            awaitingWindowChange = false
            return true
        }
        // The shortcut applies only to a navigation we just pressed. While
        // opening a new app, a stale Storage screen from the previous app must
        // still be ignored until a real window change arrives.
        if (
            (phase == Phase.EXPECT_STORAGE || phase == Phase.EXPECT_DIALOG) &&
            (
                screen.clearCache != null ||
                    screen.disabledClearCache != null ||
                    screen.dialogCacheOption != null
                )
        ) {
            awaitingWindowChange = false
            return true
        }
        return false
    }

    private fun handleAppInfo(screen: ScreenSnapshot) {
        val app = current ?: return
        when {
            screen.clearCache != null -> {
                if (press(app.packageName, screen.clearCache)) {
                    phase = Phase.VERIFYING
                    // The button was matched and pressed on a cache screen. Any
                    // later fresh App info frame is valid completion evidence;
                    // the fingerprint guard below rejects a stale one.
                    sawTargetScreenAfterPress = true
                    cacheClickFingerprint = screen.treeFingerprint
                    onDiagnostic("${app.packageName}: Clear cache pressed; verifying")
                } else {
                    record(CleanOutcome.FAILED, "Settings rejected the Clear cache click")
                }
            }

            screen.disabledClearCache != null -> {
                record(CleanOutcome.SKIPPED, "Clear cache is already disabled")
            }

            !entryPressed && screen.storageEntry != null -> {
                if (press(app.packageName, screen.storageEntry)) {
                    entryPressed = true
                    preNavigationFingerprint = screen.treeFingerprint
                    awaitingWindowChange = true
                    phase = Phase.EXPECT_STORAGE
                    onDiagnostic("${app.packageName}: Storage entry pressed")
                } else {
                    record(CleanOutcome.FAILED, "Settings rejected the Storage entry")
                }
            }

            !entryPressed && screen.clearDataEntry != null -> {
                if (press(app.packageName, screen.clearDataEntry)) {
                    entryPressed = true
                    preNavigationFingerprint = screen.treeFingerprint
                    awaitingWindowChange = true
                    phase = Phase.EXPECT_DIALOG
                    onDiagnostic("${app.packageName}: Clear data entry opened; looking for cache option")
                } else {
                    record(CleanOutcome.FAILED, "Settings rejected the Clear data entry")
                }
            }

            else -> requestSeek(screen)
        }
    }

    /**
     * One scroll per changed Settings tree, not per accessibility event.
     * Android emits several CONTENT_CHANGED callbacks for a single scroll, so
     * treating each one as a new attempt exhausts the bound before the UI has
     * actually moved.
     */
    private fun requestSeek(screen: ScreenSnapshot) {
        if (screen.kind == ScreenKind.DIALOG) return
        val app = current ?: return
        // A rejected scroll usually means the list reached its end. The tree at
        // that point can already contain the target, so fail only if the next
        // event still has nothing safe to press.
        if (seekExhausted) {
            record(
                CleanOutcome.FAILED,
                "Storage or Clear cache was not visible before Settings stopped scrolling",
            )
            return
        }
        if (screen.treeFingerprint == lastSeekFingerprint) return
        lastSeekFingerprint = screen.treeFingerprint
        if (seekAttempts >= MAX_SEEK_ATTEMPTS) {
            record(
                CleanOutcome.FAILED,
                "Storage or Clear cache was not visible after $MAX_SEEK_ATTEMPTS scrolls",
            )
            return
        }
        seekAttempts++
        if (!seek(app.packageName)) seekExhausted = true
    }

    private fun verify(screen: ScreenSnapshot) {
        val app = current ?: return
        if (screen.kind == ScreenKind.STORAGE || screen.kind == ScreenKind.DIALOG) {
            sawTargetScreenAfterPress = true
        }

        val after = cacheSize.cacheBytes(app.packageName)
        val base = baseline
        val trace = { reason: String ->
            "verify ${app.packageName}: baseline=${base ?: "unknown"} " +
                "after=${after ?: "unknown"} disabled=${screen.disabledClearCache != null} " +
                "kind=${screen.kind} -> $reason"
        }

        if (screen.disabledClearCache != null && screen.clearCache == null) {
            record(
                CleanOutcome.CLEANED,
                "Clear cache became disabled after the press",
                trace("CLEANED (disabled control)"),
            )
            return
        }

        if (base != null && after != null && after < base) {
            record(
                CleanOutcome.CLEANED,
                "Cache size dropped from $base to $after bytes",
                trace("CLEANED (size drop)"),
            )
            return
        }

        // A fresh App info frame is valid proof only when it cannot be the frame
        // we saw before entering Storage or the frame we clicked Clear cache on.
        // This keeps the old App-info shortcut useful without accepting a stale
        // transition event as completion.
        val freshAppInfo = screen.kind == ScreenKind.APP_INFO &&
            screen.treeFingerprint != preNavigationFingerprint &&
            screen.treeFingerprint != cacheClickFingerprint
        if (sawTargetScreenAfterPress && freshAppInfo) {
            record(
                CleanOutcome.CLEANED,
                "Settings returned to App info after the press",
                trace("CLEANED (fresh App info)"),
            )
        }
    }

    /** Publishes what the user should see right now, before Settings answers. */
    private fun publishStatus() {
        val app = current ?: return
        onStatus(CleanupStatus(index + 1, targets.size, app.label, "Cleaning cache"))
    }

    private fun appendResult(
        app: InstalledApp,
        outcome: CleanOutcome,
        detail: String,
    ): CleanResult {
        val result = CleanResult(app.packageName, app.label, outcome, detail)
        results += result
        onProgress(result)
        return result
    }

    private fun record(
        outcome: CleanOutcome,
        detail: String,
        diagnostic: String? = null,
    ) {
        val app = current ?: return
        onDiagnostic(diagnostic ?: "$outcome ${app.packageName}: $detail")
        appendResult(app, outcome, detail)
        current = null
        phase = Phase.IDLE
        index++
        advance()
    }

    private fun advance() {
        if (index >= targets.size) {
            finish()
            return
        }
        val app = targets[index]
        current = app
        baseline = cacheSize.cacheBytes(app.packageName)
        sawTargetScreenAfterPress = false
        preNavigationFingerprint = null
        cacheClickFingerprint = null
        entryPressed = false
        seekAttempts = 0
        seekExhausted = false
        dialogSnapshots = 0
        lastSeekFingerprint = null
        awaitingWindowChange = true
        phase = Phase.NAVIGATING
        // One stable line per app. Fast apps must not turn the overlay into a
        // phase ticker; detailed transitions go to Diagnostics instead.
        publishStatus()
        if (!openAppInfo(app.packageName)) {
            record(CleanOutcome.FAILED, "Could not open App info for ${app.packageName}")
        }
    }

    private fun finish() {
        if (finished) return
        finished = true
        phase = Phase.IDLE
        onFinished(results.toList())
    }

    private companion object {
        const val MAX_SEEK_ATTEMPTS = 6
        const val MAX_DIALOG_SNAPSHOTS = 3
    }
}
