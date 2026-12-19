package ru.oguglass.widget

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var preview: TextView
    private lateinit var refresh: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
        status = label("Подключаюсь к официальному расписанию ОГУ…", 14f, 0xFFE2E2E8.toInt(), false)
        page.addView(status)

        preview = label("Здесь появятся ближайшие занятия, аудитории и преподаватели.", 14f, 0xFFE2E2E8.toInt(), false).apply {
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = rounded(0xFF1B1B22.toInt(), 20)
        }
        page.addView(preview, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })

        refresh = Button(this).apply {
            text = "Обновить расписание"
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.WHITE)
            background = rounded(0xFF34343D.toInt(), 18)
            setPadding(dp(18), dp(12), dp(18), dp(12))
            setOnClickListener { refreshSchedule() }
        }
        page.addView(refresh, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })

        val source = Button(this).apply {
            text = "Открыть расписание ОГУ"
            isAllCaps = false
            textSize = 14f
            setTextColor(0xFFE0E0E7.toInt())
            background = rounded(0xFF19191F.toInt(), 18)
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://osu.ru/pages/schedule/")))
            }
        }
        page.addView(source, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        page.addView(label(
            "Добавь виджет OGU Glass на главный экран. Маленький размер показывает ближайшую пару, средний — расписание на день, большой — следующие занятия.",
            12f, 0xFF92929D.toInt(), false
        ).apply { setPadding(2, dp(22), 2, 0) })

        setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(page)
            setBackgroundColor(Color.rgb(10, 10, 13))
        })

        window.decorView.post { refreshSchedule(showLoading = false) }
    }

    private fun refreshSchedule(showLoading: Boolean = true) {
        if (showLoading) status.text = "Запрашиваю актуальное расписание ОГУ…"
        refresh.isEnabled = false
        refresh.text = "Обновляю…"
        ScheduleWidgetProvider.refresh(this) { result ->
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                result.fold(
                    onSuccess = { schedule ->
                        status.text = "Расписание успешно обновлено из официального сервиса ОГУ."
                        preview.text = schedule
                    },
                    onFailure = { error ->
                        status.text = "Не удалось получить новое расписание: " +
                            (error.message ?: "проверь подключение к интернету")
                        val cached = getSharedPreferences("ogu_glass_schedule", MODE_PRIVATE)
                            .getString("schedule", null)
                        if (!cached.isNullOrBlank()) preview.text = cached
                    }
                )
                refresh.isEnabled = true
                refresh.text = "Обновить расписание"
            }
        }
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