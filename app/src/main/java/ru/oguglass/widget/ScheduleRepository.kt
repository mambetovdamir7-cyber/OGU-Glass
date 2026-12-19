package ru.oguglass.widget

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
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
            setRequestProperty("User-Agent", "OGU-Glass-Android/0.2")
            setRequestProperty("Accept", "application/json, text/plain, */*")
        }
        return try {
            val bytes = connection.inputStream.use { it.readBytes() }
            // Prefer UTF-8 only when the byte sequence is strictly valid.
            // Charset scoring by Cyrillic character count misclassifies UTF-8 as CP1251.
            val utf8 = try {
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(java.nio.ByteBuffer.wrap(bytes)).toString()
            } catch (_: Exception) { null }
            if (utf8 != null) return utf8

            val declared = connection.contentType
                ?.substringAfter("charset=", "")
                ?.substringBefore(";")
                ?.trim()
                ?.takeIf { it.isNotBlank() && !it.equals("UTF-8", true) }
            val candidates = listOfNotNull(declared, "windows-1251", "KOI8-R").distinct()
            candidates.firstNotNullOfOrNull { name ->
                try { String(bytes, Charset.forName(name)) } catch (_: Exception) { null }
            } ?: bytes.toString(Charsets.UTF_8)
        } finally {
            connection.disconnect()
        }
    }

    // The OGU directory has used different field names in different responses.
    // Read all textual fields instead of assuming only "title" and "name".
    private fun collectText(value: Any?, out: MutableList<String>) {
        when (value) {
            is JSONObject -> {
                val keys = value.keys()
                while (keys.hasNext()) collectText(value.opt(keys.next()), out)
            }
            is JSONArray -> for (i in 0 until value.length()) collectText(value.opt(i), out)
            is String -> if (value.isNotBlank()) out.add(value)
            is Number, is Boolean -> out.add(value.toString())
        }
    }

    private fun itemText(item: JSONObject): String {
        val keys = listOf(
            "name", "NAME", "title", "TITLE", "label", "LABEL", "text", "TEXT",
            "fullname", "FULLNAME", "full_name", "NAME_FULL", "facult_name",
            "FACULT_NAME", "nazv", "NAZV"
        )
        val values = keys.mapNotNull { key ->
            item.opt(key)?.takeIf { it is String } as? String
        }.filter { it.isNotBlank() }
        if (values.isNotEmpty()) return values.joinToString(" ")
        val fallback = mutableListOf<String>()
        collectText(item, fallback)
        return fallback.filterNot { it.contains("filial", true) || it.contains("mode", true) ||
            it.contains("request", true) || it.contains("bot") }.joinToString(" ")
    }

    private fun normalized(value: String): String =
        value.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }

    private fun itemId(item: JSONObject): String {
        val keys = listOf("id", "ID", "facult", "FACULT", "potok", "POTOK", "group", "GROUP", "value")
        for (key in keys) {
            val value = item.optString(key).trim()
            if (value.isNotBlank() && value != "null") return value
        }
        return ""
    }

    private fun listFrom(response: String): JSONArray {
        val s = response.trim().removePrefix("\uFEFF")
        if (s.startsWith("[")) return JSONArray(s)
        if (!s.startsWith("{")) throw IllegalStateException("Сервис ОГУ вернул неожиданный ответ.")
        val obj = JSONObject(s)
        for (key in listOf("list", "data", "items", "result", "facult", "potok", "groups")) {
            val array = obj.optJSONArray(key)
            if (array != null) return array
        }
        // Some directory responses are objects keyed by record ID.
        val values = JSONArray()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = obj.opt(key)
            when (value) {
                is JSONObject -> {
                    if (value.has("id") || value.has("ID")) values.put(value)
                    else {
                        val copy = JSONObject(value.toString())
                        copy.put("id", key)
                        values.put(copy)
                    }
                }
                is String -> values.put(JSONObject().put("id", key).put("name", value))
                is Number -> values.put(JSONObject().put("id", key).put("name", value.toString()))
            }
        }
        if (values.length() > 0) return values
        throw IllegalStateException("Не удалось прочитать справочник ОГУ.")
    }

    private fun params(vararg pairs: Pair<String, String>) = mapOf("bot" to "1") + pairs.toMap()

    fun loadForWidget(): String {
        val faculties = listFrom(request(params("who" to "1", "request" to "facult")))
        var facultyId = ""
        val facultyNames = mutableListOf<String>()
        for (i in 0 until faculties.length()) {
            val item = faculties.optJSONObject(i) ?: continue
            val label = itemText(item)
            facultyNames.add(label)
            val normalizedLabel = normalized(label)
            if (normalizedLabel.contains("земл") &&
                (normalizedLabel.contains("наук") || normalizedLabel.contains("институт"))) {
                facultyId = itemId(item)
                if (facultyId.isNotBlank()) break
            }
        }
        if (facultyId.isBlank()) {
            return "Не удалось определить институт в справочнике ОГУ. Проверь подключение и попробуй обновить расписание позже."
        }

        val potoks = listFrom(request(params("facult" to facultyId)))
        var potokId = ""
        for (i in 0 until potoks.length()) {
            val item = potoks.optJSONObject(i) ?: continue
            val label = normalized(itemText(item))
            if ((label.contains("1курс") || label.contains("первыйкурс")) &&
                itemId(item).isNotBlank()) {
                potokId = itemId(item)
                break
            }
        }
        if (potokId.isBlank()) return "Поток 1 курса не найден в справочнике ОГУ."

        val groups = listFrom(request(params("facult" to facultyId, "potok" to potokId)))
        val wantedGroup = normalized(GROUP_NAME)
        var groupId = ""
        for (i in 0 until groups.length()) {
            val item = groups.optJSONObject(i) ?: continue
            val names = normalized(itemText(item))
            if (names.contains(wantedGroup) && itemId(item).isNotBlank()) {
                groupId = itemId(item)
                break
            }
        }
        if (groupId.isBlank()) return "Группа $GROUP_NAME не найдена в списке 1 курса ОГУ."

        val lessonResponse = request(params("group" to groupId)).trim()
        val lessons = if (lessonResponse.startsWith("[")) JSONArray(lessonResponse)
            else listFrom(lessonResponse)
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