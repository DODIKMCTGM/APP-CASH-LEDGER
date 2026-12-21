package id.nabunglock.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import id.nabunglock.app.NabungLockApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val app = context.applicationContext as? NabungLockApp ?: return
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    app.repository.syncObligationsUpToToday()
                    if (app.preferences.isAppLockEnabledOnce() && UsageStatsHelper.hasUsageStatsPermission(context)) {
                        val svc = Intent(context, AppLockMonitorService::class.java)
                        try {
                            ContextCompat.startForegroundService(context, svc)
                        } catch (_: Exception) {
                            // Di Android 14/15, sistem dapat membatasi start FGS langsung dari background
                        }
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
