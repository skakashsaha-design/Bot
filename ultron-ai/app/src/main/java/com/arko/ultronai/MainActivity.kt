package com.arko.ultronai

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.arko.ultronai.net.Net
import com.arko.ultronai.screens.ChatScreen
import com.arko.ultronai.screens.HomeScreen
import com.arko.ultronai.screens.LibraryScreen
import com.arko.ultronai.screens.SettingsScreen
import com.arko.ultronai.screens.ToolsScreen
import com.arko.ultronai.ui.Md
import com.arko.ultronai.ui.OrbBus
import com.arko.ultronai.ui.OrbState
import com.arko.ultronai.ui.OrbView
import com.arko.ultronai.ui.Pal
import com.arko.ultronai.ui.Screen
import com.arko.ultronai.ui.WRAP
import com.arko.ultronai.ui.MATCH
import com.arko.ultronai.ui.dp
import com.arko.ultronai.ui.hbox
import com.arko.ultronai.ui.lp
import com.arko.ultronai.ui.tv
import com.arko.ultronai.ui.toast
import com.arko.ultronai.ui.vbox
import java.io.OutputStream

class MainActivity : AppCompatActivity() {
    companion object { var splashShown = false }
    lateinit var app: UltronApp
    private lateinit var content: FrameLayout
    private lateinit var titleView: TextView
    private lateinit var backBtn: TextView
    private lateinit var netView: TextView
    private val navItems = ArrayList<TextView>()
    private val stack = ArrayList<Screen>()
    private val tabScreens = arrayOfNulls<Screen>(5)
    private val tabNames = listOf("Home", "Chat", "Library", "Tools", "Settings")
    private var tab = 0
    private val handler = Handler(Looper.getMainLooper())
    private var netCb: ConnectivityManager.NetworkCallback? = null

