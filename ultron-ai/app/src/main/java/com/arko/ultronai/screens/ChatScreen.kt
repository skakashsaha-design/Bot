package com.arko.ultronai.screens

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.util.Base64
import android.text.util.Linkify
import java.io.ByteArrayOutputStream
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.arko.ultronai.MainActivity
import com.arko.ultronai.ai.AiClient
import com.arko.ultronai.ai.AiConfig
import com.arko.ultronai.ai.AiException
import com.arko.ultronai.ai.Cancel
import com.arko.ultronai.ai.ChatMsg
import com.arko.ultronai.ai.Personality
import com.arko.ultronai.ai.Source
import com.arko.ultronai.net.Net
import com.arko.ultronai.ui.Md
import com.arko.ultronai.ui.MATCH
import com.arko.ultronai.ui.OrbBus
import com.arko.ultronai.ui.OrbState
import com.arko.ultronai.ui.OrbView
import com.arko.ultronai.ui.Pal
import com.arko.ultronai.ui.Screen
import com.arko.ultronai.ui.Ui
import com.arko.ultronai.ui.WRAP
import com.arko.ultronai.ui.btn
import com.arko.ultronai.ui.choose
import com.arko.ultronai.ui.confirm
import com.arko.ultronai.ui.dp
import com.arko.ultronai.ui.edit
import com.arko.ultronai.ui.fmtTime
import com.arko.ultronai.ui.hbox
import com.arko.ultronai.ui.lp
import com.arko.ultronai.ui.m
import com.arko.ultronai.ui.promptText
import com.arko.ultronai.ui.rounded
import com.arko.ultronai.ui.toast
import com.arko.ultronai.ui.tv
import com.arko.ultronai.ui.vbox
import java.util.concurrent.Executors

class ChatScreen(host: MainActivity) : Screen(host) {
    override val title = "Chat"

    private class UiMsg(var id: Long, val role: String, var content: String, val ts: Long) {
        var row: View? = null
        var holder: LinearLayout? = null
        var streamTv: TextView? = null
        var expanded = false
        var images: List<String> = emptyList()
    }

    private class Attach(val name: String, val size: Long, val text: String, val truncated: Boolean, val image: String? = null)

    private val app get() = host.app
    private val db get() = host.app.db
    private val ui = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()

    private var convId = 0L
    private var convTitle = "New chat"
    private var temp = false
    private val msgs = ArrayList<UiMsg>()
    private val attachments = ArrayList<Attach>()
    private var streaming = false
    private var curCancel: Cancel? = null

    private lateinit var list: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var sendBtn: TextView
    private lateinit var titleLine: TextView
    private lateinit var statusLine: TextView
    private lateinit var attachBox: LinearLayout
    private lateinit var tempBtn: TextView
    private lateinit var modeBtn: TextView
    private lateinit var webBtn: TextView
    private var webSearch = false

    private fun small(label: String, onClick: () -> Unit): TextView {
        val b = host.btn(label, false, onClick)
        b.setPadding(host.dp(8), host.dp(4), host.dp(8), host.dp(4))
        b.minHeight = host.dp(34)
        b.textSize = 12f * Ui.scale
        return b
    }

