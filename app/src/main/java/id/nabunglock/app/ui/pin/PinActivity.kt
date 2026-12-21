package id.nabunglock.app.ui.pin

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import id.nabunglock.app.NabungLockApp
import id.nabunglock.app.R
import id.nabunglock.app.databinding.ActivityPinBinding
import id.nabunglock.app.security.PinSecurity
import id.nabunglock.app.ui.main.MainActivity
import kotlinx.coroutines.launch

class PinActivity : AppCompatActivity() {
    private lateinit var binding: ActivityPinBinding
    private val buffer = StringBuilder()
    private var mode = MODE_VERIFY_LAUNCH
    private var firstSetupPin = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPinBinding.inflate(layoutInflater)
        setContentView(binding.root)

        mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_VERIFY_LAUNCH
        updateHeader()
        setupKeypad()
    }

    private fun updateHeader() {
        when (mode) {
            MODE_SETUP -> {
                binding.tvPinTitle.text = if (firstSetupPin.isEmpty()) "Buat PIN 6 Digit" else "Ulangi PIN Baru"
                binding.tvPinSubtitle.text = if (firstSetupPin.isEmpty()) {
                    "PIN disimpan dengan hash PBKDF2 + salt, bukan teks biasa."
                } else {
                    "Masukkan ulang PIN yang sama untuk konfirmasi."
                }
            }
            MODE_VERIFY_ACTION -> {
                binding.tvPinTitle.text = "Verifikasi PIN"
                binding.tvPinSubtitle.text = "Masukkan PIN untuk melanjutkan prosedur khusus."
            }
            else -> {
                binding.tvPinTitle.text = "Buka Nabung Lock"
                binding.tvPinSubtitle.text = "Masukkan 6 digit PIN keamanan Anda."
            }
        }
    }

    private fun setupKeypad() {
        val digitButtons = listOf(
            binding.btn0 to "0", binding.btn1 to "1", binding.btn2 to "2",
            binding.btn3 to "3", binding.btn4 to "4", binding.btn5 to "5",
            binding.btn6 to "6", binding.btn7 to "7", binding.btn8 to "8",
            binding.btn9 to "9"
        )
        digitButtons.forEach { (btn, digit) ->
            btn.setOnClickListener {
                if (buffer.length < 6) {
                    buffer.append(digit)
                    binding.tvPinError.text = ""
                    updateDots()
                    if (buffer.length == 6) onPinComplete(buffer.toString())
                }
            }
        }
        binding.btnDel.setOnClickListener {
            if (buffer.isNotEmpty()) {
                buffer.deleteCharAt(buffer.length - 1)
                updateDots()
            }
        }
        binding.btnClear.setOnClickListener {
            buffer.clear()
            updateDots()
        }
    }

    private fun updateDots() {
        val dots = listOf(binding.dot1, binding.dot2, binding.dot3, binding.dot4, binding.dot5, binding.dot6)
        dots.forEachIndexed { idx, view ->
            view.setBackgroundResource(
                if (idx < buffer.length) R.drawable.bg_pin_dot_filled else R.drawable.bg_pin_dot_empty
            )
        }
    }

    private fun onPinComplete(pin: String) {
        val app = application as NabungLockApp
        when (mode) {
            MODE_SETUP -> {
                if (firstSetupPin.isEmpty()) {
                    firstSetupPin = pin
                    buffer.clear()
                    updateDots()
                    updateHeader()
                } else if (firstSetupPin == pin) {
                    lifecycleScope.launch {
                        val salt = PinSecurity.generateSalt()
                        val hash = PinSecurity.hashPin(pin, salt)
                        app.preferences.savePin(salt, hash)
                        setResult(Activity.RESULT_OK)
                        finish()
                    }
                } else {
                    binding.tvPinError.text = "PIN tidak cocok. Coba lagi dari awal."
                    firstSetupPin = ""
                    buffer.clear()
                    updateDots()
                    updateHeader()
                }
            }
            MODE_VERIFY_ACTION -> {
                lifecycleScope.launch {
                    val ok = PinSecurity.verifyPin(pin, app.preferences.getPinSaltOnce(), app.preferences.getPinHashOnce())
                    if (ok) {
                        setResult(Activity.RESULT_OK)
                        finish()
                    } else {
                        binding.tvPinError.text = "PIN salah. Coba lagi."
                        buffer.clear()
                        updateDots()
                    }
                }
            }
            else -> {
                lifecycleScope.launch {
                    val ok = PinSecurity.verifyPin(pin, app.preferences.getPinSaltOnce(), app.preferences.getPinHashOnce())
                    if (ok) {
                        startActivity(Intent(this@PinActivity, MainActivity::class.java))
                        finish()
                    } else {
                        binding.tvPinError.text = "PIN salah. Coba lagi."
                        buffer.clear()
                        updateDots()
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_MODE = "extra_mode"
        const val MODE_SETUP = "setup"
        const val MODE_VERIFY_LAUNCH = "verify_launch"
        const val MODE_VERIFY_ACTION = "verify_action"
    }
}
