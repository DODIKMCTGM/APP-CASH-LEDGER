package id.nabunglock.app.ui.dashboard

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import id.nabunglock.app.NabungLockApp
import id.nabunglock.app.R
import id.nabunglock.app.data.db.TargetEntity
import id.nabunglock.app.databinding.FragmentDashboardBinding
import id.nabunglock.app.databinding.ItemTargetBinding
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
    private lateinit var targetAdapter: TargetAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val app = requireActivity().application as NabungLockApp

        binding.cardTikTokDashboard.setOnClickListener {
            openTikTok()
        }

        targetAdapter = TargetAdapter(
            onTargetClick = { target ->
                startActivity(Intent(requireContext(), TargetDetailActivity::class.java).apply {
                    putExtra(TargetDetailActivity.EXTRA_TARGET_ID, target.id)
                })
            },
            onQuickDeposit = { target ->
                startActivity(Intent(requireContext(), CameraProofActivity::class.java).apply {
                    putExtra(CameraProofActivity.EXTRA_TARGET_ID, target.id)
                })
            }
        )
        binding.rvActiveTargets.layoutManager = LinearLayoutManager(requireContext())
        binding.rvActiveTargets.adapter = targetAdapter

        binding.btnPhotoProof.setOnClickListener {
            startActivity(Intent(requireContext(), CameraProofActivity::class.java))
        }
        binding.btnAddNewTarget.setOnClickListener {
            startActivity(Intent(requireContext(), CreateTargetActivity::class.java))
        }
        binding.btnCreateOrDetailTarget.setOnClickListener {
            startActivity(Intent(requireContext(), CreateTargetActivity::class.java))
        }
        binding.btnManualAdd.setOnClickListener {
            showManualAdjustmentDialog(app, isWithdrawal = false)
        }
        binding.btnManualWithdraw.setOnClickListener {
            showManualAdjustmentDialog(app, isWithdrawal = true)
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
            refreshDashboardTargetsAndStatus(app)
        }
    }

    private fun openTikTok() {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(NabungLockApp.TIKTOK_URL))
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(requireContext(), "Tidak ada aplikasi untuk membuka tautan TikTok.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun observeData(app: NabungLockApp) {
        viewLifecycleOwner.lifecycleScope.launch {
            app.repository.observeTotalSaved().collectLatest { total ->
                binding.tvTotalSaved.text = Formatters.rupiah(total)
                updateHeroProgress(app, total)
                refreshDashboardTargetsAndStatus(app)
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            app.repository.observeActiveTargets().collectLatest { _ ->
                refreshDashboardTargetsAndStatus(app)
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

    private suspend fun updateHeroProgress(app: NabungLockApp, total: Long) {
        val activeTargets = app.repository.getActiveTargets()
        val combinedGoal = activeTargets.sumOf { it.targetAmount }
        val pct = if (combinedGoal > 0) {
            ((total * 100) / combinedGoal).coerceIn(0, 100).toInt()
        } else 0
        binding.progressTarget.progress = pct
        binding.tvProgressPercent.text = "$pct% tercapai"
        binding.tvTargetAmount.text = "Target ${Formatters.rupiah(combinedGoal)}"
        binding.tvTargetLabel.text = when (activeTargets.size) {
            0 -> "Belum ada target aktif"
            1 -> {
                val t = activeTargets.first()
                val mode = if (t.type == "MANDATORY") "Wajib" else "Fleksibel"
                "${t.name} ($mode)"
            }
            else -> "${activeTargets.size} target aktif berjalan"
        }
    }

    private suspend fun refreshDashboardTargetsAndStatus(app: NabungLockApp) {
        val activeTargets = app.repository.getActiveTargets()
        val totalSaved = app.repository.getTotalSavedOnce()
        updateHeroProgress(app, totalSaved)

        val holidays = app.repository.getHolidayMap()
        val today = LocalDate.now()
        val isFreeDay = SavingsRulesEngine.isFreeDay(today, holidays)

        val rows = activeTargets.map { t ->
            val saved = app.repository.getTotalSavedForTarget(t.id)
            val mandatoryDone = if (t.type == "MANDATORY") {
                app.repository.getMandatoryDepositTodayForTarget(t.id) != null
            } else {
                false
            }
            TargetUiRow(
                target = t,
                savedAmount = saved,
                isFreeDay = isFreeDay,
                isMandatoryDoneToday = mandatoryDone
            )
        }

        targetAdapter.submit(rows)
        binding.tvEmptyTargets.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE

        val pendingMandatory = rows.firstOrNull {
            it.target.type == "MANDATORY" && !it.isFreeDay && !it.isMandatoryDoneToday
        }
        val mandatoryRows = rows.filter { it.target.type == "MANDATORY" }
        val totalMandatoryQuotaToday = mandatoryRows.sumOf { it.target.dailyQuota }
        // Sembunyikan pintasan App Lock jika hanya memakai mode Fleksibel (tidak ada Target Wajib)
        binding.btnAppLockShortcut.visibility = if (mandatoryRows.isEmpty()) View.GONE else View.VISIBLE

        when {
            rows.isEmpty() -> {
                binding.tvTodayBadge.text = "Belum Mulai"
                binding.tvTodayBadge.setBackgroundResource(R.drawable.bg_badge_blue)
                binding.tvTodayQuota.text = "Jatah hari ini: Rp0"
                binding.tvDepositStatus.text = "Buat minimal 1 target tabungan untuk mulai."
            }
            mandatoryRows.isEmpty() -> {
                binding.tvTodayBadge.text = "Mode Fleksibel"
                binding.tvTodayBadge.setBackgroundResource(R.drawable.bg_badge_blue)
                binding.tvTodayQuota.text = "Nominal bebas"
                binding.tvDepositStatus.text = "Semua target aktif bersifat Fleksibel — nabung kapan saja tanpa kunci aplikasi."
            }
            isFreeDay -> {
                val holidayTitle = holidays[today.toString()]?.title ?: "Hari Minggu"
                binding.tvTodayBadge.text = "Hari Bebas"
                binding.tvTodayBadge.setBackgroundResource(R.drawable.bg_badge_blue)
                binding.tvTodayQuota.text = "Hari libur / bebas"
                binding.tvDepositStatus.text = "$holidayTitle — bebas menabung atau tidak, tanpa tunggakan dan tanpa kunci aplikasi."
            }
            pendingMandatory != null -> {
                binding.tvTodayBadge.text = "Hari Wajib"
                binding.tvTodayBadge.setBackgroundResource(R.drawable.bg_badge_amber)
                binding.tvTodayQuota.text = "Jatah wajib hari ini: ${Formatters.rupiah(totalMandatoryQuotaToday)}"
                binding.tvDepositStatus.text = "Mohon anda menabung dulu ${Formatters.rupiah(pendingMandatory.savedAmount)} sampai ${Formatters.rupiah(pendingMandatory.target.targetAmount)} (${pendingMandatory.target.name}). Mulai jam 06:00 aplikasi pilihan dikunci bila belum foto bukti."
            }
            else -> {
                binding.tvTodayBadge.text = "Setoran Tercatat"
                binding.tvTodayBadge.setBackgroundResource(R.drawable.bg_badge_green)
                binding.tvTodayQuota.text = "Jatah wajib hari ini: ${Formatters.rupiah(totalMandatoryQuotaToday)}"
                binding.tvDepositStatus.text = "Semua Target Wajib hari ini terpenuhi. Aplikasi pilihan bebas diakses."
            }
        }
    }

    private fun showManualAdjustmentDialog(app: NabungLockApp, isWithdrawal: Boolean) {
        lifecycleScope.launch {
            val activeTargets = app.repository.getActiveTargets()
            if (activeTargets.isEmpty()) {
                Toast.makeText(requireContext(), "Buat target tabungan terlebih dahulu.", Toast.LENGTH_SHORT).show()
                return@launch
            }

            val container = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(48, 20, 48, 0)
            }

            val labelTarget = TextView(requireContext()).apply {
                text = "Pilih Target:"
                textSize = 13f
            }
            val spinner = Spinner(requireContext()).apply {
                adapter = ArrayAdapter(
                    requireContext(),
                    android.R.layout.simple_spinner_dropdown_item,
                    activeTargets.map { t ->
                        val mode = if (t.type == "MANDATORY") "Wajib" else "Fleksibel"
                        "${t.name} ($mode)"
                    }
                )
            }
            val etAmount = EditText(requireContext()).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                hint = if (isWithdrawal) "Nominal pengurangan (mis. 10000)" else "Nominal penambahan (mis. 10000)"
            }
            val etReason = EditText(requireContext()).apply {
                hint = if (isWithdrawal) "Alasan diambil (WAJIB diisi)" else "Alasan/sumber pemasukan (WAJIB diisi)"
            }

            container.addView(labelTarget)
            container.addView(spinner)
            container.addView(etAmount)
            container.addView(etReason)

            AlertDialog.Builder(requireContext())
                .setTitle(if (isWithdrawal) "Kurangi Total Tabungan" else "Tambah Total Tabungan")
                .setMessage(
                    if (isWithdrawal) "Pengurangan akan tercatat sebagai Pengeluaran di Riwayat beserta alasannya."
                    else "Penambahan akan tercatat sebagai Pemasukan di Riwayat beserta alasannya."
                )
                .setView(container)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Simpan") { _, _ ->
                    val selectedTarget = activeTargets[spinner.selectedItemPosition]
                    val amount = Formatters.parseRupiahInput(etAmount.text?.toString())
                    val reason = etReason.text?.toString()?.trim().orEmpty()
                    lifecycleScope.launch {
                        val res = app.repository.recordManualAdjustment(
                            target = selectedTarget,
                            amount = amount,
                            isWithdrawal = isWithdrawal,
                            reason = reason
                        )
                        res.onSuccess {
                            val label = if (isWithdrawal) "Pengeluaran berhasil dicatat ke riwayat." else "Pemasukan berhasil dicatat ke riwayat."
                            Toast.makeText(requireContext(), label, Toast.LENGTH_SHORT).show()
                        }.onFailure { err ->
                            Toast.makeText(requireContext(), err.message ?: "Gagal menyimpan transaksi.", Toast.LENGTH_LONG).show()
                        }
                    }
                }
                .show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private data class TargetUiRow(
        val target: TargetEntity,
        val savedAmount: Long,
        val isFreeDay: Boolean,
        val isMandatoryDoneToday: Boolean
    )

    private class TargetAdapter(
        private val onTargetClick: (TargetEntity) -> Unit,
        private val onQuickDeposit: (TargetEntity) -> Unit
    ) : RecyclerView.Adapter<TargetAdapter.Holder>() {

        private var items: List<TargetUiRow> = emptyList()

        fun submit(newItems: List<TargetUiRow>) {
            items = newItems
            notifyDataSetChanged()
        }

        class Holder(val b: ItemTargetBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            return Holder(ItemTargetBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val row = items[position]
            val t = row.target
            val pct = if (t.targetAmount > 0) ((row.savedAmount * 100) / t.targetAmount).coerceIn(0, 100).toInt() else 0

            holder.b.tvItemTargetName.text = t.name
            holder.b.progressItemTarget.progress = pct
            holder.b.tvItemTargetProgress.text = "${Formatters.rupiah(row.savedAmount)} / ${Formatters.rupiah(t.targetAmount)} ($pct%)"
            holder.b.tvItemTargetQuota.text = "Jatah ${Formatters.rupiah(t.dailyQuota)}/hari"

            if (t.type == "MANDATORY") {
                holder.b.tvItemTargetBadge.text = "WAJIB"
                holder.b.tvItemTargetBadge.setBackgroundResource(R.drawable.bg_badge_amber)
                holder.b.tvItemTargetStatus.text = when {
                    row.isFreeDay -> "Hari bebas — tanpa tunggakan"
                    row.isMandatoryDoneToday -> "Setoran wajib hari ini sudah tercatat"
                    else -> "Belum setor wajib hari ini (wajib tepat jatah)"
                }
            } else {
                holder.b.tvItemTargetBadge.text = "FLEKSIBEL"
                holder.b.tvItemTargetBadge.setBackgroundResource(R.drawable.bg_badge_blue)
                holder.b.tvItemTargetStatus.text = "Bebas nabung kapan saja & nominal bebas"
            }

            holder.b.root.setOnClickListener { onTargetClick(t) }
            holder.b.btnItemQuickDeposit.setOnClickListener { onQuickDeposit(t) }
        }

        override fun getItemCount(): Int = items.size
    }
}
