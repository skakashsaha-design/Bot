package com.arko.ultronai.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.View
import android.widget.ScrollView
import com.arko.ultronai.MainActivity
import com.arko.ultronai.ai.AiClient
import com.arko.ultronai.ai.AiConfig
import com.arko.ultronai.ai.AiException
import com.arko.ultronai.ai.Cancel
import com.arko.ultronai.ai.ChatMsg
import com.arko.ultronai.ai.Personality
import com.arko.ultronai.ai.Providers
import com.arko.ultronai.data.Exporter
import com.arko.ultronai.data.SecureStore
import com.arko.ultronai.net.Net
import com.arko.ultronai.ui.FormScreen
import com.arko.ultronai.ui.Pal
import com.arko.ultronai.ui.Screen
import com.arko.ultronai.ui.button
import com.arko.ultronai.ui.card
import com.arko.ultronai.ui.choose
import com.arko.ultronai.ui.choiceRow
import com.arko.ultronai.ui.confirm
import com.arko.ultronai.ui.dp
import com.arko.ultronai.ui.heading
import com.arko.ultronai.ui.lp
import com.arko.ultronai.ui.m
import com.arko.ultronai.ui.note
import com.arko.ultronai.ui.promptText
import com.arko.ultronai.ui.toast
import com.arko.ultronai.ui.toggleRow
import com.arko.ultronai.ui.tv
import com.arko.ultronai.ui.vbox

class SettingsScreen(host: MainActivity) : Screen(host) {
    override val title = "Settings"
    override fun build(): View {
        val sv = ScrollView(host)
        val b = host.vbox()
        b.setPadding(host.dp(16), host.dp(8), host.dp(16), host.dp(24))
        sv.addView(b)
        b.choiceRow("AI provider", "API key, model, test connection") { host.push(aiSettingsScreen(host)) }
        b.choiceRow("Personality", "Profile, tone, language, custom instructions") { host.push(personalityScreen(host)) }
        b.choiceRow("Memory", "View, edit and delete what ULTRON remembers") { host.push(memoryScreen(host)) }
        b.choiceRow("Appearance", "Theme, text size, motion") { host.push(appearanceScreen(host)) }
        b.choiceRow("Performance and battery", "Lite / Standard / Advanced") { host.push(performanceScreen(host)) }
        b.choiceRow("Voice", "Read-aloud speed and pitch") { host.push(voiceScreen(host)) }
        b.choiceRow("Units", "Temperature, wind, pressure, time") { host.push(unitsScreen(host)) }
        b.choiceRow("Home cards", "Choose what Home shows") { host.push(dashboardScreen(host)) }
        b.choiceRow("Storage and cache", "Sizes, clear cache") { host.push(storageScreen(host)) }
        b.choiceRow("Backup and reset", "Export, reset settings, delete data") { host.push(dataScreen(host)) }
        b.choiceRow("Privacy", "What stays on the phone, what is sent") { host.push(privacyScreen(host)) }
        b.choiceRow("Status and permissions", "What works, what needs what") { host.push(statusScreen(host)) }
        b.choiceRow("About ULTRON AI", "Version and device info") { host.push(aboutScreen(host)) }
        return sv
    }
}