    override fun build(): View {
        val ctx = host
        val root = ctx.vbox()
        root.setPadding(ctx.dp(10), ctx.dp(2), ctx.dp(10), ctx.dp(6))

        val head = ctx.hbox()
        head.addView(OrbView(ctx), lp(ctx.dp(36), ctx.dp(36)))
        val tcol = ctx.vbox()
        titleLine = ctx.tv("New chat", 15f, Pal.text, true)
        titleLine.maxLines = 1
        titleLine.ellipsize = TextUtils.TruncateAt.END
        statusLine = ctx.tv("", 11f, Pal.sub)
        statusLine.maxLines = 1
        statusLine.ellipsize = TextUtils.TruncateAt.END
        statusLine.setOnClickListener { host.push(aiSettingsScreen(host)) }
        tcol.addView(titleLine)
        tcol.addView(statusLine)
        head.addView(tcol, lp(0, WRAP, 1f).m(ctx, l = 8))
        head.addView(small("More") { chatMenu() })
        root.addView(head, lp())

        val bar = ctx.hbox()
        bar.addView(small("New") { newChat(false) }, lp(0, WRAP, 1f).m(ctx, r = 4, t = 4))
        bar.addView(small("History") { host.push(historyScreen(host)) }, lp(0, WRAP, 1f).m(ctx, r = 4, t = 4))
        tempBtn = small("Temp: off") { toggleTemp() }
        bar.addView(tempBtn, lp(0, WRAP, 1f).m(ctx, r = 4, t = 4))
        modeBtn = small("Mode") { pickMode() }
        bar.addView(modeBtn, lp(0, WRAP, 1.3f).m(ctx, t = 4))
        root.addView(bar, lp())

        val bar2 = ctx.hbox()
        webBtn = small("Web search: off") { toggleWeb() }
        bar2.addView(webBtn, lp(0, WRAP, 1f).m(ctx, t = 4))
        root.addView(bar2, lp())

        scroll = ScrollView(ctx)
        list = ctx.vbox()
        list.setPadding(0, ctx.dp(8), 0, ctx.dp(8))
        scroll.addView(list)
        root.addView(scroll, lp(MATCH, 0, 1f))

        attachBox = ctx.vbox()
        attachBox.visibility = View.GONE
        root.addView(attachBox, lp())

        val comp = ctx.hbox()
        comp.addView(small("+") { attach() }, lp(WRAP, WRAP).m(ctx, r = 4))
        comp.addView(small("Mic") { startVoice() }, lp(WRAP, WRAP).m(ctx, r = 4))
        input = ctx.edit("Message", true)
        input.maxLines = 5
        comp.addView(input, lp(0, WRAP, 1f).m(ctx, r = 4))
        sendBtn = ctx.btn("Send", true) { onSendClicked() }
        sendBtn.setPadding(ctx.dp(12), ctx.dp(8), ctx.dp(12), ctx.dp(8))
        comp.addView(sendBtn, lp(WRAP, WRAP))
        root.addView(comp, lp())

        showEmpty()
        return root
    }

    override fun onShow() {
        val cfg = app.aiConfig()
        statusLine.text = if (cfg == null) "No AI provider set up - tap here" else cfg.provider.label + " - " + cfg.model
        tempBtn.text = if (temp) "Temp: on" else "Temp: off"
        modeBtn.text = "Mode: " + app.prefs.str("thinking", "Balanced")
        webBtn.text = if (webSearch) "Web search: ON (Google, cited)" else "Web search: off"
        titleLine.text = if (temp) "Temporary chat (not saved)" else convTitle
    }

    // ---------- public helpers used by other screens ----------
    fun setInput(t: String) {
        input.setText(t)
        input.setSelection(t.length)
    }

    fun sendCurrent() {
        val t = input.text.toString().trim()
        if (t.isEmpty() && attachments.isEmpty()) return
        send(t, true)
    }

    fun newChat(asTemp: Boolean) {
        stopStreaming()
        convId = 0L
        convTitle = "New chat"
        temp = asTemp
        msgs.clear()
        list.removeAllViews()
        showEmpty()
        onShow()
    }

    fun loadConversation(id: Long) {
        stopStreaming()
        val c = db.conversation(id)
        if (c == null) { host.toast("That conversation no longer exists"); return }
        convId = id
        convTitle = c.title
        temp = false
        msgs.clear()
        list.removeAllViews()
        val rows = db.messages(id, 100)
        for (r in rows) {
            val m = UiMsg(r.id, r.role, r.content, r.ts)
            msgs.add(m)
            addBubble(m, true)
        }
        if (db.messageCount(id) > rows.size) {
            list.addView(host.tv("Showing the latest ${rows.size} messages. Older ones are kept in history.", 12f, Pal.sub), 0)
        }
        if (rows.isEmpty()) showEmpty()
        onShow()
        scrollDown(true)
    }

    // ---------- UI pieces ----------
    private fun showEmpty() {
        val v = host.vbox()
        v.tag = "empty"
        v.setPadding(host.dp(8), host.dp(40), host.dp(8), host.dp(8))
        v.addView(host.tv("Ask " + Personality.assistantName(app.prefs) + " anything.", 17f, Pal.text, true))
        v.addView(host.tv("Answers come from the AI provider you set up. This chat has no web access yet.", 13f, Pal.sub))
        if (app.aiConfig() == null) {
            v.addView(host.btn("Set up AI provider", true) { host.push(aiSettingsScreen(host)) }, lp().m(host, t = 12))
        }
        list.addView(v)
    }

