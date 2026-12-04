package com.cleankets.app.accessibility

import android.view.accessibility.AccessibilityNodeInfo

/**
 * Copies the live accessibility tree into an immutable, Android-free tree.
 *
 * Copying keeps [ControlMatcher] unit-testable and guarantees the decision
 * logic never holds a node that Android might recycle between two events.
 */
object AccessibilityNodeMapper {
    private const val MAX_DEPTH = 20
    private const val MAX_NODES = 800

    fun map(root: AccessibilityNodeInfo): UiTree {
        val visited = HashSet<Int>()
        val mapped = mapNode(root, emptyList(), 0, visited)
            ?: UiNode(id = null, text = null, className = null, isClickable = false, isEnabled = false, path = emptyList())
        return UiTree(mapped)
    }

    @Suppress("DEPRECATION") // recycle() is still useful on the older APIs we support.
    private fun mapNode(
        source: AccessibilityNodeInfo,
        path: List<Int>,
        depth: Int,
        visited: MutableSet<Int>,
    ): UiNode? {
        if (depth > MAX_DEPTH || visited.size >= MAX_NODES) return null
        // Identity, not equals(): two nodes can describe the same view.
        if (!visited.add(System.identityHashCode(source))) return null

        val children = ArrayList<UiNode>()
        for (i in 0 until source.childCount) {
            val child = source.getChild(i) ?: continue
            val mapped = mapNode(child, path + i, depth + 1, visited)
            child.recycle()
            if (mapped != null) children += mapped
        }

        return UiNode(
            id = source.viewIdResourceName,
            text = source.text?.toString(),
            contentDescription = source.contentDescription?.toString(),
            className = source.className?.toString(),
            isClickable = source.isClickable,
            isEnabled = source.isEnabled,
            acceptsClick = source.isClickable &&
                source.isEnabled &&
                source.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK },
            path = path,
            children = children,
        )
    }
}
