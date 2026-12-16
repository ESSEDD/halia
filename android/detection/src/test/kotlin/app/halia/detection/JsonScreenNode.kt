package app.halia.detection

import org.json.JSONObject

/**
 * A screen read from a JSON fixture (`src/test/resources/screens`). Format, per node:
 *
 * - `b`: bounds as `[left, top, right, bottom]` (always present)
 * - `id`, `class`, `text`, `desc`: strings, omitted when null
 * - `hidden`, `click`, `selected`: `true` when not visible to the user / clickable / selected,
 *   omitted otherwise (the oldest fixtures never have the last one)
 * - `kids`: child nodes, omitted when empty
 * - `unlisted` (root only): nodes that lookups find but no parent lists as a child; Android does
 *   that with views "not important for accessibility"
 */
class JsonScreenNode(json: JSONObject, override val parent: ScreenNode? = null) : ScreenNode {
    override val viewId: String? = json.opt("id") as String?
    override val className: String? = json.opt("class") as String?
    override val text: String? = json.opt("text") as String?
    override val contentDescription: String? = json.opt("desc") as String?
    override val bounds: Bounds = json.getJSONArray("b").let {
        Bounds(it.getInt(0), it.getInt(1), it.getInt(2), it.getInt(3))
    }
    override val isVisible: Boolean = !json.optBoolean("hidden")
    override val isClickable: Boolean = json.optBoolean("click")
    override val isSelected: Boolean = json.optBoolean("selected")
    private val kids: List<JsonScreenNode> =
        json.optJSONArray("kids")?.map { JsonScreenNode(it as JSONObject, this) }.orEmpty()
    private val unlisted: List<JsonScreenNode> =
        json.optJSONArray("unlisted")?.map { JsonScreenNode(it as JSONObject, this) }.orEmpty()
    override val children: Sequence<ScreenNode> get() = kids.asSequence()

    override fun findByViewId(id: String): List<ScreenNode> = subtree().filter {
        it.viewId == id
    }.toList()

    override fun findByText(text: String): List<ScreenNode> = subtree().filter {
        it.text?.contains(text, ignoreCase = true) == true ||
            it.contentDescription?.contains(text, ignoreCase = true) == true
    }.toList()

    private fun subtree(): Sequence<JsonScreenNode> = sequence {
        yield(this@JsonScreenNode)
        (unlisted + kids).forEach { yieldAll(it.subtree()) }
    }
}

/** Loads a fixture by name, without extension. */
fun screen(name: String): ScreenNode {
    val stream =
        checkNotNull(JsonScreenNode::class.java.getResourceAsStream("/screens/$name.json")) {
            "No fixture named $name"
        }
    return JsonScreenNode(JSONObject(stream.bufferedReader().use { it.readText() }))
}

/** Builds a node from inline JSON, for shapes no fixture covers. */
fun node(json: String): ScreenNode = JsonScreenNode(JSONObject(json))