fun aiSettingsScreen(host: MainActivity): Screen = FormScreen(host, "AI provider", true) { fs, b ->
    val p = host.app.prefs
    val id = p.str("provider_active", "gemini")
    val prov = Providers.byId(id) ?: Providers.presets[0]
    b.note("Your key is stored encrypted with the Android Keystore. That protects it at rest on this phone, but it is sent straight from your phone to the provider and could be recovered on a compromised or rooted device. Use a key you can revoke, ideally with a spending limit.")
    b.choiceRow("Provider", prov.label) {
        host.choose("Provider", Providers.presets.map { it.label }) { i ->
            p.put("provider_active", Providers.presets[i].id)
            fs.refresh()
        }
    }
    val url = p.str("url_" + prov.id, prov.baseUrl)
    val model = p.str("model_" + prov.id, prov.model)
    b.choiceRow("Base URL", url.ifBlank { "(not set)" }) {
        host.promptText("Base URL", url, "https://.../v1") { s -> p.put("url_" + prov.id, s.trim()); fs.refresh() }
    }
    b.choiceRow("Model (names change often - edit if needed)", model.ifBlank { "(not set)" }) {
        host.promptText("Model name", model) { s -> p.put("model_" + prov.id, s.trim()); fs.refresh() }
    }
    val enc = p.str("key_" + prov.id, "")
    val key = if (enc.isEmpty()) "" else (SecureStore.decrypt(enc) ?: "")
    val shown = if (enc.isEmpty()) "(not set)" else if (key.isEmpty()) "(unreadable - enter it again)" else "saved, ends with " + key.takeLast(4)
    b.choiceRow("API key", shown) {
        host.promptText("API key", "", "Paste your key", false, true) { s ->
            val k = s.trim()
            if (k.isNotEmpty()) { p.put("key_" + prov.id, SecureStore.encrypt(k)); fs.refresh() }
        }
    }
    val result = host.tv("", 13f, Pal.sub)
    b.button("Test connection", true) {
        val cfg = host.app.aiConfig()
        if (cfg == null) { result.text = "Set the provider, URL, model and API key first."; result.setTextColor(Pal.danger) }
        else if (!Net.online(host)) { result.text = "You are offline."; result.setTextColor(Pal.danger) }
        else {
            result.text = "Testing..."; result.setTextColor(Pal.sub)
            testConnection(host, cfg, result)
        }
    }
    b.addView(result, lp().m(host, b = 8))
    if (enc.isNotEmpty()) b.button("Remove saved key") {
        host.confirm("Remove key?", "The saved key for " + prov.label + " will be deleted from this phone.", "Remove") {
            p.remove("key_" + prov.id); fs.refresh()
        }
    }
    b.heading("What is and is not supported")
    b.note("Works: streaming chat with Gemini (native) and any OpenAI-compatible service. Thinking modes change the instructions sent to the model; they do not unlock hidden reasoning. Not built yet: fallback provider, token usage display, automatic model capability detection, images sent to the model.")
}

private fun testConnection(host: MainActivity, cfg: AiConfig, out: android.widget.TextView) {
    Thread {
        val sb = StringBuilder()
        var msg: String
        var ok = false
        try {
            AiClient.stream(cfg, "", listOf(ChatMsg("user", "Reply with the single word OK.")), Cancel()) { sb.append(it) }
            ok = sb.isNotEmpty()
            msg = if (ok) "Connected. The model replied: " + sb.toString().take(60).trim() else "Connected, but the model returned nothing. Check the model name."
        } catch (e: AiException) {
            msg = e.message ?: "Failed"
        } catch (e: Exception) {
            msg = "Failed: " + (e.message ?: "error")
        }
        host.runOnUiThread {
            out.text = msg
            out.setTextColor(if (ok) Pal.ok else Pal.danger)
        }
    }.start()
}

fun personalityScreen(host: MainActivity): Screen = FormScreen(host, "Personality", true) { fs, b ->
    val p = host.app.prefs
    b.note("These choices are written into the instructions sent to the AI, so they change how it actually answers.")
    b.choiceRow("Assistant name", Personality.assistantName(p)) {
        host.promptText("Assistant name", Personality.assistantName(p)) { s -> p.put("assistant_name", s.trim()); fs.refresh() }
    }
    b.choiceRow("Profile", p.str("profile", "ULTRON Professional")) {
        host.choose("Profile", Personality.profiles.map { it.name }) { i ->
            Personality.applyProfile(p, Personality.profiles[i]); fs.refresh()
        }
    }
    b.choiceRow("Tone", p.str("tone", "Analytical")) { host.choose("Tone", Personality.tones) { i -> p.put("tone", Personality.tones[i]); fs.refresh() } }
    b.choiceRow("Formality", p.str("formality", "Professional")) { host.choose("Formality", Personality.formalities) { i -> p.put("formality", Personality.formalities[i]); fs.refresh() } }
    b.choiceRow("Humor", p.str("humor", "Low")) { host.choose("Humor", Personality.humors) { i -> p.put("humor", Personality.humors[i]); fs.refresh() } }
    b.choiceRow("Answer length", p.str("length", "Balanced")) { host.choose("Answer length", Personality.lengths) { i -> p.put("length", Personality.lengths[i]); fs.refresh() } }
    b.choiceRow("Language", p.str("language", "Match my language")) { host.choose("Language", Personality.languages) { i -> p.put("language", Personality.languages[i]); fs.refresh() } }
    val ci = p.str("custom_instr", "")
    b.choiceRow("Custom instructions", if (ci.isBlank()) "(none)" else ci.take(80)) {
        host.promptText("Custom instructions", ci, "e.g. Always explain with examples", true) { s -> p.put("custom_instr", s.trim()); fs.refresh() }
    }
    b.button("Reset personality to default") {
        host.confirm("Reset personality?", "Name, profile, tone and instructions return to defaults.", "Reset") { Personality.resetDefaults(p); fs.refresh() }
    }
}

