package com.langfansastronomy.dynamicisland.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Dibangunkan oleh AlarmManager saat timer habis. */
class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        com.langfansastronomy.dynamicisland.data.IslandEventBus.postNotification(com.langfansastronomy.dynamicisland.data.NotificationBannerState(key = "timer_done", packageName = c.packageName, appName = "Timer", title = "Timer selesai", text = "Waktu habis", timestampMs = System.currentTimeMillis()))
    }
}
