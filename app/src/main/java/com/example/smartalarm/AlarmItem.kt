package com.example.smartalarm

import org.json.JSONArray
import org.json.JSONObject

data class AlarmItem(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val days: List<Int>, // Calendar.SUNDAY = 1 ... SATURDAY = 7
    val enabled: Boolean = true,
    val title: String = "آلارم",
    val soundUri: String? = null,
    val soundLabel: String = "صدای پیش‌فرض گوشی",
    val durationSeconds: Int = 30
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("hour", hour)
        put("minute", minute)
        put("days", JSONArray(days))
        put("enabled", enabled)
        put("title", title)
        put("soundUri", soundUri ?: JSONObject.NULL)
        put("soundLabel", soundLabel)
        put("durationSeconds", durationSeconds)
    }

    companion object {
        fun fromJson(o: JSONObject): AlarmItem {
            val daysArray = o.optJSONArray("days") ?: JSONArray()
            val days = (0 until daysArray.length()).map { daysArray.getInt(it) }
            val uri = if (o.isNull("soundUri")) null else o.optString("soundUri")
            return AlarmItem(
                id = o.getInt("id"),
                hour = o.getInt("hour"),
                minute = o.getInt("minute"),
                days = days,
                enabled = o.optBoolean("enabled", true),
                title = o.optString("title", "آلارم"),
                soundUri = uri,
                soundLabel = o.optString("soundLabel", "صدای پیش‌فرض گوشی"),
                durationSeconds = o.optInt("durationSeconds", 30).coerceIn(1, 3600)
            )
        }
    }
}
