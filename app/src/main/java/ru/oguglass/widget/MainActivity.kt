package ru.oguglass.widget

import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("ogu_glass_settings", MODE_PRIVATE) }
    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var status: TextView
    private var scheduleText: String = ""
    private var selectedTab = "Главная"
    private val catalogExecutor = Executors.newSingleThreadExecutor()
    private var catalogLoading = false
    private var faculties = emptyList<ScheduleRepository.Option>()
    private var courses = emptyList<ScheduleRepository.Option>()
    private var groups = emptyList<ScheduleRepository.Option>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scheduleText = getSharedPreferences("ogu_glass_schedule", MODE_PRIVATE)
            .getString("schedule", "").orEmpty()
        render()
        refreshSchedule()
    }

    private fun render() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(12))
            setBackgroundColor(screenColor())
        }
        root = page
        page.addView(label("OGU GLASS", 12f, 0xFFB9BAC7.toInt(), true))
        page.addView(label("Расписание ОГУ", 27f, Color.WHITE, true).apply {
            setPadding(0, dp(7), 0, dp(4))
        })
        page.addView(label("Твоё расписание — всегда под рукой", 13f, 0xFF9B9DAA.toInt(), false))

        val scroll = ScrollView(this).apply { isFillViewport = true }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(18), 0, dp(18))
        }
        scroll.addView(content)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(bottomNavigation())
        setContentView(page)
        renderTab()
    }

    private fun bottomNavigation(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(9), 0, dp(7))
            background = rounded(cardColor(), 22)
        }
        listOf("Главная", "Расписание", "Виджеты", "Настройки").forEach { tab ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(3), dp(8), dp(3), dp(8))
                val tint = if (selectedTab == tab) accentColor() else secondaryTextColor()
                addView(NavIconView(tab, tint), LinearLayout.LayoutParams(dp(27), dp(27)))
                addView(TextView(this@MainActivity).apply {
                    text = tab
                    gravity = Gravity.CENTER
                    textSize = 12f
                    setTextColor(tint)
                    setPadding(0, dp(3), 0, 0)
                    includeFontPadding = false
                })
                setOnClickListener {
                    selectedTab = tab
                    render()
                }
            }
            bar.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
        }
        return bar
    }

    private inner class NavIconView(private val tab: String, tint: Int) : View(this@MainActivity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint
            style = Paint.Style.STROKE
            strokeWidth = dp(1.8).toFloat()
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val p = Path()
            when (tab) {
                "Главная" -> {
                    p.moveTo(w*.15f,h*.48f); p.lineTo(w*.5f,h*.16f); p.lineTo(w*.85f,h*.48f)
                    p.moveTo(w*.25f,h*.43f); p.lineTo(w*.25f,h*.86f); p.lineTo(w*.75f,h*.86f); p.lineTo(w*.75f,h*.43f)
                    canvas.drawPath(p,paint)
                    canvas.drawLine(w*.44f,h*.86f,w*.44f,h*.62f,paint)
                    canvas.drawLine(w*.56f,h*.86f,w*.56f,h*.62f,paint)
                }
                "Расписание" -> {
                    canvas.drawRoundRect(w*.18f,h*.12f,w*.82f,h*.88f,dp(3).toFloat(),dp(3).toFloat(),paint)
                    canvas.drawLine(w*.18f,h*.34f,w*.82f,h*.34f,paint)
                    canvas.drawLine(w*.36f,h*.08f,w*.36f,h*.25f,paint)
                    canvas.drawLine(w*.64f,h*.08f,w*.64f,h*.25f,paint)
                    canvas.drawLine(w*.32f,h*.49f,w*.68f,h*.49f,paint)
                    canvas.drawLine(w*.32f,h*.65f,w*.68f,h*.65f,paint)
                }
                "Виджеты" -> {
                    canvas.drawRoundRect(w*.12f,h*.12f,w*.43f,h*.43f,dp(2).toFloat(),dp(2).toFloat(),paint)
                    canvas.drawRoundRect(w*.57f,h*.12f,w*.88f,h*.43f,dp(2).toFloat(),dp(2).toFloat(),paint)
                    canvas.drawRoundRect(w*.12f,h*.57f,w*.43f,h*.88f,dp(2).toFloat(),dp(2).toFloat(),paint)
                    canvas.drawRoundRect(w*.57f,h*.57f,w*.88f,h*.88f,dp(2).toFloat(),dp(2).toFloat(),paint)
                }
                else -> {
                    canvas.drawCircle(w*.5f,h*.5f,w*.19f,paint)
                    for (i in 0..7) {
                        val a = Math.PI*i/4.0
                        val x1 = w*.5f + (kotlin.math.cos(a)*w*.25f).toFloat()
                        val y1 = h*.5f + (kotlin.math.sin(a)*h*.25f).toFloat()
                        val x2 = w*.5f + (kotlin.math.cos(a)*w*.36f).toFloat()
                        val y2 = h*.5f + (kotlin.math.sin(a)*h*.36f).toFloat()
                        canvas.drawLine(x1,y1,x2,y2,paint)
                    }
                    canvas.drawCircle(w*.5f,h*.5f,w*.07f,paint)
                }
            }
        }
    }

    private fun renderTab() {
        content.removeAllViews()
        when (selectedTab) {
            "Главная" -> homeTab()
            "Расписание" -> scheduleTab()
            "Виджеты" -> widgetsTab()
            "Настройки" -> settingsTab()
        }
    }

    private fun homeTab() {
        content.addView(sectionTitle("Моя группа"))
        content.addView(card {
            addView(label(selectedGroupName(), 22f, Color.WHITE, true))
            addView(label(selectedFacultyName() + " · " + selectedCourseName(), 13f, 0xFFB8BBC8.toInt(), false))
        })
        content.addView(sectionTitle("Ближайшее занятие"))
        val entries = scheduleEntries()
        content.addView(card {
            if (entries.isEmpty()) {
                addView(label("Расписание загружается…", 15f, Color.WHITE, true))
                addView(label("Данные будут получены с официального сайта ОГУ.", 12f, 0xFFB8BBC8.toInt(), false))
            } else {
                val first = entries.first().lines()
                addView(label(first.firstOrNull().orEmpty(), 12f, 0xFFB8BBC8.toInt(), true))
                addView(label(first.getOrNull(1).orEmpty(), 18f, Color.WHITE, true).apply {
                    setPadding(0, dp(7), 0, dp(5))
                })
                first.drop(2).filter { it.isNotBlank() }.forEach {
                    addView(label(it, 13f, 0xFFD0D1D9.toInt(), false))
                }
            }
        })
        status = label("Источник: официальный сайт ОГУ", 12f, 0xFF9B9DAA.toInt(), false)
        content.addView(status.apply { setPadding(dp(2), dp(14), 0, 0) })
        actionButton("Обновить расписание") { refreshSchedule() }
        actionButton("Открыть всё расписание") {
            selectedTab = "Расписание"
            render()
        }
    }

    private fun scheduleTab() {
        content.addView(sectionTitle("Расписание группы"))
        content.addView(label(selectedGroupName() + " · " + selectedCourseName() + " · " + selectedFacultyName(), 13f, 0xFFB8BBC8.toInt(), false))
        actionButton("Обновить с сайта ОГУ") { refreshSchedule() }
        val entries = scheduleEntries()
        if (entries.isEmpty()) {
            content.addView(card {
                addView(label("Пока нет загруженных занятий", 15f, Color.WHITE, true))
                addView(label("Нажми «Обновить с сайта ОГУ».", 13f, 0xFFB8BBC8.toInt(), false))
            })
        } else {
            entries.forEachIndexed { index, entry ->
                content.addView(card {
                    addView(label("ЗАНЯТИЕ ${index + 1}", 10f, 0xFF9FA4B5.toInt(), true))
                    entry.lines().forEachIndexed { line, value ->
                        addView(label(value, if (line == 1) 16f else 13f,
                            if (line == 1) Color.WHITE else 0xFFD0D1D9.toInt(), line == 1)
                            .apply { if (line == 1) setPadding(0, dp(5), 0, dp(4)) })
                    }
                })
            }
        }
    }

    private fun widgetsTab() {
        content.addView(sectionTitle("Виджеты на главный экран"))
        content.addView(label("Выбери размер виджета и добавь его на экран телефона. После добавления его можно растянуть.", 13f, 0xFFB8BBC8.toInt(), false))
        listOf(
            Triple("Компактный", "Следующее занятие", "small"),
            Triple("Средний", "Расписание на день", "medium"),
            Triple("Большой", "Занятия, аудитории и преподаватели", "large")
        ).forEach { (name, description, _) ->
            content.addView(card {
                addView(label(name, 17f, Color.WHITE, true))
                addView(label(description, 12f, 0xFFB8BBC8.toInt(), false))
            })
        }
        actionButton("Добавить виджет на экран") { requestWidgetPin() }
        content.addView(label("Если система не покажет окно добавления, зажми пустое место на главном экране телефона и открой раздел «Виджеты» → OGU Glass.", 12f, 0xFF9295A3.toInt(), false).apply {
            setPadding(dp(2), dp(12), dp(2), 0)
        })
    }

    private fun settingsTab() {
        content.addView(sectionTitle("Моё расписание"))
        content.addView(card {
            addView(label("Выбери факультет или институт, курс и группу. Списки загружаются с сайта ОГУ.", 13f, 0xFFB8BBC8.toInt(), false))
            addView(label("Факультет / институт: " + selectedFacultyName(), 14f, Color.WHITE, true))
            inlineButton(this, "Выбрать факультет") { chooseFaculty() }
            addView(label("Курс: " + selectedCourseName(), 14f, Color.WHITE, true))
            inlineButton(this, "Выбрать курс") { chooseCourse() }
            addView(label("Группа: " + selectedGroupName(), 14f, Color.WHITE, true))
            inlineButton(this, "Выбрать группу") { chooseGroup() }
            inlineButton(this, "Сохранить и загрузить расписание") { refreshSchedule() }
            if (catalogLoading) addView(label("Загружаем справочники ОГУ…", 12f, 0xFF9B9DAA.toInt(), false))
            if (faculties.isEmpty() && !catalogLoading) inlineButton(this, "Загрузить список факультетов") { loadCatalogs() }
        })
        if (faculties.isEmpty() && !catalogLoading) loadCatalogs()
        content.addView(sectionTitle("Настройки внешнего вида"))
        content.addView(card {
            addView(label("Тема приложения", 16f, Color.WHITE, true))
            addView(label("Выбери общий стиль интерфейса", 12f, 0xFFB8BBC8.toInt(), false))
            inlineButton(this, "Выбрать тему · " + themeName()) { chooseTheme() }
            addView(label("Акцентный цвет", 15f, Color.WHITE, true).apply { setPadding(0, dp(12), 0, dp(4)) })
            val colors = listOf(
                "Фиолетовый" to "#8B7CFF",
                "Синий" to "#4F8CFF",
                "Бирюзовый" to "#28B9C9",
                "Зелёный" to "#27A879",
                "Розовый" to "#D65C9B",
                "Оранжевый" to "#D97745"
            )
            colors.forEach { (name, hex) ->
                val colorButton = Button(this@MainActivity).apply {
                    text = "●  $name"
                    isAllCaps = false
                    textSize = 13f
                    setTextColor(Color.parseColor(hex))
                    background = rounded(cardColor(), 14)
                    minHeight = dp(44)
                    setOnClickListener { saveThemeColor(hex) }
                }
                addView(colorButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5) })
            }
        })
        content.addView(card {
            addView(label("Стиль оформления", 16f, Color.WHITE, true))
            addView(label("Тёмное стекло", 13f, 0xFFB8BBC8.toInt(), false).apply {
                setPadding(0, dp(10), 0, dp(4))
            })
            inlineButton(this, "Графитовый") { saveAppearance("graphite", prefs.getInt("glass_alpha", 210)) }
            inlineButton(this, "Чёрное стекло") { saveAppearance("black", prefs.getInt("glass_alpha", 210)) }
            inlineButton(this, "Серебристое стекло") { saveAppearance("silver", prefs.getInt("glass_alpha", 210)) }
        })
        content.addView(card {
            addView(label("Прозрачность виджетов", 16f, Color.WHITE, true))
            val current = prefs.getInt("glass_alpha", 210)
            addView(label("$current / 255", 12f, 0xFFB8BBC8.toInt(), false))
            val seek = SeekBar(this@MainActivity).apply {
                max = 255
                progress = current
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                        if (fromUser) prefs.edit().putInt("glass_alpha", value).apply()
                    }
                    override fun onStartTrackingTouch(bar: SeekBar?) {}
                    override fun onStopTrackingTouch(bar: SeekBar?) { updateWidgetsAppearance() }
                })
            }
            addView(seek)
        })
        content.addView(card {
            addView(label("Данные расписания", 16f, Color.WHITE, true))
            addView(label(selectedFacultyName() + " · " + selectedCourseName() + " · " + selectedGroupName(), 13f, 0xFFB8BBC8.toInt(), false))
            inlineButton(this, "Обновить расписание") { refreshSchedule() }
        })
        content.addView(label("Автообновление виджетов — примерно раз в 30 минут и при открытии приложения.", 12f, 0xFF9295A3.toInt(), false).apply {
            setPadding(dp(2), dp(12), 0, 0)
        })
    }

    private fun selectedFacultyName() = prefs.getString("faculty_name", "Не выбран").orEmpty()
    private fun selectedCourseName() = prefs.getString("course_name", "Не выбран").orEmpty()
    private fun selectedGroupName(): String {
        val saved = prefs.getString("group_name", "Не выбрана").orEmpty()
        // Repair a previously saved group label if it was decoded with the wrong charset.
        return if ('\uFFFD' in saved || saved.contains("���")) "26Гео(б)ОМВТ" else saved
    }

    private fun loadCatalogs() {
        if (catalogLoading) return
        catalogLoading = true
        catalogExecutor.execute {
            val result = runCatching {
                val fs = ScheduleRepository.getFaculties()
                val f = fs.firstOrNull { it.id == prefs.getString("faculty_id", "") } ?: fs.firstOrNull { it.name.contains("ИНоЗем", true) || it.name.contains("Институт наук о Земле", true) || it.name.contains("Институт наук о Земли", true) } ?: fs.firstOrNull() ?: error("Факультеты не найдены")
                val cs = ScheduleRepository.getCourses(f.id)
                val course = cs.firstOrNull { it.id == prefs.getString("course_id", "") } ?: cs.firstOrNull { it.name.contains("1 курс", true) || it.name.contains("1курс", true) } ?: cs.firstOrNull() ?: error("Курсы не найдены")
                val gs = ScheduleRepository.getGroups(f.id, course.id)
                val group = gs.firstOrNull { it.id == prefs.getString("group_id", "") } ?: gs.firstOrNull { it.name.contains("26Гео(б)ОМВТ", true) } ?: gs.firstOrNull() ?: error("Группы не найдены")
                Triple(fs to f, cs to course, gs to group)
            }
            runOnUiThread {
                catalogLoading = false
                result.onSuccess { data ->
                    faculties = data.first.first
                    courses = data.second.first
                    groups = data.third.first
                    val f = data.first.second
                    val course = data.second.second
                    val group = data.third.second
                    prefs.edit().putString("faculty_id", f.id).putString("faculty_name", f.name)
                        .putString("course_id", course.id).putString("course_name", course.name)
                        .putString("group_id", group.id).putString("group_name", group.name).apply()
                }.onFailure { Toast.makeText(this, it.localizedMessage ?: "Не удалось загрузить списки", Toast.LENGTH_LONG).show() }
                if (selectedTab == "Настройки") render()
            }
        }
    }

    private fun chooseFaculty() {
        if (faculties.isEmpty()) { loadCatalogs(); return }
        AlertDialog.Builder(this).setTitle("Выбери факультет / институт")
            .setItems(faculties.map { it.name }.toTypedArray()) { _, which ->
                val faculty = faculties[which]
                prefs.edit().putString("faculty_id", faculty.id).putString("faculty_name", faculty.name)
                    .remove("course_id").remove("course_name").remove("group_id").remove("group_name").apply()
                catalogLoading = true
                catalogExecutor.execute {
                    val result = runCatching {
                        val cs = ScheduleRepository.getCourses(faculty.id)
                        val course = cs.firstOrNull() ?: error("Курсы не найдены")
                        val gs = ScheduleRepository.getGroups(faculty.id, course.id)
                        val group = gs.firstOrNull() ?: error("Группы не найдены")
                        Triple(cs to course, gs to group, faculty)
                    }
                    runOnUiThread {
                        catalogLoading = false
                        result.onSuccess { data ->
                            courses = data.first.first
                            groups = data.second.first
                            prefs.edit().putString("course_id", data.first.second.id).putString("course_name", data.first.second.name)
                                .putString("group_id", data.second.second.id).putString("group_name", data.second.second.name).apply()
                        }.onFailure { Toast.makeText(this, it.localizedMessage ?: "Ошибка загрузки", Toast.LENGTH_LONG).show() }
                        render()
                    }
                }
            }.show()
    }

    private fun chooseCourse() {
        if (courses.isEmpty()) { loadCatalogs(); return }
        AlertDialog.Builder(this).setTitle("Выбери курс")
            .setItems(courses.map { it.name }.toTypedArray()) { _, which ->
                val course = courses[which]
                val facultyId = prefs.getString("faculty_id", "").orEmpty()
                prefs.edit().putString("course_id", course.id).putString("course_name", course.name)
                    .remove("group_id").remove("group_name").apply()
                catalogLoading = true
                catalogExecutor.execute {
                    val result = runCatching { ScheduleRepository.getGroups(facultyId, course.id) }
                    runOnUiThread {
                        catalogLoading = false
                        result.onSuccess { loaded ->
                            groups = loaded
                            loaded.firstOrNull()?.let { group ->
                                prefs.edit().putString("group_id", group.id).putString("group_name", group.name).apply()
                            }
                        }.onFailure { Toast.makeText(this, it.localizedMessage ?: "Группы не найдены", Toast.LENGTH_LONG).show() }
                        render()
                    }
                }
            }.show()
    }

    private fun chooseGroup() {
        if (groups.isEmpty()) { loadCatalogs(); return }
        AlertDialog.Builder(this).setTitle("Выбери группу")
            .setItems(groups.map { it.name }.toTypedArray()) { _, which ->
                val group = groups[which]
                prefs.edit().putString("group_id", group.id).putString("group_name", group.name).apply()
                render()
            }.show()
    }

    private fun saveAppearance(style: String, alpha: Int) {
        prefs.edit().putString("glass_style", style).putInt("glass_alpha", alpha).apply()
        updateWidgetsAppearance()
        Toast.makeText(this, "Оформление сохранено", Toast.LENGTH_SHORT).show()
        render()
    }

    private fun updateWidgetsAppearance() {
        ScheduleWidgetProvider.requestRefresh(this)
    }

    private fun requestWidgetPin() {
        val manager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, ScheduleWidgetProvider::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 26 && manager.isRequestPinAppWidgetSupported) {
            val ok = manager.requestPinAppWidget(provider, null, null)
            Toast.makeText(this, if (ok) "Подтверди добавление на главный экран" else "Не удалось открыть добавление виджета", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, "Добавь OGU Glass через раздел «Виджеты» на главном экране.", Toast.LENGTH_LONG).show()
        }
    }

    private fun refreshSchedule() {
        statusOrCreate("Загружаем расписание с сайта ОГУ…")
        ScheduleWidgetProvider.refresh(this) { result ->
            runOnUiThread {
                if (result.isSuccess) {
                    scheduleText = result.getOrThrow()
                    Toast.makeText(this, "Расписание обновлено", Toast.LENGTH_SHORT).show()
                } else {
                    val error = result.exceptionOrNull()?.message ?: "Неизвестная ошибка"
                    Toast.makeText(this, "Не удалось обновить: $error", Toast.LENGTH_LONG).show()
                }
                render()
            }
        }
    }

    private fun statusOrCreate(value: String) {
        if (::status.isInitialized) status.text = value
        else Toast.makeText(this, value, Toast.LENGTH_SHORT).show()
    }

    private fun scheduleEntries(): List<String> =
        scheduleText.split("\n\n").filter { it.isNotBlank() }

    private fun sectionTitle(value: String) = label(value, 19f, accentColor(), true).apply {
        setPadding(dp(1), dp(10), 0, dp(12))
    }

    private fun card(build: LinearLayout.() -> Unit): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(16), dp(17), dp(16))
            background = rounded(cardColor(), 22)
            build()
        }

    private fun inlineButton(parent: LinearLayout, title: String, action: () -> Unit) {
        val button = Button(this).apply {
            text = title
            isAllCaps = false
            textSize = 13f
            setTextColor(Color.WHITE)
            background = rounded(accentColor(), 14)
            setOnClickListener { action() }
        }
        parent.addView(button, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
    }

    private fun actionButton(title: String, action: () -> Unit) {
        val button = Button(this).apply {
            text = title
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.WHITE)
            background = rounded(accentColor(), 16)
            setOnClickListener { action() }
        }
        content.addView(button, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(7)
            bottomMargin = dp(7)
        })
    }

    private fun themeKey() = prefs.getString("app_theme", "graphite").orEmpty()

    private fun themeName() = when (themeKey()) {
        "black" -> "Чёрная"
        "midnight" -> "Полночная синяя"
        "light" -> "Светлая"
        else -> "Графитовая"
    }

    private fun chooseTheme() {
        val names = arrayOf("Графитовая", "Чёрная", "Полночная синяя", "Светлая")
        val keys = arrayOf("graphite", "black", "midnight", "light")
        AlertDialog.Builder(this).setTitle("Тема приложения")
            .setSingleChoiceItems(names, keys.indexOf(themeKey()).coerceAtLeast(0)) { dialog, which ->
                prefs.edit().putString("app_theme", keys[which]).apply()
                dialog.dismiss()
                updateWidgetsAppearance()
                render()
            }.setNegativeButton("Отмена", null).show()
    }

    private fun saveThemeColor(hex: String) {
        prefs.edit().putString("accent_color", hex).apply()
        updateWidgetsAppearance()
        render()
        Toast.makeText(this, "Цвет сохранён", Toast.LENGTH_SHORT).show()
    }

    private fun accentColor(): Int = runCatching {
        Color.parseColor(prefs.getString("accent_color", "#8B7CFF"))
    }.getOrDefault(0xFF8B7CFF.toInt())

    private fun screenColor(): Int = when (themeKey()) {
        "black" -> 0xFF050608.toInt()
        "midnight" -> 0xFF0A1424.toInt()
        "light" -> 0xFFF2F4F8.toInt()
        else -> 0xFF090A0E.toInt()
    }

    private fun primaryTextColor(): Int =
        if (themeKey() == "light") 0xFF171923.toInt() else Color.WHITE

    private fun secondaryTextColor(): Int =
        if (themeKey() == "light") 0xFF515767.toInt() else 0xFFB8BBC8.toInt()

    private fun cardColor(): Int = when (themeKey()) {
        "black" -> 0xFF111217.toInt()
        "midnight" -> 0xFF15243A.toInt()
        "light" -> 0xFFFFFFFF.toInt()
        else -> when (prefs.getString("glass_style", "graphite")) {
            "silver" -> 0xFF292D36.toInt()
            else -> 0xFF1D2029.toInt()
        }
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean) =
        TextView(this).apply {
            text = value
            textSize = size * 1.16f
            includeFontPadding = true
            val resolvedColor = when (color) {
                Color.WHITE -> primaryTextColor()
                0xFFB8BBC8.toInt(), 0xFF9B9DAA.toInt(), 0xFF9295A3.toInt(),
                0xFFB9BAC7.toInt(), 0xFF9FA4B5.toInt() -> secondaryTextColor()
                0xFFD0D1D9.toInt() -> if (themeKey() == "light") 0xFF343A46.toInt() else color
                else -> color
            }
            setTextColor(resolvedColor)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.START
        }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), if (themeKey() == "light") 0x22000000 else 0x22FFFFFF)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}