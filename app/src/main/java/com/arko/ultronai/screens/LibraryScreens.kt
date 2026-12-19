package com.arko.ultronai.screens

import android.text.TextUtils
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import com.arko.ultronai.MainActivity
import com.arko.ultronai.ai.Personality
import com.arko.ultronai.data.Exporter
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
import com.arko.ultronai.ui.toggleRow
import com.arko.ultronai.ui.tv
import com.arko.ultronai.ui.vbox

class LibraryScreen(host: MainActivity) : Screen(host) {
    override val title = "Library"
    override fun build(): View {
        val sv = ScrollView(host)
        val b = host.vbox()
        b.setPadding(host.dp(16), host.dp(8), host.dp(16), host.dp(24))
        sv.addView(b)
        b.note("Your personal data. It is stored only on this phone.")
        b.choiceRow("Chat history", "Search, pin, archive, export") { host.push(historyScreen(host)) }
        b.choiceRow("Notes", "Write and search notes (offline)") { host.push(notesScreen(host)) }
        b.choiceRow("Tasks", "A simple to-do list (offline)") { host.push(tasksScreen(host)) }
        b.choiceRow("Memory", "What ULTRON may remember about you") { host.push(memoryScreen(host)) }
        return sv
    }
}

// ---------------- History ----------------
fun historyScreen(host: MainActivity): Screen = HistoryScreen(host)

private class HistoryScreen(host: MainActivity) : Screen(host) {
    override val title = "History"
    private var query = ""
    private var archived = false
    private var limit = 30
    private lateinit var listBox: LinearLayout

    override fun build(): View {
        val sv = ScrollView(host)
        val b = host.vbox()
        b.setPadding(host.dp(16), host.dp(8), host.dp(16), host.dp(24))
        sv.addView(b)
        val search = host.edit("Search chats and messages")
        search.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        search.setSingleLine(true)
        search.setOnEditorActionListener { _, _, _ ->
            query = search.text.toString(); limit = 30; reload(); host.hideKeyboard(); true
        }
        b.addView(search, lp().m(host, b = 8))
        val row = host.hbox()
        row.addView(host.btn("Showing: active") { }.also { v ->
            v.setOnClickListener { archived = !archived; limit = 30; v.text = if (archived) "Showing: archived" else "Showing: active"; reload() }
        }, lp(0, WRAP, 1f).m(host, r = 6))
        row.addView(host.btn("Export all") { exportAll() }, lp(0, WRAP, 1f).m(host, r = 6))
        row.addView(host.btn("Import") { importAll() }, lp(0, WRAP, 1f))
        b.addView(row, lp().m(host, b = 8))
        listBox = host.vbox()
        b.addView(listBox, lp())
        reload()
        return sv
    }

    override fun onShow() { if (::listBox.isInitialized) reload() }

    private fun reload() {
        listBox.removeAllViews()
        val items = host.app.db.conversations(query, archived, limit + 1, 0)
        if (items.isEmpty()) listBox.addView(host.tv("No conversations found.", 14f, Pal.sub))
        for (c in items.take(limit)) {
            val card = host.card(10)
            val t = host.tv((if (c.pinned) "[pinned] " else "") + c.title, 15f, Pal.text, true)
            t.maxLines = 2
            t.ellipsize = TextUtils.TruncateAt.END
            card.addView(t)
            card.addView(host.tv(fmtTime(c.updated) + (if (c.model.isNotEmpty()) " - " + c.model else ""), 11f, Pal.sub))
            card.setOnClickListener { host.openChat(convId = c.id) }
            card.setOnLongClickListener { menu(c.id, c.title, c.pinned, c.archived); true }
            val more = host.tv("Options", 12f, Pal.accent, true)
            more.setPadding(0, host.dp(6), 0, 0)
            more.setOnClickListener { menu(c.id, c.title, c.pinned, c.archived) }
            card.addView(more)
            listBox.addView(card, lp().m(host, b = 6))
        }
        if (items.size > limit) listBox.addView(host.btn("Load more") { limit += 30; reload() })
    }

