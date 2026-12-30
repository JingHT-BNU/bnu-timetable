package org.crowkit.timetable_widget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.crowkit.timetable_widget.data.AppData
import org.crowkit.timetable_widget.data.Course
import org.crowkit.timetable_widget.data.PeriodTimes
import org.crowkit.timetable_widget.data.ScheduleLogic
import org.crowkit.timetable_widget.data.SemesterConfig
import org.crowkit.timetable_widget.data.courseColorAt
import java.time.LocalDate

/** 课表页：未设置学期时引导设置；设置后显示周课表。 */
@Composable
fun TimetableScreen(
    data: AppData,
    onGoSettings: () -> Unit,
    onCourseClick: (Course) -> Unit,
    onEmptyCellClick: (weekday: Int, period: Int) -> Unit,
    onAddManual: () -> Unit,
) {
    val semester = data.semester
    if (semester == null) {
        SetupPrompt(onGoSettings = onGoSettings, onAddManual = onAddManual)
        return
    }

    val today = LocalDate.now()
    val currentWeekRaw = remember(semester.firstWeekMonday) { ScheduleLogic.weekOf(today, semester.firstWeekMonday) }
    val currentWeekInRange = currentWeekRaw in 1..ScheduleLogic.DISPLAY_WEEK_MAX
    var week by rememberSaveable(semester.xn, semester.term, semester.firstWeekMonday) {
        mutableIntStateOf(ScheduleLogic.clampWeek(currentWeekRaw))
    }
    val dark = isSystemInDarkTheme()

    Column(modifier = Modifier.fillMaxSize()) {
        WeekSelector(
            semester = semester,
            week = week,
            currentWeekInRange = currentWeekInRange,
            currentWeekRaw = currentWeekRaw,
            onPrev = { if (week > 1) week -= 1 },
            onNext = { if (week < ScheduleLogic.DISPLAY_WEEK_MAX) week += 1 },
            onCurrent = { week = ScheduleLogic.clampWeek(currentWeekRaw) },
        )
        if (data.courses.isEmpty()) {
            EmptyCoursesBanner(onAddManual = onAddManual, onGoSettings = onGoSettings)
        } else if (!currentWeekInRange) {
            NotInTermBanner(currentWeekRaw = currentWeekRaw, semester = semester)
        }
        TimetableGrid(
            week = week,
            today = today,
            semester = semester,
            courses = data.courses,
            dark = dark,
            onCourseClick = onCourseClick,
            onEmptyCellClick = onEmptyCellClick,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun WeekSelector(
    semester: SemesterConfig,
    week: Int,
    currentWeekInRange: Boolean,
    currentWeekRaw: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onCurrent: () -> Unit,
) {
    val start = ScheduleLogic.dateOf(week, 1, semester.firstWeekMonday)
    val end = ScheduleLogic.dateOf(week, 7, semester.firstWeekMonday)
    val currentClamped = ScheduleLogic.clampWeek(currentWeekRaw)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrev, enabled = week > 1) {
                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "上一周")
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "第 $week 周",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${semester.label} · ${start.monthValue}/${start.dayOfMonth} - ${end.monthValue}/${end.dayOfMonth}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onNext, enabled = week < ScheduleLogic.DISPLAY_WEEK_MAX) {
                Icon(Icons.Default.KeyboardArrowRight, contentDescription = "下一周")
            }
        }
        if (currentWeekInRange && week != currentClamped) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "本周是第 $currentWeekRaw 周",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onCurrent) {
                    Text("回到本周")
                }
            }
        }
    }
}

@Composable
private fun SetupPrompt(onGoSettings: () -> Unit, onAddManual: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.width(56.dp).height(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.DateRange,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.width(30.dp).height(30.dp),
                        )
                    }
                }
                Text(
                    text = "欢迎使用北师大课程表",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "完成下面三步，应用内课表和桌面小组件就会显示你的课程：",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SetupStep(number = "1", title = "设置学年学期和第一周周一日期", detail = "在「设置」页选择学年、第一学期/第二学期，并指定第一周的周一。")
                SetupStep(number = "2", title = "导入或手动添加课程", detail = "输入教务系统学号密码，自动通过北师大教务 SDK 获取课程名、时间地点；也可以手动添加。")
                SetupStep(number = "3", title = "把小组件放到桌面", detail = "长按桌面空白处 → 小组件 → 找到「北师大课程表」。21:00 前显示今天剩余课程，21:00 后显示明天全天课程。")
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onGoSettings,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("去设置", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onAddManual,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.width(18.dp).height(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("先手动添加课程")
                }
            }
        }
    }
}

