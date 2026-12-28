package com.bear.assistant

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.notification.NotificationListenerService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.rescheduleAll(context)
        try {
            NotificationListenerService.requestRebind(ComponentName(context, NotifListener::class.java))
        } catch (e: Exception) {
        }
        try {
            context.startForegroundService(Intent(context, BearService::class.java))
        } catch (e: Exception) {
        }
    }
}
