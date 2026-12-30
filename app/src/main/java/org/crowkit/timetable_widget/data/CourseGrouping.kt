package org.crowkit.timetable_widget.data

/** 课程管理页中按「课程全名」合并后的一门课程展示数据。 */
data class CourseGroupDisplay(
    val name: String,
    val shortName: String,
    /** 去重后的上课安排（星期、节次、地点、教师、周次完全相同的只保留一条）。 */
    val entries: List<Course>,
    /** 标题行之后的展示行，例如 ["3-4节 电106 晁伟", "周一/周三"]。 */
    val lines: List<String>,
    val colorIndex: Int,
    val sortWeekday: Int,
    val sortStartPeriod: Int,
    val sortEndPeriod: Int,
)

/** 全部课程周次的最小值 m 与最大值 M，作为学期全部周的上下限。 */
fun weekBounds(courses: List<Course>): Pair<Int, Int>? {
    var min = Int.MAX_VALUE
    var max = Int.MIN_VALUE
    for (course in courses) {
        for (week in course.weeks) {
            if (week < min) min = week
            if (week > max) max = week
        }
    }
    return if (min <= max) min to max else null
}

/** 节次展示：3-4节 / 5节。 */
fun periodsText(startPeriod: Int, endPeriod: Int): String =
    if (startPeriod == endPeriod) "${startPeriod}节" else "${startPeriod}-${endPeriod}节"

/**
 * 课程管理页的周次展示：
 * - 周次正好是全部周 [m..M] → 不显示（返回空字符串）
 * - 正好是全部单周 / 全部双周 → "单周" / "双周"
 * - 连续的单/双周段 → 如 "2-12双周"
 * - 其他 → 如 "5-9周"、"1-3,5周"
 */
fun formatWeekDisplay(weeks: Collection<Int>, bounds: Pair<Int, Int>?): String {
    val sorted = weeks.distinct().sorted()
    if (sorted.isEmpty()) return ""
    if (bounds == null) return WeekSpec.compact(sorted)
    val (m, max) = bounds
    val full = (m..max).toList()
    if (sorted == full) return ""
    val evenFull = full.filter { it % 2 == 0 }
    val oddFull = full.filter { it % 2 == 1 }
    if (evenFull.size >= 2 && sorted == evenFull) return "双周"
    if (oddFull.size >= 2 && sorted == oddFull) return "单周"
    if (sorted.size >= 2 && sorted.zipWithNext().all { (a, b) -> b - a == 2 }) {
        val suffix = if (sorted.first() % 2 == 0) "双周" else "单周"
        return "${sorted.first()}-${sorted.last()}$suffix"
    }
    if (sorted.size == 1) return "${sorted.first()}周"
    return WeekSpec.compact(sorted)
}

/** 某条安排在组内展示用的周次（非全周时返回文字，全周返回空）。 */
fun weekDisplayOrEmpty(course: Course, bounds: Pair<Int, Int>?): String =
    formatWeekDisplay(course.weeks, bounds)

/** 某条安排的一行摘要：[周次] 周X X-Y节。 */
fun entryScheduleLine(course: Course, bounds: Pair<Int, Int>?): String = buildList {
    val week = weekDisplayOrEmpty(course, bounds)
    if (week.isNotEmpty()) add(week)
    add(ScheduleLogic.weekdayName(course.weekday))
    add(periodsText(course.startPeriod, course.endPeriod))
}.joinToString(" ")

/** 某条安排的地点/教师摘要。 */
fun entryPlaceLine(course: Course): String =
    listOf(course.location, course.teacher).filter { it.isNotBlank() }.joinToString(" ")

/** 同名课程的上课安排去重（周次、星期、节次、地点、教师完全相同视为同一条）并按时间排序。 */
fun uniqueSortedEntries(courses: List<Course>): List<Course> =
    courses.sortedWith(
        compareBy(
            { it.weekday },
            { it.startPeriod },
            { it.endPeriod },
            { it.location },
            { it.teacher },
            { it.weeks.firstOrNull() ?: 0 },
        )
    ).distinctBy { entryIdentity(it) }

/** 按课程全名合并、去重并生成展示行。 */
fun buildCourseGroups(courses: List<Course>): List<CourseGroupDisplay> {
    val bounds = weekBounds(courses)
    return courses.groupBy { it.name }
        .map { (name, list) ->
            val entries = uniqueSortedEntries(list)
            val first = entries.first()
            CourseGroupDisplay(
                name = name,
                shortName = list.firstOrNull { it.shortName.isNotBlank() }?.shortName.orEmpty(),
                entries = entries,
                lines = buildGroupLines(entries, bounds),
                colorIndex = list.firstOrNull { !it.isSynced }?.colorIndex ?: first.colorIndex,
                sortWeekday = first.weekday,
                sortStartPeriod = first.startPeriod,
                sortEndPeriod = first.endPeriod,
            )
        }
        .sortedWith(compareBy({ it.sortWeekday }, { it.sortStartPeriod }, { it.sortEndPeriod }, { it.name }))
}

