package money.fold.runway

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class RunwaySyncWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        if (BuildConfig.RUNWAY_API_URL.contains("example.workers.dev") || BuildConfig.RUNWAY_API_TOKEN == "not-configured") {
            RunwayStore.setError(applicationContext, "API not configured")
            RunwayWidgetProvider.updateAll(applicationContext)
            return Result.failure()
        }

        val force = inputData.getBoolean(KEY_FORCE, false)
        val path = if (force) "/api/refresh" else "/api/runway"
        return try {
            RunwayStore.save(applicationContext, RunwayApi.request(path, post = force))
            RunwayWidgetProvider.updateAll(applicationContext)
            Result.success()
        } catch (error: Exception) {
            RunwayStore.setError(applicationContext, if (error is java.net.SocketTimeoutException) "Refresh timed out. Please try again."
                else if (error is java.net.UnknownHostException) "Cannot reach the server. Check your internet connection."
                else error.message ?: "Last refresh failed. Please try again.")
            RunwayWidgetProvider.updateAll(applicationContext)
            if (!force && runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object { const val KEY_FORCE = "force_refresh" }
}
