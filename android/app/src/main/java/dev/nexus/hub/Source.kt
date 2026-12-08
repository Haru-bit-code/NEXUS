package dev.nexus.hub

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast

/** Takes the user back to where a captured message came from. */
object Source {
    private const val KEPT = 300
    // A notification's own tap action cannot be written to disk, so it lasts only while NEXUS is running.
    private val actions = object : LinkedHashMap<String, PendingIntent>(16, .75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, PendingIntent>) = size > KEPT
    }

    @Synchronized fun remember(thread: String, action: PendingIntent?) { if (action != null) actions[thread] = action }
    @Synchronized private fun action(thread: String) = actions[thread]

    /** Opens the exact message when its notification action is still held, otherwise just the app. */
    fun open(context: Context, thread: String?, app: String) {
        if (thread != null && action(thread)?.let { send(context, it) } == true) return
        val manager = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val found = manager.queryIntentActivities(launcher, 0).firstOrNull { it.loadLabel(manager).toString().take(60) == app }
        val intent = found?.let { manager.getLaunchIntentForPackage(it.activityInfo.packageName) }
        val opened = intent != null && runCatching { context.startActivity(intent) }.isSuccess
        val message = if (!opened) "$app could not be opened on this phone" else if (thread != null) "Opened $app. The exact message is no longer linked." else null
        if (message != null) Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    private fun send(context: Context, action: PendingIntent) = runCatching {
        val options = if (Build.VERSION.SDK_INT >= 34) ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle() else null
        action.send(context, 0, null, null, null, null, options)
    }.isSuccess
}
