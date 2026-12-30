package org.crowkit.timetable_widget.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import org.crowkit.timetable_widget.MainActivity
import org.crowkit.timetable_widget.data.Course
import org.crowkit.timetable_widget.data.PeriodTimes
import org.crowkit.timetable_widget.data.ScheduleLogic
import org.crowkit.timetable_widget.data.TimetableRepository
import org.crowkit.timetable_widget.data.WidgetPlan
import org.crowkit.timetable_widget.data.WidgetSnapshot
import org.crowkit.timetable_widget.data.courseColorAt
import java.time.LocalDateTime

/**
 * 北师大课程表桌面小组件（Jetpack Glance）。
 *
 * 展示规则由 [ScheduleLogic.widgetPlan] 决定：
 * - 每天 21:00 前：今天当前时间之后尚未结束的课程（正在上的课标记“上课中”）
 * - 每天 21:00 起：明天全天的课程
 *
 * 小组件为纯文本/色块布局，不使用任何 Bitmap，因此不占用 Android 17 的 RemoteViews 位图内存预算；
 * 每次刷新时通过 [updateAppWidgetState][androidx.glance.appwidget.state.updateAppWidgetState]
 * 写入最新快照，即使在 Glance 活跃会话内也能立即重组显示新数据。
 */
class TimetableGlanceWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(BUCKETS)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // 首次放置或状态尚未写入时，直接用仓库数据作为兜底
        val fallbackJson = TimetableRepository.get(context).snapshotJson()
        provideContent {
            val prefs = currentState<Preferences>()
            val json = prefs[KEY_SNAPSHOT] ?: fallbackJson
            val snapshot = WidgetSnapshot.parse(json)
            val now = LocalDateTime.now()
            val plan = ScheduleLogic.widgetPlan(now, snapshot?.semester, snapshot?.courses.orEmpty())
            WidgetBody(plan)
        }
    }

    /** 组合失败时用零位图的 RemoteViews 文本兜底，避免桌面出现空白或崩溃。 */
    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable,
    ) {
        val fallback = RemoteViews(context.packageName, android.R.layout.simple_list_item_1).apply {
            setTextViewText(android.R.id.text1, "课表小组件暂时无法显示，请打开「北师大课程表」应用重试")
        }
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }

    companion object {
        val KEY_SNAPSHOT = stringPreferencesKey("widget_snapshot")
        val KEY_REVISION = intPreferencesKey("widget_revision")

        /** SizeMode.Responsive 的分档尺寸，覆盖 2x2 到 5x3 等常见桌面格子。 */
        private val BUCKETS = setOf(
            DpSize(140.dp, 110.dp),
            DpSize(140.dp, 160.dp),
            DpSize(180.dp, 110.dp),
            DpSize(180.dp, 160.dp),
            DpSize(180.dp, 220.dp),
            DpSize(250.dp, 110.dp),
            DpSize(250.dp, 160.dp),
            DpSize(250.dp, 220.dp),
            DpSize(320.dp, 110.dp),
            DpSize(320.dp, 180.dp),
            DpSize(320.dp, 260.dp),
        )
    }
}

private object WidgetColors {
    val background = ColorProvider(day = Color(0xFFF7FAFF), night = Color(0xFF121B28))
    val primary = ColorProvider(day = Color(0xFF005BAC), night = Color(0xFF8CC2FF))
    val textPrimary = ColorProvider(day = Color(0xFF16202E), night = Color(0xFFF0F5FC))
    val textSecondary = ColorProvider(day = Color(0xFF5C6B7F), night = Color(0xFFA9B8CB))
    val refreshBackground = ColorProvider(day = Color(0xFFE3EEFC), night = Color(0xFF1E2F47))
    val ongoing = ColorProvider(day = Color(0xFF0E8A63), night = Color(0xFF5AD6A8))
}