    private fun clearEmpty() {
        for (i in list.childCount - 1 downTo 0) {
            if (list.getChildAt(i).tag == "empty") list.removeViewAt(i)
        }
    }

    private fun addNotice(text: String, error: Boolean) {
        clearEmpty()
        val t = host.tv(text, 13f, if (error) Pal.danger else Pal.sub)
        t.setPadding(host.dp(10), host.dp(6), host.dp(10), host.dp(6))
        list.addView(t, lp().m(host, t = 4, b = 4))
        scrollDown(true)
    }

    private fun addBubble(m: UiMsg, done: Boolean) {
        clearEmpty()
        val isUser = m.role == "user"
        val holder = host.vbox()
        holder.setPadding(host.dp(12), host.dp(8), host.dp(12), host.dp(8))
        holder.background = rounded(if (isUser) Pal.card2 else Pal.card, host.dp(14).toFloat())
        m.holder = holder
        val row = host.vbox()
        row.addView(holder, lp())
        val params = lp().m(host, l = if (isUser) 36 else 0, r = if (isUser) 0 else 24, t = 4, b = 4)
        list.addView(row, params)
        m.row = row
        if (done) renderFinal(m) else {
            val t = host.tv("...", 15f, Pal.sub)
            m.streamTv = t
            holder.addView(t)
        }
        scrollDown(false)
    }

    private fun showStreaming(m: UiMsg, text: String) {
        val t = m.streamTv ?: return
        t.text = text
        scrollDown(false)
    }

    private fun renderFinal(m: UiMsg) {
        val holder = m.holder ?: return
        holder.removeAllViews()
        m.streamTv = null
        val isUser = m.role == "user"
        val isLong = m.content.length > 1800 && !m.expanded
        if (isLong) {
            holder.addView(host.tv(m.content.substring(0, 900) + " ...", 15f, Pal.text))
            holder.addView(host.btn("Show more") { m.expanded = true; renderFinal(m) }, lp(WRAP, WRAP).m(host, t = 6))
        } else if (isUser) {
            val t = host.tv(m.content, 15f, Pal.text)
            t.setTextIsSelectable(true)
            holder.addView(t)
        } else {
            for (part in Md.split(m.content)) {
                if (part.code) {
                    holder.addView(codeCard(part), lp().m(host, t = 6, b = 6))
                } else {
                    val t = host.tv(Md.block(part.text), 15f, Pal.text)
                    Linkify.addLinks(t, Linkify.WEB_URLS)
                    t.setTextIsSelectable(true)
                    holder.addView(t, lp().m(host, b = 2))
                }
            }
        }
        val foot = host.hbox()
        foot.addView(host.tv(fmtTime(m.ts), 11f, Pal.sub), lp(0, WRAP, 1f))
        val more = host.tv("More", 12f, Pal.accent, true)
        more.setPadding(host.dp(10), host.dp(6), host.dp(4), host.dp(2))
        more.setOnClickListener { messageMenu(m) }
        foot.addView(more)
        holder.addView(foot, lp().m(host, t = 4))
    }

    private fun codeCard(part: Md.Part): View {
        val c = host.vbox()
        c.setPadding(host.dp(8), host.dp(4), host.dp(8), host.dp(8))
        c.background = rounded(Pal.bg, host.dp(10).toFloat())
        val head = host.hbox()
        head.addView(host.tv(part.lang.ifBlank { "code" }, 11f, Pal.sub), lp(0, WRAP, 1f))
        head.addView(small("Copy") { host.copyText("code", part.text) })
        c.addView(head)
        val hs = HorizontalScrollView(host)
        val t = host.tv(part.text, 12f, Pal.text)
        t.typeface = Typeface.MONOSPACE
        t.setTextIsSelectable(true)
        hs.addView(t)
        c.addView(hs)
        return c
    }

    private fun removeRow(m: UiMsg) {
        val r = m.row
        if (r != null) list.removeView(r)
    }

