package org.crowkit.timetable_widget.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.crowkit.timetable_widget.widget.TimetableWidgetUpdater
import org.json.JSONObject

/**
 * 课表数据仓库：SharedPreferences 持久化 + StateFlow 通知界面。
 * 课程不区分来源（教务导入与手动添加在存储结构和界面中完全一致）。
 * 每次数据变更后都会触发桌面小组件刷新与下一次边界刷新闹钟的重新调度。
 */
class TimetableRepository private constructor(context: Context) {
    private val appContext: Context = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    private val _data = MutableStateFlow(load())
    val data: StateFlow<AppData> = _data.asStateFlow()
    val current: AppData get() = _data.value

    private fun load(): AppData = try {
        val raw = prefs.getString(KEY_DATA, null)
        if (raw.isNullOrBlank()) AppData() else AppData.fromJson(JSONObject(raw))
    } catch (_: Exception) {
        AppData()
    }

    private fun mutate(transform: (AppData) -> AppData) {
        synchronized(lock) {
            val next = transform(_data.value)
            prefs.edit().putString(KEY_DATA, next.toJson().toString()).apply()
            _data.value = next
        }
        TimetableWidgetUpdater.notifyDataChanged(appContext)
    }

    /** 保存学年学期与第一周周一日期。 */
    fun saveSemester(config: SemesterConfig) = mutate { it.copy(semester = config) }

    /**
     * 用教务系统最新获取的课程替换当前全部课程（不区分来源，不存在"只替换教务课程"的概念）。
     * 同名课程已有的用户设置会保留：简称、颜色、备注，以及教务未提供的课程代码/班级号/学分。
     */
    fun replaceWithSyncedCourses(
        synced: List<Course>,
        username: String,
        cookie: String,
        termLabel: String,
        fetchedAt: Long = System.currentTimeMillis(),
    ) = mutate { current ->
        val existingByName = current.courses.groupBy { it.name }
        val merged = synced.map { course ->
            val group = existingByName[course.name].orEmpty()
            val reference = group.firstOrNull { it.shortName.isNotBlank() } ?: group.firstOrNull()
            if (reference == null) {
                course
            } else {
                course.copy(
                    shortName = reference.shortName,
                    colorIndex = reference.colorIndex,
                    courseCode = course.courseCode.ifBlank { reference.courseCode },
                    classNumber = course.classNumber.ifBlank { reference.classNumber },
                    credit = course.credit.ifBlank { reference.credit },
                    note = reference.note,
                )
            }
        }
        current.copy(
            courses = merged,
            username = username.ifBlank { current.username },
            cookie = cookie,
            lastSyncAt = fetchedAt,
            lastSyncTermLabel = termLabel,
            lastSyncCount = merged.size,
        )
    }

    /**
     * 添加一条上课安排（新课程或给已有同名课程添加安排）。
     * 同名课程的简称、颜色统一使用本次填写值；课程代码、班级号、学分、备注取本次非空值，
     * 否则沿用已有值，避免添加同名课程时清空已有课程信息。
     */
    fun addCourse(course: Course) = mutate { current ->
        val sameName = current.courses.filter { it.name == course.name }
        val groupCode = course.courseCode.ifBlank { sameName.firstOrNull { it.courseCode.isNotBlank() }?.courseCode.orEmpty() }
        val groupClass = course.classNumber.ifBlank { sameName.firstOrNull { it.classNumber.isNotBlank() }?.classNumber.orEmpty() }
        val groupCredit = course.credit.ifBlank { sameName.firstOrNull { it.credit.isNotBlank() }?.credit.orEmpty() }
        val groupNote = course.note.ifBlank { sameName.firstOrNull { it.note.isNotBlank() }?.note.orEmpty() }
        val newCourse = course.copy(
            shortName = course.shortName,
            courseCode = groupCode,
            classNumber = groupClass,
            credit = groupCredit,
            note = groupNote,
        )
        val updatedExisting = current.courses.map { existing ->
            if (existing.name == course.name) {
                existing.copy(
                    shortName = course.shortName,
                    courseCode = groupCode,
                    classNumber = groupClass,
                    credit = groupCredit,
                    note = groupNote,
                    colorIndex = course.colorIndex,
                )
            } else {
                existing
            }
        }
        current.copy(courses = updatedExisting + newCourse)
    }

    /**
     * 编辑同名课程的课程级信息（课程名称、简称、班级号、学分、课程代码、备注、颜色）。
     * 会同步到原名称与目标名称下的全部同名课程（重命名时整个同名课程组一起改名）。
     */
    fun updateCourseInfo(originalName: String, updated: Course) = mutate { current ->
        val next = current.courses.map { existing ->
            if (existing.name == originalName || existing.name == updated.name) {
                existing.copy(
                    name = updated.name,
                    shortName = updated.shortName,
                    courseCode = updated.courseCode,
                    classNumber = updated.classNumber,
                    credit = updated.credit,
                    note = updated.note,
                    colorIndex = updated.colorIndex,
                )
            } else {
                existing
            }
        }
        current.copy(courses = next)
    }

    /** 编辑某一条上课安排（只修改教师、地点、星期、节次、周次，不影响课程级信息与其他安排）。 */
    fun updateCourseEntry(original: Course, updated: Course) = mutate { current ->
        val next = current.courses.map { existing ->
            if (existing.id == original.id) {
                existing.copy(
                    teacher = updated.teacher,
                    location = updated.location,
                    weekday = updated.weekday,
                    startPeriod = updated.startPeriod,
                    endPeriod = updated.endPeriod,
                    weeks = updated.weeks,
                    weekText = updated.weekText,
                )
            } else {
                existing
            }
        }
        current.copy(courses = next)
    }

    /** 删除单条上课安排。 */
    fun deleteCourse(id: String) = mutate { current ->
        current.copy(courses = current.courses.filterNot { course -> course.id == id })
    }

    /** 删除同名课程的全部上课安排。 */
    fun deleteCourseGroup(name: String) = mutate { current ->
        current.copy(courses = current.courses.filterNot { course -> course.name == name })
    }

    /** 清空全部课程（课程列表页「清空」按钮）。 */
    fun clearAllCourses() = mutate { current ->
        current.copy(courses = emptyList())
    }

    fun clearSession() = mutate { it.copy(cookie = "") }

    /** 当前数据的小组件 JSON 快照。 */
    fun snapshotJson(): String = WidgetSnapshot.from(current).toJsonString()

    companion object {
        private const val PREFS_NAME = "timetable_store"
        private const val KEY_DATA = "app_data_v1"

        @Volatile
        private var instance: TimetableRepository? = null

        fun get(context: Context): TimetableRepository =
            instance ?: synchronized(this) {
                instance ?: TimetableRepository(context).also { instance = it }
            }
    }
}
