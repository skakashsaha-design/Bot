package com.arko.ultronai.screens

import android.net.Uri
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.arko.ultronai.MainActivity
import com.arko.ultronai.UltronApp
import com.arko.ultronai.net.Calc
import com.arko.ultronai.net.Net
import com.arko.ultronai.net.Place
import com.arko.ultronai.net.Units
import com.arko.ultronai.net.Weather
import com.arko.ultronai.ui.FormScreen
import com.arko.ultronai.ui.Pal
import com.arko.ultronai.ui.Screen
import com.arko.ultronai.ui.WRAP
import com.arko.ultronai.ui.btn
import com.arko.ultronai.ui.button
import com.arko.ultronai.ui.card
import com.arko.ultronai.ui.choose
import com.arko.ultronai.ui.choiceRow
import com.arko.ultronai.ui.confirm
import com.arko.ultronai.ui.dp
import com.arko.ultronai.ui.edit
import com.arko.ultronai.ui.fmtTime
import com.arko.ultronai.ui.hbox
import com.arko.ultronai.ui.heading
import com.arko.ultronai.ui.lp
import com.arko.ultronai.ui.m
import com.arko.ultronai.ui.note
import com.arko.ultronai.ui.promptText
import com.arko.ultronai.ui.toast
import com.arko.ultronai.ui.tv
import com.arko.ultronai.ui.vbox
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale

class ToolsScreen(host: MainActivity) : Screen(host) {
    override val title = "Tools"
    override fun build(): View {
        val sv = ScrollView(host)
        val b = host.vbox()
        b.setPadding(host.dp(16), host.dp(8), host.dp(16), host.dp(24))
        sv.addView(b)
        b.note("Each tool shows what it needs. Nothing here runs without you tapping it.")
        b.choiceRow("Weather", "Needs internet (Open-Meteo, no key). Saved copy works offline") { host.push(weatherScreen(host)) }
        b.choiceRow("Calculator", "Fully offline") { host.push(calcScreen(host)) }
        b.choiceRow("Unit converter", "Fully offline") { host.push(convertScreen(host)) }
        b.choiceRow("Maps and directions", "Opens Google Maps or your browser (needs internet)") { host.push(mapsScreen(host)) }
        b.choiceRow("Open a website", "Opens your browser after you confirm") { openSite(host) }
        b.choiceRow("Action history", "What ULTRON launched for you") { host.push(actionsScreen(host)) }
        return sv
    }
}

// ---------- helpers ----------
private fun planAndOpen(host: MainActivity, kind: String, detail: String, uri: Uri) {
    host.confirm("Open another app?", "Planned action:\n$kind\n$detail", "Open") {
        val err = host.openUri(uri)
        host.app.db.logAction(kind, detail, if (err == null) "Launched in another app" else "Failed: $err")
        if (err != null) host.toast(err)
    }
}

private fun openSite(host: MainActivity) {
    host.promptText("Website address", "https://", "https://example.com") { s ->
        var u = s.trim()
        if (u.isNotEmpty() && !u.startsWith("http://") && !u.startsWith("https://")) u = "https://$u"
        val uri = Uri.parse(u)
        if (uri.host.isNullOrEmpty() || !(u.startsWith("https://") || u.startsWith("http://"))) host.toast("That does not look like a web address")
        else planAndOpen(host, "Open website", u, uri)
    }
}

fun actionsScreen(host: MainActivity): Screen = FormScreen(host, "Action history", true) { _, b ->
    b.note("Only actions you confirmed. 'Launched' means the other app was started; ULTRON cannot see what happens there.")
    val rows = host.app.db.actions()
    if (rows.isEmpty()) b.note("No actions yet.")
    for (a in rows) {
        val c = host.card(10)
        c.addView(host.tv(a.kind + " - " + fmtTime(a.ts), 12f, Pal.sub))
        c.addView(host.tv(a.detail, 14f, Pal.text))
        c.addView(host.tv(a.result, 12f, if (a.result.startsWith("Failed")) Pal.danger else Pal.ok))
        b.addView(c, lp().m(host, b = 6))
    }
}

