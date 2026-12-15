package ru.schedule.widget

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color

/** Widget appearance. Colors are ARGB ints; bg may be semi-transparent. */
data class WidgetTheme(
    val accent: Int,     // labels and progress bar
    val highlight: Int,  // time pills and countdown
    val bg: Int,         // card background
    val text: Int,       // lesson name and text
    val radiusDp: Int,
    val showProgress: Boolean,
    val upcomingCount: Int // 0..2 lessons listed on the right
) {
    companion object {
        val DARK = WidgetTheme(
            accent = 0xFF7CB4FF.toInt(),
            highlight = 0xFF6EE7A0.toInt(),
            bg = 0xE6141A26.toInt(),
            text = 0xFFFFFFFF.toInt(),
            radiusDp = 26,
            showProgress = true,
            upcomingCount = 2
        )
        val BLACK = WidgetTheme(
            accent = 0xFFE5E7EB.toInt(),
            highlight = 0xFFFFFFFF.toInt(),
            bg = 0xF2000000.toInt(),
            text = 0xFFFFFFFF.toInt(),
            radiusDp = 26,
            showProgress = true,
            upcomingCount = 2
        )
        val GREY = WidgetTheme(
            accent = 0xFFCBD5E1.toInt(),
            highlight = 0xFFE2E8F0.toInt(),
            bg = 0xE6374151.toInt(),
            text = 0xFFF8FAFC.toInt(),
            radiusDp = 26,
            showProgress = true,
            upcomingCount = 2
        )
        val LIGHT = WidgetTheme(
            accent = 0xFF2F5BEA.toInt(),
            highlight = 0xFF0E9F6E.toInt(),
            bg = 0xF2FFFFFF.toInt(),
            text = 0xFF1D2033.toInt(),
            radiusDp = 26,
            showProgress = true,
            upcomingCount = 2
        )
        val PURPLE = WidgetTheme(
            accent = 0xFFE0A8FF.toInt(),
            highlight = 0xFFFFD27A.toInt(),
            bg = 0xE62A1B4D.toInt(),
            text = 0xFFFFFFFF.toInt(),
            radiusDp = 32,
            showProgress = true,
            upcomingCount = 1
        )
    }
}

/** Current theme plus three user-defined slots ("Своя 1..3"). */
object ThemeStore {
    private const val PREFS = "widget_theme"
    const val SLOTS = 3

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(ctx: Context): WidgetTheme = read(prefs(ctx), "", WidgetTheme.DARK)

    fun save(ctx: Context, t: WidgetTheme) {
        write(prefs(ctx).edit(), "", t).apply()
    }

    fun saveSlot(ctx: Context, slot: Int, t: WidgetTheme) {
        write(prefs(ctx).edit(), "s${slot}_", t)
            .putBoolean("s${slot}_set", true)
            .apply()
    }

    /** Returns null if the slot was never saved. */
    fun loadSlot(ctx: Context, slot: Int): WidgetTheme? {
        val p = prefs(ctx)
        if (!p.getBoolean("s${slot}_set", false)) return null
        return read(p, "s${slot}_", WidgetTheme.DARK)
    }

    private fun read(p: SharedPreferences, pre: String, d: WidgetTheme): WidgetTheme =
        WidgetTheme(
            accent = p.getInt(pre + "accent", d.accent),
            highlight = p.getInt(pre + "highlight", d.highlight),
            bg = p.getInt(pre + "bg", d.bg),
            text = p.getInt(pre + "text", d.text),
            radiusDp = p.getInt(pre + "radius", d.radiusDp),
            showProgress = p.getBoolean(pre + "progress", d.showProgress),
            upcomingCount = p.getInt(pre + "upcoming", d.upcomingCount)
        )

    private fun write(e: SharedPreferences.Editor, pre: String, t: WidgetTheme): SharedPreferences.Editor =
        e.putInt(pre + "accent", t.accent)
            .putInt(pre + "highlight", t.highlight)
            .putInt(pre + "bg", t.bg)
            .putInt(pre + "text", t.text)
            .putInt(pre + "radius", t.radiusDp)
            .putBoolean(pre + "progress", t.showProgress)
            .putInt(pre + "upcoming", t.upcomingCount)
}

fun colorToHex(c: Int): String = String.format("#%08X", c)

/** Accepts #RRGGBB or #AARRGGBB. Returns null if the text is not a color. */
fun parseHexColor(s: String): Int? =
    try { Color.parseColor(s.trim()) } catch (e: IllegalArgumentException) { null }
