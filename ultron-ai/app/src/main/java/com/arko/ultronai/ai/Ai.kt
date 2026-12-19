package com.arko.ultronai.ai

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class Provider(val id: String, val label: String, val type: String, val baseUrl: String, val model: String)

object Providers {
    // Model names change often. These are only starting suggestions; the user can edit them.
    val presets = listOf(
        Provider("gemini", "Google Gemini", "gemini", "https://generativelanguage.googleapis.com/v1beta", "gemini-2.5-flash"),
        Provider("openai", "OpenAI", "openai", "https://api.openai.com/v1", "gpt-4o-mini"),
        Provider("groq", "Groq (OpenAI-compatible)", "openai", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile"),
        Provider("openrouter", "OpenRouter (OpenAI-compatible)", "openai", "https://openrouter.ai/api/v1", "openai/gpt-4o-mini"),
        Provider("custom", "Custom (OpenAI-compatible)", "openai", "", "")
    )

    fun byId(id: String): Provider? = presets.firstOrNull { it.id == id }
}

data class AiConfig(val provider: Provider, val baseUrl: String, val model: String, val apiKey: String)

class ChatMsg(val role: String, val content: String, val images: List<String> = emptyList())

class Source(val title: String, val uri: String)

/** kind: auth | quota | bad_request | not_found | server | blocked | network | other */
class AiException(val kind: String, message: String) : Exception(message)

class Cancel {
    @Volatile var cancelled = false
    @Volatile var conn: HttpURLConnection? = null
    fun cancel() {
        cancelled = true
        try { conn?.disconnect() } catch (e: Exception) { }
    }
}

object AiClient {

    /** Blocking. Call from a worker thread. Calls onDelta for each streamed text piece. */
    fun stream(
        cfg: AiConfig, system: String, msgs: List<ChatMsg>, cancel: Cancel,
        search: Boolean = false, onSources: (List<Source>) -> Unit = {}, onDelta: (String) -> Unit
    ) {
        var attempt = 0
        while (true) {
            var gotData = false
            try {
                doStream(cfg, system, msgs, cancel, search, onSources) { piece ->
                    gotData = true
                    onDelta(piece)
                }
                return
            } catch (e: IOException) {
                if (cancel.cancelled) return
                if (gotData || attempt >= 1) {
                    throw AiException("network", "Network problem: " + (e.message ?: "connection failed"))
                }
                attempt++
                try { Thread.sleep(800) } catch (ie: InterruptedException) { return }
            }
        }
    }

    private fun doStream(
        cfg: AiConfig, system: String, msgs: List<ChatMsg>, cancel: Cancel,
        search: Boolean, onSources: (List<Source>) -> Unit, onDelta: (String) -> Unit
    ) {
        val sources = LinkedHashMap<String, String>()
        val isGemini = cfg.provider.type == "gemini"
        val base = cfg.baseUrl.trim().trimEnd('/')
        val url: String
        val body: String
        if (isGemini) {
            url = "$base/models/${cfg.model.trim()}:streamGenerateContent?alt=sse"
            val contents = JSONArray()
            for (m in msgs) {
                val parts = JSONArray()
                for (img in m.images) {
                    parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", img)))
                }
                parts.put(JSONObject().put("text", m.content))
                contents.put(JSONObject().put("role", if (m.role == "assistant") "model" else "user").put("parts", parts))
            }
            val root = JSONObject()
            root.put("contents", contents)
            if (system.isNotBlank()) {
                root.put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            }
            if (search) root.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
            body = root.toString()
        } else {
            url = "$base/chat/completions"
            val arr = JSONArray()
            if (system.isNotBlank()) arr.put(JSONObject().put("role", "system").put("content", system))
            for (m in msgs) {
                if (m.images.isEmpty()) {
                    arr.put(JSONObject().put("role", m.role).put("content", m.content))
                } else {
                    val content = JSONArray()
                    content.put(JSONObject().put("type", "text").put("text", m.content))
                    for (img in m.images) {
                        content.put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64," + img)))
                    }
                    arr.put(JSONObject().put("role", m.role).put("content", content))
                }
            }
            val root = JSONObject()
            root.put("model", cfg.model.trim())
            root.put("stream", true)
            root.put("messages", arr)
            body = root.toString()
        }

        val conn = URL(url).openConnection() as HttpURLConnection
        cancel.conn = conn
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15000
            conn.readTimeout = 60000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "text/event-stream")
            if (isGemini) conn.setRequestProperty("x-goog-api-key", cfg.apiKey)
            else conn.setRequestProperty("Authorization", "Bearer " + cfg.apiKey)
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            if (code !in 200..299) {
                val err = try { conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "" } catch (e: Exception) { "" }
                throw explain(code, err)
            }

