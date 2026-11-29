package com.tools.app.counter

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.UUID

/** One thing you count: an optional name, its value, a unit you type yourself, how much a press adds, an optional goal. */
data class Counter(
    val id: String, val name: String, val unit: String,
    val value: Double, val step: Double, val goal: Double?, val updated: Long,
)

/** Counters, kept on the phone in the app's own preferences. */
object CounterStore {
    val list = MutableStateFlow<List<Counter>>(emptyList())
    private var loaded = false
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("counters", Context.MODE_PRIVATE)

    @Synchronized fun load(c: Context) {
        if (loaded) return
        loaded = true
        list.value = runCatching {
            val a = JSONArray(prefs(c).getString("list", "[]"))
            (0 until a.length()).map { i ->
                a.getJSONObject(i).run {
                    Counter(
                        getString("id"), optString("name"), optString("unit"), optDouble("value", 0.0), optDouble("step", 1.0),
                        if (has("goal")) getDouble("goal") else null, optLong("updated", 0),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized private fun save(c: Context, l: List<Counter>) {
        list.value = l
        val a = JSONArray()
        l.forEach {
            a.put(JSONObject().put("id", it.id).put("name", it.name).put("unit", it.unit).put("value", it.value).put("step", it.step)
                .put("updated", it.updated).also { o -> it.goal?.let { g -> o.put("goal", g) } })
        }
        prefs(c).edit().putString("list", a.toString()).apply()
    }

    fun add(c: Context, name: String, unit: String, value: Double, step: Double, goal: Double?): Counter {
        val n = Counter(UUID.randomUUID().toString(), name.trim(), unit.trim(), value, step, goal, System.currentTimeMillis())
        save(c, list.value + n)
        return n
    }

    fun edit(c: Context, id: String, name: String, unit: String, value: Double, step: Double, goal: Double?) =
        save(c, list.value.map { if (it.id == id) it.copy(name = name.trim(), unit = unit.trim(), value = value, step = step, goal = goal, updated = System.currentTimeMillis()) else it })

    /** Adds [delta] (negative to count down), rounded to two decimals so 0.1 + 0.2 stays 0.3. */
    fun change(c: Context, id: String, delta: Double) =
        save(c, list.value.map { if (it.id == id) it.copy(value = Math.round((it.value + delta) * 100) / 100.0, updated = System.currentTimeMillis()) else it })

    fun reset(c: Context, id: String) =
        save(c, list.value.map { if (it.id == id) it.copy(value = 0.0, updated = System.currentTimeMillis()) else it })

    /** Removes [ids]; returns what was removed, for Undo. */
    fun delete(c: Context, ids: Set<String>): List<Counter> {
        val gone = list.value.filter { it.id in ids }
        save(c, list.value.filter { it.id !in ids })
        return gone
    }

    /** Undo: puts removed counters back, in their earlier order (by when they were made isn't kept, so at the end). */
    fun restore(c: Context, items: List<Counter>) = save(c, list.value + items.filter { r -> list.value.none { it.id == r.id } })
}

/** A count for display, in the phone's number format ("3.5", "3,5"); whole numbers without decimals. */
fun formatCount(v: Double): String = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }.format(v)

/** A typed number, accepting a comma or a point as the decimal mark. */
fun parseCount(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()
