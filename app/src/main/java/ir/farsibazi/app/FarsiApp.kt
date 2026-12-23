package ir.farsibazi.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import ir.farsibazi.app.audio.DownloadWorker
import ir.farsibazi.app.data.AppDatabase
import ir.farsibazi.app.data.GameRepository
import ir.farsibazi.app.data.SettingsStore
import ir.farsibazi.core.AudioStore
import ir.farsibazi.core.WordBank
import java.io.File

class FarsiApp : Application() {
    val wordBank: WordBank by lazy { WordBank.loadBundled() }
    /** filesDir is permanent storage; the system never clears it like the cache. */
    val audioStore: AudioStore by lazy { AudioStore(File(filesDir, "audio")) }
    val repository: GameRepository by lazy { GameRepository(AppDatabase.create(this), wordBank) }
    val settings: SettingsStore by lazy { SettingsStore(this) }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(DownloadWorker.CHANNEL, "دانلود صداها", NotificationManager.IMPORTANCE_LOW)
        )
        DownloadWorker.startIfNeeded(this)
    }
}
