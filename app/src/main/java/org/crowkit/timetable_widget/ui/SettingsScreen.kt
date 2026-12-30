package org.crowkit.timetable_widget.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.crowkit.timetable_widget.data.AppData
import org.crowkit.timetable_widget.data.ScheduleLogic
import org.crowkit.timetable_widget.data.SemesterConfig
import org.crowkit.timetable_widget.data.SyncState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** 设置页：只保留学期（实时保存）、教务账号、添加到桌面三块。 */
@Composable
fun SettingsScreen(
    data: AppData,
    syncState: SyncState,
    onSaveSemester: (SemesterConfig) -> Unit,
    onSync: (username: String, password: String) -> Unit,
    onClearSynced: () -> Unit,
    onAddToHome: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SemesterCard(saved = data.semester, onSave = onSaveSemester)
        JwSyncCard(data = data, syncState = syncState, onSync = onSync, onClearSynced = onClearSynced)
        WidgetCard(onAddToHome = onAddToHome)
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun SectionTitle(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
        Spacer(modifier = Modifier.width(7.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

/** 学期设置：学年、学期、第一周（周一）。任意一项调整后立即保存，没有保存按钮。 */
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
    // 用户是否手动选过第一周日期；没选过时随学年/学期联动推荐日期
    var customDate by rememberSaveable(savedKey) {
        mutableStateOf(saved != null && saved.firstWeekMonday != suggestedFirstMonday(saved.xn, saved.term))
    }
    var yearMenu by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }

    fun persist(newXn: String, newTerm: Int, newMondayText: String) {
        val date = runCatching { LocalDate.parse(newMondayText) }.getOrNull() ?: suggestedFirstMonday(newXn, newTerm)
        onSave(SemesterConfig(newXn, newTerm, ScheduleLogic.mondayOfWeek(date)))
    }

    // 首次进入且还没有学期配置时，立即保存界面上显示的默认配置
    LaunchedEffect(Unit) {
        if (saved == null) persist(xn, term, mondayText)
    }

    val mondayDate = remember(mondayText) { runCatching { LocalDate.parse(mondayText) }.getOrNull() }
    val years = remember(xn, today.year) {
        (((today.year - 5)..(today.year + 3)).map { it.toString() } + xn).distinct().sorted()
    }
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    SettingsCard {
        SectionTitle(Icons.Default.DateRange, "学期")

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("学年", modifier = Modifier.width(52.dp), fontSize = 14.sp, color = labelColor)
            Box(modifier = Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { yearMenu = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val endYear = xn.toIntOrNull()?.plus(1)?.toString() ?: ""
                        Text("$xn-$endYear 学年", fontSize = 14.sp)
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
                DropdownMenu(expanded = yearMenu, onDismissRequest = { yearMenu = false }) {
                    years.forEach { year ->
                        val endYear = year.toIntOrNull()?.plus(1)?.toString() ?: ""
                        DropdownMenuItem(
                            text = { Text("$year-$endYear 学年") },
                            onClick = {
                                yearMenu = false
                                xn = year
                                val nextMonday = if (customDate) mondayText else suggestedFirstMonday(year, term).toString()
                                mondayText = nextMonday
                                persist(year, term, nextMonday)
                            },
                        )
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("学期", modifier = Modifier.width(52.dp), fontSize = 14.sp, color = labelColor)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = term == 1,
                    onClick = {
                        if (term != 1) {
                            term = 1
                            val nextMonday = if (customDate) mondayText else suggestedFirstMonday(xn, 1).toString()
                            mondayText = nextMonday
                            persist(xn, 1, nextMonday)
                        }
                    },
                    label = { Text("第一学期") },
                )
                FilterChip(
                    selected = term == 2,
                    onClick = {
                        if (term != 2) {
                            term = 2
                            val nextMonday = if (customDate) mondayText else suggestedFirstMonday(xn, 2).toString()
                            mondayText = nextMonday
                            persist(xn, 2, nextMonday)
                        }
                    },
                    label = { Text("第二学期") },
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("第一周", modifier = Modifier.width(52.dp), fontSize = 14.sp, color = labelColor)
            OutlinedButton(
                onClick = { showPicker = true },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = mondayDate?.let { date ->
                        val weekday = ScheduleLogic.weekdayName(date.dayOfWeek.value)
                        "$date $weekday"
                    } ?: "选择日期",
                    fontSize = 14.sp,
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
                customDate = true
                showPicker = false
                persist(xn, term, monday.toString())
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
        SectionTitle(Icons.Default.Person, "教务系统")
        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text("学号") },
            singleLine = true,
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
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
        )
        Button(
            onClick = { onSync(username, password) },
            enabled = !loading && username.isNotBlank() && password.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("正在登录…")
            } else {
                Text("登录并获取课表", fontWeight = FontWeight.SemiBold)
            }
        }
        when (syncState) {
            is SyncState.Success -> Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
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
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = syncState.message,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            else -> Unit
        }
        if (data.hasSyncedCourses) {
            TextButton(
                onClick = onClearSynced,
                enabled = !loading,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                modifier = Modifier.height(30.dp),
            ) {
                Text("清除教务课程", color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun WidgetCard(onAddToHome: () -> Unit) {
    SettingsCard {
        SectionTitle(Icons.Default.Home, "桌面小组件")
        Button(
            onClick = onAddToHome,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("添加到桌面", fontWeight = FontWeight.SemiBold)
        }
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
