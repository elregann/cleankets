package com.cleankets.app.accessibility

import com.cleankets.app.core.CleanOutcome
import com.cleankets.app.core.CleanResult
import com.cleankets.app.data.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RED tests for the event-driven cleanup state machine.
 *
 * No test uses a fixed delay: completion must be observed from Settings state
 * or from a real cache-size change. That is the contract the implementation
 * has to satisfy.
 */
class CleanupEngineTest {

    private val appA = InstalledApp(packageName = "com.a", label = "App A")
    private val appB = InstalledApp(packageName = "com.b", label = "App B")

    @Test
    fun `storage path clears both apps only after verification`() {
        val opened = mutableListOf<String>()
        val pressed = mutableListOf<String>()
        val results = mutableListOf<CleanResult>()
        var finished: List<CleanResult>? = null
        val engine = newEngine(
            opened = opened,
            pressed = pressed,
            results = results,
            sizes = FakeCacheSize(mapOf("com.a" to 100L, "com.b" to 50L)),
            onFinished = { finished = it },
        )

        engine.start(listOf(appA, appB))
        assertEquals(listOf("com.a"), opened)

        engine.onScreen(appInfo())
        assertEquals(listOf("com.a:0"), pressed)

        engine.onScreen(storage(enabled = true))
        assertEquals(listOf("com.a:0", "com.a:2"), pressed)

        engine.onScreen(storage(enabled = false))
        assertEquals(listOf("com.a", "com.b"), opened)
        assertEquals(CleanOutcome.CLEANED, results.single().outcome)

        engine.onScreen(appInfo())
        engine.onScreen(storage(enabled = true))
        engine.onScreen(storage(enabled = false))

        assertEquals(listOf("com.a:0", "com.a:2", "com.b:0", "com.b:2"), pressed)
        assertEquals(2, results.size)
        assertEquals(CleanOutcome.CLEANED, results[1].outcome)
        assertNotNull(finished)
        assertEquals(2, finished!!.size)
    }

    @Test
    fun `engine does not treat the last app differently from the first`() {
        val opened = mutableListOf<String>()
        val pressed = mutableListOf<String>()
        val results = mutableListOf<CleanResult>()
        val engine = newEngine(
            opened = opened,
            pressed = pressed,
            results = results,
            sizes = FakeCacheSize(mapOf("com.a" to 100L, "com.b" to 50L)),
            onFinished = {},
        )

        engine.start(listOf(appA, appB))
        engine.onScreen(appInfo(treeFingerprint = "a-app-info"))
        engine.onScreen(storage(enabled = true).copy(treeFingerprint = "a-storage"))
        engine.onScreen(storage(enabled = false).copy(treeFingerprint = "a-cleared"))

        engine.onScreen(appInfo(treeFingerprint = "b-app-info"), isWindowStateChanged = true)
        engine.onScreen(storage(enabled = true).copy(treeFingerprint = "b-storage"))
        engine.onScreen(storage(enabled = false).copy(treeFingerprint = "b-cleared"))

        assertEquals(listOf("com.a", "com.b"), opened)
        assertEquals(
            listOf("com.a:0", "com.a:2", "com.b:0", "com.b:2"),
            pressed,
        )
        assertEquals(listOf(CleanOutcome.CLEANED, CleanOutcome.CLEANED), results.map { it.outcome })
    }

    @Test
    fun `fresh app info after a cache click verifies the last app`() {
        val diagnostics = mutableListOf<String>()
        val results = mutableListOf<CleanResult>()
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = mutableListOf(),
            results = results,
            sizes = FakeCacheSize(mapOf("com.b" to 50L)),
            onFinished = {},
            onDiagnostic = { diagnostics += it },
        )

        engine.start(listOf(appB))
        engine.onScreen(appInfo(treeFingerprint = "app-info-before"))
        engine.onScreen(storage(enabled = true).copy(treeFingerprint = "storage-before"))
        engine.onScreen(appInfo(treeFingerprint = "app-info-after"), isWindowStateChanged = false)

