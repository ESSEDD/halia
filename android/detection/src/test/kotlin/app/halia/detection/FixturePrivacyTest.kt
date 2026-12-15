package app.halia.detection

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fixtures come from a real phone and this repository is public: nothing but structure may be in
 * them. Fails on any value the capture tool would not have written.
 */
class FixturePrivacyTest {

    private val files = File("src/test/resources/screens").listFiles().orEmpty().toList()

    private val labels = "(Reels|Shorts|Remix|Remezclar)"
    private val placeholder = Regex("|-|$labels|@handle-\\d+|text-\\d+( $labels)*( @)?-*")
    private val allowed = mapOf(
        "text" to placeholder,
        "desc" to placeholder,
        "id" to Regex(
            "(com\\.instagram\\.android|com\\.google\\.android\\.youtube|" +
                "com\\.zhiliaoapp\\.musically|com\\.ss\\.android\\.ugc\\.trill|android)" +
                ":id/[a-zA-Z_]+\\d{0,3}[a-zA-Z_]*"
        ),
        "class" to Regex("(android|androidx|com)(\\.[a-zA-Z0-9_$]+)+")
    )

    @Test
    fun `fixtures hold no text from the phone`() {
        assertTrue("no fixtures found", files.isNotEmpty())
        files.forEach { check(it.name, JSONObject(it.readText())) }
    }

    private fun check(file: String, node: JSONObject) {
        node.keySet().forEach { key -> checkField("$file: $key", key, node.get(key)) }
        listOf("kids", "unlisted").mapNotNull { node.optJSONArray(it) }.flatten()
            .forEach { check(file, it as JSONObject) }
    }

    private fun checkField(where: String, key: String, value: Any) = when (key) {
        "kids", "unlisted" -> Unit
        "b" -> assertTrue(where, (value as JSONArray).all { it is Int })
        "hidden", "click" -> assertEquals(where, true, value)
        else -> assertTrue("$where is \"$value\"", allowed[key]?.matches(value as String) == true)
    }
}
