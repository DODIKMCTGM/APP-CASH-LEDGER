package id.nabunglock.app.ui.applock

import android.content.Intent
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import id.nabunglock.app.databinding.ActivityLockOverlayBinding
import id.nabunglock.app.ui.camera.CameraProofActivity
import id.nabunglock.app.util.Formatters

class LockOverlayActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLockOverlayBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLockOverlayBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Tombol Back langsung keluar ke Layar Utama (tidak bisa kembali ke aplikasi terkunci)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                goHome()
            }
        })

        renderFromIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        renderFromIntent(intent)
    }

    private fun renderFromIntent(currentIntent: Intent) {
        val pkg = currentIntent.getStringExtra(EXTRA_LOCKED_PACKAGE).orEmpty()
        val targetId = currentIntent.getLongExtra(EXTRA_TARGET_ID, -1L)
        val targetName = currentIntent.getStringExtra(EXTRA_TARGET_NAME).orEmpty()
        val saved = currentIntent.getLongExtra(EXTRA_SAVED_AMOUNT, 0L)
        val goal = currentIntent.getLongExtra(EXTRA_TARGET_AMOUNT, 0L)
        val quota = currentIntent.getLongExtra(EXTRA_DAILY_QUOTA, 0L)

        val mainText = if (goal > 0L) {
            "Mohon anda menabung dulu ${Formatters.rupiah(saved)} sampai ${Formatters.rupiah(goal)}"
        } else {
            "Setoran wajib hari ini belum tercatat. Foto bukti setoran untuk membuka akses."
        }
        val extraInfo = buildString {
            append(mainText)
            if (targetName.isNotBlank()) {
                append("\n\nTarget Wajib: $targetName")
            }
            if (quota > 0L) {
                append("\nJatah hari ini: ${Formatters.rupiah(quota)}")
            }
            if (pkg.isNotBlank()) {
                append("\nAplikasi dibatasi: $pkg")
            }
        }
        binding.tvLockMessage.text = extraInfo

        binding.btnOpenProof.setOnClickListener {
            val proofIntent = Intent(this, CameraProofActivity::class.java).apply {
                if (targetId > 0L) putExtra(CameraProofActivity.EXTRA_TARGET_ID, targetId)
            }
            startActivity(proofIntent)
            finish()
        }

        binding.btnBackHome.setOnClickListener {
            goHome()
        }
    }

    private fun goHome() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(home)
        finishAndRemoveTask()
    }

    companion object {
        const val EXTRA_LOCKED_PACKAGE = "locked_package"
        const val EXTRA_TARGET_ID = "extra_target_id"
        const val EXTRA_TARGET_NAME = "extra_target_name"
        const val EXTRA_SAVED_AMOUNT = "extra_saved_amount"
        const val EXTRA_TARGET_AMOUNT = "extra_target_amount"
        const val EXTRA_DAILY_QUOTA = "extra_daily_quota"
    }
}
