package id.nabunglock.app.data.repository

import android.content.Context
import id.nabunglock.app.data.datastore.AppPreferences
import id.nabunglock.app.data.db.AppDatabase
import id.nabunglock.app.data.db.DepositEntity
import id.nabunglock.app.data.db.HolidayEntity
import id.nabunglock.app.data.db.LockedAppEntity
import id.nabunglock.app.data.db.ObligationEntity
import id.nabunglock.app.data.db.TargetEntity
import id.nabunglock.app.domain.IndonesianHolidayProvider
import id.nabunglock.app.domain.SavingsRulesEngine
import id.nabunglock.app.util.Formatters
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

class NabungRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val prefs: AppPreferences
) {
    data class PendingMandatoryInfo(
        val target: TargetEntity,
        val savedAmount: Long
    )

    fun observeActiveTarget(): Flow<TargetEntity?> = db.targetDao().observeActiveTarget()
    fun observeActiveTargets(): Flow<List<TargetEntity>> = db.targetDao().observeActiveTargets()
    fun observeAllTargets(): Flow<List<TargetEntity>> = db.targetDao().observeAll()
    fun observeDeposits(): Flow<List<DepositEntity>> = db.depositDao().observeAll()
    fun observeTotalSaved(): Flow<Long> = db.depositDao().observeTotalSaved()
    fun observeObligations(): Flow<List<ObligationEntity>> = db.obligationDao().observeAll()
    fun observeMissedCount(): Flow<Int> = db.obligationDao().observeMissedCount()
    fun observeFulfilledCount(): Flow<Int> = db.obligationDao().observeFulfilledCount()
    fun observeHolidays(): Flow<List<HolidayEntity>> = db.holidayDao().observeAll()
    fun observeLockedApps(): Flow<List<LockedAppEntity>> = db.lockedAppDao().observeAll()

    suspend fun getActiveTarget(): TargetEntity? = db.targetDao().getActiveTarget()
    suspend fun getActiveTargets(): List<TargetEntity> = db.targetDao().getActiveTargets()
    suspend fun getAllTargetsOnce(): List<TargetEntity> = db.targetDao().getAllOnce()
    suspend fun getTargetById(id: Long): TargetEntity? = db.targetDao().getById(id)
    suspend fun getTotalSavedOnce(): Long = db.depositDao().getTotalSavedOnce()
    suspend fun getTotalSavedForTarget(targetId: Long): Long = db.depositDao().getTotalSavedForTarget(targetId)
    suspend fun getHolidayMap(): Map<String, HolidayEntity> = db.holidayDao().getAllOnce().associateBy { it.dateKey }
    suspend fun getMandatoryDepositTodayForTarget(targetId: Long): DepositEntity? =
        db.depositDao().getMandatoryDepositForDateAndTarget(LocalDate.now().toString(), targetId)
    suspend fun getMandatoryDepositToday(): DepositEntity? =
        db.depositDao().getMandatoryDepositForDate(LocalDate.now().toString())
    suspend fun getEnabledLockedApps(): List<LockedAppEntity> = db.lockedAppDao().getEnabledOnce()

    suspend fun seedDefaultHolidaysIfEmpty() {
        if (db.holidayDao().count() == 0) {
            db.holidayDao().insertAll(IndonesianHolidayProvider.getDefaultHolidays())
        }
    }

    suspend fun refreshDefaultHolidays() {
        db.holidayDao().insertAll(IndonesianHolidayProvider.getDefaultHolidays())
    }

    suspend fun saveTarget(target: TargetEntity): Long {
        val id = db.targetDao().insert(target)
        syncObligationsUpToToday()
        return id
    }

    suspend fun updateTarget(target: TargetEntity) {
        db.targetDao().update(target)
        syncObligationsUpToToday()
    }

    suspend fun deleteFlexibleTarget(target: TargetEntity) {
        if (target.type == "FLEXIBLE") {
            db.obligationDao().deleteByTargetId(target.id)
            db.targetDao().deleteById(target.id)
        }
    }

    suspend fun stopMandatoryTargetWithReason(target: TargetEntity, reason: String) {
        val updated = target.copy(status = "STOPPED", stopReason = reason)
        db.targetDao().update(updated)
    }

    suspend fun recordDeposit(
        target: TargetEntity,
        amount: Long,
        photoPath: String,
        note: String
    ): Result<DepositEntity> {
        val today = LocalDate.now()
        val holidayMap = getHolidayMap()
        val isMandatoryForThisTarget = SavingsRulesEngine.isTargetMandatoryOnDate(target.type, today, holidayMap)
        val alreadyDeposited = getMandatoryDepositTodayForTarget(target.id) != null

        val error = SavingsRulesEngine.validateDeposit(
            depositDate = today,
            today = today,
            amount = amount,
            dailyQuota = target.dailyQuota,
            isMandatory = isMandatoryForThisTarget,
            alreadyDepositedTodayMandatory = alreadyDeposited
        )
        if (error != null) return Result.failure(IllegalArgumentException(error))
        if (isMandatoryForThisTarget && photoPath.isBlank()) {
            return Result.failure(IllegalArgumentException("Foto bukti wajib diambil untuk setoran Target Wajib."))
        }

        val deposit = DepositEntity(
            targetId = target.id,
            dateKey = today.toString(),
            amount = amount,
            isMandatoryDay = isMandatoryForThisTarget,
            photoPath = photoPath,
            note = note,
            transactionType = DepositEntity.TYPE_DEPOSIT
        )
        val id = db.depositDao().insert(deposit)

        if (isMandatoryForThisTarget) {
            db.obligationDao().upsert(
                ObligationEntity(
                    dateKey = today.toString(),
                    targetId = target.id,
                    expectedAmount = target.dailyQuota,
                    status = "FULFILLED"
                )
            )
        }

        val totalForTarget = db.depositDao().getTotalSavedForTarget(target.id)
        if (totalForTarget >= target.targetAmount && target.status == "ACTIVE") {
            db.targetDao().update(target.copy(status = "COMPLETED"))
        }

        return Result.success(deposit.copy(id = id))
    }

    /**
     * Penambahan atau pengurangan manual total tabungan dengan alasan wajib.
     * Masuk ke riwayat sebagai pemasukan (DEPOSIT) atau pengeluaran (WITHDRAWAL).
     */
    suspend fun recordManualAdjustment(
        target: TargetEntity,
        amount: Long,
        isWithdrawal: Boolean,
        reason: String
    ): Result<DepositEntity> {
        if (amount <= 0L) {
            return Result.failure(IllegalArgumentException("Nominal harus lebih dari Rp0."))
        }
        if (reason.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Alasan wajib diisi (minimal 3 karakter)."))
        }
        if (isWithdrawal) {
            val currentTargetSaved = db.depositDao().getTotalSavedForTarget(target.id)
            if (amount > currentTargetSaved) {
                return Result.failure(
                    IllegalArgumentException(
                        "Saldo target '${target.name}' hanya ${Formatters.rupiah(currentTargetSaved)}, tidak cukup untuk dikurangi ${Formatters.rupiah(amount)}."
                    )
                )
            }
        }

        val today = LocalDate.now()
        val entry = DepositEntity(
            targetId = target.id,
            dateKey = today.toString(),
            amount = amount,
            isMandatoryDay = false,
            photoPath = "",
            note = reason.trim(),
            transactionType = if (isWithdrawal) DepositEntity.TYPE_WITHDRAWAL else DepositEntity.TYPE_DEPOSIT
        )
        val id = db.depositDao().insert(entry)

        val totalForTarget = db.depositDao().getTotalSavedForTarget(target.id)
        if (!isWithdrawal && totalForTarget >= target.targetAmount && target.status == "ACTIVE") {
            db.targetDao().update(target.copy(status = "COMPLETED"))
        } else if (isWithdrawal && totalForTarget < target.targetAmount && target.status == "COMPLETED") {
            db.targetDao().update(target.copy(status = "ACTIVE"))
        }

        return Result.success(entry.copy(id = id))
    }

    /**
     * Sinkronisasi kewajiban harian untuk seluruh Target Wajib yang aktif.
     * Target Fleksibel tidak menimbulkan status MISSED.
     */
    suspend fun syncObligationsUpToToday() {
        val mandatoryTargets = db.targetDao().getActiveTargets().filter { it.type == "MANDATORY" }
        if (mandatoryTargets.isEmpty()) return
        val today = LocalDate.now()
        val holidays = getHolidayMap()

        for (target in mandatoryTargets) {
            val start = try { LocalDate.parse(target.startDate) } catch (_: Exception) { today }
            var current = start
            while (!current.isAfter(today)) {
                val key = current.toString()
                val existing = db.obligationDao().getByDateAndTarget(key, target.id)
                val deposit = db.depositDao().getMandatoryDepositForDateAndTarget(key, target.id)
                val status = when {
                    SavingsRulesEngine.isFreeDay(current, holidays) -> "FREE_DAY"
                    deposit != null -> "FULFILLED"
                    current.isBefore(today) -> "MISSED"
                    else -> "PENDING"
                }
                if (existing == null || existing.status != status) {
                    db.obligationDao().upsert(
                        ObligationEntity(
                            dateKey = key,
                            targetId = target.id,
                            expectedAmount = if (status == "FREE_DAY") 0L else target.dailyQuota,
                            status = status
                        )
                    )
                }
                current = current.plusDays(1)
            }
        }
    }

    /**
     * Mengembalikan Target Wajib pertama yang belum menyetor hari ini setelah jam 06:00 pagi.
     * Target Fleksibel dan hari bebas TIDAK pernah mengunci aplikasi.
     */
    suspend fun getPendingMandatoryTargetRightNow(ignoreTimeWindow: Boolean = false): PendingMandatoryInfo? {
        if (!ignoreTimeWindow && LocalTime.now().hour < 6) {
            return null
        }
        val today = LocalDate.now()
        val holidays = getHolidayMap()
        if (SavingsRulesEngine.isFreeDay(today, holidays)) return null

        val mandatoryTargets = db.targetDao().getActiveTargets().filter { it.type == "MANDATORY" }
        for (target in mandatoryTargets) {
            val done = db.depositDao().getMandatoryDepositForDateAndTarget(today.toString(), target.id) != null
            if (!done) {
                val saved = db.depositDao().getTotalSavedForTarget(target.id)
                return PendingMandatoryInfo(target = target, savedAmount = saved)
            }
        }
        return null
    }

    suspend fun isAppLockRequiredRightNow(): Boolean {
        val lockEnabled = prefs.isAppLockEnabledOnce()
        if (!lockEnabled) return false
        return getPendingMandatoryTargetRightNow() != null
    }

    suspend fun addHoliday(holiday: HolidayEntity) {
        db.holidayDao().insert(holiday)
        syncObligationsUpToToday()
    }

    suspend fun removeHoliday(dateKey: String) {
        db.holidayDao().deleteByDate(dateKey)
        syncObligationsUpToToday()
    }

    suspend fun upsertLockedApp(app: LockedAppEntity) = db.lockedAppDao().insert(app)
    suspend fun removeLockedApp(pkg: String) = db.lockedAppDao().deleteByPackage(pkg)

    suspend fun correctDepositNoteOrAmount(deposit: DepositEntity, newAmount: Long, reason: String) {
        val updated = deposit.copy(
            amount = newAmount,
            isCorrected = true,
            correctionReason = reason
        )
        db.depositDao().update(updated)
    }

    // Export JSON Backup
    suspend fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("version", 3)
        root.put("exportedAt", System.currentTimeMillis())

        val targetsArr = JSONArray()
        db.targetDao().getAllOnce().forEach { t ->
            targetsArr.put(JSONObject().apply {
                put("id", t.id); put("name", t.name); put("targetAmount", t.targetAmount)
                put("dailyQuota", t.dailyQuota); put("startDate", t.startDate)
                put("estimatedEndDate", t.estimatedEndDate); put("type", t.type)
                put("status", t.status); put("stopReason", t.stopReason); put("createdAt", t.createdAt)
            })
        }
        root.put("targets", targetsArr)

        val depositsArr = JSONArray()
        db.depositDao().getAllAscOnce().forEach { d ->
            depositsArr.put(JSONObject().apply {
                put("id", d.id); put("targetId", d.targetId); put("dateKey", d.dateKey)
                put("amount", d.amount); put("isMandatoryDay", d.isMandatoryDay)
                put("photoPath", d.photoPath); put("note", d.note)
                put("transactionType", d.transactionType)
                put("isCorrected", d.isCorrected); put("correctionReason", d.correctionReason)
                put("createdAt", d.createdAt)
            })
        }
        root.put("deposits", depositsArr)

        val obligationsArr = JSONArray()
        db.obligationDao().getAllOnce().forEach { o ->
            obligationsArr.put(JSONObject().apply {
                put("dateKey", o.dateKey); put("targetId", o.targetId)
                put("expectedAmount", o.expectedAmount); put("status", o.status)
                put("updatedAt", o.updatedAt)
            })
        }
        root.put("obligations", obligationsArr)

        val holidaysArr = JSONArray()
        db.holidayDao().getAllOnce().forEach { h ->
            holidaysArr.put(JSONObject().apply {
                put("dateKey", h.dateKey); put("title", h.title); put("category", h.category)
                put("region", h.region); put("isManual", h.isManual)
            })
        }
        root.put("holidays", holidaysArr)

        val appsArr = JSONArray()
        db.lockedAppDao().getAllOnce().forEach { a ->
            appsArr.put(JSONObject().apply {
                put("packageName", a.packageName); put("appName", a.appName); put("isEnabled", a.isEnabled)
            })
        }
        root.put("lockedApps", appsArr)
        return root.toString(2)
    }

    suspend fun importBackupJson(jsonText: String): Result<Unit> = runCatching {
        val root = JSONObject(jsonText)
        db.targetDao().deleteAll()
        db.depositDao().deleteAll()
        db.obligationDao().deleteAll()
        db.holidayDao().deleteAll()
        db.lockedAppDao().deleteAll()

        val targets = root.optJSONArray("targets") ?: JSONArray()
        for (i in 0 until targets.length()) {
            val o = targets.getJSONObject(i)
            db.targetDao().insert(
                TargetEntity(
                    id = o.getLong("id"), name = o.getString("name"),
                    targetAmount = o.getLong("targetAmount"), dailyQuota = o.getLong("dailyQuota"),
                    startDate = o.getString("startDate"), estimatedEndDate = o.getString("estimatedEndDate"),
                    type = o.getString("type"), status = o.getString("status"),
                    stopReason = o.optString("stopReason", ""), createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            )
        }
        val deposits = root.optJSONArray("deposits") ?: JSONArray()
        for (i in 0 until deposits.length()) {
            val o = deposits.getJSONObject(i)
            db.depositDao().insert(
                DepositEntity(
                    id = o.getLong("id"), targetId = o.getLong("targetId"),
                    dateKey = o.getString("dateKey"), amount = o.getLong("amount"),
                    isMandatoryDay = o.getBoolean("isMandatoryDay"), photoPath = o.optString("photoPath", ""),
                    note = o.optString("note", ""),
                    transactionType = o.optString("transactionType", DepositEntity.TYPE_DEPOSIT),
                    isCorrected = o.optBoolean("isCorrected", false),
                    correctionReason = o.optString("correctionReason", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            )
        }
        val obligations = root.optJSONArray("obligations") ?: JSONArray()
        for (i in 0 until obligations.length()) {
            val o = obligations.getJSONObject(i)
            db.obligationDao().upsert(
                ObligationEntity(
                    dateKey = o.getString("dateKey"), targetId = o.getLong("targetId"),
                    expectedAmount = o.getLong("expectedAmount"), status = o.getString("status"),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }
        val holidays = root.optJSONArray("holidays") ?: JSONArray()
        for (i in 0 until holidays.length()) {
            val o = holidays.getJSONObject(i)
            db.holidayDao().insert(
                HolidayEntity(
                    dateKey = o.getString("dateKey"), title = o.getString("title"),
                    category = o.getString("category"), region = o.optString("region", ""),
                    isManual = o.optBoolean("isManual", false)
                )
            )
        }
        val apps = root.optJSONArray("lockedApps") ?: JSONArray()
        for (i in 0 until apps.length()) {
            val o = apps.getJSONObject(i)
            db.lockedAppDao().insert(
                LockedAppEntity(
                    packageName = o.getString("packageName"),
                    appName = o.getString("appName"),
                    isEnabled = o.optBoolean("isEnabled", true)
                )
            )
        }
    }

    suspend fun exportCsvReport(): String {
        val targetsById = db.targetDao().getAllOnce().associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine("Tanggal,Target,Tipe Transaksi,Nominal,Jenis Hari,Alasan/Catatan,Dikoreksi,Alasan Koreksi,Path Foto")
        db.depositDao().getAllAscOnce().forEach { d ->
            val targetName = (targetsById[d.targetId]?.name ?: "Target #${d.targetId}").replace("\"", "'")
            val txType = if (d.transactionType == DepositEntity.TYPE_WITHDRAWAL) "Pengeluaran" else "Pemasukan"
            val jenis = if (d.isMandatoryDay) "Wajib" else "Fleksibel/Manual"
            val koreksi = if (d.isCorrected) "Ya" else "Tidak"
            val safeReason = d.correctionReason.replace("\"", "'").replace("\n", " ")
            val safeNote = d.note.replace("\"", "'").replace("\n", " ")
            val safePhoto = d.photoPath.replace("\"", "'")
            sb.appendLine("${d.dateKey},\"$targetName\",$txType,${d.amount},$jenis,\"$safeNote\",$koreksi,\"$safeReason\",\"$safePhoto\"")
        }
        return sb.toString()
    }
}
