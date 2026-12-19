package com.arko.ultronai.data

import android.content.Context
import android.content.SharedPreferences

class Prefs(ctx: Context) {
    private val sp: SharedPreferences = ctx.getSharedPreferences("ultron_prefs", Context.MODE_PRIVATE)

    fun str(k: String, d: String = ""): String = sp.getString(k, d) ?: d
    fun int(k: String, d: Int = 0): Int = sp.getInt(k, d)
    fun long(k: String, d: Long = 0L): Long = sp.getLong(k, d)
    fun bool(k: String, d: Boolean = false): Boolean = sp.getBoolean(k, d)

    fun put(k: String, v: String) { sp.edit().putString(k, v).apply() }
    fun put(k: String, v: Int) { sp.edit().putInt(k, v).apply() }
    fun put(k: String, v: Long) { sp.edit().putLong(k, v).apply() }
    fun put(k: String, v: Boolean) { sp.edit().putBoolean(k, v).apply() }
    fun remove(k: String) { sp.edit().remove(k).apply() }
    fun clearAll() { sp.edit().clear().apply() }
}
