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

    /** 用教务系统导入的课程替换之前的教务课程，保留手动添加的课程。 */
    fun replaceSyncedCourses(
        synced: List<Course>,
        username: String,
        cookie: String,
        termLabel: String,
        fetchedAt: Long = System.currentTimeMillis(),
    ) = mutate { current ->
        current.copy(
            courses = current.courses.filterNot { it.isSynced } + synced,
            username = username.ifBlank { current.username },
            cookie = cookie,
            lastSyncAt = fetchedAt,
            lastSyncTermLabel = termLabel,
            lastSyncCount = synced.size,
        )
    }

    fun addManualCourse(course: Course) = mutate { it.copy(courses = it.courses + course) }

    fun deleteCourse(id: String) = mutate { it.copy(courses = it.courses.filterNot { course -> course.id == id }) }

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
