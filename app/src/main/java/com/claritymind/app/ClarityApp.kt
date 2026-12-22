package com.claritymind.app

import android.app.Application
import com.claritymind.app.reminder.NotificationHelper
import com.claritymind.app.util.localizedContext

class ClarityApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannel(localizedContext())
    }
}
