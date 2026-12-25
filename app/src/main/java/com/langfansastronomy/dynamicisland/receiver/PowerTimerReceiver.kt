package com.langfansastronomy.dynamicisland.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.SystemClock
import com.langfansastronomy.dynamicisland.data.ChargingState
import com.langfansastronomy.dynamicisland.data.IslandEventBus
import kotlin.math.abs

class PowerTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BATTERY_CHANGED) {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val pct = (level * 100) / scale
            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            val mv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
            val watts = readWatts(context, plugged, mv)
            val prev = IslandEventBus.charging.value
            if (plugged && prev?.isCharging != true) {
                IslandEventBus.postCharging(
                    ChargingState(
                        isCharging = true,
                        level = pct,
                        watts = watts,
                        timestampMs = SystemClock.elapsedRealtime()
                    )
                )
            } else if (!plugged && prev?.isCharging == true) {
                IslandEventBus.postCharging(null)
            }
        }
    }

    private fun readWatts(context: Context, plugged: Boolean, mv: Int): Float {
        if (!plugged) return 0f
        return try {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            var ma = abs(bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW).toLong()).toFloat()
            while (ma > 6000f) ma /= 10f
            val v = if (mv in 3000..9000) mv / 1000f else 4.2f
            (ma / 1000f * v).coerceIn(0f, 120f)
        } catch (_: Throwable) {
            0f
        }
    }
}
