package org.crowkit.timetable_widget.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.crowkit.timetable_widget.data.AppData
import org.crowkit.timetable_widget.data.Course
import org.crowkit.timetable_widget.data.PeriodTimes
import org.crowkit.timetable_widget.data.ScheduleLogic
import org.crowkit.timetable_widget.data.SemesterConfig
import org.crowkit.timetable_widget.data.courseColorAt
import java.time.LocalDate

/** 课表页：未设置学期时只显示去设置入口；设置后显示窄周次条 + 自适应高度的周课表。 */
@Composable
fun TimetableScreen(
    data: AppData,
    onGoSettings: () -> Unit,
    onGoCourses: () -> Unit,
    onCourseClick: (Course) -> Unit,
) {
    val semester = data.semester
    if (semester == null) {
        SetupPrompt(onGoSettings = onGoSettings)
        return
    }

    val today = LocalDate.now()
    val currentWeekRaw = remember(semester.firstWeekMonday) { ScheduleLogic.weekOf(today, semester.firstWeekMonday) }
    val currentClamped = ScheduleLogic.clampWeek(currentWeekRaw)
    var week by rememberSaveable(semester.xn, semester.term, semester.firstWeekMonday) {
        mutableIntStateOf(currentClamped)
    }
    var showWeekPicker by remember { mutableStateOf(false) }
    val dark = isSystemInDarkTheme()
    // 周六、周日没有任何课程时不显示这两列，周一至周五占满宽度
    val showWeekend = remember(data.courses) { data.courses.any { it.weekday >= 6 } }

    Column(modifier = Modifier.fillMaxSize()) {
        WeekStrip(
            week = week,
            canGoCurrent = week != currentClamped,
            onPickWeek = { showWeekPicker = true },
            onCurrent = { week = currentClamped },
        )
        if (data.courses.isEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "暂无课程",
                    modifier = Modifier.weight(1f),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "去课程页添加",
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onGoCourses)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(week) {
                    val threshold = 56.dp.toPx()
                    var total = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { total = 0f },
                        onHorizontalDrag = { _, dragAmount -> total += dragAmount },
                        onDragEnd = {
                            if (total <= -threshold && week < ScheduleLogic.DISPLAY_WEEK_MAX) {
                                week += 1
                            } else if (total >= threshold && week > 1) {
                                week -= 1
                            }
                            total = 0f
                        },
                        onDragCancel = { total = 0f },
                    )
                },
        ) {
            val currentWeek = remember(today, semester.firstWeekMonday) { ScheduleLogic.weekOf(today, semester.firstWeekMonday) }
            // 切换周次动效：下一周从右侧滑入、上一周从左侧滑入，旧课表向相反方向滑出
            AnimatedContent(
                targetState = week,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    val forward = targetState > initialState
                    val spec = tween<androidx.compose.ui.unit.IntOffset>(durationMillis = 300)
                    val fadeSpec = tween<Float>(durationMillis = 300)
                    (slideInHorizontally(animationSpec = spec) { fullWidth -> if (forward) fullWidth else -fullWidth } + fadeIn(fadeSpec))
                        .togetherWith(
                            slideOutHorizontally(animationSpec = spec) { fullWidth -> if (forward) -fullWidth else fullWidth } + fadeOut(fadeSpec)
                        )
                },
                label = "week-switch",
            ) { displayedWeek ->
                TimetableGrid(
                    week = displayedWeek,
                    today = today,
                    currentWeek = currentWeek,
                    semester = semester,
                    courses = data.courses,
                    dark = dark,
                    showWeekend = showWeekend,
                    onCourseClick = onCourseClick,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    if (showWeekPicker) {
        WeekPickerDialog(
            selectedWeek = week,
            currentWeek = currentWeekRaw.takeIf { it in 1..ScheduleLogic.DISPLAY_WEEK_MAX },
            onDismiss = { showWeekPicker = false },
            onPick = {
                week = ScheduleLogic.clampWeek(it)
                showWeekPicker = false
            },
        )
    }
}

/** 顶部窄条：中间「第 X 周 ▾」点击弹出周次选择，右侧「回到本周」。 */
@Composable
private fun WeekStrip(
    week: Int,
    canGoCurrent: Boolean,
    onPickWeek: () -> Unit,
    onCurrent: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .padding(horizontal = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onPickWeek)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "第 $week 周",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "选择周次",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = "回到本周",
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .clip(RoundedCornerShape(50))
                .clickable(enabled = canGoCurrent, onClick = onCurrent)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (canGoCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
        )
    }
}

