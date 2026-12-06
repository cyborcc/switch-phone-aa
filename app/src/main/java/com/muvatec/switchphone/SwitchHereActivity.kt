package com.muvatec.switchphone

import android.app.Activity
import android.os.Bundle
import android.widget.Toast

/** Icon shortcut (tr("Usar este celular", "Use this phone", "Dieses Handy verwenden")): no UI, just asks the active phone to hand the dongle over. */
class SwitchHereActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Presence.selfProjecting) {
            Toast.makeText(this, tr("Este celular ya está activo", "This phone is already active", "Dieses Handy ist bereits aktiv"), Toast.LENGTH_SHORT).show()
        } else {
            PresenceService.requestHere(this)
            Toast.makeText(this, tr("Pidiendo el control del carro…", "Requesting control of the car…", "Fordere die Steuerung des Autos an…"), Toast.LENGTH_SHORT).show()
        }
        finish()
    }
}
