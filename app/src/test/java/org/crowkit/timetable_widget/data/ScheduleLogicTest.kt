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
        shortName: String = "",
    ) = Course(
        id = id,
        name = id,
        shortName = shortName,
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
    }

    @Test
    fun widgetAfterAllCoursesEndedShowsTomorrow() {
        val courses = listOf(
            course("A", weekday = 1, start = 1, end = 2),
            course("B", weekday = 1, start = 3, end = 4),
            course("T1", weekday = 2, start = 1, end = 2),
            course("T2", weekday = 2, start = 9, end = 11, weeks = listOf(2, 4)),
        )
        // 11:40：今天最后一节课刚好结束 → 直接展示明天（第 2 周周二）全天课程
        val plan = ScheduleLogic.widgetPlan(LocalDateTime.of(2026, 9, 14, 11, 40), semester, courses)
        assertTrue(plan.configured)
        assertTrue(plan.showTomorrow)
        assertEquals(LocalDate.of(2026, 9, 15), plan.date)
        assertEquals(2, plan.week)
        assertEquals(listOf("T1", "T2"), plan.courses.map { it.id })
        assertEquals(2, plan.dayTotalCount)

        // 20:59 仍是明天课表
        val lateEvening = ScheduleLogic.widgetPlan(LocalDateTime.of(2026, 9, 14, 20, 59), semester, courses)
        assertTrue(lateEvening.showTomorrow)
        assertEquals(listOf("T1", "T2"), lateEvening.courses.map { it.id })
    }

    @Test
    fun widgetWithoutAnyCourseTodayShowsTomorrow() {
        val courses = listOf(course("D", weekday = 2, start = 1, end = 2))
        // 周一没有任何课：也展示明天（周二）的课程
        val plan = ScheduleLogic.widgetPlan(LocalDateTime.of(2026, 9, 14, 8, 0), semester, courses)
        assertTrue(plan.showTomorrow)
        assertEquals(LocalDate.of(2026, 9, 15), plan.date)
        assertEquals(listOf("D"), plan.courses.map { it.id })
        assertEquals(1, plan.dayTotalCount)

        // 明天也没有课：showTomorrow 仍为 true，列表为空，日期为明天
        val emptyPlan = ScheduleLogic.widgetPlan(LocalDateTime.of(2026, 9, 15, 22, 0), semester, courses)
        // 21:00 后：明天是周三（第 2 周），没有课
        assertTrue(emptyPlan.showTomorrow)
        assertEquals(LocalDate.of(2026, 9, 16), emptyPlan.date)
        assertTrue(emptyPlan.courses.isEmpty())
        assertEquals(0, emptyPlan.dayTotalCount)
    }

    @Test
    fun widgetAfter21ShowsTomorrowsFullDay() {
        val courses = listOf(
            course("A", weekday = 1, start = 1, end = 2),
            course("T1", weekday = 2, start = 1, end = 2),
            course("T2", weekday = 2, start = 9, end = 11, weeks = listOf(2, 4)),
            course("T3", weekday = 2, start = 3, end = 4, weeks = listOf(3)),
        )
        // 21:00 起切换为明天（第 2 周周二）全天课程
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

        // 距离开学还有很久：今天、明天都不在教学周内
        val outOfTerm = ScheduleLogic.widgetPlan(LocalDateTime.of(2026, 8, 1, 9, 0), semester, listOf(course("A", 6, 1, 2)))
        assertTrue(outOfTerm.configured)
        assertFalse(outOfTerm.inTeachingRange)
        assertTrue(outOfTerm.courses.isEmpty())

        // 开学前一天：今天不在教学周内，但明天（第一周周一）有课，展示明天课程
        val dayBefore = ScheduleLogic.widgetPlan(LocalDateTime.of(2026, 9, 6, 15, 0), semester, listOf(course("A", 1, 1, 2)))
        assertTrue(dayBefore.showTomorrow)
        assertEquals(LocalDate.of(2026, 9, 7), dayBefore.date)
        assertTrue(dayBefore.inTeachingRange)
        assertEquals(1, dayBefore.week)
        assertEquals(listOf("A"), dayBefore.courses.map { it.id })
    }

    @Test
    fun nextBoundaryPicksCourseStartEndNinePmAndMidnight() {
        val courses = listOf(
            course("A", weekday = 1, start = 1, end = 2),
            course("B", weekday = 1, start = 3, end = 4),
            course("T", weekday = 2, start = 9, end = 11),
        )
        // 09:00 -> A 09:40 结束（B 还在，仍展示今天）
        assertEquals(
            LocalDateTime.of(2026, 9, 14, 9, 40),
            ScheduleLogic.nextBoundary(LocalDateTime.of(2026, 9, 14, 9, 0), semester, courses),
        )
        // 09:45 -> B 10:00 开始（标记“上课中”）
        assertEquals(
            LocalDateTime.of(2026, 9, 14, 10, 0),
            ScheduleLogic.nextBoundary(LocalDateTime.of(2026, 9, 14, 9, 45), semester, courses),
        )
        // 11:45 -> 今天已全部结束，正在展示明天课表；下一次变化是次日零点
        assertEquals(
            LocalDateTime.of(2026, 9, 15, 0, 0),
            ScheduleLogic.nextBoundary(LocalDateTime.of(2026, 9, 14, 11, 45), semester, courses),
        )
        // 21:30 -> 次日零点（“明天”变“今天”）
        assertEquals(
            LocalDateTime.of(2026, 9, 15, 0, 0),
            ScheduleLogic.nextBoundary(LocalDateTime.of(2026, 9, 14, 21, 30), semester, courses),
        )
    }

    @Test
    fun nextBoundaryUsesNinePmWhenLateCourseStillOngoing() {
        // 第 12 节 20:45-21:30：20:50 时仍在“今天”，21:00 先切换到明天课表
        val courses = listOf(
            course("L", weekday = 1, start = 11, end = 12),
            course("T", weekday = 2, start = 1, end = 2),
        )
        val plan = ScheduleLogic.widgetPlan(LocalDateTime.of(2026, 9, 14, 20, 50), semester, courses)
        assertFalse(plan.showTomorrow)
        assertEquals(listOf("L"), plan.courses.map { it.id })
        assertEquals(
            LocalDateTime.of(2026, 9, 14, 21, 0),
            ScheduleLogic.nextBoundary(LocalDateTime.of(2026, 9, 14, 20, 50), semester, courses),
        )
    }

    @Test
    fun shortNameIsUsedForDisplay() {
        val plain = course("毛泽东思想和中国特色社会主义理论体系概论", 2, 9, 10)
        assertEquals("毛泽东思想和中国特色社会主义理论体系概论", plain.displayName)
        val shortened = plain.copy(shortName = "毛概")
        assertEquals("毛概", shortened.displayName)
    }

    @Test
    fun stableColorIndexIsDeterministic() {
        val first = ScheduleLogic.stableColorIndex("PHY11001", COURSE_COLORS.size)
        assertEquals(first, ScheduleLogic.stableColorIndex("PHY11001", COURSE_COLORS.size))
        assertTrue(first in COURSE_COLORS.indices)
    }
}