fun appearanceScreen(host: MainActivity): Screen = FormScreen(host, "Appearance", true) { fs, b ->
    val p = host.app.prefs
    b.choiceRow("Theme", Pal.labels[Pal.name] ?: Pal.name) {
        host.choose("Theme", Pal.names.map { Pal.labels[it] ?: it }) { i ->
            p.put("theme", Pal.names[i]); host.reapplyTheme()
        }
    }
    val sizes = listOf("Small" to 90, "Normal" to 100, "Large" to 115, "Extra large" to 130)
    val cur = sizes.firstOrNull { it.second == p.int("font_scale", 100) }?.first ?: "Normal"
    b.choiceRow("Text size", cur) {
        host.choose("Text size", sizes.map { it.first }) { i -> p.put("font_scale", sizes[i].second); host.reapplyTheme() }
    }
    b.toggleRow("24-hour time", null, p.bool("time24", true)) { p.put("time24", it); host.app.applyAppearance() }
    b.toggleRow("Reduce motion", "Stops the orb animation", p.bool("reduce_motion", false)) { p.put("reduce_motion", it); host.app.applyAppearance() }
    b.note("Not built yet: custom colors, wallpapers, fonts, card styles, orb customization.")
}

fun performanceScreen(host: MainActivity): Screen = FormScreen(host, "Performance and battery", true) { fs, b ->
    val p = host.app.prefs
    val sel = p.str("perf", "auto")
    fun lab(s: String): String = when (s) { "lite" -> "Lite"; "balanced" -> "Standard"; else -> "Advanced" }
    b.choiceRow("Profile", if (sel == "auto") "Automatic (" + lab(host.app.recommendedProfile()) + ")" else lab(sel)) {
        host.choose("Profile", listOf("Automatic", "Lite", "Standard", "Advanced")) { i ->
            p.put("perf", listOf("auto", "lite", "balanced", "enhanced")[i]); host.app.applyAppearance(); fs.refresh()
        }
    }
    b.note("Lite: static orb, no animation loop. Standard: orb at 15 fps. Advanced: orb at 30 fps with extra rings. A 3D avatar is not implemented.")
    b.toggleRow("Pause animation in Android Battery Saver", null, p.bool("respect_saver", true)) { p.put("respect_saver", it); host.app.applyAppearance() }
    val am = host.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
    val c = host.card()
    c.addView(host.tv("Effective profile: " + lab(host.app.perfProfile()), 13f, Pal.text))
    c.addView(host.tv("Orb frame rate now: " + (if (host.app.orbFps() == 0) "static" else host.app.orbFps().toString()), 13f, Pal.text))
    c.addView(host.tv("App memory class: " + am.memoryClass + " MB, low-RAM device: " + am.isLowRamDevice, 13f, Pal.sub))
    c.addView(host.tv("Android Battery Saver is " + (if (host.app.powerSaveOn()) "on" else "off"), 13f, Pal.sub))
    b.addView(c, lp().m(host, b = 8))
    b.note("ULTRON does not measure battery use and never changes system settings.")
    b.button("Open Android battery settings") {
        try { host.startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) } catch (e: Exception) { host.toast("Could not open settings") }
    }
}

