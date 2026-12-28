package com.bear.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra("id", -1L)
        val item = Reminders.find(context, id)
        if (item == null || item.done) return
        val text = item.text

        Feed.add(context, "⏰ " + text)
        showNotification(context, id, text)

        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nm = context.getSystemService(NotificationManager::class.java)
        val quiet = am.ringerMode != AudioManager.RINGER_MODE_NORMAL ||
            nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        if (quiet) return

        val phrase = "Напоминание. $text"
        val svc = BearService.instance
        if (svc != null) {
            svc.say(phrase)
        } else {
            val pending = goAsync()
            try {
                context.startForegroundService(Intent(context, BearService::class.java))
            } catch (e: Exception) {
            }
            Handler(Looper.getMainLooper()).postDelayed({
                BearService.instance?.say(phrase)
                pending.finish()
            }, 4000)
        }
    }

    private fun showNotification(ctx: Context, id: Long, text: String) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("reminders", "Напоминания", NotificationManager.IMPORTANCE_HIGH)
        )
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(ctx, "reminders")
            .setContentTitle("⏰ Напоминание")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify((id % 1000000L).toInt(), n)
    }
}
