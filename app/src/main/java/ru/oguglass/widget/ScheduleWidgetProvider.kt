package ru.oguglass.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import java.util.concurrent.Executors

class ScheduleWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { id ->
            val loading = RemoteViews(context.packageName, R.layout.widget_schedule)
            loading.setTextViewText(R.id.lesson_text, "Загружаю расписание ОГУ…")
            manager.updateAppWidget(id, loading)
        }
        Executors.newSingleThreadExecutor().execute {
            val text = try {
                ScheduleRepository.loadForWidget()
            } catch (error: Exception) {
                "Не удалось загрузить расписание. Проверь интернет и обнови виджет.\n" + error.javaClass.simpleName
            }
            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.widget_schedule)
                views.setTextViewText(R.id.lesson_text, text)
                AppWidgetManager.getInstance(context).updateAppWidget(id, views)
            }
        }
    }
}