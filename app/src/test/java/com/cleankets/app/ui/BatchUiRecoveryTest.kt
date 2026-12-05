package com.cleankets.app.ui

import com.cleankets.app.core.CleanOutcome
import com.cleankets.app.core.CleanResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatchUiRecoveryTest {
    @Test
    fun `returns null when batch already finished`() {
        val finished = listOf(CleanResult("com.a", "A", CleanOutcome.CLEANED, "ok"))

        assertNull(
            BatchUiRecovery.interruptedResults(
                progress = finished,
                finished = finished,
                serviceConnected = false,
            ),
        )
    }

    @Test
    fun `returns null when service is still connected`() {
        val progress = listOf(CleanResult("com.a", "A", CleanOutcome.CLEANED, "ok"))

        assertNull(
            BatchUiRecovery.interruptedResults(
                progress = progress,
                finished = null,
                serviceConnected = true,
            ),
        )
    }

    @Test
    fun `returns progress when service is gone and batch unfinished`() {
        val progress = listOf(CleanResult("com.a", "A", CleanOutcome.CLEANED, "ok"))

        assertEquals(
            progress,
            BatchUiRecovery.interruptedResults(
                progress = progress,
                finished = null,
                serviceConnected = false,
            ),
        )
    }

    @Test
    fun `returns null when there is no progress to show`() {
        assertNull(
            BatchUiRecovery.interruptedResults(
                progress = emptyList(),
                finished = null,
                serviceConnected = false,
            ),
        )
    }
}
