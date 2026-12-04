package com.cleankets.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.cleankets.app.R
import com.cleankets.app.core.CleanOutcome

/** Single source of truth for outcome wording, shared by progress and summary. */
@Composable
internal fun outcomeLabel(outcome: CleanOutcome): String = when (outcome) {
    CleanOutcome.CLEANED -> stringResource(R.string.outcome_cleaned)
    CleanOutcome.UNKNOWN -> stringResource(R.string.outcome_unknown)
    CleanOutcome.FAILED -> stringResource(R.string.outcome_failed)
    CleanOutcome.SKIPPED -> stringResource(R.string.outcome_skipped)
    CleanOutcome.CANCELLED -> stringResource(R.string.outcome_cancelled)
}