    private fun menu(id: Long, title: String, pinned: Boolean, arch: Boolean) {
        val opts = listOf("Rename", if (pinned) "Unpin" else "Pin", if (arch) "Unarchive" else "Archive", "Share as text", "Delete")
        host.choose(title, opts) { i ->
            val db = host.app.db
            when (i) {
                0 -> host.promptText("Rename chat", title) { s -> if (s.isNotBlank()) { db.renameConversation(id, s.trim()); reload() } }
                1 -> { db.setPinned(id, !pinned); reload() }
                2 -> { db.setArchived(id, !arch); reload() }
                3 -> {
                    val sb = StringBuilder("# ").append(title).append("\n\n")
                    for (m in db.messages(id, 2000)) {
                        sb.append(if (m.role == "user") "**You**" else "**Assistant**").append(" (").append(fmtTime(m.ts)).append(")\n\n").append(m.content).append("\n\n---\n\n")
                    }
                    host.shareText(sb.toString(), title)
                }
                4 -> host.confirm("Delete chat?", "This permanently deletes the conversation from this phone.", "Delete") { db.deleteConversation(id); reload() }
            }
        }
    }

    private fun exportAll() {
        host.saveFile("ultron-backup.json", "application/json") { out -> Exporter.exportAll(host.app.db, out) }
    }

    private fun importAll() {
        host.openFile(arrayOf("application/json", "text/*", "application/octet-stream")) { uri ->
            Thread {
                try {
                    val ins = host.contentResolver.openInputStream(uri)
                    if (ins == null) throw IllegalStateException("Could not open the file")
                    val n = ins.use { Exporter.importAll(host.app.db, it) }
                    host.runOnUiThread { host.toast("Imported $n items"); reload() }
                } catch (e: Exception) {
                    host.runOnUiThread { host.toast("Import failed: " + (e.message ?: "invalid file")) }
                }
            }.start()
        }
    }
}

// ---------------- Notes ----------------
fun notesScreen(host: MainActivity): Screen = NotesScreen(host)

private class NotesScreen(host: MainActivity) : Screen(host) {
    override val title = "Notes"
    private var query = ""
    private lateinit var listBox: LinearLayout

    override fun build(): View {
        val sv = ScrollView(host)
        val b = host.vbox()
        b.setPadding(host.dp(16), host.dp(8), host.dp(16), host.dp(24))
        sv.addView(b)
        val search = host.edit("Search notes")
        search.setSingleLine(true)
        search.setOnEditorActionListener { _, _, _ -> query = search.text.toString(); reload(); host.hideKeyboard(); true }
        search.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        b.addView(search, lp().m(host, b = 8))
        b.button("New note", true) { host.push(NoteEditScreen(host, 0)) }
        listBox = host.vbox()
        b.addView(listBox, lp())
        reload()
        return sv
    }

    override fun onShow() { if (::listBox.isInitialized) reload() }

    private fun reload() {
        listBox.removeAllViews()
        val items = host.app.db.notes(query)
        if (items.isEmpty()) listBox.addView(host.tv("No notes yet.", 14f, Pal.sub))
        for (n in items) {
            val c = host.card(10)
            c.addView(host.tv(n.title.ifBlank { "(untitled)" }, 15f, Pal.text, true))
            c.addView(host.tv(n.body.take(90).replace("\n", " "), 12f, Pal.sub))
            c.addView(host.tv(fmtTime(n.updated), 11f, Pal.sub))
            c.setOnClickListener { host.push(NoteEditScreen(host, n.id)) }
            listBox.addView(c, lp().m(host, b = 6))
        }
    }
}

private class NoteEditScreen(host: MainActivity, private var noteId: Long) : Screen(host) {
    override val title = "Note"
    private lateinit var t: android.widget.EditText
    private lateinit var body: android.widget.EditText
    private var deleted = false

    override fun build(): View {
        val sv = ScrollView(host)
        val b = host.vbox()
        b.setPadding(host.dp(16), host.dp(8), host.dp(16), host.dp(24))
        sv.addView(b)
        val existing = if (noteId > 0) host.app.db.note(noteId) else null
        t = host.edit("Title")
        t.setText(existing?.title ?: "")
        body = host.edit("Write here...", true)
        body.minLines = 8
        body.gravity = android.view.Gravity.TOP
        body.setText(existing?.body ?: "")
        b.addView(t, lp().m(host, b = 8))
        b.addView(body, lp().m(host, b = 8))
        b.note("Notes save automatically when you leave this page.")
        b.button("Share") { host.shareText(body.text.toString(), t.text.toString().ifBlank { "Note" }) }
        if (noteId > 0) b.button("Delete note") {
            host.confirm("Delete note?", "This cannot be undone.", "Delete") {
                host.app.db.deleteNote(noteId); deleted = true; host.goBack()
            }
        }
        return sv
    }

