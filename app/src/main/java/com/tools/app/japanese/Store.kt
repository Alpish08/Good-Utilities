package com.tools.app.japanese

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Small settings for the Japanese reader (shared by the main page and the reader activity). */
object JpPrefs {
    private var prefs: android.content.SharedPreferences? = null
    var romaji by mutableStateOf(false)
    var wifiOnly by mutableStateOf(true)
    var variant by mutableStateOf(DictVariant.Full)

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("japanese", Context.MODE_PRIVATE)
        prefs = p
        romaji = p.getBoolean("romaji", false)
        wifiOnly = p.getBoolean("wifiOnly", true)
        variant = runCatching { DictVariant.valueOf(p.getString("variant", null) ?: "Full") }.getOrDefault(DictVariant.Full)
    }

    fun changeRomaji(v: Boolean) { romaji = v; prefs?.edit()?.putBoolean("romaji", v)?.apply() }
    fun changeWifiOnly(v: Boolean) { wifiOnly = v; prefs?.edit()?.putBoolean("wifiOnly", v)?.apply() }
    fun changeVariant(v: DictVariant) { variant = v; prefs?.edit()?.putString("variant", v.name)?.apply() }
}
