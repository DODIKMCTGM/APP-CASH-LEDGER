package id.nabunglock.app.ui.target

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import id.nabunglock.app.NabungLockApp
import id.nabunglock.app.R
import id.nabunglock.app.data.db.TargetEntity
import id.nabunglock.app.databinding.ActivityCreateTargetBinding
import id.nabunglock.app.domain.SavingsRulesEngine
import id.nabunglock.app.util.Formatters
import kotlinx.coroutines.launch
import java.time.LocalDate

class CreateTargetActivity : AppCompatActivity() {
    private lateinit var binding: ActivityCreateTargetBinding
    private var editingTargetId: Long = -1L
    private var editingTarget: TargetEntity? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreateTargetBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val app = application as NabungLockApp
        editingTargetId = intent.getLongExtra(EXTRA_EDIT_TARGET_ID, -1L)

        if (editingTargetId > 0) {
            binding.tvScreenTitle.text = "Ubah Target Tabungan"
            lifecycleScope.launch {
                editingTarget = app.repository.getTargetById(editingTargetId)
                editingTarget?.let { t ->
                    binding.etTargetName.setText(t.name)
                    binding.etTargetAmount.setText(t.targetAmount.toString())
                    binding.etDailyQuota.setText(t.dailyQuota.toString())
                    if (t.type == "MANDATORY") {
                        binding.rbMandatory.isChecked = true
                        binding.rbFlexible.isEnabled = false
                    }
                    updateEstimatePreview(app)
                }
            }
        }

        binding.etTargetAmount.doAfterTextChanged { lifecycleScope.launch { updateEstimatePreview(app) } }
        binding.etDailyQuota.doAfterTextChanged { lifecycleScope.launch { updateEstimatePreview(app) } }

        binding.btnCancel.setOnClickListener { finish() }
        binding.btnSaveTarget.setOnClickListener { validateAndSave(app) }
    }

    private suspend fun updateEstimatePreview(app: NabungLockApp) {
        val goal = Formatters.parseRupiahInput(binding.etTargetAmount.text?.toString())
        val quota = Formatters.parseRupiahInput(binding.etDailyQuota.text?.toString())
        if (goal > 0 && quota > 0) {
            val holidays = app.repository.getHolidayMap()
            val end = SavingsRulesEngine.estimateEndDate(LocalDate.now(), goal, quota, holidays)
            binding.tvEstimatePreview.text = "Perkiraan selesai: ${Formatters.fullDate(end)} (melewati Minggu & hari libur)."
        }
    }

    private fun validateAndSave(app: NabungLockApp) {
        val name = binding.etTargetName.text?.toString()?.trim().orEmpty()
        val goal = Formatters.parseRupiahInput(binding.etTargetAmount.text?.toString())
        val quota = Formatters.parseRupiahInput(binding.etDailyQuota.text?.toString())
        val isMandatory = binding.rbMandatory.isChecked

        if (name.isBlank()) {
            Toast.makeText(this, "Nama target wajib diisi.", Toast.LENGTH_SHORT).show()
            return
        }
        if (goal <= 0 || quota <= 0) {
            Toast.makeText(this, "Nominal target dan jatah harian harus lebih dari 0.", Toast.LENGTH_SHORT).show()
            return
        }
        if (quota > goal) {
            Toast.makeText(this, "Jatah harian tidak boleh lebih besar dari total target.", Toast.LENGTH_SHORT).show()
            return
        }

        if (isMandatory && editingTarget == null) {
            AlertDialog.Builder(this)
                .setTitle(R.string.mandatory_warning_title)
                .setMessage(R.string.mandatory_warning_msg)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Saya Mengerti & Mulai") { _, _ ->
                    commitSave(app, name, goal, quota, "MANDATORY")
                }
                .show()
        } else {
            commitSave(app, name, goal, quota, if (isMandatory) "MANDATORY" else "FLEXIBLE")
        }
    }

    private fun commitSave(app: NabungLockApp, name: String, goal: Long, quota: Long, type: String) {
        lifecycleScope.launch {
            val holidays = app.repository.getHolidayMap()
            val start = editingTarget?.let { LocalDate.parse(it.startDate) } ?: LocalDate.now()
            val end = SavingsRulesEngine.estimateEndDate(start, goal, quota, holidays)

            if (editingTarget != null) {
                app.repository.updateTarget(
                    editingTarget!!.copy(
                        name = name,
                        targetAmount = goal,
                        dailyQuota = quota,
                        estimatedEndDate = end.toString(),
                        type = type
                    )
                )
            } else {
                app.repository.saveTarget(
                    TargetEntity(
                        name = name,
                        targetAmount = goal,
                        dailyQuota = quota,
                        startDate = start.toString(),
                        estimatedEndDate = end.toString(),
                        type = type,
                        status = "ACTIVE"
                    )
                )
            }
            Toast.makeText(this@CreateTargetActivity, "Target berhasil disimpan.", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    companion object {
        const val EXTRA_EDIT_TARGET_ID = "extra_edit_target_id"
    }
}
