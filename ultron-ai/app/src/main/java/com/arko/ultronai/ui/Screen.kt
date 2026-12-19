package com.arko.ultronai.ui

import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import com.arko.ultronai.MainActivity

abstract class Screen(val host: MainActivity) {
    abstract val title: String
    private var v: View? = null

    fun view(): View = v ?: build().also { v = it }

    protected abstract fun build(): View
    open fun onShow() {}
    open fun onHide() {}
}

/** A scrolling page of rows. The page is rebuilt from `fill` whenever refresh() is called. */
class FormScreen(
    host: MainActivity,
    override val title: String,
    private val refreshOnShow: Boolean = false,
    private val fill: (FormScreen, LinearLayout) -> Unit
) : Screen(host) {
    private var box: LinearLayout? = null

    override fun build(): View {
        val sv = ScrollView(host)
        val b = host.vbox()
        b.setPadding(host.dp(16), host.dp(8), host.dp(16), host.dp(24))
        sv.addView(b)
        box = b
        fill(this, b)
        return sv
    }

    fun refresh() {
        val b = box ?: return
        b.removeAllViews()
        fill(this, b)
    }

    override fun onShow() {
        if (refreshOnShow) refresh()
    }
}
