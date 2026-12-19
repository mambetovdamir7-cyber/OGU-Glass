package ru.oguglass.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews

class ScheduleWidgetProvider : AppWidgetProvider() {
 override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
  ids.forEach { id ->
   val views = RemoteViews(context.packageName, R.layout.widget_schedule)
   views.setTextViewText(R.id.lesson_text, "Расписание ОГУ пока не подключено. Источник данных настраивается.")
   manager.updateAppWidget(id, views)
  }
 }
}
