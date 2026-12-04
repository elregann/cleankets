package com.cleankets.app.core

/**
 * What Cleankets can honestly claim after one attempt.
 *
 * [CLEANED] requires a post-press observation: a disabled Clear cache control,
 * a real drop in cache size, or Settings returning to App info after a cache
 * screen. A click that was merely accepted never becomes [CLEANED]. Android
 * still does not report exact freed bytes, so this is not called "reclaimed".
 */
enum class CleanOutcome {
    CLEANED,
    SKIPPED,
    FAILED,
    UNKNOWN,
    CANCELLED,
}

data class CleanResult(
    val packageName: String,
    val label: String,
    val outcome: CleanOutcome,
    val detail: String? = null,
)
