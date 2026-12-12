package dev.svitlo

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

data class PowerWindow(val startMin: Int, val endMin: Int)

data class PowerSchedule(
    val date: LocalDate,
    val updated: String,
    val active: Boolean,
    val windows: Map<String, List<PowerWindow>>,
    val fetchedAt: Long
)

data class PowerStatus(
    val queue: String,
    val on: Boolean?,
    val changedAtMinute: Int,
    val windows: List<PowerWindow>,
    val date: LocalDate?,
    val updated: String,
    val hasData: Boolean
)

/** Поиск подочереди по адресу в официальном файле сопоставления. */
object PowerDb {
    @Volatile
    private var rows: JSONArray? = null

    private val STREET_TYPES = listOf(
        "вулиця", "вул", "улица", "ул", "проспект", "просп", "провулок", "пров",
        "площа", "майдан", "шосе", "бульвар", "бул"
    )

    fun load(context: Context): JSONArray {
        rows?.let { return it }
        val data = try {
            val raw = context.assets.open("power_addresses.json").bufferedReader().use { it.readText() }
            JSONObject(raw).optJSONArray("rows") ?: JSONArray()
        } catch (_: Throwable) {
            JSONArray()
        }
        rows = data
        return data
    }

    fun normStreet(value: String): String {
        var s = value.lowercase(Locale.ROOT).replace(".", " ")
        for (type in STREET_TYPES) {
            s = s.replace(Regex("(^|\\s)$type(\\s|$)"), " ")
        }
        s = s.replace(Regex("[^0-9a-zа-яіїєґё]+"), " ")
        return s.trim().replace(Regex("\\s+"), " ")
    }

    fun normHouse(value: String): String =
        value.lowercase(Locale.ROOT).replace(" ", "").replace("‑", "-").trim()

    fun lookup(context: Context, city: String, street: String, house: String): Pair<String, Boolean>? {
        val array = load(context)
        if (array.length() == 0 || street.isBlank()) return null
        val cityKey = city.lowercase(Locale.ROOT).trim()
        val streetKey = normStreet(street)
        val houseKey = normHouse(house)

        val matches = ArrayList<JSONObject>()
        for (i in 0 until array.length()) {
            val row = array.optJSONObject(i) ?: continue
            if (row.optString("c").lowercase(Locale.ROOT).trim() != cityKey) continue
            if (normStreet(row.optString("s")) != streetKey) continue
            matches.add(row)
        }
        if (matches.isEmpty()) return null

        for (row in matches) {
            val houses = row.optString("h").split(",").map { normHouse(it) }
            if (houseKey.isNotEmpty() && houses.contains(houseKey)) return row.optString("q") to true
        }
        if (matches.size == 1) return matches[0].optString("q") to false
        return null
    }

    fun queuesForStreet(context: Context, city: String, street: String): List<String> {
        val array = load(context)
        val cityKey = city.lowercase(Locale.ROOT).trim()
        val streetKey = normStreet(street)
        val out = ArrayList<String>()
        for (i in 0 until array.length()) {
            val row = array.optJSONObject(i) ?: continue
            if (row.optString("c").lowercase(Locale.ROOT).trim() != cityKey) continue
            if (normStreet(row.optString("s")) != streetKey) continue
            val queue = row.optString("q")
            if (queue.isNotEmpty() && !out.contains(queue)) out.add(queue)
        }
        return out
    }
}

object PowerRepo {
    private const val BASE = "https://hoe.com.ua"
    private const val CACHE_KEY = "power_schedule_json"
    private const val CACHE_TS = "power_schedule_ts"
    private const val REFRESH_MS = 30 * 60 * 1000L

    private val MONTHS = mapOf(
        "sichnja" to 1, "ljutogo" to 2, "bereznja" to 3, "kvitnja" to 4,
        "travnja" to 5, "chernja" to 6, "lipnja" to 7, "serpnja" to 8,
        "veresnja" to 9, "zhovtnja" to 10, "lystopada" to 11, "grudnja" to 12
    )

    fun cached(context: Context): PowerSchedule? {
        val raw = Prefs.sp(context).getString(CACHE_KEY, null) ?: return null
        return fromJson(raw)
    }

    fun isStale(context: Context): Boolean {
        val ts = Prefs.sp(context).getLong(CACHE_TS, 0L)
        return System.currentTimeMillis() - ts > REFRESH_MS
    }

    fun schedule(context: Context, force: Boolean = false): PowerSchedule? {
        val cachedValue = cached(context)
        if (!force && cachedValue != null && !isStale(context)) return cachedValue
        val fresh = try {
            fetch(context)
        } catch (_: Throwable) {
            null
        }
        return fresh ?: cachedValue
    }

    private fun fetch(context: Context): PowerSchedule? {
        val home = Geo.get("$BASE/") ?: return null
        val today = LocalDate.now()
        val links = Regex("""/post/prognoz-gpv-na-(\d{1,2})-([a-z]+)\.html""")
            .findAll(home)
            .mapNotNull { match ->
                val day = match.groupValues[1].toIntOrNull() ?: return@mapNotNull null
                val month = MONTHS[match.groupValues[2]] ?: return@mapNotNull null
                var year = today.year
                if (month == 12 && today.monthValue == 1) year -= 1
                if (month == 1 && today.monthValue == 12) year += 1
                val date = runCatching { LocalDate.of(year, month, day) }.getOrNull()
                if (date == null) null else date to match.value
            }
            .distinctBy { it.second }
            .toList()
        if (links.isEmpty()) return null

        val ordered = links.sortedBy {
            when (it.first) {
                today -> 0
                today.plusDays(1) -> 1
                else -> 2
            }
        }
        for ((date, path) in ordered.take(3)) {
            val html = Geo.get(BASE + path, 20000) ?: continue
            val parsed = parse(html, date) ?: continue
            save(context, parsed)
            return parsed
        }
        return null
    }