private fun entryIdentity(course: Course): List<Any> =
    listOf(course.weeks, course.weekday, course.startPeriod, course.endPeriod, course.location, course.teacher)

/**
 * 生成课程卡片标题行以下的展示行：
 * - 只有一条安排：一行展示全部信息（周次排第一，全周不显示）
 * - 只有一种信息不同：第二行展示相同信息，第三行用 "/" 展示所有不同取值（如 周一/周三）
 * - 两种及以上信息不同：先展示共同的地点/教师（以及共同的非全周周次），再逐条分行展示
 *   各自不同的信息，周次排第一（如 "双周 周四 1-2节"）
 */
internal fun buildGroupLines(entries: List<Course>, bounds: Pair<Int, Int>?): List<String> {
    if (entries.isEmpty()) return emptyList()
    if (entries.size == 1) {
        val c = entries[0]
        return listOf(
            buildList {
                val week = weekDisplayOrEmpty(c, bounds)
                if (week.isNotEmpty()) add(week)
                add(ScheduleLogic.weekdayName(c.weekday))
                add(periodsText(c.startPeriod, c.endPeriod))
                if (c.location.isNotBlank()) add(c.location)
                if (c.teacher.isNotBlank()) add(c.teacher)
            }.joinToString(" ")
        )
    }

    val weeksDiffer = entries.map { it.weeks }.distinct().size > 1
    val weekdayDiffer = entries.map { it.weekday }.distinct().size > 1
    val periodsDiffer = entries.map { it.startPeriod to it.endPeriod }.distinct().size > 1
    val locationDiffer = entries.map { it.location }.distinct().size > 1
    val teacherDiffer = entries.map { it.teacher }.distinct().size > 1
    val differingCount = listOf(weeksDiffer, weekdayDiffer, periodsDiffer, locationDiffer, teacherDiffer).count { it }
    val first = entries[0]

    if (differingCount == 1) {
        val commonLine = buildList {
            if (!weeksDiffer) {
                val week = weekDisplayOrEmpty(first, bounds)
                if (week.isNotEmpty()) add(week)
            }
            if (!weekdayDiffer) add(ScheduleLogic.weekdayName(first.weekday))
            if (!periodsDiffer) add(periodsText(first.startPeriod, first.endPeriod))
            if (!locationDiffer && first.location.isNotBlank()) add(first.location)
            if (!teacherDiffer && first.teacher.isNotBlank()) add(first.teacher)
        }.joinToString(" ")
        val slashLine = when {
            weekdayDiffer -> entries.map { ScheduleLogic.weekdayName(it.weekday) }.distinct().joinToString("/")
            weeksDiffer -> entries.map { course ->
                weekDisplayOrEmpty(course, bounds).ifEmpty {
                    bounds?.let { "${it.first}-${it.second}周" } ?: WeekSpec.compact(course.weeks)
                }
            }.distinct().joinToString("/")
            periodsDiffer -> entries.map { periodsText(it.startPeriod, it.endPeriod) }.distinct().joinToString("/")
            locationDiffer -> entries.map { it.location.ifBlank { "未填写" } }.distinct().joinToString("/")
            teacherDiffer -> entries.map { it.teacher.ifBlank { "未填写" } }.distinct().joinToString("/")
            else -> ""
        }
        return listOf(commonLine, slashLine).filter { it.isNotBlank() }
    }

    // 两种及以上信息不同：共同信息一行（周次、地点、教师中相同的部分），其余逐条分行
    val commonLine = buildList {
        if (!weeksDiffer) {
            val week = weekDisplayOrEmpty(first, bounds)
            if (week.isNotEmpty()) add(week)
        }
        if (!locationDiffer && first.location.isNotBlank()) add(first.location)
        if (!teacherDiffer && first.teacher.isNotBlank()) add(first.teacher)
    }.joinToString(" ")
    val variantLines = entries.map { course ->
        buildList {
            if (weeksDiffer) {
                val week = weekDisplayOrEmpty(course, bounds)
                if (week.isNotEmpty()) add(week)
            }
            add(ScheduleLogic.weekdayName(course.weekday))
            add(periodsText(course.startPeriod, course.endPeriod))
            if (locationDiffer && course.location.isNotBlank()) add(course.location)
            if (teacherDiffer && course.teacher.isNotBlank()) add(course.teacher)
        }.joinToString(" ")
    }
    return listOf(commonLine).filter { it.isNotBlank() } + variantLines
}
