package app.halia.pause

import app.halia.AppLooks
import app.halia.AppTargets
import app.halia.Days
import app.halia.FocusNow
import app.halia.data.HaliaData
import app.halia.data.settings.FocusSchedule
import app.halia.data.settings.NightSettings
import app.halia.data.settings.Settings
import app.halia.domain.history.Tally
import app.halia.domain.pause.NightWindow
import app.halia.domain.pause.PauseRules
import app.halia.domain.pause.PauseRules.Screen
import app.halia.domain.quota.VideoQuota
import app.halia.domain.usage.DailyUsage
import java.time.LocalTime
import javax.inject.Inject

/** Works out what the pause has to say and how long it lasts. */
class PauseReader @Inject constructor(
    private val data: HaliaData,
    private val days: Days,
    private val looks: AppLooks,
    private val focusNow: FocusNow
) {

    private val settings: Settings get() = data.settings.value

    fun read(request: PauseRequest): PauseState {
        val app = AppTargets.canonicalKey(request.app)
        val chosen = settings.app(app)
        val focus = focusNow.on(app)
        val today = days.today()
        val here = today.apps[app] ?: Tally()
        val overGoal = focus == null &&
            DailyUsage.isOverGoal(today.total.usageSeconds / 60, settings.dailyGoalMinutes)
        val isTimed = !PauseRules.isUntimed(focus != null, chosen.sessionTimer)
        val hurry = PauseRules.offersEmergencySkip(settings.pause.emergencySkip, focus != null)
        val level = settings.level(app)
        val night = settings.night.takeIf { settings.hasNightChallenge(app) }
        val now = LocalTime.now()
        val isNight = night != null && now in night
        val screen = screen(request, focus, level.screen(here.opens, isNight))
        return PauseState(
            app = looks.of(app),
            screen = screen,
            settings = chosen,
            waitSeconds = when (screen) {
                Screen.WAIT ->
                    if (focus == null) level.waitSeconds(here.opens) else PauseRules.FOCUS_SECONDS

                Screen.QUOTA, Screen.TIME_UP -> PauseRules.GO_ON_SECONDS

                else -> 0
            },
            canSkip = hurry && !(overGoal && isTimed),
            isTimed = isTimed,
            onlyShort = PauseRules.onlyShort(focus != null, overGoal),
            opensToday = here.opens,
            minutesToday = here.usageSeconds / 60,
            level = level,
            night = night?.let { NightHours(it.startMinutes, it.endMinutes) },
            isNight = isNight && screen == Screen.CHALLENGE,
            isOverGoal = overGoal,
            focus = focus,
            videos = request.videos,
            moreVideos = VideoQuota.extraRoundOptions(
                data.sessions.extraRounds(app),
                textFeed = false
            ),
            now = now,
            wordSeed = today.date.dayOfYear + here.opens
        )
    }

    private fun screen(request: PauseRequest, focus: FocusSchedule?, onOpening: Screen): Screen =
        when {
            request.isHidden -> Screen.HIDDEN

            // The window may have ended meanwhile
            request.isBlocked && focus?.block == true -> Screen.FOCUS_BLOCK

            request.videos > 0 -> Screen.QUOTA

            request.isTimeUp -> Screen.TIME_UP

            focus != null -> Screen.WAIT

            else -> onOpening
        }

    fun goodNight() = days.today().total.let { GoodNight(it.stayedOut, it.usageSeconds / 60) }

    private operator fun NightSettings.contains(time: LocalTime) =
        NightWindow(enabled, startMinutes, endMinutes)
            .contains(NightWindow.minuteOfDay(time.hour, time.minute))
}
