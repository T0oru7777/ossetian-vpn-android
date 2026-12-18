package ru.schedule.widget

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/** One lesson on a weekly timetable. day: 1 = Monday ... 7 = Sunday. */
data class Lesson(
    val id: String,
    val day: Int,
    val subject: String,
    val start: String, // "HH:mm"
    val end: String,   // "HH:mm"
    val room: String,
    val color: String  // "#RRGGBB"
)

/** A concrete lesson on a real date, with epoch-millisecond bounds. */
data class Occurrence(
    val subject: String,
    val room: String,
    val startMs: Long,
    val endMs: Long,
    val number: Int // lesson number within its day, starting at 1
)

object Store {
    private const val PREFS = "schedule"
    private const val KEY = "lessons"

    fun load(ctx: Context): MutableList<Lesson> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        if (raw == null) {
            val initial = preset()
            save(ctx, initial)
            return initial.toMutableList()
        }
        return try {
            val arr = JSONArray(raw)
            MutableList(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                Lesson(
                    id = o.getString("id"),
                    day = o.getInt("day"),
                    subject = o.getString("subject"),
                    start = o.getString("start"),
                    end = o.getString("end"),
                    room = o.optString("room", ""),
                    color = o.optString("color", "#4f46e5")
                )
            }
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    fun save(ctx: Context, lessons: List<Lesson>) {
        val arr = JSONArray()
        for (l in lessons) {
            arr.put(
                JSONObject()
                    .put("id", l.id)
                    .put("day", l.day)
                    .put("subject", l.subject)
                    .put("start", l.start)
                    .put("end", l.end)
                    .put("room", l.room)
                    .put("color", l.color)
            )
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).apply()
    }
}

/** Parses "HH:mm" into minutes since midnight. */
fun toMinutes(hm: String): Int {
    val p = hm.split(":")
    return p[0].toInt() * 60 + p[1].toInt()
}

/** Calendar day of week mapped to 1 = Monday ... 7 = Sunday. */
private fun isoDay(cal: Calendar): Int = ((cal.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1

private fun atTime(base: Calendar, hm: String): Long {
    val c = base.clone() as Calendar
    val m = toMinutes(hm)
    c.set(Calendar.HOUR_OF_DAY, m / 60)
    c.set(Calendar.MINUTE, m % 60)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

/** All lesson occurrences for the next [days] days, sorted by start time. */
fun occurrences(lessons: List<Lesson>, nowMs: Long, days: Int = 8): List<Occurrence> {
    val out = mutableListOf<Occurrence>()
    for (i in 0 until days) {
        val day = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, i)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dow = isoDay(day)
        val todays = lessons.filter { it.day == dow }.sortedBy { toMinutes(it.start) }
        todays.forEachIndexed { idx, l ->
            out.add(Occurrence(l.subject, l.room, atTime(day, l.start), atTime(day, l.end), idx + 1))
        }
    }
    return out.sortedBy { it.startMs }
}

fun currentLesson(occ: List<Occurrence>, nowMs: Long): Occurrence? =
    occ.firstOrNull { it.startMs <= nowMs && nowMs < it.endMs }

fun nextLesson(occ: List<Occurrence>, nowMs: Long): Occurrence? =
    occ.firstOrNull { it.startMs > nowMs }

/** Timetable for class 9г, as read from the printed schedule. Subgroups are separate lessons. */
/** Class 9g timetable with 45-minute lessons. */
fun preset(): List<Lesson> = presetWithSlots(
    listOf(
        "08:30" to "09:15", "09:25" to "10:10", "10:25" to "11:10", "11:25" to "12:10",
        "12:25" to "13:10", "13:20" to "14:05", "14:15" to "15:00"
    )
)

/** Same class 9g timetable with 40-minute lessons (10-minute breaks, 15 after the second lesson). */
fun preset40(): List<Lesson> = presetWithSlots(
    listOf(
        "08:30" to "09:10", "09:20" to "10:00", "10:15" to "10:55", "11:05" to "11:45",
        "11:55" to "12:35", "12:45" to "13:25", "13:35" to "14:15"
    )
)

/** Same class 9g timetable with 35-minute lessons (10-minute breaks, 15 after the second lesson). */
fun preset35(): List<Lesson> = presetWithSlots(
    listOf(
        "08:30" to "09:05", "09:15" to "09:50", "10:05" to "10:40", "10:50" to "11:25",
        "11:35" to "12:10", "12:20" to "12:55", "13:05" to "13:40"
    )
)

private fun presetWithSlots(slots: List<Pair<String, String>>): List<Lesson> {
    var n = 0
    fun l(day: Int, slot: Int, subject: String, room: String, color: String): Lesson {
        val (s, e) = slots[slot - 1]
        return Lesson("p${++n}", day, subject, s, e, room, color)
    }
    return listOf(
        l(1, 1, "РОВ", "23", "#94a3b8"),
        l(1, 2, "Алгебра", "109", "#4f46e5"),
        l(1, 3, "Биология", "302", "#65a30d"),
        l(1, 4, "Русский язык", "404", "#16a34a"),
        l(1, 5, "Обществознание", "407", "#ea580c"),
        l(1, 6, "География", "303", "#059669"),
        l(1, 7, "Труд", "301", "#78716c"),

        l(2, 1, "Физкультура", "", "#dc2626"),
        l(2, 2, "Геометрия", "109", "#4338ca"),
        l(2, 3, "Физика", "14", "#0891b2"),
        l(2, 4, "Осетинский язык · гр. 1", "23", "#be123c"),
        l(2, 5, "Химия", "304", "#ca8a04"),
        l(2, 6, "Русский язык", "404", "#16a34a"),

        l(3, 1, "Информатика · гр. 1", "308", "#0ea5e9"),
        l(3, 1, "Информатика · гр. 2", "16", "#0ea5e9"),
        l(3, 2, "Осетинский язык · гр. 1", "23", "#be123c"),
        l(3, 3, "Английский · гр. 1", "15", "#db2777"),
        l(3, 3, "Английский · гр. 2", "13", "#db2777"),
        l(3, 4, "Алгебра", "109", "#4f46e5"),
        l(3, 5, "Русский язык", "404", "#16a34a"),
        l(3, 6, "Литература", "404", "#7c3aed"),

        l(4, 1, "Литература", "404", "#7c3aed"),
        l(4, 2, "Физика", "", "#0891b2"),
        l(4, 3, "Биология", "302", "#65a30d"),
        l(4, 4, "ОБЗР", "", "#64748b"),
        l(4, 5, "Английский · гр. 1", "15", "#db2777"),
        l(4, 5, "Английский · гр. 2", "13", "#db2777"),
        l(4, 6, "Алгебра", "109", "#4f46e5"),

        l(5, 1, "Химия", "304", "#ca8a04"),
        l(5, 2, "История", "407", "#b45309"),
        l(5, 3, "Физика", "14", "#0891b2"),
        l(5, 4, "Русский язык", "404", "#16a34a"),
        l(5, 5, "Английский · гр. 1", "15", "#db2777"),
        l(5, 5, "Английский · гр. 2", "13", "#db2777"),
        l(5, 6, "Геометрия", "109", "#4338ca"),

        l(6, 1, "Осетинский язык · гр. 1", "23", "#be123c"),
        l(6, 2, "ВиС", "109", "#6366f1"),
        l(6, 3, "Физкультура", "", "#dc2626"),
        l(6, 4, "Литература", "404", "#7c3aed"),
        l(6, 5, "География", "303", "#059669"),
        l(6, 6, "История", "407", "#b45309")
    )
}

/** Adds an emoji in front of the subject name for display. The stored name stays the same. */
fun subjectWithEmoji(name: String): String {
    val n = name.lowercase()
    val map = listOf(
        "физкульт" to "🏃", "физ-ра" to "🏃", "физик" to "⚡",
        "алгебр" to "➗", "геометр" to "📐", "рус" to "📝", "литер" to "📚",
        "англ" to "🇬🇧", "осет" to "🗣️", "информ" to "💻", "истор" to "🏛️",
        "географ" to "🌍", "обществ" to "🤝", "хими" to "🧪", "биолог" to "🧬",
        "труд" to "🛠️", "обзр" to "🛡️", "вис" to "🧩"
    )
    val emoji = map.firstOrNull { n.contains(it.first) }?.second ?: "📘"
    return "$emoji $name"
}
