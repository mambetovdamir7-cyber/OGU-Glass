package ru.oguglass.widget

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ScheduleRepository {
    private const val BASE = "https://osu.ru/pages/schedule/"
    private const val GROUP_NAME = "26Гео(б)ОМВТ"

    private fun request(params: Map<String, String>): String {
        val query = params.entries.joinToString("&") {
            URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
        }
        val connection = (URL("$BASE?$query").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("User-Agent", "OGU-Glass-Android/0.1")
        }
        return try {
            val bytes = connection.inputStream.use { it.readBytes() }
            val candidates = listOf("UTF-8", "windows-1251", "KOI8-R")
            candidates.firstNotNullOfOrNull { charset ->
                try { String(bytes, Charset.forName(charset)) } catch (_: Exception) { null }
            } ?: bytes.toString(Charsets.UTF_8)
        } finally { connection.disconnect() }
    }

    private fun listFrom(response: String): JSONArray {
        val s = response.trim()
        if (s.startsWith("[")) return JSONArray(s)
        return JSONObject(s).optJSONArray("list") ?: JSONArray()
    }
    private fun params(vararg pairs: Pair<String, String>) = mapOf("bot" to "1") + pairs.toMap()

    fun loadForWidget(): String {
        val faculties = listFrom(request(params("who" to "1", "request" to "facult")))
        var facultyId: String? = null
        for (i in 0 until faculties.length()) {
            val item = faculties.optJSONObject(i) ?: continue
            val label = item.optString("title") + " " + item.optString("name")
            if (label.contains("наук о Земле", true)) { facultyId = item.optString("id"); break }
        }
        val fid = facultyId?.takeIf { it.isNotBlank() } ?: return "Институт наук о Земле не найден в справочнике ОГУ."
        val potoks = listFrom(request(params("facult" to fid)))
        var potokId: String? = null
        for (i in 0 until potoks.length()) {
            val item = potoks.optJSONObject(i) ?: continue
            if (item.optString("name").contains("1 курс", true)) { potokId = item.optString("id"); break }
        }
        val pid = potokId?.takeIf { it.isNotBlank() } ?: return "Поток 1 курса не найден."
        val groups = listFrom(request(params("facult" to fid, "potok" to pid)))
        var groupId: String? = null
        for (i in 0 until groups.length()) {
            val item = groups.optJSONObject(i) ?: continue
            if (item.optString("name").equals(GROUP_NAME, true)) { groupId = item.optString("id"); break }
        }
        val gid = groupId?.takeIf { it.isNotBlank() } ?: return "Группа $GROUP_NAME не найдена в текущем списке ОГУ."
        val lessons = JSONArray(request(params("group" to gid)).trim())
        val parser = SimpleDateFormat("dd-MMM-yy", Locale.US)
        val now = Date()
        val upcoming = mutableListOf<Pair<Date, JSONObject>>()
        for (i in 0 until lessons.length()) {
            val lesson = lessons.optJSONObject(i) ?: continue
            val date = try { parser.parse(lesson.optString("DAY")) } catch (_: Exception) { null } ?: continue
            if (date.time >= now.time - 86400000L) upcoming.add(date to lesson)
        }
        upcoming.sortWith(compareBy<Pair<Date, JSONObject>> { it.first }.thenBy { it.second.optString("DESCRIPTION") })
        if (upcoming.isEmpty()) return "На ближайшие дни занятий в источнике ОГУ не найдено."
        val dateFmt = SimpleDateFormat("EEE, d MMM", Locale("ru"))
        return upcoming.take(4).joinToString("\n\n") { (date, lesson) ->
            val room = lesson.optString("AUD_ALL_LPAD").ifBlank { lesson.optString("AUD_ALL") }
            buildString {
                append(dateFmt.format(date)).append(" · ").append(lesson.optString("DESCRIPTION", "Время уточняется"))
                append("\n").append(lesson.optString("NAMESUBJ", "Занятие"))
                lesson.optString("FIO_SOKR").takeIf { it.isNotBlank() }?.let { append("\n").append(it) }
                if (room.isNotBlank()) append(" · ауд. ").append(room)
            }
        }
    }
}