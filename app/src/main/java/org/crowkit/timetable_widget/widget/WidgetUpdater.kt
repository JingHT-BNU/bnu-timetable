package org.crowkit.timetable_widget.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.crowkit.timetable_widget.data.ScheduleLogic
import org.crowkit.timetable_widget.data.TimetableRepository
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** 小组件 Receiver：Glance 负责渲染，这里额外确保周期性刷新与下一次边界闹钟已安排。 */
class TimetableWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TimetableGlanceWidget()

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        val app = context.applicationContext
        WidgetUpdateScheduler.ensurePeriodicWork(app)
        WidgetUpdateScheduler.scheduleNext(app)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val app = context.applicationContext
        WidgetUpdateScheduler.ensurePeriodicWork(app)
        TimetableWidgetUpdater.notifyDataChanged(app)
    }
}

/** 小组件上的“刷新”按钮：零参构造，方便 R8 保留后由 Glance 反射实例化。 */
class WidgetRefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        TimetableWidgetUpdater.refreshAll(context)
    }
}

/** 周期性兜底刷新：由 WorkManager 调度，每 30 分钟一次（与 appwidget-provider 的 updatePeriodMillis 配合）。 */
class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        TimetableWidgetUpdater.refreshAll(applicationContext)
        return Result.success()
    }
}

/** 刷新所有已放置的课表小组件，并重新安排下一次边界刷新。 */
object TimetableWidgetUpdater {
    private const val TAG = "TimetableWidget"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** 数据变更后调用：立即安排下一次边界闹钟，并异步把最新快照推送给所有小组件。 */
    fun notifyDataChanged(context: Context) {
        val app = context.applicationContext
        WidgetUpdateScheduler.scheduleNext(app)
        WidgetUpdateScheduler.ensurePeriodicWork(app)
        scope.launch { refreshAll(app) }
    }

    /**
     * 把仓库最新快照写入每个小组件的 Glance 状态并触发更新。
     * 写入状态是必须的：Glance 会话活跃期间（约 45 秒）再次 update 不会重新执行 provideGlance，
     * 只有状态变化才能让 provideContent 重新组合并显示最新课表。
     */
    suspend fun refreshAll(context: Context) {
        val app = context.applicationContext
        val snapshot = TimetableRepository.get(app).snapshotJson()
        val widget = TimetableGlanceWidget()
        val ids = try {
            GlanceAppWidgetManager(app).getGlanceIds(TimetableGlanceWidget::class.java)
        } catch (e: Exception) {
            Log.w(TAG, "获取小组件列表失败", e)
            emptyList()
        }
        for (glanceId in ids) {
            try {
                updateAppWidgetState(app, glanceId) { prefs ->
                    prefs[TimetableGlanceWidget.KEY_SNAPSHOT] = snapshot
                    prefs[TimetableGlanceWidget.KEY_REVISION] = (prefs[TimetableGlanceWidget.KEY_REVISION] ?: 0) + 1
                }
                widget.update(app, glanceId)
            } catch (e: Exception) {
                Log.w(TAG, "刷新小组件失败", e)
            }
        }
        WidgetUpdateScheduler.scheduleNext(app)
    }
}

/**
 * 小组件刷新调度：
 * - 一次性边界闹钟：在下一次内容变化的时刻（下一节课开始/结束、21:00 切换为明日课表、零点跨天）触发刷新
 * - WorkManager 周期任务（30 分钟，KEEP）：兜底校准时间与异常情况
 * - appwidget-provider 的 updatePeriodMillis（30 分钟）：系统兜底
 */
object WidgetUpdateScheduler {
    const val ACTION_REFRESH = "org.crowkit.timetable_widget.action.REFRESH_WIDGET"
    const val WORK_NAME = "timetable_widget_periodic_refresh"
    private const val ALARM_REQUEST_CODE = 4217

    fun ensurePeriodicWork(context: Context) {
        try {
            val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(30, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        } catch (e: Exception) {
            Log.w("TimetableWidget", "安排周期刷新失败", e)
        }
    }

    fun scheduleNext(context: Context) {
        val app = context.applicationContext
        val data = TimetableRepository.get(app).current
        val now = LocalDateTime.now()
        val next = ScheduleLogic.nextBoundary(now, data.semester, data.courses)
        val triggerAt = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            app,
            ALARM_REQUEST_CODE,
            Intent(app, WidgetAlarmReceiver::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            // 只在下一次内容真正变化的时刻唤醒一次，不是周期性轮询
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        } catch (e: SecurityException) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }
}

/** 边界闹钟触发：刷新全部小组件并自动安排下一次边界。 */
class WidgetAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.Default).launch {
            try {
                TimetableWidgetUpdater.refreshAll(app)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/** 开机、时间/时区变化、应用更新后恢复小组件刷新调度。 */
class WidgetMaintenanceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // 只响应系统受保护的广播，忽略其他来源伪造的 Intent
        val action = intent.action ?: return
        if (action !in HANDLED_ACTIONS) return
        val app = context.applicationContext
        WidgetUpdateScheduler.ensurePeriodicWork(app)
        TimetableWidgetUpdater.notifyDataChanged(app)
    }

    companion object {
        private val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}
