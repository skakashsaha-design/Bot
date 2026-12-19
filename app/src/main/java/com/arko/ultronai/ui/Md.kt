package com.arko.ultronai.ui

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan

/** Very small Markdown subset: headings, bullets, **bold**, `code`, and ``` fenced code blocks. Tables and math are shown as plain text. */
object Md {
    class Part(val code: Boolean, val lang: String, val text: String)

    private val fence = Regex("```([A-Za-z0-9_+#.-]*)[ \\t]*\\r?\\n?([\\s\\S]*?)```")

    fun split(textIn: String): List<Part> {
        var text = textIn
        // an unfinished code block (stopped generation) is closed so it still renders as code
        if (Regex("```").findAll(text).count() % 2 == 1) text += "\n```"
        val out = ArrayList<Part>()
        var last = 0
        for (m in fence.findAll(text)) {
            if (m.range.first > last) out.add(Part(false, "", text.substring(last, m.range.first)))
            out.add(Part(true, m.groupValues[1], m.groupValues[2].trimEnd('\n')))
            last = m.range.last + 1
        }
        if (last < text.length) out.add(Part(false, "", text.substring(last)))
        return out.filter { it.code || it.text.isNotBlank() }
    }

    fun block(src: String): CharSequence {
        val sb = SpannableStringBuilder()
        val lines = src.trim('\n').split("\n")
        for ((idx, raw) in lines.withIndex()) {
            val line = raw.trimEnd()
            val start = sb.length
            when {
                line.startsWith("### ") -> { sb.append(inline(line.substring(4))); heading(sb, start, 1.05f) }
                line.startsWith("## ") -> { sb.append(inline(line.substring(3))); heading(sb, start, 1.12f) }
                line.startsWith("# ") -> { sb.append(inline(line.substring(2))); heading(sb, start, 1.2f) }
                line.startsWith("- ") || line.startsWith("* ") -> { sb.append("\u2022 "); sb.append(inline(line.substring(2))) }
                else -> sb.append(inline(line))
            }
            if (idx < lines.size - 1) sb.append("\n")
        }
        return sb
    }

    private fun heading(sb: SpannableStringBuilder, start: Int, size: Float) {
        if (sb.length > start) {
            sb.setSpan(StyleSpan(Typeface.BOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(RelativeSizeSpan(size), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    fun inline(src: String): CharSequence {
        val sb = SpannableStringBuilder()
        var i = 0
        while (i < src.length) {
            if (src.startsWith("**", i)) {
                val e = src.indexOf("**", i + 2)
                if (e > i + 2) {
                    val st = sb.length
                    sb.append(inline(src.substring(i + 2, e)))
                    sb.setSpan(StyleSpan(Typeface.BOLD), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    i = e + 2
                    continue
                }
            }
            if (src[i] == '`') {
                val e = src.indexOf('`', i + 1)
                if (e > i + 1) {
                    val st = sb.length
                    sb.append(src.substring(i + 1, e))
                    sb.setSpan(TypefaceSpan("monospace"), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    sb.setSpan(BackgroundColorSpan(Pal.card2), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    i = e + 1
                    continue
                }
            }
            sb.append(src[i])
            i++
        }
        return sb
    }

    /** Text for text-to-speech: no code, links or formatting symbols. */
    fun speakable(src: String): String {
        var t = src
        t = Regex("```[\\s\\S]*?(```|$)").replace(t, " Code block omitted. ")
        t = Regex("https?://\\S+").replace(t, " link ")
        t = t.replace("**", "").replace("`", "").replace("|", " ")
        t = Regex("(?m)^#{1,6} ").replace(t, "")
        t = Regex("(?m)^[-*] ").replace(t, "")
        return t.trim()
    }
}