// ---------- calculator ----------
fun calcScreen(host: MainActivity): Screen = FormScreen(host, "Calculator", false) { _, b ->
    b.note("Supports + - * / % ^ ( ) and sqrt, sin, cos, tan, ln, log, abs, pi, e. Angles are in radians.")
    val e = host.edit("e.g. (12.5 + 7) * 3 / 2")
    e.setSingleLine(true)
    val res = host.tv("", 22f, Pal.accent, true)
    fun go() {
        val s = e.text.toString().trim()
        if (s.isNotEmpty()) {
            try {
                res.text = "= " + Calc.format(Calc(s).parse())
                res.setTextColor(Pal.accent)
            } catch (ex: Exception) {
                res.text = ex.message ?: "Invalid expression"
                res.setTextColor(Pal.danger)
            }
        }
    }
    e.setOnEditorActionListener { _, _, _ -> go(); true }
    b.addView(e, lp().m(host, b = 8))
    b.button("Calculate", true) { go() }
    b.addView(res, lp().m(host, t = 8))
}

// ---------- unit converter ----------
fun convertScreen(host: MainActivity): Screen {
    var cat = "Length"
    var from = "km"
    var to = "mi"
    var value = "1"
    return FormScreen(host, "Unit converter", false) { fs, b ->
        b.choiceRow("Category", cat) {
            host.choose("Category", Units.categories.keys.toList()) { i ->
                cat = Units.categories.keys.toList()[i]
                val u = Units.categories[cat]!!.keys.toList()
                from = u[0]; to = u[1]
                fs.refresh()
            }
        }
        val units = Units.categories[cat]!!.keys.toList()
        b.choiceRow("From", from) { host.choose("From", units) { i -> from = units[i]; fs.refresh() } }
        b.choiceRow("To", to) { host.choose("To", units) { i -> to = units[i]; fs.refresh() } }
        val e = host.edit("Value")
        e.setText(value)
        e.inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL or android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
        b.addView(e, lp().m(host, b = 8))
        val res = host.tv("", 22f, Pal.accent, true)
        b.button("Convert", true) {
            value = e.text.toString()
            val v = value.toDoubleOrNull()
            if (v == null) { res.text = "Enter a number"; res.setTextColor(Pal.danger) }
            else {
                res.text = Calc.format(Units.convert(cat, from, to, v)) + " " + to
                res.setTextColor(Pal.accent)
            }
        }
        b.addView(res, lp().m(host, t = 8))
    }
}

// ---------- maps ----------
fun mapsScreen(host: MainActivity): Screen = FormScreen(host, "Maps", false) { _, b ->
    b.note("ULTRON does not read your location and does not contain a map. It opens Google Maps (or your browser) with your search. Needs internet. For offline maps, use Google Maps' own offline feature.")
    val q = host.edit("Place, address or destination")
    q.setSingleLine(true)
    b.addView(q, lp().m(host, b = 8))
    fun need(): String? {
        val s = q.text.toString().trim()
        if (s.isEmpty()) host.toast("Type a place first")
        return if (s.isEmpty()) null else s
    }
    b.button("Search places", true) {
        val s = need()
        if (s != null) planAndOpen(host, "Maps search", s, Uri.parse("https://www.google.com/maps/search/?api=1&query=" + URLEncoder.encode(s, "UTF-8")))
    }
    b.heading("Directions to this destination")
    val modes = listOf("driving", "walking", "bicycling", "transit")
    for (md in modes) {
        b.button(md.replaceFirstChar { it.uppercase() }) {
            val s = need()
            if (s != null) planAndOpen(host, "Maps directions ($md)", s,
                Uri.parse("https://www.google.com/maps/dir/?api=1&destination=" + URLEncoder.encode(s, "UTF-8") + "&travelmode=" + md))
        }
    }
}

// ---------- weather ----------
object WxCache {
    class Cached(val place: Place, val fetchedAt: Long, val data: JSONObject)