@Composable
private fun SetupStep(number: String, title: String, detail: String) {
    Row(verticalAlignment = Alignment.Top) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(24.dp).height(24.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = number,
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyCoursesBanner(onAddManual: () -> Unit, onGoSettings: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text(
                text = "还没有课程。可以点任意格子快速添加，或到设置页登录教务自动导入。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onAddManual) { Text("手动添加") }
                TextButton(onClick = onGoSettings) { Text("去设置页导入") }
            }
        }
    }
}

@Composable
private fun NotInTermBanner(currentWeekRaw: Int, semester: SemesterConfig) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        val text = if (currentWeekRaw < 1) {
            "今天还没到第一周（${semester.firstWeekMonday} 是第一周周一），当前按第 ${ScheduleLogic.clampWeek(currentWeekRaw)} 周显示。"
        } else {
            "今天已经超出第 ${ScheduleLogic.DISPLAY_WEEK_MAX} 周（按第一周推算为第 $currentWeekRaw 周），当前按第 ${ScheduleLogic.clampWeek(currentWeekRaw)} 周显示，请检查第一周日期。"
        }
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
    }
}

/** 经典 7 列 × 12 节周课表网格，课程块按节次跨行显示。 */
@Composable
fun TimetableGrid(
    week: Int,
    today: LocalDate,
    semester: SemesterConfig,
    courses: List<Course>,
    dark: Boolean,
    onCourseClick: (Course) -> Unit,
    onEmptyCellClick: (weekday: Int, period: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cellHeight = 62.dp
    val timeColumnWidth = 34.dp
    val gridLine = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val todayWeekday = today.dayOfWeek.value
    val currentWeek = ScheduleLogic.weekOf(today, semester.firstWeekMonday)
    val headerDates = (1..7).map { ScheduleLogic.dateOf(week, it, semester.firstWeekMonday) }

    Column(modifier = modifier.fillMaxSize()) {
        // 星期与日期表头
        Row(
            modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(modifier = Modifier.width(timeColumnWidth))
            for (weekday in 1..7) {
                val isToday = week == currentWeek && weekday == todayWeekday
                val date = headerDates[weekday - 1]
                Column(
                    modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = ScheduleLogic.weekdayName(weekday),
                        fontSize = 12.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                        color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${date.monthValue}/${date.dayOfMonth}",
                        fontSize = 10.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        HorizontalDivider(color = gridLine, thickness = 0.7.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(end = 4.dp)) {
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
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = PeriodTimes.startLabel(period),
                                fontSize = 8.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            )
                        }
                    }
                }
                // 7 天列
                for (weekday in 1..7) {
                    val isToday = week == currentWeek && weekday == todayWeekday
                    val dayCourses = ScheduleLogic.coursesForDay(week, weekday, courses)
                    val columnBackground = when {
                        isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.055f)
                        weekday >= 6 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        else -> Color.Transparent
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(cellHeight * PeriodTimes.COUNT)
                            .background(columnBackground),
                    ) {
                        // 空白格子：点击可快速添加课程
                        Column(modifier = Modifier.fillMaxSize()) {
                            for (period in 1..PeriodTimes.COUNT) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(cellHeight)
                                        .border(0.5.dp, gridLine)
                                        .clickable { onEmptyCellClick(weekday, period) },
                                )
                            }
                        }
                        // 课程块：按开始节次偏移、按节数跨行
                        dayCourses.forEach { course ->
                            val palette = courseColorAt(course.colorIndex)
                            val container = Color(if (dark) palette.darkContainer else palette.lightContainer)
                            val onContainer = if (dark) Color(0xFFE9F1FB) else Color(0xFF16202E)
                            val span = (course.endPeriod - course.startPeriod + 1).coerceAtLeast(1)
                            val blockHeight = cellHeight * span - 3.dp
                            Surface(
                                onClick = { onCourseClick(course) },
                                shape = RoundedCornerShape(6.dp),
                                color = container,
                                modifier = Modifier
                                    .padding(horizontal = 1.5.dp)
                                    .offset(y = cellHeight * (course.startPeriod - 1) + 1.5.dp)
                                    .height(blockHeight)
                                    .fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 3.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = course.name,
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = onContainer,
                                        maxLines = if (span >= 2) 4 else 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (span >= 2 && course.location.isNotBlank()) {
                                        Text(
                                            text = course.location,
                                            fontSize = 8.sp,
                                            lineHeight = 10.sp,
                                            color = onContainer.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
