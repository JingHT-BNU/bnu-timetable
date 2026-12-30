package org.crowkit.timetable_widget.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ScheduleLogicTest {
    private val monday = LocalDate.of(2026, 9, 7)
    private val semester = SemesterConfig(xn = "2026", term = 1, firstWeekMonday = monday)

    private fun course(
        id: String,
        weekday: Int,
        start: Int,
        end: Int,
        weeks: List<Int> = (1..16).toList(),
    ) = Course(
        id = id,
        name = id,
        weekday = weekday,
        startPeriod = start,
        endPeriod = end,
        weeks = weeks,
    )

    @Test
    fun semesterLabelsFollowBnuConvention() {
        assertEquals("2026-2027学年第一学期", semester.label)
        assertEquals("0", semester.xqm)
        assertEquals("2026-2027学年第二学期", semester.copy(term = 2).label)
        assertEquals("1", semester.copy(term = 2).xqm)
    }

    @Test
    fun weekMathUsesFirstWeekMonday() {
        assertEquals(1, ScheduleLogic.weekOf(LocalDate.of(2026, 9, 7), monday))
        assertEquals(1, ScheduleLogic.weekOf(LocalDate.of(2026, 9, 13), monday))
        assertEquals(2, ScheduleLogic.weekOf(LocalDate.of(2026, 9, 14), monday))
        assertEquals(0, ScheduleLogic.weekOf(LocalDate.of(2026, 9, 6), monday))
        assertEquals(18, ScheduleLogic.weekOf(LocalDate.of(2027, 1, 4), monday))
        assertEquals(LocalDate.of(2026, 9, 23), ScheduleLogic.dateOf(3, 3, monday))
        assertEquals(monday, ScheduleLogic.mondayOfWeek(LocalDate.of(2026, 9, 13)))
        assertEquals(LocalDate.of(2026, 9, 7), ScheduleLogic.mondayOfWeek(LocalDate.of(2026, 9, 7)))
    }

    @Test
    fun bnuBellSchedule() {
        assertEquals(12, PeriodTimes.COUNT)
        assertEquals("08:00", PeriodTimes.startLabel(1))
        assertEquals("09:40", PeriodTimes.endLabel(2))
        assertEquals("13:30", PeriodTimes.startLabel(5))
        assertEquals("21:30", PeriodTimes.endLabel(12))
        assertEquals("08:00-09:40", PeriodTimes.timeRange(1, 2))
        assertEquals("第3-4节", PeriodTimes.rangeLabel(3, 4))
        assertEquals("第5节", PeriodTimes.rangeLabel(5, 5))
        assertEquals(3, PeriodTimes.periodAt(PeriodTimes.toMinutes("10:10")))
        assertEquals(null, PeriodTimes.periodAt(PeriodTimes.toMinutes("09:50")))
    }

    @Test
    fun widgetBefore21ShowsOnlyCoursesNotYetEnded() {
        val courses = listOf(
            course("A", weekday = 1, start = 1, end = 2),
            course("B", weekday = 1, start = 3, end = 4),
            course("C", weekday = 1, start = 5, end = 6, weeks = listOf(1)),
            course("D", weekday = 2, start = 1, end = 2),
        )
        // 2026-09-14 是第 2 周周一 09:00：A 正在上，B 还没开始，C 本周不上
        val plan = ScheduleLogic.widgetPlan(LocalDateTime.of(2026, 9, 14, 9, 0), semester, courses)
        assertTrue(plan.configured)
        assertFalse(plan.showTomorrow)
        assertEquals(LocalDate.of(2026, 9, 14), plan.date)
        assertEquals(2, plan.week)
        assertEquals(listOf("A", "B"), plan.courses.map { it.id })
        assertEquals(2, plan.dayTotalCount)
        assertTrue(plan.isOngoing(courses[0]))
        assertFalse(plan.isOngoing(courses[1]))

        // 11:40 时 B 刚好结束（end == now），今天课程全部结束
        val ended = ScheduleLogic.widgetPlan(LocalDateTime.of(2026, 9, 14, 11, 40), semester, courses)
        assertTrue(ended.courses.isEmpty())
        assertEquals(2, ended.dayTotalCount)
        assertFalse(ended.showTomorrow)
    }

    @Test
    fun widgetAfter21ShowsTomorrowsFullDay() {
        val courses = listOf(
            course("A", weekday = 1, start = 1, end = 2),
            course("T1", weekday = 2, start = 1, end = 2),
            course("T2", weekday = 2, start = 9, end = 11, weeks = listOf(2, 4)),
            course("T3", weekday = 2, start = 3, end = 4, weeks = listOf(3)),
        )
        // 20:59 仍然是今天
        val before = ScheduleLogic.widgetPlan(LocalDateTime.of(2026, 9, 14, 20, 59), semester, courses)
        assertFalse(before.showTomorrow)
        assertTrue(before.courses.isEmpty())
        // 21:00 起切换为明天（第 2 周周二）全天课程，按节次排序
        val after = ScheduleLogic.widgetPlan(LocalDateTime.of(2026, 9, 14, 21, 0), semester, courses)
        assertTrue(after.showTomorrow)
        assertEquals(LocalDate.of(2026, 9, 15), after.date)
        assertEquals(listOf("T1", "T2"), after.courses.map { it.id })
        assertEquals(2, after.dayTotalCount)
        assertFalse(after.isOngoing(courses[2]))
    }

    @Test
    fun widgetHandlesUnconfiguredAndOutOfTerm() {
        val empty = ScheduleLogic.widgetPlan(LocalDateTime.of(2026, 9, 14, 9, 0), null, emptyList())
        assertFalse(empty.configured)

        val outOfTerm = ScheduleLogic.widgetPlan(LocalDateTime.of(2026, 8, 1, 9, 0), semester, listOf(course("A", 6, 1, 2)))
        assertTrue(outOfTerm.configured)
        assertFalse(outOfTerm.inTeachingRange)
        assertTrue(outOfTerm.courses.isEmpty())
    }

    @Test
    fun nextBoundaryPicksCourseStartEndAndNinePm() {
        val courses = listOf(
            course("A", weekday = 1, start = 1, end = 2),
            course("B", weekday = 1, start = 3, end = 4),
            course("T", weekday = 2, start = 9, end = 11),
        )
        // 09:00 -> A 09:40 结束
        assertEquals(
            LocalDateTime.of(2026, 9, 14, 9, 40),
            ScheduleLogic.nextBoundary(LocalDateTime.of(2026, 9, 14, 9, 0), semester, courses),
        )
        // 09:45 -> B 10:00 开始（标记“上课中”）
        assertEquals(
            LocalDateTime.of(2026, 9, 14, 10, 0),
            ScheduleLogic.nextBoundary(LocalDateTime.of(2026, 9, 14, 9, 45), semester, courses),
        )
        // 11:45 -> 21:00 切换为明日课表
        assertEquals(
            LocalDateTime.of(2026, 9, 14, 21, 0),
            ScheduleLogic.nextBoundary(LocalDateTime.of(2026, 9, 14, 11, 45), semester, courses),
        )
        // 21:30 -> 次日零点（“明天”变“今天”）
        assertEquals(
            LocalDateTime.of(2026, 9, 15, 0, 0),
            ScheduleLogic.nextBoundary(LocalDateTime.of(2026, 9, 14, 21, 30), semester, courses),
        )
    }

    @Test
    fun stableColorIndexIsDeterministic() {
        val first = ScheduleLogic.stableColorIndex("PHY11001", COURSE_COLORS.size)
        assertEquals(first, ScheduleLogic.stableColorIndex("PHY11001", COURSE_COLORS.size))
        assertTrue(first in COURSE_COLORS.indices)
    }
}
