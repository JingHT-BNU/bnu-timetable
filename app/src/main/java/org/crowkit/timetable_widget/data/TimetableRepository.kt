package org.crowkit.timetable_widget.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.crowkit.timetable_widget.widget.TimetableWidgetUpdater
import org.json.JSONObject

/**
 * 课表数据仓库：SharedPreferences 持久化 + StateFlow 通知界面。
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
     * 用教务系统导入的课程替换之前的教务课程，保留手动添加的课程。
     * 相同全名课程必须使用相同简称与颜色：同名时优先沿用手动课程/已有课程的简称与颜色。
     */
    fun replaceSyncedCourses(
        synced: List<Course>,
        username: String,
        cookie: String,
        termLabel: String,
        fetchedAt: Long = System.currentTimeMillis(),
    ) = mutate { current ->
        val merged = current.courses.filterNot { it.isSynced } + synced
        val normalized = merged.groupBy { it.name }.values.flatMap { group ->
            if (group.size <= 1) {
                group
            } else {
                val reference = group.firstOrNull { !it.isSynced && it.shortName.isNotBlank() }
                    ?: group.firstOrNull { !it.isSynced }
                    ?: group.firstOrNull { it.shortName.isNotBlank() }
                    ?: group.first()
                group.map { course ->
                    course.copy(shortName = reference.shortName, colorIndex = reference.colorIndex)
                }
            }
        }
        current.copy(
            courses = normalized,
            username = username.ifBlank { current.username },
            cookie = cookie,
            lastSyncAt = fetchedAt,
            lastSyncTermLabel = termLabel,
            lastSyncCount = synced.size,
        )
    }

    /**
     * 添加一条上课安排。若已存在同名课程：
     * - 简称统一使用本次填写的简称（相同全名课程必须有相同简称）、颜色统一为本次颜色
     * - 课程代码、班级号、学分、备注取本次非空值，否则沿用已有值（避免添加同名课程时清空已有信息）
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
     * 编辑一条上课安排。课程级信息（名称、简称、课程代码、班级号、学分、备注、颜色）会同步到
     * 原名称与目标名称下的全部同名课程（重命名时整个同名课程组一起改名），保证同名课程信息一致；
     * 安排级信息（教师、地点、星期、节次、周次）只修改当前这一条。
     */
    fun updateCourse(original: Course, updated: Course) = mutate { current ->
        val next = current.courses.map { existing ->
            when {
                existing.id == original.id -> updated.copy(id = original.id, source = original.source)
                existing.name == original.name || existing.name == updated.name -> existing.copy(
                    name = updated.name,
                    shortName = updated.shortName,
                    courseCode = updated.courseCode,
                    classNumber = updated.classNumber,
                    credit = updated.credit,
                    note = updated.note,
                    colorIndex = updated.colorIndex,
                )
                else -> existing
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

    fun clearSyncedCourses() = mutate {
        it.copy(courses = it.courses.filterNot { course -> course.isSynced }, lastSyncCount = 0)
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
