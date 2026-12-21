package id.nabunglock.app

import id.nabunglock.app.data.db.HolidayEntity
import id.nabunglock.app.domain.SavingsRulesEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SavingsRulesEngineTest {

    @Test
    fun sundayIsAlwaysFreeDay() {
        val sunday = LocalDate.of(2026, 12, 20) // Minggu
        assertTrue(SavingsRulesEngine.isFreeDay(sunday, emptyMap()))
        assertFalse(SavingsRulesEngine.isMandatoryDay(sunday, emptyMap()))
    }

    @Test
    fun holidayIsFreeDay() {
        val date = LocalDate.of(2026, 12, 25) // Jumat Natal
        val holidays = mapOf("2026-12-25" to HolidayEntity("2026-12-25", "Hari Raya Natal", "RELIGIOUS"))
        assertTrue(SavingsRulesEngine.isFreeDay(date, holidays))
    }

    @Test
    fun mondayNonHolidayIsMandatoryForMandatoryTargetOnly() {
        val monday = LocalDate.of(2026, 12, 14) // Senin
        assertTrue(SavingsRulesEngine.isMandatoryDay(monday, emptyMap()))
        assertTrue(SavingsRulesEngine.isTargetMandatoryOnDate("MANDATORY", monday, emptyMap()))
        assertFalse(SavingsRulesEngine.isTargetMandatoryOnDate("FLEXIBLE", monday, emptyMap()))
    }

    @Test
    fun validateMandatoryExactQuotaAccepted() {
        val today = LocalDate.of(2026, 12, 14)
        val err = SavingsRulesEngine.validateDeposit(today, today, 10_000, 10_000, true, false)
        assertNull(err)
    }

    @Test
    fun validateMandatoryWrongAmountRejected() {
        val today = LocalDate.of(2026, 12, 14)
        assertNotNull(SavingsRulesEngine.validateDeposit(today, today, 20_000, 10_000, true, false))
        assertNotNull(SavingsRulesEngine.validateDeposit(today, today, 5_000, 10_000, true, false))
    }

    @Test
    fun validateFlexibleAnyPositiveAmountAccepted() {
        val today = LocalDate.of(2026, 12, 14)
        assertNull(SavingsRulesEngine.validateDeposit(today, today, 5_000, 10_000, false, false))
        assertNull(SavingsRulesEngine.validateDeposit(today, today, 25_000, 10_000, false, false))
        assertNull(SavingsRulesEngine.validateDeposit(today, today, 10_000, 10_000, false, false))
    }

    @Test
    fun validateEarlyPaymentRejected() {
        val today = LocalDate.of(2026, 12, 14)
        val tomorrow = today.plusDays(1)
        val err = SavingsRulesEngine.validateDeposit(tomorrow, today, 10_000, 10_000, true, false)
        assertNotNull(err)
    }

    @Test
    fun estimateEndDateSkipsSunday() {
        // Mulai Sabtu 19 Des 2026, target 20.000, jatah 10.000 -> butuh 2 hari wajib (Sabtu & Senin, skip Minggu)
        val start = LocalDate.of(2026, 12, 19)
        val end = SavingsRulesEngine.estimateEndDate(start, 20_000, 10_000, emptyMap())
        assertEquals(LocalDate.of(2026, 12, 21), end)
    }
}
