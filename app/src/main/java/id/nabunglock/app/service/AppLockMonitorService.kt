package id.nabunglock.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import id.nabunglock.app.NabungLockApp
import id.nabunglock.app.R
import id.nabunglock.app.ui.applock.LockOverlayActivity
import id.nabunglock.app.ui.main.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AppLockMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null
    private var lastPromptedPkg: String? = null
    private var lastPromptTime: Long = 0L
    private var lastNotifTime: Long = 0L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), fgsType)
        startMonitoring()
        return START_STICKY
    }

    private fun startMonitoring() {
        monitorJob?.cancel()
        val app = application as NabungLockApp
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        monitorJob = serviceScope.launch {
            while (isActive) {
                val screenOn = powerManager?.isInteractive ?: true
                if (!screenOn) {
                    delay(2_500L)
                    continue
                }
                try {
                    if (UsageStatsHelper.hasUsageStatsPermission(this@AppLockMonitorService) &&
                        app.preferences.isAppLockEnabledOnce()
                    ) {
                        val pending = app.repository.getPendingMandatoryTargetRightNow()
                        if (pending != null) {
                            val fgPkg = UsageStatsHelper.getForegroundPackage(this@AppLockMonitorService)
                            if (fgPkg != null && !UsageStatsHelper.isSafeSystemPackage(this@AppLockMonitorService, fgPkg)) {
                                val restricted = app.repository.getEnabledLockedApps().map { it.packageName }.toSet()
                                val now = System.currentTimeMillis()
                                if (fgPkg in restricted && (fgPkg != lastPromptedPkg || now - lastPromptTime > 650L)) {
                                    lastPromptedPkg = fgPkg
                                    lastPromptTime = now

                                    if (now - lastNotifTime > 15_000L) {
                                        lastNotifTime = now
                                        DailyReminderReceiver.showReminderNotification(
                                            context = this@AppLockMonitorService,
                                            targetId = pending.target.id,
                                            saved = pending.savedAmount,
                                            goal = pending.target.targetAmount,
                                            targetName = pending.target.name
                                        )
                                    }

                                    val lockIntent = Intent(this@AppLockMonitorService, LockOverlayActivity::class.java).apply {
                                        addFlags(
                                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                                Intent.FLAG_ACTIVITY_NO_ANIMATION
                                        )
                                        putExtra(LockOverlayActivity.EXTRA_LOCKED_PACKAGE, fgPkg)
                                        putExtra(LockOverlayActivity.EXTRA_TARGET_ID, pending.target.id)
                                        putExtra(LockOverlayActivity.EXTRA_TARGET_NAME, pending.target.name)
                                        putExtra(LockOverlayActivity.EXTRA_SAVED_AMOUNT, pending.savedAmount)
                                        putExtra(LockOverlayActivity.EXTRA_TARGET_AMOUNT, pending.target.targetAmount)
                                        putExtra(LockOverlayActivity.EXTRA_DAILY_QUOTA, pending.target.dailyQuota)
                                    }
                                    startActivity(lockIntent)
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                }
                // Polling lebih ketat (400ms) saat layar menyala agar aplikasi langsung tertutup kembali
                delay(400L)
            }
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, NabungLockApp.CHANNEL_LOCK)
            .setContentTitle("Nabung Lock Aktif (Mode Ketat)")
            .setContentText("Membatasi aplikasi pilihan jika Target Wajib hari ini belum disetor sejak 06:00.")
            .setSmallIcon(R.drawable.ic_lock)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val NOTIFICATION_ID = 1001
    }
}
