package ru.schedule.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Home-screen widget: shows the lesson in progress (or the next one) and a countdown.
 * The countdown uses a RemoteViews Chronometer, so the system ticks it without waking the app.
 * The widget is refreshed by an alarm at the next lesson start or end.
 */
class ScheduleWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        updateAll(ctx, mgr, ids)
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == ACTION_REFRESH) {
            refreshAll(ctx)
            return
        }
        super.onReceive(ctx, intent)
    }

    companion object {
        const val ACTION_REFRESH = "ru.schedule.widget.REFRESH"

        /** Called by the app after the timetable changes. */
        fun refreshAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, ScheduleWidget::class.java))
            if (ids.isNotEmpty()) updateAll(ctx, mgr, ids)
        }

        private fun updateAll(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
            if (ids.isEmpty()) return
            val now = System.currentTimeMillis()
            val lessons = Store.load(ctx)
            val occ = occurrences(lessons, now)
            val cur = currentLesson(occ, now)
            val nxt = nextLesson(occ, now)

            for (id in ids) {
                mgr.updateAppWidget(id, buildViews(ctx, now, cur, nxt))
            }
            scheduleNextRefresh(ctx, occ, now)
        }

        private fun buildViews(
            ctx: Context,
            now: Long,
            cur: Occurrence?,
            nxt: Occurrence?
        ): RemoteViews {
            val views = RemoteViews(ctx.packageName, R.layout.widget_schedule)

            // Tap the widget to open the app.
            val openApp = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openApp)

            when {
                cur != null -> {
                    views.setTextViewText(R.id.w_title, "Сейчас: ${cur.subject}")
                    views.setTextViewText(R.id.w_sub, subLine(cur, "до ${hm(cur.endMs)}", now))
                    showCountdown(views, now, cur.endMs)
                }
                nxt != null -> {
                    views.setTextViewText(R.id.w_title, "Следующий: ${nxt.subject}")
                    views.setTextViewText(
                        R.id.w_sub,
                        subLine(nxt, "${dayLabel(nxt.startMs, now)} в ${hm(nxt.startMs)}", now)
                    )
                    showCountdown(views, now, nxt.startMs)
                }
                else -> {
                    views.setTextViewText(R.id.w_title, "Уроков нет")
                    views.setTextViewText(R.id.w_sub, "В ближайшие 8 дней")
                    views.setViewVisibility(R.id.w_timer, View.GONE)
                }
            }
            return views
        }

        private fun subLine(o: Occurrence, timePart: String, now: Long): String {
            val room = if (o.room.isNotBlank()) " · каб. ${o.room}" else ""
            return "$timePart$room"
        }

        /** Chronometer base is in elapsedRealtime time, so convert the target wall-clock time. */
        private fun showCountdown(views: RemoteViews, now: Long, targetMs: Long) {
            views.setViewVisibility(R.id.w_timer, View.VISIBLE)
            views.setChronometerCountDown(R.id.w_timer, true)
            val base = SystemClock.elapsedRealtime() + (targetMs - now)
            views.setChronometer(R.id.w_timer, base, null, true)
        }

        private fun scheduleNextRefresh(ctx: Context, occ: List<Occurrence>, now: Long) {
            val boundaries = occ.flatMap { listOf(it.startMs, it.endMs) }.filter { it > now + 1000 }
            val at = boundaries.minOrNull() ?: (now + 60 * 60 * 1000L)

            val intent = Intent(ctx, ScheduleWidget::class.java).setAction(ACTION_REFRESH)
            val pi = PendingIntent.getBroadcast(
                ctx, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.setAndAllowWhileIdle(AlarmManager.RTC, at, pi)
        }

        private fun hm(ms: Long): String =
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))

        private fun dayLabel(ms: Long, now: Long): String {
            val target = Calendar.getInstance().apply { timeInMillis = ms }
            val today = Calendar.getInstance().apply { timeInMillis = now }
            val tomorrow = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
            return when {
                sameDay(target, today) -> "сегодня"
                sameDay(target, tomorrow) -> "завтра"
                else -> SimpleDateFormat("EEEE", Locale("ru")).format(Date(ms))
            }
        }

        private fun sameDay(a: Calendar, b: Calendar): Boolean =
            a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
                a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }
}
