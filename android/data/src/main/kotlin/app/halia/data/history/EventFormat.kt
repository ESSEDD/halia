package app.halia.data.history

import app.halia.domain.history.Block
import app.halia.domain.history.HistoryEvent
import app.halia.domain.history.Stop

/** How a [HistoryEvent] is written in a row. These texts are in people's phones: never change one. */
internal object EventFormat {

    const val USAGE = "USAGE"
    private const val SHORT_FORM = "SHORT_FORM"
    private const val PAUSE_SHOWN = "PAUSE_SHOWN"
    private const val STAYED_OUT = "STAYED_OUT"
    private const val WENT_IN = "WENT_IN"
    private const val BLOCKED = "BLOCKED"

    fun toRow(event: HistoryEvent): EventRow {
        val row = EventRow(atMs = event.atMs, app = event.app, kind = USAGE)
        return when (event) {
            is HistoryEvent.Usage -> row.copy(amount = event.seconds)
            is HistoryEvent.ShortForm -> row.copy(kind = SHORT_FORM, amount = event.seconds)
            is HistoryEvent.PauseShown -> row.copy(kind = PAUSE_SHOWN)
            is HistoryEvent.StayedOut -> row.copy(kind = STAYED_OUT)
            is HistoryEvent.WentIn ->
                row.copy(kind = WENT_IN, detail = event.after.name, amount = event.minutes)
            is HistoryEvent.Blocked -> row.copy(kind = BLOCKED, detail = event.what.name)
        }
    }

    /** The event in [row], or null if it is of a kind this version does not know. */
    fun toEvent(row: EventRow): HistoryEvent? = when (row.kind) {
        USAGE -> HistoryEvent.Usage(row.app, row.atMs, row.amount ?: 0)
        SHORT_FORM -> HistoryEvent.ShortForm(row.app, row.atMs, row.amount ?: 0)
        PAUSE_SHOWN -> HistoryEvent.PauseShown(row.app, row.atMs)
        STAYED_OUT -> HistoryEvent.StayedOut(row.app, row.atMs)
        WENT_IN -> Stop.entries.find { it.name == row.detail }
            ?.let { HistoryEvent.WentIn(row.app, row.atMs, it, row.amount) }
        BLOCKED -> Block.entries.find { it.name == row.detail }
            ?.let { HistoryEvent.Blocked(row.app, row.atMs, it) }
        else -> null
    }
}
