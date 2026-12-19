package com.arko.ultronai.data

import android.util.JsonReader
import android.util.JsonToken
import android.util.JsonWriter
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.OutputStreamWriter

/** Export/import of the user's own data as one JSON file (format 1). Streams to keep RAM low. */
object Exporter {

    fun exportAll(db: Db, out: OutputStream) {
        val w = JsonWriter(OutputStreamWriter(out, Charsets.UTF_8))
        w.setIndent(" ")
        w.beginObject()
        w.name("app").value("ULTRON AI")
        w.name("format").value(1L)
        w.name("exportedAt").value(System.currentTimeMillis())

        w.name("conversations").beginArray()
        for (id in db.allConversationIds()) {
            val c = db.conversation(id) ?: continue
            w.beginObject()
            w.name("title").value(c.title)
            w.name("updated").value(c.updated)
            w.name("pinned").value(c.pinned)
            w.name("archived").value(c.archived)
            w.name("provider").value(c.provider)
            w.name("model").value(c.model)
            w.name("messages").beginArray()
            for (m in db.messages(id, 100000)) {
                w.beginObject()
                w.name("role").value(m.role)
                w.name("content").value(m.content)
                w.name("ts").value(m.ts)
                w.endObject()
            }
            w.endArray()
            w.endObject()
        }
        w.endArray()

        w.name("memories").beginArray()
        for (m in db.memories()) {
            w.beginObject()
            w.name("category").value(m.category)
            w.name("text").value(m.text)
            w.name("ts").value(m.ts)
            w.endObject()
        }
        w.endArray()

        w.name("notes").beginArray()
        for (n in db.notes(null)) {
            w.beginObject()
            w.name("title").value(n.title)
            w.name("body").value(n.body)
            w.name("updated").value(n.updated)
            w.endObject()
        }
        w.endArray()

        w.name("tasks").beginArray()
        for (t in db.tasks()) {
            w.beginObject()
            w.name("title").value(t.title)
            w.name("done").value(t.done)
            w.name("created").value(t.created)
            w.endObject()
        }
        w.endArray()

        w.endObject()
        w.flush()
        w.close()
    }

    /** Adds everything from an export file as NEW items. Never overwrites or deletes existing data. */
    fun importAll(db: Db, ins: InputStream): Int {
        val r = JsonReader(InputStreamReader(ins, Charsets.UTF_8))
        var count = 0
        db.inTransaction {
            r.beginObject()
            while (r.hasNext()) {
                when (r.nextName()) {
                    "conversations" -> {
                        r.beginArray()
                        while (r.hasNext()) { readConversation(db, r); count++ }
                        r.endArray()
                    }
                    "memories" -> {
                        r.beginArray()
                        while (r.hasNext()) {
                            var cat = "Facts"; var text = ""; var ts = System.currentTimeMillis()
                            r.beginObject()
                            while (r.hasNext()) {
                                when (r.nextName()) {
                                    "category" -> cat = r.nextString()
                                    "text" -> text = r.nextString()
                                    "ts" -> ts = r.nextLong()
                                    else -> r.skipValue()
                                }
                            }
                            r.endObject()
                            if (text.isNotBlank()) { db.addMemory(cat, text, ts); count++ }
                        }
                        r.endArray()
                    }
                    "notes" -> {
                        r.beginArray()
                        while (r.hasNext()) {
                            var title = ""; var body = ""; var ts = System.currentTimeMillis()
                            r.beginObject()
                            while (r.hasNext()) {
                                when (r.nextName()) {
                                    "title" -> title = r.nextString()
                                    "body" -> body = r.nextString()
                                    "updated" -> ts = r.nextLong()
                                    else -> r.skipValue()
                                }
                            }
                            r.endObject()
                            db.saveNote(0, title, body, ts); count++
                        }
                        r.endArray()
                    }
                    "tasks" -> {
                        r.beginArray()
                        while (r.hasNext()) {
                            var title = ""; var done = false; var ts = System.currentTimeMillis()
                            r.beginObject()
                            while (r.hasNext()) {
                                when (r.nextName()) {
                                    "title" -> title = r.nextString()
                                    "done" -> done = r.nextBoolean()
                                    "created" -> ts = r.nextLong()
                                    else -> r.skipValue()
                                }
                            }
                            r.endObject()
                            if (title.isNotBlank()) { db.addTask(title, done, ts); count++ }
                        }
                        r.endArray()
                    }
                    else -> r.skipValue()
                }
            }
            r.endObject()
        }
        r.close()
        return count
    }

    private fun readConversation(db: Db, r: JsonReader) {
        var title = "Imported chat"; var updated = System.currentTimeMillis()
        var pinned = false; var provider = ""; var model = ""
        val msgs = ArrayList<Triple<String, String, Long>>()
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "title" -> title = r.nextString()
                "updated" -> updated = r.nextLong()
                "pinned" -> pinned = r.nextBoolean()
                "provider" -> provider = if (r.peek() == JsonToken.NULL) { r.nextNull(); "" } else r.nextString()
                "model" -> model = if (r.peek() == JsonToken.NULL) { r.nextNull(); "" } else r.nextString()
                "messages" -> {
                    r.beginArray()
                    while (r.hasNext()) {
                        var role = "user"; var content = ""; var ts = updated
                        r.beginObject()
                        while (r.hasNext()) {
                            when (r.nextName()) {
                                "role" -> role = r.nextString()
                                "content" -> content = r.nextString()
                                "ts" -> ts = r.nextLong()
                                else -> r.skipValue()
                            }
                        }
                        r.endObject()
                        msgs.add(Triple(role, content, ts))
                    }
                    r.endArray()
                }
                else -> r.skipValue()
            }
        }
        r.endObject()
        val id = db.newConversation(title, provider, model, updated, pinned)
        for (m in msgs) db.addMessage(id, m.first, m.second, provider, model, m.third)
    }
}
