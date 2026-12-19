package com.arko.ultronai.net

import org.json.JSONObject
import java.net.URLEncoder

data class Place(val name: String, val lat: Double, val lon: Double)

/** Weather from Open-Meteo (no API key). Values are in metric units as returned: °C, km/h, hPa, mm. */
object Weather {
    fun geocode(query: String): List<Place> {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val j = JSONObject(Net.httpGet("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=6&language=en&format=json"))
        val arr = j.optJSONArray("results") ?: return emptyList()
        val out = ArrayList<Place>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val parts = ArrayList<String>()
            parts.add(o.optString("name"))
            val admin = o.optString("admin1", "")
            if (admin.isNotEmpty() && admin != o.optString("name")) parts.add(admin)
            val country = o.optString("country", "")
            if (country.isNotEmpty()) parts.add(country)
            out.add(Place(parts.joinToString(", "), o.getDouble("latitude"), o.getDouble("longitude")))
        }
        return out
    }

    fun fetch(p: Place): JSONObject {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${p.lat}&longitude=${p.lon}" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,cloud_cover,surface_pressure,wind_speed_10m,wind_direction_10m,wind_gusts_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,sunrise,sunset,uv_index_max" +
            "&timezone=auto&forecast_days=7"
        return JSONObject(Net.httpGet(url))
    }

    fun describe(code: Int): String = when (code) {
        0 -> "Clear sky"
        1 -> "Mainly clear"
        2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing drizzle"
        61 -> "Light rain"
        63 -> "Rain"
        65 -> "Heavy rain"
        66, 67 -> "Freezing rain"
        71, 73, 75 -> "Snow"
        77 -> "Snow grains"
        80, 81, 82 -> "Rain showers"
        85, 86 -> "Snow showers"
        95 -> "Thunderstorm"
        96, 99 -> "Thunderstorm with hail"
        else -> "Unknown conditions"
    }

    fun compass(deg: Double): String {
        val dirs = listOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")
        val i = ((deg % 360 + 360) % 360 / 22.5 + 0.5).toInt() % 16
        return dirs[i]
    }
}
