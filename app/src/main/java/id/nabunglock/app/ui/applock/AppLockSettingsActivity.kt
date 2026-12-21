package id.nabunglock.app.ui.applock

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import id.nabunglock.app.NabungLockApp
import id.nabunglock.app.data.db.LockedAppEntity
import id.nabunglock.app.databinding.ActivityAppLockSettingsBinding
import id.nabunglock.app.databinding.ItemLockedAppBinding
import id.nabunglock.app.service.AppLockMonitorService
import id.nabunglock.app.service.UsageStatsHelper
import kotlinx.coroutines.launch

data class AppChoice(val packageName: String, val appName: String, var selected: Boolean)

class AppLockSettingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAppLockSettingsBinding
    private lateinit var adapter: AppChoiceAdapter

    private val presetPackages = setOf(
        "com.whatsapp",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.mobile.legends",
        "com.dts.freefireth",
        "com.tencent.ig"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAppLockSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val app = application as NabungLockApp

        adapter = AppChoiceAdapter { choice, checked ->
            lifecycleScope.launch {
                if (checked) {
                    app.repository.upsertLockedApp(LockedAppEntity(choice.packageName, choice.appName, true))
                } else {
                    app.repository.removeLockedApp(choice.packageName)
                }
            }
        }
        binding.rvApps.layoutManager = LinearLayoutManager(this)
        binding.rvApps.adapter = adapter

        binding.btnUsagePerm.setOnClickListener {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
        binding.btnOverlayPerm.setOnClickListener {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivity(intent)
        }

        lifecycleScope.launch {
            binding.switchAppLock.isChecked = app.preferences.isAppLockEnabledOnce()
            loadApps(app)
        }

        binding.switchAppLock.setOnCheckedChangeListener { _, isChecked ->
            lifecycleScope.launch {
                if (isChecked) {
                    val hasMandatory = app.repository.getActiveTargets().any { it.type == "MANDATORY" }
                    if (!hasMandatory) {
                        Toast.makeText(
                            this@AppLockSettingsActivity,
                            "App Lock hanya berlaku untuk Target Wajib. Mode Fleksibel tidak memerlukan App Lock.",
                            Toast.LENGTH_LONG
                        ).show()
                        binding.switchAppLock.isChecked = false
                        return@launch
                    }
                    if (!UsageStatsHelper.hasUsageStatsPermission(this@AppLockSettingsActivity)) {
                        Toast.makeText(
                            this@AppLockSettingsActivity,
                            "Aktifkan izin Usage Access terlebih dahulu agar pembatasan bekerja.",
                            Toast.LENGTH_LONG
                        ).show()
                        binding.switchAppLock.isChecked = false
                        return@launch
                    }
                }
                app.preferences.setAppLockEnabled(isChecked)
                val svc = Intent(this@AppLockSettingsActivity, AppLockMonitorService::class.java)
                if (isChecked) {
                    ContextCompat.startForegroundService(this@AppLockSettingsActivity, svc)
                } else {
                    stopService(svc)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as NabungLockApp
        lifecycleScope.launch {
            val usageOk = UsageStatsHelper.hasUsageStatsPermission(this@AppLockSettingsActivity)
            val overlayOk = UsageStatsHelper.hasOverlayPermission(this@AppLockSettingsActivity)
            val hasMandatory = app.repository.getActiveTargets().any { it.type == "MANDATORY" }
            val modeNote = if (hasMandatory) {
                "Aktif khusus Target Wajib (mulai jam 06:00)"
            } else {
                "Nonaktif otomatis (tidak ada Target Wajib — Mode Fleksibel tanpa App Lock)"
            }
            binding.tvPermStatus.text =
                "Usage Access: ${if (usageOk) "Aktif ✓" else "Belum aktif"}  |  Overlay: ${if (overlayOk) "Aktif ✓" else "Belum aktif"}\n$modeNote"
        }
    }

    private suspend fun loadApps(app: NabungLockApp) {
        val selectedPkgs = app.repository.getEnabledLockedApps().map { it.packageName }.toSet()
        val pm = packageManager
        val installed = pm.getInstalledApplications(0)
            .filter {
                val isUserApp = (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0
                val isPreset = it.packageName in presetPackages
                (isUserApp || isPreset) && !UsageStatsHelper.isSafeSystemPackage(this, it.packageName)
            }
            .map {
                AppChoice(
                    packageName = it.packageName,
                    appName = pm.getApplicationLabel(it).toString(),
                    selected = it.packageName in selectedPkgs
                )
            }
            .sortedWith(compareByDescending<AppChoice> { it.packageName in presetPackages }.thenBy { it.appName })
        adapter.submit(installed)
    }

    private class AppChoiceAdapter(private val onToggle: (AppChoice, Boolean) -> Unit) :
        RecyclerView.Adapter<AppChoiceAdapter.Holder>() {

        private var items: List<AppChoice> = emptyList()

        fun submit(newItems: List<AppChoice>) {
            items = newItems
            notifyDataSetChanged()
        }

        class Holder(val b: ItemLockedAppBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            return Holder(ItemLockedAppBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = items[position]
            holder.b.tvAppName.text = item.appName
            holder.b.tvAppPkg.text = item.packageName
            holder.b.cbLocked.setOnCheckedChangeListener(null)
            holder.b.cbLocked.isChecked = item.selected
            holder.b.cbLocked.setOnCheckedChangeListener { _, checked ->
                item.selected = checked
                onToggle(item, checked)
            }
        }

        override fun getItemCount(): Int = items.size
    }
}
