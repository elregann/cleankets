package com.cleankets.app.ui

import com.cleankets.app.core.CleanResult

/**
 * If the accessibility service dies mid-batch, the UI can be left on Progress
 * with no finish callback. This detects that case so the UI can recover safely.
 */
internal object BatchUiRecovery {
    fun interruptedResults(
        progress: List<CleanResult>,
        finished: List<CleanResult>?,
        serviceConnected: Boolean,
    ): List<CleanResult>? {
        if (finished != null) return null
        if (serviceConnected) return null
        return progress.takeIf { it.isNotEmpty() }
    }
}