fun voiceScreen(host: MainActivity): Screen = FormScreen(host, "Voice", true) { fs, b ->
    val p = host.app.prefs
    val rates = listOf("Slow" to 70, "Slightly slow" to 85, "Normal" to 100, "Fast" to 125, "Very fast" to 150)
    val pitches = listOf("Low" to 80, "Normal" to 100, "High" to 120)
    b.choiceRow("Speaking speed", rates.firstOrNull { it.second == p.int("tts_rate", 100) }?.first ?: "Normal") {
        host.choose("Speaking speed", rates.map { it.first }) { i -> p.put("tts_rate", rates[i].second); fs.refresh() }
    }
    b.choiceRow("Pitch", pitches.firstOrNull { it.second == p.int("tts_pitch", 100) }?.first ?: "Normal") {
        host.choose("Pitch", pitches.map { it.first }) { i -> p.put("tts_pitch", pitches[i].second); fs.refresh() }
    }
    b.toggleRow("Read answers aloud automatically", null, p.bool("auto_read", false)) { p.put("auto_read", it) }
    b.button("Test voice", true) { host.speak("Hello. I am " + Personality.assistantName(p) + ". This is how I sound.") }
    b.button("Stop speaking") { host.stopSpeaking() }
    b.note("Speech input (Mic) and read-aloud use your phone's own speech services. Speech recognition may need internet and the languages you installed. Voice choice is set in Android's text-to-speech settings.")
}

fun unitsScreen(host: MainActivity): Screen = FormScreen(host, "Units", true) { fs, b ->
    val p = host.app.prefs
    b.choiceRow("Temperature", p.str("u_temp", "C")) { host.choose("Temperature", listOf("C", "F")) { i -> p.put("u_temp", listOf("C", "F")[i]); fs.refresh() } }
    b.choiceRow("Wind speed", p.str("u_wind", "km/h")) { host.choose("Wind speed", listOf("km/h", "mph", "m/s", "kn")) { i -> p.put("u_wind", listOf("km/h", "mph", "m/s", "kn")[i]); fs.refresh() } }
    b.choiceRow("Pressure", p.str("u_press", "hPa")) { host.choose("Pressure", listOf("hPa", "inHg", "mmHg")) { i -> p.put("u_press", listOf("hPa", "inHg", "mmHg")[i]); fs.refresh() } }
    b.note("These apply to the Weather tool. Time format is in Appearance. Date formats, currency and locale overrides are not built yet.")
}

fun dashboardScreen(host: MainActivity): Screen = FormScreen(host, "Home cards", false) { _, b ->
    val p = host.app.prefs
    b.toggleRow("Status", null, p.bool("card_status", true)) { p.put("card_status", it) }
    b.toggleRow("Saved weather", null, p.bool("card_weather", true)) { p.put("card_weather", it) }
    b.toggleRow("Tasks", null, p.bool("card_tasks", true)) { p.put("card_tasks", it) }
    b.toggleRow("Recent conversations", null, p.bool("card_recent", true)) { p.put("card_recent", it) }
    b.note("Card order cannot be changed yet.")
}

fun storageScreen(host: MainActivity): Screen = FormScreen(host, "Storage and cache", true) { fs, b ->
    val a = host.app
    val c = host.card()
    c.addView(host.tv("Database (chats, memory, notes, tasks): " + a.humanSize(a.db.fileSize()), 14f, Pal.text))
    c.addView(host.tv("Conversations: " + a.db.conversationCount(), 14f, Pal.text))
    c.addView(host.tv("Cache (temporary copies, e.g. weather): " + a.humanSize(a.dirSize(a.cacheDir2())), 14f, Pal.text))
    b.addView(c, lp().m(host, b = 8))
    b.button("Clear cache", true) {
        host.confirm("Clear cache?", "Only temporary copies are removed. Your chats, memory, notes and tasks are not touched.", "Clear") { a.clearCache(); fs.refresh() }
    }
    b.note("Not built yet: cache expiry settings, image cache, automatic cleanup.")
}

