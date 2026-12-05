package dev.nexus.hub

import android.app.Notification
import android.content.Context
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.Executors
import javax.crypto.Mac

fun Context.prefs() = getSharedPreferences("controls", Context.MODE_PRIVATE)

class NexusListener : NotificationListenerService() {
    private val executor = Executors.newSingleThreadExecutor()
    private val rules by lazy { Rules.load(this) }
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!prefs().getBoolean("capture", false) || sbn.packageName == packageName) return
        val n = sbn.notification
        if (n.visibility == Notification.VISIBILITY_SECRET || n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        executor.execute {
            runCatching {
                if (!prefs().getBoolean("capture", false)) return@execute
                val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.take(256)?.toString().orEmpty()
                val body = n.extras.getCharSequence(Notification.EXTRA_TEXT)?.take(1200)?.toString().orEmpty()
                val text = "$title $body"
                if (text.isBlank() || Rules.sensitive(text)) return@execute
                val critical = n.category in setOf(Notification.CATEGORY_CALL,Notification.CATEGORY_ALARM,Notification.CATEGORY_ERROR)
                val decision = rules.decide(text,critical)
                val channel = if (sbn.packageName == Telephony.Sms.getDefaultSmsPackage(this)) "sms" else "notification"
                fun digest(input: String): String {
                    val mac = Mac.getInstance("HmacSHA256")
                    mac.init(Keys.hmac())
                    return android.util.Base64.encodeToString(mac.doFinal(input.toByteArray()), android.util.Base64.NO_WRAP)
                }
                val thread = digest(sbn.packageName + "|" + (n.shortcutId ?: title))
                // Repeated posts with the same source key and content share a five-minute bucket.
                val id = digest(sbn.key + "|" + sbn.postTime / 300000L + "|" + text)
                val inserted = Store.get(this).insert("device",Item(id,thread,decision.category + " update","Device",channel,decision,sbn.postTime))
                if (inserted && !critical && decision.lane == "priority" && prefs().getBoolean("mirror",false)) {
                    PriorityAlert.post(this,thread)
                }
            }
            // Originals always remain under Android's control, including on failure.
        }
    }
    override fun onDestroy() { executor.shutdown(); super.onDestroy() }
}
