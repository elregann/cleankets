package com.cleankets.app.accessibility

/**
 * Android-free view of one node in the Settings accessibility tree.
 *
 * [path] is the child-index route from the root. Keeping a route instead of a
 * real `AccessibilityNodeInfo` reference lets the decision logic be unit-tested
 * on the JVM and lets production code resolve the original node only when a
 * click is actually required.
 */
data class UiNode(
    val id: String? = null,
    val text: String? = null,
    val contentDescription: String? = null,
    val className: String? = null,
    val isClickable: Boolean = false,
    val isEnabled: Boolean = true,
    /**
     * Whether the live node advertises ACTION_CLICK. JVM fixtures default to
     * clickable + enabled; [AccessibilityNodeMapper] always replaces this with
     * the real `actionList` result from Android.
     */
    val acceptsClick: Boolean = isClickable && isEnabled,
    val path: List<Int>,
    val children: List<UiNode> = emptyList(),
)

/** Immutable tree with O(1) parent lookup by shortening a node's path. */
class UiTree(val root: UiNode) {
    private val byPath = HashMap<List<Int>, UiNode>()

    init {
        index(root)
    }

    private fun index(node: UiNode) {
        byPath[node.path] = node
        node.children.forEach(::index)
    }

    operator fun get(path: List<Int>): UiNode? = byPath[path]

    fun parentOf(node: UiNode): UiNode? =
        if (node.path.isEmpty()) null else get(node.path.dropLast(1))

    fun allNodes(): List<UiNode> = byPath.values.toList()

    /**
     * Stable fingerprint of the visible Settings tree.
     *
     * Used to tell a real scroll result from duplicate CONTENT_CHANGED events.
     * Iteration follows child order from the root, never the hash map order, so
     * the same tree always produces the same value.
     */
    fun fingerprint(): String = buildString {
        appendNode(root, this)
    }

    private fun appendNode(node: UiNode, out: StringBuilder) {
        out.append('[')
        out.append(node.path.joinToString("."))
        out.append(':')
        out.append(node.id ?: "-")
        out.append(':')
        out.append(node.text ?: "-")
        out.append(':')
        out.append(node.contentDescription ?: "-")
        out.append(':')
        out.append(node.className ?: "-")
        out.append(':')
        out.append(node.isClickable)
        out.append(':')
        out.append(node.isEnabled)
        out.append(':')
        out.append(node.acceptsClick)
        node.children.forEach { appendNode(it, out) }
        out.append(']')
    }
}
