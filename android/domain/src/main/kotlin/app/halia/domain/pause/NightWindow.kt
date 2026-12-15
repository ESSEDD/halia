package app.halia.domain.pause

/**
 * The night window ("night shield" in v1): while it is on, the pause can be doubled.
 *
 * Times are minutes from midnight, local time; [endMinutes] before [startMinutes] means the
 * window crosses midnight. The start is inclusive, the end exclusive. v1 defaults: 23:00–08:00.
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
        /** Minute of the day for an hour and minute, as v1 computes it from `LocalTime`. */
        fun minuteOfDay(hour: Int, minute: Int): Int = hour * 60 + minute
    }
}
