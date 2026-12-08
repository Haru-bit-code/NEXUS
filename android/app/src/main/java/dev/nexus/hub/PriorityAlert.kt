package dev.nexus.hub

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object PriorityAlert {
    private const val CHANNEL = "priority"
    private const val GENERIC = "NEXUS priority signal"

    private fun inbox(context: Context) = PendingIntent.getActivity(context, 0,
        Intent(context, MainActivity::class.java).putExtra("deviceInbox", true),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** False when Android would drop the alert: notifications or this channel are switched off. */
    fun ready(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** The lock screen only ever shows the generic wording. */
    fun post(context: Context, thread: String, title: String, text: String, open: PendingIntent? = null) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Priority signals", NotificationManager.IMPORTANCE_HIGH))
        fun builder() = Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.nexus)
        val alert = builder()
            .setContentTitle(title)
            .setContentText(text)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(builder().setContentTitle(GENERIC).setContentText("Unlock to review.").build())
            .setAutoCancel(true)
            .setContentIntent(open ?: inbox(context))
            .build()
        manager.notify(thread, 1, alert)
    }

    fun test(context: Context) = post(context, "test", GENERIC, "Test alert. NEXUS can notify you.")

    /** Says that a code arrived without reading it out; tapping opens the app that received it. */
    fun code(context: Context, thread: String, source: String, app: String) {
        val open = context.packageManager.getLaunchIntentForPackage(source)?.let {
            PendingIntent.getActivity(context, source.hashCode(), it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        post(context, thread, "Sign-in code in $app", "Open that app to see it. NEXUS does not keep codes.", open)
    }
}
