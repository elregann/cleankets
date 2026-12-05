package com.cleankets.app.accessibility

import com.cleankets.app.data.SettingsLabels

/**
 * Pure, Android-free control selection.
 *
 * This is the safety boundary: every candidate is checked against destructive
 * labels, and a clickable ancestor is rejected if its subtree also contains a
 * forbidden control. No coordinate tap or blind key event is ever produced.
 */
object ControlMatcher {
    private const val CACHE_BUTTON_ID = "com.android.settings:id/clear_cache_button"
    private val GenericActionId = Regex("com\\.android\\.settings:id/action\\d+")

    // For the cache path, a sibling Clear data entry is as dangerous as the
    // destructive list. For the Clear data entry itself, only the list applies.
    private val CacheForbidden: Set<String> =
        SettingsLabels.DANGEROUS + SettingsLabels.CLEAR_DATA_ENTRY

    private val CanonicalLabels: Set<String> =
        SettingsLabels.STORAGE + SettingsLabels.CLEAR_CACHE + SettingsLabels.CLEAR_DATA_ENTRY

    fun findClearCache(tree: UiTree): UiNode? =
        findControl(tree, requireEnabled = true, forbidden = CacheForbidden, predicate = ::isCacheControl)

    fun findDisabledClearCache(tree: UiTree): UiNode? =
        findControl(
            tree,
            requireEnabled = false,
            forbidden = CacheForbidden,
            requireDisabled = true,
            predicate = ::isCacheControl,
        )

    /**
     * Opening the Storage row is navigation only. A sibling "Clear data" button
     * may share the same clickable parent; pressing that parent still opens a
     * dialog, never deletes anything. Only truly destructive labels invalidate
     * the row.
     */
    fun findStorageEntry(tree: UiTree): UiNode? =
        findControl(tree, requireEnabled = true, forbidden = SettingsLabels.DANGEROUS) { node ->
            !hasLabel(node, SettingsLabels.DANGEROUS) &&
                hasLabel(node, SettingsLabels.STORAGE)
        }

    fun findClearDataButton(tree: UiTree): UiNode? =
        findControl(tree, requireEnabled = true, forbidden = SettingsLabels.DANGEROUS) { node ->
            !hasLabel(node, SettingsLabels.DANGEROUS) &&
                hasLabel(node, SettingsLabels.CLEAR_DATA_ENTRY)
        }

    /**
     * The dialog itself is often titled "Clear data". That title must not
     * disqualify its safe "Clear cache" option; only destructive options do.
     */
    fun findDialogCacheOption(tree: UiTree): UiNode? =
        findControl(tree, requireEnabled = true, forbidden = SettingsLabels.DANGEROUS) { node ->
            !hasLabel(node, SettingsLabels.DANGEROUS) &&
                hasLabel(node, SettingsLabels.CLEAR_CACHE)
        }

    /** True only for a live-backed node Android will actually click. */
    fun isClickableTarget(node: UiNode): Boolean =
        node.isEnabled && node.isClickable && node.acceptsClick

    /**
     * Re-resolve a decision from a fresh snapshot. Settings can change the child
     * order between the event and the click; identity, not the old path, decides
     * whether this is still the same safe control.
     */
    fun findClickableMatch(tree: UiTree, expected: UiNode): UiNode? =
        listOfNotNull(
            findClearCache(tree),
            findStorageEntry(tree),
            findClearDataButton(tree),
            findDialogCacheOption(tree),
        ).firstOrNull { candidate ->
            isClickableTarget(candidate) && matchesSnapshotIdentity(expected, candidate)
        }

    /**
     * Snapshot-level identity check for a freshly copied tree. A clickable row
     * can carry its label only in a child TextView, so the subtree is considered
     * when the row itself has no id or label.
     */
    fun matchesSnapshotIdentity(expected: UiNode, actual: UiNode): Boolean =
        matchesIdentity(expected, actual.id, actual.text, actual.contentDescription) ||
            (!containsForbidden(actual, SettingsLabels.DANGEROUS) &&
                matchesSubtreeIdentity(expected, identityLabels(actual).toList()))

    /** Live-node identity check used by [ClickGuard] just before the click. */
    fun matchesSubtreeIdentity(expected: UiNode, subtreeLabels: List<String>): Boolean {
        val expectedLabels = identityLabels(expected)
        return expectedLabels.isNotEmpty() && subtreeLabels.any { raw ->
            val normalized = SettingsLabels.normalized(raw) ?: return@any false
            expectedLabels.any { label ->
                normalized == label ||
                    normalized.startsWith("$label ") ||
                    normalized.startsWith("$label,")
            }
        }
    }

