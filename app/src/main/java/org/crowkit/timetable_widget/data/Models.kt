package org.crowkit.timetable_widget.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

const val SOURCE_JW = "jw"
const val SOURCE_MANUAL = "manual"

/** 学年学期与第一周周一日期。 */
data class SemesterConfig(
    /** 学年起始年份，例如 "2026" 表示 2026-2027 学年。 */
    val xn: String,
    /** 1 = 第一学期，2 = 第二学期。 */
    val term: Int,
    /** 第一周的周一。 */
    val firstWeekMonday: LocalDate,
) {
    /** 教务接口约定：0 = 第一学期，1 = 第二学期。 */
    val xqm: String get() = if (term == 1) "0" else "1"

    val label: String
        get() {
            val end = xn.toIntOrNull()?.let { (it + 1).toString() } ?: ""
            return "$xn-${end}学年第${if (term == 1) "一" else "二"}学期"
        }

    fun toJson(): JSONObject = JSONObject()
        .put("xn", xn)
        .put("term", term)
        .put("firstWeekMonday", firstWeekMonday.toString())

    companion object {
        fun fromJson(json: JSONObject?): SemesterConfig? {
            if (json == null) return null
            val xn = json.optString("xn").trim()
            val term = json.optInt("term", 0)
            val monday = json.optString("firstWeekMonday").trim()
            if (xn.isEmpty() || term !in 1..2 || monday.isEmpty()) return null
            return try {
                SemesterConfig(xn, term, LocalDate.parse(monday))
            } catch (_: Exception) {
                null
            }
        }
    }
}

/**
 * 一条上课安排（同一门课的不同上课时间会拆成多条）。
 *
 * 课程级（同名课程共用）：[name]、[shortName]、[courseCode]、[classNumber]、[credit]、[note]、[colorIndex]。
 * 安排级（每条可不同）：[teacher]、[location]、[weekday]、[startPeriod]、[endPeriod]、[weeks]、[weekText]。
 */
data class Course(
    val id: String,
    val name: String,
    val shortName: String = "",
    val teacher: String = "",
    val location: String = "",
    /** 1 = 周一 … 7 = 周日。 */
    val weekday: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    /** 实际上课周次列表。 */
    val weeks: List<Int>,
    /** 原始周次写法，如 "1-16双周"。 */
    val weekText: String = "",
    val source: String = SOURCE_MANUAL,
    val courseCode: String = "",
    /** 班级号（仅保存班级号，如 "03"，不保存 "课程代码-班级号"）。 */
    val classNumber: String = "",
    val credit: String = "",
    val note: String = "",
    val colorIndex: Int = 0,
) {
    val isSynced: Boolean get() = source == SOURCE_JW

    /** 课表与桌面小组件中展示的名称：有简称时显示简称。 */
    val displayName: String get() = shortName.ifBlank { name }

    fun toJson(): JSONObject {
        val weekArray = JSONArray()
        weeks.forEach { weekArray.put(it) }
        return JSONObject()
            .put("id", id)
            .put("name", name)
            .put("shortName", shortName)
            .put("teacher", teacher)
            .put("location", location)
            .put("weekday", weekday)
            .put("startPeriod", startPeriod)
            .put("endPeriod", endPeriod)
            .put("weeks", weekArray)
            .put("weekText", weekText)
            .put("source", source)
            .put("courseCode", courseCode)
            .put("classNumber", classNumber)
            .put("credit", credit)
            .put("note", note)
            .put("colorIndex", colorIndex)
    }

    companion object {
        fun fromJson(json: JSONObject): Course? {
            val id = json.optString("id")
            val name = json.optString("name")
            val weekday = json.optInt("weekday", 0)
            val start = json.optInt("startPeriod", 0)
            val end = json.optInt("endPeriod", 0)
            if (id.isEmpty() || name.isEmpty() || weekday !in 1..7 || start !in 1..12 || end !in 1..12) return null
            val weeks = mutableListOf<Int>()
            json.optJSONArray("weeks")?.let { array ->
                for (i in 0 until array.length()) {
                    val week = array.optInt(i, 0)
                    if (week > 0) weeks.add(week)
                }
            }
            // 兼容旧版本数据：旧字段 classCode 形如 "PHY11001-03"，只保留班级号 "03"
            val classNumber = json.optString("classNumber").ifEmpty {
                val legacy = json.optString("classCode")
                if (legacy.contains('-')) legacy.substringAfterLast('-') else legacy
            }
            return Course(
                id = id,
                name = name,
                shortName = json.optString("shortName"),
                teacher = json.optString("teacher"),
                location = json.optString("location"),
                weekday = weekday,
                startPeriod = minOf(start, end),
                endPeriod = maxOf(start, end),
                weeks = weeks.distinct().sorted(),
                weekText = json.optString("weekText"),
                source = json.optString("source").ifEmpty { SOURCE_MANUAL },
                courseCode = json.optString("courseCode"),
                classNumber = classNumber,
                credit = json.optString("credit"),
                note = json.optString("note"),
                colorIndex = json.optInt("colorIndex", 0),
            )
        }
    }
}

/** 应用持久化的全部数据。 */
data class AppData(
    val semester: SemesterConfig? = null,
    val courses: List<Course> = emptyList(),
    val username: String = "",
    val cookie: String = "",
    val lastSyncAt: Long = 0L,
    val lastSyncTermLabel: String = "",
    val lastSyncCount: Int = 0,
) {
    val hasSyncedCourses: Boolean get() = courses.any { it.isSynced }

    fun toJson(): JSONObject {
        val courseArray = JSONArray()
        courses.forEach { courseArray.put(it.toJson()) }
        return JSONObject()
            .put("semester", semester?.toJson() ?: JSONObject.NULL)
            .put("courses", courseArray)
            .put("username", username)
            .put("cookie", cookie)
            .put("lastSyncAt", lastSyncAt)
            .put("lastSyncTermLabel", lastSyncTermLabel)
            .put("lastSyncCount", lastSyncCount)
    }

    companion object {
        fun fromJson(json: JSONObject?): AppData {
            if (json == null) return AppData()
            val courses = mutableListOf<Course>()
            json.optJSONArray("courses")?.let { array ->
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    Course.fromJson(item)?.let { courses.add(it) }
                }
            }
            val semester = if (json.isNull("semester")) null else SemesterConfig.fromJson(json.optJSONObject("semester"))
            return AppData(
                semester = semester,
                courses = courses,
                username = json.optString("username"),
                cookie = json.optString("cookie"),
                lastSyncAt = json.optLong("lastSyncAt", 0L),
                lastSyncTermLabel = json.optString("lastSyncTermLabel"),
                lastSyncCount = json.optInt("lastSyncCount", 0),
            )
        }
    }
}

/** 桌面小组件只需要的数据快照。 */
data class WidgetSnapshot(
    val semester: SemesterConfig?,
    val courses: List<Course>,
) {
    fun toJsonString(): String = JSONObject()
        .put("semester", semester?.toJson() ?: JSONObject.NULL)
        .put("courses", JSONArray().also { array -> courses.forEach { array.put(it.toJson()) } })
        .toString()

    companion object {
        fun from(data: AppData): WidgetSnapshot = WidgetSnapshot(data.semester, data.courses)

        fun parse(json: String?): WidgetSnapshot? {
            if (json.isNullOrBlank()) return null
            return try {
                val obj = JSONObject(json)
                val data = AppData.fromJson(obj)
                WidgetSnapshot(data.semester, data.courses)
            } catch (_: Exception) {
                null
            }
        }
    }
}
