package id.nabunglock.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import id.nabunglock.app.NabungLockApp
import id.nabunglock.app.R
import id.nabunglock.app.ui.applock.LockOverlayActivity
import id.nabunglock.app.ui.main.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AppLockMonitorService : Service() {

    private var monitorJob: Job? = null
    private var lastPromptedPkg: String? = null
    private var lastPromptTime: Long = 0L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification())
        startMonitoring()
        return START_STICKY
    }

    private fun startMonitoring() {
        monitorJob?.cancel()
        val app = application as NabungLockApp
        monitorJob = CoroutineScope(Dispatchers.Default).launch {
            while (isActive) {
                try {
                    if (UsageStatsHelper.hasUsageStatsPermission(this@AppLockMonitorService) &&
                        app.repository.isAppLockRequiredRightNow()
                    ) {
                        val fgPkg = UsageStatsHelper.getForegroundPackage(this@AppLockMonitorService)
                        if (fgPkg != null && !UsageStatsHelper.isSafeSystemPackage(this@AppLockMonitorService, fgPkg)) {
                            val restricted = app.repository.getEnabledLockedApps().map { it.packageName }.toSet()
                            val now = System.currentTimeMillis()
                            if (fgPkg in restricted && (fgPkg != lastPromptedPkg || now - lastPromptTime > 4_000L)) {
                                lastPromptedPkg = fgPkg
                                lastPromptTime = now
                                val lockIntent = Intent(this@AppLockMonitorService, LockOverlayActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                    putExtra("locked_package", fgPkg)
                                }
                                startActivity(lockIntent)
                            }
                        }
                    }
                } catch (_: Exception) {
                }
                delay(1_500L)
            }
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, NabungLockApp.CHANNEL_LOCK)
            .setContentTitle("Nabung Lock Aktif")
            .setContentText("Memantau aplikasi pilihan sampai setoran hari ini tercatat.")
            .setSmallIcon(R.drawable.ic_lock)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val NOTIFICATION_ID = 1001
    }
}
