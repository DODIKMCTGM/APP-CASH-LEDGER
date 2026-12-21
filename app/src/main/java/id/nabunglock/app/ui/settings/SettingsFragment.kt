package id.nabunglock.app.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import id.nabunglock.app.NabungLockApp
import id.nabunglock.app.R
import id.nabunglock.app.data.datastore.AppPreferences
import id.nabunglock.app.databinding.FragmentSettingsBinding
import id.nabunglock.app.ui.applock.AppLockSettingsActivity
import id.nabunglock.app.ui.pin.PinActivity
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.LocalDate

class SettingsFragment : Fragment() {
    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private var ignoreThemeCallback = false

    private val backupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val app = requireActivity().application as NabungLockApp
        lifecycleScope.launch {
            try {
                val json = app.repository.exportBackupJson()
                requireContext().contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                Toast.makeText(requireContext(), "Backup lokal berhasil disimpan.", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Gagal backup: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private val restoreLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val app = requireActivity().application as NabungLockApp
        lifecycleScope.launch {
            try {
                val text = requireContext().contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val res = app.repository.importBackupJson(text)
                res.onSuccess {
                    Toast.makeText(requireContext(), "Restore data berhasil!", Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    Toast.makeText(requireContext(), "Backup tidak valid: ${err.message}", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Gagal restore: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val app = requireActivity().application as NabungLockApp

        binding.cardTikTokSettings.setOnClickListener {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NabungLockApp.TIKTOK_URL)))
            } catch (_: Exception) {
                Toast.makeText(requireContext(), "Tidak ada aplikasi untuk membuka tautan TikTok.", Toast.LENGTH_SHORT).show()
            }
        }

        // Inisialisasi pilihan tema (Dark Mode)
        ignoreThemeCallback = true
        when (app.preferences.getThemeModeSync()) {
            AppPreferences.THEME_LIGHT -> binding.rbThemeLight.isChecked = true
            AppPreferences.THEME_DARK -> binding.rbThemeDark.isChecked = true
            else -> binding.rbThemeSystem.isChecked = true
        }
        ignoreThemeCallback = false

        binding.rgThemeMode.setOnCheckedChangeListener { _, checkedId ->
            if (ignoreThemeCallback) return@setOnCheckedChangeListener
            val mode = when (checkedId) {
                R.id.rbThemeLight -> AppPreferences.THEME_LIGHT
                R.id.rbThemeDark -> AppPreferences.THEME_DARK
                else -> AppPreferences.THEME_SYSTEM
            }
            lifecycleScope.launch {
                app.preferences.setThemeMode(mode)
            }
        }

        binding.btnSetupPin.setOnClickListener {
            startActivity(
                Intent(requireContext(), PinActivity::class.java).apply {
                    putExtra(PinActivity.EXTRA_MODE, PinActivity.MODE_SETUP)
                }
            )
        }
        binding.btnManageAppLock.setOnClickListener {
            startActivity(Intent(requireContext(), AppLockSettingsActivity::class.java))
        }
        binding.btnBackupData.setOnClickListener {
            backupLauncher.launch("nabunglock_backup_${LocalDate.now()}.json")
        }
        binding.btnRestoreData.setOnClickListener {
            restoreLauncher.launch(arrayOf("application/json", "text/*"))
        }
        binding.btnRefreshHolidays.setOnClickListener {
            lifecycleScope.launch {
                app.repository.refreshDefaultHolidays()
                Toast.makeText(requireContext(), "Referensi libur Indonesia diperbarui.", Toast.LENGTH_SHORT).show()
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            app.preferences.pinEnabled.collectLatest { enabled ->
                binding.tvPinStatus.text = if (enabled) {
                    "Status PIN: Aktif (disimpan aman dengan hash PBKDF2WithHmacSHA256 + salt acak)."
                } else {
                    "Status PIN: Belum aktif. Disarankan aktifkan untuk melindungi Target Wajib."
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
