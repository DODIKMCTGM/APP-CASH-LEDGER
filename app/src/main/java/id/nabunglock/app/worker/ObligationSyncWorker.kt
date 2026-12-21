package id.nabunglock.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import id.nabunglock.app.NabungLockApp

class ObligationSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val app = applicationContext as NabungLockApp
            app.repository.syncObligationsUpToToday()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
