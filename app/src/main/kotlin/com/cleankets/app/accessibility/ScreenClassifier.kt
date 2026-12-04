package com.cleankets.app.accessibility

import com.cleankets.app.data.SettingsLabels

/** The small set of Settings screens the state machine needs to distinguish. */
enum class ScreenKind { APP_INFO, STORAGE, DIALOG, OTHER }

/** Decision-ready summary. Android node references never escape this layer. */
data class ScreenSnapshot(
    val kind: ScreenKind,
    val clearCache: UiNode?,
    val disabledClearCache: UiNode?,
    val storageEntry: UiNode?,
    val clearDataEntry: UiNode?,
    val dialogCacheOption: UiNode?,
    /** Fingerprint of the full tree, so duplicate events can be ignored. */
    val treeFingerprint: String = "",
)

object ScreenClassifier {
    fun classify(tree: UiTree): ScreenSnapshot {
        val clear = ControlMatcher.findClearCache(tree)
        val disabled = ControlMatcher.findDisabledClearCache(tree)
        val storage = ControlMatcher.findStorageEntry(tree)
        val clearData = ControlMatcher.findClearDataButton(tree)
        val dialogOption = ControlMatcher.findDialogCacheOption(tree)

        val kind = when {
            dialogOption != null && hasText(tree, SettingsLabels.DANGEROUS) -> ScreenKind.DIALOG
            hasDialogClass(tree) -> ScreenKind.DIALOG
            clear != null || disabled != null -> ScreenKind.STORAGE
            storage != null || clearData != null || hasText(tree, DestructiveEntries) -> ScreenKind.APP_INFO
            else -> ScreenKind.OTHER
        }

        return ScreenSnapshot(
            kind = kind,
            clearCache = clear,
            disabledClearCache = disabled,
            storageEntry = storage,
            clearDataEntry = clearData,
            dialogCacheOption = dialogOption,
            treeFingerprint = tree.fingerprint(),
        )
    }

    private fun hasText(tree: UiTree, labels: Set<String>): Boolean =
        tree.allNodes().any { node ->
            SettingsLabels.matches(node.text, labels) ||
                SettingsLabels.matches(node.contentDescription, labels)
        }

    private fun hasDialogClass(tree: UiTree): Boolean =
        tree.allNodes().any { it.className?.contains("Dialog", ignoreCase = true) == true }

    private val DestructiveEntries = setOf("Force stop", "Paksa berhenti", "Uninstall", "Copot pemasangan")
}
