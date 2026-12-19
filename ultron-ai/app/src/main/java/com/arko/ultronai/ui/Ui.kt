package com.arko.ultronai.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.text.format.DateFormat
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat

object Ui {
    var scale = 1f
    var use24 = true
}

object Pal {
    var name = "cyber"
    var bg = Color.BLACK
    var card = Color.DKGRAY
    var card2 = Color.GRAY
    var text = Color.WHITE
    var sub = Color.LTGRAY
    var accent = Color.CYAN
    var onAccent = Color.BLACK
    var danger = Color.RED
    var ok = Color.GREEN

    val names = listOf("cyber", "dark", "amoled", "midnight", "light")
    val labels = mapOf(
        "cyber" to "Cyber blue", "dark" to "Dark", "amoled" to "AMOLED black",
        "midnight" to "Midnight", "light" to "Light"
    )

    fun apply(n: String) {
        name = if (n in names) n else "cyber"
        when (name) {
            "light" -> set("#F4F6FA", "#FFFFFF", "#E3E8F1", "#101828", "#5B6577", "#0067C7", "#FFFFFF", "#C62828", "#2E7D32")
            "dark" -> set("#121316", "#1D1F24", "#2A2D34", "#ECEEF2", "#9AA1AE", "#8AB4F8", "#0B1220", "#FF6B6B", "#6BD68A")
            "amoled" -> set("#000000", "#0E0E10", "#1A1A1E", "#F2F2F2", "#9A9A9A", "#00E5FF", "#001014", "#FF6B6B", "#6BD68A")
            "midnight" -> set("#0B1026", "#141B3A", "#1F2850", "#E8EBFA", "#9AA3C7", "#9C8CFF", "#10102A", "#FF7A7A", "#6BD68A")
            else -> set("#050B14", "#0C1A2B", "#14304B", "#E6F6FF", "#8DB1C7", "#00E5FF", "#001A22", "#FF6B6B", "#5BE49B")
        }
    }

    private fun set(bg: String, card: String, card2: String, text: String, sub: String, accent: String, onAccent: String, danger: String, ok: String) {
        this.bg = Color.parseColor(bg)
        this.card = Color.parseColor(card)
        this.card2 = Color.parseColor(card2)
        this.text = Color.parseColor(text)
        this.sub = Color.parseColor(sub)
        this.accent = Color.parseColor(accent)
        this.onAccent = Color.parseColor(onAccent)
        this.danger = Color.parseColor(danger)
        this.ok = Color.parseColor(ok)
    }
}

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun lp(w: Int = MATCH, h: Int = WRAP, weight: Float = 0f): LinearLayout.LayoutParams = LinearLayout.LayoutParams(w, h, weight)

fun LinearLayout.LayoutParams.m(ctx: Context, l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0): LinearLayout.LayoutParams {
    setMargins(ctx.dp(l), ctx.dp(t), ctx.dp(r), ctx.dp(b))
    return this
}

fun rounded(color: Int, radiusPx: Float, strokeColor: Int = 0, strokePx: Int = 0): GradientDrawable {
    val g = GradientDrawable()
    g.shape = GradientDrawable.RECTANGLE
    g.setColor(color)
    g.cornerRadius = radiusPx
    if (strokePx > 0) g.setStroke(strokePx, strokeColor)
    return g
}

fun fmtTime(ts: Long): String =
    DateFormat.format(if (Ui.use24) "d MMM, HH:mm" else "d MMM, h:mm a", ts).toString()

fun Context.toast(msg: String) { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }

fun Context.vbox(): LinearLayout {
    val l = LinearLayout(this)
    l.orientation = LinearLayout.VERTICAL
    return l
}

fun Context.hbox(): LinearLayout {
    val l = LinearLayout(this)
    l.orientation = LinearLayout.HORIZONTAL
    l.gravity = Gravity.CENTER_VERTICAL
    return l
}

fun Context.tv(t: CharSequence, size: Float = 15f, color: Int = Pal.text, bold: Boolean = false): TextView {
    val v = TextView(this)
    v.text = t
    v.textSize = size * Ui.scale
    v.setTextColor(color)
    if (bold) v.setTypeface(v.typeface, Typeface.BOLD)
    return v
}

