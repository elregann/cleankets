package com.cleankets.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * RED tests for back navigation parity.
 *
 * The top-left arrow already returns to the screen that opened a secondary
 * screen. System Back must use the same target instead of exiting the app.
 */
class AppNavigationTest {

    @Test
    fun `settings returns to the screen that opened it`() {
        assertEquals(
            CleanketsScreen.SUMMARY,
            AppNavigation.backTarget(
                screen = CleanketsScreen.SETTINGS,
                settingsReturn = CleanketsScreen.SUMMARY,
                logsReturn = CleanketsScreen.HOME,
                setupReturn = CleanketsScreen.HOME,
            ),
        )
    }

    @Test
    fun `diagnostics and setup use their own return targets`() {
        assertEquals(
            CleanketsScreen.SETTINGS,
            AppNavigation.backTarget(
                screen = CleanketsScreen.LOGS,
                settingsReturn = CleanketsScreen.HOME,
                logsReturn = CleanketsScreen.SETTINGS,
                setupReturn = CleanketsScreen.HOME,
            ),
        )
        assertEquals(
            CleanketsScreen.SETTINGS,
            AppNavigation.backTarget(
                screen = CleanketsScreen.SETUP,
                settingsReturn = CleanketsScreen.HOME,
                logsReturn = CleanketsScreen.HOME,
                setupReturn = CleanketsScreen.SETTINGS,
            ),
        )
    }

    @Test
    fun `summary goes home and root screens keep standard exit behavior`() {
        val home = AppNavigation.backTarget(
            screen = CleanketsScreen.SUMMARY,
            settingsReturn = CleanketsScreen.HOME,
            logsReturn = CleanketsScreen.HOME,
            setupReturn = CleanketsScreen.HOME,
        )
        assertEquals(CleanketsScreen.HOME, home)

        assertNull(
            AppNavigation.backTarget(
                screen = CleanketsScreen.HOME,
                settingsReturn = CleanketsScreen.HOME,
                logsReturn = CleanketsScreen.HOME,
                setupReturn = CleanketsScreen.HOME,
            ),
        )
        assertNull(
            AppNavigation.backTarget(
                screen = CleanketsScreen.DISCLOSURE,
                settingsReturn = CleanketsScreen.HOME,
                logsReturn = CleanketsScreen.HOME,
                setupReturn = CleanketsScreen.HOME,
            ),
        )
    }
}
