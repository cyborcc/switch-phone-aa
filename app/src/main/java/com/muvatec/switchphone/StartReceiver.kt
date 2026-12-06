package com.muvatec.switchphone

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Starts the presence service in the background unless switched off in the settings:
 * - when a Bluetooth device from the trigger list (default "AutoKit_") connects,
 * - optionally after boot / app update.
 */
class StartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!Prefs.autostart(context)) return
        when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                val dev: BluetoothDevice? = if (Build.VERSION.SDK_INT >= 33)
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                val name = runCatching { dev?.name }.getOrNull()
                if (!Prefs.matchesTrigger(context, name)) return
            }
            else -> if (!Prefs.bootStart(context)) return
        }
        // Starting a foreground service from the background can be refused by the system; never crash because of that.
        runCatching { PresenceService.start(context) }
    }
}
