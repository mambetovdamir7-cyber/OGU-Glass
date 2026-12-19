package ru.oguglass.widget

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
    private val openFileRequest = 4102

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        handleIncomingIntent(intent)
        showSavedSchedule()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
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
        groupCard.addView(label("ИНоЗем · 1 курс", 13f, 0xFFD0D0D8.toInt(), false))
        page.addView(groupCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(26) })

        page.addView(label("ИСТОЧНИК РАСПИСАНИЯ", 11f, 0xFFB8B8C2.toInt(), true).apply {
            setPadding(0, dp(24), 0, dp(8))
        })
        status = label("Расписание ещё не импортировано.", 14f, 0xFFE2E2E8.toInt(), false)
        page.addView(status)

        preview = label("Открой приложение «Расписание ОГУ», найди своё расписание и нажми «Поделиться» → OGU Glass. Либо экспортируй расписание в файл и импортируй его здесь.", 14f, 0xFFE2E2E8.toInt(), false).apply {
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = rounded(0xFF1B1B22.toInt(), 20)
        }
        page.addView(preview, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })

        val import = Button(this).apply {
            text = "Выбрать файл расписания"
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.WHITE)
            background = rounded(0xFF34343D.toInt(), 18)
            setPadding(dp(18), dp(12), dp(18), dp(12))
            setOnClickListener { chooseScheduleFile() }
        }
        page.addView(import, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })

        val help = label(
            "Автоматического доступа к закрытым данным другого приложения Android не предоставляет. Импорт через «Поделиться» или выбранный файл работает с разрешения пользователя и не требует доступа ко всему телефону.",
            12f, 0xFF92929D.toInt(), false
        ).apply { setPadding(2, dp(22), 2, 0) }
        page.addView(help)

        setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(page)
            setBackgroundColor(Color.rgb(10, 10, 13))
        })
    }

    private fun chooseScheduleFile() {
        val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(
                "text/calendar", "text/plain", "text/html", "application/json", "application/octet-stream"
            ))
        }
        startActivityForResult(picker, openFileRequest)
    }

    @Deprecated("Use Activity Result APIs")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == openFileRequest && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    importText(it.readText())
                } ?: showError("Не удалось открыть выбранный файл.")
            } catch (e: Exception) {
                showError("Не удалось прочитать файл: ${e.message ?: "ошибка доступа"}")
            }
        }
    }

    private fun handleIncomingIntent(incoming: Intent?) {
        if (incoming == null) return
        when (incoming.action) {
            Intent.ACTION_SEND -> {
                val shared = incoming.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                val stream = if (android.os.Build.VERSION.SDK_INT >= 33) {
                    incoming.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    incoming.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                }
                if (!shared.isNullOrBlank()) importText(shared)
                else if (stream != null) {
                    try {
                        contentResolver.openInputStream(stream)?.bufferedReader(Charsets.UTF_8)?.use {
                            importText(it.readText())
                        } ?: showError("Не удалось открыть переданный файл.")
                    } catch (e: Exception) {
                        showError("Не удалось прочитать данные: ${e.message ?: "ошибка"}")
                    }
                }
            }
        }
    }

    private fun importText(raw: String) {
        val parsed = parseCalendar(raw).ifBlank { raw.trim() }
        if (parsed.length < 8) {
            showError("В переданных данных не найдено расписание. Попробуй экспорт или «Поделиться» из приложения ОГУ.")
            return
        }
        ScheduleWidgetProvider.saveImportedSchedule(this, parsed)
        status.text = "Расписание импортировано из приложения или файла."
        preview.text = parsed
    }

    private fun parseCalendar(raw: String): String {
        if (!raw.contains("BEGIN:VEVENT")) return ""
        val unfolded = raw.replace("\r\n ", "").replace("\n ", "")
        val events = unfolded.split("BEGIN:VEVENT").drop(1).mapNotNull { block ->
            val end = block.substringBefore("END:VEVENT")
            fun field(name: String): String = end.lineSequence()
                .firstOrNull { it.startsWith("$name") }
                ?.substringAfter(":")?.replace("\\n", " ")?.trim().orEmpty()
            val startLine = end.lineSequence().firstOrNull { it.startsWith("DTSTART") }.orEmpty()
            val dateRaw = startLine.substringAfter(":", "")
            if (dateRaw.length < 8) return@mapNotNull null
            val date = dateRaw.take(8).let { "${it.substring(6,8)}.${it.substring(4,6)}.${it.substring(0,4)}" }
            val time = if (dateRaw.length >= 13) "${dateRaw.substring(9,11)}:${dateRaw.substring(11,13)}" else ""
            val title = field("SUMMARY").ifBlank { "Занятие" }
            val place = field("LOCATION")
            "$date ${time}\n$title" + if (place.isNotBlank()) "\nАудитория: $place" else ""
        }
        return events.joinToString("\n\n")
    }

    private fun showSavedSchedule() {
        val saved = getSharedPreferences("ogu_glass_schedule", MODE_PRIVATE).getString("schedule", null)
        if (!saved.isNullOrBlank()) {
            status.text = "Загружено импортированное расписание."
            preview.text = saved
        }
    }

    private fun showError(message: String) {
        status.text = message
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