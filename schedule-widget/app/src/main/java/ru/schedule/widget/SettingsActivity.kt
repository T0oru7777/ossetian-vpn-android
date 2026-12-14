package ru.schedule.widget

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

/** Lets the user restyle the widget: colors, corner radius, mascot, progress bar, list size. */
class SettingsActivity : Activity() {

    private lateinit var accentEdit: EditText
    private lateinit var bgEdit: EditText
    private lateinit var textEdit: EditText
    private lateinit var radiusLabel: TextView
    private lateinit var radiusSeek: SeekBar
    private lateinit var upcomingLabel: TextView
    private lateinit var upcomingSeek: SeekBar
    private lateinit var mascotBox: CheckBox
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
        root.addView(hint("Цвета пишутся как #RRGGBB или #AARRGGBB. Прозрачность фона задаётся первыми двумя цифрами после #."))

        root.addView(hint("Цвет акцента"))
        accentEdit = editField("#7CB4FF").also { root.addView(it) }
        root.addView(hint("Цвет фона"))
        bgEdit = editField("#E61A2030").also { root.addView(it) }
        root.addView(hint("Цвет текста"))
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

        mascotBox = CheckBox(this).apply {
            text = "Показывать маскота"
            setTextColor(UiColors.TEXT)
        }
        root.addView(mascotBox)
        progressBox = CheckBox(this).apply {
            text = "Полоса прогресса урока"
            setTextColor(UiColors.TEXT)
        }
        root.addView(progressBox)

        root.addView(hint("Готовые темы"))
        root.addView(actionButton("Тёмная (как на макете)", false) { applyTheme(WidgetTheme.DARK) },
            fullWidthParams(0, this))
        root.addView(actionButton("Светлая", false) { applyTheme(WidgetTheme.LIGHT) },
            fullWidthParams(8, this))
        root.addView(actionButton("Фиолетовая", false) { applyTheme(WidgetTheme.PURPLE) },
            fullWidthParams(8, this))

        root.addView(actionButton("Сохранить", true) { save() }, fullWidthParams(18, this))

        setContentView(ScrollView(this).apply { addView(root) })
        applyTheme(ThemeStore.load(this))
    }

    private fun hint(text: String): TextView =
        textView(text, 13f, UiColors.MUTED).apply { setPadding(0, dp(12), 0, dp(4)) }

    private fun applyTheme(t: WidgetTheme) {
        accentEdit.setText(colorToHex(t.accent))
        bgEdit.setText(colorToHex(t.bg))
        textEdit.setText(colorToHex(t.text))
        radiusSeek.progress = t.radiusDp
        radiusLabel.text = "Скругление углов: ${t.radiusDp}"
        upcomingSeek.progress = t.upcomingCount
        upcomingLabel.text = "Ближайших уроков справа: ${t.upcomingCount}"
        mascotBox.isChecked = t.showMascot
        progressBox.isChecked = t.showProgress
    }

    private fun save() {
        val accent = parseHexColor(accentEdit.text.toString())
        val bg = parseHexColor(bgEdit.text.toString())
        val text = parseHexColor(textEdit.text.toString())
        if (accent == null || bg == null || text == null) {
            Toast.makeText(this, "Проверьте цвета, например #7CB4FF", Toast.LENGTH_LONG).show()
            return
        }
        ThemeStore.save(
            this,
            WidgetTheme(
                accent = accent,
                bg = bg,
                text = text,
                radiusDp = radiusSeek.progress,
                showMascot = mascotBox.isChecked,
                showProgress = progressBox.isChecked,
                upcomingCount = upcomingSeek.progress
            )
        )
        ScheduleWidget.refreshAll(this)
        Toast.makeText(this, "Сохранено. Виджет обновлён.", Toast.LENGTH_SHORT).show()
        finish()
    }
}
