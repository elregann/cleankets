package com.cleankets.app.accessibility

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** RED tests for turning a raw Settings tree into a small, decision-ready snapshot. */
class ScreenClassifierTest {

    @Test
    fun `storage screen exposes enabled clear cache`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    id = "com.android.settings:id/clear_cache_button",
                    text = "Clear cache",
                    isClickable = true,
                ),
            ),
        )

        val screen = ScreenClassifier.classify(UiTree(root))

        assertEquals(ScreenKind.STORAGE, screen.kind)
        assertNotNull(screen.clearCache)
        assertNull(screen.disabledClearCache)
    }

    @Test
    fun `app info screen exposes storage entry and clear data entry`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(path = listOf(0), text = "Storage & cache", isClickable = true),
                node(path = listOf(1), text = "Clear data", isClickable = true),
            ),
        )

        val screen = ScreenClassifier.classify(UiTree(root))

        assertEquals(ScreenKind.APP_INFO, screen.kind)
        assertEquals(listOf(0), screen.storageEntry?.path)
        assertEquals(listOf(1), screen.clearDataEntry?.path)
    }

    @Test
    fun `disabled clear cache is not treated as an enabled control`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    text = "Clear cache",
                    isClickable = true,
                    isEnabled = false,
                ),
            ),
        )

        val screen = ScreenClassifier.classify(UiTree(root))

        assertNull(screen.clearCache)
        assertNotNull(screen.disabledClearCache)
    }

    @Test
    fun `storage entry described only by content description still classifies app info`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    contentDescription = "Storage and cache",
                    isClickable = true,
                ),
            ),
        )

        val screen = ScreenClassifier.classify(UiTree(root))

        assertEquals(ScreenKind.APP_INFO, screen.kind)
        assertEquals(listOf(0), screen.storageEntry?.path)
    }

    private fun node(
        path: List<Int>,
        id: String? = null,
        text: String? = null,
        contentDescription: String? = null,
        isClickable: Boolean = false,
        isEnabled: Boolean = true,
        children: List<UiNode> = emptyList(),
    ): UiNode = UiNode(
        id = id,
        text = text,
        contentDescription = contentDescription,
        isClickable = isClickable,
        isEnabled = isEnabled,
        path = path,
        children = children,
    )
}
