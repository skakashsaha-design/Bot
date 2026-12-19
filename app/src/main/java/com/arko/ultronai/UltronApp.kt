package com.arko.ultronai

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.appcompat.app.AppCompatDelegate
import com.arko.ultronai.ai.AiConfig
import com.arko.ultronai.ai.Providers
import com.arko.ultronai.data.Db
import com.arko.ultronai.data.Prefs
import com.arko.ultronai.data.SecureStore
import com.arko.ultronai.ui.OrbBus
import com.arko.ultronai.ui.Pal
import com.arko.ultronai.ui.Ui
import java.io.File

class UltronApp : Application() {
    lateinit var prefs: Prefs
    val db: Db by lazy { Db(this) }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        applyAppearance()
    }

    fun applyAppearance() {
        Pal.apply(prefs.str("theme", "cyber"))
        AppCompatDelegate.setDefaultNightMode(
            if (Pal.name == "light") AppCompatDelegate.MODE_NIGHT_NO else AppCompatDelegate.MODE_NIGHT_YES
        )
        Ui.scale = prefs.int("font_scale", 100) / 100f
        Ui.use24 = prefs.bool("time24", true)
        OrbBus.fps = orbFps()
    }

    fun recommendedProfile(): String {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return when {
            am.isLowRamDevice || am.memoryClass <= 128 -> "lite"
            am.memoryClass <= 256 -> "balanced"
            else -> "enhanced"
        }
    }

    /** lite | balanced | enhanced (manual choice, or the automatic recommendation). */
    fun perfProfile(): String {
        val p = prefs.str("perf", "auto")
        return if (p == "auto") recommendedProfile() else p
    }

    fun powerSaveOn(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isPowerSaveMode
    }

    fun systemAnimationsOff(): Boolean = try {
        Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    } catch (e: Exception) {
        false
    }

    /** 0 means a static orb (no animation loop at all). */
    fun orbFps(): Int {
        if (prefs.bool("reduce_motion", false)) return 0
        if (systemAnimationsOff()) return 0
        if (prefs.bool("respect_saver", true) && powerSaveOn()) return 0
        return when (perfProfile()) {
            "lite" -> 0
            "balanced" -> 15
            else -> 30
        }
    }

    fun aiConfig(): AiConfig? {
        val id = prefs.str("provider_active", "gemini")
        val p = Providers.byId(id) ?: return null
        val url = prefs.str("url_$id", p.baseUrl)
        val model = prefs.str("model_$id", p.model)
        val enc = prefs.str("key_$id", "")
        val key = if (enc.isEmpty()) "" else (SecureStore.decrypt(enc) ?: "")
        if (key.isBlank() || url.isBlank() || model.isBlank()) return null
        return AiConfig(p, url, model, key)
    }

    fun cacheDir2(): File {
        val d = File(cacheDir, "ultron_cache")
        if (!d.exists()) d.mkdirs()
        return d
    }

    fun dirSize(f: File): Long {
        if (!f.exists()) return 0L
        if (f.isFile) return f.length()
        var n = 0L
        val kids = f.listFiles() ?: return 0L
        for (k in kids) n += dirSize(k)
        return n
    }

    fun clearCache() {
        // Only the cache folder is touched. Conversations, memory, notes and tasks live in the database.
        cacheDir2().deleteRecursively()
    }

    fun humanSize(b: Long): String = when {
        b < 1024 -> "$b B"
        b < 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f KB", b / 1024.0)
        else -> String.format(java.util.Locale.US, "%.1f MB", b / 1048576.0)
    }
}
