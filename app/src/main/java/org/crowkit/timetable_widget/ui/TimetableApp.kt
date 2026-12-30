package org.crowkit.timetable_widget.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.launch
import org.crowkit.timetable_widget.data.Course
import org.crowkit.timetable_widget.data.SOURCE_MANUAL
import org.crowkit.timetable_widget.data.SyncState
import org.crowkit.timetable_widget.data.TimetableController
import org.crowkit.timetable_widget.data.TimetableRepository
import org.crowkit.timetable_widget.widget.TimetableWidgetUpdater
import java.util.UUID

/** 应用根界面：底部三个标签页（课表 / 课程 / 设置）+ 顶栏 + 添加/详情对话框。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableApp() {
    val context = LocalContext.current
    val repo = remember { TimetableRepository.get(context) }
    val controller = remember { TimetableController.get(context) }
    val data by repo.data.collectAsState()
    val syncState by controller.syncState.collectAsState()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var addPrefill by remember { mutableStateOf<AddCoursePrefill?>(null) }
    var detailCourse by remember { mutableStateOf<Course?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun showMessage(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        }
    }

    fun refreshWidget() {
        TimetableWidgetUpdater.notifyDataChanged(context)
        showMessage("已刷新桌面小组件")
    }

    // 同步成功后：提示结果并自动切回课表页；失败信息保留在设置页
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

    val titles = listOf("本周课表", "课程管理", "设置")

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(text = titles.getOrElse(tab) { titles[0] }, fontWeight = FontWeight.Bold)
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
                actions = {
                    if (tab == 0) {
                        IconButton(onClick = { refreshWidget() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "刷新桌面小组件")
                        }
                    }
                    IconButton(onClick = {
                        addPrefill = null
                        showAddDialog = true
                    }) {
                        Icon(Icons.Default.Add, contentDescription = "手动添加课程")
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                    label = { Text("课表") },
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.List, contentDescription = null) },
                    label = { Text("课程") },
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("设置") },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (tab) {
                0 -> TimetableScreen(
                    data = data,
                    onGoSettings = { tab = 2 },
                    onCourseClick = { detailCourse = it },
                    onEmptyCellClick = { weekday, period ->
                        addPrefill = AddCoursePrefill(weekday, period)
                        showAddDialog = true
                    },
                    onAddManual = {
                        addPrefill = null
                        showAddDialog = true
                    },
                )
                1 -> CoursesScreen(
                    data = data,
                    onAdd = {
                        addPrefill = null
                        showAddDialog = true
                    },
                    onCourseClick = { detailCourse = it },
                    onDelete = { course ->
                        repo.deleteCourse(course.id)
                        showMessage("已删除「${course.name}」")
                    },
                    onGoSettings = { tab = 2 },
                )
                else -> SettingsScreen(
                    data = data,
                    syncState = syncState,
                    onSaveSemester = { config ->
                        repo.saveSemester(config)
                        showMessage("学期设置已保存：${config.label}，第一周周一 ${config.firstWeekMonday}")
                    },
                    onSync = { username, password -> controller.sync(username, password) },
                    onClearSynced = {
                        repo.clearSyncedCourses()
                        controller.resetSyncState()
                        showMessage("已清除从教务系统导入的课程")
                    },
                    onRefreshWidget = { refreshWidget() },
                )
            }
        }
    }

    if (showAddDialog) {
        AddCourseDialog(
            prefill = addPrefill,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, teacher, location, weekday, startPeriod, endPeriod, weeksText, weeks, colorIndex ->
                repo.addManualCourse(
                    Course(
                        id = "manual:${UUID.randomUUID()}",
                        name = name,
                        teacher = teacher,
                        location = location,
                        weekday = weekday,
                        startPeriod = startPeriod,
                        endPeriod = endPeriod,
                        weeks = weeks,
                        weekText = weeksText,
                        source = SOURCE_MANUAL,
                        colorIndex = colorIndex,
                    )
                )
                showAddDialog = false
                showMessage("已添加「$name」")
            },
        )
    }

    detailCourse?.let { course ->
        CourseDetailDialog(
            course = course,
            onDismiss = { detailCourse = null },
            onDelete = {
                repo.deleteCourse(course.id)
                detailCourse = null
                showMessage("已删除「${course.name}」")
            },
        )
    }
}
