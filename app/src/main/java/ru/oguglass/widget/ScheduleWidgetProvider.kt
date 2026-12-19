package ru.oguglass.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.widget.RemoteViews
import java.util.concurrent.Executors

private fun fitToSize(options: Bundle, schedule: String): String {
    if (schedule.isBlank()) return schedule
    val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
    val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
    val entries = schedule.split("\n\n").filter { it.isNotBlank() }
    if (entries.isEmpty()) return schedule
    if (width in 1..229 || height in 1..119) return entries.first()
    if (width in 1..319 || height in 1..199) {
        val firstDay = entries.first().substringBefore(" · ")
        return entries.takeWhile { it.substringBefore(" · ") == firstDay }
            .joinToString("\n\n").ifBlank { entries.first() }
    }
    return entries.take(6).joinToString("\n\n")
}

class ScheduleWidgetProvider : AppWidgetProvider() {
    companion object {
        private const val PREFS = "ogu_glass_schedule"
        private const val KEY_SCHEDULE = "schedule"
        private val executor = Executors.newSingleThreadExecutor()

        fun saveImportedSchedule(context: Context, schedule: String) {
            val app = context.applicationContext
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_SCHEDULE, schedule)
                .putLong("updated_at", System.currentTimeMillis())
                .putString("source", "import")
                .apply()
            updateAllWidgets(app, schedule)
        }

        private fun applyAppearance(context: Context, views: RemoteViews) {
            val prefs = context.getSharedPreferences("ogu_glass_settings", Context.MODE_PRIVATE)
            val style = prefs.getString("glass_style", "graphite")
            val theme = prefs.getString("app_theme", "graphite")
            val alpha = prefs.getInt("glass_alpha", 210).coerceIn(80, 255)
            val base = when (theme) {
                "black" -> android.graphics.Color.rgb(5, 6, 8)
                "midnight" -> android.graphics.Color.rgb(10, 20, 36)
                "light" -> android.graphics.Color.rgb(242, 244, 248)
                else -> when (style) {
                    "black" -> android.graphics.Color.rgb(8, 9, 12)
                    "silver" -> android.graphics.Color.rgb(48, 52, 62)
                    else -> android.graphics.Color.rgb(25, 28, 37)
                }
            }
            val accent = runCatching {
                android.graphics.Color.parseColor(prefs.getString("accent_color", "#8B7CFF"))
            }.getOrDefault(android.graphics.Color.rgb(139, 124, 255))
            val textColor = if (theme == "light") android.graphics.Color.rgb(27, 31, 41)
                else android.graphics.Color.rgb(224, 226, 235)
            views.setInt(
                R.id.widget_root,
                "setBackgroundColor",
                android.graphics.Color.argb(alpha, android.graphics.Color.red(base),
                    android.graphics.Color.green(base), android.graphics.Color.blue(base))
            )
            views.setTextColor(R.id.lesson_text, textColor)
            views.setTextColor(R.id.group_name, accent)
            val groupName = prefs.getString("group_name", "26Гео(б)ОМВТ").orEmpty()
            views.setTextViewText(R.id.group_name, groupName)
        }

        private fun updateAllWidgets(context: Context, schedule: String) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, ScheduleWidgetProvider::class.java)
            manager.getAppWidgetIds(component).forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.widget_schedule)
                applyAppearance(context, views)
                views.setTextViewText(R.id.lesson_text, fitToSize(manager.getAppWidgetOptions(id), schedule))
                manager.updateAppWidget(id, views)
            }
        }

        fun refresh(context: Context, onComplete: ((Result<String>) -> Unit)? = null) {
            val appContext = context.applicationContext
            executor.execute {
                val settings = appContext.getSharedPreferences("ogu_glass_settings", Context.MODE_PRIVATE)
                val facultyId = settings.getString("faculty_id", "").orEmpty()
                val courseId = settings.getString("course_id", "").orEmpty()
                val groupId = settings.getString("group_id", "").orEmpty()
                val result = runCatching {
                    if (facultyId.isNotBlank() && courseId.isNotBlank() && groupId.isNotBlank()) {
                        ScheduleRepository.loadForWidget(facultyId, courseId, groupId)
                    } else {
                        ScheduleRepository.loadForWidget()
                    }
                }
                val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                if (result.isSuccess) {
                    prefs.edit()
                        .putString(KEY_SCHEDULE, result.getOrThrow())
                        .putLong("updated_at", System.currentTimeMillis())
                        .putString("source", "online")
                        .apply()
                }
                val cached = prefs.getString(KEY_SCHEDULE, "").orEmpty()
                updateAllWidgets(appContext, if (result.isSuccess) result.getOrThrow() else cached)
                onComplete?.invoke(result)
            }
        }

        fun requestRefresh(context: Context) = refresh(context)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val cached = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SCHEDULE, "").orEmpty()
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_schedule)
            applyAppearance(context, views)
            views.setTextViewText(
                R.id.lesson_text,
                fitToSize(manager.getAppWidgetOptions(id), cached.ifBlank { "Загружаем расписание ОГУ…" })
            )
            manager.updateAppWidget(id, views)
        }
        requestRefresh(context)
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
        applyAppearance(context, views)
        views.setTextViewText(
            R.id.lesson_text,
            fitToSize(newOptions, cached.ifBlank { "Импортируй расписание из приложения ОГУ." })
        )
        manager.updateAppWidget(appWidgetId, views)
    }
}