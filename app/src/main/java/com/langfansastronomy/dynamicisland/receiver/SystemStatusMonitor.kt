package com.langfansastronomy.dynamicisland.receiver

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.langfansastronomy.dynamicisland.data.IslandEventBus
import com.langfansastronomy.dynamicisland.data.NotificationBannerState

/**
 * Memantau status Wi-Fi, Hotspot, Bluetooth, dan Senter lalu menampilkannya di Dynamic Island.
 */
class SystemStatusMonitor(private val context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private var registered = false
    private var camMgr: CameraManager? = null
    private val torchIds = HashSet<String>()

    private val receiver = object : BroadcastReceiver() {
        @Suppress("DEPRECATION")
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                    val st = i.getIntExtra(WifiManager.EXTRA_WIFI_STATE, -1)
                    if (st == WifiManager.WIFI_STATE_ENABLED || st == WifiManager.WIFI_STATE_DISABLED) {
                        val on = st == WifiManager.WIFI_STATE_ENABLED
                        postBanner("Wi-Fi", if (on) "Aktif" else "Nonaktif", "system.wifi")
                    }
                }
                "android.net.wifi.WIFI_AP_STATE_CHANGED" -> {
                    val st = i.getIntExtra("wifi_state", 0)
                    if (st == 13 || st == 11) {
                        val on = st == 13
                        postBanner("Hotspot Pribadi", if (on) "Aktif" else "Nonaktif", "system.hotspot")
                    }
                }
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val st = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1)
                    if (st == BluetoothAdapter.STATE_ON || st == BluetoothAdapter.STATE_OFF) {
                        val on = st == BluetoothAdapter.STATE_ON
                        postBanner("Bluetooth", if (on) "Aktif" else "Nonaktif", "system.bluetooth")
                    }
                }
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    val dev = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    val name = try { dev?.name } catch (_: Throwable) { null } ?: "Perangkat Bluetooth"
                    postBanner("Bluetooth Terhubung", name, "system.bluetooth")
                }
            }
        }
    }

    private val torchCb = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            val wasOn = torchIds.isNotEmpty()
            if (enabled) torchIds.add(cameraId) else torchIds.remove(cameraId)
            val nowOn = torchIds.isNotEmpty()
            if (wasOn != nowOn) {
                handler.post {
                    postBanner("Senter", if (nowOn) "Menyala" else "Dimatikan", "system.torch")
                }
            }
        }
    }

    private fun postBanner(title: String, text: String, pkg: String) {
        IslandEventBus.postNotification(
            NotificationBannerState(
                key = pkg,
                packageName = pkg,
                appName = "Sistem",
                title = title,
                text = text,
                timestampMs = System.currentTimeMillis()
            )
        )
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction("android.net.wifi.WIFI_AP_STATE_CHANGED")
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
            registered = true
        } catch (_: Throwable) {}

        try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            camMgr = cm
            cm.registerTorchCallback(torchCb, handler)
        } catch (_: Throwable) {}
    }

    fun stop() {
        if (registered) {
            try { context.unregisterReceiver(receiver) } catch (_: Throwable) {}
            registered = false
        }
        try { camMgr?.unregisterTorchCallback(torchCb) } catch (_: Throwable) {}
        camMgr = null
    }
}
