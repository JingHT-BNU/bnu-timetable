package org.crowkit.timetable_widget.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseGroupingTest {
    private fun course(
        name: String,
        weekday: Int,
        start: Int,
        end: Int,
        weeks: List<Int> = (1..16).toList(),
        location: String = "",
        teacher: String = "",
    ) = Course(
        id = "$name-$weekday-$start-$weeks",
        name = name,
        weekday = weekday,
        startPeriod = start,
        endPeriod = end,
        weeks = weeks,
        location = location,
        teacher = teacher,
        colorIndex = ScheduleLogic.stableColorIndex(name, COURSE_COLORS.size),
    )

    /** 测试账号课表的典型结构（全部课程周次范围 1-16）。 */
    private fun sampleCourses(): List<Course> = listOf(
        course("理论力学A", 1, 3, 4, location = "电106", teacher = "晁伟"),
        course("理论力学A", 3, 3, 4, location = "电106", teacher = "晁伟"),
        course("数学物理方法IIA", 1, 5, 6, location = "十110", teacher = "周彬"),
        course("数学物理方法IIA", 4, 1, 2, weeks = (2..16 step 2).toList(), location = "十110", teacher = "周彬"),
        course("形势与政策4", 1, 9, 10, weeks = (5..9).toList(), location = "十110", teacher = "单人俊"),
        course("近代物理学", 2, 7, 8, location = "七203", teacher = "章梅"),
        course("近代物理学", 4, 9, 10, location = "七203", teacher = "章梅"),
        course("国家安全导论", 3, 7, 8, weeks = (1..8).toList(), location = "七203", teacher = "毛睿"),
        course("男子健身健美", 2, 3, 4, location = "健美室1", teacher = "任越"),
    )

    @Test
    fun weekBoundsUseMinAndMaxOfAllCourses() {
        assertEquals(1 to 16, weekBounds(sampleCourses()))
        assertEquals(5 to 9, weekBounds(listOf(course("A", 1, 1, 2, weeks = (5..9).toList()))))
        assertEquals(null, weekBounds(emptyList()))
    }

    @Test
    fun formatWeekDisplayRelativeToWholeTerm() {
        val bounds = 1 to 16
        assertEquals("", formatWeekDisplay((1..16).toList(), bounds))
        assertEquals("双周", formatWeekDisplay((2..16 step 2).toList(), bounds))
        assertEquals("单周", formatWeekDisplay((1..15 step 2).toList(), bounds))
        assertEquals("5-9周", formatWeekDisplay((5..9).toList(), bounds))
        assertEquals("1-8周", formatWeekDisplay((1..8).toList(), bounds))
        assertEquals("1周", formatWeekDisplay(listOf(1), bounds))
        // 整个学期只有 5-9 周有课时，5-9 周就是全周，不显示
        assertEquals("", formatWeekDisplay((5..9).toList(), 5 to 9))
    }

    @Test
    fun onlyWeekdayDiffersIsShownInOneLine() {
        val group = buildCourseGroups(sampleCourses()).first { it.name == "理论力学A" }
        assertEquals(listOf("周一/三 3-4节 电106 晁伟"), group.lines)
        assertFalse(group.gapAfterFirstLine)
        assertEquals(2, group.entries.size)
    }

    @Test
    fun weekdayAndPeriodsDifferListEachEntrySeparatelyWithHalfLineGap() {
        val group = buildCourseGroups(sampleCourses()).first { it.name == "近代物理学" }
        assertEquals(listOf("七203 章梅", "周二 7-8节", "周四 9-10节"), group.lines)
        assertTrue(group.gapAfterFirstLine)
    }

    @Test
    fun weekIsShownFirstWhenWeeksDifferAndCommonLineHasHalfLineGap() {
        val group = buildCourseGroups(sampleCourses()).first { it.name == "数学物理方法IIA" }
        assertEquals(listOf("十110 周彬", "周一 5-6节", "双周 周四 1-2节"), group.lines)
        assertTrue(group.gapAfterFirstLine)
    }

    @Test
    fun singleEntryShowsAllInfoAndPartialWeeksFirst() {
        val groups = buildCourseGroups(sampleCourses())
        val xingshi = groups.first { it.name == "形势与政策4" }
        assertEquals(listOf("5-9周 周一 9-10节 十110 单人俊"), xingshi.lines)
        assertFalse(xingshi.gapAfterFirstLine)
        assertEquals(listOf("1-8周 周三 7-8节 七203 毛睿"), groups.first { it.name == "国家安全导论" }.lines)
        // 周次为全周时不显示周次
        assertEquals(listOf("周二 3-4节 健美室1 任越"), groups.first { it.name == "男子健身健美" }.lines)
    }

    @Test
    fun identicalEntriesAreShownOnlyOnce() {
        val courses = sampleCourses() + course("理论力学A", 1, 3, 4, location = "电106", teacher = "晁伟")
        val group = buildCourseGroups(courses).first { it.name == "理论力学A" }
        assertEquals(2, group.entries.size)
        assertEquals(listOf("周一/三 3-4节 电106 晁伟"), group.lines)
    }

    @Test
    fun onlyWeeksDifferIsShownInOneLine() {
        val courses = listOf(
            course("某课程", 1, 3, 4, weeks = (1..8).toList(), location = "电106", teacher = "晁伟"),
            course("某课程", 1, 3, 4, weeks = (9..16).toList(), location = "电106", teacher = "晁伟"),
            course("其他课程", 2, 1, 2, location = "x"),
        )
        val group = buildCourseGroups(courses).first { it.name == "某课程" }
        assertEquals(listOf("1-8周/9-16周 周一 3-4节 电106 晁伟"), group.lines)
        assertFalse(group.gapAfterFirstLine)
    }

    @Test
    fun onlyPeriodsDifferIsShownInOneLine() {
        val courses = listOf(
            course("某课程", 1, 3, 4, location = "电106", teacher = "晁伟"),
            course("某课程", 1, 5, 6, location = "电106", teacher = "晁伟"),
        )
        val group = buildCourseGroups(courses).first { it.name == "某课程" }
        assertEquals(listOf("3-4节/5-6节 周一 电106 晁伟"), group.lines)
        assertFalse(group.gapAfterFirstLine)
    }

    @Test
    fun onlyWeekdayDiffersWithPartialWeeksKeepsWeekFirstInOneLine() {
        val courses = listOf(
            course("某课程", 1, 3, 4, weeks = (5..9).toList(), location = "电106", teacher = "晁伟"),
            course("某课程", 3, 3, 4, weeks = (5..9).toList(), location = "电106", teacher = "晁伟"),
            course("其他课程", 2, 1, 2),
        )
        val group = buildCourseGroups(courses).first { it.name == "某课程" }
        assertEquals(listOf("5-9周 周一/三 3-4节 电106 晁伟"), group.lines)
        assertFalse(group.gapAfterFirstLine)
    }

    @Test
    fun commonInfoAndDifferingInfoAreSeparated() {
        val courses = listOf(
            course("某课程", 1, 3, 4, location = "电106", teacher = "晁伟"),
            course("某课程", 3, 5, 6, location = "电106", teacher = "晁伟"),
        )
        val group = buildCourseGroups(courses).first { it.name == "某课程" }
        assertEquals(listOf("电106 晁伟", "周一 3-4节", "周三 5-6节"), group.lines)
        assertTrue(group.gapAfterFirstLine)

        // 没有共同信息行时直接逐条展示，不需要额外空半行
        val noCommon = listOf(
            course("另一课程", 1, 3, 4, location = "电106", teacher = "晁伟"),
            course("另一课程", 3, 5, 6, location = "十110", teacher = "周彬"),
        )
        val other = buildCourseGroups(noCommon).first { it.name == "另一课程" }
        assertEquals(listOf("周一 3-4节 电106 晁伟", "周三 5-6节 十110 周彬"), other.lines)
        assertFalse(other.gapAfterFirstLine)
    }

    @Test
    fun groupsAreSortedByEarliestSchedule() {
        val names = buildCourseGroups(sampleCourses()).map { it.name }
        assertEquals(
            listOf("理论力学A", "数学物理方法IIA", "形势与政策4", "男子健身健美", "近代物理学", "国家安全导论"),
            names,
        )
    }

    @Test
    fun entriesSummaryForGroupDialog() {
        val entries = uniqueSortedEntries(sampleCourses().filter { it.name == "数学物理方法IIA" })
        val bounds = weekBounds(sampleCourses())
        assertEquals(listOf("周一 5-6节", "双周 周四 1-2节"), entries.map { entryScheduleLine(it, bounds) })
        assertTrue(entries.all { entryPlaceLine(it) == "十110 周彬" })
    }
}
