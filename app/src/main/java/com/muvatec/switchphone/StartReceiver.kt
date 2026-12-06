package com.muvatec.switchphone

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Starts the presence service in the background (boot, app update, Bluetooth link to any device) unless switched off in the settings. */
class StartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!Prefs.autostart(context)) return
        // Starting a foreground service from the background can be refused by the system; never crash because of that.
        runCatching { PresenceService.start(context) }
    }
}
