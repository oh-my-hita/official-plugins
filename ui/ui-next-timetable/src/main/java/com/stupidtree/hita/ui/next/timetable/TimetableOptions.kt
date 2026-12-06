package com.stupidtree.hita.ui.next.timetable

internal enum class TimetableDensity(val persistedValue: String, val label: String, val rowHeightDp: Int) {
    COMPACT("compact", "紧凑", 44),
    COMFORTABLE("comfortable", "舒适", 64),
}

internal class TimetableDensityPreference(
    private val readValue: () -> String?,
    private val writeValue: (String) -> Unit,
) {
    fun read(): TimetableDensity {
        val stored = readValue()
        return TimetableDensity.entries.firstOrNull { it.persistedValue == stored }
            ?: TimetableDensity.COMFORTABLE
    }

    fun write(density: TimetableDensity) = writeValue(density.persistedValue)
}

/** A single unused period is left inert; only consecutive free periods get a shortcut. */
internal fun findFreePeriodRanges(periodCount: Int, occupied: List<IntRange>): List<IntRange> {
    if (periodCount < 2) return emptyList()
    val busy = BooleanArray(periodCount)
    occupied.forEach { range ->
        for (period in maxOf(1, range.first)..minOf(periodCount, range.last)) busy[period - 1] = true
    }
    val gaps = mutableListOf<IntRange>()
    var first = 1
    for (period in 1..(periodCount + 1)) {
        if (period <= periodCount && !busy[period - 1]) continue
        if (period - first >= 2) gaps += first until period
        first = period + 1
    }
    return gaps
}
