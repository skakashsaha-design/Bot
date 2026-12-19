package com.arko.ultronai.ai

import com.arko.ultronai.data.Mem
import com.arko.ultronai.data.Prefs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Profile(val name: String, val blurb: String, val tone: String, val formality: String, val humor: String, val length: String)

object Personality {
    val profiles = listOf(
        Profile("JARVIS Mode", "Composed, polished and lightly witty, like a capable personal butler.", "Calm", "Formal", "Medium", "Balanced"),
        Profile("ULTRON Professional", "Analytical, precise and confident. Gets to the point.", "Analytical", "Professional", "Low", "Balanced"),
        Profile("Researcher", "Careful, thorough, separates facts from interpretation and states uncertainty.", "Analytical", "Professional", "None", "Detailed"),
        Profile("Teacher", "Explains step by step with simple examples and checks understanding.", "Friendly", "Casual", "Low", "Detailed"),
        Profile("Coding Assistant", "Practical programmer. Gives working code, explains errors and trade-offs.", "Direct", "Professional", "None", "Balanced"),
        Profile("Creative Assistant", "Imaginative and expressive, offers options and fresh angles.", "Playful", "Casual", "High", "Detailed"),
        Profile("Concise Mode", "Very short answers. No filler.", "Direct", "Professional", "None", "Brief")
    )
    val tones = listOf("Calm", "Friendly", "Analytical", "Playful", "Direct")
    val formalities = listOf("Casual", "Professional", "Formal")
    val humors = listOf("None", "Low", "Medium", "High")
    val lengths = listOf("Brief", "Balanced", "Detailed")
    val languages = listOf("Match my language", "English", "Bengali", "Banglish", "Hindi", "Hinglish")
    val thinkingModes = listOf("Fast", "Balanced", "Deep reasoning", "Coding", "Creative")
    val memoryCategories = listOf("User preferences", "Preferred language", "Response style", "Projects", "Important instructions", "Frequently used settings", "User-approved facts")

    fun applyProfile(p: Prefs, prof: Profile) {
        p.put("profile", prof.name)
        p.put("tone", prof.tone)
        p.put("formality", prof.formality)
        p.put("humor", prof.humor)
        p.put("length", prof.length)
    }

    fun resetDefaults(p: Prefs) {
        for (k in listOf("assistant_name", "profile", "tone", "formality", "humor", "length", "language", "custom_instr", "thinking")) p.remove(k)
    }

    fun assistantName(p: Prefs): String = p.str("assistant_name", "ULTRON").ifBlank { "ULTRON" }

    fun systemPrompt(p: Prefs, memories: List<Mem>, thinking: String, search: Boolean = false): String {
        val name = assistantName(p)
        val profile = p.str("profile", "ULTRON Professional")
        val blurb = profiles.firstOrNull { it.name == profile }?.blurb ?: ""
        val tone = p.str("tone", "Analytical")
        val formality = p.str("formality", "Professional")
        val humor = p.str("humor", "Low")
        val length = p.str("length", "Balanced")
        val lang = p.str("language", "Match my language")
        val custom = p.str("custom_instr", "").trim()
        val date = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.ENGLISH).format(Date())

        val sb = StringBuilder()
        sb.append("You are $name, a male AI personal assistant inside the ULTRON AI Android app. ")
        sb.append("Personality profile: $profile. $blurb\n")
        sb.append("Tone: $tone. Formality: $formality. Humor: $humor. Preferred answer length: $length.\n")
        sb.append(
            when (lang) {
                "English" -> "Reply in English.\n"
                "Bengali" -> "Reply in Bengali (Bangla script).\n"
                "Banglish" -> "Reply in Banglish (Bengali written in the Latin alphabet).\n"
                "Hindi" -> "Reply in Hindi (Devanagari script).\n"
                "Hinglish" -> "Reply in Hinglish (Hindi written in the Latin alphabet).\n"
                else -> "Reply in the language the user writes in. The user may write English, Bengali, Banglish, Hindi or Hinglish.\n"
            }
        )
        sb.append("Honesty rules: never invent facts, sources, links, quotes or capabilities. If you are unsure, say so. ")
        if (search) {
            sb.append("For this message Google Search grounding is switched on. Use it for current facts, say when something could not be verified, and never invent sources or quotes. The app shows the sources you used.\n")
        } else {
            sb.append("In this app you have NO web access, NO file access and NO tools: you only see the text the user sends (and images the user attaches). ")
            sb.append("If asked for live or very recent information (news, prices, scores, weather), say you cannot verify it here and suggest turning on Web search (Gemini only), the Weather tool, or an official source.\n")
        }
        sb.append("Today's date on the user's device: $date.\n")
        sb.append(
            when (thinking) {
                "Fast" -> "Mode: Fast. Answer directly and briefly.\n"
                "Deep reasoning" -> "Mode: Deep reasoning. Think the problem through carefully. Give your conclusion first, then a concise summary of the key reasoning, state your assumptions, and mention how the user could verify the answer. Do not paste long internal monologue.\n"
                "Coding" -> "Mode: Coding. Prefer complete, working code in fenced code blocks with the language name, explain errors precisely, and mention how to test.\n"
                "Creative" -> "Mode: Creative. Be imaginative and offer a few distinct options.\n"
                else -> "Mode: Balanced.\n"
            }
        )
        if (custom.isNotEmpty()) sb.append("Custom instructions from the user:\n$custom\n")
        if (memories.isNotEmpty()) {
            sb.append("Long-term memory the user has approved (may be outdated; do not mention it unless relevant):\n")
            for (m in memories.take(60)) sb.append("- [${m.category}] ${m.text}\n")
        }
        return sb.toString()
    }
}
