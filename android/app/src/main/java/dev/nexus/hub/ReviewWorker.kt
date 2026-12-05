package dev.nexus.hub

import android.content.Context
import androidx.work.*
import java.util.concurrent.TimeUnit

class ReviewWorker(context: Context, params: WorkerParameters) : Worker(context,params) {
    override fun doWork(): Result {
        val store = Store.get(applicationContext)
        val counts = try {
            store.sweep()
            store.counts()
        } catch (error: Exception) {
            store.log("Local review incomplete · retry scheduled")
            return Result.retry()
        }
        return try {
            store.log(Sync.publish(applicationContext, counts))
            Result.success()
        } catch (error: Exception) {
            store.log("Local review complete · sync pending")
            Result.retry()
        }
    }
    companion object {
        fun schedule(context: Context, minutes: Int) {
            require(minutes in 15..1440)
            val task = PeriodicWorkRequestBuilder<ReviewWorker>(minutes.toLong(),TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("nexus-review",ExistingPeriodicWorkPolicy.UPDATE,task)
            context.prefs().edit().putInt("interval",minutes).apply()
        }
        fun now(context: Context) {
            // REPLACE: a failed sync waiting in backoff must not swallow a new manual request.
            WorkManager.getInstance(context).enqueueUniqueWork("nexus-manual-review",ExistingWorkPolicy.REPLACE,OneTimeWorkRequestBuilder<ReviewWorker>().build())
        }
    }
}
