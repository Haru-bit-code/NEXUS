package dev.nexus.hub

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import org.json.JSONArray
import java.io.File

/** Feeds invented mail, shaped like Gmail API metadata, through the same parsing and scoring as a real scan. */
class MockMailImport : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Thread {
            runCatching {
                val rows = JSONArray(File(context.filesDir, "mockmail.json").readText())
                val mails = (0 until rows.length()).map { MailMemory.parse(rows.getJSONObject(it)) }
                Store.get(context).replaceSource(MailMemory.SOURCE, MailMemory.facts(mails, Rules.load(context), System.currentTimeMillis()))
                Log.i("NexusMock", "imported ${mails.size} messages")
            }.onFailure { Log.w("NexusMock", "import failed: " + it.javaClass.simpleName) }
            pending.finish()
        }.start()
    }
}
