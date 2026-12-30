package org.crowkit.timetable_widget.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.crowkit.timetable_widget.data.Course
import org.crowkit.timetable_widget.data.SyncState
import org.crowkit.timetable_widget.data.TimetableController
import org.crowkit.timetable_widget.data.TimetableRepository
import org.crowkit.timetable_widget.data.weekBounds
import org.crowkit.timetable_widget.widget.TimetableWidgetReceiver
import java.util.UUID

/** 上课安排编辑弹窗的请求：initial 为空表示为 group 添加一条新安排。 */
private data class EntryDialogRequest(val initial: Course?, val group: Course)

/**
 * 应用根界面：没有顶部标题栏，底部为 46dp 紧凑导航（课表 / 课程 / 设置）。
 * 课程列表中点击课程卡片 / 课表中点击课程块 → 课程详情弹窗；
 * 课程级信息由详情弹窗标题右侧的编辑按钮修改，上课安排由各条安排右侧的编辑按钮修改。
 */
@Composable
fun TimetableApp() {
    val context = LocalContext.current
    val repo = remember { TimetableRepository.get(context) }
    val controller = remember { TimetableController.get(context) }
    val data by repo.data.collectAsState()
    val syncState by controller.syncState.collectAsState()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    // 课程详情弹窗（按课程全名定位）
    var groupName by remember { mutableStateOf<String?>(null) }
    // 新建课程弹窗
    var showCreateDialog by remember { mutableStateOf(false) }
    // 课程级信息编辑弹窗
    var infoEditTarget by remember { mutableStateOf<Course?>(null) }
    // 上课安排编辑 / 添加弹窗
    var entryDialog by remember { mutableStateOf<EntryDialogRequest?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun showMessage(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        }
    }

    fun addWidgetToHome() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = AppWidgetManager.getInstance(context)
            if (manager.isRequestPinAppWidgetSupported) {
                val provider = ComponentName(context, TimetableWidgetReceiver::class.java)
                val requested = manager.requestPinAppWidget(provider, null, null)
                if (requested) {
                    showMessage("请在弹窗中确认添加到桌面")
                } else {
                    showMessage("添加失败，请长按桌面添加小组件")
                }
            } else {
                showMessage("当前桌面不支持一键添加，请长按桌面添加")
            }
        } else {
            showMessage("当前系统不支持一键添加，请长按桌面添加")
        }
    }

    // 同步成功后：提示结果并自动切回课表页
    var handledSync by remember { mutableStateOf<SyncState?>(null) }
    LaunchedEffect(syncState) {
        val state = syncState
        if (state !== handledSync && state is SyncState.Success) {
            handledSync = state
            showMessage(state.message)
            tab = 0
        }
    }

    BackHandler(enabled = tab != 0) { tab = 0 }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            CompactBottomBar(selectedTab = tab, onSelect = { tab = it })
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (tab) {
                0 -> TimetableScreen(
                    data = data,
                    onGoSettings = { tab = 2 },
                    onGoCourses = { tab = 1 },
                    onCourseClick = { groupName = it.name },
                )
                1 -> CoursesScreen(
                    data = data,
                    onAdd = { showCreateDialog = true },
                    onClearAll = {
                        repo.clearAllCourses()
                        showMessage("已清空全部课程")
                    },
                    onCourseClick = { groupName = it.name },
                    onDeleteGroup = { name ->
                        repo.deleteCourseGroup(name)
                        showMessage("已删除「$name」")
                    },
                    onGoSettings = { tab = 2 },
                )
                else -> SettingsScreen(
                    data = data,
                    syncState = syncState,
                    onSaveSemester = { config -> repo.saveSemester(config) },
                    onSync = { username, password -> controller.sync(username, password) },
                    onAddToHome = { addWidgetToHome() },
                )
            }
        }
    }

    // 同名课程详情弹窗
    val weekRange = remember(data.courses) { weekBounds(data.courses) }
    val currentGroupName = groupName
    if (currentGroupName != null) {
        val groupCourses = data.courses.filter { it.name == currentGroupName }
        if (groupCourses.isEmpty()) {
            LaunchedEffect(currentGroupName) { groupName = null }
        } else {
            val groupFirst = groupCourses.first()
            CourseGroupDialog(
                groupName = currentGroupName,
                courses = groupCourses,
                weekRange = weekRange,
                onDismiss = { groupName = null },
                onEditInfo = {
                    groupName = null
                    infoEditTarget = groupFirst
                },
                onEditEntry = { entry ->
                    groupName = null
                    entryDialog = EntryDialogRequest(initial = entry, group = groupFirst)
                },
                onAddEntry = { template ->
                    groupName = null
                    entryDialog = EntryDialogRequest(initial = null, group = template)
                },
                onDeleteEntry = { entry ->
                    repo.deleteCourse(entry.id)
                    if (groupCourses.size <= 1) groupName = null
                    showMessage("已删除一条安排")
                },
                onDeleteGroup = {
                    repo.deleteCourseGroup(currentGroupName)
                    groupName = null
                    showMessage("已删除「$currentGroupName」")
                },
            )
        }
    }

    // 课程级信息编辑弹窗（详情弹窗标题右侧编辑按钮）
    val editingInfo = infoEditTarget
    if (editingInfo != null) {
        CourseInfoEditDialog(
            initial = editingInfo,
            onDismiss = { infoEditTarget = null },
            onSave = { updated ->
                repo.updateCourseInfo(editingInfo.name, updated)
                infoEditTarget = null
                // 保存后重新打开详情弹窗（可能已改名）
                groupName = updated.name
                showMessage("已保存「${updated.displayName}」")
            },
        )
    }

    // 上课安排编辑 / 添加弹窗
    val request = entryDialog
    if (request != null) {
        CourseEntryDialog(
            initial = request.initial,
            group = request.group,
            onDismiss = { entryDialog = null },
            onSave = { draft ->
                val original = request.initial
                if (original != null) {
                    repo.updateCourseEntry(original, draft)
                    showMessage("已保存安排")
                } else {
                    repo.addCourse(draft.copy(id = "manual:${UUID.randomUUID()}"))
                    showMessage("已添加安排")
                }
                entryDialog = null
                // 保存后回到该课程的详情弹窗
                groupName = request.group.name
            },
        )
    }

    // 新建课程弹窗
    if (showCreateDialog) {
        CourseCreateDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { draft ->
                val added = draft.copy(id = "manual:${UUID.randomUUID()}")
                repo.addCourse(added)
                showCreateDialog = false
                showMessage("已添加「${added.displayName}」")
            },
        )
    }
}

/** 收窄后的底部菜单栏：46dp 高 + 系统导航栏 inset。 */
@Composable
private fun CompactBottomBar(selectedTab: Int, onSelect: (Int) -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().height(46.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompactNavItem("课表", Icons.Default.DateRange, selectedTab == 0) { onSelect(0) }
            CompactNavItem("课程", Icons.Default.List, selectedTab == 1) { onSelect(1) }
            CompactNavItem("设置", Icons.Default.Settings, selectedTab == 2) { onSelect(2) }
        }
    }
}

@Composable
private fun RowScope.CompactNavItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.weight(1f).fillMaxHeight().clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
