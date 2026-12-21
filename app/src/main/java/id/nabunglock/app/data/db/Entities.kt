package id.nabunglock.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "targets")
data class TargetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetAmount: Long,
    val dailyQuota: Long,
    val startDate: String,
    val estimatedEndDate: String,
    val type: String, // "FLEXIBLE" or "MANDATORY"
    val status: String, // "ACTIVE", "PAUSED", "COMPLETED", "STOPPED"
    val stopReason: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "deposits")
data class DepositEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val targetId: Long,
    val dateKey: String, // yyyy-MM-dd
    val amount: Long,
    val isMandatoryDay: Boolean,
    val photoPath: String,
    val note: String = "",
    val isCorrected: Boolean = false,
    val correctionReason: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "obligations")
data class ObligationEntity(
    @PrimaryKey val dateKey: String, // yyyy-MM-dd
    val targetId: Long,
    val expectedAmount: Long,
    val status: String, // "FULFILLED", "MISSED", "PENDING", "FREE_DAY"
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "holidays")
data class HolidayEntity(
    @PrimaryKey val dateKey: String, // yyyy-MM-dd
    val title: String,
    val category: String, // "NATIONAL", "RELIGIOUS", "SEMESTER", "CLASS_PROMOTION", "ACADEMIC_YEAR_END", "REGIONAL", "MANUAL"
    val region: String = "",
    val isManual: Boolean = false
)

@Entity(tableName = "locked_apps")
data class LockedAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isEnabled: Boolean = true
)
