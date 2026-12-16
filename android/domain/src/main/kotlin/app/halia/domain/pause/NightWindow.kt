package app.halia.domain.pause

/**
 * The night window: while it is on, the pause asks for a challenge.
 *
 * Times are minutes from midnight, local time; [endMinutes] before [startMinutes] means the
 * window crosses midnight. The start is inclusive, the end exclusive.
 */
data class NightWindow(val enabled: Boolean, val startMinutes: Int, val endMinutes: Int) {

    /** Is [minuteOfDay] (0..1439) inside the window? */
    fun contains(minuteOfDay: Int): Boolean {
        if (!enabled) return false
        return if (startMinutes <= endMinutes) {
            minuteOfDay in startMinutes until endMinutes
        } else {
            minuteOfDay >= startMinutes || minuteOfDay < endMinutes
        }
    }

    companion object {
        /** Minute of the day for an hour and minute. */
        fun minuteOfDay(hour: Int, minute: Int): Int = hour * 60 + minute
    }
}