    private fun scrollDown(force: Boolean) {
        scroll.post {
            val child = scroll.getChildAt(0)
            if (child != null) {
                val gap = child.bottom - (scroll.height + scroll.scrollY)
                if (force || gap < host.dp(160)) scroll.scrollTo(0, child.bottom)
            }
        }
    }

    // ---------- header actions ----------
    private fun toggleTemp() {
        if (msgs.isNotEmpty() && temp) {
            host.confirm("Leave temporary chat?", "This temporary chat is not saved and will be discarded.", "Discard") { newChat(false) }
        } else newChat(!temp)
    }

    private fun toggleWeb() {
        val cfg = app.aiConfig()
        if (!webSearch && (cfg == null || cfg.provider.type != "gemini")) {
            host.toast("Web search needs the Google Gemini provider (it uses Google Search grounding).")
            return
        }
        webSearch = !webSearch
        onShow()
    }

    private fun pickMode() {
        host.choose("Thinking mode", Personality.thinkingModes) { i ->
            app.prefs.put("thinking", Personality.thinkingModes[i])
            onShow()
        }
    }

    private fun chatMenu() {
        val opts = ArrayList<String>()
        if (convId != 0L) opts.add("Rename chat")
        if (msgs.isNotEmpty()) opts.add("Share chat as text")
        if (convId != 0L) opts.add("Delete chat")
        if (streaming) opts.add("Stop")
        if (opts.isEmpty()) { host.toast("Nothing to do yet"); return }
        host.choose("Chat", opts) { i ->
            when (opts[i]) {
                "Rename chat" -> host.promptText("Rename chat", convTitle) { s ->
                    if (s.isNotBlank()) { convTitle = s.trim(); db.renameConversation(convId, convTitle); onShow() }
                }
                "Share chat as text" -> host.shareText(markdownOf(), convTitle)
                "Delete chat" -> host.confirm("Delete this chat?", "The conversation and its messages will be deleted from this phone.", "Delete") {
                    db.deleteConversation(convId)
                    newChat(false)
                }
                "Stop" -> stopStreaming()
            }
        }
    }

    private fun markdownOf(): String {
        val name = Personality.assistantName(app.prefs)
        val sb = StringBuilder("# ").append(convTitle).append("\n\n")
        for (m in msgs) {
            sb.append(if (m.role == "user") "**You**" else "**$name**").append(" (").append(fmtTime(m.ts)).append(")\n\n")
            sb.append(m.content).append("\n\n---\n\n")
        }
        return sb.toString()
    }

    // ---------- message menu ----------
    private fun messageMenu(m: UiMsg) {
        val last = msgs.lastOrNull()
        val opts = ArrayList<String>()
        opts.add("Copy")
        if (m.role == "assistant") {
            opts.add("Read aloud")
            opts.add("Stop reading")
            opts.add("Share")
            if (m === last && !streaming) { opts.add("Regenerate"); opts.add("Continue") }
        } else {
            if (!streaming) opts.add("Edit and resend")
            opts.add("Save to memory...")
        }
        host.choose("Message", opts) { i ->
            when (opts[i]) {
                "Copy" -> host.copyText("message", m.content)
                "Read aloud" -> host.speak(m.content)
                "Stop reading" -> host.stopSpeaking()
                "Share" -> host.shareText(m.content, convTitle)
                "Regenerate" -> regenerate()
                "Continue" -> send("Continue from exactly where you stopped.", false)
                "Edit and resend" -> editMsg(m)
                "Save to memory..." -> saveToMemory(m)
            }
        }
    }

    private fun saveToMemory(m: UiMsg) {
        host.choose("Memory category", Personality.memoryCategories) { ci ->
            host.promptText(
                "Save to memory (edit first)",
                m.content.take(300), "Do not save passwords, health, financial or other sensitive details.", true
            ) { s ->
                if (s.isNotBlank()) {
                    db.addMemory(Personality.memoryCategories[ci], s.trim())
                    host.toast("Saved to memory")
                }
            }
        }
    }

