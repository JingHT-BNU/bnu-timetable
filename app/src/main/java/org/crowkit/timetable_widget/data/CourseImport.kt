package org.crowkit.timetable_widget.data

import org.crowkit.timetable_widget.jiaowu.JiaowuSchedule
import org.crowkit.timetable_widget.jiaowu.JiaowuSelectedCourse

/**
 * 把教务 SDK 返回的已选课程（一条记录可能包含多条上课安排）转换成应用内的 [Course] 列表。
 * 同一门课在周课表和小组件中使用相同的颜色；班级只保存班级号（如 "03"），不保存 "课程代码-班级号"。
 * 课程不区分来源，导入的课程与手动添加的课程在数据结构上完全一致。
 */
fun JiaowuSelectedCourse.toAppCourses(): List<Course> {
    val displayName = courseName.trim().ifEmpty { courseCode }
    val colorIndex = ScheduleLogic.stableColorIndex(displayName, COURSE_COLORS.size)
    val baseId = pkid.ifBlank { "$courseCode-$classNumber" }
    return mergeSameSlotSchedules(schedules).mapIndexed { index, (schedule, weekText) ->
        Course(
            id = "jw:$baseId:$index",
            name = displayName,
            shortName = "",
            teacher = teacher.trim(),
            location = schedule.location,
            weekday = schedule.weekday,
            startPeriod = schedule.startPeriod,
            endPeriod = schedule.endPeriod,
            weeks = schedule.weeks,
            weekText = weekText,
            courseCode = courseCode,
            classNumber = classNumber,
            credit = formatCredit(credits),
            note = "",
            colorIndex = colorIndex,
        )
    }
}

/**
 * 教务接口常把同一门课同一时间段按周次拆成多行，例如「形势与政策4」周一下午 9-10 节
 * 会返回 5-6周、7周、8周、9周 四条。这里把星期、节次、地点都相同的安排合并周次
 * （合并后 5-6、7、8、9 -> 5-9 周）；只有一条时保留接口原始周次写法（如 1-16双周）。
 */
internal fun mergeSameSlotSchedules(schedules: List<JiaowuSchedule>): List<Pair<JiaowuSchedule, String>> {
    data class Group(
        val weekday: Int,
        val startPeriod: Int,
        val endPeriod: Int,
        val location: String,
        val first: JiaowuSchedule,
        var weeks: List<Int>,
        var originalWeekSpec: String,
        var merged: Boolean,
    )

    val groups = mutableListOf<Group>()
    for (schedule in schedules) {
        val existing = groups.firstOrNull {
            it.weekday == schedule.weekday &&
                it.startPeriod == schedule.startPeriod &&
                it.endPeriod == schedule.endPeriod &&
                it.location == schedule.location
        }
        if (existing == null) {
            groups.add(
                Group(
                    weekday = schedule.weekday,
                    startPeriod = schedule.startPeriod,
                    endPeriod = schedule.endPeriod,
                    location = schedule.location,
                    first = schedule,
                    weeks = schedule.weeks,
                    originalWeekSpec = schedule.weekSpec,
                    merged = false,
                )
            )
        } else {
            existing.weeks = (existing.weeks + schedule.weeks).distinct().sorted()
            existing.merged = true
        }
    }
    return groups.map { group ->
        val weekText = if (group.merged) WeekSpec.compact(group.weeks) else group.originalWeekSpec
        group.first.copy(weeks = group.weeks, weekSpec = weekText) to weekText
    }
}

private fun formatCredit(value: Double): String =
    if (value <= 0.0) "" else if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
