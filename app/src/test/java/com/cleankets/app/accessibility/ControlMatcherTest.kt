package com.cleankets.app.accessibility

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * RED tests: these describe the safety contract before any matcher exists.
 * A wrong click here can delete user data, so the rules are written first.
 */
class ControlMatcherTest {

    @Test
    fun `clear cache is found by view id even without text`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    id = "com.android.settings:id/clear_cache_button",
                    isClickable = true,
                ),
            ),
        )

        assertEquals(listOf(0), ControlMatcher.findClearCache(UiTree(root))?.path)
    }

    @Test
    fun `generic action with clear cache label climbs to clickable parent`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    id = "com.android.settings:id/action2",
                    isClickable = true,
                    children = listOf(node(path = listOf(0, 0), text = "Clear cache")),
                ),
            ),
        )

        assertEquals(listOf(0), ControlMatcher.findClearCache(UiTree(root))?.path)
    }

    @Test
    fun `parent containing clear data is rejected for cache path`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    isClickable = true,
                    children = listOf(
                        node(path = listOf(0, 0), text = "Clear cache"),
                        node(path = listOf(0, 1), text = "Clear data"),
                    ),
                ),
            ),
        )

        assertNull(ControlMatcher.findClearCache(UiTree(root)))
    }

    @Test
    fun `disabled clear cache never resolves to a clickable ancestor`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    id = "com.android.settings:id/action2",
                    isClickable = true,
                    children = listOf(
                        node(path = listOf(0, 0), text = "Clear cache", isEnabled = false),
                    ),
                ),
            ),
        )

        assertNull(ControlMatcher.findClearCache(UiTree(root)))
    }

    @Test
    fun `clear data entry itself is still discoverable`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(path = listOf(0), text = "Clear data", isClickable = true),
            ),
        )

        assertEquals(listOf(0), ControlMatcher.findClearDataButton(UiTree(root))?.path)
    }

    @Test
    fun `storage entry is found through content description`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    contentDescription = "Storage & cache",
                    isClickable = true,
                ),
            ),
        )

        assertEquals(listOf(0), ControlMatcher.findStorageEntry(UiTree(root))?.path)
    }

    @Test
    fun `storage entry tolerates a trailing cache size`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(path = listOf(0), text = "Storage & cache, 186 MB", isClickable = true),
            ),
        )

        assertEquals(listOf(0), ControlMatcher.findStorageEntry(UiTree(root))?.path)
    }

    @Test
    fun `storage entry climbs from a plain label without a view id`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    isClickable = true,
                    children = listOf(
                        node(path = listOf(0, 0), text = "Storage & cache"),
                    ),
                ),
            ),
        )

        assertEquals(listOf(0), ControlMatcher.findStorageEntry(UiTree(root))?.path)
    }

    @Test
    fun `storage entry survives a sibling clear data button in the same row`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    isClickable = true,
                    children = listOf(
                        node(path = listOf(0, 0), id = "android:id/title", text = "Storage & cache"),
                        node(path = listOf(0, 1), text = "Clear data", isClickable = true),
                    ),
                ),
            ),
        )

        assertEquals(listOf(0), ControlMatcher.findStorageEntry(UiTree(root))?.path)
    }

    @Test
    fun `storage entry is still rejected when force stop shares the row`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    isClickable = true,
                    children = listOf(
                        node(path = listOf(0, 0), id = "android:id/title", text = "Storage & cache"),
                        node(path = listOf(0, 1), text = "Force stop", isClickable = true),
                    ),
                ),
            ),
        )

        assertNull(ControlMatcher.findStorageEntry(UiTree(root)))
    }

    @Test
    fun `dialog cache option is found under a Clear data dialog title`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    isClickable = true,
                    children = listOf(
                        node(path = listOf(0, 0), text = "Clear data"),
                        node(path = listOf(0, 1), id = "android:id/title", text = "Clear cache"),
                    ),
                ),
            ),
        )

        assertEquals(listOf(0), ControlMatcher.findDialogCacheOption(UiTree(root))?.path)
    }

    @Test
    fun `destructive label with storage content description is never a storage entry`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    text = "Clear all data",
                    contentDescription = "Storage",
                    isClickable = true,
                ),
            ),
        )

        assertNull(ControlMatcher.findStorageEntry(UiTree(root)))
    }

    @Test
    fun `destructive controls never match a cache control`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(path = listOf(0), text = "Force stop", isClickable = true),
                node(path = listOf(1), text = "Clear all data", isClickable = true),
                node(path = listOf(2), text = "Uninstall", isClickable = true),
            ),
        )
        val tree = UiTree(root)

        assertNull(ControlMatcher.findClearCache(tree))
        assertNull(ControlMatcher.findDialogCacheOption(tree))
    }

    @Test
    fun `combined clear data and cache control is never a cache target`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(path = listOf(0), text = "Clear data and cache", isClickable = true),
                node(path = listOf(1), text = "Clear cache and data", isClickable = true),
            ),
        )
        val tree = UiTree(root)

        assertNull(ControlMatcher.findClearCache(tree))
        assertNull(ControlMatcher.findClearDataButton(tree))
        assertNull(ControlMatcher.findDialogCacheOption(tree))
    }

    @Test
    fun `indonesian cache-then-data labels are never treated as clear cache`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(path = listOf(0), text = "Hapus cache dan data", isClickable = true),
                node(path = listOf(1), text = "Bersihkan cache dan data", isClickable = true),
                node(path = listOf(2), text = "Hapus cache & data", isClickable = true),
            ),
        )
        val tree = UiTree(root)

        assertNull(ControlMatcher.findClearCache(tree))
        assertNull(ControlMatcher.findClearDataButton(tree))
        assertNull(ControlMatcher.findDialogCacheOption(tree))
    }

    @Test
    fun `any label mentioning both cache and data is rejected as destructive`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(path = listOf(0), text = "Clear cache and user data", isClickable = true),
                node(path = listOf(1), text = "Hapus data cache aplikasi", isClickable = true),
            ),
        )
        val tree = UiTree(root)

        assertNull(ControlMatcher.findClearCache(tree))
        assertNull(ControlMatcher.findDialogCacheOption(tree))
    }

    @Test
    fun `dialog cache option matches but clear all data does not`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(path = listOf(0), text = "Clear all data", isClickable = true),
                node(path = listOf(1), text = "Clear cache", isClickable = true),
            ),
        )

        assertEquals(listOf(1), ControlMatcher.findDialogCacheOption(UiTree(root))?.path)
    }

    @Test
    fun `clear cache without a click action is never returned`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    id = "com.android.settings:id/clear_cache_button",
                    isClickable = true,
                    acceptsClick = false,
                ),
            ),
        )

        assertNull(ControlMatcher.findClearCache(UiTree(root)))
    }

    @Test
    fun `storage entry without a click action is never returned`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    text = "Storage & cache",
                    isClickable = true,
                    acceptsClick = false,
                ),
            ),
        )

        assertNull(ControlMatcher.findStorageEntry(UiTree(root)))
    }

    @Test
    fun `disabled clear cache is detected even when it is not clickable`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    id = "com.android.settings:id/clear_cache_button",
                    text = "Clear cache",
                    isClickable = false,
                    isEnabled = false,
                ),
            ),
        )

        val disabled = ControlMatcher.findDisabledClearCache(UiTree(root))
        assertEquals(listOf(0), disabled?.path)
    }

    @Test
    fun `fresh tree rematch follows a moved path with the same identity`() {
        val original = node(
            path = listOf(0),
            id = "com.android.settings:id/clear_cache_button",
            text = "Clear cache",
            isClickable = true,
        )
        val freshRoot = node(
            path = emptyList(),
            children = listOf(
                node(path = listOf(0), text = "Storage & cache", isClickable = true),
                node(
                    path = listOf(1),
                    id = "com.android.settings:id/clear_cache_button",
                    text = "Clear cache",
                    isClickable = true,
                ),
            ),
        )

        assertEquals(
            listOf(1),
            ControlMatcher.findClickableMatch(UiTree(freshRoot), original)?.path,
        )
    }

    @Test
    fun `unusable storage label does not hide the safe storage row behind it`() {
        val root = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    isClickable = false,
                    children = listOf(
                        node(path = listOf(0, 0), text = "Storage"),
                        node(path = listOf(0, 1), text = "Force stop", isClickable = true),
                    ),
                ),
                node(
                    path = listOf(1),
                    isClickable = true,
                    children = listOf(node(path = listOf(1, 0), text = "Storage & cache")),
                ),
            ),
        )

        assertEquals(listOf(1), ControlMatcher.findStorageEntry(UiTree(root))?.path)
    }

    @Test
    fun `fresh rematch recognizes an unlabeled clickable ancestor by its child label`() {
        val expected = node(
            path = listOf(0),
            isClickable = true,
            children = listOf(node(path = listOf(0, 0), text = "Storage & cache")),
        )
        val freshRoot = node(
            path = emptyList(),
            children = listOf(
                node(
                    path = listOf(0),
                    isClickable = true,
                    children = listOf(node(path = listOf(0, 0), text = "Storage & cache, 180 MB")),
                ),
            ),
        )
        val tree = UiTree(freshRoot)

        assertEquals(listOf(0), ControlMatcher.findClickableMatch(tree, expected)?.path)
    }

    private fun node(
        path: List<Int>,
        id: String? = null,
        text: String? = null,
        contentDescription: String? = null,
        className: String? = null,
        isClickable: Boolean = false,
        isEnabled: Boolean = true,
        acceptsClick: Boolean = isClickable && isEnabled,
        children: List<UiNode> = emptyList(),
    ): UiNode = UiNode(
        id = id,
        text = text,
        contentDescription = contentDescription,
        className = className,
        isClickable = isClickable,
        isEnabled = isEnabled,
        acceptsClick = acceptsClick,
        path = path,
        children = children,
    )
}