    fun parse(html: String, date: LocalDate): PowerSchedule? {
        val text = html
            .replace(Regex("<script.*?</script>", RegexOption.DOT_MATCHES_ALL), " ")
            .replace(Regex("<style.*?</style>", RegexOption.DOT_MATCHES_ALL), " ")
            .replace(Regex("<[^>]+>"), "\n")
            .let { unescape(it) }

        val start = text.indexOf("За розпорядженням")
        if (start < 0) return null
        val tail = text.substring(start)
        val end = tail.indexOf("Зверніть увагу").let { if (it < 0) minOf(tail.length, 4000) else it }
        val block = tail.substring(0, end)

        val updated = Regex("""оновлення\s+(\d{1,2}:\d{2})""", RegexOption.IGNORE_CASE)
            .find(block)?.groupValues?.get(1) ?: ""

        if (Regex("не застосов", RegexOption.IGNORE_CASE).containsMatchIn(block)) {
            return PowerSchedule(date, updated, false, emptyMap(), System.currentTimeMillis())
        }

        val windows = HashMap<String, MutableList<PowerWindow>>()
        Regex("""Підчерга\s+(\d\.\d)\s*[–—-]\s*([^.]+)\.""", RegexOption.IGNORE_CASE)
            .findAll(block)
            .forEach { match ->
                val queue = match.groupValues[1]
                val ranges = Regex("""(\d{1,2}):(\d{2})\s*[-–—]\s*(\d{1,2}):(\d{2})""")
                    .findAll(match.groupValues[2])
                    .mapNotNull { range ->
                        val h1 = range.groupValues[1].toIntOrNull() ?: return@mapNotNull null
                        val m1 = range.groupValues[2].toIntOrNull() ?: return@mapNotNull null
                        val h2 = range.groupValues[3].toIntOrNull() ?: return@mapNotNull null
                        val m2 = range.groupValues[4].toIntOrNull() ?: return@mapNotNull null
                        val startMin = h1 * 60 + m1
                        val endMin = h2 * 60 + m2
                        if (endMin > startMin) PowerWindow(startMin, endMin) else null
                    }
                    .toList()
                if (ranges.isNotEmpty()) windows.getOrPut(queue) { ArrayList() }.addAll(ranges)
            }

        return PowerSchedule(date, updated, true, windows, System.currentTimeMillis())
    }

    private fun unescape(value: String): String = value
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    private fun save(context: Context, schedule: PowerSchedule) {
        Prefs.sp(context).edit()
            .putString(CACHE_KEY, toJson(schedule).toString())
            .putLong(CACHE_TS, schedule.fetchedAt)
            .apply()
    }

    private fun toJson(schedule: PowerSchedule): JSONObject {
        val windows = JSONObject()
        schedule.windows.forEach { (queue, list) ->
            val array = JSONArray()
            list.forEach { array.put(JSONArray().put(it.startMin).put(it.endMin)) }
            windows.put(queue, array)
        }
        return JSONObject()
            .put("date", schedule.date.toString())
            .put("updated", schedule.updated)
            .put("active", schedule.active)
            .put("windows", windows)
            .put("ts", schedule.fetchedAt)
    }

    private fun fromJson(raw: String): PowerSchedule? = try {
        val json = JSONObject(raw)
        val windows = HashMap<String, List<PowerWindow>>()
        val winJson = json.optJSONObject("windows")
        winJson?.keys()?.forEach { queue ->
            val list = ArrayList<PowerWindow>()
            val array = winJson.optJSONArray(queue)
            for (i in 0 until (array?.length() ?: 0)) {
                val pair = array!!.getJSONArray(i)
                list.add(PowerWindow(pair.getInt(0), pair.getInt(1)))
            }
            windows[queue] = list
        }
        PowerSchedule(
            date = LocalDate.parse(json.getString("date")),
            updated = json.optString("updated"),
            active = json.optBoolean("active", true),
            windows = windows,
            fetchedAt = json.optLong("ts")
        )
    } catch (_: Throwable) {
        null
    }

    fun status(context: Context, queue: String, now: LocalDateTime = LocalDateTime.now()): PowerStatus {
        val schedule = schedule(context) ?: return PowerStatus(queue, null, 0, emptyList(), null, "", false)
        if (schedule.date != now.toLocalDate()) {
            return PowerStatus(queue, null, 0, emptyList(), schedule.date, schedule.updated, false)
        }
        if (!schedule.active) {
            return PowerStatus(queue, true, 1440, emptyList(), schedule.date, schedule.updated, true)
        }
        val windows = schedule.windows[queue] ?: emptyList()
        val minute = now.hour * 60 + now.minute
        val current = windows.firstOrNull { minute >= it.startMin && minute < it.endMin }
        if (current != null) {
            return PowerStatus(queue, false, current.endMin, windows, schedule.date, schedule.updated, true)
        }
        val next = windows.firstOrNull { it.startMin > minute }
        return PowerStatus(queue, true, next?.startMin ?: 1440, windows, schedule.date, schedule.updated, true)
    }
}
