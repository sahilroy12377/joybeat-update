package com.joybeat.companion

import android.app.Application
import com.joybeat.companion.service.JoybeatNotificationHelper

class JoybeatApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        JoybeatNotificationHelper.ensureChannel(this)
    }
}
