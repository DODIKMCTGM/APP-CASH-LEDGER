package id.nabunglock.app.ui.stats

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import id.nabunglock.app.NabungLockApp
import id.nabunglock.app.databinding.FragmentStatsBinding
import id.nabunglock.app.util.Formatters
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.LocalDate

class StatisticsFragment : Fragment() {
    private var _binding: FragmentStatsBinding? = null
    private val binding get() = _binding!!

    private val exportCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val app = requireActivity().application as NabungLockApp
        lifecycleScope.launch {
            try {
                val csv = app.repository.exportCsvReport()
                requireContext().contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }
                Toast.makeText(requireContext(), "Laporan CSV berhasil diekspor.", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Gagal ekspor CSV: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentStatsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val app = requireActivity().application as NabungLockApp
        var fulfilled = 0
        var missed = 0

        binding.btnExportCsv.setOnClickListener {
            exportCsvLauncher.launch("nabunglock_laporan_${LocalDate.now()}.csv")
        }

        viewLifecycleOwner.lifecycleScope.launch {
            app.repository.observeTotalSaved().collectLatest { total ->
                binding.tvStatsTotal.text = Formatters.rupiah(total)
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            app.repository.observeFulfilledCount().collectLatest { f ->
                fulfilled = f
                binding.tvStatsSummary.text = "Berhasil: $fulfilled hari  |  Belum terpenuhi: $missed hari"
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            app.repository.observeMissedCount().collectLatest { m ->
                missed = m
                binding.tvStatsSummary.text = "Berhasil: $fulfilled hari  |  Belum terpenuhi: $missed hari"
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            app.repository.observeDeposits().collectLatest { list ->
                val asc = list.sortedBy { it.dateKey }
                var sum = 0L
                val cumulative = asc.map {
                    sum += it.amount
                    sum
                }
                binding.chartView.setData(cumulative)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
