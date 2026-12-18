package ru.schedule.widget

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

/** Restyle the widget with a color palette (no codes to type), presets, custom slots, sliders and a live preview. */
class SettingsActivity : Activity() {

    private val picked = mutableMapOf<String, Int>()
    private val swatches = mutableMapOf<String, View>()

    private var previewWidget: View? = null

    private lateinit var opacitySeek: SeekBar
    private lateinit var opacityLabel: TextView
    private lateinit var radiusLabel: TextView
    private lateinit var radiusSeek: SeekBar
    private lateinit var upcomingLabel: TextView
    private lateinit var upcomingSeek: SeekBar
    private lateinit var progressBox: CheckBox

    private val palette = listOf(
        0xFFFFFFFF, 0xFFE5E7EB, 0xFF9CA3AF, 0xFF4B5563, 0xFF141A26, 0xFF000000,
        0xFF7CB4FF, 0xFF2F5BEA, 0xFF0EA5E9, 0xFF67E8F9, 0xFF6EE7A0, 0xFF0E9F6E,
        0xFFFFD27A, 0xFFF59E0B, 0xFFFF7A7A, 0xFFEF4444, 0xFFE0A8FF, 0xFF7C3AED,
        0xFF2A1B4D, 0xFFF472B6
    ).map { it.toInt() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = dp(18)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(UiColors.BG)
        }

