package ru.oguglass.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.widget.RemoteViews
import java.util.concurrent.Executors

class ScheduleWidgetProvider : AppWidgetProvider() {
    companion object {
        private const val PREFS = "ogu_glass_schedule"
        private const val KEY_SCHEDULE = "schedule"
        private const val KEY_UPDATED = "updated_at"
        private val executor = Executors.newSingleThreadExecutor()

        fun requestRefresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                android.content.ComponentName(context, ScheduleWidgetProvider::class.java)
            )
            if (ids.isNotEmpty()) {
                context.sendBroadcast(android.content.Intent(context, ScheduleWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                })
            }
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cached = prefs.getString(KEY_SCHEDULE, "").orEmpty()
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_schedule)
            val preview = if (cached.isBlank()) "Загружаю расписание ОГУ…" else cached
            views.setTextViewText(R.id.lesson_text, fitToSize(manager.getAppWidgetOptions(id), preview))
            manager.updateAppWidget(id, views)
        }

        executor.execute {
            val result = runCatching { ScheduleRepository.loadForWidget() }
            if (result.isSuccess) {
                val value = result.getOrThrow()
                prefs.edit()
                    .putString(KEY_SCHEDULE, value)
                    .putLong(KEY_UPDATED, System.currentTimeMillis())
                    .apply()
                ids.forEach { id ->
                    val views = RemoteViews(context.packageName, R.layout.widget_schedule)
                    views.setTextViewText(
                        R.id.lesson_text,
                        fitToSize(manager.getAppWidgetOptions(id), value)
                    )
                    manager.updateAppWidget(id, views)
                }
            } else {
                val message = result.exceptionOrNull()?.message ?: "Неизвестная ошибка"
                ids.forEach { id ->
                    val views = RemoteViews(context.packageName, R.layout.widget_schedule)
                    val fallback = if (cached.isNotBlank()) {
                        "$cached\n\nНе удалось обновить: $message"
                    } else {
                        "Не удалось загрузить расписание.\n$message"
                    }
                    views.setTextViewText(
                        R.id.lesson_text,
                        fitToSize(manager.getAppWidgetOptions(id), fallback)
                    )
                    manager.updateAppWidget(id, views)
                }
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions)
        val cached = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SCHEDULE, "").orEmpty()
        val views = RemoteViews(context.packageName, R.layout.widget_schedule)
        views.setTextViewText(
            R.id.lesson_text,
            fitToSize(newOptions, cached.ifBlank { "Открой приложение и обнови расписание." })
        )
        manager.updateAppWidget(appWidgetId, views)
    }

    private fun fitToSize(options: Bundle, schedule: String): String {
        if (schedule.isBlank()) return schedule
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        val entries = schedule.split("\\n\\n").filter { it.isNotBlank() }
        if (entries.isEmpty()) return schedule

        // Маленький размер — ближайшая пара; средний — всё расписание на ближайший день;
        // большой — несколько следующих занятий.
        if (width in 1..229 || height in 1..119) return entries.first()
        if (width in 1..319 || height in 1..199) {
            val firstDay = entries.first().substringBefore(" · ")
            val today = entries.takeWhile { it.substringBefore(" · ") == firstDay }
            return today.joinToString("\\n\\n").ifBlank { entries.first() }
        }
        return entries.take(6).joinToString("\\n\\n")
    }
}