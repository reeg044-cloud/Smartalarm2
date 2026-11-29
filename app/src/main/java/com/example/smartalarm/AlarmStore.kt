package com.example.smartalarm

import android.content.Context
import org.json.JSONArray

object AlarmStore {
    private const val PREFS = "smart_alarm_store"
    private const val KEY = "alarms"

    fun getAll(context: Context): MutableList<AlarmItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "[]") ?: "[]"
        return try {
            val a = JSONArray(raw)
            MutableList(a.length()) { AlarmItem.fromJson(a.getJSONObject(it)) }
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    fun saveAll(context: Context, items: List<AlarmItem>) {
        val array = JSONArray()
        items.forEach { array.put(it.toJson()) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, array.toString()).apply()
    }

    fun get(context: Context, id: Int): AlarmItem? = getAll(context).firstOrNull { it.id == id }
}
