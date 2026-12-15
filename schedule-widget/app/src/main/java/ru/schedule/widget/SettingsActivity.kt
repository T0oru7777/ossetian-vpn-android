package ru.schedule.widget

import android.app.Activity
import android.os.Bundle
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

/** Restyle the widget: colors, presets, three custom slots, corner radius, list size, progress bar. */
class SettingsActivity : Activity() {

    private lateinit var accentEdit: EditText
    private lateinit var highlightEdit: EditText
    private lateinit var bgEdit: EditText
    private lateinit var textEdit: EditText
    private lateinit var radiusLabel: TextView
    private lateinit var radiusSeek: SeekBar
    private lateinit var upcomingLabel: TextView
    private lateinit var upcomingSeek: SeekBar
    private lateinit var progressBox: CheckBox

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = dp(18)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(UiColors.BG)
        }

        root.addView(textView("Дизайн виджета", 24f, UiColors.TEXT, true))
        root.addView(hint("Цвета пишутся как #RRGGBB или #AARRGGBB. У фона первые две цифры после # задают прозрачность."))

        root.addView(hint("Цвет подписей и полосы прогресса"))
        accentEdit = editField("#7CB4FF").also { root.addView(it) }
        root.addView(hint("Цвет пилюль и обратного отсчёта"))
        highlightEdit = editField("#6EE7A0").also { root.addView(it) }
        root.addView(hint("Цвет фона карточки"))
        bgEdit = editField("#E6141A26").also { root.addView(it) }
        root.addView(hint("Цвет названия урока и времени"))
        textEdit = editField("#FFFFFFFF").also { root.addView(it) }

        radiusLabel = hint("")
        root.addView(radiusLabel)
        radiusSeek = SeekBar(this).apply {
            max = 40
            onChange { p -> radiusLabel.text = "Скругление углов: $p" }
        }
        root.addView(radiusSeek)

        upcomingLabel = hint("")
        root.addView(upcomingLabel)
        upcomingSeek = SeekBar(this).apply {
            max = 2
            onChange { p -> upcomingLabel.text = "Ближайших уроков справа: $p" }
        }
        root.addView(upcomingSeek)

        progressBox = CheckBox(this).apply {
            text = "Полоса прогресса урока"
            setTextColor(UiColors.TEXT)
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
        accentEdit.setText(colorToHex(t.accent))
        highlightEdit.setText(colorToHex(t.highlight))
        bgEdit.setText(colorToHex(t.bg))
        textEdit.setText(colorToHex(t.text))
        radiusSeek.progress = t.radiusDp
        radiusLabel.text = "Скругление углов: ${t.radiusDp}"
        upcomingSeek.progress = t.upcomingCount
        upcomingLabel.text = "Ближайших уроков справа: ${t.upcomingCount}"
        progressBox.isChecked = t.showProgress
    }

    /** Reads the form, or shows an error and returns null. */
    private fun readForm(): WidgetTheme? {
        val accent = parseHexColor(accentEdit.text.toString())
        val highlight = parseHexColor(highlightEdit.text.toString())
        val bg = parseHexColor(bgEdit.text.toString())
        val text = parseHexColor(textEdit.text.toString())
        if (accent == null || highlight == null || bg == null || text == null) {
            Toast.makeText(this, "Проверьте цвета, например #7CB4FF", Toast.LENGTH_LONG).show()
            return null
        }
        return WidgetTheme(
            accent = accent,
            highlight = highlight,
            bg = bg,
            text = text,
            radiusDp = radiusSeek.progress,
            showProgress = progressBox.isChecked,
            upcomingCount = upcomingSeek.progress
        )
    }

    private fun saveSlot(i: Int) {
        val t = readForm() ?: return
        ThemeStore.saveSlot(this, i, t)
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
        val t = readForm() ?: return
        ThemeStore.save(this, t)
        ScheduleWidget.refreshAll(this)
        Toast.makeText(this, "Сохранено. Виджет обновлён.", Toast.LENGTH_SHORT).show()
        finish()
    }
}
