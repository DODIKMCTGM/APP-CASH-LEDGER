package id.nabunglock.app.domain

import id.nabunglock.app.data.db.HolidayEntity
import java.time.DayOfWeek
import java.time.LocalDate

object SavingsRulesEngine {

    /**
     * Senin sampai Sabtu (kecuali hari libur) adalah hari wajib menabung untuk Target Wajib.
     * Minggu dan seluruh hari libur sekolah/nasional adalah hari bebas.
     */
    fun isFreeDay(date: LocalDate, holidays: Map<String, HolidayEntity>): Boolean {
        if (date.dayOfWeek == DayOfWeek.SUNDAY) return true
        return holidays.containsKey(date.toString())
    }

    fun isMandatoryDay(date: LocalDate, holidays: Map<String, HolidayEntity>): Boolean {
        return !isFreeDay(date, holidays)
    }

    /**
     * Apakah target tertentu benar-benar wajib setor tepat nominal pada tanggal tersebut.
     * Target FLEKSIBEL tidak pernah memaksa nominal atau mengunci aplikasi.
     */
    fun isTargetMandatoryOnDate(
        targetType: String,
        date: LocalDate,
        holidays: Map<String, HolidayEntity>
    ): Boolean {
        return targetType == "MANDATORY" && isMandatoryDay(date, holidays)
    }

    /**
     * Menghitung perkiraan tanggal selesai berdasarkan sisa target dan jatah harian
     * dengan melewati hari Minggu dan hari libur.
     */
    fun estimateEndDate(
        startDate: LocalDate,
        remainingAmount: Long,
        dailyQuota: Long,
        holidays: Map<String, HolidayEntity>
    ): LocalDate {
        if (remainingAmount <= 0 || dailyQuota <= 0) return startDate
        val requiredDays = ((remainingAmount + dailyQuota - 1) / dailyQuota).toInt()
        var current = startDate
        var counted = 0
        var guard = 0
        while (counted < requiredDays && guard < 3650) {
            if (isMandatoryDay(current, holidays)) {
                counted++
            }
            if (counted < requiredDays) {
                current = current.plusDays(1)
            }
            guard++
        }
        return current
    }

    /**
     * Validasi aturan setoran harian:
     * - Tidak boleh membayar hari esok lebih awal
     * - Untuk TARGET WAJIB pada hari wajib, nominal HARUS tepat sama dengan jatah harian (tidak boleh lebih atau kurang)
     * - Untuk TARGET FLEKSIBEL atau pada hari bebas, nominal bebas asal > 0 (boleh kurang, lebih, atau sesuai)
     */
    fun validateDeposit(
        depositDate: LocalDate,
        today: LocalDate,
        amount: Long,
        dailyQuota: Long,
        isMandatory: Boolean,
        alreadyDepositedTodayMandatory: Boolean
    ): String? {
        if (depositDate.isAfter(today)) {
            return "Tidak boleh membayar jatah hari berikutnya lebih awal."
        }
        if (depositDate.isBefore(today)) {
            return "Setoran hari ini hanya berlaku untuk tanggal hari ini."
        }
        if (amount <= 0L) {
            return "Nominal setoran harus lebih dari Rp0."
        }
        if (isMandatory) {
            if (alreadyDepositedTodayMandatory) {
                return "Setoran wajib hari ini untuk target ini sudah tercatat."
            }
            if (amount != dailyQuota) {
                return "Untuk Target Wajib, nominal harus tepat sesuai jatah harian (tidak boleh kurang atau lebih)."
            }
        }
        return null
    }
}
