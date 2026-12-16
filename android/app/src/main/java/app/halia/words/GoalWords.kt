package app.halia.words

import android.content.res.Resources
import app.halia.R
import app.halia.today.AppTime
import app.halia.today.TodayState

/** "30 min", "Sin meta". */
fun Resources.goal(minutes: Int?): String =
    if (minutes == null) getString(R.string.no_goal) else duration(minutes)

/** "Meta: 30 min al día", "Sin meta". */
fun Resources.goalADay(minutes: Int?): String =
    if (minutes == null) goal(null) else getString(R.string.app_goal, duration(minutes))

/** "50 min: la suma de las apps con meta. YouTube, sin meta", or that there are none. */
fun Resources.generalGoal(goals: Map<String, Int>, without: List<String>): String = when {
    goals.isEmpty() -> getString(R.string.goal_none)

    without.isEmpty() -> getString(R.string.goal_summary, duration(goals.values.sum()))

    else -> getString(
        R.string.goal_summary_without,
        duration(goals.values.sum()),
        listing(without)
    )
}

/** How the goals go, in the words of Today or in the [short] ones of the small widget. */
fun Resources.goalLine(state: TodayState, short: Boolean = false): String {
    val over = state.apps.filter { it.over > 0 }.sortedByDescending { it.over }
    val reached = state.apps.filter { it.minutes == it.goal }
    val left = state.goalMinutes - state.minutesWithGoal
    fun say(long: Int, small: Int, vararg values: Any) =
        getString(if (short) small else long, *values)
    return when {
        state.minutes == 0 -> getString(R.string.today_nothing)

        state.goalMinutes == 0 -> say(R.string.today_no_goals, R.string.widget_no_goals)

        over.size == 1 -> over.single().let {
            say(R.string.today_over, R.string.widget_over, it.app.name, duration(it.over))
        }

        over.size > 1 -> if (short) {
            getString(R.string.widget_several_over, over.size)
        } else {
            getString(R.string.today_several_over, listing(over.map(AppTime::name)))
        }

        reached.isNotEmpty() ->
            say(R.string.today_at_goal, R.string.widget_at_goal, reached.first().app.name)

        else -> say(R.string.today_within, R.string.widget_within, duration(left))
    }
}
