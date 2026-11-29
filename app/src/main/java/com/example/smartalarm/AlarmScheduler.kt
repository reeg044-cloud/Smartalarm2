package com.example.smartalarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import java.util.Calendar

object AlarmScheduler {
    /**
     * Returns true when exact-alarm access is available. If it is not,
     * schedules an inexact fallback so the alarm is not silently discarded.
     */
    fun schedule(context: Context, item: AlarmItem): Boolean {
        cancel(context, item.id)
        if (!item.enabled || item.days.isEmpty()) return false

        val now = Calendar.getInstance()
        var next: Calendar? = null

        for (day in item.days) {
            val candidate = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, item.hour)
                set(Calendar.MINUTE, item.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                val delta = (day - get(Calendar.DAY_OF_WEEK) + 7) % 7
                add(Calendar.DAY_OF_YEAR, delta)
                if (!after(now)) add(Calendar.DAY_OF_YEAR, 7)
            }
            if (next == null || candidate.before(next)) next = candidate
        }

        val trigger = next?.timeInMillis ?: return false
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("alarm_id", item.id)
        }
        val pending = PendingIntent.getBroadcast(
            context, item.id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            manager.canScheduleExactAlarms()

        return try {
            if (exactAllowed) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
                } else {
                    manager.setExact(AlarmManager.RTC_WAKEUP, trigger, pending)
                }
            } else {
                // Approximate fallback until the user grants "Alarms & reminders".
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
                } else {
                    manager.set(AlarmManager.RTC_WAKEUP, trigger, pending)
                }
            }
            exactAllowed
        } catch (e: SecurityException) {
            Log.e("SmartAlarm", "Exact alarm access denied; trying inexact fallback", e)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
                } else {
                    manager.set(AlarmManager.RTC_WAKEUP, trigger, pending)
                }
                false
            } catch (fallbackError: Exception) {
                Log.e("SmartAlarm", "Could not schedule alarm", fallbackError)
                false
            }
        } catch (e: Exception) {
            Log.e("SmartAlarm", "Could not schedule alarm", e)
            false
        }
    }

    fun cancel(context: Context, id: Int) {
        val intent = Intent(context, AlarmReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        manager.cancel(pending)
        pending.cancel()
    }

    fun scheduleAll(context: Context) {
        AlarmStore.getAll(context).forEach { schedule(context, it) }
    }
}
