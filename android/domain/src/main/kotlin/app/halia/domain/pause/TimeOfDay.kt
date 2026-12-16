package app.halia.domain.pause

/** The part of the day it is outside: the sky behind what Halia says follows it. */
enum class TimeOfDay {
    MORNING,
    AFTERNOON,
    SUNSET,
    NIGHT;

    companion object {
        /** [hour] on the clock, 0 to 23. */
        fun of(hour: Int): TimeOfDay = when (hour) {
            in 6..11 -> MORNING
            in 12..17 -> AFTERNOON
            in 18..20 -> SUNSET
            else -> NIGHT
        }
    }
}