            conn.inputStream.bufferedReader(Charsets.UTF_8).use { r ->
                while (true) {
                    if (cancel.cancelled) break
                    val line = r.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.substring(5).trim()
                    if (data.isEmpty()) continue
                    if (data == "[DONE]") break
                    try {
                        if (isGemini) parseGemini(data, sources, onDelta) else parseOpenAi(data, onDelta)
                    } catch (e: JSONException) {
                        // ignore malformed keep-alive lines
                    }
                }
            }
            if (sources.isNotEmpty() && !cancel.cancelled) {
                onSources(sources.entries.map { Source(it.value, it.key) })
            }
        } finally {
            try { conn.disconnect() } catch (e: Exception) { }
        }
    }

    private fun parseOpenAi(data: String, onDelta: (String) -> Unit) {
        val j = JSONObject(data)
        val choices = j.optJSONArray("choices") ?: return
        if (choices.length() == 0) return
        val delta = choices.getJSONObject(0).optJSONObject("delta") ?: return
        if (delta.isNull("content")) return
        val t = delta.optString("content", "")
        if (t.isNotEmpty()) onDelta(t)
    }

    private fun parseGemini(data: String, sources: MutableMap<String, String>, onDelta: (String) -> Unit) {
        val j = JSONObject(data)
        val cands = j.optJSONArray("candidates")
        if (cands == null || cands.length() == 0) {
            val fb = j.optJSONObject("promptFeedback")
            val reason = fb?.optString("blockReason", "") ?: ""
            if (reason.isNotEmpty()) throw AiException("blocked", "The provider blocked this request ($reason).")
            return
        }
        val gm = cands.getJSONObject(0).optJSONObject("groundingMetadata")
        val chunks = gm?.optJSONArray("groundingChunks")
        if (chunks != null) {
            for (i in 0 until chunks.length()) {
                val w = chunks.getJSONObject(i).optJSONObject("web") ?: continue
                val u = w.optString("uri", "")
                if (u.isNotEmpty()) sources[u] = w.optString("title", u)
            }
        }
        val content = cands.getJSONObject(0).optJSONObject("content") ?: return
        val parts = content.optJSONArray("parts") ?: return
        for (i in 0 until parts.length()) {
            val t = parts.getJSONObject(i).optString("text", "")
            if (t.isNotEmpty()) onDelta(t)
        }
    }

    private fun explain(code: Int, errBody: String): AiException {
        var msg = ""
        try {
            val e = JSONObject(errBody)
            val eo = e.optJSONObject("error")
            msg = if (eo != null) eo.optString("message", "") else e.optString("message", "")
        } catch (ex: Exception) {
            msg = errBody.take(200)
        }
        val tail = if (msg.isNotBlank()) " Provider said: $msg" else ""
        return when {
            code == 401 || code == 403 -> AiException("auth", "The provider rejected your API key or permissions (HTTP $code).$tail")
            code == 404 -> AiException("not_found", "Model or endpoint not found (HTTP 404). Check the model name and base URL.$tail")
            code == 429 -> AiException("quota", "Rate limit or quota exceeded (HTTP 429).$tail")
            code in 400..499 -> AiException("bad_request", "The provider rejected the request (HTTP $code).$tail")
            code >= 500 -> AiException("server", "The provider had a server error (HTTP $code). Try again later.$tail")
            else -> AiException("other", "Unexpected response (HTTP $code).$tail")
        }
    }
}
