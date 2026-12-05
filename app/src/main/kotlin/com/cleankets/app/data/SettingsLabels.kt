package com.cleankets.app.data

/**
 * Labels used by Android Settings, kept as data rather than app resources.
 *
 * The device may be in Indonesian while this app's own UI stays English, so
 * several label sets live here. Matching is deliberately phrase-based: vendor
 * Settings often appends a size ("Storage & cache, 186 MB") or exposes the
 * label only as a content description.
 */
object SettingsLabels {
    const val SETTINGS_PACKAGE = "com.android.settings"

    /** System Settings handlers, including common vendor-owned detail screens. */
    val SETTINGS_PACKAGES: Set<String> = setOf(
        SETTINGS_PACKAGE,
        "com.miui.securitycenter",
        "com.samsung.android.settings",
    )

    fun isSettingsPackage(packageName: CharSequence?): Boolean =
        packageName?.toString() in SETTINGS_PACKAGES

    /**
     * Case, whitespace and ampersand are normalized so "Storage & cache" and
     * "Storage and cache" describe the same row. Returns null for blank input.
     */
    fun normalized(value: String?): String? {
        if (value == null) return null
        val cleaned = value.trim().lowercase()
            .replace(Regex("\\s*&\\s*"), " and ")
            .replace('\u00a0', ' ')
            .replace(Regex("\\s+"), " ")
        return cleaned.ifBlank { null }
    }

    /**
     * Matches a label as a whole phrase or as the start of a longer phrase.
     * It never matches a label in the middle of unrelated text, which keeps
     * destructive-label detection conservative.
     */
    fun matches(value: String?, labels: Set<String>): Boolean {
        val candidate = normalized(value) ?: return false
        return labels.any { label ->
            val target = normalized(label) ?: return@any false
            candidate == target || candidate.startsWith("$target ") || candidate.startsWith("$target,")
        }
    }

    val CLEAR_CACHE: Set<String> = setOf(
        "Clear cache",
        "Clear Cache",
        "Hapus cache",
        "Bersihkan cache",
    )

    val STORAGE: Set<String> = setOf(
        "Storage & cache",
        "Storage and cache",
        "Penyimpanan & cache",
        "Penyimpanan dan cache",
        "Storage",
        "Penyimpanan",
    )

    /** Opening this only shows a dialog; it does not delete anything by itself. */
    val CLEAR_DATA_ENTRY: Set<String> = setOf(
        "Clear data",
        "Hapus data",
    )

    /**
     * Never press any of these. "Clear data" is deliberately absent: opening it
     * is the only path to Clear cache on some builds, and the dialog is handled
     * by [com.cleankets.app.accessibility.ControlMatcher.findDialogCacheOption].
     */
    val DANGEROUS: Set<String> = setOf(
        "Clear all data",
        "Clear data and cache",
        "Clear cache and data",
        "Hapus semua data",
        "Hapus data dan cache",
        "Hapus cache dan data",
        "Bersihkan cache dan data",
        "Force stop",
        "Paksa berhenti",
        "Uninstall",
        "Copot pemasangan",
        "Disable",
        "Nonaktifkan",
        "Clear storage",
    )

    private val CACHE_TOKENS: Set<String> = setOf("cache", "tembolok", "sampah")
    private val DATA_TOKENS: Set<String> = setOf("data")

    /**
     * A label that names both cache and data is destructive, regardless of word
     * order or language. This is a safety net for OEM strings not in [DANGEROUS].
     */
    fun mentionsCacheAndData(value: String?): Boolean {
        val candidate = normalized(value) ?: return false
        val words = candidate.split(' ', ',', '&')
        val hasCache = words.any { it in CACHE_TOKENS }
        val hasData = words.any { it in DATA_TOKENS }
        return hasCache && hasData
    }
}
