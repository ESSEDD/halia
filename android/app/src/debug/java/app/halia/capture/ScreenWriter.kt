package app.halia.capture

import app.halia.detection.ScreenNode

/**
 * Writes a screen as a JSON fixture for `:detection`, one node per line so it can be reviewed by
 * eye. The format is documented in `JsonScreenNode`, which reads it back.
 */
class ScreenWriter(private val sanitizer: ScreenSanitizer = ScreenSanitizer()) {

    /**
     * @param unlisted nodes that lookups by id or text return although no parent lists them as a
     *   child. Android does that with views "not important for accessibility", and some of the ids
     *   the sensors rely on are such views.
     */
    fun write(root: ScreenNode, unlisted: List<ScreenNode>): String = buildString {
        append('{').append(fields(root))
        appendNodes("unlisted", unlisted, depth = 0) { emptyList() }
        appendNodes("kids", root.children.toList(), depth = 0) { it.children.toList() }
        append("}\n")
    }

    private fun StringBuilder.appendNodes(
        key: String,
        nodes: List<ScreenNode>,
        depth: Int,
        kidsOf: (ScreenNode) -> List<ScreenNode>
    ) {
        if (nodes.isEmpty() || depth > MAX_DEPTH) return
        val indent = " ".repeat(depth)
        append(",\"$key\":[\n")
        nodes.forEachIndexed { i, node ->
            append(indent).append(" {").append(fields(node))
            appendNodes("kids", kidsOf(node), depth + 1, kidsOf)
            append(if (i < nodes.lastIndex) "},\n" else "}\n")
        }
        append(indent).append(']')
    }

    private fun fields(node: ScreenNode): String = listOfNotNull(
        node.bounds.run { "\"b\":[$left,$top,$right,$bottom]" },
        // Sanitised values contain no quotes or backslashes: nothing to escape
        sanitizer.viewId(node.viewId)?.let { "\"id\":\"$it\"" },
        sanitizer.className(node.className)?.let { "\"class\":\"$it\"" },
        sanitizer.text(node.text)?.let { "\"text\":\"$it\"" },
        sanitizer.text(node.contentDescription)?.let { "\"desc\":\"$it\"" },
        "\"hidden\":true".takeUnless { node.isVisible },
        "\"click\":true".takeIf { node.isClickable },
        "\"selected\":true".takeIf { node.isSelected }
    ).joinToString(",")

    private companion object {
        const val MAX_DEPTH = 80
    }
}
