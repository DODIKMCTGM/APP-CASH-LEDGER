package id.nabunglock.app.ui.applock

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import id.nabunglock.app.databinding.ActivityLockOverlayBinding
import id.nabunglock.app.ui.camera.CameraProofActivity

class LockOverlayActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLockOverlayBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLockOverlayBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val pkg = intent.getStringExtra("locked_package").orEmpty()
        if (pkg.isNotBlank()) {
            binding.tvLockMessage.text =
                "Aplikasi ($pkg) sementara dibatasi karena setoran wajib hari ini belum tercatat. Foto bukti setoran untuk membuka akses."
        }

        binding.btnOpenProof.setOnClickListener {
            startActivity(Intent(this, CameraProofActivity::class.java))
            finish()
        }

        binding.btnBackHome.setOnClickListener {
            val home = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(home)
            finish()
        }
    }
}