    private fun editMsg(m: UiMsg) {
        val idx = msgs.indexOf(m)
        if (idx < 0) return
        host.confirm("Edit and resend", "This message and everything after it will be removed from the conversation so you can change it and send again.", "Edit") {
            stopStreaming()
            if (!temp && m.id > 0) db.deleteMessagesFrom(convId, m.id)
            for (k in msgs.size - 1 downTo idx) {
                removeRow(msgs[k])
                msgs.removeAt(k)
            }
            setInput(m.content)
        }
    }

    private fun regenerate() {
        val last = msgs.lastOrNull() ?: return
        if (last.role != "assistant" || streaming) return
        val cfg = readyConfig() ?: return
        if (!temp && last.id > 0) db.deleteMessagesFrom(convId, last.id)
        removeRow(last)
        msgs.remove(last)
        runAssistant(cfg)
    }

    // ---------- sending ----------
    private fun onSendClicked() {
        if (streaming) stopStreaming() else sendCurrent()
    }

    private fun readyConfig(): AiConfig? {
        val cfg = app.aiConfig()
        if (cfg == null) {
            addNotice("No AI provider is set up yet. Open Settings > AI provider and add your API key.", true)
            return null
        }
        if (!Net.online(host)) {
            OrbBus.set(OrbState.ERROR)
            addNotice("You are offline. Your message is kept in the box - send it when you are back online.", true)
            return null
        }
        return cfg
    }

    private fun send(text: String, clearInput: Boolean) {
        if (streaming) return
        val cfg = readyConfig() ?: return
        var full = text
        val imgs = ArrayList<String>()
        if (attachments.isNotEmpty() && clearInput) {
            val sb = StringBuilder(text)
            for (a in attachments) {
                if (a.image != null) {
                    imgs.add(a.image)
                    sb.append("\n\n[Image attached: ").append(a.name).append("]")
                } else {
                    val trunc = if (a.truncated) " (truncated)" else ""
                    sb.append("\n\n[Attached file: ").append(a.name).append(trunc).append("]\n```\n").append(a.text).append("\n```")
                }
            }
            full = sb.toString()
        }
        if (full.isBlank()) return
        if (clearInput) {
            input.setText("")
            attachments.clear()
            refreshAttach()
        }
        val now = System.currentTimeMillis()
        if (!temp && convId == 0L) {
            val first = text.ifBlank { "Attachment" }.replace("\n", " ").trim()
            convTitle = if (first.length > 40) first.substring(0, 40) + "..." else first
            convId = db.newConversation(convTitle, cfg.provider.id, cfg.model)
            titleLine.text = convTitle
        }
        val m = UiMsg(0, "user", full, now)
        m.images = imgs
        if (!temp) m.id = db.addMessage(convId, "user", full, cfg.provider.id, cfg.model, now)
        msgs.add(m)
        addBubble(m, true)
        runAssistant(cfg)
    }

    private fun trimContext(): List<ChatMsg> {
        val out = ArrayList<ChatMsg>()
        var total = 0
        var lastUser = -1
        for (i in msgs.size - 1 downTo 0) { if (msgs[i].role == "user") { lastUser = i; break } }
        for (i in msgs.size - 1 downTo 0) {
            val m = msgs[i]
            if (m.content.isBlank()) continue
            if (out.size >= 30 || total + m.content.length > 16000) break
            total += m.content.length
            out.add(ChatMsg(m.role, m.content, if (i == lastUser) m.images else emptyList()))
        }
        out.reverse()
        while (out.isNotEmpty() && out[0].role != "user") out.removeAt(0)
        return out
    }

