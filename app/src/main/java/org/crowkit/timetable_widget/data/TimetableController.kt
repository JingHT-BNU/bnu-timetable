package org.crowkit.timetable_widget.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.crowkit.timetable_widget.jiaowu.JiaowuClient
import org.crowkit.timetable_widget.jiaowu.JiaowuException

/** 教务同步状态。 */
sealed interface SyncState {
    data object Idle : SyncState
    data object Loading : SyncState
    data class Success(val message: String, val warning: String? = null) : SyncState
    data class Error(val message: String) : SyncState
}

/**
 * 教务同步控制器：登录北师大教务系统 -> 匹配学年学期批次 -> 查询已选课程 -> 解析时间地点 -> 写入仓库。
 * 应用级单例，配置变更时同步状态不会丢失。
 */
class TimetableController private constructor(context: Context) {
    private val repo = TimetableRepository.get(context.applicationContext)
    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun resetSyncState() {
        if (_syncState.value !is SyncState.Loading) _syncState.value = SyncState.Idle
    }

    /** 使用用户名密码登录教务系统并导入当前设置学期的已选课程。密码仅在本次请求中使用，不会保存。 */
    fun sync(username: String, password: String) {
        if (_syncState.value is SyncState.Loading) return
        val semester = repo.current.semester
        if (semester == null) {
            _syncState.value = SyncState.Error("请先设置学期")
            return
        }
        val user = username.trim()
        if (user.isEmpty() || password.isEmpty()) {
            _syncState.value = SyncState.Error("请输入学号和密码")
            return
        }
        _syncState.value = SyncState.Loading
        scope.launch {
            _syncState.value = try {
                withContext(Dispatchers.IO) { fetchAndImport(user, password, semester) }
            } catch (e: JiaowuException) {
                SyncState.Error(e.message ?: "同步失败")
            } catch (e: Exception) {
                SyncState.Error("同步失败：${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    private fun fetchAndImport(username: String, password: String, semester: SemesterConfig): SyncState {
        val client = JiaowuClient()
        try {
            client.login(username, password)
            val batches = client.listBatches()
            if (batches.isEmpty()) return SyncState.Error("教务系统未返回选课批次")
            val exact = batches.firstOrNull { it.xn == semester.xn && it.xqm == semester.xqm }
            val batch = exact ?: JiaowuClient.pickCurrentBatch(batches)
            val selected = client.listSelectedCourses(batch)
            if (selected.isEmpty()) {
                return SyncState.Error("「${batch.termLabel}」暂未查询到已选课程")
            }
            val courses = selected.flatMap { it.toAppCourses() }
            if (courses.isEmpty()) {
                return SyncState.Error("上课时间格式无法解析")
            }
            repo.replaceSyncedCourses(
                synced = courses,
                username = username,
                cookie = client.cookieHeader(),
                termLabel = batch.termLabel,
            )
            val unparsed = selected.count { it.schedules.isEmpty() }
            val message = buildString {
                append("已导入 ${selected.size} 门课程（${courses.size} 条安排）")
                if (unparsed > 0) append("，$unparsed 门时间无法解析")
            }
            val warning = if (exact == null) {
                "教务系统仅提供「${batch.termLabel}」批次，已按该批次导入"
            } else null
            return SyncState.Success(message, warning)
        } finally {
            client.close()
        }
    }

    companion object {
        @Volatile
        private var instance: TimetableController? = null

        fun get(context: Context): TimetableController =
            instance ?: synchronized(this) {
                instance ?: TimetableController(context).also { instance = it }
            }
    }
}
