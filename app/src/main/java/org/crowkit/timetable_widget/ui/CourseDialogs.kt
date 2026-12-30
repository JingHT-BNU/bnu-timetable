package org.crowkit.timetable_widget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.crowkit.timetable_widget.data.COURSE_COLORS
import org.crowkit.timetable_widget.data.Course
import org.crowkit.timetable_widget.data.PeriodTimes
import org.crowkit.timetable_widget.data.ScheduleLogic
import org.crowkit.timetable_widget.data.SOURCE_MANUAL
import org.crowkit.timetable_widget.data.WeekSpec
import org.crowkit.timetable_widget.data.courseColorAt
import org.crowkit.timetable_widget.data.entryPlaceLine
import org.crowkit.timetable_widget.data.entryScheduleLine
import org.crowkit.timetable_widget.data.uniqueSortedEntries
import org.crowkit.timetable_widget.data.weekDisplayOrEmpty
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * 添加 / 编辑一条上课安排。
 * - [initial] 不为空：编辑已有安排（课程级信息会同步到全部同名课程）
 * - [initial] 为空、[groupTemplate] 不为空：为已有同名课程添加一条新的上课安排
 * - 两者都为空：新建课程
 */
@Composable
fun CourseEditDialog(
    initial: Course?,
    groupTemplate: Course?,
    onDismiss: () -> Unit,
    onSave: (Course) -> Unit,
) {
    val base = initial ?: groupTemplate
    var name by rememberSaveable { mutableStateOf(base?.name ?: "") }
    var shortName by rememberSaveable { mutableStateOf(base?.shortName ?: "") }
    var teacher by rememberSaveable { mutableStateOf(initial?.teacher ?: "") }
    var location by rememberSaveable { mutableStateOf(initial?.location ?: "") }
    var weekday by rememberSaveable { mutableIntStateOf(initial?.weekday?.coerceIn(1, 7) ?: 1) }
    var startPeriod by rememberSaveable { mutableIntStateOf(initial?.startPeriod?.coerceIn(1, PeriodTimes.COUNT) ?: 1) }
    var endPeriod by rememberSaveable { mutableIntStateOf(initial?.endPeriod?.coerceIn(1, PeriodTimes.COUNT) ?: 2) }
    var weeksText by rememberSaveable {
        mutableStateOf(initial?.let { it.weekText.trim().ifEmpty { WeekSpec.compact(it.weeks) } } ?: "1-16")
    }
    var classNumber by rememberSaveable { mutableStateOf(base?.classNumber ?: "") }
    var courseCode by rememberSaveable { mutableStateOf(base?.courseCode ?: "") }
    var credit by rememberSaveable { mutableStateOf(base?.credit ?: "") }
    var note by rememberSaveable { mutableStateOf(base?.note ?: "") }
    // -1 表示按课程名称自动配色
    var colorIndex by rememberSaveable { mutableIntStateOf(base?.colorIndex ?: -1) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "添加课程" else "编辑课程",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("课程名称 *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = shortName,
                    onValueChange = { shortName = it },
                    label = { Text("简称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = teacher,
                        onValueChange = { teacher = it },
                        label = { Text("教师") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("地点") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                FieldLabel("星期")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (day in 1..7) {
                        FilterChip(
                            selected = weekday == day,
                            onClick = { weekday = day },
                            label = { Text(ScheduleLogic.weekdayName(day)) },
                        )
                    }
                }

                FieldLabel("节次")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PeriodDropdown(
                        label = "开始",
                        selected = startPeriod,
                        options = (1..PeriodTimes.COUNT).toList(),
                    ) { picked ->
                        startPeriod = picked
                        if (endPeriod < picked) endPeriod = picked
                    }
                    Text(
                        text = " 至 ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PeriodDropdown(
                        label = "结束",
                        selected = endPeriod,
                        options = (startPeriod..PeriodTimes.COUNT).toList(),
                    ) { picked -> endPeriod = picked }
                }

                OutlinedTextField(
                    value = weeksText,
                    onValueChange = { weeksText = it; error = null },
                    label = { Text("周次 *") },
                    supportingText = { Text("如 1-16、1-16单周、1-16双周") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = classNumber,
                        onValueChange = { classNumber = it },
                        label = { Text("班级号") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = credit,
                        onValueChange = { credit = it },
                        label = { Text("学分") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = courseCode,
                    onValueChange = { courseCode = it },
                    label = { Text("课程代码") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                FieldLabel("课程颜色")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = colorIndex == -1,
                        onClick = { colorIndex = -1 },
                        label = { Text("自动") },
                    )
                    for (index in COURSE_COLORS.indices) {
                        val palette = courseColorAt(index)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(palette.accent))
                                .then(
                                    if (colorIndex == index) {
                                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { colorIndex = index },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (colorIndex == index) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "已选择颜色",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                error?.let { message ->
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val trimmedName = name.trim()
                val weeks = WeekSpec.parse(weeksText)
                when {
                    trimmedName.isEmpty() -> error = "请输入课程名称"
                    weeks.isEmpty() -> error = "周次格式不正确"
                    else -> {
                        val start = minOf(startPeriod, endPeriod).coerceIn(1, PeriodTimes.COUNT)
                        val end = maxOf(startPeriod, endPeriod).coerceIn(1, PeriodTimes.COUNT)
                        val finalColor = if (colorIndex >= 0) {
                            colorIndex
                        } else {
                            ScheduleLogic.stableColorIndex(trimmedName, COURSE_COLORS.size)
                        }
                        onSave(
                            Course(
                                id = initial?.id ?: "",
                                name = trimmedName,
                                shortName = shortName.trim(),
                                teacher = teacher.trim(),
                                location = location.trim(),
                                weekday = weekday,
                                startPeriod = start,
                                endPeriod = end,
                                weeks = weeks,
                                weekText = weeksText.trim(),
                                source = initial?.source ?: SOURCE_MANUAL,
                                courseCode = courseCode.trim(),
                                classNumber = classNumber.trim(),
                                credit = credit.trim(),
                                note = note.trim(),
                                colorIndex = finalColor,
                            )
                        )
                    }
                }
            }) {
                Text(if (initial == null) "添加" else "保存", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PeriodDropdown(label: String, selected: Int, options: List<Int>, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text("$label ${selected}节", fontSize = 13.sp)
            Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { period ->
                DropdownMenuItem(
                    text = { Text("第${period}节  ${PeriodTimes.startLabel(period)}-${PeriodTimes.endLabel(period)}") },
                    onClick = {
                        onSelect(period)
                        expanded = false
                    },
                )
            }
        }
    }
}

/**
 * 同名课程详情 / 编辑弹窗：展示课程级信息（简称、课程代码、班级号、学分、备注）与全部上课安排，
 * 每条安排可单独编辑或删除，也可继续添加新的上课安排。
 */
@Composable
fun CourseGroupDialog(
    groupName: String,
    courses: List<Course>,
    weekRange: Pair<Int, Int>?,
    onDismiss: () -> Unit,
    onEditEntry: (Course) -> Unit,
    onAddEntry: (Course) -> Unit,
    onDeleteEntry: (Course) -> Unit,
    onDeleteGroup: () -> Unit,
) {
    val entries = remember(courses) { uniqueSortedEntries(courses) }
    if (entries.isEmpty()) return
    val first = entries.first()
    val shortName = courses.firstOrNull { it.shortName.isNotBlank() }?.shortName.orEmpty()
    val infoLines = buildList {
        if (shortName.isNotBlank()) add("简称" to shortName)
        if (first.courseCode.isNotBlank()) add("课程代码" to first.courseCode)
        if (first.classNumber.isNotBlank()) add("班级号" to first.classNumber)
        if (first.credit.isNotBlank()) add("学分" to first.credit)
        if (first.note.isNotBlank()) add("备注" to first.note)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = groupName,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                lineHeight = 23.sp,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                infoLines.forEach { (label, value) ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = label,
                            modifier = Modifier.width(64.dp),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = value,
                            modifier = Modifier.weight(1f),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                if (infoLines.isNotEmpty()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 2.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "上课安排",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "＋ 添加",
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onAddEntry(first) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                entries.forEach { entry ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entryScheduleLine(entry, weekRange),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                val place = entryPlaceLine(entry)
                                if (place.isNotBlank()) {
                                    Text(
                                        text = place,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            CompactIconButton(Icons.Default.Edit, "编辑", MaterialTheme.colorScheme.onSurfaceVariant) {
                                onEditEntry(entry)
                            }
                            CompactIconButton(Icons.Default.Delete, "删除", MaterialTheme.colorScheme.error.copy(alpha = 0.85f)) {
                                onDeleteEntry(entry)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
        dismissButton = {
            TextButton(onClick = onDeleteGroup) {
                Text("删除课程", color = MaterialTheme.colorScheme.error)
            }
        },
    )
}

@Composable
private fun CompactIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier.size(34.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(18.dp))
    }
}

/**
 * 自绘的第一周日期选择弹窗：星期表头固定为「一 二 三 四 五 六 日」，
 * 不依赖系统 DatePicker 的本地化星期缩写（部分手机系统会全部显示成「星」）。
 */
@Composable
fun FirstWeekDatePickerDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    var selected by remember { mutableStateOf(initialDate) }
    var month by remember { mutableStateOf(YearMonth.from(initialDate)) }
    val today = remember { LocalDate.now() }
    val weekdayLabels = listOf("一", "二", "三", "四", "五", "六", "日")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("第一周周一", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = { month = month.minusMonths(1) }) {
                        Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "上个月")
                    }
                    Text(
                        text = "${month.year}年${month.monthValue}月",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    IconButton(onClick = { month = month.plusMonths(1) }) {
                        Icon(Icons.Default.KeyboardArrowRight, contentDescription = "下个月")
                    }
                }
                // 星期表头（固定中文）：一 二 三 四 五 六 日
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekdayLabels.forEach { label ->
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val leading = month.atDay(1).dayOfWeek.value - 1
                val daysInMonth = month.lengthOfMonth()
                val rows = (leading + daysInMonth + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (row in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (column in 0..6) {
                                val dayNumber = row * 7 + column - leading + 1
                                if (dayNumber in 1..daysInMonth) {
                                    val date = month.atDay(dayNumber)
                                    val isSelected = date == selected
                                    val isToday = date == today
                                    val isMonday = date.dayOfWeek == DayOfWeek.MONDAY
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .clickable { selected = date },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "$dayNumber",
                                            fontSize = 14.sp,
                                            fontWeight = if (isSelected || isMonday) FontWeight.SemiBold else FontWeight.Normal,
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                                isMonday || isToday -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f).height(40.dp).padding(2.dp))
                                }
                            }
                        }
                    }
                }
                val adjusted = ScheduleLogic.mondayOfWeek(selected)
                Text(
                    text = if (adjusted == selected) {
                        "已选：${selected.monthValue}月${selected.dayOfMonth}日 ${ScheduleLogic.weekdayName(selected.dayOfWeek.value)}"
                    } else {
                        "将调整为 ${adjusted.monthValue}月${adjusted.dayOfMonth}日 ${ScheduleLogic.weekdayName(adjusted.dayOfWeek.value)}"
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    textAlign = TextAlign.Center,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                // 无论选到哪一天，都取该日期所在周的周一
                onConfirm(ScheduleLogic.mondayOfWeek(selected))
            }) {
                Text("确定", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
