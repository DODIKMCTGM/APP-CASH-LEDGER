package id.nabunglock.app.ui.onboarding

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import id.nabunglock.app.NabungLockApp
import id.nabunglock.app.R
import id.nabunglock.app.databinding.ActivityOnboardingBinding
import id.nabunglock.app.databinding.ItemOnboardingPageBinding
import id.nabunglock.app.ui.main.MainActivity
import kotlinx.coroutines.launch

data class OnboardingPage(val iconRes: Int, val title: String, val desc: String)

class OnboardingActivity : AppCompatActivity() {
    private lateinit var binding: ActivityOnboardingBinding

    private val pages = listOf(
        OnboardingPage(
            R.drawable.ic_logo,
            "Disiplin Setiap Hari Aktif",
            "Tetapkan target Fleksibel atau Wajib. Senin sampai Sabtu memiliki jatah harian sendiri, sedangkan Minggu dan hari libur sekolah bebas tanpa tunggakan."
        ),
        OnboardingPage(
            R.drawable.ic_camera,
            "Bukti Foto Celengan",
            "Ambil foto langsung dari kamera saat menabung di hari wajib. Foto disimpan aman secara lokal di perangkat bersama riwayat setoran Anda."
        ),
        OnboardingPage(
            R.drawable.ic_lock,
            "Pembatasan Aplikasi Aman",
            "Pilih aplikasi hiburan atau game yang ingin dibatasi sampai setoran tercatat. Tanpa mengunci HP secara paksa dan selalu menjaga akses panggilan darurat serta Pengaturan."
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.viewPager.adapter = OnboardingAdapter(pages)
        binding.viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                binding.tvStepIndicator.text = "${position + 1} / ${pages.size}"
                binding.btnNext.text = if (position == pages.lastIndex) "Mulai Menabung" else "Lanjut"
            }
        })

        binding.btnNext.setOnClickListener {
            val pos = binding.viewPager.currentItem
            if (pos < pages.lastIndex) {
                binding.viewPager.currentItem = pos + 1
            } else {
                completeOnboarding()
            }
        }
        binding.btnSkip.setOnClickListener { completeOnboarding() }
    }

    private fun completeOnboarding() {
        val app = application as NabungLockApp
        lifecycleScope.launch {
            app.preferences.setOnboardingDone(true)
            startActivity(Intent(this@OnboardingActivity, MainActivity::class.java))
            finish()
        }
    }

    private class OnboardingAdapter(private val items: List<OnboardingPage>) :
        RecyclerView.Adapter<OnboardingAdapter.Holder>() {

        class Holder(val b: ItemOnboardingPageBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val b = ItemOnboardingPageBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return Holder(b)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = items[position]
            holder.b.ivIcon.setImageResource(item.iconRes)
            holder.b.tvTitle.text = item.title
            holder.b.tvDesc.text = item.desc
        }

        override fun getItemCount(): Int = items.size
    }
}
