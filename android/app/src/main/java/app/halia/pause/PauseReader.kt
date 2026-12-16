package app.halia.pause

import app.halia.AppLooks
import app.halia.AppTargets
import app.halia.Days
import app.halia.data.HaliaData
import app.halia.data.settings.FocusSchedule
import app.halia.data.settings.Settings
import app.halia.domain.history.Tally
import app.halia.domain.pause.NightWindow
import app.halia.domain.pause.PauseRules
import app.halia.domain.pause.PauseRules.Screen
import app.halia.domain.quota.VideoQuota
import app.halia.domain.schedule.FocusRules
import app.halia.domain.usage.DailyUsage
import java.time.LocalDateTime
import javax.inject.Inject

/** Works out what the pause has to say and how long it lasts. */
class PauseReader @Inject constructor(
    private val data: HaliaData,
    private val days: Days,
    private val looks: AppLooks
) {

    private val settings: Settings get() = data.settings.value

    /** @param repeatCount opens in the last minutes, this one included. */
    fun read(request: PauseRequest, repeatCount: Int): PauseState {
        val app = AppTargets.canonicalKey(request.app)
        val chosen = settings.app(app)
        val focus = focusOn(app)
        val today = days.today()
        val here = today.apps[app] ?: Tally()
        val overGoal = focus == null &&
            DailyUsage.isOverGoal(today.total.usageSeconds / 60, settings.dailyGoalMinutes)
        val onlyShort = PauseRules.onlyShort(focus != null, overGoal)
        val isTimed = !PauseRules.isUntimed(focus != null, chosen.sessionTimer)
        val hurry = PauseRules.offersEmergencySkip(settings.pause.emergencySkip, focus != null)
        return PauseState(
            app = looks.of(app),
            screen = when {
                request.isHidden -> Screen.HIDDEN

                // The window may have ended meanwhile
                request.isBlocked && focus?.block == true -> Screen.FOCUS_BLOCK

                request.videos > 0 -> Screen.QUOTA

                request.isTimeUp -> Screen.TIME_UP

                else -> PauseRules.screenOnOpening(onlyShort, repeatCount, here.opens)
            },
            settings = chosen,
            waitSeconds = PauseRules.withFocus(seconds(repeatCount, overGoal), focus != null),
            canSkip = hurry && !(overGoal && isTimed),
            isTimed = isTimed,
            onlyShort = onlyShort,
            opensToday = here.opens,
            minutesToday = here.usageSeconds / 60,
            repeatCount = repeatCount,
            isOverGoal = overGoal,
            focus = focus,
            videos = request.videos,
            moreVideos = VideoQuota.extraRoundOptions(
                data.sessions.extraRounds(app),
                textFeed = false
            ),
            rules = rules()
        )
    }

    fun goodNight() = days.today().total.let { GoodNight(it.stayedOut, it.usageSeconds / 60) }

    private fun focusOn(app: String): FocusSchedule? {
        val now = LocalDateTime.now()
        return FocusRules.strongest(settings.schedules(app).filter { it.isActiveAt(now) }) {
            it.block
        }
    }

    private fun seconds(repeatCount: Int, overGoal: Boolean): Int {
        val base = PauseRules.baseSeconds(
            settings.pause.seconds,
            isNight(),
            settings.night.longerPause
        )
        return PauseRules.interceptSeconds(base, repeatCount, overGoal)
    }

    private fun isNight(): Boolean {
        val now = LocalDateTime.now()
        val night = settings.night
        return NightWindow(night.enabled, night.startMinutes, night.endMinutes)
            .contains(NightWindow.minuteOfDay(now.hour, now.minute))
    }

    private fun rules(): WaitRules {
        val night = settings.night.takeIf { it.enabled && it.longerPause }
        return WaitRules(
            usual = settings.pause.seconds,
            second = seconds(repeatCount = 2, overGoal = false),
            third = seconds(repeatCount = 3, overGoal = false),
            overGoal = seconds(repeatCount = 1, overGoal = true),
            night = night?.let { NightHours(it.startMinutes, it.endMinutes) },
            isNight = night != null && isNight()
        )
    }
}
