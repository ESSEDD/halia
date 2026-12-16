package app.halia.domain.pause

import app.halia.domain.pause.Challenge.Answer
import org.junit.Assert.assertEquals
import org.junit.Test

class ChallengeTest {

    @Test
    fun `one kind and then the other`() {
        assertEquals(
            listOf(Challenge.PURPOSE, Challenge.WORD, Challenge.PURPOSE),
            (11..13).map(Challenge::of)
        )
    }

    @Test
    fun `the word backwards is right in any case, with or without accents`() {
        listOf("sebun", "SEBUN", " Sebún ").forEach {
            assertEquals(it, Answer.RIGHT, Challenge.check("nubes", it))
        }
        assertEquals(Answer.RIGHT, Challenge.check("otoño", "onoto"))
        assertEquals(Answer.RIGHT, Challenge.check("otoño", "OÑOTO"))
    }

    @Test
    fun `one letter off is almost right`() {
        // Changed, missing and left over, at either end and in the middle
        listOf("sebum", "tebun", "seban", "sebu", "ebun", "seun", "sebunn", "asebun", "sebbun")
            .forEach { assertEquals(it, Answer.ALMOST, Challenge.check("nubes", it)) }
    }

    @Test
    fun `anything else is wrong`() {
        listOf("", "nubes", "sebnu", "seb", "playa", "123").forEach {
            assertEquals(it, Answer.WRONG, Challenge.check("nubes", it))
        }
    }

    @Test
    fun `words are counted, not spaces or signs`() {
        assertEquals(0, Challenge.countWords("  "))
        assertEquals(2, Challenge.countWords("contestar a"))
        assertEquals(3, Challenge.countWords(" ver  las fotos. "))
        assertEquals(2, Challenge.countWords("ver , fotos"))
    }
}
