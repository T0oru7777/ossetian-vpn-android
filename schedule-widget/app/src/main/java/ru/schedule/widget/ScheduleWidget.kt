package ru.schedule.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Home-screen widget. Shows the lesson in progress (or the next one), a countdown,
 * an optional progress bar and up to two upcoming lessons. Appearance comes from WidgetTheme.
 * The countdown is a RemoteViews Chronometer, so the system ticks it. The app refreshes the
 * widget at each lesson boundary, and every minute during a lesson to move the progress bar.
 */
class ScheduleWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        updateAll(ctx, mgr, ids)
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        // Refresh on our own alarm and whenever the user unlocks the phone, so a missed alarm is corrected quickly.
        if (intent.action == ACTION_REFRESH || intent.action == Intent.ACTION_USER_PRESENT) {
            refreshAll(ctx)
            return
        }
        super.onReceive(ctx, intent)
    }

    companion object {
        const val ACTION_REFRESH = "ru.schedule.widget.REFRESH"
        private const val MINUTE_MS = 60_000L

        // Fixed bitmap sizes keep each RemoteViews update small.
        // Kept small: RemoteViews sends bitmaps through a binder call with a ~1 MB limit.
        private const val CARD_W = 240
        private const val CARD_H = 130
        private const val BAR_W = 300
        private const val BAR_H = 12

        /** Called by the app after the timetable or the theme changes. */
        fun refreshAll(ctx: Context) {
            // A widget problem must never stop the app from opening, so every error is logged and swallowed.
            try {
                val mgr = AppWidgetManager.getInstance(ctx)
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, ScheduleWidget::class.java))
                if (ids.isNotEmpty()) updateAll(ctx, mgr, ids)
            } catch (e: Exception) {
                Log.e("ScheduleWidget", "widget refresh failed", e)
            }
        }

        private fun updateAll(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
            if (ids.isEmpty()) return
            val now = System.currentTimeMillis()
            val lessons = Store.load(ctx)
            val theme = ThemeStore.load(ctx)
            val occ = occurrences(lessons, now)
            val cur = currentLesson(occ, now)
            val nxt = nextLesson(occ, now)

            for (id in ids) {
                try {
                    mgr.updateAppWidget(id, buildViews(ctx, theme, now, occ, cur, nxt))
                } catch (e: Exception) {
                    Log.e("ScheduleWidget", "updateAppWidget failed for $id", e)
                }
            }
            try {
                scheduleNextRefresh(ctx, occ, now, inLesson = cur != null)
            } catch (e: Exception) {
                Log.e("ScheduleWidget", "scheduling failed", e)
            }
        }

        private fun buildViews(
            ctx: Context,
            t: WidgetTheme,
            now: Long,
            occ: List<Occurrence>,
            cur: Occurrence?,
            nxt: Occurrence?
        ): RemoteViews {
            val v = RemoteViews(ctx.packageName, R.layout.widget_schedule)

            // Tapping the card or the pencil opens the app.
            val openApp = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.w_root, openApp)
            v.setOnClickPendingIntent(R.id.w_edit, openApp)
            // Every part of the card opens the app, so a tap anywhere works.
            for (id in listOf(
                R.id.w_bg, R.id.w_label, R.id.w_end, R.id.w_subject, R.id.w_time, R.id.w_progress,
                R.id.w_up_box, R.id.w_up1, R.id.w_up2, R.id.w_up1_time, R.id.w_up1_subj,
                R.id.w_up2_time, R.id.w_up2_subj
            )) {
                v.setOnClickPendingIntent(id, openApp)
            }
            v.setInt(R.id.w_edit, "setColorFilter", t.text)

            v.setImageViewBitmap(R.id.w_bg, cardBitmap(t))
            v.setImageViewBitmap(R.id.w_progress, progressBitmap(0f, t.accent))
            v.setTextColor(R.id.w_label, t.accent)
            v.setTextColor(R.id.w_end, t.highlight)
            v.setTextColor(R.id.w_subject, t.text)
            v.setTextColor(R.id.w_time, fade(t.text, 0xD9))

            val focus = cur ?: nxt
            if (focus == null) {
                v.setTextViewText(R.id.w_label, "УРОКОВ НЕТ")
                v.setTextViewText(R.id.w_subject, "Свободно")
                for (id in listOf(R.id.w_time, R.id.w_end, R.id.w_progress)) {
                    v.setViewVisibility(id, View.GONE)
                }
            } else {
                val inLesson = cur != null
                val labelBase = if (inLesson) "СЕЙЧАС" else "СЛЕДУЮЩИЙ"
                v.setTextViewText(R.id.w_label, "$labelBase · ${focus.number}-Й")
                v.setTextViewText(R.id.w_subject, subjectWithEmoji(focus.subject))
                val roomPart = if (focus.room.isNotBlank()) " · каб. ${focus.room}" else ""
                v.setTextViewText(R.id.w_time, "${hm(focus.startMs)} – ${hm(focus.endMs)}$roomPart")
                v.setViewVisibility(R.id.w_time, View.VISIBLE)

                if (inLesson) {
                    showCountdown(v, now, focus.endMs, "До конца %s")
                } else {
                    showCountdown(v, now, focus.startMs, "До начала %s")
                }

                if (t.showProgress) {
                    // Fill shows how much of the lesson has passed; empty before the lesson starts.
                    val total = (focus.endMs - focus.startMs).toFloat().coerceAtLeast(1f)
                    val pct = if (inLesson) (now - focus.startMs) / total else 0f
                    v.setImageViewBitmap(R.id.w_progress, progressBitmap(pct, t.accent))
                    v.setViewVisibility(R.id.w_progress, View.VISIBLE)
                } else {
                    v.setViewVisibility(R.id.w_progress, View.GONE)
                }
            }

            // Upcoming lessons on the right, after the focused lesson.
            val anchorEnd = (cur ?: nxt)?.endMs ?: now
            val rest = occ.filter { it.startMs >= anchorEnd }
            val count = t.upcomingCount.coerceIn(0, 2)
            v.setViewVisibility(R.id.w_up_box, if (count > 0 && rest.isNotEmpty()) View.VISIBLE else View.GONE)

            val slots = listOf(
                Triple(R.id.w_up1, R.id.w_up1_time, R.id.w_up1_subj),
                Triple(R.id.w_up2, R.id.w_up2_time, R.id.w_up2_subj)
            )
            slots.forEachIndexed { i, (box, timeId, subjId) ->
                if (i < count && i < rest.size) {
                    val o = rest[i]
                    val roomPart = if (o.room.isNotBlank()) " · каб. ${o.room}" else ""
                    v.setViewVisibility(box, View.VISIBLE)
                    v.setTextColor(timeId, fade(t.text, 0xB3))
                    v.setTextColor(subjId, t.text)
                    v.setTextViewText(timeId, "${hm(o.startMs)}–${hm(o.endMs)}$roomPart")
                    v.setTextViewText(subjId, subjectWithEmoji(o.subject))
                } else {
                    v.setViewVisibility(box, View.GONE)
                }
            }
            return v
        }

        /** Chronometer base is in elapsedRealtime time, so convert the target wall-clock time. */
        private fun showCountdown(v: RemoteViews, now: Long, targetMs: Long, format: String) {
            v.setViewVisibility(R.id.w_end, View.VISIBLE)
            v.setChronometerCountDown(R.id.w_end, true)
            val base = SystemClock.elapsedRealtime() + (targetMs - now)
            v.setChronometer(R.id.w_end, base, format, true)
        }

        private fun cardBitmap(t: WidgetTheme): Bitmap {
            val bmp = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            // Bitmap is about 0.7 px per dp of the widget's width.
            val r = t.radiusDp * 0.7f
            val rect = RectF(1f, 1f, CARD_W - 1f, CARD_H - 1f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = t.bg }
            c.drawRoundRect(rect, r, r, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1f
            paint.color = 0x33FFFFFF
            c.drawRoundRect(rect, r, r, paint)
            return bmp
        }

        private fun progressBitmap(pct: Float, accent: Int): Bitmap {
            val bmp = Bitmap.createBitmap(BAR_W, BAR_H, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val r = BAR_H / 2f
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = 0x33808080
            c.drawRoundRect(RectF(0f, 0f, BAR_W.toFloat(), BAR_H.toFloat()), r, r, paint)
            paint.color = accent
            val fillW = BAR_W * pct.coerceIn(0f, 1f)
            if (fillW > 0f) c.drawRoundRect(RectF(0f, 0f, fillW, BAR_H.toFloat()), r, r, paint)
            return bmp
        }

        private fun scheduleNextRefresh(ctx: Context, occ: List<Occurrence>, now: Long, inLesson: Boolean) {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            fun refreshIntent(code: Int) = PendingIntent.getBroadcast(
                ctx, code, Intent(ctx, ScheduleWidget::class.java).setAction(ACTION_REFRESH), flags
            )

            // Lesson start or end. An alarm-clock alarm is not delayed by battery saving or doze.
            val boundaries = occ.flatMap { listOf(it.startMs, it.endMs) }.filter { it > now + 1000 }
            val at = boundaries.minOrNull() ?: (now + 60 * 60 * 1000L)
            val showIntent = PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java), flags)
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, showIntent), refreshIntent(0))

            // During a lesson, a minute tick keeps the progress bar moving. It is not critical, so it may be late.
            if (inLesson) {
                am.setAndAllowWhileIdle(AlarmManager.RTC, now + MINUTE_MS, refreshIntent(1))
            }
        }

        private fun hm(ms: Long): String =
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))

        /** Same color with a new alpha (0..255). */
        private fun fade(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)
    }
}
