package id.nabunglock.app.ui.splash

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import id.nabunglock.app.NabungLockApp
import id.nabunglock.app.databinding.ActivitySplashBinding
import id.nabunglock.app.ui.main.MainActivity
import id.nabunglock.app.ui.onboarding.OnboardingActivity
import id.nabunglock.app.ui.pin.PinActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SplashActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySplashBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val app = application as NabungLockApp
        lifecycleScope.launch {
            delay(900)
            val onboardingDone = app.preferences.onboardingDone.first()
            val pinEnabled = app.preferences.isPinEnabledOnce()
            val next = when {
                !onboardingDone -> Intent(this@SplashActivity, OnboardingActivity::class.java)
                pinEnabled -> Intent(this@SplashActivity, PinActivity::class.java).apply {
                    putExtra(PinActivity.EXTRA_MODE, PinActivity.MODE_VERIFY_LAUNCH)
                }
                else -> Intent(this@SplashActivity, MainActivity::class.java)
            }
            startActivity(next)
            finish()
        }
    }
}
