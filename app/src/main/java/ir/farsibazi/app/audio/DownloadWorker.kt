package ir.farsibazi.app.audio

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import ir.farsibazi.app.BuildConfig
import ir.farsibazi.app.FarsiApp
import ir.farsibazi.app.R
import ir.farsibazi.core.DownloadProgress
import ir.farsibazi.core.DownloadResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val store = (applicationContext as FarsiApp).audioStore
        // May be refused when started from the background; the download then runs as ordinary work.
        runCatching { setForeground(foregroundInfo(store.progress())) }
        var lastReport = 0L
        val result = store.sync(BuildConfig.AUDIO_BASE_URL, { isStopped }) { p ->
            val now = System.currentTimeMillis()
            if (now - lastReport > 700 || p.done == p.total) {
                lastReport = now
                setProgressAsync(workDataOf(KEY_DONE to p.done, KEY_TOTAL to p.total))
                runCatching {
                    applicationContext.getSystemService(NotificationManager::class.java)
                        .notify(NOTIFICATION_ID, notification(p))
                }
            }
        }
        if (result == DownloadResult.COMPLETE) Result.success() else Result.retry()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo =
        foregroundInfo(DownloadProgress(0, 0, 0, 0))

    private fun notification(p: DownloadProgress): Notification =
        NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_download)
            .setContentTitle("دانلود فایل‌های صوتی")
            .setContentText(if (p.total == 0) "در حال آماده‌سازی" else "${p.done} از ${p.total} (${p.percent}٪)")
            .setProgress(p.total, p.done, p.total == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

    private fun foregroundInfo(p: DownloadProgress): ForegroundInfo =
        if (Build.VERSION.SDK_INT >= 29)
            ForegroundInfo(NOTIFICATION_ID, notification(p), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else ForegroundInfo(NOTIFICATION_ID, notification(p))

    companion object {
        const val CHANNEL = "audio_download"
        const val WORK = "audio"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        private const val NOTIFICATION_ID = 1

        val isConfigured: Boolean get() = BuildConfig.AUDIO_BASE_URL.isNotBlank()

        /** Called on every app start: restarts unless a download is running right now. */
        fun startIfNeeded(context: Context) {
            if (!isConfigured) return
            thread {
                runCatching {
                    val running = WorkManager.getInstance(context).getWorkInfosForUniqueWork(WORK).get()
                        .any { it.state == WorkInfo.State.RUNNING }
                    if (!running) start(context)
                }
            }
        }

        fun start(context: Context) {
            if (!isConfigured) return
            val request = OneTimeWorkRequestBuilder<DownloadWorker>()
                // Any connection, including mobile data.
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
