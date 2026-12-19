package ru.oguglass.widget

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ScheduleRepository {
    private const val BASE = "https://www.osu.ru/pages/schedule/"
    private const val GROUP_NAME = "26Гео(б)ОМВТ"

    data class Option(val id: String, val name: String)

    fun getFaculties(): List<Option> =
        records(api("who" to "1", "request" to "facult"))
            .mapNotNull { item ->
                val optionId = id(item)
                val name = text(item, "name", "title", "full_name")
                if (optionId.isBlank() || name.isBlank()) null else Option(optionId, name)
            }.distinctBy { it.id }.sortedBy { it.name.lowercase(Locale("ru")) }

    fun getCourses(facultyId: String): List<Option> =
        records(api("facult" to facultyId)).mapNotNull { item ->
            val optionId = id(item)
            val name = text(item, "name", "title")
            if (optionId.isBlank() || name.isBlank()) null else Option(optionId, name)
        }.distinctBy { it.id }.sortedBy { it.name }

    fun getGroups(facultyId: String, courseId: String): List<Option> =
        records(api("facult" to facultyId, "potok" to courseId)).mapNotNull { item ->
            val optionId = id(item)
            val name = text(item, "name", "title")
            if (optionId.isBlank() || name.isBlank()) null else Option(optionId, name)
        }.distinctBy { it.id }.sortedBy { it.name }

    private fun request(params: Map<String, String>): String {
        val query = params.entries.joinToString("&") {
            URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
        }
        val connection = (URL("$BASE?$query").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("User-Agent", "OGU-Glass-Android/0.3")
            setRequestProperty("Accept", "application/json, text/plain, */*")
            setRequestProperty("Accept-Language", "ru-RU,ru;q=0.9,en;q=0.7")
            setRequestProperty("Referer", BASE)
            instanceFollowRedirects = true
        }
        return try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
            if (status !in 200..299) {
                throw IllegalStateException("Сервис ОГУ ответил кодом $status")
            }
            val declared = connection.contentType
                ?.substringAfter("charset=", "")
                ?.substringBefore(";")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
            val candidates = (listOf("UTF-8") + listOfNotNull(declared) +
                listOf("windows-1251", "KOI8-R")).distinct().mapNotNull { name ->
                runCatching { name to String(bytes, Charset.forName(name)) }.getOrNull()
            }
            candidates.maxByOrNull { (_, value) ->
                val cyrillic = value.count { it in '\u0400'..'\u04FF' }
                val replacementCount = value.count { it == '\uFFFD' }
                cyrillic * 3 - replacementCount * 20
            }?.second ?: bytes.toString(Charsets.UTF_8)
        } finally {
            connection.disconnect()
        }
    }

    private fun parseRoot(raw: String): Any {
        var clean = raw.trim().removePrefix("\uFEFF")
        clean = clean.replace(Regex("^\\s*[A-Za-z_$][A-Za-z0-9_$]*\\s*\\("), "")
            .removeSuffix(");").trim()
        val parsed = runCatching { JSONTokener(clean).nextValue() }.getOrNull()
        if (parsed != null) {
            if (parsed is String && parsed.trim().let { it.startsWith("{") || it.startsWith("[") }) {
                return parseRoot(parsed)
            }
            return parsed
        }
        val fixed = clean
            .replace(Regex("([{,]\\s*)([A-Za-z0-9_-]+)\\s*:"), """$1"$2":""")
            .replace(Regex(",(\\s*[}\\]])"), "$1")
        return runCatching { JSONTokener(fixed).nextValue() }.getOrElse {
            val preview = clean.take(100).replace(Regex("\\s+"), " ")
            throw IllegalStateException("Сайт ОГУ вернул неожиданный ответ: $preview")
        }
    }

    private fun records(raw: String): List<JSONObject> {
        val root = parseRoot(raw)
        if (root is JSONArray) {
            return (0 until root.length()).mapNotNull { root.optJSONObject(it) }
        }
        if (root is String) return records(root)
        if (root !is JSONObject) throw IllegalStateException("Сервис ОГУ вернул пустой или неизвестный ответ.")
        for (key in listOf("list", "data", "items", "result", "groups", "facult", "potok", "response")) {
            val value = root.opt(key)
            val array = when (value) {
                is JSONArray -> value
                is String -> runCatching { parseRoot(value) as? JSONArray }.getOrNull()
                is JSONObject -> {
                    val nested = runCatching { records(value.toString()) }.getOrNull()
                    if (!nested.isNullOrEmpty()) return nested
                    null
                }
                else -> null
            }
            if (array != null) return (0 until array.length()).mapNotNull { array.optJSONObject(it) }
        }
        // Schedule endpoints may return a single lesson or a dictionary keyed by record ID.
        if (root.has("DAY") || root.has("NAMESUBJ")) return listOf(root)
        val result = mutableListOf<JSONObject>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            when (val value = root.opt(key)) {
                is JSONObject -> {
                    val item = JSONObject(value.toString())
                    if (!item.has("id") && !item.has("ID")) item.put("id", key)
                    result.add(item)
                }
                is String, is Number -> result.add(JSONObject().put("id", key).put("name", value.toString()))
            }
        }
        if (result.isEmpty()) throw IllegalStateException("Не удалось прочитать справочник ОГУ.")
        return result
    }

    private fun text(item: JSONObject, vararg keys: String): String =
        keys.firstNotNullOfOrNull { key ->
            item.optString(key).takeIf { it.isNotBlank() && it != "null" }
        } ?: ""

    private fun id(item: JSONObject): String =
        text(item, "id", "ID", "value", "facult", "potok", "group")

    private fun normalize(value: String): String =
        value.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }

    private fun api(vararg pairs: Pair<String, String>): String =
        request(mapOf("bot" to "1") + pairs.toMap())

    private fun parseLessonDate(value: String): Date? {
        val patterns = listOf("dd-MMM-yy", "dd.MM.yyyy", "yyyy-MM-dd", "dd-MMM-yyyy")
        for (pattern in patterns) {
            try {
                return SimpleDateFormat(pattern, if (pattern.contains("MMM")) Locale.US else Locale.getDefault())
                    .apply { isLenient = false }.parse(value)
            } catch (_: Exception) { }
        }
        return null
    }

    private fun timeSort(value: String): Int {
        val match = Regex("(\\d{1,2}):(\\d{2})").find(value) ?: return Int.MAX_VALUE
        return match.groupValues[1].toInt() * 60 + match.groupValues[2].toInt()
    }


    fun loadForWidget(): String {
        val faculty = getFaculties().firstOrNull {
            val label = normalize(it.name)
            label.contains(normalize("ИНоЗем")) ||
                label.contains(normalize("Институт наук о Земле")) ||
                label.contains(normalize("Институт наук о Земли"))
        } ?: throw IllegalStateException("ИНоЗем не найден в справочнике ОГУ.")
        val course = getCourses(faculty.id).firstOrNull {
            val label = normalize(it.name)
            label.contains("1курс") || label.contains("первыйкурс")
        } ?: throw IllegalStateException("Первый курс не найден в справочнике ОГУ.")
        val group = getGroups(faculty.id, course.id).firstOrNull {
            normalize(it.name).contains(normalize(GROUP_NAME))
        } ?: throw IllegalStateException("Группа $GROUP_NAME не найдена в списке ОГУ.")
        return loadForWidget(faculty.id, course.id, group.id)
    }

    fun loadForWidget(facultyId: String, courseId: String, groupId: String): String {
        val lessons = records(api("group" to groupId))
        val now = System.currentTimeMillis()
        val upcoming = lessons.mapNotNull { lesson ->
            val date = parseLessonDate(text(lesson, "DAY", "day")) ?: return@mapNotNull null
            if (date.time < now - 86_400_000L) return@mapNotNull null
            Triple(date, lesson, timeSort(text(lesson, "DESCRIPTION", "TIME")))
        }.sortedWith(compareBy<Triple<Date, JSONObject, Int>> { it.first }.thenBy { it.third })

        if (upcoming.isEmpty()) return "На ближайшие дни занятий в официальном расписании не найдено."
        val dateFormat = SimpleDateFormat("EEEE, d MMMM", Locale("ru"))
        return upcoming.take(30).joinToString("\n\n") { (date, lesson, _) ->
            val time = text(lesson, "DESCRIPTION").ifBlank { "Время уточняется" }
            val subject = text(lesson, "NAMESUBJ", "SHORT_NAME_SUB").ifBlank { "Занятие" }
            val teacher = text(lesson, "FIO_SOKR", "FIO")
            val room = text(lesson, "AUD_ALL_LPAD", "AUD_ALL")
            buildString {
                append(dateFormat.format(date)).append(" · ").append(time)
                append("\n").append(subject)
                if (teacher.isNotBlank()) append("\n").append(teacher)
                if (room.isNotBlank()) append(" · ауд. ").append(room)
            }
        }
    }

}