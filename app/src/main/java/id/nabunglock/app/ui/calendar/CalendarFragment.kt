package id.nabunglock.app.ui.calendar

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import id.nabunglock.app.NabungLockApp
import id.nabunglock.app.data.db.HolidayEntity
import id.nabunglock.app.databinding.FragmentCalendarBinding
import id.nabunglock.app.databinding.ItemHolidayBinding
import id.nabunglock.app.domain.IndonesianHolidayProvider
import id.nabunglock.app.domain.SavingsRulesEngine
import id.nabunglock.app.util.Formatters
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.LocalDate

class CalendarFragment : Fragment() {
    private var _binding: FragmentCalendarBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: HolidayAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCalendarBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val app = requireActivity().application as NabungLockApp

        adapter = HolidayAdapter { holiday ->
            lifecycleScope.launch {
                app.repository.removeHoliday(holiday.dateKey)
                Toast.makeText(requireContext(), "Libur dihapus: ${holiday.title}", Toast.LENGTH_SHORT).show()
            }
        }
        binding.rvHolidays.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHolidays.adapter = adapter

        binding.btnSetRegion.setOnClickListener { showRegionDialog(app) }
        binding.btnAddHoliday.setOnClickListener { showAddHolidayDialog(app) }

        viewLifecycleOwner.lifecycleScope.launch {
            app.preferences.selectedProvince.collectLatest {
                binding.tvRegionInfo.text = "Wilayah: ${app.preferences.getRegionLabelOnce()}"
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            app.repository.observeHolidays().collectLatest { list ->
                adapter.submit(list)
                val map = list.associateBy { it.dateKey }
                val today = LocalDate.now()
                val free = SavingsRulesEngine.isFreeDay(today, map)
                binding.tvTodayCalendarStatus.text = if (free) {
                    "Hari ini (${Formatters.fullDate(today)}) adalah HARI BEBAS (Minggu/Libur)."
                } else {
                    "Hari ini (${Formatters.fullDate(today)}) adalah HARI WAJIB menabung."
                }
            }
        }
    }

    private fun showRegionDialog(app: NabungLockApp) {
        val provinces = IndonesianHolidayProvider.provinces.toTypedArray()
        AlertDialog.Builder(requireContext())
            .setTitle("Pilih Provinsi")
            .setItems(provinces) { _, which ->
                val prov = provinces[which]
                val regencyInput = EditText(requireContext()).apply { hint = "Masukkan Kabupaten/Kota" }
                AlertDialog.Builder(requireContext())
                    .setTitle("Kabupaten/Kota di $prov")
                    .setView(regencyInput)
                    .setNegativeButton("Batal", null)
                    .setPositiveButton("Simpan") { _, _ ->
                        val reg = regencyInput.text.toString().trim().ifEmpty { "Umum" }
                        lifecycleScope.launch {
                            app.preferences.setRegion(prov, reg)
                            binding.tvRegionInfo.text = "Wilayah: $prov - $reg"
                        }
                    }
                    .show()
            }
            .show()
    }

    private fun showAddHolidayDialog(app: NabungLockApp) {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 16, 48, 0)
        }
        val etDate = EditText(requireContext()).apply {
            hint = "Tanggal (YYYY-MM-DD, contoh: ${LocalDate.now()})"
            setText(LocalDate.now().toString())
        }
        val etTitle = EditText(requireContext()).apply {
            hint = "Nama libur sekolah / daerah"
        }
        container.addView(etDate)
        container.addView(etTitle)

        AlertDialog.Builder(requireContext())
            .setTitle("Tambah Tanggal Libur Manual")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val dateText = etDate.text.toString().trim()
                val title = etTitle.text.toString().trim()
                val valid = try { LocalDate.parse(dateText); true } catch (_: Exception) { false }
                if (!valid || title.isBlank()) {
                    Toast.makeText(requireContext(), "Format tanggal harus YYYY-MM-DD dan nama wajib diisi.", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                lifecycleScope.launch {
                    app.repository.addHoliday(
                        HolidayEntity(
                            dateKey = dateText,
                            title = title,
                            category = "REGIONAL",
                            region = app.preferences.getRegionLabelOnce(),
                            isManual = true
                        )
                    )
                    Toast.makeText(requireContext(), "Libur berhasil ditambahkan.", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class HolidayAdapter(private val onDelete: (HolidayEntity) -> Unit) :
        RecyclerView.Adapter<HolidayAdapter.Holder>() {

        private var items: List<HolidayEntity> = emptyList()

        fun submit(newItems: List<HolidayEntity>) {
            items = newItems
            notifyDataSetChanged()
        }

        class Holder(val b: ItemHolidayBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            return Holder(ItemHolidayBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val h = items[position]
            holder.b.tvHolidayDate.text = Formatters.shortDate(h.dateKey)
            holder.b.tvHolidayTitle.text = h.title
            holder.b.tvHolidayCat.text = IndonesianHolidayProvider.categoryLabel(h.category) +
                if (h.region.isNotBlank()) " • ${h.region}" else ""
            holder.b.btnDeleteHoliday.setOnClickListener { onDelete(h) }
        }

        override fun getItemCount(): Int = items.size
    }
}
