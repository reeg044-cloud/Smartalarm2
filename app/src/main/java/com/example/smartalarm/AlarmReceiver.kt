package com.example.smartalarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("alarm_id", -1)
        if (id < 0) return
        val item = AlarmStore.get(context, id) ?: return
        if (!item.enabled) return

        // Schedule the next selected weekday occurrence before starting playback.
        AlarmScheduler.schedule(context, item)
        val serviceIntent = Intent(context, AlarmService::class.java).apply {
            putExtra("alarm_id", id)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        } catch (_: Exception) {
            // Android may restrict background starts if system permissions are disabled.
        }
    }
}
