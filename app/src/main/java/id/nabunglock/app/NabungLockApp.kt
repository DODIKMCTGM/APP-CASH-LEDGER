package id.nabunglock.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import id.nabunglock.app.data.datastore.AppPreferences
import id.nabunglock.app.data.db.AppDatabase
import id.nabunglock.app.data.repository.NabungRepository
import id.nabunglock.app.worker.ObligationSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class NabungLockApp : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database by lazy { AppDatabase.getInstance(this) }
    val preferences by lazy { AppPreferences(this) }
    val repository by lazy { NabungRepository(this, database, preferences) }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        scheduleObligationWorker()
        applicationScope.launch {
            repository.seedDefaultHolidaysIfEmpty()
            repository.syncObligationsUpToToday()
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val lockChannel = NotificationChannel(
                CHANNEL_LOCK,
                "Status Pembatasan Aplikasi",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Menampilkan status pemantauan pembatasan aplikasi pilihan Anda."
            }
            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDER,
                "Pengingat Tabungan Harian",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Pengingat setoran harian wajib Senin sampai Sabtu."
            }
            manager.createNotificationChannel(lockChannel)
            manager.createNotificationChannel(reminderChannel)
        }
    }

    private fun scheduleObligationWorker() {
        val request = PeriodicWorkRequestBuilder<ObligationSyncWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "obligation_sync_worker",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    companion object {
        const val CHANNEL_LOCK = "nabung_lock_monitor"
        const val CHANNEL_REMINDER = "nabung_lock_reminder"
    }
}