    private fun runAssistant(cfg: AiConfig) {
        val mem = if (app.prefs.bool("memory_on", true)) db.memories() else emptyList()
        val useSearch = webSearch && cfg.provider.type == "gemini"
        val system = Personality.systemPrompt(app.prefs, mem, app.prefs.str("thinking", "Balanced"), useSearch)
        val ctxMsgs = trimContext()
        if (ctxMsgs.isEmpty()) return
        val asst = UiMsg(0, "assistant", "", System.currentTimeMillis())
        msgs.add(asst)
        addBubble(asst, false)
        setStreaming(true)
        OrbBus.set(OrbState.THINKING)
        val cancel = Cancel()
        curCancel = cancel

        worker.execute {
            val sb = StringBuilder()
            var err: AiException? = null
            var other: Exception? = null
            var last = 0L
            var found: List<Source> = emptyList()
            try {
                AiClient.stream(cfg, system, ctxMsgs, cancel, useSearch, { s -> found = s }) { d ->
                    sb.append(d)
                    val now = SystemClock.uptimeMillis()
                    if (now - last > 120) {
                        last = now
                        val snap = sb.toString()
                        ui.post { if (curCancel === cancel) showStreaming(asst, snap) }
                    }
                }
            } catch (e: AiException) {
                err = e
            } catch (e: Exception) {
                other = e
            }
            if (useSearch && !cancel.cancelled && err == null && other == null && sb.isNotBlank()) {
                if (found.isEmpty()) {
                    sb.append("\n\n(No web sources were returned for this answer, so it is not verified.)")
                } else {
                    sb.append("\n\nSources (via Google Search grounding):")
                    for ((n, s) in found.withIndex()) sb.append("\n").append(n + 1).append(". ").append(s.title).append("\n   ").append(s.uri)
                }
            }
            val finalText = sb.toString()
            val e1 = err
            val e2 = other
            ui.post { finishStream(asst, finalText, cancel.cancelled, e1, e2, cfg) }
        }
    }

    private fun setStreaming(on: Boolean) {
        streaming = on
        sendBtn.text = if (on) "Stop" else "Send"
    }

    private fun stopStreaming() {
        val c = curCancel
        if (c != null) c.cancel()
    }

    private fun finishStream(asst: UiMsg, text: String, cancelled: Boolean, err: AiException?, other: Exception?, cfg: AiConfig) {
        setStreaming(false)
        curCancel = null
        asst.content = text
        if (text.isBlank()) {
            removeRow(asst)
            msgs.remove(asst)
            when {
                err != null -> { addNotice(err.message ?: "The provider returned an error.", true); OrbBus.set(OrbState.ERROR) }
                other != null -> { addNotice("Something went wrong: " + (other.message ?: other.javaClass.simpleName), true); OrbBus.set(OrbState.ERROR) }
                cancelled -> OrbBus.set(OrbState.IDLE)
                else -> { addNotice("The provider returned an empty answer. Try again or check the model name.", true); OrbBus.set(OrbState.ERROR) }
            }
            return
        }
        renderFinal(asst)
        if (!temp && convId != 0L) {
            asst.id = db.addMessage(convId, "assistant", text, cfg.provider.id, cfg.model, asst.ts)
        }
        when {
            err != null -> { addNotice((err.message ?: "The provider returned an error.") + " The partial answer above was kept.", true); OrbBus.set(OrbState.ERROR) }
            other != null -> { addNotice("The answer was cut short: " + (other.message ?: other.javaClass.simpleName), true); OrbBus.set(OrbState.ERROR) }
            cancelled -> { addNotice("Stopped.", false); OrbBus.set(OrbState.IDLE) }
            else -> {
                OrbBus.set(OrbState.DONE)
                if (app.prefs.bool("auto_read", false)) host.speak(text)
            }
        }
        scrollDown(false)
    }

