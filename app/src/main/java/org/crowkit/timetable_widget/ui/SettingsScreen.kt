package org.crowkit.timetable_widget.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.crowkit.timetable_widget.data.AppData
import org.crowkit.timetable_widget.data.ScheduleLogic
import org.crowkit.timetable_widget.data.SemesterConfig
import org.crowkit.timetable_widget.data.SyncState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** 设置页：学期设置、教务账号导入、桌面小组件说明。 */
@Composable
fun SettingsScreen(
    data: AppData,
    syncState: SyncState,
    onSaveSemester: (SemesterConfig) -> Unit,
    onSync: (username: String, password: String) -> Unit,
    onClearSynced: () -> Unit,
    onRefreshWidget: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SemesterCard(saved = data.semester, onSave = onSaveSemester)
        JwSyncCard(data = data, syncState = syncState, onSync = onSync, onClearSynced = onClearSynced)
        WidgetInfoCard(onRefreshWidget = onRefreshWidget)
        Text(
            text = "数据仅保存在本机；课表数据来自北师大教务系统（ss.bnu.edu.cn）。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun SectionTitle(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SemesterCard(saved: SemesterConfig?, onSave: (SemesterConfig) -> Unit) {
    val today = remember { LocalDate.now() }
    val defaultX = remember { defaultAcademicYear(today) }
    val defaultT = remember { defaultTerm(today) }
    val savedKey = saved?.let { "${it.xn}|${it.term}|${it.firstWeekMonday}" } ?: "none"

    var xn by rememberSaveable(savedKey) { mutableStateOf(saved?.xn ?: defaultX) }
    var term by rememberSaveable(savedKey) { mutableIntStateOf(saved?.term ?: defaultT) }
    var mondayText by rememberSaveable(savedKey) {
        mutableStateOf((saved?.firstWeekMonday ?: suggestedFirstMonday(defaultX, defaultT)).toString())
    }
    // 用户是否手动选过日期；没选过时随学年/学期联动更新推荐日期
    var mondayTouched by rememberSaveable(savedKey) { mutableStateOf(saved != null) }
    var adjustHint by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var yearMenu by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }

    val mondayDate = remember(mondayText) {
        try {
            LocalDate.parse(mondayText)
        } catch (_: Exception) {
            null
        }
    }
    val currentSuggestion = suggestedFirstMonday(xn, term).toString()
    var previousSuggestion by remember(savedKey) {
        mutableStateOf(suggestedFirstMonday(saved?.xn ?: defaultX, saved?.term ?: defaultT).toString())
    }

    // 学年/学期变化时：如果日期还是上次的推荐值（或用户没手动选过），就跟着更新推荐日期
    LaunchedEffect(xn, term) {
        if (!mondayTouched || mondayText == previousSuggestion) {
            mondayText = currentSuggestion
            mondayTouched = false
            adjustHint = null
        }
        previousSuggestion = currentSuggestion
    }
    val years = remember(xn, today.year) {
        (((today.year - 5)..(today.year + 3)).map { it.toString() } + xn).distinct().sorted()
    }

    SettingsCard {
        SectionTitle(Icons.Default.DateRange, "学期设置")
        Text(
            text = "课表按「学年学期 + 第一周周一」推算周次。设置完成后，应用内课表和桌面小组件才能正确显示课程。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text("学年", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box {
            OutlinedButton(
                onClick = { yearMenu = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val endYear = xn.toIntOrNull()?.plus(1)?.toString() ?: ""
                    Text("$xn-$endYear 学年")
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                }
            }
            DropdownMenu(expanded = yearMenu, onDismissRequest = { yearMenu = false }) {
                years.forEach { year ->
                    val endYear = year.toIntOrNull()?.plus(1)?.toString() ?: ""
                    DropdownMenuItem(
                        text = { Text("$year-$endYear 学年") },
                        onClick = {
                            xn = year
                            yearMenu = false
                        },
                    )
                }
            }
        }

        Text("学期", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = term == 1, onClick = { term = 1 }, label = { Text("第一学期") })
            FilterChip(selected = term == 2, onClick = { term = 2 }, label = { Text("第二学期") })
        }

        Text("第一周周一日期", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(
            onClick = { showPicker = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
        ) {
            Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = mondayDate?.let { date ->
                    val weekday = ScheduleLogic.weekdayName(date.dayOfWeek.value)
                    "$date（$weekday）"
                } ?: "选择日期",
            )
        }
        Text(
            text = "请以学校校历公布的第一周周一为准；默认日期为按校历估算，可点击修改（选到非周一会自动调整为该周周一）。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        adjustHint?.let { hint ->
            Text(text = hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
        }
        error?.let { message ->
            Text(text = message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        Button(
            onClick = {
                val date = mondayDate
                if (date == null) {
                    error = "请选择第一周周一日期"
                } else {
                    error = null
                    onSave(SemesterConfig(xn = xn, term = term, firstWeekMonday = ScheduleLogic.mondayOfWeek(date)))
                }
            },
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(if (saved == null) "保存学期设置" else "更新学期设置", fontWeight = FontWeight.SemiBold)
        }
        saved?.let { config ->
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "当前已保存：${config.label} · 第一周周一 ${config.firstWeekMonday}",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }

    if (showPicker) {
        FirstWeekDatePickerDialog(
            initialDate = mondayDate ?: suggestedFirstMonday(xn, term),
            onDismiss = { showPicker = false },
            onConfirm = { picked ->
                val monday = ScheduleLogic.mondayOfWeek(picked)
                mondayText = monday.toString()
                mondayTouched = true
                adjustHint = if (picked != monday) "已自动调整为所选日期所在周的周一：$monday" else null
                error = null
                showPicker = false
            },
        )
    }
}

@Composable
private fun JwSyncCard(
    data: AppData,
    syncState: SyncState,
    onSync: (String, String) -> Unit,
    onClearSynced: () -> Unit,
) {
    var username by rememberSaveable(data.username) { mutableStateOf(data.username) }
    var password by remember { mutableStateOf("") }
    val loading = syncState is SyncState.Loading

    LaunchedEffect(syncState) {
        if (syncState is SyncState.Success) password = ""
    }

    SettingsCard {
        SectionTitle(Icons.Default.Person, "教务系统导入")
        Text(
            text = "输入教务系统（学校统一身份认证）的用户名和密码，登录后自动获取已选课程，并解析课程名、上课时间与地点。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text("学号 / 用户名") },
            singleLine = true,
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("密码") },
            singleLine = true,
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                if (!loading && username.isNotBlank() && password.isNotEmpty()) onSync(username, password)
            }),
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
        )
        Button(
            onClick = { onSync(username, password) },
            enabled = !loading && username.isNotBlank() && password.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("正在登录并获取课表…")
            } else {
                Text("登录并获取课表", fontWeight = FontWeight.SemiBold)
            }
        }

        when (syncState) {
            is SyncState.Loading -> Text(
                text = "正在连接学校统一身份认证（cas.bnu.edu.cn），通常需要几秒钟…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is SyncState.Success -> Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = syncState.message,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    syncState.warning?.let { warning ->
                        Text(
                            text = warning,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
            is SyncState.Error -> Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = syncState.message,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            SyncState.Idle -> Unit
        }

        if (data.lastSyncAt > 0L) {
            Text(
                text = "上次导入：${ScheduleLogic.formatDateTime(data.lastSyncAt)} · ${data.lastSyncTermLabel.ifEmpty { "未知学期" }} · ${data.lastSyncCount} 条上课安排",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (data.hasSyncedCourses) {
            TextButton(onClick = onClearSynced, enabled = !loading) {
                Text("清除已导入的教务课程", color = MaterialTheme.colorScheme.error)
            }
        }
        Text(
            text = "说明：登录通过学校统一身份认证完成，密码只用于本次导入，不会保存在本机，也不会上传到其他服务器。若账号开启了二次认证（短信/微信验证），暂不支持自动登录，请先在已绑定设备上完成验证后再试。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WidgetInfoCard(onRefreshWidget: () -> Unit) {
    SettingsCard {
        SectionTitle(Icons.Default.Info, "桌面小组件")
        WidgetBullet("每天 21:00 前：显示今天当前时间之后尚未结束的课程；正在上的课会标记为「上课中」。")
        WidgetBullet("每天 21:00 起：自动切换为展示明天全天的课程。")
        WidgetBullet("小组件会在下节课开始/结束、21:00 和零点自动刷新，另有 30 分钟周期的兜底刷新，无需一直打开应用。")
        WidgetBullet("添加方法：长按桌面空白处 → 小组件（微件）→ 找到「北师大课程表」，拖到桌面即可；可自由调整大小。")
        OutlinedButton(
            onClick = onRefreshWidget,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("立即刷新桌面小组件")
        }
    }
}

@Composable
private fun WidgetBullet(text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun defaultAcademicYear(today: LocalDate): String {
    val year = if (today.monthValue >= 8) today.year else today.year - 1
    return year.toString()
}

private fun defaultTerm(today: LocalDate): Int = if (today.monthValue in 2..7) 2 else 1

/** 按校历估算第一周周一：秋季学期取 9 月 1 日（或之后）的周一，春季学期取 2 月 20 日（或之后）的周一。 */
internal fun suggestedFirstMonday(xn: String, term: Int): LocalDate {
    val startYear = xn.toIntOrNull() ?: LocalDate.now().year
    val anchor = if (term == 1) LocalDate.of(startYear, 9, 1) else LocalDate.of(startYear + 1, 2, 20)
    return anchor.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))
}
