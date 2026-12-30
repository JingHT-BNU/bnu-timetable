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

/**
 * 应用根界面：没有顶部标题栏，底部为 46dp 紧凑导航（课表 / 课程 / 设置）。
 * 课程列表与课表之间通过「同名课程」关联打开课程详情 / 编辑弹窗。
 */
@Composable
fun TimetableApp() {
    val context = LocalContext.current
    val repo = remember { TimetableRepository.get(context) }
    val controller = remember { TimetableController.get(context) }
    val data by repo.data.collectAsState()
    val syncState by controller.syncState.collectAsState()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    // 课程详情 / 编辑弹窗状态
    var groupName by remember { mutableStateOf<String?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<Course?>(null) }
    var editTemplate by remember { mutableStateOf<Course?>(null) }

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
                    onAdd = {
                        editingEntry = null
                        editTemplate = null
                        showEditDialog = true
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
                    onClearSynced = {
                        repo.clearSyncedCourses()
                        controller.resetSyncState()
                        showMessage("已清除教务课程")
                    },
                    onAddToHome = { addWidgetToHome() },
                )
            }
        }
    }

    // 同名课程详情 / 编辑弹窗
    val weekRange = remember(data.courses) { weekBounds(data.courses) }
    val currentGroupName = groupName
    if (currentGroupName != null) {
        val groupCourses = data.courses.filter { it.name == currentGroupName }
        if (groupCourses.isEmpty()) {
            LaunchedEffect(currentGroupName) { groupName = null }
        } else {
            CourseGroupDialog(
                groupName = currentGroupName,
                courses = groupCourses,
                weekRange = weekRange,
                onDismiss = { groupName = null },
                onEditEntry = { entry ->
                    groupName = null
                    editingEntry = entry
                    editTemplate = null
                    showEditDialog = true
                },
                onAddEntry = { template ->
                    groupName = null
                    editingEntry = null
                    editTemplate = template
                    showEditDialog = true
                },
                onDeleteEntry = { entry ->
                    repo.deleteCourse(entry.id)
                    if (groupCourses.size <= 1) groupName = null
                    showMessage("已删除一条上课安排")
                },
                onDeleteGroup = {
                    repo.deleteCourseGroup(currentGroupName)
                    groupName = null
                    showMessage("已删除「$currentGroupName」")
                },
            )
        }
    }

    if (showEditDialog) {
        CourseEditDialog(
            initial = editingEntry,
            groupTemplate = editTemplate,
            onDismiss = {
                showEditDialog = false
                editingEntry = null
                editTemplate = null
            },
            onSave = { draft ->
                val original = editingEntry
                if (original != null) {
                    repo.updateCourse(original, draft)
                    showMessage("已保存「${draft.displayName}」")
                } else {
                    val added = draft.copy(id = "manual:${UUID.randomUUID()}")
                    repo.addCourse(added)
                    showMessage("已添加「${added.displayName}」")
                }
                showEditDialog = false
                editingEntry = null
                editTemplate = null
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
