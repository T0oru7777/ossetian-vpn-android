package ru.schedule.widget

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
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
    private val palette = listOf("#4f46e5", "#16a34a", "#ea580c", "#0891b2", "#db2777", "#7c3aed", "#ca8a04")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lessons = Store.load(this)

        val pad = dp(16)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = "Моё расписание"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
        })

        root.addView(Button(this).apply {
            text = "Добавить урок"
            setOnClickListener { showEditor(null) }
        })

        root.addView(Button(this).apply {
            text = "Загрузить расписание 9г (заменит текущее)"
            setOnClickListener { confirmPreset() }
        })

        root.addView(TextView(this).apply {
            text = "Нажмите на урок, чтобы изменить. Долгое нажатие удаляет."
            textSize = 13f
            setPadding(0, dp(8), 0, dp(8))
        })

        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(listBox) }
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        setContentView(root)
        renderList()
    }

    private fun renderList() {
        listBox.removeAllViews()
        if (lessons.isEmpty()) {
            listBox.addView(TextView(this).apply {
                text = "Уроков пока нет."
                setPadding(0, dp(16), 0, 0)
            })
            return
        }
        val sorted = lessons.sortedWith(compareBy<Lesson>({ it.day }, { toMinutes(it.start) }))
        for (l in sorted) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(10), 0, dp(10))
            }
            row.addView(View(this).apply {
                setBackgroundColor(parseColor(l.color))
            }, LinearLayout.LayoutParams(dp(6), ViewGroup.LayoutParams.MATCH_PARENT).apply {
                rightMargin = dp(12)
            })
            val room = if (l.room.isNotBlank()) "  · каб. ${l.room}" else ""
            row.addView(TextView(this).apply {
                text = "${shortDays[l.day - 1]}  ${l.start}–${l.end}\n${l.subject}$room"
                textSize = 15f
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.setOnClickListener { showEditor(l) }
            row.setOnLongClickListener { confirmDelete(l); true }
            listBox.addView(row)
        }
    }

    private fun showEditor(existing: Lesson?) {
        val ctx = this
        val form = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), 0)
        }

        val subject = EditText(ctx).apply {
            hint = "Предмет"
            setText(existing?.subject ?: "")
        }
        val daySpinner = Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, dayNames)
            setSelection((existing?.day ?: 1) - 1)
        }
        val start = EditText(ctx).apply {
            hint = "Начало, например 08:30"
            inputType = InputType.TYPE_CLASS_TEXT
            setText(existing?.start ?: "")
        }
        val end = EditText(ctx).apply {
            hint = "Конец, например 09:15"
            inputType = InputType.TYPE_CLASS_TEXT
            setText(existing?.end ?: "")
        }
        val room = EditText(ctx).apply {
            hint = "Кабинет (необязательно)"
            setText(existing?.room ?: "")
        }

        listOf(subject, daySpinner, start, end, room).forEach { form.addView(it) }

        val dialog = AlertDialog.Builder(ctx)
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
        AlertDialog.Builder(this)
            .setMessage("Удалить урок «${l.subject}»?")
            .setPositiveButton("Удалить") { _, _ ->
                lessons.removeAll { it.id == l.id }
                persist()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun confirmPreset() {
        AlertDialog.Builder(this)
            .setMessage("Заменить всё расписание на расписание 9г?")
            .setPositiveButton("Заменить") { _, _ ->
                lessons = preset().toMutableList()
                persist()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun persist() {
        Store.save(this, lessons)
        ScheduleWidget.refreshAll(this)
        renderList()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun parseColor(hex: String): Int =
        try { Color.parseColor(hex) } catch (e: IllegalArgumentException) { Color.GRAY }

    /** Accepts "8:30" or "08:30" and returns "08:30", or null if invalid. */
    private fun normalizeTime(raw: String): String? {
        val m = Regex("""(\d{1,2}):(\d{2})""").matchEntire(raw.trim()) ?: return null
        val h = m.groupValues[1].toInt()
        val min = m.groupValues[2].toInt()
        if (h > 23 || min > 59) return null
        return "%02d:%02d".format(h, min)
    }
}
