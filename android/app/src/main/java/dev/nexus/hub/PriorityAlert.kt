package dev.nexus.hub

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object PriorityAlert {
    fun post(context: Context, thread: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return
        val channel = NotificationChannel("priority", "Priority signals", NotificationManager.IMPORTANCE_HIGH)
        manager.createNotificationChannel(channel)
        val intent = PendingIntent.getActivity(context, 0,
            Intent(context, MainActivity::class.java).putExtra("deviceInbox", true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val alert = Notification.Builder(context, channel.id)
            .setSmallIcon(R.drawable.nexus)
            .setContentTitle("NEXUS priority signal")
            .setContentText("Open your device inbox to review.")
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(intent)
            .build()
        manager.notify(thread, 1, alert)
    }
}