    // ---------- voice in ----------
    fun startVoice() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak now")
        val tag = when (app.prefs.str("language", "Match my language")) {
            "English" -> "en-US"
            "Bengali" -> "bn-BD"
            "Hindi" -> "hi-IN"
            else -> ""
        }
        if (tag.isNotEmpty()) i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
        val ok = host.launch(i) { r ->
            OrbBus.set(OrbState.IDLE)
            if (r.resultCode == Activity.RESULT_OK) {
                val res = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                val t = res?.firstOrNull()
                if (!t.isNullOrBlank()) {
                    val cur = input.text.toString()
                    setInput(if (cur.isBlank()) t else cur.trimEnd() + " " + t)
                }
            }
        }
        if (ok) OrbBus.set(OrbState.LISTENING) else host.toast("Speech recognition is not available on this phone")
    }

    // ---------- attachments (text-based files only) ----------
    private fun attach() {
        if (attachments.size >= 3) { host.toast("You can attach up to 3 files"); return }
        host.openFile(arrayOf("text/*", "image/*", "application/json", "application/xml", "application/octet-stream")) { uri -> readAttachment(uri) }
    }

    private fun readAttachment(uri: Uri) {
        Thread {
            var name = "file"
            var size = -1L
            try {
                host.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val si = c.getColumnIndex(OpenableColumns.SIZE)
                        if (ni >= 0) name = c.getString(ni) ?: "file"
                        if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
                    }
                }
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext == "jpg" || ext == "jpeg" || ext == "png" || ext == "webp") {
                    val b64 = encodeImage(uri)
                    if (b64 == null) ui.post { host.toast("Could not read that image") }
                    else ui.post {
                        attachments.add(Attach(name, if (size >= 0) size else b64.length.toLong(), "", false, b64))
                        refreshAttach()
                    }
                    return@Thread
                }
                val blocked = setOf("pdf", "docx", "xlsx", "pptx", "doc", "xls", "ppt", "gif", "mp3", "mp4", "zip", "apk")
                if (ext in blocked) {
                    ui.post { host.toast("." + ext + " files are not supported yet. Text-based files only (txt, md, csv, json, code...).") }
                    return@Thread
                }
                val limit = 100000
                val buf = ByteArray(limit + 1)
                var n = 0
                val ins = host.contentResolver.openInputStream(uri)
                if (ins == null) {
                    ui.post { host.toast("Could not open that file") }
                    return@Thread
                }
                ins.use { s ->
                    while (n < buf.size) {
                        val r = s.read(buf, n, buf.size - n)
                        if (r < 0) break
                        n += r
                    }
                }
                val check = if (n < 4000) n else 4000
                for (k in 0 until check) {
                    if (buf[k].toInt() == 0) {
                        ui.post { host.toast("That file looks binary, not text") }
                        return@Thread
                    }
                }
                val truncated = n > limit
                val len = if (truncated) limit else n
                val text = String(buf, 0, len, Charsets.UTF_8)
                ui.post {
                    attachments.add(Attach(name, if (size >= 0) size else n.toLong(), text, truncated))
                    refreshAttach()
                }
            } catch (e: Exception) {
                ui.post { host.toast("Could not read the file: " + (e.message ?: "error")) }
            }
        }.start()
    }

    /** Shrinks the picture to at most 1024 px and re-encodes as JPEG so it is cheap on RAM and data. */
    private fun encodeImage(uri: Uri): String? {
        val o = BitmapFactory.Options()
        o.inJustDecodeBounds = true
        host.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
        if (o.outWidth <= 0 || o.outHeight <= 0) return null
        var sample = 1
        while (o.outWidth / sample > 1400 || o.outHeight / sample > 1400) sample *= 2
        val o2 = BitmapFactory.Options()
        o2.inSampleSize = sample
        val bmp = host.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) } ?: return null
        val longest = if (bmp.width > bmp.height) bmp.width else bmp.height
        val sc = if (longest > 1024) 1024f / longest else 1f
        val scaled = if (sc < 1f) Bitmap.createScaledBitmap(bmp, maxOf(1, (bmp.width * sc).toInt()), maxOf(1, (bmp.height * sc).toInt()), true) else bmp
        val bos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 80, bos)
        if (scaled !== bmp) bmp.recycle()
        scaled.recycle()
        return Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
    }

    private fun refreshAttach() {
        attachBox.removeAllViews()
        if (attachments.isEmpty()) { attachBox.visibility = View.GONE; return }
        attachBox.visibility = View.VISIBLE
        for (a in attachments.toList()) {
            val row = host.hbox()
            val label = a.name + " (" + app.humanSize(a.size) + (if (a.image != null) ", image" else if (a.truncated) ", first 100 KB" else "") + ")"
            val t = host.tv(label, 12f, Pal.text)
            t.maxLines = 1
            t.ellipsize = TextUtils.TruncateAt.MIDDLE
            row.addView(t, lp(0, WRAP, 1f))
            row.addView(small("Remove") { attachments.remove(a); refreshAttach() })
            attachBox.addView(row, lp())
        }
        val cfg = app.aiConfig()
        val who = if (cfg != null) cfg.provider.label else "your AI provider"
        attachBox.addView(host.tv("Attached text and images are sent to $who when you press Send. The model must support images for pictures to work.", 11f, Pal.sub))
    }
}
