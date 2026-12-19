package com.arko.ultronai.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Conv(
    val id: Long, val title: String, val updated: Long,
    val pinned: Boolean, val archived: Boolean, val provider: String, val model: String
)

data class Msg(val id: Long, val convId: Long, val role: String, val content: String, val ts: Long)
data class Mem(val id: Long, val category: String, val text: String, val ts: Long)
data class Note(val id: Long, val title: String, val body: String, val updated: Long)
data class Task(val id: Long, val title: String, val done: Boolean, val created: Long)
data class ActionRow(val id: Long, val ts: Long, val kind: String, val detail: String, val result: String)

class Db(private val ctx: Context) : SQLiteOpenHelper(ctx, "ultron.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE conversations(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, created INTEGER NOT NULL, updated INTEGER NOT NULL, pinned INTEGER NOT NULL DEFAULT 0, archived INTEGER NOT NULL DEFAULT 0, provider TEXT, model TEXT)")
        db.execSQL("CREATE TABLE messages(id INTEGER PRIMARY KEY AUTOINCREMENT, conv_id INTEGER NOT NULL, role TEXT NOT NULL, content TEXT NOT NULL, ts INTEGER NOT NULL, provider TEXT, model TEXT)")
        db.execSQL("CREATE INDEX idx_messages_conv ON messages(conv_id, id)")
        db.execSQL("CREATE TABLE memories(id INTEGER PRIMARY KEY AUTOINCREMENT, category TEXT NOT NULL, text TEXT NOT NULL, ts INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE notes(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, body TEXT NOT NULL, updated INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE tasks(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, done INTEGER NOT NULL DEFAULT 0, created INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE actions(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER NOT NULL, kind TEXT NOT NULL, detail TEXT NOT NULL, result TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 is the first schema. Future versions must migrate, never drop user data.
    }

    private fun <T> query(sql: String, args: Array<String> = emptyArray(), map: (Cursor) -> T): List<T> {
        val out = ArrayList<T>()
        readableDatabase.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) out.add(map(c))
        }
        return out
    }

    fun inTransaction(block: () -> Unit) {
        val d = writableDatabase
        d.beginTransaction()
        try {
            block()
            d.setTransactionSuccessful()
        } finally {
            d.endTransaction()
        }
    }

    fun fileSize(): Long = ctx.getDatabasePath("ultron.db").let { if (it.exists()) it.length() else 0L }

    // ---------- conversations ----------
    fun newConversation(title: String, provider: String, model: String, ts: Long = System.currentTimeMillis(), pinned: Boolean = false): Long {
        val v = ContentValues()
        v.put("title", title); v.put("created", ts); v.put("updated", ts)
        v.put("pinned", if (pinned) 1 else 0); v.put("archived", 0)
        v.put("provider", provider); v.put("model", model)
        return writableDatabase.insert("conversations", null, v)
    }

    fun addMessage(convId: Long, role: String, content: String, provider: String, model: String, ts: Long = System.currentTimeMillis()): Long {
        val v = ContentValues()
        v.put("conv_id", convId); v.put("role", role); v.put("content", content)
        v.put("ts", ts); v.put("provider", provider); v.put("model", model)
        val id = writableDatabase.insert("messages", null, v)
        val u = ContentValues()
        u.put("updated", ts)
        writableDatabase.update("conversations", u, "id=?", arrayOf(convId.toString()))
        return id
    }

    fun messages(convId: Long, limit: Int): List<Msg> = query(
        "SELECT id,conv_id,role,content,ts FROM (SELECT id,conv_id,role,content,ts FROM messages WHERE conv_id=? ORDER BY id DESC LIMIT $limit) ORDER BY id ASC",
        arrayOf(convId.toString())
    ) { c -> Msg(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), c.getLong(4)) }

    fun messageCount(convId: Long): Int =
        query("SELECT COUNT(*) FROM messages WHERE conv_id=?", arrayOf(convId.toString())) { c -> c.getInt(0) }.firstOrNull() ?: 0

    fun deleteMessagesFrom(convId: Long, msgId: Long) {
        writableDatabase.delete("messages", "conv_id=? AND id>=?", arrayOf(convId.toString(), msgId.toString()))
    }

    fun conversation(id: Long): Conv? = query(
        "SELECT id,title,updated,pinned,archived,provider,model FROM conversations WHERE id=?", arrayOf(id.toString())
    ) { c -> toConv(c) }.firstOrNull()

    private fun toConv(c: Cursor) = Conv(
        c.getLong(0), c.getString(1), c.getLong(2), c.getInt(3) == 1, c.getInt(4) == 1,
        c.getString(5) ?: "", c.getString(6) ?: ""
    )

    fun conversations(search: String?, archived: Boolean, limit: Int, offset: Int): List<Conv> {
        val args = ArrayList<String>()
        var where = "archived=" + (if (archived) "1" else "0")
        if (!search.isNullOrBlank()) {
            where += " AND (title LIKE ? OR id IN (SELECT conv_id FROM messages WHERE content LIKE ?))"
            val p = "%" + search.trim() + "%"
            args.add(p); args.add(p)
        }
        return query(
            "SELECT id,title,updated,pinned,archived,provider,model FROM conversations WHERE $where ORDER BY pinned DESC, updated DESC LIMIT $limit OFFSET $offset",
            args.toTypedArray()
        ) { c -> toConv(c) }
    }

    fun allConversationIds(): List<Long> =
        query("SELECT id FROM conversations ORDER BY id ASC") { c -> c.getLong(0) }

    fun conversationCount(): Int = query("SELECT COUNT(*) FROM conversations") { c -> c.getInt(0) }.firstOrNull() ?: 0

    fun renameConversation(id: Long, title: String) {
        val v = ContentValues(); v.put("title", title)
        writableDatabase.update("conversations", v, "id=?", arrayOf(id.toString()))
    }

    fun setPinned(id: Long, pinned: Boolean) {
        val v = ContentValues(); v.put("pinned", if (pinned) 1 else 0)
        writableDatabase.update("conversations", v, "id=?", arrayOf(id.toString()))
    }

    fun setArchived(id: Long, archived: Boolean) {
        val v = ContentValues(); v.put("archived", if (archived) 1 else 0)
        writableDatabase.update("conversations", v, "id=?", arrayOf(id.toString()))
    }

    fun deleteConversation(id: Long) {
        inTransaction {
            writableDatabase.delete("messages", "conv_id=?", arrayOf(id.toString()))
            writableDatabase.delete("conversations", "id=?", arrayOf(id.toString()))
        }
    }

    // ---------- memories ----------
    fun memories(): List<Mem> = query("SELECT id,category,text,ts FROM memories ORDER BY id ASC") { c ->
        Mem(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3))
    }

    fun addMemory(category: String, text: String, ts: Long = System.currentTimeMillis()): Long {
        val v = ContentValues(); v.put("category", category); v.put("text", text); v.put("ts", ts)
        return writableDatabase.insert("memories", null, v)
    }

    fun updateMemory(id: Long, text: String) {
        val v = ContentValues(); v.put("text", text)
        writableDatabase.update("memories", v, "id=?", arrayOf(id.toString()))
    }

    fun deleteMemory(id: Long) { writableDatabase.delete("memories", "id=?", arrayOf(id.toString())) }
    fun clearMemories() { writableDatabase.delete("memories", null, null) }

    // ---------- notes ----------
    fun notes(search: String?): List<Note> {
        val args = ArrayList<String>()
        var where = "1=1"
        if (!search.isNullOrBlank()) {
            where = "(title LIKE ? OR body LIKE ?)"
            val p = "%" + search.trim() + "%"
            args.add(p); args.add(p)
        }
        return query("SELECT id,title,body,updated FROM notes WHERE $where ORDER BY updated DESC LIMIT 300", args.toTypedArray()) { c ->
            Note(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3))
        }
    }

    fun note(id: Long): Note? = query("SELECT id,title,body,updated FROM notes WHERE id=?", arrayOf(id.toString())) { c ->
        Note(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3))
    }.firstOrNull()

    fun saveNote(id: Long, title: String, body: String, ts: Long = System.currentTimeMillis()): Long {
        val v = ContentValues(); v.put("title", title); v.put("body", body); v.put("updated", ts)
        return if (id <= 0) writableDatabase.insert("notes", null, v)
        else { writableDatabase.update("notes", v, "id=?", arrayOf(id.toString())); id }
    }

    fun deleteNote(id: Long) { writableDatabase.delete("notes", "id=?", arrayOf(id.toString())) }

    // ---------- tasks ----------
    fun tasks(): List<Task> = query("SELECT id,title,done,created FROM tasks ORDER BY done ASC, id DESC LIMIT 500") { c ->
        Task(c.getLong(0), c.getString(1), c.getInt(2) == 1, c.getLong(3))
    }

    fun openTaskCount(): Int = query("SELECT COUNT(*) FROM tasks WHERE done=0") { c -> c.getInt(0) }.firstOrNull() ?: 0

    fun addTask(title: String, done: Boolean = false, ts: Long = System.currentTimeMillis()): Long {
        val v = ContentValues(); v.put("title", title); v.put("done", if (done) 1 else 0); v.put("created", ts)
        return writableDatabase.insert("tasks", null, v)
    }

    fun setTaskDone(id: Long, done: Boolean) {
        val v = ContentValues(); v.put("done", if (done) 1 else 0)
        writableDatabase.update("tasks", v, "id=?", arrayOf(id.toString()))
    }

    fun deleteTask(id: Long) { writableDatabase.delete("tasks", "id=?", arrayOf(id.toString())) }
    fun clearDoneTasks() { writableDatabase.delete("tasks", "done=1", null) }

    // ---------- action history ----------
    fun logAction(kind: String, detail: String, result: String) {
        val v = ContentValues()
        v.put("ts", System.currentTimeMillis()); v.put("kind", kind); v.put("detail", detail); v.put("result", result)
        writableDatabase.insert("actions", null, v)
    }

    fun actions(): List<ActionRow> = query("SELECT id,ts,kind,detail,result FROM actions ORDER BY id DESC LIMIT 50") { c ->
        ActionRow(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), c.getString(4))
    }

    // ---------- wipe ----------
    fun deleteAllUserData() {
        inTransaction {
            for (t in listOf("messages", "conversations", "memories", "notes", "tasks", "actions")) {
                writableDatabase.delete(t, null, null)
            }
        }
    }
}
