package id.nabunglock.app.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import id.nabunglock.app.NabungLockApp
import id.nabunglock.app.data.db.TargetEntity
import id.nabunglock.app.databinding.ActivityCameraProofBinding
import id.nabunglock.app.domain.SavingsRulesEngine
import id.nabunglock.app.util.Formatters
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

class CameraProofActivity : AppCompatActivity() {
    private lateinit var binding: ActivityCameraProofBinding
    private var imageCapture: ImageCapture? = null
    private var capturedFile: File? = null

    private val cameraPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCamera()
        else {
            Toast.makeText(this, "Izin kamera diperlukan untuk mengambil bukti foto.", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCameraProofBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) {
            startCamera()
        } else {
            cameraPermLauncher.launch(Manifest.permission.CAMERA)
        }

        binding.btnCapture.setOnClickListener { takePhoto() }
        binding.btnRetake.setOnClickListener { resetPreview() }
        binding.btnProceedAmount.setOnClickListener { showAmountDialog() }
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            val cameraProvider = providerFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(binding.previewView.surfaceProvider)
            }
            imageCapture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
            } catch (e: Exception) {
                Toast.makeText(this, "Gagal membuka kamera: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return
        val dir = File(filesDir, "proofs").apply { mkdirs() }
        val file = File(dir, "proof_${LocalDate.now()}_${System.currentTimeMillis()}.jpg")
        val options = ImageCapture.OutputFileOptions.Builder(file).build()

        capture.takePicture(
            options,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    capturedFile = file
                    val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                    binding.ivCapturedPreview.setImageBitmap(bitmap)
                    binding.previewView.visibility = View.GONE
                    binding.ivCapturedPreview.visibility = View.VISIBLE
                    binding.btnCapture.visibility = View.GONE
                    binding.confirmBar.visibility = View.VISIBLE
                }

                override fun onError(exception: ImageCaptureException) {
                    Toast.makeText(this@CameraProofActivity, "Gagal mengambil foto: ${exception.message}", Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    private fun resetPreview() {
        capturedFile?.delete()
        capturedFile = null
        binding.previewView.visibility = View.VISIBLE
        binding.ivCapturedPreview.visibility = View.GONE
        binding.btnCapture.visibility = View.VISIBLE
        binding.confirmBar.visibility = View.GONE
    }

    private fun showAmountDialog() {
        val file = capturedFile ?: return
        val app = application as NabungLockApp
        val requestedTargetId = intent.getLongExtra(EXTRA_TARGET_ID, -1L)

        lifecycleScope.launch {
            val activeTargets = app.repository.getActiveTargets()
            if (activeTargets.isEmpty()) {
                Toast.makeText(this@CameraProofActivity, "Buat target tabungan terlebih dahulu.", Toast.LENGTH_LONG).show()
                return@launch
            }
            val holidays = app.repository.getHolidayMap()
            val today = LocalDate.now()

            val container = LinearLayout(this@CameraProofActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(48, 20, 48, 0)
            }
            val spinner = Spinner(this@CameraProofActivity).apply {
                adapter = ArrayAdapter(
                    this@CameraProofActivity,
                    android.R.layout.simple_spinner_dropdown_item,
                    activeTargets.map { t ->
                        val mode = if (t.type == "MANDATORY") "Wajib" else "Fleksibel"
                        "${t.name} ($mode)"
                    }
                )
            }
            val preselectedIdx = activeTargets.indexOfFirst { it.id == requestedTargetId }.takeIf { it >= 0 } ?: 0
            spinner.setSelection(preselectedIdx)

            val tvRuleInfo = TextView(this@CameraProofActivity).apply {
                textSize = 13f
                setPadding(0, 12, 0, 8)
            }
            val input = EditText(this@CameraProofActivity).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
            }

            fun applyTargetRule(t: TargetEntity) {
                val isMandatoryNow = SavingsRulesEngine.isTargetMandatoryOnDate(t.type, today, holidays)
                if (isMandatoryNow) {
                    tvRuleInfo.text = "Target WAJIB: nominal HARUS tepat ${Formatters.rupiah(t.dailyQuota)} (tidak boleh lebih atau kurang)."
                    input.setText(t.dailyQuota.toString())
                    input.isEnabled = false
                } else {
                    tvRuleInfo.text = if (t.type == "FLEXIBLE") {
                        "Target FLEKSIBEL: nominal bebas (boleh kurang, lebih, atau sesuai jatah)."
                    } else {
                        "Hari bebas / libur: nominal bebas (> Rp0)."
                    }
                    input.isEnabled = true
                    if (input.text.isNullOrBlank()) {
                        input.setText(t.dailyQuota.toString())
                    }
                }
            }

            applyTargetRule(activeTargets[preselectedIdx])
            spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    applyTargetRule(activeTargets[position])
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }

            container.addView(spinner)
            container.addView(tvRuleInfo)
            container.addView(input)

            AlertDialog.Builder(this@CameraProofActivity)
                .setTitle("Konfirmasi Nominal Setoran")
                .setView(container)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Konfirmasi & Simpan") { _, _ ->
                    val selectedTarget = activeTargets[spinner.selectedItemPosition]
                    val isMandatoryNow = SavingsRulesEngine.isTargetMandatoryOnDate(selectedTarget.type, today, holidays)
                    val amount = if (isMandatoryNow) {
                        selectedTarget.dailyQuota
                    } else {
                        Formatters.parseRupiahInput(input.text?.toString())
                    }
                    lifecycleScope.launch {
                        val result = app.repository.recordDeposit(
                            target = selectedTarget,
                            amount = amount,
                            photoPath = file.absolutePath,
                            note = if (isMandatoryNow) "Setoran harian wajib (foto bukti)" else "Setoran fleksibel (foto bukti)"
                        )
                        result.onSuccess {
                            Toast.makeText(this@CameraProofActivity, "Setoran dan foto bukti berhasil disimpan!", Toast.LENGTH_LONG).show()
                            finish()
                        }.onFailure { err ->
                            Toast.makeText(this@CameraProofActivity, err.message ?: "Gagal menyimpan setoran.", Toast.LENGTH_LONG).show()
                        }
                    }
                }
                .show()
        }
    }

    companion object {
        const val EXTRA_TARGET_ID = "extra_target_id"
    }
}
