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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.crowkit.timetable_widget.data.COURSE_COLORS
import org.crowkit.timetable_widget.data.Course
import org.crowkit.timetable_widget.data.PeriodTimes
import org.crowkit.timetable_widget.data.ScheduleLogic
import org.crowkit.timetable_widget.data.WeekSpec
import org.crowkit.timetable_widget.data.courseColorAt
import org.crowkit.timetable_widget.data.entryPlaceLine
import org.crowkit.timetable_widget.data.entryScheduleLine
import org.crowkit.timetable_widget.data.uniqueSortedEntries
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

// ---------------------------------------------------------------------------
// 公用的表单小组件
// ---------------------------------------------------------------------------

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun WeekdayChips(weekday: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (day in 1..7) {
            FilterChip(
                selected = weekday == day,
                onClick = { onSelect(day) },
                label = { Text(ScheduleLogic.weekdayName(day)) },
            )
        }
    }
}

@Composable
private fun PeriodRangePicker(
    startPeriod: Int,
    endPeriod: Int,
    onStartChange: (Int) -> Unit,
    onEndChange: (Int) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PeriodDropdown(
            label = "开始",
            selected = startPeriod,
            options = (1..PeriodTimes.COUNT).toList(),
        ) { picked ->
            onStartChange(picked)
            if (endPeriod < picked) onEndChange(picked)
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
            onSelect = onEndChange,
        )
    }
}