/** 周次选择弹窗（1..30 周）。 */
@Composable
private fun WeekPickerDialog(
    selectedWeek: Int,
    currentWeek: Int?,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择周次", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..ScheduleLogic.DISPLAY_WEEK_MAX).chunked(6).forEach { rowWeeks ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowWeeks.forEach { w ->
                            val selected = w == selectedWeek
                            val isCurrent = w == currentWeek
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            selected -> MaterialTheme.colorScheme.primary
                                            isCurrent -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                        }
                                    )
                                    .clickable { onPick(w) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "$w",
                                    fontSize = 14.sp,
                                    fontWeight = if (selected || isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    color = when {
                                        selected -> MaterialTheme.colorScheme.onPrimary
                                        isCurrent -> MaterialTheme.colorScheme.onPrimaryContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                        repeat(6 - rowWeeks.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun SetupPrompt(onGoSettings: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Default.DateRange,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
            modifier = Modifier.size(52.dp),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "尚未设置学期",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Button(onClick = onGoSettings, shape = RoundedCornerShape(12.dp)) {
            Text("去设置")
        }
    }
}

/**
 * 周课表网格：
 * - 高度自适应：12 节均分可用高度，常见长屏手机无需上下滑动；屏幕过短（单节 < 44dp）时才上下滚动
 * - 周六、周日无课时不显示这两列
 * - 课程块的标题与地点不限制行数，内容超出块高度时才被裁剪
 */
@Composable
fun TimetableGrid(
    week: Int,
    today: LocalDate,
    currentWeek: Int,
    semester: SemesterConfig,
    courses: List<Course>,
    dark: Boolean,
    showWeekend: Boolean,
    onCourseClick: (Course) -> Unit,
    modifier: Modifier = Modifier,
) {
    val days = if (showWeekend) (1..7).toList() else (1..5).toList()
    val timeColumnWidth = 28.dp
    val headerHeight = 34.dp
    val minCellHeight = 44.dp
    val maxCellHeight = 82.dp
    val todayWeekday = today.dayOfWeek.value
    val headerDates = remember(week, semester.firstWeekMonday, showWeekend) {
        days.associateWith { ScheduleLogic.dateOf(week, it, semester.firstWeekMonday) }
    }
    val gridLine = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val rawCell = (maxHeight - headerHeight) / PeriodTimes.COUNT
        val capped = rawCell.coerceAtMost(maxCellHeight)
        val scrollable = capped < minCellHeight
        val cellHeight = if (scrollable) minCellHeight else capped

        Column(modifier = Modifier.fillMaxSize()) {
            // 星期与日期表头
            Row(
                modifier = Modifier.fillMaxWidth().height(headerHeight).padding(end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(modifier = Modifier.width(timeColumnWidth))
                for (weekday in days) {
                    val isToday = week == currentWeek && weekday == todayWeekday
                    val date = headerDates.getValue(weekday)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = ScheduleLogic.weekdayName(weekday),
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${date.monthValue}/${date.dayOfMonth}",
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            HorizontalDivider(color = gridLine, thickness = 0.6.dp)

            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(end = 2.dp)) {
                        // 左侧节次与开始时间
                        Column(modifier = Modifier.width(timeColumnWidth)) {
                            for (period in 1..PeriodTimes.COUNT) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().height(cellHeight),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = "$period",
                                        fontSize = 11.sp,
                                        lineHeight = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = PeriodTimes.startLabel(period),
                                        fontSize = 7.sp,
                                        lineHeight = 8.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    )
                                }
                            }
                        }
                        // 每天的列
                        for (weekday in days) {
                            val isToday = week == currentWeek && weekday == todayWeekday
                            val dayCourses = ScheduleLogic.coursesForDay(week, weekday, courses)
                            val columnBackground = when {
                                isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
                                weekday >= 6 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                else -> Color.Transparent
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(cellHeight * PeriodTimes.COUNT)
                                    .background(columnBackground),
                            ) {
                                // 网格线
                                Column(modifier = Modifier.fillMaxSize()) {
                                    for (period in 1..PeriodTimes.COUNT) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(cellHeight)
                                                .border(0.5.dp, gridLine),
                                        )
                                    }
                                }
                                // 课程块：按开始节次偏移、按节数跨行，名称与地点完整显示（不设行数上限）
                                dayCourses.forEach { course ->
                                    val palette = courseColorAt(course.colorIndex)
                                    val container = Color(if (dark) palette.darkContainer else palette.lightContainer)
                                    val onContainer = if (dark) Color(0xFFE9F1FB) else Color(0xFF16202E)
                                    val span = (course.endPeriod - course.startPeriod + 1).coerceAtLeast(1)
                                    val blockHeight = cellHeight * span - 2.dp
                                    Surface(
                                        onClick = { onCourseClick(course) },
                                        shape = RoundedCornerShape(6.dp),
                                        color = container,
                                        modifier = Modifier
                                            .padding(horizontal = 1.dp)
                                            .offset(y = cellHeight * (course.startPeriod - 1) + 1.dp)
                                            .height(blockHeight)
                                            .fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 3.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = course.displayName,
                                                fontSize = if (span >= 2) 11.sp else 10.sp,
                                                lineHeight = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = onContainer,
                                            )
                                            if (course.location.isNotBlank()) {
                                                Text(
                                                    text = course.location,
                                                    modifier = Modifier.padding(top = 1.dp),
                                                    fontSize = 9.sp,
                                                    lineHeight = 11.sp,
                                                    color = onContainer.copy(alpha = 0.8f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (scrollable) Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}
