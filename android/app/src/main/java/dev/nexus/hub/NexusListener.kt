package dev.nexus.hub

import android.app.Notification
import android.content.ComponentName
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
    override fun onListenerConnected() { live = this; importActive() }
    override fun onListenerDisconnected() {
        live = null
        requestRebind(ComponentName(this, NexusListener::class.java))
    }
    /** Reads what is already in the notification shade. Repeats are ignored by their identifier. */
    fun importActive() {
        if (!prefs().getBoolean("capture", false)) return
        runCatching { activeNotifications?.forEach { consider(it, alert = false) } }
            .onFailure { note("Could not read current notifications: " + it.javaClass.simpleName) }
    }
    override fun onNotificationPosted(sbn: StatusBarNotification) = consider(sbn, alert = true)

    private fun consider(sbn: StatusBarNotification, alert: Boolean) {
        if (!prefs().getBoolean("capture", false) || sbn.packageName == packageName) return
        val n = sbn.notification
        if (n.visibility == Notification.VISIBILITY_SECRET || n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val critical = n.category in setOf(Notification.CATEGORY_CALL,Notification.CATEGORY_ALARM,Notification.CATEGORY_ERROR)
        if (!critical && n.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        executor.execute {
            runCatching {
                if (!prefs().getBoolean("capture", false)) return@execute
                val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.take(256)?.toString().orEmpty()
                val body = (n.extras.getCharSequence(Notification.EXTRA_TEXT) ?: n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
                    ?.take(1200)?.toString().orEmpty()
                val text = "$title $body"
                if (text.isBlank()) return@execute
                if (Rules.sensitive(text)) {
                    countSkipped(sbn)
                    val source = appName(sbn.packageName)
                    // A silenced code would otherwise go unnoticed, since it is never stored.
                    if (alert && prefs().getBoolean("mirror",false) && source !in excludedApps() && firstAlert(sbn, text))
                        PriorityAlert.code(this, digest(sbn.packageName + "|code"), sbn.packageName, source)
                    return@execute
                }
                val app = appName(sbn.packageName)
                if (app in excludedApps()) return@execute
                val base = rules.decide(text,critical)
                val identity = Memory.identity(sender(n, title, app))
                var learned = base
                if (identity != null && prefs().getBoolean("learn",false)) {
                    val (who, name) = identity
                    val store = Store.get(this)
                    // Apps re-post unchanged alerts and a reconnect re-reads them. Only a new message time or text counts.
                    Rules.addRecent(prefs().getString("learnedSeen","").orEmpty(), digest(sbn.key + "|" + n.`when` + "|" + text), 500)?.let {
                        prefs().edit().putString("learnedSeen",it).apply()
                        store.learn(Fact(who, app, name, 1, 0, 0, base.score, base.category, sbn.postTime))
                    }
                    store.person(who)?.let { learned = Memory.adjust(base, it.level, critical, rules.protects(text)) }
                }
                val decision = Profile.load(this).apply(learned, text, app, critical, identity?.first)
                val channel = if (sbn.packageName == Telephony.Sms.getDefaultSmsPackage(this)) "sms" else "notification"
                val thread = digest(sbn.packageName + "|" + (n.shortcutId ?: title))
                Source.remember(thread, n.contentIntent)
                // Repeated posts with the same source key and content share a five-minute bucket.
                val id = digest(sbn.key + "|" + sbn.postTime / 300000L + "|" + text)
                val show = prefs().getBoolean("content",false)
                val shownTitle = if (show && title.isNotBlank()) Rules.mask(title) else decision.category + " update"
                val shownBody = if (show) Rules.mask(body.take(300)) else ""
                val inserted = Store.get(this).insert("device",Item(id,thread,shownTitle,app,channel,decision,sbn.postTime,shownBody))
                if (inserted) { count("saved"); prefs().edit().putLong("savedAt",System.currentTimeMillis()).remove("captureError").apply() }
                if (alert && inserted && prefs().getBoolean("mirror",false) &&
                    AlertLevel.of(prefs().getString("alertLevel",null)).wants(decision.score, critical) && firstAlert(sbn, text)) {
                    PriorityAlert.post(this, thread, if (show) app else "NEXUS priority signal",
                        if (show) listOf(shownTitle, shownBody).filter(String::isNotBlank).joinToString(": ")
                        else "$app · ${decision.category} · ${decision.score}")
                }
            }.onFailure { note("Last capture failed: " + it.javaClass.simpleName) }
            // Originals always remain under Android's control, including on failure.
        }
    }
    /** Opening and swiping away are the two signals of interest Android reports. */
    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap, reason: Int) {
        if (BuildConfig.DEBUG) android.util.Log.d("NexusRemoval", "reason $reason")
        val opened = when (reason) { REASON_CLICK -> true; REASON_CANCEL -> false; else -> return }
        if (!prefs().getBoolean("capture", false) || !prefs().getBoolean("learn", false)) return
        if (sbn.packageName == packageName || sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        executor.execute {
            runCatching {
                val title = sbn.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.take(256)?.toString().orEmpty()
                val app = appName(sbn.packageName)
                if (app in excludedApps()) return@execute
                Memory.identity(sender(sbn.notification, title, app))?.let { Store.get(this).react(it.first, app, opened) }
            }.onFailure { note("Could not update the priority list: " + it.javaClass.simpleName) }
        }
    }
    /** Messages and mail are remembered by sender or conversation; everything else by app. */
    private fun sender(n: Notification, title: String, app: String): String {
        val message = n.category == Notification.CATEGORY_MESSAGE || n.category == Notification.CATEGORY_EMAIL ||
            n.shortcutId != null || n.extras.getString(Notification.EXTRA_TEMPLATE)?.contains("MessagingStyle") == true
        if (!message) return app
        return n.extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.takeIf(String::isNotBlank)
            ?: title.ifBlank { app }
    }
    private fun digest(input: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(Keys.hmac())
        return android.util.Base64.encodeToString(mac.doFinal(input.toByteArray()), android.util.Base64.NO_WRAP)
    }
    /** Apps re-post unchanged notifications; each message is announced once. */
    private fun firstAlert(sbn: StatusBarNotification, text: String): Boolean {
        val seen = Rules.addRecent(prefs().getString("alertSeen","").orEmpty(), digest(sbn.key + "|" + sbn.notification.`when` + "|" + text))
            ?: return false
        prefs().edit().putString("alertSeen",seen).apply()
        return true
    }
    /** Counts each skipped post once, although it is read again on every reconnect. No message text is kept. */
    private fun countSkipped(sbn: StatusBarNotification) {
        val seen = Rules.addRecent(prefs().getString("skippedSeen","").orEmpty(), digest(sbn.key + "|" + sbn.postTime)) ?: return
        prefs().edit().putString("skippedSeen",seen).apply()
        count("skippedCodes")
    }
    /** Apps switched off in the Notification Router are neither stored nor learned from. */
    private fun excludedApps(): Set<String> = prefs().getStringSet("excluded", emptySet()).orEmpty()
    private fun appName(source: String) = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(source, 0)).toString()
    }.getOrDefault(source.substringAfterLast('.')).take(60)
    private fun count(key: String) { prefs().edit().putInt(key, prefs().getInt(key,0) + 1).apply() }
    private fun note(message: String) { prefs().edit().putString("captureError", message).apply() }
    override fun onDestroy() { live = null; executor.shutdown(); super.onDestroy() }
    companion object {
        @Volatile var live: NexusListener? = null
            private set
    }
}
