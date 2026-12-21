package id.nabunglock.app.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import id.nabunglock.app.NabungLockApp
import id.nabunglock.app.R
import id.nabunglock.app.ui.camera.CameraProofActivity
import id.nabunglock.app.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Jadwalkan ulang untuk jam 06:00 besok
        DailyReminderScheduler.scheduleDailyAt6Am(context)

        val app = context.applicationContext as? NabungLockApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.repository.syncObligationsUpToToday()
                val pending = app.repository.getPendingMandatoryTargetRightNow(ignoreTimeWindow = true)
                if (pending != null) {
                    showReminderNotification(
                        context = context,
                        targetId = pending.target.id,
                        saved = pending.savedAmount,
                        goal = pending.target.targetAmount,
                        targetName = pending.target.name
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun showReminderNotification(
            context: Context,
            targetId: Long,
            saved: Long,
            goal: Long,
            targetName: String
        ) {
            val openProofIntent = Intent(context, CameraProofActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(CameraProofActivity.EXTRA_TARGET_ID, targetId)
            }
            val pi = PendingIntent.getActivity(
                context,
                3001,
                openProofIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val message = "Mohon anda menabung dulu ${Formatters.rupiah(saved)} sampai ${Formatters.rupiah(goal)}"
            val notification = NotificationCompat.Builder(context, NabungLockApp.CHANNEL_REMINDER)
                .setSmallIcon(R.drawable.ic_lock)
                .setContentTitle("Waktunya Foto Bukti ($targetName)")
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            try {
                manager?.notify(NabungLockApp.NOTIFICATION_REMINDER_ID, notification)
            } catch (_: SecurityException) {
            }
        }
    }
}
