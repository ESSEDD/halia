package app.halia

import app.halia.data.settings.Settings
import app.halia.design.AppLook
import app.halia.domain.history.DaySummary
import app.halia.domain.history.Tally
import java.time.LocalDate
import java.time.LocalDateTime

/** Invented figures for the images, that add up. */
object Samples {

    val instagram = AppLook.of(AppTargets.INSTAGRAM, "Instagram")
    val youtube = AppLook.of(AppTargets.YOUTUBE, "YouTube")
    val tikTok = AppLook.of(AppTargets.TIKTOK_GLOBAL, "TikTok")
    val reddit = AppLook.of(AppTargets.REDDIT, "Reddit")
    val forum = AppLook.of("org.example.forum", "Foro")
    val facebook = AppLook.of(AppTargets.FACEBOOK, "Facebook")
    val apps = listOf(instagram, youtube, tikTok, reddit, forum)

    val date: LocalDate = LocalDate.of(2030, 5, 12)
    val now: LocalDateTime = date.atTime(17, 5)

    /** 50 minutes in all, for apps used for 38 today. YouTube has none. */
    private val goals = mapOf(instagram to 25, tikTok to 10, forum to 15)

    /** As the welcome leaves them, with Reddit turned off afterwards. */
    val settings: Settings = apps.fold(Settings(onboardingDone = true)) { settings, app ->
        settings.withApp(app.packageName) {
            it.copy(enabled = app != reddit, pause = true, goalMinutes = goals[app])
        }
    }

    val goalsByApp = settings.goals(apps.map { it.packageName })

    /** 65 minutes and 14 opens, 5 of them not gone into. */
    val day: DaySummary = day(
        date,
        Use(8, instagram, minutes = 9, opens = 2),
        Use(10, youtube, minutes = 6, opens = 1),
        Use(11, instagram, opens = 1, stayedOut = 1),
        Use(13, forum, minutes = 5, opens = 1),
        Use(14, instagram, minutes = 12, opens = 2, stayedOut = 1),
        Use(15, youtube, minutes = 14, opens = 2, stayedOut = 1),
        Use(15, tikTok, minutes = 3, opens = 1),
        Use(16, instagram, minutes = 9, opens = 2, stayedOut = 1),
        Use(16, reddit, minutes = 7, opens = 2, stayedOut = 1)
    )

    /** 10 h 20 min, and 8 h 10 min the week before. */
    val weeks: List<DaySummary> = (13L downTo 0).map { ago ->
        val uses = when (ago) {
            2L -> listOf(
                Use(15, instagram, minutes = 170),
                Use(16, youtube, minutes = 260),
                Use(21, tikTok, minutes = 70),
                Use(10, reddit, minutes = 45),
                Use(12, forum, minutes = 75)
            )

            9L -> listOf(
                Use(15, instagram, minutes = 210),
                Use(16, youtube, minutes = 140),
                Use(21, tikTok, minutes = 60),
                Use(10, reddit, minutes = 50),
                Use(12, forum, minutes = 30)
            )

            else -> emptyList()
        }
        day(date.minusDays(ago), *uses.toTypedArray())
    }

    private class Use(
        val hour: Int,
        val app: AppLook,
        minutes: Int = 0,
        opens: Int = 0,
        stayedOut: Int = 0
    ) {
        val tally = Tally(minutes * 60, opens, stayedOut)
    }

    private fun day(date: LocalDate, vararg uses: Use) = DaySummary(
        date,
        uses.groupBy { it.app.packageName }.mapValues { (_, all) -> all.sum() },
        List(24) { hour ->
            uses.filter { it.hour == hour }.associate { it.app.packageName to it.tally }
        }
    )

    private fun List<Use>.sum() = map { it.tally }.reduce(Tally::plus)
}