fun Context.btn(label: String, filled: Boolean = false, onClick: () -> Unit): TextView {
    val v = TextView(this)
    v.text = label
    v.textSize = 14f * Ui.scale
    v.gravity = Gravity.CENTER
    v.setPadding(dp(14), dp(9), dp(14), dp(9))
    v.minHeight = dp(40)
    v.setTextColor(if (filled) Pal.onAccent else Pal.accent)
    v.background = if (filled) rounded(Pal.accent, dp(10).toFloat())
    else rounded(Color.TRANSPARENT, dp(10).toFloat(), Pal.accent, dp(1))
    v.setOnClickListener { onClick() }
    return v
}

fun Context.card(pad: Int = 12): LinearLayout {
    val l = vbox()
    l.setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
    l.background = rounded(Pal.card, dp(14).toFloat())
    return l
}

fun Context.edit(hint: String, multiline: Boolean = false, keyField: Boolean = false): EditText {
    val e = EditText(this)
    e.hint = hint
    e.setHintTextColor(Pal.sub)
    e.setTextColor(Pal.text)
    e.textSize = 15f * Ui.scale
    e.setPadding(dp(12), dp(8), dp(12), dp(8))
    e.background = rounded(Pal.card2, dp(10).toFloat())
    e.inputType = when {
        keyField -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        multiline -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
    }
    return e
}

// ---------- dialogs ----------
fun Context.choose(title: String, options: List<String>, onPick: (Int) -> Unit) {
    AlertDialog.Builder(this)
        .setTitle(title)
        .setItems(options.toTypedArray()) { _, i -> onPick(i) }
        .setNegativeButton("Cancel", null)
        .show()
}

fun Context.confirm(title: String, msg: String, yes: String = "Yes", onYes: () -> Unit) {
    AlertDialog.Builder(this)
        .setTitle(title)
        .setMessage(msg)
        .setPositiveButton(yes) { _, _ -> onYes() }
        .setNegativeButton("Cancel", null)
        .show()
}

fun Context.info(title: String, msg: String) {
    AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("OK", null).show()
}

fun Context.promptText(
    title: String, initial: String = "", hint: String = "", multiline: Boolean = false,
    keyField: Boolean = false, onOk: (String) -> Unit
) {
    val e = edit(hint, multiline, keyField)
    e.setText(initial)
    if (multiline) { e.minLines = 3; e.gravity = Gravity.TOP }
    val frame = FrameLayout(this)
    frame.setPadding(dp(20), dp(8), dp(20), 0)
    frame.addView(e, FrameLayout.LayoutParams(MATCH, WRAP))
    AlertDialog.Builder(this)
        .setTitle(title)
        .setView(frame)
        .setPositiveButton("OK") { _, _ -> onOk(e.text.toString()) }
        .setNegativeButton("Cancel", null)
        .show()
}

// ---------- form rows ----------
fun LinearLayout.heading(t: String) {
    val v = context.tv(t.uppercase(), 12f, Pal.accent, true)
    addView(v, lp().m(context, t = 10, b = 6))
}

fun LinearLayout.note(t: String) {
    addView(context.tv(t, 13f, Pal.sub), lp().m(context, b = 8))
}

fun LinearLayout.title(t: String) {
    addView(context.tv(t, 22f, Pal.text, true), lp().m(context, b = 8))
}

fun LinearLayout.button(label: String, filled: Boolean = false, onClick: () -> Unit) {
    addView(context.btn(label, filled, onClick), lp().m(context, b = 8))
}

fun LinearLayout.choiceRow(label: String, value: String, onClick: () -> Unit) {
    val c = context.card(10)
    c.addView(context.tv(label, 12f, Pal.sub))
    c.addView(context.tv(value, 15f, Pal.text, true))
    c.setOnClickListener { onClick() }
    addView(c, lp().m(context, b = 8))
}

fun LinearLayout.toggleRow(label: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val ctx = context
    val row = ctx.hbox()
    row.setPadding(ctx.dp(12), ctx.dp(8), ctx.dp(12), ctx.dp(8))
    row.background = rounded(Pal.card, ctx.dp(14).toFloat())
    val col = ctx.vbox()
    col.addView(ctx.tv(label, 15f, Pal.text, true))
    if (sub != null) col.addView(ctx.tv(sub, 12f, Pal.sub))
    row.addView(col, lp(0, WRAP, 1f))
    val sw = SwitchCompat(ctx)
    sw.isChecked = checked
    sw.setOnCheckedChangeListener { _, c -> onChange(c) }
    row.addView(sw, LinearLayout.LayoutParams(WRAP, WRAP))
    addView(row, lp().m(ctx, b = 8))
}
