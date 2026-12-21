package id.nabunglock.app.ui.history

import android.graphics.BitmapFactory
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import id.nabunglock.app.NabungLockApp
import id.nabunglock.app.R
import id.nabunglock.app.data.db.DepositEntity
import id.nabunglock.app.databinding.FragmentHistoryBinding
import id.nabunglock.app.databinding.ItemDepositBinding
import id.nabunglock.app.util.Formatters
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File

class HistoryFragment : Fragment() {
    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: DepositAdapter
    private var allItems: List<DepositEntity> = emptyList()
    private var targetNames: Map<Long, String> = emptyMap()
    private var currentFilter: String = FILTER_ALL

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val app = requireActivity().application as NabungLockApp
        adapter = DepositAdapter(
            onClick = { deposit -> showProofDialog(app, deposit) },
            targetNameProvider = { targetId -> targetNames[targetId] ?: "Target #$targetId" }
        )
        binding.rvHistory.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHistory.adapter = adapter

        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            currentFilter = when {
                checkedIds.contains(R.id.chipFilterIn) -> FILTER_IN
                checkedIds.contains(R.id.chipFilterOut) -> FILTER_OUT
                else -> FILTER_ALL
            }
            applyFilter()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            app.repository.observeAllTargets().collectLatest { targets ->
                targetNames = targets.associate { it.id to it.name }
                applyFilter()
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            app.repository.observeDeposits().collectLatest { list ->
                allItems = list
                applyFilter()
            }
        }
    }

    private fun applyFilter() {
        val filtered = when (currentFilter) {
            FILTER_IN -> allItems.filter { it.transactionType != DepositEntity.TYPE_WITHDRAWAL }
            FILTER_OUT -> allItems.filter { it.transactionType == DepositEntity.TYPE_WITHDRAWAL }
            else -> allItems
        }
        adapter.submit(filtered)
        val totalIn = allItems.filter { it.transactionType != DepositEntity.TYPE_WITHDRAWAL }.sumOf { it.amount }
        val totalOut = allItems.filter { it.transactionType == DepositEntity.TYPE_WITHDRAWAL }.sumOf { it.amount }
        binding.tvHistorySummary.text =
            "${filtered.size} transaksi • Masuk: ${Formatters.rupiah(totalIn)} • Keluar: ${Formatters.rupiah(totalOut)}"
    }

    private fun showProofDialog(app: NabungLockApp, d: DepositEntity) {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 16, 32, 0)
        }
        val f = File(d.photoPath)
        if (d.photoPath.isNotBlank() && f.exists()) {
            val img = ImageView(requireContext()).apply {
                setImageBitmap(BitmapFactory.decodeFile(f.absolutePath))
                adjustViewBounds = true
                maxHeight = 700
            }
            container.addView(img)
        }
        val isOut = d.transactionType == DepositEntity.TYPE_WITHDRAWAL
        val tName = targetNames[d.targetId] ?: "Target #${d.targetId}"
        val msg = "Target: $tName\n" +
            "Tipe: ${if (isOut) "Pengeluaran (Pengurangan)" else "Pemasukan (Setoran)"}\n" +
            "Tanggal: ${Formatters.shortDate(d.dateKey)}\n" +
            "Nominal: ${if (isOut) "−" else "+"}${Formatters.rupiah(d.amount)}\n" +
            "Jenis: ${if (d.isMandatoryDay) "Hari Wajib" else "Fleksibel / Manual"}" +
            (if (d.note.isNotBlank()) "\nAlasan/Catatan: ${d.note}" else "") +
            (if (d.isCorrected) "\nDikoreksi: ${d.correctionReason}" else "")

        AlertDialog.Builder(requireContext())
            .setTitle(if (isOut) "Detail Pengeluaran" else "Detail Pemasukan & Bukti")
            .setMessage(msg)
            .setView(container)
            .setNegativeButton("Tutup", null)
            .setPositiveButton("Prosedur Koreksi") { _, _ -> showCorrectionDialog(app, d) }
            .show()
    }

    private fun showCorrectionDialog(app: NabungLockApp, d: DepositEntity) {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 16, 48, 0)
        }
        val etAmount = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(d.amount.toString())
            hint = "Nominal koreksi"
        }
        val etReason = EditText(requireContext()).apply {
            hint = "Alasan koreksi (wajib diisi)"
        }
        layout.addView(etAmount)
        layout.addView(etReason)

        AlertDialog.Builder(requireContext())
            .setTitle("Koreksi Nominal Transaksi")
            .setMessage("Riwayat koreksi akan dicatat secara transparan.")
            .setView(layout)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan Koreksi") { _, _ ->
                val newAmount = Formatters.parseRupiahInput(etAmount.text.toString())
                val reason = etReason.text.toString().trim()
                if (newAmount <= 0 || reason.length < 5) {
                    Toast.makeText(requireContext(), "Nominal harus > 0 dan alasan minimal 5 karakter.", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                lifecycleScope.launch {
                    app.repository.correctDepositNoteOrAmount(d, newAmount, reason)
                    Toast.makeText(requireContext(), "Koreksi berhasil dicatat.", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class DepositAdapter(
        private val onClick: (DepositEntity) -> Unit,
        private val targetNameProvider: (Long) -> String
    ) : RecyclerView.Adapter<DepositAdapter.Holder>() {

        private var items: List<DepositEntity> = emptyList()

        fun submit(newItems: List<DepositEntity>) {
            items = newItems
            notifyDataSetChanged()
        }

        class Holder(val b: ItemDepositBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            return Holder(ItemDepositBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val d = items[position]
            val isOut = d.transactionType == DepositEntity.TYPE_WITHDRAWAL
            val ctx = holder.b.root.context
            val amountPrefix = if (isOut) "− " else "+ "
            holder.b.tvDepositAmount.text = amountPrefix + Formatters.rupiah(d.amount)
            holder.b.tvDepositAmount.setTextColor(
                ContextCompat.getColor(ctx, if (isOut) R.color.status_danger else R.color.green_primary)
            )

            holder.b.tvDepositDate.text = "${targetNameProvider(d.targetId)} • ${Formatters.shortDate(d.dateKey)}"
            holder.b.tvDepositStatus.text = when {
                isOut -> "Pengeluaran" + if (d.isCorrected) " (Dikoreksi)" else ""
                d.isMandatoryDay -> "Pemasukan • Hari Wajib" + if (d.isCorrected) " (Dikoreksi)" else ""
                else -> "Pemasukan • Fleksibel/Manual" + if (d.isCorrected) " (Dikoreksi)" else ""
            }
            holder.b.tvDepositStatus.setTextColor(
                ContextCompat.getColor(ctx, if (isOut) R.color.status_danger else R.color.green_primary)
            )

            if (d.note.isNotBlank()) {
                holder.b.tvDepositReason.visibility = View.VISIBLE
                holder.b.tvDepositReason.text = "Alasan: ${d.note}"
            } else {
                holder.b.tvDepositReason.visibility = View.GONE
            }

            val f = File(d.photoPath)
            if (d.photoPath.isNotBlank() && f.exists()) {
                holder.b.ivProofThumb.setImageBitmap(BitmapFactory.decodeFile(f.absolutePath))
            } else {
                holder.b.ivProofThumb.setImageResource(if (isOut) R.drawable.ic_history else R.drawable.ic_camera)
            }
            holder.b.root.setOnClickListener { onClick(d) }
        }

        override fun getItemCount(): Int = items.size
    }

    companion object {
        private const val FILTER_ALL = "ALL"
        private const val FILTER_IN = "IN"
        private const val FILTER_OUT = "OUT"
    }
}
