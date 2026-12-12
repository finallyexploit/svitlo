package dev.svitlo

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Минимальный HTTP-клиент и обратное геокодирование. */
object Geo {
    private const val UA = "SvitloWidget/1.0 (personal widget; Android)"

    data class PostalAddress(
        val display: String,
        val city: String,
        val street: String,
        val house: String
    )

    fun reverseGeocode(lat: Double, lon: Double): PostalAddress? {
        val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&accept-language=uk" +
            "&zoom=18&addressdetails=1&lat=$lat&lon=$lon"
        val body = get(url) ?: return null
        val root = JSONObject(body)
        val address = root.optJSONObject("address") ?: return null
        val street = address.optString("road")
            .ifBlank { address.optString("pedestrian") }
            .ifBlank { address.optString("residential") }
        val city = address.optString("city")
            .ifBlank { address.optString("town") }
            .ifBlank { address.optString("village") }
            .ifBlank { address.optString("municipality") }
        val house = address.optString("house_number")
        if (street.isBlank() || city.isBlank()) return null
        val display = listOf(street, house).filter { it.isNotBlank() }.joinToString(", ")
        return PostalAddress(display.ifBlank { city }, city, street, house)
    }

    fun get(url: String, timeoutMs: Int = 15000): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Accept-Language", "uk")
            }
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
