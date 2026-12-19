package ru.oguglass.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var refresh: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(24))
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
        val cardParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(26) }
        page.addView(groupCard, cardParams)

        page.addView(label("СИНХРОНИЗАЦИЯ", 11f, 0xFFB8B8C2.toInt(), true).apply {
            setPadding(0, dp(26), 0, dp(8))
        })
        status = label(
            "Источник: официальный сервис расписания ОГУ. Нажми «Обновить», чтобы загрузить актуальные данные.",
            14f, 0xFFE2E2E8.toInt(), false
        )
        page.addView(status)

        refresh = Button(this).apply {
            text = "Обновить расписание"
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.WHITE)
            background = rounded(0xFF34343D.toInt(), 18)
            setPadding(dp(18), dp(12), dp(18), dp(12))
            setOnClickListener { refreshWidgets() }
        }
        page.addView(refresh, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(20) })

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
            "Добавь виджет OGU Glass на главный экран и выбери удобный размер. Обновление зависит от доступности официального источника ОГУ.",
            12f, 0xFF92929D.toInt(), false
        ).apply { setPadding(2, dp(24), 2, 0) })

        setContentView(page)
    }

    private fun refreshWidgets() {
        refresh.isEnabled = false
        refresh.text = "Обновляю…"
        status.text = "Запрашиваю актуальное расписание у официального сервиса ОГУ…"
        val ids = AppWidgetManager.getInstance(this)
            .getAppWidgetIds(ComponentName(this, ScheduleWidgetProvider::class.java))
        sendBroadcast(Intent(this, ScheduleWidgetProvider::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        })
        window.decorView.postDelayed({
            if (!isFinishing) {
                status.text = "Запрос отправлен. Проверь виджет на главном экране: он покажет расписание или сообщение об ошибке источника."
                refresh.isEnabled = true
                refresh.text = "Обновить расписание"
            }
        }, 1200)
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
