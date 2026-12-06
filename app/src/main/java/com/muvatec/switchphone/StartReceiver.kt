package com.muvatec.switchphone

import android.app.AlarmManager
import android.app.PendingIntent
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Starts the presence service in the background unless switched off in the settings:
 * - when a Bluetooth device from the trigger list (default "AutoKit_") connects,
 * - optionally after boot / app update,
 * - optionally stops it again a few minutes after that device disconnected (the grace period covers the dongle restart during a phone switch).
 */
class StartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        android.util.Log.d("SwitchPhone", "StartReceiver ${intent.action} autostart=${Prefs.autostart(context)}")
        if (!Prefs.autostart(context) && !Prefs.stopOnDisconnect(context)) return
        when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                if (!isTrigger(context, intent)) return
                Prefs.markTrigger(context, true)
                if (!Prefs.autostart(context)) return
            }
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                if (!Prefs.stopOnDisconnect(context) || !isTrigger(context, intent)) return
                Prefs.markTrigger(context, false)
                val pi = PendingIntent.getBroadcast(context, 77, Intent(context, StartReceiver::class.java).setAction(ACTION_STOP_CHECK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                runCatching { (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
                    .setAndAllowWhileIdle(AlarmManager.RTC, System.currentTimeMillis() + STOP_DELAY_MS, pi) }
                return
            }
            ACTION_STOP_CHECK -> {
                if (Prefs.stopOnDisconnect(context) && Prefs.triggerGone(context)) runCatching { PresenceService.stop(context) }
                return
            }
            else -> { if (!Prefs.autostart(context) || !Prefs.bootStart(context)) return }
        }
        // Starting a foreground service from the background can be refused by the system; never crash because of that.
        runCatching { PresenceService.start(context) }.onFailure { android.util.Log.d("SwitchPhone", "service start refused: $it") }
    }

    private fun isTrigger(context: Context, intent: Intent): Boolean {
        val dev: BluetoothDevice? = if (Build.VERSION.SDK_INT >= 33)
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        else @Suppress("DEPRECATION") intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        return Prefs.matchesTrigger(context, runCatching { dev?.name }.getOrNull())
    }

    companion object {
        const val ACTION_STOP_CHECK = "com.muvatec.switchphone.STOP_CHECK"
        const val STOP_DELAY_MS = 3 * 60 * 1000L
    }
}
