package app.halia.domain.pause

import java.text.Normalizer

/** What is asked for before going in when the app has been opened many times, or at night. */
enum class Challenge {
    /** To write a word backwards. */
    WORD,

    /** To say what for, in three words. */
    PURPOSE;

    enum class Answer { RIGHT, ALMOST, WRONG }

    companion object {
        const val PURPOSE_WORDS = 3

        /** After this many misses there is another word. */
        const val MISSES_PER_WORD = 2

        /** One and then the other, so that it does not become automatic. */
        fun of(opensToday: Int): Challenge = if (opensToday % 2 == 0) WORD else PURPOSE

        /** Capitals and accents do not matter. [Answer.ALMOST] is one letter off. */
        fun check(word: String, attempt: String): Answer {
            val right = plain(word).reversed()
            val given = plain(attempt)
            return when {
                given == right -> Answer.RIGHT
                isOneLetterOff(right, given) -> Answer.ALMOST
                else -> Answer.WRONG
            }
        }

        fun countWords(text: String): Int = text.split(Regex("\\s+")).count { word ->
            word.any(Char::isLetterOrDigit)
        }

        private fun plain(text: String) = Normalizer.normalize(text.trim(), Normalizer.Form.NFD)
            .filter(Char::isLetter)
            .lowercase()

        /** A letter changed, missing or left over. */
        private fun isOneLetterOff(a: String, b: String): Boolean {
            val start = a.commonPrefixWith(b).length
            val restA = a.drop(start)
            val restB = b.drop(start)
            return restA.drop(1) == restB.drop(1) ||
                restA.drop(1) == restB ||
                restA == restB.drop(1)
        }
    }
}