        root.addView(textView("Дизайн виджета", 24f, UiColors.TEXT, true))
        root.addView(hint("Предпросмотр: так виджет будет выглядеть на рабочем столе (примерно 4×2)"))
        root.addView(
            buildPreview(),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(180)).apply { topMargin = dp(6) }
        )
        root.addView(hint("Нажмите на цветной квадрат и выберите цвет из палитры."))

        colorRow(root, "accent", "Подписи и полоса прогресса")
        colorRow(root, "highlight", "Пилюли и отсчёт")
        colorRow(root, "bg", "Фон карточки")
        colorRow(root, "text", "Название урока и время")

        opacityLabel = hint("")
        root.addView(opacityLabel)
        opacitySeek = SeekBar(this).apply {
            max = 100
            onChange { p ->
                opacityLabel.text = "Прозрачность фона: $p%"
                val rgb = (picked["bg"] ?: 0) and 0x00FFFFFF
                picked["bg"] = rgb or (alphaOf(p) shl 24)
                paint("bg")
            }
        }
        root.addView(opacitySeek)

        radiusLabel = hint("")
        root.addView(radiusLabel)
        radiusSeek = SeekBar(this).apply {
            max = 40
            onChange { p ->
                radiusLabel.text = "Скругление углов: $p"
                updatePreview()
            }
        }
        root.addView(radiusSeek)

        upcomingLabel = hint("")
        root.addView(upcomingLabel)
        upcomingSeek = SeekBar(this).apply {
            max = 2
            onChange { p ->
                upcomingLabel.text = "Ближайших уроков справа: $p"
                updatePreview()
            }
        }
        root.addView(upcomingSeek)

        progressBox = CheckBox(this).apply {
            text = "Полоса прогресса урока"
            setTextColor(UiColors.TEXT)
            setOnCheckedChangeListener { _, _ -> updatePreview() }
        }
        root.addView(progressBox)

        root.addView(hint("Готовые темы"))
        val presets = listOf(
            "Тёмная" to WidgetTheme.DARK,
            "Чёрная" to WidgetTheme.BLACK,
            "Серая" to WidgetTheme.GREY,
            "Светлая" to WidgetTheme.LIGHT,
            "Фиолетовая" to WidgetTheme.PURPLE
        )
        presets.forEach { (name, theme) ->
            root.addView(actionButton(name, false) { applyTheme(theme) }, fullWidthParams(6, this))
        }

        root.addView(hint("Свои темы: сохраните текущие цвета в слот и загрузите его позже"))
        root.addView(slotRow("Сохранить в:") { i -> saveSlot(i) }, fullWidthParams(0, this))
        root.addView(slotRow("Загрузить:") { i -> loadSlot(i) }, fullWidthParams(6, this))

        root.addView(actionButton("Сохранить и применить к виджету", true) { save() }, fullWidthParams(18, this))

        setContentView(ScrollView(this).apply { addView(root) })
        applyTheme(ThemeStore.load(this))
    }

    private fun hint(text: String): TextView =
        textView(text, 13f, UiColors.MUTED).apply { setPadding(0, dp(12), 0, dp(4)) }

    private fun alphaOf(percent: Int): Int = percent * 255 / 100

    /** A row with a label and a color square. Tapping the square opens the palette. */
    private fun colorRow(root: LinearLayout, key: String, label: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
        }
        row.addView(textView(label, 15f, UiColors.TEXT), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val sw = View(this)
        swatches[key] = sw
        row.addView(sw, LinearLayout.LayoutParams(dp(44), dp(44)))
        row.setOnClickListener { showPalette(key) }
        root.addView(row)
    }

    private fun swatchDrawable(color: Int): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(10).toFloat()
        setStroke(dp(2), 0x66FFFFFF)
    }

    private fun paint(key: String) {
        val c = picked[key] ?: return
        swatches[key]?.background = swatchDrawable(c)
        updatePreview()
    }

    private fun showPalette(key: String) {
        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        var row: LinearLayout? = null
        palette.forEachIndexed { i, color ->
            if (i % 5 == 0) {
                row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                grid.addView(row)
            }
            // Keep the chosen transparency for the background; other roles use full opacity.
            val value = if (key == "bg") (color and 0x00FFFFFF) or (((picked["bg"] ?: 0) ushr 24) shl 24) else color
            row?.addView(
                View(this).apply {
                    background = swatchDrawable(value)
                    setOnClickListener {
                        picked[key] = value
                        paint(key)
                        dialog?.dismiss()
                    }
                },
                LinearLayout.LayoutParams(dp(48), dp(48)).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) }
            )
        }
        dialog = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Выберите цвет")
            .setView(grid)
            .setNegativeButton("Закрыть", null)
            .create()
        dialog?.show()
    }

    private var dialog: AlertDialog? = null

    /** Row with one button per slot: "Своя 1", "Своя 2", "Своя 3". */
    private fun slotRow(caption: String, onTap: (Int) -> Unit): LinearLayout {
        val row = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        row.addView(textView(caption, 13f, UiColors.MUTED))
        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (i in 1..ThemeStore.SLOTS) {
            buttons.addView(
                actionButton("Своя $i", false) { onTap(i) },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (i > 1) leftMargin = dp(6)
                }
            )
        }
        row.addView(buttons)
        return row
    }

    private fun applyTheme(t: WidgetTheme) {
        picked["accent"] = t.accent
        picked["highlight"] = t.highlight
        picked["bg"] = t.bg
        picked["text"] = t.text
        listOf("accent", "highlight", "bg", "text").forEach { paint(it) }

        val opacity = ((t.bg ushr 24) * 100) / 255
        opacitySeek.progress = opacity
        opacityLabel.text = "Прозрачность фона: $opacity%"

        radiusSeek.progress = t.radiusDp
        radiusLabel.text = "Скругление углов: ${t.radiusDp}"
        upcomingSeek.progress = t.upcomingCount
        upcomingLabel.text = "Ближайших уроков справа: ${t.upcomingCount}"
        progressBox.isChecked = t.showProgress
        updatePreview()
    }

    /** Builds the theme from the current choices. */
    private fun currentTheme(): WidgetTheme = WidgetTheme(
        accent = picked["accent"] ?: WidgetTheme.DARK.accent,
        highlight = picked["highlight"] ?: WidgetTheme.DARK.highlight,
        bg = picked["bg"] ?: WidgetTheme.DARK.bg,
        text = picked["text"] ?: WidgetTheme.DARK.text,
        radiusDp = radiusSeek.progress,
        showProgress = progressBox.isChecked,
        upcomingCount = upcomingSeek.progress
    )

    // ---------- Live preview ----------

    /** A "wallpaper" panel with the widget drawn on it, so the transparency of the card is visible. */
    private fun buildPreview(): View {
        val holder = FrameLayout(this).apply {
            background = rounded(0xFF2E4A7A.toInt(), dp(16).toFloat())
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        val widget = layoutInflater.inflate(R.layout.widget_schedule, holder, false)
        holder.addView(widget, FrameLayout.LayoutParams(dp(280), dp(150), Gravity.CENTER))
        previewWidget = widget
        return holder
    }

    /** Redraws the preview with the current choices, using sample lessons. */
    private fun updatePreview() {
        val w = previewWidget ?: return
        val t = currentTheme()

        w.findViewById<View>(R.id.w_bg).background = rounded(t.bg, dp(t.radiusDp).toFloat())

        val pill = rounded(fade(t.highlight, 0.2f), dp(10).toFloat())
        w.findViewById<TextView>(R.id.w_label).apply {
            text = "СЕЙЧАС · 3-Й"
            setTextColor(t.accent)
        }
        w.findViewById<TextView>(R.id.w_end).apply {
            text = "До конца 32:15"
            setTextColor(t.highlight)
            background = pill
        }
        w.findViewById<ImageView>(R.id.w_edit).apply {
            background = pill
            setColorFilter(t.highlight)
        }
        w.findViewById<TextView>(R.id.w_subject).apply {
            text = subjectWithEmoji("История")
            setTextColor(t.text)
        }
        w.findViewById<TextView>(R.id.w_time).apply {
            text = "09:15 – 09:50 · каб. 407"
            setTextColor(fade(t.text, 0.7f))
        }
        w.findViewById<ImageView>(R.id.w_progress).apply {
            visibility = if (t.showProgress) View.VISIBLE else View.GONE
            setImageBitmap(progressPreview(t.accent, fade(t.text, 0.15f)))
        }

        w.findViewById<View>(R.id.w_up_box).visibility =
            if (t.upcomingCount > 0) View.VISIBLE else View.GONE
        val cardBg = rounded(fade(t.text, 0.08f), dp(10).toFloat())
        fun upcomingRow(card: Int, timeId: Int, subjId: Int, time: String, name: String, shown: Boolean) {
            w.findViewById<View>(card).apply {
                visibility = if (shown) View.VISIBLE else View.GONE
                background = cardBg
            }
            w.findViewById<TextView>(timeId).apply {
                text = time
                setTextColor(fade(t.text, 0.6f))
            }
            w.findViewById<TextView>(subjId).apply {
                text = subjectWithEmoji(name)
                setTextColor(t.text)
            }
        }
        upcomingRow(R.id.w_up1, R.id.w_up1_time, R.id.w_up1_subj, "10:00 – 10:45", "Физкультура", t.upcomingCount >= 1)
        upcomingRow(R.id.w_up2, R.id.w_up2_time, R.id.w_up2_subj, "10:55 – 11:40", "Английский язык", t.upcomingCount >= 2)
    }

    /** Progress strip with 60% filled, like a lesson halfway through. */
    private fun progressPreview(fill: Int, track: Int): Bitmap {
        val bmp = Bitmap.createBitmap(300, 12, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = track
        c.drawRoundRect(RectF(0f, 0f, 300f, 12f), 6f, 6f, p)
        p.color = fill
        c.drawRoundRect(RectF(0f, 0f, 180f, 12f), 6f, 6f, p)
        return bmp
    }

    /** Same color with a different opacity. */
    private fun fade(color: Int, alpha: Float): Int =
        (color and 0x00FFFFFF) or ((alpha * 255).toInt() shl 24)

    // ---------- Saving ----------

    private fun saveSlot(i: Int) {
        ThemeStore.saveSlot(this, i, currentTheme())
        Toast.makeText(this, "Сохранено в «Своя $i»", Toast.LENGTH_SHORT).show()
    }

    private fun loadSlot(i: Int) {
        val t = ThemeStore.loadSlot(this, i)
        if (t == null) {
            Toast.makeText(this, "«Своя $i» пока пуста", Toast.LENGTH_SHORT).show()
        } else {
            applyTheme(t)
        }
    }

    private fun save() {
        ThemeStore.save(this, currentTheme())
        ScheduleWidget.refreshAll(this)
        Toast.makeText(this, "Сохранено. Виджет обновлён.", Toast.LENGTH_SHORT).show()
        finish()
    }
}
