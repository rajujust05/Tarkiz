package com.tarkiz.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Schedule(
    val id: Long,
    val name: String,
    val startMin: Int,   // দিনের শুরু থেকে মিনিট (0..1439)
    val endMin: Int,
    val enabled: Boolean = true
) {
    fun isActive(nowMin: Int): Boolean =
        if (startMin <= endMin) nowMin in startMin until endMin
        else nowMin >= startMin || nowMin < endMin

    fun remainingSec(nowSec: Int): Int {
        val end = endMin * 60
        return if (end > nowSec) end - nowSec else end + 86400 - nowSec
    }
}

object Store {
    private fun prefs(c: Context) =
        c.getSharedPreferences("focuslock", Context.MODE_PRIVATE)

    fun load(c: Context): List<Schedule> {
        val raw = prefs(c).getString("schedules", "[]") ?: "[]"
        val arr = JSONArray(raw)
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Schedule(
                o.getLong("id"),
                o.getString("name"),
                o.getInt("start"),
                o.getInt("end"),
                o.optBoolean("enabled", true)
            )
        }
    }

    fun save(c: Context, list: List<Schedule>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("start", it.startMin)
                    .put("end", it.endMin)
                    .put("enabled", it.enabled)
            )
        }
        prefs(c).edit().putString("schedules", arr.toString()).apply()
    }

    fun isMasterOn(c: Context) = prefs(c).getBoolean("master", false)

    fun setMaster(c: Context, on: Boolean) {
        prefs(c).edit().putBoolean("master", on).apply()
    }
}
