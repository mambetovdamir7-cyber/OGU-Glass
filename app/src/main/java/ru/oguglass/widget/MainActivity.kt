package ru.oguglass.widget

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var preview: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        showSavedSchedule()
        refreshSchedule()
    }

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(30))
            setBackgroundColor(Color.rgb(10, 10, 13))
        }
        page.addView(label("OGU GLASS", 12f, 0xFFB8B8C2.toInt(), true))
        page.addView(label("Твоё расписание", 29f, Color.WHITE, true).apply {
            setPadding(0, dp(12), 0, dp(5))
        })
        page.addView(label("Оренбургский государственный университет", 14f, 0xFFB8B8C2.toInt(), false))

        val groupCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = rounded(0xFF202027.toInt(), 24)
        }
        groupCard.addView(label("ВАША ГРУППА", 11f, 0xFFB8B8C2.toInt(), true))
        groupCard.addView(label("26Гео(б)ОМВТ", 22f, Color.WHITE, true).apply {
            setPadding(0, dp(7), 0, dp(4))
        })
        groupCard.addView(label("Институт наук о Земле · 1 курс", 13f, 0xFFD0D0D8.toInt(), false))
        page.addView(groupCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(26) })

        page.addView(label("СИНХРОНИЗАЦИЯ", 11f, 0xFFB8B8C2.toInt(), true).apply {
            setPadding(0, dp(24), 0, dp(8))
        })
        status = label("Подключение к расписанию ОГУ…", 14f, 0xFFE2E2E8.toInt(), false)
        page.addView(status)

        preview = label("Загружаем занятия из официального источника ОГУ.", 14f, 0xFFE2E2E8.toInt(), false).apply {
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = rounded(0xFF1B1B22.toInt(), 20)
        }
        page.addView(preview, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })

        val refresh = Button(this).apply {
            text = "Обновить расписание"
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.WHITE)
            background = rounded(0xFF34343D.toInt(), 18)
            setPadding(dp(18), dp(12), dp(18), dp(12))
            setOnClickListener { refreshSchedule() }
        }
        page.addView(refresh, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })

        page.addView(label(
            "Расписание загружается напрямую с сервиса ОГУ. Виджеты используют сохранённые данные и обновляются автоматически.",
            12f, 0xFF92929D.toInt(), false
        ).apply { setPadding(2, dp(22), 2, 0) })

        setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(page)
            setBackgroundColor(Color.rgb(10, 10, 13))
        })
    }

    private fun refreshSchedule() {
        status.text = "Обновляем расписание с серверов ОГУ…"
        ScheduleWidgetProvider.refresh(this) { result ->
            runOnUiThread {
                if (result.isSuccess) {
                    status.text = "Расписание успешно обновлено."
                    preview.text = result.getOrThrow()
                } else {
                    val error = result.exceptionOrNull()?.message ?: "Неизвестная ошибка"
                    status.text = "Не удалось обновить расписание: $error"
                    if (preview.text.isNullOrBlank()) {
                        preview.text = "Проверь подключение к интернету и попробуй ещё раз."
                    }
                }
            }
        }
    }

    private fun showSavedSchedule() {
        val saved = getSharedPreferences("ogu_glass_schedule", MODE_PRIVATE)
            .getString("schedule", null)
        if (!saved.isNullOrBlank()) preview.text = saved
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.START
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}