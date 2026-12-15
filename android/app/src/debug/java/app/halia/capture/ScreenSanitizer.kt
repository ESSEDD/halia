package app.halia.capture

/**
 * Removes everything personal from a screen before it is written anywhere. Fixtures end up in a
 * public repository, so this is an allowlist: what is not known to be harmless is replaced.
 *
 * Placeholders keep only the traits the sensors look at: a fixed label inside a longer text, the
 * shape of a channel handle, and whether the length could be a name (2 to 40 characters).
 */
class ScreenSanitizer {

    private var texts = 0

    fun text(raw: String?): String? {
        val value = raw?.trim() ?: return null
        if (value.length < 2) return value.replace(ANY, "-")
        LABELS.firstOrNull { it.equals(value, ignoreCase = true) }?.let { return it }
        texts++
        if (value.length <= MAX_NAME && HANDLE.matches(value)) return "@handle-$texts"
        val traits = (LABELS + "@").filter { value.contains(it, ignoreCase = true) }
        val placeholder = (listOf("text-$texts") + traits).joinToString(" ")
        return if (value.length > MAX_NAME) placeholder.padEnd(MAX_NAME + 1, '-') else placeholder
    }

    /** Only resource names pass: an id made up at runtime could carry an account or a post. */
    fun viewId(raw: String?): String? = raw?.takeIf {
        VIEW_ID.matches(it) &&
            !LONG_NUMBER.containsMatchIn(it)
    }

    fun className(raw: String?): String? = raw?.takeIf { CLASS_NAME.matches(it) }

    companion object {
        /** Fixed interface labels the sensors match by text. */
        val LABELS = listOf("Reels", "Shorts", "Remix", "Remezclar")
        private const val MAX_NAME = 40
        private val ANY = Regex("(?s).")
        private val HANDLE = Regex("@\\S+")
        private val VIEW_ID = Regex("[a-z][a-zA-Z0-9_.]*:id/[a-zA-Z0-9_]+")
        private val LONG_NUMBER = Regex("\\d{4,}")
        private val CLASS_NAME = Regex("[a-z][a-z0-9_]*(\\.[a-zA-Z0-9_$]+)+")
    }
}
