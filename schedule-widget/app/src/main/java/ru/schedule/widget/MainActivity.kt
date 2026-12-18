package ru.schedule.widget

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var lessons: MutableList<Lesson>
    private lateinit var listBox: LinearLayout

    private val dayNames = listOf(
        "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье"
    )
    private val shortDays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    private val palette = listOf("#7CB4FF", "#16a34a", "#ea580c", "#0891b2", "#db2777", "#7c3aed", "#ca8a04")

    override fun onResume() {
        super.onResume()
        // Opening the app also corrects a widget that fell behind.
        ScheduleWidget.refreshAll(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lessons = Store.load(this)

        val pad = dp(18)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(UiColors.BG)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(
            textView("Моё расписание", 24f, UiColors.TEXT, true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        header.addView(
            actionButton("Дизайн", false) { startActivity(Intent(this, SettingsActivity::class.java)) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        root.addView(header)

        root.addView(
            actionButton("+ Добавить урок", true) { showEditor(null) },
            fullWidthParams(14, this)
        )
        root.addView(
            actionButton("Загрузить расписание 9г", false) { confirmPreset(preset(), "45 минут") },
            fullWidthParams(10, this)
        )
        root.addView(
            actionButton("Загрузить расписание 9г (уроки 40 минут)", false) { confirmPreset(preset40(), "40 минут") },
            fullWidthParams(8, this)
        )
        root.addView(
            actionButton("Загрузить расписание 9г (уроки 35 минут)", false) { confirmPreset(preset35(), "35 минут") },
            fullWidthParams(8, this)
        )
        root.addView(
            textView("Нажмите на урок, чтобы изменить. Долгое нажатие удаляет.", 13f, UiColors.MUTED)
                .apply { setPadding(0, dp(12), 0, dp(12)) }
        )

        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(listBox) }
        root.addView(
            scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        setContentView(root)
        renderList()
    }

    private fun renderList() {
        listBox.removeAllViews()
        if (lessons.isEmpty()) {
            listBox.addView(textView("Уроков пока нет", 15f, UiColors.MUTED))
            return
        }
        val sorted = lessons.sortedWith(compareBy<Lesson>({ it.day }, { toMinutes(it.start) }))
        var lastDay = -1
        for (l in sorted) {
            if (l.day != lastDay) {
                lastDay = l.day
                listBox.addView(
                    textView(dayNames[l.day - 1], 15f, UiColors.ACCENT, true)
                        .apply { setPadding(0, dp(14), 0, dp(6)) }
                )
            }
            listBox.addView(lessonRow(l))
        }
    }

    private fun lessonRow(l: Lesson): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(UiColors.CARD, dp(16).toFloat())
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setOnClickListener { showEditor(l) }
            setOnLongClickListener { confirmDelete(l); true }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        row.addView(
            View(this).apply { setBackgroundColor(parseLessonColor(l.color)) },
            LinearLayout.LayoutParams(dp(4), ViewGroup.LayoutParams.MATCH_PARENT).apply { rightMargin = dp(12) }
        )

        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        info.addView(textView("${shortDays[l.day - 1]}  ${l.start}–${l.end}", 13f, parseLessonColor(l.color)))
        info.addView(textView(subjectWithEmoji(l.subject), 17f, UiColors.TEXT, true))
        if (l.room.isNotBlank()) info.addView(textView("каб. ${l.room}", 13f, UiColors.MUTED))
        row.addView(info, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        return row
    }

    private fun showEditor(existing: Lesson?) {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), 0)
        }

        val subject = editField("Предмет")
        subject.setText(existing?.subject ?: "")
        val daySpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, dayNames)
            setSelection((existing?.day ?: 1) - 1)
        }
        val start = editField("Начало, например 08:30").apply {
            inputType = InputType.TYPE_CLASS_TEXT
            setText(existing?.start ?: "")
        }
        val end = editField("Конец, например 09:15").apply {
            inputType = InputType.TYPE_CLASS_TEXT
            setText(existing?.end ?: "")
        }
        val room = editField("Кабинет (необязательно)")
        room.setText(existing?.room ?: "")

        listOf<View>(subject, daySpinner, start, end, room).forEach { form.addView(it) }

        val dialog = dialogBuilder()
            .setTitle(if (existing == null) "Новый урок" else "Изменить урок")
            .setView(form)
            .setPositiveButton("Сохранить", null)
            .setNegativeButton("Отмена", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val s = normalizeTime(start.text.toString())
                val e = normalizeTime(end.text.toString())
                val name = subject.text.toString().trim()
                when {
                    name.isEmpty() -> toast("Укажите предмет")
                    s == null || e == null -> toast("Время в формате ЧЧ:ММ")
                    toMinutes(e) <= toMinutes(s) -> toast("Конец должен быть позже начала")
                    else -> {
                        val item = Lesson(
                            id = existing?.id ?: System.currentTimeMillis().toString(),
                            day = daySpinner.selectedItemPosition + 1,
                            subject = name,
                            start = s,
                            end = e,
                            room = room.text.toString().trim(),
                            color = existing?.color ?: palette[lessons.size % palette.size]
                        )
                        if (existing != null) {
                            lessons = lessons.map { if (it.id == existing.id) item else it }.toMutableList()
                        } else {
                            lessons.add(item)
                        }
                        persist()
                        dialog.dismiss()
                    }
                }
            }
        }
        dialog.show()
    }

    private fun confirmDelete(l: Lesson) {
        dialogBuilder()
            .setMessage("Удалить урок «${l.subject}»?")
            .setPositiveButton("Удалить") { _, _ ->
                lessons.removeAll { it.id == l.id }
                persist()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun confirmPreset(list: List<Lesson>, title: String) {
        dialogBuilder()
            .setMessage("Заменить всё расписание на расписание 9г ($title)?")
            .setPositiveButton("Заменить") { _, _ ->
                lessons = list.toMutableList()
                persist()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun dialogBuilder(): AlertDialog.Builder =
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)

    private fun persist() {
        Store.save(this, lessons)
        ScheduleWidget.refreshAll(this)
        renderList()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    /** Accepts "8:30" or "08:30" and returns "08:30", or null if invalid. */
    private fun normalizeTime(raw: String): String? {
        val m = Regex("""(\d{1,2}):(\d{2})""").matchEntire(raw.trim()) ?: return null
        val h = m.groupValues[1].toInt()
        val min = m.groupValues[2].toInt()
        if (h > 23 || min > 59) return null
        return "%02d:%02d".format(h, min)
    }
}
