package com.arko.ultronai.screens

import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import com.arko.ultronai.MainActivity
import com.arko.ultronai.ai.Personality
import com.arko.ultronai.net.Net
import com.arko.ultronai.net.Units
import com.arko.ultronai.net.Weather
import com.arko.ultronai.ui.OrbBus
import com.arko.ultronai.ui.OrbView
import com.arko.ultronai.ui.Pal
import com.arko.ultronai.ui.Screen
import com.arko.ultronai.ui.WRAP
import com.arko.ultronai.ui.btn
import com.arko.ultronai.ui.card
import com.arko.ultronai.ui.dp
import com.arko.ultronai.ui.edit
import com.arko.ultronai.ui.fmtTime
import com.arko.ultronai.ui.hbox
import com.arko.ultronai.ui.heading
import com.arko.ultronai.ui.lp
import com.arko.ultronai.ui.m
import com.arko.ultronai.ui.tv
import com.arko.ultronai.ui.vbox
import java.util.Calendar

class HomeScreen(host: MainActivity) : Screen(host) {
    override val title = "Home"
    private var dyn: LinearLayout? = null

    override fun build(): View {
        val sv = ScrollView(host)
        val box = host.vbox()
        box.setPadding(host.dp(16), host.dp(8), host.dp(16), host.dp(24))
        sv.addView(box)

        val orb = OrbView(host)
        val orbLp = lp(host.dp(150), host.dp(150))
        orbLp.gravity = android.view.Gravity.CENTER_HORIZONTAL
        box.addView(orb, orbLp)

        val name = Personality.assistantName(host.app.prefs)
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val greet = if (h < 12) "Good morning." else if (h < 18) "Good afternoon." else "Good evening."
        val g = host.tv("$greet I am $name.", 18f, Pal.text, true)
        g.gravity = android.view.Gravity.CENTER
        box.addView(g, lp())
        val tag = host.tv("Beyond Intelligence.", 13f, Pal.accent)
        tag.gravity = android.view.Gravity.CENTER
        box.addView(tag, lp().m(host, b = 10))

        val quick = host.hbox()
        val q = host.edit("Ask $name...")
        q.maxLines = 2
        quick.addView(q, lp(0, WRAP, 1f).m(host, r = 8))
        quick.addView(host.btn("Ask", true) {
            val t = q.text.toString().trim()
            if (t.isNotEmpty()) { q.setText(""); host.openChat(prefill = t, autoSend = true) }
        })
        box.addView(quick, lp().m(host, b = 10))

        val row = host.hbox()
        row.addView(host.btn("Chat") { host.openChat() }, lp(0, WRAP, 1f).m(host, r = 6))
        row.addView(host.btn("Voice") { host.openChat(startVoice = true) }, lp(0, WRAP, 1f).m(host, r = 6))
        row.addView(host.btn("Weather") { host.push(weatherScreen(host)) }, lp(0, WRAP, 1f))
        box.addView(row, lp().m(host, b = 10))

        val d = host.vbox()
        dyn = d
        box.addView(d, lp())
        return sv
    }

    override fun onShow() {
        val d = dyn ?: return
        d.removeAllViews()
        val p = host.app.prefs
        val db = host.app.db

        if (p.bool("card_status", true)) {
            d.heading("Status")
            val c = host.card()
            val cfg = host.app.aiConfig()
            val online = Net.online(host)
            val ai = when {
                cfg == null -> "AI: not set up (needs API key)"
                online -> "AI: online - " + cfg.provider.label
                else -> "AI: offline (cloud AI needs internet)"
            }
            c.addView(host.tv(ai, 13f, Pal.text))
            c.addView(host.tv("Notes, tasks, memory, history, calculator: fully offline", 13f, Pal.sub))
            c.addView(host.tv("Web search and research: not available yet", 13f, Pal.sub))
            d.addView(c, lp().m(host, b = 8))
        }

        if (p.bool("card_weather", true)) {
            val cached = WxCache.load(host.app)
            if (cached != null) {
                d.heading("Weather (saved copy)")
                val c = host.card()
                val unit = p.str("u_temp", "C")
                val cur = cached.data.optJSONObject("current")
                if (cur != null) {
                    val t = Units.cToUser(cur.optDouble("temperature_2m"), unit)
                    c.addView(host.tv(cached.place.name, 13f, Pal.sub))
                    c.addView(host.tv(Math.round(t).toString() + "\u00B0" + unit + ", " + Weather.describe(cur.optInt("weather_code")), 16f, Pal.text, true))
                    c.addView(host.tv("Saved " + fmtTime(cached.fetchedAt) + (if (online()) " - tap to refresh" else " - offline"), 11f, Pal.sub))
                }
                c.setOnClickListener { host.push(weatherScreen(host)) }
                d.addView(c, lp().m(host, b = 8))
            }
        }

        if (p.bool("card_tasks", true)) {
            d.heading("Tasks")
            val c = host.card()
            val open = db.tasks().filter { !it.done }
            if (open.isEmpty()) c.addView(host.tv("No open tasks.", 14f, Pal.sub))
            else {
                c.addView(host.tv("${open.size} open", 14f, Pal.text, true))
                for (t in open.take(3)) c.addView(host.tv("\u2022 " + t.title, 14f, Pal.text))
            }
            c.setOnClickListener { host.push(tasksScreen(host)) }
            d.addView(c, lp().m(host, b = 8))
        }

        if (p.bool("card_recent", true)) {
            d.heading("Recent conversations")
            val recent = db.conversations(null, false, 3, 0)
            if (recent.isEmpty()) d.addView(host.tv("Nothing yet. Start a chat.", 14f, Pal.sub), lp().m(host, b = 8))
            for (cv in recent) {
                val c = host.card(10)
                c.addView(host.tv(cv.title, 14f, Pal.text, true))
                c.addView(host.tv(fmtTime(cv.updated), 11f, Pal.sub))
                c.setOnClickListener { host.openChat(convId = cv.id) }
                d.addView(c, lp().m(host, b = 6))
            }
        }
    }

    private fun online() = Net.online(host)
}