    private fun file(app: UltronApp) = File(app.cacheDir2(), "weather.json")

    fun load(app: UltronApp): Cached? {
        return try {
            val f = file(app)
            if (!f.exists()) return null
            val j = JSONObject(f.readText())
            Cached(Place(j.getString("name"), j.getDouble("lat"), j.getDouble("lon")), j.getLong("at"), j.getJSONObject("data"))
        } catch (e: Exception) {
            null
        }
    }

    fun save(app: UltronApp, p: Place, data: JSONObject) {
        try {
            val j = JSONObject()
            j.put("name", p.name); j.put("lat", p.lat); j.put("lon", p.lon)
            j.put("at", System.currentTimeMillis()); j.put("data", data)
            file(app).writeText(j.toString())
        } catch (e: Exception) { }
    }
}

fun weatherScreen(host: MainActivity): Screen = WeatherScreen(host)

private class WeatherScreen(host: MainActivity) : Screen(host) {
    override val title = "Weather"
    private lateinit var out: LinearLayout
    private var cached: WxCache.Cached? = null
    private var live = false
    private var error: String? = null
    private var busy = false

    override fun build(): View {
        val sv = ScrollView(host)
        val b = host.vbox()
        b.setPadding(host.dp(16), host.dp(8), host.dp(16), host.dp(24))
        sv.addView(b)
        val row = host.hbox()
        val e = host.edit("Search a city")
        e.setSingleLine(true)
        row.addView(e, lp(0, WRAP, 1f).m(host, r = 8))
        row.addView(host.btn("Search", true) { search(e.text.toString()) })
        b.addView(row, lp().m(host, b = 8))
        out = host.vbox()
        b.addView(out, lp())
        cached = WxCache.load(host.app)
        render()
        val c = cached
        if (c != null && Net.online(host) && System.currentTimeMillis() - c.fetchedAt > 30 * 60 * 1000L) refresh(c.place)
        return sv
    }

    private fun search(q: String) {
        if (q.isBlank()) return
        if (!Net.online(host)) { host.toast("You are offline"); return }
        busy = true; render()
        Thread {
            try {
                val res = Weather.geocode(q)
                host.runOnUiThread {
                    busy = false; render()
                    if (res.isEmpty()) host.toast("No place found")
                    else host.choose("Choose a place", res.map { it.name }) { i -> refresh(res[i]) }
                }
            } catch (ex: Exception) {
                host.runOnUiThread { busy = false; error = "Search failed: " + (ex.message ?: "error"); render() }
            }
        }.start()
    }

    private fun refresh(p: Place) {
        if (!Net.online(host)) { error = "Offline - showing the saved copy."; render(); return }
        busy = true; error = null; render()
        Thread {
            try {
                val data = Weather.fetch(p)
                WxCache.save(host.app, p, data)
                host.runOnUiThread {
                    cached = WxCache.Cached(p, System.currentTimeMillis(), data)
                    live = true; busy = false; render()
                }
            } catch (ex: Exception) {
                host.runOnUiThread { busy = false; error = "Could not refresh: " + (ex.message ?: "error"); render() }
            }
        }.start()
    }