    /**
     * Identity comparison shared by fresh-tree rematching and the live-node
     * click gate. A vendor id change is allowed only when the label still names
     * the exact same control.
     */
    fun matchesIdentity(
        expected: UiNode,
        actualId: String?,
        actualText: String?,
        actualDescription: String?,
    ): Boolean {
        if (actualId != null && expected.id == actualId) return true
        val actualLabels = listOfNotNull(
            SettingsLabels.normalized(actualText),
            SettingsLabels.normalized(actualDescription),
        )
        return actualLabels.isNotEmpty() && identityLabels(expected).any { label ->
            actualLabels.any { actual ->
                actual == label || actual.startsWith("$label ") || actual.startsWith("$label,")
            }
        }
    }

    private fun identityLabels(node: UiNode): Set<String> {
        val labels = HashSet<String>()
        val queue = ArrayDeque<UiNode>()
        queue.addLast(node)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            addLabel(labels, current.text)
            addLabel(labels, current.contentDescription)
            current.children.forEach(queue::addLast)
        }
        return labels
    }

    /**
     * Settings often appends a live size ("Storage & cache, 186 MB"). Keep the
     * raw text too, but also record the canonical phrase so the identity check
     * survives that number changing between two events.
     */
    private fun addLabel(labels: MutableSet<String>, value: String?) {
        val normalized = SettingsLabels.normalized(value) ?: return
        labels += normalized
        CanonicalLabels.forEach { phrase ->
            if (SettingsLabels.matches(normalized, setOf(phrase))) {
                SettingsLabels.normalized(phrase)?.let(labels::add)
            }
        }
    }

    private fun findControl(
        tree: UiTree,
        requireEnabled: Boolean,
        forbidden: Set<String>,
        requireDisabled: Boolean = false,
        predicate: (UiNode) -> Boolean,
    ): UiNode? {
        for (match in findMatchingNodes(tree.root, predicate)) {
            // A disabled match describes a disabled control. Climbing to an
            // enabled ancestor would turn "nothing to clear" into a broad tap.
            if (requireEnabled && !match.isEnabled) continue
            if (requireDisabled && match.isEnabled) continue
            var current: UiNode? = match
            repeat(MAX_CLIMB) {
                val candidate = current ?: return@repeat
                val stateMatches = if (requireDisabled) {
                    !candidate.isEnabled
                } else {
                    !requireEnabled || candidate.isEnabled
                }
                // A disabled control is detected without needing a click action.
                // An enabled one must advertise ACTION_CLICK, otherwise performAction
                // would return false even though the label looked correct.
                val canClick = requireDisabled || isClickableTarget(candidate)
                if (canClick && stateMatches && !containsForbidden(candidate, forbidden)) {
                    return candidate
                }
                current = tree.parentOf(candidate)
            }
        }
        return null
    }

    /**
     * Settings can show the same phrase in a header, a summary, and the real
     * row. Trying every match prevents an unusable first match from hiding a
     * safe control later in the tree.
     */
    private fun findMatchingNodes(
        root: UiNode,
        predicate: (UiNode) -> Boolean,
    ): List<UiNode> {
        val matches = ArrayList<UiNode>()
        val queue = ArrayDeque<UiNode>()
        queue.addLast(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (predicate(node)) matches += node
            node.children.forEach { queue.addLast(it) }
        }
        return matches
    }

    private fun containsForbidden(node: UiNode, forbidden: Set<String>): Boolean {
        val queue = ArrayDeque<UiNode>()
        queue.addLast(node)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (hasLabel(current, forbidden) || mentionsCacheAndData(current)) return true
            current.children.forEach { queue.addLast(it) }
        }
        return false
    }

    /** Any label that mentions both cache and data is treated as destructive. */
    private fun mentionsCacheAndData(node: UiNode): Boolean =
        SettingsLabels.mentionsCacheAndData(node.text) ||
            SettingsLabels.mentionsCacheAndData(node.contentDescription)

    private fun isCacheControl(node: UiNode): Boolean {
        if (hasLabel(node, SettingsLabels.DANGEROUS)) return false
        val id = node.id.orEmpty()
        return id == CACHE_BUTTON_ID ||
            (GenericActionId.matches(id) && hasLabel(node, SettingsLabels.CLEAR_CACHE)) ||
            hasLabel(node, SettingsLabels.CLEAR_CACHE)
    }

    private fun hasLabel(node: UiNode, labels: Set<String>): Boolean =
        SettingsLabels.matches(node.text, labels) ||
            SettingsLabels.matches(node.contentDescription, labels)

    private const val MAX_CLIMB = 8
}
