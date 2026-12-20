package com.claritymind.app

import android.app.Application
import com.claritymind.app.reminder.NotificationHelper

class ClarityApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannel(this)
    }
}