@Composable
private fun WeeksField(weeksText: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = weeksText,
        onValueChange = onValueChange,
        label = { Text("周次 *") },
        supportingText = { Text("如 1-16、1-16单周、1-16双周") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ColorPicker(colorIndex: Int, onSelect: (Int) -> Unit) {
    FieldLabel("课程颜色")
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = colorIndex == -1,
            onClick = { onSelect(-1) },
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
                    .clickable { onSelect(index) },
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

@Composable
private fun CompactIconButton(icon: ImageVector, description: String, tint: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(34.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun FormError(message: String?) {
    message?.let {
        Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}

// ---------------------------------------------------------------------------
// 新建课程（课程级信息 + 第一条上课安排）
// ---------------------------------------------------------------------------

/** 手动添加一门新课程：包含课程级信息与第一条上课安排。 */
@Composable
fun CourseCreateDialog(
    onDismiss: () -> Unit,
    onCreate: (Course) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var shortName by rememberSaveable { mutableStateOf("") }
    var classNumber by rememberSaveable { mutableStateOf("") }
    var credit by rememberSaveable { mutableStateOf("") }
    var courseCode by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var colorIndex by rememberSaveable { mutableIntStateOf(-1) }
    var teacher by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("") }
    var weekday by rememberSaveable { mutableIntStateOf(1) }
    var startPeriod by rememberSaveable { mutableIntStateOf(1) }
    var endPeriod by rememberSaveable { mutableIntStateOf(2) }
    var weeksText by rememberSaveable { mutableStateOf("1-16") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加课程", fontWeight = FontWeight.Bold) },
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
                ColorPicker(colorIndex = colorIndex, onSelect = { colorIndex = it })

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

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
                WeekdayChips(weekday = weekday, onSelect = { weekday = it })
                FieldLabel("节次")
                PeriodRangePicker(
                    startPeriod = startPeriod,
                    endPeriod = endPeriod,
                    onStartChange = { startPeriod = it },
                    onEndChange = { endPeriod = it },
                )
                WeeksField(weeksText = weeksText, onValueChange = { weeksText = it; error = null })
                FormError(error)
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
                        onCreate(
                            Course(
                                id = "",
                                name = trimmedName,
                                shortName = shortName.trim(),
                                teacher = teacher.trim(),
                                location = location.trim(),
                                weekday = weekday,
                                startPeriod = start,
                                endPeriod = end,
                                weeks = weeks,
                                weekText = weeksText.trim(),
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
                Text("添加", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

// ---------------------------------------------------------------------------
// 编辑课程级信息（课程名称、简称、班级号、学分、课程代码、备注、颜色）
// ---------------------------------------------------------------------------

/** 在课程详情弹窗标题右侧点击编辑按钮后打开：只编辑课程级信息，作用于全部同名课程。 */
@Composable
fun CourseInfoEditDialog(
    initial: Course,
    onDismiss: () -> Unit,
    onSave: (Course) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var shortName by rememberSaveable { mutableStateOf(initial.shortName) }
    var classNumber by rememberSaveable { mutableStateOf(initial.classNumber) }
    var credit by rememberSaveable { mutableStateOf(initial.credit) }
    var courseCode by rememberSaveable { mutableStateOf(initial.courseCode) }
    var note by rememberSaveable { mutableStateOf(initial.note) }
    var colorIndex by rememberSaveable { mutableIntStateOf(initial.colorIndex) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑课程信息", fontWeight = FontWeight.Bold) },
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
                ColorPicker(colorIndex = colorIndex, onSelect = { colorIndex = it })
                FormError(error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val trimmedName = name.trim()
                if (trimmedName.isEmpty()) {
                    error = "请输入课程名称"
                } else {
                    onSave(
                        initial.copy(
                            name = trimmedName,
                            shortName = shortName.trim(),
                            classNumber = classNumber.trim(),
                            credit = credit.trim(),
                            courseCode = courseCode.trim(),
                            note = note.trim(),
                            colorIndex = if (colorIndex >= 0) colorIndex else initial.colorIndex,
                        )
                    )
                }
            }) {
                Text("保存", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

// ---------------------------------------------------------------------------
// 添加 / 编辑单条上课安排（只包含教师、地点、星期、节次、周次）
// ---------------------------------------------------------------------------

/**
 * 编辑或添加一条上课安排。课程级信息（名称、简称、班级号、学分、课程代码、备注、颜色）不在此处编辑。
 * - [initial] 不为空：编辑已有安排
 * - [initial] 为空：为同名课程 [group] 添加一条新的安排（教师、地点默认沿用该课程已有安排）
 */
@Composable
fun CourseEntryDialog(
    initial: Course?,
    group: Course,
    onDismiss: () -> Unit,
    onSave: (Course) -> Unit,
) {
    var teacher by rememberSaveable { mutableStateOf(initial?.teacher ?: group.teacher) }
    var location by rememberSaveable { mutableStateOf(initial?.location ?: group.location) }
    var weekday by rememberSaveable { mutableIntStateOf(initial?.weekday?.coerceIn(1, 7) ?: 1) }
    var startPeriod by rememberSaveable { mutableIntStateOf(initial?.startPeriod?.coerceIn(1, PeriodTimes.COUNT) ?: 1) }
    var endPeriod by rememberSaveable { mutableIntStateOf(initial?.endPeriod?.coerceIn(1, PeriodTimes.COUNT) ?: 2) }
    var weeksText by rememberSaveable {
        mutableStateOf(initial?.let { it.weekText.trim().ifEmpty { WeekSpec.compact(it.weeks) } } ?: "1-16")
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (initial == null) "添加安排" else "编辑安排",
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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
                WeekdayChips(weekday = weekday, onSelect = { weekday = it })
                FieldLabel("节次")
                PeriodRangePicker(
                    startPeriod = startPeriod,
                    endPeriod = endPeriod,
                    onStartChange = { startPeriod = it },
                    onEndChange = { endPeriod = it },
                )
                WeeksField(weeksText = weeksText, onValueChange = { weeksText = it; error = null })
                FormError(error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val weeks = WeekSpec.parse(weeksText)
                if (weeks.isEmpty()) {
                    error = "周次格式不正确"
                } else {
                    val start = minOf(startPeriod, endPeriod).coerceIn(1, PeriodTimes.COUNT)
                    val end = maxOf(startPeriod, endPeriod).coerceIn(1, PeriodTimes.COUNT)
                    val entry = if (initial != null) {
                        initial.copy(
                            teacher = teacher.trim(),
                            location = location.trim(),
                            weekday = weekday,
                            startPeriod = start,
                            endPeriod = end,
                            weeks = weeks,
                            weekText = weeksText.trim(),
                        )
                    } else {
                        Course(
                            id = "",
                            name = group.name,
                            shortName = group.shortName,
                            teacher = teacher.trim(),
                            location = location.trim(),
                            weekday = weekday,
                            startPeriod = start,
                            endPeriod = end,
                            weeks = weeks,
                            weekText = weeksText.trim(),
                            courseCode = group.courseCode,
                            classNumber = group.classNumber,
                            credit = group.credit,
                            note = group.note,
                            colorIndex = group.colorIndex,
                        )
                    }
                    onSave(entry)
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

// ---------------------------------------------------------------------------
// 课程详情弹窗（标题右侧编辑按钮；无「关闭」按钮）
// ---------------------------------------------------------------------------

/**
 * 同名课程详情弹窗：展示课程级信息（简称、课程代码、班级号、学分、备注）与全部上课安排。
 * 标题右侧的铅笔按钮编辑课程级信息；每条安排右侧的铅笔按钮只编辑该安排的时间地点；
 * 每条安排可单独删除，也可继续添加新的安排；底部可删除整门课程（无「关闭」按钮，点外部或返回即可关闭）。
 */
@Composable
fun CourseGroupDialog(
    groupName: String,
    courses: List<Course>,
    weekRange: Pair<Int, Int>?,
    onDismiss: () -> Unit,
    onEditInfo: () -> Unit,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = groupName,
                    modifier = Modifier.weight(1f),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    lineHeight = 23.sp,
                )
                CompactIconButton(
                    icon = Icons.Default.Edit,
                    description = "编辑课程信息",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onEditInfo,
                )
            }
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
                            CompactIconButton(Icons.Default.Edit, "编辑安排", MaterialTheme.colorScheme.onSurfaceVariant) {
                                onEditEntry(entry)
                            }
                            CompactIconButton(Icons.Default.Delete, "删除安排", MaterialTheme.colorScheme.error.copy(alpha = 0.85f)) {
                                onDeleteEntry(entry)
                            }
                        }
                    }
                }
            }
        },
        // 不提供「关闭」按钮：点击弹窗外部或系统返回即可关闭
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDeleteGroup) {
                Text("删除课程", color = MaterialTheme.colorScheme.error)
            }
        },
    )
}

// ---------------------------------------------------------------------------
// 第一周日期选择弹窗（自绘日历，固定中文星期表头）
// ---------------------------------------------------------------------------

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
