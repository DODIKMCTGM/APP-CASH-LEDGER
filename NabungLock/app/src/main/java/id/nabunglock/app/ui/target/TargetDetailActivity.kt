package id.nabunglock.app.ui.target

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import id.nabunglock.app.NabungLockApp
import id.nabunglock.app.data.db.TargetEntity
import id.nabunglock.app.databinding.ActivityTargetDetailBinding
import id.nabunglock.app.ui.pin.PinActivity
import id.nabunglock.app.util.Formatters
import kotlinx.coroutines.launch

class TargetDetailActivity : AppCompatActivity() {
    private lateinit var binding: ActivityTargetDetailBinding
    private var currentTarget: TargetEntity? = null
    private var pendingStopReason: String = ""

    private val pinVerifyLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            finalizeMandatoryStop()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTargetDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnEditTarget.setOnClickListener {
            currentTarget?.let { t ->
                val intent = Intent(this, CreateTargetActivity::class.java).apply {
                    putExtra(CreateTargetActivity.EXTRA_EDIT_TARGET_ID, t.id)
                }
                startActivity(intent)
            }
        }
        binding.btnNewTarget.setOnClickListener {
            startActivity(Intent(this, CreateTargetActivity::class.java))
        }
        binding.btnToggleOrStop.setOnClickListener {
            currentTarget?.let { handleStopOrDelete(it) }
        }
    }

    override fun onResume() {
        super.onResume()
        loadTarget()
    }

    private fun loadTarget() {
        val id = intent.getLongExtra(EXTRA_TARGET_ID, -1L)
        val app = application as NabungLockApp
        lifecycleScope.launch {
            val t = if (id > 0) app.repository.getTargetById(id) else app.repository.getActiveTarget()
            currentTarget = t
            if (t == null) {
                finish()
                return@launch
            }
            val saved = app.repository.getTotalSavedForTarget(t.id)
            val pct = if (t.targetAmount > 0) ((saved * 100) / t.targetAmount).coerceIn(0, 100).toInt() else 0

            binding.tvDetailName.text = t.name
            val mode = if (t.type == "MANDATORY") "TARGET WAJIB" else "TARGET FLEKSIBEL"
            binding.tvDetailTypeStatus.text = "$mode  •  Status: ${t.status}"
            binding.progressDetail.progress = pct
            binding.tvDetailNumbers.text =
                "Terkumpul: ${Formatters.rupiah(saved)} / ${Formatters.rupiah(t.targetAmount)} ($pct%)\nJatah harian: ${Formatters.rupiah(t.dailyQuota)}"
            binding.tvDetailDates.text =
                "Mulai: ${Formatters.shortDate(t.startDate)}\nPerkiraan selesai: ${Formatters.shortDate(t.estimatedEndDate)}"

            if (t.type == "FLEXIBLE") {
                binding.btnToggleOrStop.text = "Hapus Target Fleksibel"
            } else {
                binding.btnToggleOrStop.text = "Prosedur Hentikan Target Wajib"
            }
        }
    }

    private fun handleStopOrDelete(target: TargetEntity) {
        val app = application as NabungLockApp
        if (target.type == "FLEXIBLE") {
            AlertDialog.Builder(this)
                .setTitle("Hapus Target Fleksibel?")
                .setMessage("Target ini fleksibel sehingga dapat dihapus kapan saja. Riwayat setoran tetap tersimpan.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Hapus") { _, _ ->
                    lifecycleScope.launch {
                        app.repository.deleteFlexibleTarget(target)
                        finish()
                    }
                }
                .show()
        } else {
            val reasonInput = EditText(this).apply {
                hint = "Tulis alasan penghentian darurat (min. 10 huruf)"
            }
            AlertDialog.Builder(this)
                .setTitle("Prosedur Khusus Penghentian")
                .setMessage("Target Wajib tidak bisa dibatalkan begitu saja. Masukkan alasan darurat:")
                .setView(reasonInput)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Lanjut Konfirmasi") { _, _ ->
                    val reason = reasonInput.text.toString().trim()
                    if (reason.length < 10) {
                        Toast.makeText(this, "Alasan terlalu singkat (minimal 10 karakter).", Toast.LENGTH_LONG).show()
                        return@setPositiveButton
                    }
                    pendingStopReason = reason
                    lifecycleScope.launch {
                        if (app.preferences.isPinEnabledOnce()) {
                            pinVerifyLauncher.launch(
                                Intent(this@TargetDetailActivity, PinActivity::class.java).apply {
                                    putExtra(PinActivity.EXTRA_MODE, PinActivity.MODE_VERIFY_ACTION)
                                }
                            )
                        } else {
                            AlertDialog.Builder(this@TargetDetailActivity)
                                .setTitle("Konfirmasi Terakhir")
                                .setMessage("Yakin ingin menghentikan Target Wajib '${target.name}'?")
                                .setNegativeButton("Batal", null)
                                .setPositiveButton("Hentikan") { _, _ -> finalizeMandatoryStop() }
                                .show()
                        }
                    }
                }
                .show()
        }
    }

    private fun finalizeMandatoryStop() {
        val app = application as NabungLockApp
        val target = currentTarget ?: return
        lifecycleScope.launch {
            app.repository.stopMandatoryTargetWithReason(target, pendingStopReason)
            Toast.makeText(this@TargetDetailActivity, "Target wajib dihentikan melalui prosedur khusus.", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    companion object {
        const val EXTRA_TARGET_ID = "extra_target_id"
    }
}
