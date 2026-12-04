package com.cleankets.app.ui

/**
 * Router states shared by the composable router and its JVM tests.
 * Secondary screens remember where they were opened so both the top-left
 * back arrow and system Back return to the same place.
 */
internal enum class CleanketsScreen {
    DISCLOSURE, SETUP, HOME, PROGRESS, SUMMARY, LOGS, SETTINGS,
}

internal object AppNavigation {
    /**
     * Returns the screen system Back should show, or null for root screens that
     * keep the platform's standard exit behavior. PROGRESS is null too: its
     * Back handler stops the batch instead of navigating.
     */
    fun backTarget(
        screen: CleanketsScreen,
        settingsReturn: CleanketsScreen,
        logsReturn: CleanketsScreen,
        setupReturn: CleanketsScreen,
    ): CleanketsScreen? = when (screen) {
        CleanketsScreen.SETTINGS -> settingsReturn
        CleanketsScreen.LOGS -> logsReturn
        CleanketsScreen.SETUP -> setupReturn
        CleanketsScreen.SUMMARY -> CleanketsScreen.HOME
        CleanketsScreen.DISCLOSURE,
        CleanketsScreen.HOME,
        CleanketsScreen.PROGRESS,
        -> null
    }
}
