package com.cleankets.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * RED tests for scan visibility.
 *
 * A known 0-byte cache has nothing to clear and must not appear as a selectable
 * target. Unknown size is not zero: those apps stay visible with an honest
 * "size unknown" state.
 */
class CacheScanFilterTest {

    private val zero = InstalledApp(packageName = "com.zero", label = "Zero")
    private val unknown = InstalledApp(packageName = "com.unknown", label = "Unknown")
    private val known = InstalledApp(packageName = "com.known", label = "Known")

    @Test
    fun `known zero cache is omitted from scan results`() {
        val entries = listOf(
            AppCacheInfo(zero, 0L),
            AppCacheInfo(known, 1_024L),
        )

        assertEquals(
            listOf(AppCacheInfo(known, 1_024L)),
            CacheScanFilter.excludeKnownZero(entries),
        )
    }

    @Test
    fun `unknown size is kept because it is not zero`() {
        val entries = listOf(
            AppCacheInfo(zero, 0L),
            AppCacheInfo(unknown, -1L),
            AppCacheInfo(known, 0L),
        )

        assertEquals(
            listOf(AppCacheInfo(unknown, -1L)),
            CacheScanFilter.excludeKnownZero(entries),
        )
    }
}
