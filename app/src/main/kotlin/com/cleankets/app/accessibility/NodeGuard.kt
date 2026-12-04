package com.cleankets.app.accessibility

import android.view.accessibility.AccessibilityNodeInfo
import com.cleankets.app.data.SettingsLabels

/**
 * Bridge between the pure decision layer and real accessibility nodes.
 *
 * It only snapshots, resolves paths and locates a scrollable Settings
 * container. Every "may I press this?" decision is made by [ControlMatcher],
 * which is covered by JVM tests.
 */
object NodeGuard {
    private const val MAX_DEPTH = 20
    private const val MAX_SUBTREE_NODES = 120

    fun snapshot(root: AccessibilityNodeInfo): UiTree = AccessibilityNodeMapper.map(root)

    /** Resolve the path returned by a matcher back to the live node. */
    fun resolve(root: AccessibilityNodeInfo, node: UiNode): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = root
        for (index in node.path) {
            val parent = current ?: return null
            current = parent.getChild(index)
        }
        return current
    }

    /** Live facts for the final [ClickGuard] decision. */
    fun facts(node: AccessibilityNodeInfo): ClickGuard.Facts {
        val subtree = readSubtree(node)
        return ClickGuard.Facts(
            id = node.viewIdResourceName,
            text = node.text?.toString(),
            contentDescription = node.contentDescription?.toString(),
            isClickable = node.isClickable,
            isEnabled = node.isEnabled,
            hasClickAction = node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK },
            subtreeLabels = subtree.labels,
            subtreeHasDangerous = subtree.hasDangerous,
        )
    }

    private data class SubtreeFacts(
        val labels: List<String>,
        val hasDangerous: Boolean,
    )

    /**
     * Reads labels from the live subtree. No action is performed here; this only
     * describes what the user would see on the row we are about to click.
     */
    private fun readSubtree(node: AccessibilityNodeInfo): SubtreeFacts {
        val labels = ArrayList<String>()
        var hasDangerous = false
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        val seen = HashSet<Int>()
        queue.addLast(node)
        var count = 0
        while (queue.isNotEmpty() && count < MAX_SUBTREE_NODES) {
            count++
            val current = queue.removeFirst()
            if (!seen.add(System.identityHashCode(current))) continue
            for (value in listOf(current.text?.toString(), current.contentDescription?.toString())) {
                if (value.isNullOrBlank()) continue
                labels += value
                if (SettingsLabels.matches(value, SettingsLabels.DANGEROUS)) hasDangerous = true
            }
            for (i in 0 until current.childCount) {
                current.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return SubtreeFacts(labels, hasDangerous)
    }

    /**
     * Finds the node that can actually scroll, not the window root. Only a node
     * that publicly exposes ACTION_SCROLL_FORWARD is returned: at the bottom of
     * a list that action is absent, so callers can stop instead of spinning.
     */
    fun findScrollable(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (isInsideDialog(current)) continue
            if (canScrollForward(current)) return current
            for (i in 0 until current.childCount) {
                current.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return null
    }

    private fun canScrollForward(node: AccessibilityNodeInfo): Boolean =
        node.isScrollable ||
            node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD }

    private fun isInsideDialog(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        repeat(MAX_DEPTH) {
            val item = current ?: return false
            if (item.className?.contains("Dialog", ignoreCase = true) == true) return true
            current = item.parent
        }
        return false
    }

    /** Compact tree dump for Diagnostics; no content is stored or transmitted. */
    fun describe(root: AccessibilityNodeInfo?, limit: Int = 60): String {
        if (root == null) return "rootInActiveWindow = null"
        val lines = StringBuilder()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        val seen = HashSet<String>()
        var count = 0
        queue.addLast(root)
        while (queue.isNotEmpty() && count < limit) {
            count++
            val node = queue.removeFirst()
            val key = node.viewIdResourceName.orEmpty() + "|" +
                node.text + "|" + node.contentDescription + "|" +
                node.className + "|" + node.childCount
            if (!seen.add(key)) continue
            lines.appendLine(
                "${node.viewIdResourceName ?: "-"} | '${node.text ?: ""}' | " +
                    "desc='${node.contentDescription ?: ""}' | " +
                    "click=${node.isClickable} enabled=${node.isEnabled} | ${node.className ?: ""}",
            )
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return lines.toString().ifBlank { "(no nodes)" }
    }
}
