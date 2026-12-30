package org.crowkit.timetable_widget.jiaowu

import org.json.JSONObject
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** 一个选课批次（`xsxk_pclb`）。 */
data class JiaowuBatch(
    val xn: String,
    val xqm: String,
    val pcid: String,
    val name: String = "",
    val sequence: Int = 0,
    val startText: String = "",
    val endText: String = "",
) {
    /** 如 2026-2027学年第二学期。xqm：0 第一学期，1 第二学期。 */
    val termLabel: String
        get() {
            val end = xn.toIntOrNull()?.let { (it + 1).toString() } ?: ""
            return "$xn-${end}学年第${if (xqm == "0") "一" else "二"}学期"
        }

    val displayName: String get() = name.ifBlank { termLabel }

    val startAt: LocalDateTime? get() = parseDateTime(startText)
    val endAt: LocalDateTime? get() = parseDateTime(endText)

    fun isActive(now: LocalDateTime = LocalDateTime.now()): Boolean {
        val start = startAt
        val end = endAt
        if (start == null && end == null) return false
        if (start != null && now.isBefore(start)) return false
        if (end != null && now.isAfter(end)) return false
        return true
    }

    companion object {
        fun fromApi(json: JSONObject): JiaowuBatch = JiaowuBatch(
            xn = text(json, "xn"),
            xqm = text(json, "xqm"),
            pcid = text(json, "pcid"),
            name = text(json, "pcmc"),
            sequence = JiaowuParsing.asInt(json.opt("pcxl")) ?: 0,
            startText = text(json, "qssj"),
            endText = text(json, "jssj"),
        )
    }
}

/** 学生专业信息（`hqxszy`），`majorId`（接口字段 `njzyid`）是 `kcapmx` 的必需参数。 */
data class JiaowuStudentProfile(
    val grade: String = "",
    val majorId: String = "",
    val educationLevelCode: String = "",
    val collegeCode: String = "",
    val campusCode: String = "",
) {
    companion object {
        fun fromApi(json: JSONObject): JiaowuStudentProfile = JiaowuStudentProfile(
            grade = text(json, "nj"),
            majorId = text(json, "njzyid"),
            educationLevelCode = text(json, "pyccm"),
            collegeCode = text(json, "yxsm"),
            campusCode = text(json, "xqdm"),
        )
    }
}

/** 已选课程（`xk_yxkclist`）中的一条记录。 */
data class JiaowuSelectedCourse(
    val pkid: String,
    val courseCode: String,
    val courseName: String,
    val classNumber: String = "",
    val classCode: String = "",
    val credits: Double = 0.0,
    val hours: Double = 0.0,
    val categoryName: String = "",
    val attributeCode: String = "",
    val attributeName: String = "",
    val teachers: List<String> = emptyList(),
    /** `skdd` 原始文本，多条安排以换行/分号分隔。 */
    val scheduleText: String = "",
    val schedules: List<JiaowuSchedule> = emptyList(),
) {
    val teacher: String get() = teachers.joinToString("、")

    companion object {
        fun fromApi(json: JSONObject): JiaowuSelectedCourse {
            val courseCode = text(json, "kcdm")
            val classNumber = text(json, "skbh")
            var classCode = text(json, "skbjdm")
            if (classCode.isEmpty() && courseCode.isNotEmpty() && classNumber.isNotEmpty()) {
                classCode = "$courseCode-$classNumber"
            }
            val rawSchedule = text(json, "skdd")
            val lines = JiaowuParsing.splitScheduleLines(rawSchedule)
            val teachers = text(json, "jsxm")
                .split('、', ',', '，')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            return JiaowuSelectedCourse(
                pkid = text(json, "pkid").ifEmpty { text(json, "id") },
                courseCode = courseCode,
                courseName = text(json, "kcmc"),
                classNumber = classNumber,
                classCode = classCode,
                credits = JiaowuParsing.asDouble(json.opt("zxf")),
                hours = JiaowuParsing.asDouble(json.opt("zxs")),
                categoryName = text(json, "kclbmc"),
                attributeCode = text(json, "kcsx"),
                attributeName = text(json, "kcsxmc"),
                teachers = teachers,
                scheduleText = lines.joinToString("；"),
                schedules = lines.mapNotNull { JiaowuParsing.parseScheduleLine(it) },
            )
        }
    }
}

/** `kcapmx` 中的一条上课安排。 */
data class JiaowuArrangementSchedule(
    val weekSpec: String,
    val weeks: List<Int>,
    val weekday: Int,
    val periodSpec: String,
    val periods: List<Int>,
    val location: String,
    val teacher: String,
)

/** `kcapmx` 中的一个教学班。 */
data class JiaowuArrangementClass(
    val classCode: String,
    val classNumber: String = "",
    val courseCode: String = "",
    val courseName: String = "",
    val teachers: List<String> = emptyList(),
    val mode: String = "",
    val capacity: Int? = null,
    val planned: Int? = null,
    val selected: Int? = null,
    val remaining: Int? = null,
    val schedules: List<JiaowuArrangementSchedule> = emptyList(),
) {
    val teacher: String get() = teachers.joinToString("、")
}

/** `kcapmx` 中的一门课程。 */
data class JiaowuArrangementCourse(
    val code: String,
    val name: String,
    val displayName: String = "",
    val credits: Double = 0.0,
    val hours: Double = 0.0,
    val categoryName: String = "",
    val department: String = "",
    val classes: List<JiaowuArrangementClass> = emptyList(),
) {
    val classCount: Int get() = classes.size
}

/** `kcapmx` 的整体返回结果。 */
data class JiaowuArrangementResult(
    val courses: List<JiaowuArrangementCourse> = emptyList(),
    val total: Int = 0,
    val semester: String = "",
) {
    val totalCourses: Int get() = courses.size
    val totalClasses: Int get() = courses.sumOf { it.classes.size }
    val totalSchedules: Int get() = courses.sumOf { course -> course.classes.sumOf { it.schedules.size } }
}

internal fun text(json: JSONObject, key: String): String {
    if (!json.has(key) || json.isNull(key)) return ""
    return json.opt(key)?.toString()?.trim().orEmpty()
}

internal fun parseDateTime(value: String?): LocalDateTime? {
    val raw = value?.trim().orEmpty()
    if (raw.isEmpty()) return null
    for (formatter in DATE_TIME_FORMATS) {
        try {
            return LocalDateTime.parse(raw, formatter)
        } catch (_: Exception) {
            // 尝试下一种格式
        }
    }
    return try {
        LocalDateTime.parse(raw)
    } catch (_: Exception) {
        null
    }
}

private val DATE_TIME_FORMATS = listOf(
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
    DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"),
    DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm"),
)
