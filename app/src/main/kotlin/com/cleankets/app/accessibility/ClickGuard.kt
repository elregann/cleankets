package com.cleankets.app.accessibility

import com.cleankets.app.data.SettingsLabels

/**
 * Final gate immediately before `performAction(ACTION_CLICK)`.
 *
 * The pure matcher works on an immutable snapshot; Android can recycle or
 * replace that node before the click. This guard re-checks the live facts:
 * same control identity, enabled, clickable, ACTION_CLICK advertised, and not a
 * destructive label. A rejected click is logged with these facts instead of
 * being silently reported as a generic Settings failure.
 */
object ClickGuard {
    data class Facts(
        val id: String?,
        val text: String?,
        val contentDescription: String?,
        val isClickable: Boolean,
        val isEnabled: Boolean,
        val hasClickAction: Boolean,
        /**
         * Labels from the live node's descendants. Vendor Settings often put the
         * visible name in a child TextView while the clickable row itself has no
         * id, text, or content description.
         */
        val subtreeLabels: List<String> = emptyList(),
        val subtreeHasDangerous: Boolean = false,
    )

    fun accepted(expected: UiNode, actual: Facts): Boolean {
        if (!actual.isEnabled || !actual.isClickable || !actual.hasClickAction) return false
        if (actual.subtreeHasDangerous) return false
        if (SettingsLabels.matches(actual.text, SettingsLabels.DANGEROUS)) return false
        if (SettingsLabels.matches(actual.contentDescription, SettingsLabels.DANGEROUS)) return false
        if (
            ControlMatcher.matchesIdentity(
                expected,
                actual.id,
                actual.text,
                actual.contentDescription,
            )
        ) {
            return true
        }
        return ControlMatcher.matchesSubtreeIdentity(expected, actual.subtreeLabels)
    }

    fun describe(actual: Facts): String =
        "id=${actual.id ?: "-"} text='${actual.text ?: ""}' " +
            "desc='${actual.contentDescription ?: ""}' " +
            "click=${actual.isClickable} enabled=${actual.isEnabled} " +
            "actionClick=${actual.hasClickAction} " +
            "subtree=${actual.subtreeLabels.take(3)} " +
            "dangerousInSubtree=${actual.subtreeHasDangerous}"
}
