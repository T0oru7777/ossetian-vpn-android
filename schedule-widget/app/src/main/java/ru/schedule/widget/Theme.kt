package ru.schedule.widget

import android.content.Context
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

object ThemeStore {
    private const val PREFS = "widget_theme"

    fun load(ctx: Context): WidgetTheme {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val d = WidgetTheme.DARK
        return WidgetTheme(
            accent = p.getInt("accent", d.accent),
            highlight = p.getInt("highlight", d.highlight),
            bg = p.getInt("bg", d.bg),
            text = p.getInt("text", d.text),
            radiusDp = p.getInt("radius", d.radiusDp),
            showProgress = p.getBoolean("progress", d.showProgress),
            upcomingCount = p.getInt("upcoming", d.upcomingCount)
        )
    }

    fun save(ctx: Context, t: WidgetTheme) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("accent", t.accent)
            .putInt("highlight", t.highlight)
            .putInt("bg", t.bg)
            .putInt("text", t.text)
            .putInt("radius", t.radiusDp)
            .putBoolean("progress", t.showProgress)
            .putInt("upcoming", t.upcomingCount)
            .apply()
    }
}

fun colorToHex(c: Int): String = String.format("#%08X", c)

/** Accepts #RRGGBB or #AARRGGBB. Returns null if the text is not a color. */
fun parseHexColor(s: String): Int? =
    try { Color.parseColor(s.trim()) } catch (e: IllegalArgumentException) { null }
