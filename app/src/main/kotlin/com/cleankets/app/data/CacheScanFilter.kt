package com.cleankets.app.data

/**
 * Scan visibility rule.
 *
 * A confirmed 0-byte cache has nothing to clear, so it is omitted from the
 * list. A negative size means "unknown", not zero, and stays visible so a read
 * failure is never hidden as an empty cache.
 */
object CacheScanFilter {
    fun excludeKnownZero(entries: List<AppCacheInfo>): List<AppCacheInfo> =
        entries.filter { entry -> !entry.isKnown || entry.cacheBytes != 0L }
}