    override fun onHide() {
        if (deleted || !::t.isInitialized) return
        val ti = t.text.toString().trim()
        val bo = body.text.toString()
        if (ti.isEmpty() && bo.isBlank()) return
        noteId = host.app.db.saveNote(noteId, ti, bo)
    }
}

// ---------------- Tasks ----------------
fun tasksScreen(host: MainActivity): Screen = TasksScreen(host)

private class TasksScreen(host: MainActivity) : Screen(host) {
    override val title = "Tasks"
    private lateinit var listBox: LinearLayout

    override fun build(): View {
        val sv = ScrollView(host)
        val b = host.vbox()
        b.setPadding(host.dp(16), host.dp(8), host.dp(16), host.dp(24))
        sv.addView(b)
        val row = host.hbox()
        val e = host.edit("New task")
        e.setSingleLine(true)
        row.addView(e, lp(0, WRAP, 1f).m(host, r = 8))
        row.addView(host.btn("Add", true) {
            val s = e.text.toString().trim()
            if (s.isNotEmpty()) { host.app.db.addTask(s); e.setText(""); reload() }
        })
        b.addView(row, lp().m(host, b = 8))
        listBox = host.vbox()
        b.addView(listBox, lp())
        b.button("Clear completed") {
            host.confirm("Clear completed tasks?", "Completed tasks will be deleted.", "Clear") { host.app.db.clearDoneTasks(); reload() }
        }
        reload()
        return sv
    }

    override fun onShow() { if (::listBox.isInitialized) reload() }

    private fun reload() {
        listBox.removeAllViews()
        val items = host.app.db.tasks()
        if (items.isEmpty()) listBox.addView(host.tv("No tasks.", 14f, Pal.sub))
        for (t in items) {
            val r = host.hbox()
            r.background = com.arko.ultronai.ui.rounded(Pal.card, host.dp(12).toFloat())
            r.setPadding(host.dp(10), host.dp(8), host.dp(6), host.dp(8))
            val mark = host.tv(if (t.done) "[x]" else "[ ]", 15f, Pal.accent, true)
            mark.setPadding(0, 0, host.dp(10), 0)
            val txt = host.tv(t.title, 15f, if (t.done) Pal.sub else Pal.text)
            if (t.done) txt.paintFlags = txt.paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
            r.addView(mark)
            r.addView(txt, lp(0, WRAP, 1f))
            r.addView(host.btn("Delete") { host.app.db.deleteTask(t.id); reload() })
            r.setOnClickListener { host.app.db.setTaskDone(t.id, !t.done); reload() }
            listBox.addView(r, lp().m(host, b = 6))
        }
    }
}

// ---------------- Memory ----------------
fun memoryScreen(host: MainActivity): Screen = FormScreen(host, "Memory", true) { fs, b ->
    val p = host.app.prefs
    val db = host.app.db
    b.note("Memory is separate from chat history. ULTRON only remembers what you add here (or choose to save from a message). Nothing is saved automatically. Please do not store passwords, health, financial or other sensitive details.")
    b.toggleRow("Use memory in chats", "When on, saved items are sent to your AI provider with each request.", p.bool("memory_on", true)) { p.put("memory_on", it) }
    b.button("Add memory", true) {
        host.choose("Category", Personality.memoryCategories) { ci ->
            host.promptText("New memory", "", "", true) { s ->
                if (s.isNotBlank()) { db.addMemory(Personality.memoryCategories[ci], s.trim()); fs.refresh() }
            }
        }
    }
    val items = db.memories()
    b.heading("Saved (" + items.size + ")")
    if (items.isEmpty()) b.note("Nothing saved.")
    for (mm in items) {
        val c = host.card(10)
        c.addView(host.tv(mm.category, 11f, Pal.sub))
        c.addView(host.tv(mm.text, 14f, Pal.text))
        val r = host.hbox()
        r.addView(host.btn("Edit") {
            host.promptText("Edit memory", mm.text, "", true) { s -> if (s.isNotBlank()) { db.updateMemory(mm.id, s.trim()); fs.refresh() } }
        }, lp(WRAP, WRAP).m(host, r = 8, t = 6))
        r.addView(host.btn("Delete") { db.deleteMemory(mm.id); fs.refresh() }, lp(WRAP, WRAP).m(host, t = 6))
        c.addView(r)
        b.addView(c, lp().m(host, b = 6))
    }
    if (items.isNotEmpty()) b.button("Clear all memory") {
        host.confirm("Clear all memory?", "All saved memory items will be deleted.", "Clear all") { db.clearMemories(); fs.refresh() }
    }
}
