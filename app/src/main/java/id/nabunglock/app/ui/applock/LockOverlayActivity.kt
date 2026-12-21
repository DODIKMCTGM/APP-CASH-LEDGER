package id.nabunglock.app.ui.applock

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import id.nabunglock.app.R
import id.nabunglock.app.ui.camera.CameraProofActivity
import java.time.LocalDate
import java.time.ZoneId

class LockOverlayActivity : AppCompatActivity() {

    private var targetPackage: String? = null
    private var dateKey: String = LocalDate.now(ZoneId.systemDefault()).toString()
    private var requirePhotoProof: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lock_overlay)

        targetPackage = intent.getStringExtra(EXTRA_TARGET_PACKAGE)
        dateKey = intent.getStringExtra(EXTRA_DATE_KEY)
            ?: LocalDate.now(ZoneId.systemDefault()).toString()
        requirePhotoProof = intent.getBooleanExtra(EXTRA_REQUIRE_PHOTO_PROOF, true)

        bindViews()
        setupBackProtection()
    }

    override fun onResume() {
        super.onResume()
        if (requirePhotoProof && hasPhotoProofForDate(this, dateKey)) {
            finish()
        }
    }

    private fun bindViews() {
        val tvTitle = findViewById<TextView?>(R.id.tvLockTitle)
        val tvSubtitle = findViewById<TextView?>(R.id.tvLockSubtitle)
        val btnTakePhoto = findViewById<Button?>(R.id.btnTakePhotoProof)
        val btnPinUnlock = findViewById<View?>(R.id.btnUnlockWithPin)
        val btnGoHome = findViewById<Button?>(R.id.btnGoHome)

        val appLabel = targetPackage?.let { getAppLabel(it) } ?: "Aplikasi ini"
        tvTitle?.text = "Bukti Foto Nabung Diperlukan"
        tvSubtitle?.text =
            "$appLabel dikunci untuk tanggal $dateKey. Upload/ambil foto bukti nabung dulu sebelum membuka aplikasi."

        // Selama blokir bukti foto harian aktif, PIN saja tidak boleh membuka app
        btnPinUnlock?.visibility = if (requirePhotoProof) View.GONE else View.VISIBLE

        btnTakePhoto?.setOnClickListener {
            val intent = Intent(this, CameraProofActivity::class.java).apply {
                putExtra(EXTRA_TARGET_PACKAGE, targetPackage)
                putExtra(EXTRA_DATE_KEY, dateKey)
            }
            startActivity(intent)
        }

        btnGoHome?.setOnClickListener {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(homeIntent)
            finish()
        }
    }

    private fun setupBackProtection() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (requirePhotoProof && !hasPhotoProofForDate(this@LockOverlayActivity, dateKey)) {
                    // Kembali ke Home agar tidak tembus ke aplikasi target
                    val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_HOME)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    startActivity(homeIntent)
                    finish()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun getAppLabel(pkgName: String): String {
        return try {
            val appInfo = packageManager.getApplicationInfo(pkgName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            pkgName
        }
    }

    private fun hasPhotoProofForDate(context: Context, key: String): Boolean {
        val prefs = context.getSharedPreferences("nabunglock_proof_cache", Context.MODE_PRIVATE)
        val photoPath = prefs.getString("photo_proof_$key", null)
        return !photoPath.isNullOrBlank()
    }

    companion object {
        const val EXTRA_TARGET_PACKAGE = "extra_target_package"
        const val EXTRA_DATE_KEY = "extra_date_key"
        const val EXTRA_REQUIRE_PHOTO_PROOF = "extra_require_photo_proof"
    }
}
