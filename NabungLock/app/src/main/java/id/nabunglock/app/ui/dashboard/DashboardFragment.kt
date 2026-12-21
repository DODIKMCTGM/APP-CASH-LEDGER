package id.nabunglock.app.ui.dashboard

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import id.nabunglock.app.NabungLockApp
import id.nabunglock.app.R
import id.nabunglock.app.databinding.FragmentDashboardBinding
import id.nabunglock.app.domain.SavingsRulesEngine
import id.nabunglock.app.ui.applock.AppLockSettingsActivity
import id.nabunglock.app.ui.camera.CameraProofActivity
import id.nabunglock.app.ui.main.MainActivity
import id.nabunglock.app.ui.target.CreateTargetActivity
import id.nabunglock.app.ui.target.TargetDetailActivity
import id.nabunglock.app.util.Formatters
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.LocalDate

class DashboardFragment : Fragment() {
    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val app = requireActivity().application as NabungLockApp

        binding.btnPhotoProof.setOnClickListener {
            startActivity(Intent(requireContext(), CameraProofActivity::class.java))
        }
        binding.btnCreateOrDetailTarget.setOnClickListener {
            lifecycleScope.launch {
                val active = app.repository.getActiveTarget()
                val intent = if (active == null) {
                    Intent(requireContext(), CreateTargetActivity::class.java)
                } else {
                    Intent(requireContext(), TargetDetailActivity::class.java).apply {
                        putExtra(TargetDetailActivity.EXTRA_TARGET_ID, active.id)
                    }
                }
                startActivity(intent)
            }
        }
        binding.btnAppLockShortcut.setOnClickListener {
            startActivity(Intent(requireContext(), AppLockSettingsActivity::class.java))
        }
        binding.btnGoHistory.setOnClickListener { (activity as? MainActivity)?.navigateToTab(R.id.nav_history) }
        binding.btnGoCalendar.setOnClickListener { (activity as? MainActivity)?.navigateToTab(R.id.nav_calendar) }
        binding.btnGoSettings.setOnClickListener { (activity as? MainActivity)?.navigateToTab(R.id.nav_settings) }

        observeData(app)
    }

    override fun onResume() {
        super.onResume()
        val app = requireActivity().application as NabungLockApp
        lifecycleScope.launch {
            app.repository.syncObligationsUpToToday()
            refreshTodayStatus(app)
        }
    }

    private fun observeData(app: NabungLockApp) {
        viewLifecycleOwner.lifecycleScope.launch {
            app.repository.observeTotalSaved().collectLatest { total ->
                binding.tvTotalSaved.text = Formatters.rupiah(total)
                updateProgress(app, total)
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            app.repository.observeActiveTarget().collectLatest { target ->
                if (target == null) {
                    binding.tvTargetLabel.text = "Belum ada target aktif"
                    binding.tvTargetAmount.text = "Target Rp0"
                    binding.tvTodayQuota.text = "Jatah hari ini: Rp0"
                    binding.btnCreateOrDetailTarget.text = "Buat Target"
                } else {
                    val modeText = if (target.type == "MANDATORY") "Wajib" else "Fleksibel"
                    binding.tvTargetLabel.text = "${target.name} ($modeText)"
                    binding.tvTargetAmount.text = "Target ${Formatters.rupiah(target.targetAmount)}"
                    binding.tvTodayQuota.text = "Jatah hari ini: ${Formatters.rupiah(target.dailyQuota)}"
                    binding.btnCreateOrDetailTarget.text = "Detail Target"
                }
                refreshTodayStatus(app)
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            app.repository.observeFulfilledCount().collectLatest { count ->
                binding.tvSuccessDays.text = count.toString()
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            app.repository.observeMissedCount().collectLatest { count ->
                binding.tvMissedDays.text = count.toString()
            }
        }
    }

    private suspend fun updateProgress(app: NabungLockApp, total: Long) {
        val target = app.repository.getActiveTarget()
        val pct = if (target != null && target.targetAmount > 0) {
            ((total * 100) / target.targetAmount).coerceIn(0, 100).toInt()
        } else 0
        binding.progressTarget.progress = pct
        binding.tvProgressPercent.text = "$pct% tercapai"
    }

    private suspend fun refreshTodayStatus(app: NabungLockApp) {
        val target = app.repository.getActiveTarget()
        val holidays = app.repository.getHolidayMap()
        val today = LocalDate.now()
        val isFree = SavingsRulesEngine.isFreeDay(today, holidays)
        val mandatoryDone = app.repository.getMandatoryDepositToday() != null

        when {
            target == null -> {
                binding.tvTodayBadge.text = "Belum Mulai"
                binding.tvTodayBadge.setBackgroundResource(R.drawable.bg_badge_blue)
                binding.tvDepositStatus.text = "Buat target tabungan terlebih dahulu."
            }
            isFree -> {
                val holidayTitle = holidays[today.toString()]?.title ?: "Hari Minggu"
                binding.tvTodayBadge.text = "Hari Bebas"
                binding.tvTodayBadge.setBackgroundResource(R.drawable.bg_badge_blue)
                binding.tvDepositStatus.text = "$holidayTitle — bebas menabung atau tidak, tanpa tunggakan."
            }
            mandatoryDone -> {
                binding.tvTodayBadge.text = "Setoran Tercatat"
                binding.tvTodayBadge.setBackgroundResource(R.drawable.bg_badge_green)
                binding.tvDepositStatus.text = "Kewajiban hari ini terpenuhi. Aplikasi pilihan bebas diakses."
            }
            else -> {
                binding.tvTodayBadge.text = "Hari Wajib"
                binding.tvTodayBadge.setBackgroundResource(R.drawable.bg_badge_amber)
                binding.tvDepositStatus.text = "Setoran ${Formatters.rupiah(target.dailyQuota)} belum tercatat hari ini."
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
