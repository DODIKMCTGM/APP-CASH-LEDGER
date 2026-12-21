package id.nabunglock.app.service

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings

object UsageStatsHelper {

    /**
     * Daftar aplikasi sistem yang TIDAK BOLEH PERNAH dibatasi demi keselamatan pengguna.
     */
    private val SAFETY_ALLOWLIST = setOf(
        "id.nabunglock.app",
        "id.nabunglock.app.debug",
        "com.android.settings",
        "com.android.phone",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.server.telecom",
        "com.android.emergency",
        "com.android.systemui",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller"
    )

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasOverlayPermission(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun getForegroundPackage(context: Context): String? {
        if (!hasUsageStatsPermission(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val start = end - 5_000L
        val events = usm.queryEvents(start, end)
        val event = UsageEvents.Event()
        var lastPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val isResumed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            if (isResumed) {
                lastPkg = event.packageName
            }
        }
        // Fallback: jika aplikasi sudah lama terbuka (tidak ada event baru dalam 5 detik)
        if (lastPkg == null) {
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_BEST, end - 60_000L, end)
            if (!stats.isNullOrEmpty()) {
                lastPkg = stats.maxByOrNull { it.lastTimeUsed }?.packageName
            }
        }
        return lastPkg
    }

    fun isSafeSystemPackage(context: Context, packageName: String): Boolean {
        if (packageName in SAFETY_ALLOWLIST) return true
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolvers = context.packageManager.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolvers.any { it.activityInfo.packageName == packageName }
    }
}
