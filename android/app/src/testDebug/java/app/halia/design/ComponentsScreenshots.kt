package app.halia.design

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import app.halia.Screenshots
import app.halia.domain.pause.TimeOfDay
import org.junit.Test

/** The pieces every screen is made of, with the normal text size and the largest. */
class ComponentsScreenshots : Screenshots() {

    @Test
    fun `rows and controls`() {
        app("components-rows", height = 1_100) { Rows() }
        app("components-rows-large-text", height = 2_000, fontScale = 2f) { Rows() }
    }

    @Test
    fun `a question on each sky`() = TimeOfDay.entries.forEach { time ->
        sky("components-sky-${time.name.lowercase()}", time) { Question() }
    }

    @Test
    fun `a question with the largest text`() =
        sky("components-sky-large-text", TimeOfDay.SUNSET, fontScale = 2f) { Question() }

    @Composable
    private fun Rows() = Sky {
        ScrollingScreen {
            ScreenHeader("Title", "detail · 12:00")
            Gap(Halia.block)
            BigNumber(listOf(Figure("1", "h"), Figure("10", "min")), "")
            Text("Text")
            Text("Line", style = HaliaType.line)
            GroupTitle("Group")
            RowsCard(
                note = "Note",
                rows = arrayOf(
                    { LinkRow("Link", "Opens another screen") {} },
                    { SwitchRow("Switch on", "Summary", true) {} },
                    { SwitchRow("Switch off", null, false) {} },
                    {
                        RadioGroup(
                            "Choice",
                            listOf(
                                { RadioRow("One", "Selected", true) {} },
                                { RadioRow("Two", "Not selected", false) {} }
                            )
                        )
                    },
                    { StatusRow("Done", "Status", true) },
                    { StatusRow("Pending", "Status", false) }
                )
            )
            Gap(Halia.block)
            HaliaCard {
                Stepper(30, 5..60 step 5, "30 min", "Less", "More") {}
                Segments(listOf(1 to "System", 2 to "Light", 3 to "Dark"), 1) {}
            }
        }
    }

    @Composable
    private fun Question() = Sky {
        AskScreen(buttons = {
            OutlinedPill("Wait", {}, left = 0.6f)
            OutlinedPill("Choice", {})
            FilledPill("Way out", {})
        }) {
            Say("Context", "A question of more than one line of text?")
            Gap(Halia.block)
            HaliaField("Label", "", {}, placeholder = "Placeholder")
        }
    }
}
