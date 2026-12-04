package com.cleankets.app.accessibility

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RED tests for the click-time safety gate.
 *
 * A matcher result is only a decision snapshot. Android can recycle or change a
 * node before the click, so the live node must still match the same identity and
 * must advertise ACTION_CLICK. Otherwise performAction() would return false and
 * the old code reported a vague "Settings rejected" failure.
 */
class ClickGuardTest {

    private val clearCache = UiNode(
        id = "com.android.settings:id/clear_cache_button",
        text = "Clear cache",
        path = listOf(0),
    )

    @Test
    fun `live node without ACTION_CLICK is rejected`() {
        val facts = facts(
            id = clearCache.id,
            text = clearCache.text,
            isClickable = true,
            hasClickAction = false,
        )

        assertFalse(ClickGuard.accepted(clearCache, facts))
    }

    @Test
    fun `disabled live node is rejected even with ACTION_CLICK`() {
        val facts = facts(
            id = clearCache.id,
            text = clearCache.text,
            isEnabled = false,
        )

        assertFalse(ClickGuard.accepted(clearCache, facts))
    }

    @Test
    fun `matching id and click action is accepted`() {
        val facts = facts(id = clearCache.id, text = clearCache.text)

        assertTrue(ClickGuard.accepted(clearCache, facts))
    }

    @Test
    fun `matching label is accepted when the vendor changed the view id`() {
        val facts = facts(id = "com.android.settings:id/button2", text = "Clear cache")

        assertTrue(ClickGuard.accepted(clearCache, facts))
    }

    @Test
    fun `clickable ancestor is accepted through its descendant label`() {
        val container = UiNode(
            text = null,
            contentDescription = null,
            isClickable = true,
            path = emptyList(),
            children = listOf(UiNode(text = "Clear cache", path = listOf(0))),
        )
        val facts = facts(id = "com.android.settings:id/button2", text = "Clear cache")

        assertTrue(ClickGuard.accepted(container, facts))
    }

    @Test
    fun `label with a changing size still matches the canonical phrase`() {
        val expected = UiNode(
            id = null,
            text = "Storage & cache, 186 MB",
            path = listOf(0),
            isClickable = true,
        )
        val facts = facts(
            id = "com.android.settings:id/storage",
            text = "Storage & cache, 180 MB",
        )

        assertTrue(ClickGuard.accepted(expected, facts))
    }

    @Test
    fun `different control identity is rejected`() {
        val facts = facts(id = "com.android.settings:id/button1", text = "Clear data")

        assertFalse(ClickGuard.accepted(clearCache, facts))
    }

    @Test
    fun `destructive label is rejected even when the id matches`() {
        val expected = UiNode(id = "com.android.settings:id/button1", text = "Clear cache", path = listOf(0))
        val facts = facts(id = expected.id, text = "Clear all data")

        assertFalse(ClickGuard.accepted(expected, facts))
    }

    @Test
    fun `unlabeled live ancestor is accepted through its descendant label`() {
        val expected = UiNode(
            id = null,
            text = null,
            contentDescription = null,
            isClickable = true,
            path = emptyList(),
            children = listOf(UiNode(text = "Storage & cache", path = listOf(0))),
        )
        val facts = facts(
            id = null,
            text = null,
            subtreeLabels = listOf("Storage & cache, 180 MB"),
        )

        assertTrue(ClickGuard.accepted(expected, facts))
    }

    @Test
    fun `destructive label in the live subtree rejects an otherwise matching id`() {
        val expected = UiNode(
            id = "com.android.settings:id/storage",
            isClickable = true,
            path = emptyList(),
        )
        val facts = facts(
            id = expected.id,
            text = null,
            subtreeLabels = listOf("Storage & cache"),
            subtreeHasDangerous = true,
        )

        assertFalse(ClickGuard.accepted(expected, facts))
    }

    private fun facts(
        id: String?,
        text: String?,
        contentDescription: String? = null,
        isClickable: Boolean = true,
        isEnabled: Boolean = true,
        hasClickAction: Boolean = true,
        subtreeLabels: List<String> = emptyList(),
        subtreeHasDangerous: Boolean = false,
    ): ClickGuard.Facts = ClickGuard.Facts(
        id = id,
        text = text,
        contentDescription = contentDescription,
        isClickable = isClickable,
        isEnabled = isEnabled,
        hasClickAction = hasClickAction,
        subtreeLabels = subtreeLabels,
        subtreeHasDangerous = subtreeHasDangerous,
    )
}
