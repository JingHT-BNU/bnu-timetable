package org.crowkit.timetable_widget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.crowkit.timetable_widget.data.AppData
import org.crowkit.timetable_widget.data.Course
import org.crowkit.timetable_widget.data.CourseGroupDisplay
import org.crowkit.timetable_widget.data.buildCourseGroups
import org.crowkit.timetable_widget.data.courseColorAt

/**
 * 课程管理页：按课程全名合并展示（不区分教务/手动），不显示具体时间；
 * 点击卡片查看/编辑该课程的全部上课安排，右侧删除按钮删除整门课程。
 */
@Composable
fun CoursesScreen(
    data: AppData,
    onAdd: () -> Unit,
    onClearAll: () -> Unit,
    onCourseClick: (Course) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onGoSettings: () -> Unit,
) {
    val groups = remember(data.courses) { buildCourseGroups(data.courses) }
    var showClearConfirm by remember { mutableStateOf(false) }
    if (groups.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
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
            Text("还没有课程", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(14.dp))
            Button(onClick = onAdd, shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("手动添加")
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onGoSettings, shape = RoundedCornerShape(12.dp)) {
                Text("从教务导入")
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 4.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "共 ${groups.size} 门课程",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // 「清空」按钮位于「手动添加」左侧，点击后二次确认再清空全部课程
            OutlinedButton(
                onClick = { showClearConfirm = true },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text("清空")
            }
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onAdd,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("手动添加")
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items = groups, key = { it.name }) { group ->
                CourseGroupCard(
                    group = group,
                    onClick = { onCourseClick(group.entries.first()) },
                    onDelete = { onDeleteGroup(group.name) },
                )
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("清空课程", fontWeight = FontWeight.Bold) },
            text = { Text("将删除全部 ${groups.size} 门课程的上课安排。") },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    onClearAll()
                }) {
                    Text("清空", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun CourseGroupCard(group: CourseGroupDisplay, onClick: () -> Unit, onDelete: () -> Unit) {
    val palette = courseColorAt(group.colorIndex)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(46.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(palette.accent)),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f).padding(vertical = 2.dp)) {
                // 课程列表中不显示简称（简称仅在课表、小组件和课程详情弹窗中体现）
                Text(
                    text = group.name,
                    fontSize = 16.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                group.lines.forEachIndexed { index, line ->
                    // 相同信息行与差异信息行之间多空半行（1.5 倍行距：18sp 行高 → 首行间距 2dp + 9dp）
                    val topPadding = when {
                        index == 0 -> 2.dp
                        index == 1 && group.gapAfterFirstLine -> 11.dp
                        else -> 2.dp
                    }
                    Text(
                        text = line,
                        modifier = Modifier.padding(top = topPadding),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "删除 ${group.name}",
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                )
            }
        }
    }
}
