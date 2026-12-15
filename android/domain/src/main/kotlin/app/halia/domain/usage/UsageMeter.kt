package app.halia.domain.usage

/**
 * Turns measured foreground time into recorded seconds. Rules as in v1.
 *
 * The service measures with a monotonic clock and flushes about once a minute. Whole seconds
 * are recorded and the sub-second remainder is carried into the next chunk. A chunk much longer
 * than a minute means the process was frozen or the timer stalled, so it is capped instead of
 * inventing time.
 */
object UsageMeter {

    /** Most seconds a single flush may record (flushes run every 60 s). */
    const val MAX_CHUNK_SEC = 120

    /**
     * One flush.
     *
     * @property measuredSeconds whole seconds measured since the last flush.
     * @property recordedSeconds seconds to record (capped at [MAX_CHUNK_SEC]).
     * @property carryMs sub-second remainder that stays in the measuring run.
     */
    data class Flush(val measuredSeconds: Int, val recordedSeconds: Int, val carryMs: Long) {
        /** The chunk was too long and got capped. */
        val capped: Boolean get() = measuredSeconds > recordedSeconds
    }

    /** Splits [elapsedMs] since the last flush into recorded seconds and a carried remainder. */
    fun flush(elapsedMs: Long): Flush {
        val measured = (elapsedMs / 1000L).toInt()
        return Flush(
            measuredSeconds = measured,
            recordedSeconds = if (measured > MAX_CHUNK_SEC) MAX_CHUNK_SEC else measured,
            carryMs = elapsedMs % 1000L
        )
    }
}
