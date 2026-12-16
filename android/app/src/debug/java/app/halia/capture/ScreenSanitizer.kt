package app.halia.capture

/**
 * Removes everything personal from a screen before it is written anywhere. Fixtures end up in a
 * public repository, so this is an allowlist: what is not known to be harmless is replaced.
 *
 * Placeholders keep only the traits the sensors look at: a fixed label inside a longer text, the
 * shape of a channel handle, and whether the length could be a name (2 to 40 characters).
 *
 * @param tabs labels of the navigation tabs, for an app that has no ids to tell them by. "Reels, tab
 *   2 of 6" is reduced to "Reels": what comes after the comma never leaves the phone. Of any other
 *   text only a mention of Reels is kept: its sensor reads no names, so nor does it need a length.
 */
class ScreenSanitizer(private val tabs: List<String> = emptyList()) {

    private val labels = if (tabs.isEmpty()) LABELS else listOf(REELS)
    private var texts = 0

    fun text(raw: String?): String? {
        val value = raw?.trim() ?: return null
        if (value.length < 2) return value.replace(ANY, "-")
        labels.firstOrNull { it.equals(value, ignoreCase = true) }?.let { return it }
        tabs.firstOrNull { it.equals(value.substringBefore(','), ignoreCase = true) }
            ?.let { return it }
        texts++
        if (tabs.isEmpty() &&
            value.length <= MAX_NAME &&
            HANDLE.matches(value)
        ) {
            return "@handle-$texts"
        }
        val traits = (labels + "@".takeIf { tabs.isEmpty() }).filterNotNull()
            .filter { value.contains(it, ignoreCase = true) }
        val placeholder = (listOf("text-$texts") + traits).joinToString(" ")
        val isLong = tabs.isEmpty() && value.length > MAX_NAME
        return if (isLong) placeholder.padEnd(MAX_NAME + 1, '-') else placeholder
    }

    /** Only resource names pass: an id made up at runtime could carry an account or a post. */
    fun viewId(raw: String?): String? = raw?.takeIf {
        VIEW_ID.matches(it) &&
            !LONG_NUMBER.containsMatchIn(it)
    }

    fun className(raw: String?): String? = raw?.takeIf { CLASS_NAME.matches(it) }

    companion object {
        /** Fixed interface labels the sensors match by text. */
        val LABELS = listOf(REELS, "Shorts", "Remix", "Remezclar")

        /** Facebook's tabs, in Spanish and English. Nothing else is looked for in that app. */
        val FACEBOOK_TABS = listOf(
            "Inicio", "Home", "Reels", "Vídeo", "Video", "Vídeos", "Videos", "Watch",
            "Amigos", "Friends", "Grupos", "Groups", "Marketplace", "Perfil", "Profile",
            "Notificaciones", "Notifications", "Menú", "Menu"
        )
        private const val REELS = "Reels"
        private const val MAX_NAME = 40
        private val ANY = Regex("(?s).")
        private val HANDLE = Regex("@\\S+")
        private val VIEW_ID = Regex("[a-z][a-zA-Z0-9_.]*:id/[a-zA-Z0-9_]+")
        private val LONG_NUMBER = Regex("\\d{4,}")
        private val CLASS_NAME = Regex("[a-z][a-z0-9_]*(\\.[a-zA-Z0-9_$]+)+")
    }
}
