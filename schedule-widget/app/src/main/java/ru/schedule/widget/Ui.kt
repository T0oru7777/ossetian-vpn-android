package ru.schedule.widget

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

/** Colors of the app screens: dark glass style, same as the default widget. */
object UiColors {
    val BG = 0xFF0F1320.toInt()
    val CARD = 0xFF1B2030.toInt()
    val TEXT = 0xFFFFFFFF.toInt()
    val MUTED = 0xFF9097B3.toInt()
    val ACCENT = 0xFF7CB4FF.toInt()
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun rounded(color: Int, radiusPx: Float): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = radiusPx
    }

fun SeekBar.onChange(f: (Int) -> Unit) {
    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) = f(progress)
        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
        override fun onStopTrackingTouch(seekBar: SeekBar?) {}
    })
}

fun Context.textView(content: String, size: Float, color: Int, bold: Boolean = false): TextView =
    TextView(this).apply {
        setText(content)
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(null, Typeface.BOLD)
    }

/** Rounded button. The caller sets its layout params. */
fun Context.actionButton(label: String, primary: Boolean, onClick: () -> Unit): TextView =
    textView(label, 15f, if (primary) UiColors.BG else UiColors.TEXT, true).apply {
        gravity = Gravity.CENTER
        setPadding(dp(14), dp(12), dp(14), dp(12))
        background = rounded(if (primary) UiColors.ACCENT else UiColors.CARD, dp(14).toFloat())
        setOnClickListener { onClick() }
    }

fun Context.editField(hintText: String): EditText =
    EditText(this).apply {
        setHint(hintText)
        setTextColor(UiColors.TEXT)
        setHintTextColor(UiColors.MUTED)
    }

fun fullWidthParams(topDp: Int, ctx: Context): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        .apply { topMargin = ctx.dp(topDp) }

/** Lesson colors are stored as hex strings. Fall back to gray on bad input. */
fun parseLessonColor(hex: String): Int =
    try { Color.parseColor(hex) } catch (e: IllegalArgumentException) { Color.GRAY }
