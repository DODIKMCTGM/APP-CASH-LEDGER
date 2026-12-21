package id.nabunglock.app.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import id.nabunglock.app.ui.applock.LockOverlayActivity
import id.nabunglock.app.ui.camera.CameraProofActivity
import java.time.LocalDate
import java.time.ZoneId

class AppLockMonitorService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var isRunning = false
    private var lastLaunchedPkg: String? = null
    private var lastLaunchTimeMs: Long = 0L

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (!isRunning) return
            checkForegroundAndEnforceLock()
            handler.postDelayed(this, POLL_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        handler.post(pollRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!isRunning) {
            isRunning = true
            handler.post(pollRunnable)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacks(pollRunnable)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun checkForegroundAndEnforceLock() {
        val foregroundPkg = UsageStatsHelper.getForegroundPackageName(this) ?: return

        // Hindari mengunci diri sendiri atau alur bukti foto
        if (foregroundPkg == packageName) return
        if (isExemptSystemPackage(foregroundPkg)) return

        val lockedPackages = getLockedPackages(this)
        if (foregroundPkg !in lockedPackages) {
            lastLaunchedPkg = null
            return
        }

        val todayKey = LocalDate.now(ZoneId.systemDefault()).toString()
        val hasPhotoProofToday = hasPhotoProofForDate(this, todayKey)

        // Aturan inti: bila belum ada bukti foto hari ini, blokir akses app
        if (!hasPhotoProofToday) {
            val now = System.currentTimeMillis()
            val isSameRecentLaunch =
                foregroundPkg == lastLaunchedPkg && (now - lastLaunchTimeMs) < RELAUNCH_COOLDOWN_MS

            if (!isSameRecentLaunch) {
                lastLaunchedPkg = foregroundPkg
                lastLaunchTimeMs = now
                launchProofLockOverlay(foregroundPkg, todayKey)
            }
        } else {
            lastLaunchedPkg = null
        }
    }

    private fun launchProofLockOverlay(targetPackage: String, dateKey: String) {
        val intent = Intent(this, LockOverlayActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
            putExtra(LockOverlayActivity.EXTRA_TARGET_PACKAGE, targetPackage)
            putExtra(LockOverlayActivity.EXTRA_DATE_KEY, dateKey)
            putExtra(LockOverlayActivity.EXTRA_REQUIRE_PHOTO_PROOF, true)
        }
        startActivity(intent)
    }

    private fun isExemptSystemPackage(pkg: String): Boolean {
        return pkg == "com.android.systemui" ||
            pkg.contains("launcher", ignoreCase = true) ||
            pkg == CameraProofActivity::class.java.`package`?.name
    }

    private fun getLockedPackages(context: Context): Set<String> {
        // Sambungkan ke DataStore / SharedPreferences / Room DAO milik NabungLock
        val prefs = context.getSharedPreferences("nabunglock_prefs", Context.MODE_PRIVATE)
        return prefs.getStringSet("locked_packages", emptySet()).orEmpty()
    }

    private fun hasPhotoProofForDate(context: Context, dateKey: String): Boolean {
        // Sambungkan ke NabungRepository / Room DAO: true hanya jika ada deposit tanggal `dateKey`
        // yang memiliki photoUri/photoPath valid & non-kosong.
        val prefs = context.getSharedPreferences("nabunglock_proof_cache", Context.MODE_PRIVATE)
        val photoPath = prefs.getString("photo_proof_$dateKey", null)
        return !photoPath.isNullOrBlank()
    }

    companion object {
        private const val POLL_INTERVAL_MS = 600L
        private const val RELAUNCH_COOLDOWN_MS = 1200L
    }
}