    private var resultCb: ((ActivityResult) -> Unit)? = null
    private val launcher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val cb = resultCb
        resultCb = null
        cb?.invoke(r)
    }

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeak: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = application as UltronApp

        window.statusBarColor = Pal.bg
        window.navigationBarColor = Pal.card
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = (Pal.name == "light")

        val root = vbox()
        root.setBackgroundColor(Pal.bg)

        val top = hbox()
        top.setPadding(dp(4), dp(2), dp(12), dp(2))
        backBtn = tv("\u2039", 30f, Pal.accent, true)
        backBtn.setPadding(dp(12), 0, dp(12), dp(2))
        backBtn.setOnClickListener { goBack() }
        titleView = tv("", 18f, Pal.text, true)
        netView = tv("", 12f, Pal.sub)
        top.addView(backBtn)
        top.addView(titleView, lp(0, WRAP, 1f))
        top.addView(netView)
        root.addView(top, lp(MATCH, dp(46)))

        content = FrameLayout(this)
        root.addView(content, lp(MATCH, 0, 1f))

        val nav = hbox()
        nav.setBackgroundColor(Pal.card)
        for (i in tabNames.indices) {
            val t = tv(tabNames[i], 12f, Pal.sub, true)
            t.gravity = Gravity.CENTER
            t.setPadding(0, dp(12), 0, dp(12))
            t.setOnClickListener { selectTab(i) }
            navItems.add(t)
            nav.addView(t, lp(0, WRAP, 1f))
        }
        root.addView(nav, lp(MATCH, WRAP))
        val frame = FrameLayout(this)
        frame.addView(root, FrameLayout.LayoutParams(MATCH, MATCH))
        if (!splashShown) {
            splashShown = true
            val splash = buildSplash()
            frame.addView(splash, FrameLayout.LayoutParams(MATCH, MATCH))
            val wait = if (app.orbFps() == 0) 600L else 1500L
            handler.postDelayed({
                splash.animate().alpha(0f).setDuration(350).withEndAction { frame.removeView(splash) }.start()
            }, wait)
        }
        setContentView(frame)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { goBack() }
        })

        selectTab(0)
    }

    override fun onStart() {
        super.onStart()
        refreshNet()
        try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { handler.postDelayed({ refreshNet() }, 400) }
                override fun onLost(network: Network) { handler.postDelayed({ refreshNet() }, 600) }
            }
            cm.registerDefaultNetworkCallback(cb)
            netCb = cb
        } catch (e: Exception) {
            netCb = null
        }
    }

    override fun onStop() {
        super.onStop()
        try {
            val cb = netCb
            if (cb != null) (getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).unregisterNetworkCallback(cb)
        } catch (e: Exception) { }
        netCb = null
    }

    override fun onResume() {
        super.onResume()
        OrbBus.fps = app.orbFps()
    }

    override fun onDestroy() {
        try { tts?.shutdown() } catch (e: Exception) { }
        tts = null
        super.onDestroy()
    }

    private fun buildSplash(): View {
        val s = vbox()
        s.gravity = Gravity.CENTER
        s.setBackgroundColor(Pal.bg)
        s.isClickable = true
        s.addView(OrbView(this), lp(dp(150), dp(150)))
        val name = tv("ULTRON AI", 28f, Pal.text, true)
        name.letterSpacing = 0.18f
        name.gravity = Gravity.CENTER
        s.addView(name, lp(WRAP, WRAP))
        val tag = tv("Beyond Intelligence.", 14f, Pal.accent)
        tag.gravity = Gravity.CENTER
        s.addView(tag, lp(WRAP, WRAP))
        OrbBus.set(OrbState.THINKING)
        handler.postDelayed({ if (OrbBus.state == OrbState.THINKING) OrbBus.set(OrbState.IDLE) }, 1500)
        return s
    }

    // ---------- navigation ----------
    private fun makeTab(i: Int): Screen = when (i) {
        0 -> HomeScreen(this)
        1 -> ChatScreen(this)
        2 -> LibraryScreen(this)
        3 -> ToolsScreen(this)
        else -> SettingsScreen(this)
    }

    private fun tabScreen(i: Int): Screen {
        val s = tabScreens[i] ?: makeTab(i)
        tabScreens[i] = s
        return s
    }

    fun selectTab(i: Int) {
        if (stack.isNotEmpty()) stack.last().onHide()
        stack.clear()
        tab = i
        stack.add(tabScreen(i))
        render()
    }

    fun push(s: Screen) {
        if (stack.isNotEmpty()) stack.last().onHide()
        stack.add(s)
        render()
    }

    fun goBack() {
        if (stack.size > 1) {
            val old = stack.removeAt(stack.size - 1)
            old.onHide()
            render()
        } else if (tab != 0) {
            selectTab(0)
        } else {
            finish()
        }
    }

    private fun render() {
        hideKeyboard()
        val s = stack.last()
        content.removeAllViews()
        content.addView(s.view(), FrameLayout.LayoutParams(MATCH, MATCH))
        titleView.text = s.title
        backBtn.visibility = if (stack.size > 1) View.VISIBLE else View.GONE
        if (stack.size == 1) titleView.setPadding(dp(12), 0, 0, 0) else titleView.setPadding(0, 0, 0, 0)
        for (i in navItems.indices) {
            navItems[i].setTextColor(if (i == tab) Pal.accent else Pal.sub)
        }
        s.onShow()
    }

    fun chatScreen(): ChatScreen = tabScreen(1) as ChatScreen

    fun openChat(
        prefill: String? = null, autoSend: Boolean = false, convId: Long? = null,
        newChat: Boolean = false, startVoice: Boolean = false
    ) {
        selectTab(1)
        val c = chatScreen()
        if (convId != null) c.loadConversation(convId)
        else if (newChat) c.newChat(false)
        if (prefill != null) c.setInput(prefill)
        if (autoSend) c.sendCurrent()
        if (startVoice) c.startVoice()
    }

    fun refreshNet() {
        val online = Net.online(this)
        OrbBus.setOffline(!online)
        netView.text = if (online) "\u25CF Online" else "\u25CF Offline"
        netView.setTextColor(if (online) Pal.ok else Pal.danger)
    }

    fun hideKeyboard() {
        try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            val v = currentFocus ?: window.decorView
            imm.hideSoftInputFromWindow(v.windowToken, 0)
        } catch (e: Exception) { }
    }

    /** Re-applies the theme. Streaming is not kept across this, so it is only used from Settings. */
    fun reapplyTheme() {
        app.applyAppearance()
        recreate()
    }

    // ---------- activity results ----------
    fun launch(intent: Intent, cb: (ActivityResult) -> Unit): Boolean {
        return try {
            resultCb = cb
            launcher.launch(intent)
            true
        } catch (e: ActivityNotFoundException) {
            resultCb = null
            false
        }
    }

    fun openFile(mimes: Array<String>, cb: (Uri) -> Unit) {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "*/*"
        i.putExtra(Intent.EXTRA_MIME_TYPES, mimes)
        val ok = launch(i) { r ->
            val uri = r.data?.data
            if (r.resultCode == Activity.RESULT_OK && uri != null) cb(uri)
        }
        if (!ok) toast("No file picker available on this device")
    }

    fun saveFile(name: String, mime: String, writer: (OutputStream) -> Unit) {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = mime
        i.putExtra(Intent.EXTRA_TITLE, name)
        val ok = launch(i) { r ->
            val uri = r.data?.data
            if (r.resultCode == Activity.RESULT_OK && uri != null) {
                Thread {
                    try {
                        val out = contentResolver.openOutputStream(uri)
                        if (out == null) throw IllegalStateException("Could not open the file")
                        out.use { writer(it) }
                        runOnUiThread { toast("Saved") }
                    } catch (e: Exception) {
                        runOnUiThread { toast("Could not save: " + (e.message ?: "unknown error")) }
                    }
                }.start()
            }
        }
        if (!ok) toast("No file picker available on this device")
    }

    // ---------- clipboard / share / intents ----------
    fun copyText(label: String, text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        toast("Copied")
    }

    fun shareText(text: String, title: String) {
        val i = Intent(Intent.ACTION_SEND)
        i.type = "text/plain"
        i.putExtra(Intent.EXTRA_TEXT, text)
        i.putExtra(Intent.EXTRA_SUBJECT, title)
        try { startActivity(Intent.createChooser(i, title)) } catch (e: Exception) { toast("Nothing to share with") }
    }

    /** Returns null on success or an error text. */
    fun openUri(uri: Uri): String? {
        return try {
            val i = Intent(Intent.ACTION_VIEW, uri)
            i.addCategory(Intent.CATEGORY_BROWSABLE)
            startActivity(i)
            null
        } catch (e: ActivityNotFoundException) {
            "No app on this phone can open it"
        } catch (e: Exception) {
            e.message ?: "Failed"
        }
    }

    // ---------- text to speech ----------
    fun speak(text: String) {
        val clean = Md.speakable(text)
        if (clean.isBlank()) return
        if (tts == null) {
            pendingSpeak = clean
            tts = TextToSpeech(applicationContext) { status ->
                runOnUiThread {
                    if (status == TextToSpeech.SUCCESS) {
                        ttsReady = true
                        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) { runOnUiThread { OrbBus.set(OrbState.SPEAKING) } }
                            override fun onDone(utteranceId: String?) {
                                if (utteranceId == "last") runOnUiThread { OrbBus.set(OrbState.IDLE) }
                            }
                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) { runOnUiThread { OrbBus.set(OrbState.IDLE) } }
                        })
                        val p = pendingSpeak
                        pendingSpeak = null
                        if (p != null) doSpeak(p)
                    } else {
                        toast("Text-to-speech is not available on this phone")
                        tts = null
                        pendingSpeak = null
                    }
                }
            }
            return
        }
        if (ttsReady) doSpeak(clean) else pendingSpeak = clean
    }

    private fun doSpeak(clean: String) {
        val t = tts ?: return
        t.stop()
        t.setSpeechRate(app.prefs.int("tts_rate", 100) / 100f)
        t.setPitch(app.prefs.int("tts_pitch", 100) / 100f)
        val chunks = clean.chunked(3500)
        for ((i, c) in chunks.withIndex()) {
            val mode = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            t.speak(c, mode, null, if (i == chunks.size - 1) "last" else "part$i")
        }
    }

    fun stopSpeaking() {
        try { tts?.stop() } catch (e: Exception) { }
        if (OrbBus.state == OrbState.SPEAKING) OrbBus.set(OrbState.IDLE)
    }
}
