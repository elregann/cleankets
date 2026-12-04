package com.cleankets.app.data

/**
 * Cache size for one app.
 *
 * [cacheBytes] is negative when the size could not be read. Unknown is kept
 * distinct from zero: a hidden size must never be reported as "no cache".
 */
data class AppCacheInfo(
    val app: InstalledApp,
    val cacheBytes: Long,
) {
    val isKnown: Boolean get() = cacheBytes >= 0
}