    private fun render() {
        out.removeAllViews()
        val p = host.app.prefs
        val tu = p.str("u_temp", "C")
        val wu = p.str("u_wind", "km/h")
        val pu = p.str("u_press", "hPa")
        if (busy) out.addView(host.tv("Loading...", 14f, Pal.sub))
        val er = error
        if (er != null) out.addView(host.tv(er, 13f, Pal.danger), lp().m(host, b = 6))
        val c = cached
        if (c == null) {
            out.addView(host.tv("Search for a city to see its weather. Data: Open-Meteo.", 14f, Pal.sub))
            return
        }
        val cur = c.data.optJSONObject("current")
        val daily = c.data.optJSONObject("daily")
        val card = host.card()
        card.addView(host.tv(c.place.name, 17f, Pal.text, true))
        card.addView(host.tv(if (live) "LIVE - updated " + fmtTime(c.fetchedAt) else "SAVED COPY from " + fmtTime(c.fetchedAt), 11f, if (live) Pal.ok else Pal.sub))
        if (cur != null) {
            card.addView(host.tv("Current observation", 12f, Pal.accent, true), lp().m(host, t = 8))
            val t = Units.cToUser(cur.optDouble("temperature_2m"), tu)
            card.addView(host.tv(Math.round(t).toString() + "\u00B0" + tu + "  " + Weather.describe(cur.optInt("weather_code")), 22f, Pal.text, true))
            val feels = Units.cToUser(cur.optDouble("apparent_temperature"), tu)
            card.addView(host.tv("Feels like " + Math.round(feels) + "\u00B0" + tu, 13f, Pal.text))
            card.addView(host.tv("Humidity " + cur.optInt("relative_humidity_2m") + "%   Cloud cover " + cur.optInt("cloud_cover") + "%", 13f, Pal.text))
            card.addView(host.tv("Precipitation " + cur.optDouble("precipitation") + " mm", 13f, Pal.text))
            val pr = Units.hpaToUser(cur.optDouble("surface_pressure"), pu)
            card.addView(host.tv("Pressure " + Calc.format(Math.round(pr * 10) / 10.0) + " " + pu, 13f, Pal.text))
            val ws = Units.kmhToUser(cur.optDouble("wind_speed_10m"), wu)
            val wg = Units.kmhToUser(cur.optDouble("wind_gusts_10m"), wu)
            card.addView(host.tv("Wind " + Math.round(ws) + " " + wu + " " + Weather.compass(cur.optDouble("wind_direction_10m")) + ", gusts " + Math.round(wg) + " " + wu, 13f, Pal.text))
        }
        out.addView(card, lp().m(host, b = 8))
        if (daily != null) {
            val times = daily.optJSONArray("time")
            val codes = daily.optJSONArray("weather_code")
            val mx = daily.optJSONArray("temperature_2m_max")
            val mn = daily.optJSONArray("temperature_2m_min")
            val rp = daily.optJSONArray("precipitation_probability_max")
            val sr = daily.optJSONArray("sunrise")
            val ss = daily.optJSONArray("sunset")
            val uv = daily.optJSONArray("uv_index_max")
            val fc = host.card()
            fc.addView(host.tv("Forecast (predicted, not observed)", 12f, Pal.accent, true))
            if (times != null && codes != null && mx != null && mn != null) {
                val inF = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val outF = SimpleDateFormat("EEE d MMM", Locale.getDefault())
                for (i in 0 until times.length()) {
                    val d = try { outF.format(inF.parse(times.getString(i))!!) } catch (ex: Exception) { times.getString(i) }
                    val hi = Math.round(Units.cToUser(mx.optDouble(i), tu))
                    val lo = Math.round(Units.cToUser(mn.optDouble(i), tu))
                    val rain = if (rp != null && !rp.isNull(i)) "  rain " + rp.optInt(i) + "%" else ""
                    fc.addView(host.tv(d + ": " + hi + "/" + lo + "\u00B0" + tu + "  " + Weather.describe(codes.optInt(i)) + rain, 13f, Pal.text), lp().m(host, t = 4))
                }
            }
            if (sr != null && ss != null && sr.length() > 0 && ss.length() > 0) {
                val a = sr.optString(0).substringAfter('T')
                val z = ss.optString(0).substringAfter('T')
                fc.addView(host.tv("Today: sunrise $a, sunset $z" + (if (uv != null && uv.length() > 0) ", max UV " + uv.optDouble(0) else ""), 12f, Pal.sub), lp().m(host, t = 8))
            }
            out.addView(fc, lp().m(host, b = 8))
        }
        out.addView(host.tv("Not provided here: air quality, hourly forecast, weather alerts, moon phase.", 11f, Pal.sub))
        out.addView(host.btn("Refresh") { refresh(c.place) }, lp().m(host, t = 8))
    }
}
