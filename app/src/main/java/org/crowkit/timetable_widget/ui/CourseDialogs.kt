package org.crowkit.timetable_widget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.crowkit.timetable_widget.data.COURSE_COLORS
import org.crowkit.timetable_widget.data.Course
import org.crowkit.timetable_widget.data.PeriodTimes
import org.crowkit.timetable_widget.data.ScheduleLogic
import org.crowkit.timetable_widget.data.WeekSpec
import org.crowkit.timetable_widget.data.courseColorAt
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** 点击空白格子时带入的预填信息。 */
data class AddCoursePrefill(val weekday: Int, val period: Int)

/** 手动添加课程对话框。 */
@Composable
fun AddCourseDialog(
    prefill: AddCoursePrefill?,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        teacher: String,
        location: String,
        weekday: Int,
        startPeriod: Int,
        endPeriod: Int,
        weeksText: String,
        weeks: List<Int>,
        colorIndex: Int,
    ) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var teacher by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("") }
    var weekday by rememberSaveable { mutableIntStateOf(prefill?.weekday?.coerceIn(1, 7) ?: 1) }
    var startPeriod by rememberSaveable { mutableIntStateOf(prefill?.period?.coerceIn(1, PeriodTimes.COUNT) ?: 1) }
    var endPeriod by rememberSaveable {
        mutableIntStateOf(prefill?.period?.coerceIn(1, PeriodTimes.COUNT) ?: 2)
    }
    var weeksText by rememberSaveable { mutableStateOf("1-16") }
    // -1 表示按课程名自动配色
    var colorIndex by rememberSaveable { mutableIntStateOf(-1) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (prefill != null) "添加课程 · ${ScheduleLogic.weekdayName(prefill.weekday)}" else "手动添加课程",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("课程名称 *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = teacher,
                    onValueChange = { teacher = it },
                    label = { Text("教师（可选）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("上课地点（可选）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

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
                Text(
                    text = "上课时间：${PeriodTimes.timeRange(startPeriod, endPeriod)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = weeksText,
                    onValueChange = { weeksText = it; error = null },
                    label = { Text("周次 *") },
                    supportingText = { Text("示例：1-16、1-8,10-12、1-16单周、1-16双周") },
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
                    weeks.isEmpty() -> error = "周次格式不正确，请按 1-16、1-16单周 或 1-16双周 填写"
                    else -> {
                        val start = minOf(startPeriod, endPeriod).coerceIn(1, PeriodTimes.COUNT)
                        val end = maxOf(startPeriod, endPeriod).coerceIn(1, PeriodTimes.COUNT)
                        val finalColor = if (colorIndex >= 0) {
                            colorIndex
                        } else {
                            ScheduleLogic.stableColorIndex(trimmedName, COURSE_COLORS.size)
                        }
                        onConfirm(
                            trimmedName,
                            teacher.trim(),
                            location.trim(),
                            weekday,
                            start,
                            end,
                            weeksText.trim(),
                            weeks,
                            finalColor,
                        )
                    }
                }
            }) { Text("添加", fontWeight = FontWeight.SemiBold) }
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
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text("$label 第${selected}节", fontSize = 13.sp)
            Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { period ->
                DropdownMenuItem(
                    text = {
                        Text("第${period}节  ${PeriodTimes.startLabel(period)}-${PeriodTimes.endLabel(period)}")
                    },
                    onClick = {
                        onSelect(period)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** 课程详情对话框。 */
@Composable
fun CourseDetailDialog(course: Course, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = course.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    lineHeight = 24.sp,
                )
                Spacer(modifier = Modifier.height(6.dp))
                SourceBadge(synced = course.isSynced)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DetailRow(
                    label = "时间",
                    value = "${ScheduleLogic.weekdayName(course.weekday)} ${PeriodTimes.rangeLabel(course.startPeriod, course.endPeriod)}\n${PeriodTimes.timeRange(course.startPeriod, course.endPeriod)}",
                )
                DetailRow(
                    label = "周次",
                    value = "${ScheduleLogic.weekLabel(course)}（共 ${course.weeks.size} 周）",
                )
                DetailRow(label = "地点", value = course.location.ifBlank { "未填写" })
                DetailRow(label = "教师", value = course.teacher.ifBlank { "未填写" })
                if (course.classCode.isNotBlank()) DetailRow(label = "班级", value = course.classCode)
                if (course.courseCode.isNotBlank()) DetailRow(label = "课程代码", value = course.courseCode)
                if (course.credit.isNotBlank()) DetailRow(label = "学分", value = course.credit)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
        dismissButton = {
            TextButton(onClick = onDelete) {
                Text("删除", color = MaterialTheme.colorScheme.error)
            }
        },
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            modifier = Modifier.width(60.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Start,
        )
    }
}

/** 选择第一周周一日期。返回的日期会被规范化到所选日期所在周的周一。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirstWeekDatePickerDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = state.selectedDateMillis
                if (millis != null) {
                    onConfirm(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                } else {
                    onDismiss()
                }
            }) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    ) {
        DatePicker(
            state = state,
            title = {
                Text(
                    text = "选择第一周的周一",
                    modifier = Modifier.padding(start = 24.dp, top = 16.dp, end = 12.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            },
        )
    }
}
