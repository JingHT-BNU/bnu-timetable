package org.crowkit.timetable_widget.data

/** 北师大教学作息时间（教务处公布）：1-12 节。 */
object PeriodTimes {
    val PERIODS: List<Pair<String, String>> = listOf(
        "08:00" to "08:45",
        "08:55" to "09:40",
        "10:00" to "10:45",
        "10:55" to "11:40",
        "13:30" to "14:15",
        "14:25" to "15:10",
        "15:30" to "16:15",
        "16:25" to "17:10",
        "18:00" to "18:45",
        "18:55" to "19:40",
        "19:50" to "20:35",
        "20:45" to "21:30",
    )

    val COUNT: Int get() = PERIODS.size

    fun coercePeriod(period: Int): Int = period.coerceIn(1, COUNT)

    fun startLabel(period: Int): String = PERIODS[coercePeriod(period) - 1].first

    fun endLabel(period: Int): String = PERIODS[coercePeriod(period) - 1].second

    fun startMinutes(period: Int): Int = toMinutes(startLabel(period))

    fun endMinutes(period: Int): Int = toMinutes(endLabel(period))

    fun toMinutes(hhmm: String): Int {
        val parts = hhmm.split(":")
        return (parts.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (parts.getOrNull(1)?.toIntOrNull() ?: 0)
    }

    fun rangeLabel(startPeriod: Int, endPeriod: Int): String {
        val start = coercePeriod(minOf(startPeriod, endPeriod))
        val end = coercePeriod(maxOf(startPeriod, endPeriod))
        return if (start == end) "第${start}节" else "第${start}-${end}节"
    }

    fun timeRange(startPeriod: Int, endPeriod: Int): String {
        val start = coercePeriod(minOf(startPeriod, endPeriod))
        val end = coercePeriod(maxOf(startPeriod, endPeriod))
        return "${startLabel(start)}-${endLabel(end)}"
    }

    /** 某一时刻正在上的节次（不在任何一节课内时返回 null）。 */
    fun periodAt(minuteOfDay: Int): Int? {
        for (p in 1..COUNT) {
            if (minuteOfDay in startMinutes(p) until endMinutes(p)) return p
        }
        return null
    }
}