fun dataScreen(host: MainActivity): Screen = FormScreen(host, "Backup and reset", false) { _, b ->
    b.note("A backup file holds chats, memory, notes and tasks as readable JSON. It does NOT include API keys or settings. Keep it private.")
    b.button("Export backup", true) { host.saveFile("ultron-backup.json", "application/json") { Exporter.exportAll(host.app.db, it) } }
    b.note("Import is in Library > Chat history. Importing adds items; it never overwrites.")
    b.heading("Danger zone")
    b.button("Reset all settings") {
        host.confirm("Reset settings?", "Settings and saved API keys are removed. Chats, memory, notes and tasks are kept.", "Reset") {
            host.app.prefs.clearAll(); host.reapplyTheme()
        }
    }
    b.button("Delete ALL my data") {
        host.confirm("Delete all data?", "This permanently deletes every chat, memory, note, task and action log on this phone.", "Continue") {
            host.confirm("Are you sure?", "This cannot be undone. Export a backup first if you might want it.", "Delete everything") {
                host.app.db.deleteAllUserData(); host.app.clearCache(); host.toast("All data deleted"); host.selectTab(0)
            }
        }
    }
}

fun privacyScreen(host: MainActivity): Screen = FormScreen(host, "Privacy", false) { _, b ->
    b.heading("Stays on this phone")
    b.note("Chat history, memory, notes, tasks, action log, settings, saved weather. No analytics, no ads, no tracking, no account.")
    b.heading("Sent over the internet")
    b.note("Chat: your message, recent conversation, your approved memory, custom instructions, and any text file you attach go to the AI provider you chose, using your own key. Their privacy policy applies.\nWeather: the city you search for goes to Open-Meteo.\nMaps / websites: only after you confirm; they open in other apps.")
    b.heading("Permissions")
    b.note("ULTRON asks for no runtime permissions. It only declares Internet and network state. Files are chosen with Android's own picker. Speech uses the phone's speech service.")
    b.heading("Keys")
    b.note("API keys are encrypted at rest with the Android Keystore. They are not in the app and not in backups.")
}

fun statusScreen(host: MainActivity): Screen = FormScreen(host, "Status and permissions", true) { _, b ->
    val online = Net.online(host)
    val cfg = host.app.aiConfig()
    fun row(name: String, state: String) {
        val c = host.card(10)
        c.addView(host.tv(name, 14f, Pal.text, true))
        c.addView(host.tv(state, 12f, Pal.sub))
        b.addView(c, lp().m(host, b = 6))
    }
    b.heading("Features")
    row("AI chat", if (cfg == null) "Needs API key (not set up)" else if (online) "Online - " + cfg.provider.label else "Offline - needs internet")
    row("Weather", "Needs internet. Saved copy shown offline")
    row("Notes, tasks, memory, history", "Fully offline")
    row("Calculator, unit converter", "Fully offline")
    row("Maps, websites", "Needs internet and an external app; opens only after confirmation")
    row("Speech input / read aloud", "Uses phone speech services; speech input may need internet")
    row("File attach", "Text-based files only; sent to the AI provider on Send")
    b.heading("Not built yet")
    row("Web search, research, citations", "Not available")
    row("Google Workspace, shopping, image/video studios, notifications, plugins", "Not available - see FEATURE_STATUS.md")
    b.heading("Permissions")
    row("Internet, network state", "Declared (granted at install)")
    row("Microphone, camera, location, contacts, calendar, notifications, storage", "Not requested")
}

fun aboutScreen(host: MainActivity): Screen = FormScreen(host, "About ULTRON AI", false) { _, b ->
    val ver = try { host.packageManager.getPackageInfo(host.packageName, 0).versionName } catch (e: Exception) { "?" }
    val c = host.card()
    c.addView(host.tv("ULTRON AI $ver", 17f, Pal.text, true))
    c.addView(host.tv("Beyond Intelligence.", 13f, Pal.accent))
    c.addView(host.tv("Package: " + host.packageName, 13f, Pal.sub))
    c.addView(host.tv("Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")", 13f, Pal.sub))
    c.addView(host.tv("Device: " + Build.MANUFACTURER + " " + Build.MODEL, 13f, Pal.sub))
    b.addView(c, lp().m(host, b = 8))
    b.note("Early alpha. See FEATURE_STATUS.md in the source for what is and is not finished.")
}
