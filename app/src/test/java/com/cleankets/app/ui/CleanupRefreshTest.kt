package com.cleankets.app.ui

import com.cleankets.app.core.CleanOutcome
import com.cleankets.app.core.CleanResult
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * RED tests for the post-cleanup list refresh.
 *
 * After a batch ends the Scan list must reflect what Settings actually did,
 * even when every app failed. Otherwise a cleaned app is still shown and the
 * user cannot tell whether the run worked.
 */
class CleanupRefreshTest {

    @Test
    fun `no batch finished means no implicit rescan`() {
        assertFalse(CleanupRefresh.shouldRescan(emptyList()))
    }

    @Test
    fun `any finished batch rescan shows the real cache sizes`() {
        assertTrue(
            CleanupRefresh.shouldRescan(
                listOf(
                    CleanResult(
                        packageName = "com.a",
                        label = "App A",
                        outcome = CleanOutcome.FAILED,
                        detail = "Settings did not respond",
                    ),
                ),
            ),
        )
    }
}
