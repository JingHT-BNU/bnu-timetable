package org.crowkit.timetable_widget.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** 小组件在某一个时刻展示的内容。 */
data class WidgetPlan(
    val configured: Boolean,
    /** true 表示展示明天全天课程（21:00 之后，或今天课程已全部结束）。 */
    val showTomorrow: Boolean,
    val date: LocalDate,
    val week: Int?,
    val inTeachingRange: Boolean,
    /** 要展示的课程列表（展示今天时只包含尚未结束的课程）。 */
    val courses: List<Course>,
    /** 当天（或明天）全天的课程总数。 */
    val dayTotalCount: Int,
    val now: LocalDateTime,
) {
    val nowMinuteOfDay: Int get() = now.hour * 60 + now.minute

    fun isOngoing(course: Course): Boolean {
        val minute = nowMinuteOfDay
        return minute >= PeriodTimes.startMinutes(course.startPeriod) && minute < PeriodTimes.endMinutes(course.endPeriod)
    }
}

/**
 * 课表的核心计算逻辑（纯函数，方便单元测试）：
 * - 根据第一周周一计算某天是第几周
 * - 计算某周某天的课程
 * - 计算桌面小组件此刻应展示的课程
 * - 计算小组件下一次需要刷新内容的时刻
 */
object ScheduleLogic {
    /** 21:00 之后小组件切换为展示明天全天课程。 */
    const val TOMORROW_SWITCH_MINUTE = 21 * 60

    const val DISPLAY_WEEK_MAX = 30

    private val DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun weekOf(date: LocalDate, firstWeekMonday: LocalDate): Int =
        Math.floorDiv(ChronoUnit.DAYS.between(firstWeekMonday, date), 7L).toInt() + 1

    fun mondayOfWeek(date: LocalDate): LocalDate = date.minusDays((date.dayOfWeek.value - 1).toLong())

    fun dateOf(week: Int, weekday: Int, firstWeekMonday: LocalDate): LocalDate =
        firstWeekMonday.plusWeeks((week - 1).toLong()).plusDays((weekday - 1).toLong())

    fun clampWeek(week: Int): Int = week.coerceIn(1, DISPLAY_WEEK_MAX)

    fun coursesOn(date: LocalDate, week: Int, courses: List<Course>): List<Course> {
        val weekday = date.dayOfWeek.value
        return courses
            .filter { it.weekday == weekday && week in it.weeks }
            .sortedWith(compareBy({ it.startPeriod }, { it.endPeriod }, { it.name }))
    }

    /** 某一周某天的课程（按节次排序）。 */
    fun coursesForDay(week: Int, weekday: Int, courses: List<Course>): List<Course> =
        courses
            .filter { it.weekday == weekday && week in it.weeks }
            .sortedWith(compareBy({ it.startPeriod }, { it.endPeriod }, { it.name }))

    /**
     * 小组件展示规则：
     * - 每天 21:00 前：展示今天尚未结束的课程（正在上的课保留并标记“上课中”）；
     *   如果今天课程已全部结束（或今天没有课），则展示明天全天的课程
     * - 每天 21:00 起：展示明天全天的课程
     */
    fun widgetPlan(now: LocalDateTime, semester: SemesterConfig?, courses: List<Course>): WidgetPlan {
        val today = now.toLocalDate()
        val minute = now.hour * 60 + now.minute
        if (semester == null) {
            return WidgetPlan(
                configured = false,
                showTomorrow = false,
                date = today,
                week = null,
                inTeachingRange = false,
                courses = emptyList(),
                dayTotalCount = 0,
                now = now,
            )
        }

        fun tomorrowPlan(): WidgetPlan {
            val tomorrow = today.plusDays(1)
            val week = weekOf(tomorrow, semester.firstWeekMonday)
            val inRange = week in 1..DISPLAY_WEEK_MAX
            val list = if (inRange) coursesOn(tomorrow, week, courses) else emptyList()
            return WidgetPlan(
                configured = true,
                showTomorrow = true,
                date = tomorrow,
                week = week,
                inTeachingRange = inRange,
                courses = list,
                dayTotalCount = list.size,
                now = now,
            )
        }

        if (minute >= TOMORROW_SWITCH_MINUTE) return tomorrowPlan()

        val week = weekOf(today, semester.firstWeekMonday)
        val inRange = week in 1..DISPLAY_WEEK_MAX
        val allToday = if (inRange) coursesOn(today, week, courses) else emptyList()
        val remaining = allToday.filter { PeriodTimes.endMinutes(it.endPeriod) > minute }
        if (remaining.isEmpty()) {
            // 今天课程已全部结束（或今天没有课）：直接展示明天全天的课程
            return tomorrowPlan()
        }
        return WidgetPlan(
            configured = true,
            showTomorrow = false,
            date = today,
            week = week,
            inTeachingRange = inRange,
            courses = remaining,
            dayTotalCount = allToday.size,
            now = now,
        )
    }

    /**
     * 下一次小组件内容会发生变化的时刻：
     * - 正在展示今天剩余课程时：下一节课开始/结束，或 21:00 切换为明天课表
     * - 正在展示明天全天课程时（21:00 后或今天已结束）：次日零点（“明天”变成“今天”）
     */
    fun nextBoundary(now: LocalDateTime, semester: SemesterConfig?, courses: List<Course>): LocalDateTime {
        val today = now.toLocalDate()
        val plan = widgetPlan(now, semester, courses)
        if (!plan.configured || plan.showTomorrow) {
            return today.plusDays(1).atStartOfDay()
        }
        val minute = now.hour * 60 + now.minute
        val candidates = mutableListOf<LocalDateTime>()
        candidates.add(today.atTime(21, 0))
        plan.courses.forEach { course ->
            val start = PeriodTimes.startMinutes(course.startPeriod)
            val end = PeriodTimes.endMinutes(course.endPeriod)
            if (start > minute) candidates.add(today.atStartOfDay().plusMinutes(start.toLong()))
            if (end > minute) candidates.add(today.atStartOfDay().plusMinutes(end.toLong()))
        }
        return candidates.filter { it.isAfter(now) }.minOrNull() ?: today.plusDays(1).atStartOfDay()
    }

    fun weekdayName(weekday: Int): String = when (weekday.coerceIn(1, 7)) {
        1 -> "周一"
        2 -> "周二"
        3 -> "周三"
        4 -> "周四"
        5 -> "周五"
        6 -> "周六"
        else -> "周日"
    }

    fun weekdayCharacter(weekday: Int): String = weekdayName(weekday).removePrefix("周")

    fun formatDate(date: LocalDate): String = "${date.monthValue}月${date.dayOfMonth}日"

    fun formatDateWithWeekday(date: LocalDate): String = "${formatDate(date)} ${weekdayName(date.dayOfWeek.value)}"

    fun formatDateTime(epochMillis: Long): String =
        java.time.Instant.ofEpochMilli(epochMillis).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime().format(DATE_TIME_FORMAT)

    /** 课程周次的展示文本：优先使用原始写法（如 1-16双周），否则压缩周次列表。 */
    fun weekLabel(course: Course): String =
        course.weekText.trim().ifEmpty { WeekSpec.compact(course.weeks) }

    /** 根据课程名称生成稳定的颜色下标，保证同名课程在周课表和小组件中颜色一致。 */
    fun stableColorIndex(key: String, paletteSize: Int): Int {
        if (paletteSize <= 0) return 0
        return Math.floorMod(key.hashCode(), paletteSize)
    }
}
