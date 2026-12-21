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
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import id.nabunglock.app.NabungLockApp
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

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val app = requireActivity().application as NabungLockApp
        adapter = DepositAdapter { deposit -> showProofDialog(app, deposit) }
        binding.rvHistory.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHistory.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            app.repository.observeDeposits().collectLatest { list ->
                adapter.submit(list)
                binding.tvHistorySummary.text = "Total ${list.size} transaksi setoran tersimpan."
            }
        }
    }

    private fun showProofDialog(app: NabungLockApp, d: DepositEntity) {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 16, 32, 0)
        }
        val f = File(d.photoPath)
        if (f.exists()) {
            val img = ImageView(requireContext()).apply {
                setImageBitmap(BitmapFactory.decodeFile(f.absolutePath))
                adjustViewBounds = true
                maxHeight = 700
            }
            container.addView(img)
        }
        val msg = "Tanggal: ${Formatters.shortDate(d.dateKey)}\n" +
            "Nominal: ${Formatters.rupiah(d.amount)}\n" +
            "Jenis: ${if (d.isMandatoryDay) "Hari Wajib" else "Hari Bebas"}" +
            if (d.isCorrected) "\nDikoreksi: ${d.correctionReason}" else ""

        AlertDialog.Builder(requireContext())
            .setTitle("Bukti Setoran")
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
            .setTitle("Koreksi Nominal Setoran")
            .setMessage("Riwayat koreksi akan dicatat secara transparan.")
            .setView(layout)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan Koreksi") { _, _ ->
                val newAmount = etAmount.text.toString().toLongOrNull() ?: 0L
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

    private class DepositAdapter(private val onClick: (DepositEntity) -> Unit) :
        RecyclerView.Adapter<DepositAdapter.Holder>() {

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
            holder.b.tvDepositAmount.text = Formatters.rupiah(d.amount)
            holder.b.tvDepositDate.text = Formatters.shortDate(d.dateKey)
            holder.b.tvDepositStatus.text = (if (d.isMandatoryDay) "Hari Wajib • Terpenuhi" else "Hari Bebas • Sukarela") +
                if (d.isCorrected) " (Dikoreksi)" else ""
            val f = File(d.photoPath)
            if (f.exists()) {
                holder.b.ivProofThumb.setImageBitmap(BitmapFactory.decodeFile(f.absolutePath))
            } else {
                holder.b.ivProofThumb.setImageDrawable(null)
            }
            holder.b.root.setOnClickListener { onClick(d) }
        }

        override fun getItemCount(): Int = items.size
    }
}