@Composable
private fun WidgetBody(plan: WidgetPlan) {
    val size = LocalSize.current
    val heightDp = size.height.value
    val compact = heightDp < 150f
    val maxItems = when {
        heightDp < 120f -> 1
        heightDp < 160f -> 2
        heightDp < 200f -> 3
        heightDp < 240f -> 4
        heightDp < 280f -> 5
        else -> 6
    }
    val openApp = actionStartActivity<MainActivity>()
    val outerPadding = if (compact) 10.dp else 14.dp

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetColors.background)
            .cornerRadius(20.dp)
            .padding(outerPadding)
            .clickable(openApp),
    ) {
        WidgetHeader(plan, compact)
        if (!plan.configured) {
            UnconfiguredBody()
        } else if (plan.courses.isEmpty()) {
            EmptyBody(plan)
        } else {
            Spacer(GlanceModifier.height(if (compact) 4.dp else 8.dp))
            val visible = plan.courses.take(maxItems)
            visible.forEachIndexed { index, course ->
                if (index > 0) Spacer(GlanceModifier.height(if (compact) 4.dp else 7.dp))
                CourseRow(course, plan, compact)
            }
            if (plan.courses.size > visible.size) {
                Spacer(GlanceModifier.height(if (compact) 4.dp else 6.dp))
                Text(
                    text = "还有 ${plan.courses.size - visible.size} 门课，点击查看全部",
                    style = TextStyle(fontSize = 10.sp, color = WidgetColors.textSecondary),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun WidgetHeader(plan: WidgetPlan, compact: Boolean) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            if (!plan.configured) {
                Text(
                    text = "北师大课程表",
                    style = TextStyle(fontSize = if (compact) 14.sp else 15.sp, fontWeight = FontWeight.Bold, color = WidgetColors.primary),
                    maxLines = 1,
                )
                Text(
                    text = "打开应用完成学期设置并导入课表",
                    style = TextStyle(fontSize = 11.sp, color = WidgetColors.textSecondary),
                    maxLines = 1,
                )
            } else {
                val weekday = ScheduleLogic.weekdayName(plan.date.dayOfWeek.value)
                val prefix = if (plan.showTomorrow) "明天" else "今天"
                Text(
                    text = "$prefix · $weekday",
                    style = TextStyle(fontSize = if (compact) 14.sp else 15.sp, fontWeight = FontWeight.Bold, color = WidgetColors.primary),
                    maxLines = 1,
                )
                Text(
                    text = subtitle(plan),
                    style = TextStyle(fontSize = 11.sp, color = WidgetColors.textSecondary),
                    maxLines = 1,
                )
            }
        }
        Spacer(GlanceModifier.width(6.dp))
        Text(
            text = "刷新",
            modifier = GlanceModifier
                .background(WidgetColors.refreshBackground)
                .cornerRadius(10.dp)
                .clickable(actionRunCallback<WidgetRefreshAction>())
                .padding(horizontal = 9.dp, vertical = 4.dp),
            style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = WidgetColors.primary),
            maxLines = 1,
        )
    }
}

private fun subtitle(plan: WidgetPlan): String {
    val datePart = ScheduleLogic.formatDate(plan.date)
    val weekPart = plan.week?.takeIf { plan.inTeachingRange }?.let { " · 第${it}周" }.orEmpty()
    val status = when {
        !plan.inTeachingRange -> "不在教学周内"
        plan.showTomorrow -> if (plan.dayTotalCount == 0) "明天没有课程" else "共 ${plan.dayTotalCount} 门课"
        plan.dayTotalCount == 0 -> "今天没有课程"
        plan.courses.isEmpty() -> "已全部结束"
        else -> "还有 ${plan.courses.size} 门课"
    }
    return datePart + weekPart + " · " + status
}

@Composable
private fun UnconfiguredBody() {
    Box(modifier = GlanceModifier.fillMaxSize().padding(top = 6.dp), contentAlignment = Alignment.CenterStart) {
        Text(
            text = "还没有课表数据。打开应用，设置学年学期和第一周周一日期，再用教务账号导入或手动添加课程。",
            style = TextStyle(fontSize = 12.sp, color = WidgetColors.textPrimary),
            maxLines = 3,
        )
    }
}

@Composable
private fun EmptyBody(plan: WidgetPlan) {
    val (title, hint) = when {
        !plan.inTeachingRange -> "不在教学周内" to "请打开应用检查学年学期与第一周日期"
        plan.showTomorrow -> "明天没有课程" to "点击小组件查看整周课表"
        plan.dayTotalCount == 0 -> "今天没有课程" to "点击小组件查看整周课表"
        else -> "今天的课程已全部结束" to "21:00 后将显示明天的课程"
    }
    Box(modifier = GlanceModifier.fillMaxSize().padding(top = 6.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = WidgetColors.textPrimary),
                maxLines = 1,
            )
            Spacer(GlanceModifier.height(2.dp))
            Text(
                text = hint,
                style = TextStyle(fontSize = 11.sp, color = WidgetColors.textSecondary),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CourseRow(course: Course, plan: WidgetPlan, compact: Boolean) {
    val color = courseColorAt(course.colorIndex)
    val accent = ColorProvider(day = Color(color.accent), night = Color(color.accent))
    val ongoing = !plan.showTomorrow && plan.isOngoing(course)
    val info = listOf(course.location, course.teacher).filter { it.isNotBlank() }.joinToString(" · ")
    val timeText = if (ongoing) "上课中" else PeriodTimes.startLabel(course.startPeriod)
    val endText = "至 " + PeriodTimes.endLabel(course.endPeriod)

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .width(3.dp)
                .height(if (compact) 26.dp else 30.dp)
                .background(accent)
                .cornerRadius(2.dp)
        ) {}
        Spacer(GlanceModifier.width(8.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = course.name,
                style = TextStyle(fontSize = if (compact) 12.sp else 13.sp, fontWeight = FontWeight.Bold, color = WidgetColors.textPrimary),
                maxLines = 1,
            )
            Text(
                text = info.ifEmpty { " " },
                style = TextStyle(fontSize = 11.sp, color = WidgetColors.textSecondary),
                maxLines = 1,
            )
        }
        Spacer(GlanceModifier.width(6.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = timeText,
                style = TextStyle(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (ongoing) WidgetColors.ongoing else WidgetColors.primary,
                ),
                maxLines = 1,
            )
            Text(
                text = endText,
                style = TextStyle(fontSize = 10.sp, color = WidgetColors.textSecondary),
                maxLines = 1,
            )
        }
    }
}
