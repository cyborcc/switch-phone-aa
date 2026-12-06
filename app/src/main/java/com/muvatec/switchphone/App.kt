package com.muvatec.switchphone

import android.app.Application

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        langOverride = Prefs.language(this)
    }
}