        assertEquals(CleanOutcome.CLEANED, results.single().outcome)
        assertTrue(diagnostics.any { it.contains("verify com.b") && it.contains("baseline=50") })
    }

    @Test
    fun `stale app info frame after a cache click is never accepted`() {
        val results = mutableListOf<CleanResult>()
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = mutableListOf(),
            results = results,
            sizes = FakeCacheSize(mapOf("com.a" to 100L)),
            onFinished = {},
        )

        engine.start(listOf(appA))
        engine.onScreen(appInfo(treeFingerprint = "app-info-before"))
        engine.onScreen(storage(enabled = true).copy(treeFingerprint = "storage-before"))
        engine.onScreen(appInfo(treeFingerprint = "app-info-before"), isWindowStateChanged = false)

        assertTrue(results.isEmpty())
    }

    @Test
    fun `clear data dialog path presses only the cache option`() {
        val opened = mutableListOf<String>()
        val pressed = mutableListOf<String>()
        val results = mutableListOf<CleanResult>()
        val engine = newEngine(
            opened = opened,
            pressed = pressed,
            results = results,
            sizes = FakeCacheSize(mapOf("com.a" to 100L)),
            onFinished = {},
        )

        engine.start(listOf(appA))
        engine.onScreen(appInfo(withStorage = false))
        assertEquals(listOf("com.a:1"), pressed)

        engine.onScreen(dialog())
        assertEquals(listOf("com.a:1", "com.a:3"), pressed)

        engine.onScreen(storage(enabled = false))
        assertEquals(CleanOutcome.CLEANED, results.single().outcome)
    }

    @Test
    fun `unchanged settings state never reports success`() {
        val results = mutableListOf<CleanResult>()
        var finished: List<CleanResult>? = null
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = mutableListOf(),
            results = results,
            sizes = FakeCacheSize(mapOf("com.a" to 100L)),
            onFinished = { finished = it },
        )

        engine.start(listOf(appA))
        engine.onScreen(appInfo())
        engine.onScreen(storage(enabled = true))
        repeat(4) { engine.onScreen(storage(enabled = true)) }

        assertTrue(results.isEmpty())
        assertNull(finished)
    }

    @Test
    fun `cache size drop verifies success even when ui stays unchanged`() {
        val results = mutableListOf<CleanResult>()
        val sizes = FakeCacheSize(mapOf("com.a" to 100L))
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = mutableListOf(),
            results = results,
            sizes = sizes,
            onFinished = {},
        )

        engine.start(listOf(appA))
        engine.onScreen(appInfo())
        engine.onScreen(storage(enabled = true))
        sizes.sizes["com.a"] = 10L
        engine.onScreen(storage(enabled = true))

        assertEquals(CleanOutcome.CLEANED, results.single().outcome)
    }

    @Test
    fun `stop cancels current and remaining apps`() {
        val results = mutableListOf<CleanResult>()
        var finished: List<CleanResult>? = null
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = mutableListOf(),
            results = results,
            sizes = FakeCacheSize(emptyMap()),
            onFinished = { finished = it },
        )

        engine.start(listOf(appA, appB))
        engine.stop()

        assertEquals(2, results.size)
        assertTrue(results.all { it.outcome == CleanOutcome.CANCELLED })
        assertNotNull(finished)
    }

    @Test
    fun `off screen storage entry is reached by a bounded scroll then cleared`() {
        val scrolled = mutableListOf<String>()
        val pressed = mutableListOf<String>()
        val results = mutableListOf<CleanResult>()
        var finished: List<CleanResult>? = null
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = pressed,
            results = results,
            sizes = FakeCacheSize(mapOf("com.a" to 100L)),
            onFinished = { finished = it },
            scroll = { packageName -> scrolled += packageName; true },
        )

        engine.start(listOf(appA))
        engine.onScreen(appInfoEmpty())

        assertEquals(listOf("com.a"), scrolled)
        assertTrue(pressed.isEmpty())

        engine.onScreen(appInfo())
        engine.onScreen(storage(enabled = true))
        engine.onScreen(storage(enabled = false))

        assertEquals(listOf("com.a:0", "com.a:2"), pressed)
        assertEquals(CleanOutcome.CLEANED, results.single().outcome)
        assertNotNull(finished)
    }

    @Test
    fun `scroll attempts are bounded and reported instead of hanging`() {
        val scrolled = mutableListOf<String>()
        val results = mutableListOf<CleanResult>()
        var finished: List<CleanResult>? = null
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = mutableListOf(),
            results = results,
            sizes = FakeCacheSize(emptyMap()),
            onFinished = { finished = it },
            scroll = { packageName -> scrolled += packageName; true },
        )

        engine.start(listOf(appA))
        repeat(7) { attempt -> engine.onScreen(appInfoEmpty(attempt)) }

        assertEquals(6, scrolled.size)
        assertEquals(CleanOutcome.FAILED, results.single().outcome)
        assertNotNull(finished)
    }

    @Test
    fun `stale content event from previous app is ignored until a window change`() {
        val pressed = mutableListOf<String>()
        val results = mutableListOf<CleanResult>()
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = pressed,
            results = results,
            sizes = FakeCacheSize(mapOf("com.a" to 100L, "com.b" to 50L)),
            onFinished = {},
        )
        val finishedScreen = storage(enabled = false)

        engine.start(listOf(appA, appB))
        engine.onScreen(appInfo())
        engine.onScreen(storage(enabled = true))
        engine.onScreen(finishedScreen)

        assertEquals(listOf("com.a:0", "com.a:2"), pressed)
        assertEquals(1, results.size)
        assertEquals("com.a", results.single().packageName)

        // Settings can still emit events from app A after Cleankets has already
        // moved on to app B. A content event must never be treated as app B.
        engine.onScreen(finishedScreen, isWindowStateChanged = false)

        assertEquals(listOf("com.a:0", "com.a:2"), pressed)
        assertEquals(1, results.size)

        // A real window change proves the new app's Settings screen is live.
        engine.onScreen(appInfo(treeFingerprint = "app-b"), isWindowStateChanged = true)

        assertEquals(listOf("com.a:0", "com.a:2", "com.b:0"), pressed)
    }

    @Test
    fun `stale content event after storage entry never consumes a seek`() {
        val scrolled = mutableListOf<String>()
        val pressed = mutableListOf<String>()
        val results = mutableListOf<CleanResult>()
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = pressed,
            results = results,
            sizes = FakeCacheSize(mapOf("com.a" to 100L)),
            onFinished = {},
            scroll = { packageName -> scrolled += packageName; true },
        )

        engine.start(listOf(appA))
        engine.onScreen(appInfo(), isWindowStateChanged = true)
        assertEquals(listOf("com.a:0"), pressed)

        // Settings can emit one more CONTENT_CHANGED from App info right after
        // the Storage row was pressed. It must not be mistaken for "the Storage
        // page has no scrollable area".
        engine.onScreen(appInfo(treeFingerprint = "stale-app-info"), isWindowStateChanged = false)
        assertTrue(scrolled.isEmpty())
        assertTrue(results.isEmpty())

        // A vendor may open Storage without WINDOW_STATE_CHANGED. As soon as the
        // visible tree contains the cache button, that event is authoritative.
        engine.onScreen(storage(enabled = true), isWindowStateChanged = false)
        assertEquals(listOf("com.a:0", "com.a:2"), pressed)
        assertTrue(scrolled.isEmpty())

        engine.onScreen(storage(enabled = false), isWindowStateChanged = false)
        assertEquals(CleanOutcome.CLEANED, results.single().outcome)
    }

    @Test
    fun `storage entry waits for window change when no cache button is visible yet`() {
        val scrolled = mutableListOf<String>()
        val pressed = mutableListOf<String>()
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = pressed,
            results = mutableListOf(),
            sizes = FakeCacheSize(mapOf("com.a" to 100L)),
            onFinished = {},
            scroll = { packageName -> scrolled += packageName; true },
        )

        engine.start(listOf(appA))
        engine.onScreen(appInfo(), isWindowStateChanged = true)
        engine.onScreen(appInfoEmpty(), isWindowStateChanged = false)

        assertTrue(scrolled.isEmpty())
        assertEquals(listOf("com.a:0"), pressed)

        engine.onScreen(appInfoEmpty(), isWindowStateChanged = true)
        assertEquals(listOf("com.a"), scrolled)
    }

    @Test
    fun `overlay status stays stable while one app is cleaned`() {
        val statuses = mutableListOf<CleanupStatus>()
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = mutableListOf(),
            results = mutableListOf(),
            sizes = FakeCacheSize(mapOf("com.a" to 100L, "com.b" to 50L)),
            onFinished = {},
            statuses = statuses,
        )

        engine.start(listOf(appA, appB))
        engine.onScreen(appInfo())
        engine.onScreen(storage(enabled = true))
        engine.onScreen(storage(enabled = false))

        engine.onScreen(appInfo(treeFingerprint = "app-b"), isWindowStateChanged = true)
        engine.onScreen(storage(enabled = true))
        engine.onScreen(storage(enabled = false))

        // Fast apps must not turn the overlay into a flickering phase ticker.
        // One stable line per app is readable; phase detail belongs in logs.
        assertEquals(
            listOf(
                CleanupStatus(1, 2, "App A", "Cleaning cache"),
                CleanupStatus(2, 2, "App B", "Cleaning cache"),
            ),
            statuses,
        )
    }

    @Test
    fun `overlay label includes progress app and message`() {
        val status = CleanupStatus(
            current = 1,
            total = 20,
            label = "Brave",
            message = "Cleaning cache",
        )

        assertEquals("Cleankets 1/20\nBrave\nCleaning cache", overlayLabel(status))
    }

    @Test
    fun `repeated identical settings snapshots do not consume scroll attempts`() {
        val scrolled = mutableListOf<String>()
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = mutableListOf(),
            results = mutableListOf(),
            sizes = FakeCacheSize(emptyMap()),
            onFinished = {},
            scroll = { packageName -> scrolled += packageName; true },
        )

        engine.start(listOf(appA))
        engine.onScreen(appInfoEmpty(0))

        assertEquals(listOf("com.a"), scrolled)

        // One scroll produces several CONTENT_CHANGED events with the same tree.
        // Only a different tree may authorize the next scroll.
        engine.onScreen(appInfoEmpty(0), isWindowStateChanged = false)
        engine.onScreen(appInfoEmpty(0), isWindowStateChanged = false)

        assertEquals(listOf("com.a"), scrolled)

        engine.onScreen(appInfoEmpty(1), isWindowStateChanged = false)

        assertEquals(listOf("com.a", "com.a"), scrolled)
    }

    @Test
    fun `dialog is never scrolled and seeking resumes after it closes`() {
        val scrolled = mutableListOf<String>()
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = mutableListOf(),
            results = mutableListOf(),
            sizes = FakeCacheSize(emptyMap()),
            onFinished = {},
            scroll = { packageName -> scrolled += packageName; true },
        )

        engine.start(listOf(appA))
        engine.onScreen(dialog())
        assertTrue(scrolled.isEmpty())

        engine.onScreen(appInfoEmpty())
        assertEquals(listOf("com.a"), scrolled)
    }

    @Test
    fun `storage entry is pressed only once per app`() {
        val scrolled = mutableListOf<String>()
        val pressed = mutableListOf<String>()
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = pressed,
            results = mutableListOf(),
            sizes = FakeCacheSize(emptyMap()),
            onFinished = {},
            scroll = { packageName -> scrolled += packageName; true },
        )

        engine.start(listOf(appA))
        engine.onScreen(appInfo())
        engine.onScreen(appInfo())

        assertEquals(listOf("com.a:0"), pressed)
        assertEquals(listOf("com.a"), scrolled)
    }

    @Test
    fun `clear data entry is pressed only once per app`() {
        val scrolled = mutableListOf<String>()
        val pressed = mutableListOf<String>()
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = pressed,
            results = mutableListOf(),
            sizes = FakeCacheSize(emptyMap()),
            onFinished = {},
            scroll = { packageName -> scrolled += packageName; true },
        )

        engine.start(listOf(appA))
        engine.onScreen(appInfo(withStorage = false))
        engine.onScreen(appInfo(withStorage = false))

        assertEquals(listOf("com.a:1"), pressed)
        assertEquals(listOf("com.a"), scrolled)
    }

    @Test
    fun `rejected scroll waits for one more event before reporting failure`() {
        val scrolled = mutableListOf<String>()
        val pressed = mutableListOf<String>()
        val results = mutableListOf<CleanResult>()
        var attempts = 0
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = pressed,
            results = results,
            sizes = FakeCacheSize(mapOf("com.a" to 100L)),
            onFinished = {},
            scroll = {
                attempts++
                scrolled += it
                attempts == 1
            },
        )

        engine.start(listOf(appA))
        engine.onScreen(appInfoEmpty(0), isWindowStateChanged = true)
        engine.onScreen(appInfoEmpty(1), isWindowStateChanged = false)

        // ACTION_SCROLL_FORWARD can be advertised but rejected once the list is
        // at its end. The tree may already show the row we need, so give that
        // final state one chance before declaring failure.
        assertTrue(results.isEmpty())
        assertTrue(scrolled.size == 2)

        engine.onScreen(appInfo(), isWindowStateChanged = false)
        assertEquals(listOf("com.a:0"), pressed)
        assertTrue(results.isEmpty())

        engine.onScreen(storage(enabled = true), isWindowStateChanged = false)
        engine.onScreen(storage(enabled = false), isWindowStateChanged = false)
        assertEquals(CleanOutcome.CLEANED, results.single().outcome)
    }

    @Test
    fun `exhausted scroll with no target is reported on the next event`() {
        val results = mutableListOf<CleanResult>()
        var attempts = 0
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = mutableListOf(),
            results = results,
            sizes = FakeCacheSize(emptyMap()),
            onFinished = {},
            scroll = { attempts++; attempts == 1 },
        )

        engine.start(listOf(appA))
        engine.onScreen(appInfoEmpty(0), isWindowStateChanged = true)
        engine.onScreen(appInfoEmpty(1), isWindowStateChanged = false)
        assertTrue(results.isEmpty())

        engine.onScreen(appInfoEmpty(2), isWindowStateChanged = false)
        assertEquals(CleanOutcome.FAILED, results.single().outcome)
    }

    @Test
    fun `failed scroll is reported instead of waiting for the watchdog`() {
        val results = mutableListOf<CleanResult>()
        var finished: List<CleanResult>? = null
        val engine = newEngine(
            opened = mutableListOf(),
            pressed = mutableListOf(),
            results = results,
            sizes = FakeCacheSize(emptyMap()),
            onFinished = { finished = it },
            scroll = { false },
        )

        engine.start(listOf(appA))
        engine.onScreen(appInfoEmpty())
        engine.onScreen(appInfoEmpty(1), isWindowStateChanged = false)

        assertEquals(CleanOutcome.FAILED, results.single().outcome)
        assertNotNull(finished)
    }

    private fun newEngine(
        opened: MutableList<String>,
        pressed: MutableList<String>,
        results: MutableList<CleanResult>,
        sizes: FakeCacheSize,
        onFinished: (List<CleanResult>) -> Unit,
        scroll: (String) -> Boolean = { true },
        statuses: MutableList<CleanupStatus> = mutableListOf(),
        onDiagnostic: (String) -> Unit = {},
    ): CleanupEngine = CleanupEngine(
        openAppInfo = { packageName ->
            opened += packageName
            true
        },
        press = { packageName, node ->
            pressed += "$packageName:${node.path.joinToString("/")}"
            true
        },
        cacheSize = sizes,
        seek = scroll,
        onProgress = { results += it },
        onFinished = onFinished,
        onStatus = { statuses += it },
        onDiagnostic = onDiagnostic,
    )

    private fun appInfo(
        withStorage: Boolean = true,
        treeFingerprint: String = "app-info",
    ): ScreenSnapshot = ScreenSnapshot(
        kind = ScreenKind.APP_INFO,
        clearCache = null,
        disabledClearCache = null,
        storageEntry = if (withStorage) {
            UiNode(path = listOf(0), text = "Storage & cache", isClickable = true)
        } else {
            null
        },
        clearDataEntry = UiNode(path = listOf(1), text = "Clear data", isClickable = true),
        dialogCacheOption = null,
        treeFingerprint = treeFingerprint,
    )

    private fun appInfoEmpty(attempt: Int = 0): ScreenSnapshot = ScreenSnapshot(
        kind = ScreenKind.APP_INFO,
        clearCache = null,
        disabledClearCache = null,
        storageEntry = null,
        clearDataEntry = null,
        dialogCacheOption = null,
        treeFingerprint = "empty-$attempt",
    )

    private fun storage(enabled: Boolean): ScreenSnapshot = ScreenSnapshot(
        kind = ScreenKind.STORAGE,
        clearCache = if (enabled) {
            UiNode(
                path = listOf(2),
                id = "com.android.settings:id/clear_cache_button",
                isClickable = true,
            )
        } else {
            null
        },
        disabledClearCache = if (enabled) {
            null
        } else {
            UiNode(path = listOf(2), text = "Clear cache", isClickable = true, isEnabled = false)
        },
        storageEntry = null,
        clearDataEntry = null,
        dialogCacheOption = null,
    )

    private fun dialog(): ScreenSnapshot = ScreenSnapshot(
        kind = ScreenKind.DIALOG,
        clearCache = null,
        disabledClearCache = null,
        storageEntry = null,
        clearDataEntry = null,
        dialogCacheOption = UiNode(path = listOf(3), text = "Clear cache", isClickable = true),
    )

    private class FakeCacheSize(
        initial: Map<String, Long>,
    ) : CacheSizeProvider {
        val sizes = initial.toMutableMap()
        override fun cacheBytes(packageName: String): Long? = sizes[packageName]
    }
}
