package dev.nexus.mock

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import org.json.JSONArray
import org.json.JSONObject

private const val CHANNEL = "mock"
private const val BATCH = 20

private fun Context.array(name: String) = JSONArray(assets.open(name).bufferedReader().use { it.readText() })
private fun Context.items() = array("items.json").let { a -> (0 until a.length()).map(a::getJSONObject) }
private fun Context.manager() = getSystemService(NotificationManager::class.java)

private fun Context.post(item: JSONObject, index: Int, suffix: String) {
    manager().createNotificationChannel(NotificationChannel(CHANNEL, "Mock alerts", NotificationManager.IMPORTANCE_DEFAULT))
    val open = PendingIntent.getActivity(this, index, Intent(this, MockActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    val text = (item.getString("text") + " " + suffix).trim()
    val builder = Notification.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_email)
        .setContentTitle(item.getString("title")).setContentText(text).setContentIntent(open).setAutoCancel(true)
    when (item.getString("style")) {
        "email" -> builder.setCategory(Notification.CATEGORY_EMAIL)
        "message" -> builder.setCategory(Notification.CATEGORY_MESSAGE)
    }
    manager().notify(index, builder.build())
}

/** adb shell am broadcast -n <package>/dev.nexus.mock.Post --ei from 0 --ei count 20 */
class Post : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getBooleanExtra("clear", false)) { context.manager().cancelAll(); return }
        val items = context.items()
        val from = intent.getIntExtra("from", 0)
        val to = minOf(items.size, from + intent.getIntExtra("count", BATCH).coerceIn(1, BATCH))
        val suffix = intent.getStringExtra("suffix").orEmpty()
        val pending = goAsync()
        Thread {
            // Spaced out because Android drops notifications posted faster than a few per second.
            for (i in from until to) { context.post(items[i], i, suffix); Thread.sleep(250) }
            pending.finish()
        }.start()
    }
}

class MockActivity : Activity() {
    private var next = 0
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        val items = items()
        // The mail mock lists its whole mailbox; the others list what they can send.
        val lines = if ("mailbox.json" in assets.list("").orEmpty()) array("mailbox.json").let { a ->
            (0 until a.length()).map(a::getJSONObject).sortedBy { it.getInt("ageDays") }.map {
                (if (it.getJSONArray("labels").toString().contains("UNREAD")) "● " else "") + it.getString("sender") + "\n" + it.getString("subject") }
        } else items.map { it.getString("title") + "\n" + it.getString("text") }
        val send = Button(this).apply { text = "Send next $BATCH notifications" }
        send.setOnClickListener {
            val start = next; next = if (start + BATCH >= items.size) 0 else start + BATCH
            sendBroadcast(Intent(this, Post::class.java).putExtra("from", start))
        }
        val clear = Button(this).apply { text = "Clear notifications"; setOnClickListener { manager().cancelAll() } }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; fitsSystemWindows = true
            addView(send); addView(clear)
            addView(ListView(context).apply { adapter = ArrayAdapter(context, android.R.layout.simple_list_item_1, lines) })
        })
    }
}
