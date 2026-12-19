package ru.oguglass.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 48, 32, 32)
            setBackgroundColor(0xFF17171D.toInt())
        }
        root.addView(TextView(this).apply {
            text = "OGU GLASS\n\nГруппа: 26Гео(б)ОМВТ\nИнститут наук о Земле · 1 курс\n\nИсточник: официальный сервис расписания ОГУ."
            textSize = 18f
            setTextColor(0xFFFFFFFF.toInt())
        })
        root.addView(Button(this).apply {
            text = "Обновить расписание"
            setOnClickListener {
                val ids = AppWidgetManager.getInstance(this@MainActivity)
                    .getAppWidgetIds(ComponentName(this@MainActivity, ScheduleWidgetProvider::class.java))
                sendBroadcast(Intent(this@MainActivity, ScheduleWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                })
            }
        })
        setContentView(root)
    }
}