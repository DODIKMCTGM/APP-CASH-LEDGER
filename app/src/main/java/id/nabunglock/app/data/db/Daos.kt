package id.nabunglock.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TargetDao {
    @Query("SELECT * FROM targets ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TargetEntity>>

    @Query("SELECT * FROM targets WHERE status = 'ACTIVE' ORDER BY CASE WHEN type = 'MANDATORY' THEN 0 ELSE 1 END, createdAt ASC")
    fun observeActiveTargets(): Flow<List<TargetEntity>>

    @Query("SELECT * FROM targets WHERE status = 'ACTIVE' ORDER BY CASE WHEN type = 'MANDATORY' THEN 0 ELSE 1 END, createdAt ASC")
    suspend fun getActiveTargets(): List<TargetEntity>

    @Query("SELECT * FROM targets WHERE status = 'ACTIVE' ORDER BY createdAt DESC LIMIT 1")
    fun observeActiveTarget(): Flow<TargetEntity?>

    @Query("SELECT * FROM targets WHERE status = 'ACTIVE' ORDER BY createdAt DESC LIMIT 1")
    suspend fun getActiveTarget(): TargetEntity?

    @Query("SELECT * FROM targets WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TargetEntity?

    @Query("SELECT * FROM targets")
    suspend fun getAllOnce(): List<TargetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(target: TargetEntity): Long

    @Update
    suspend fun update(target: TargetEntity)

    @Query("DELETE FROM targets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM targets")
    suspend fun deleteAll()
}

@Dao
interface DepositDao {
    @Query("SELECT * FROM deposits ORDER BY dateKey DESC, createdAt DESC")
    fun observeAll(): Flow<List<DepositEntity>>

    @Query("SELECT * FROM deposits ORDER BY dateKey ASC, createdAt ASC")
    suspend fun getAllAscOnce(): List<DepositEntity>

    @Query("SELECT * FROM deposits WHERE dateKey = :dateKey AND targetId = :targetId AND isMandatoryDay = 1 AND transactionType = 'DEPOSIT' LIMIT 1")
    suspend fun getMandatoryDepositForDateAndTarget(dateKey: String, targetId: Long): DepositEntity?

    @Query("SELECT * FROM deposits WHERE dateKey = :dateKey AND isMandatoryDay = 1 AND transactionType = 'DEPOSIT' LIMIT 1")
    suspend fun getMandatoryDepositForDate(dateKey: String): DepositEntity?

    @Query("SELECT COALESCE(SUM(CASE WHEN transactionType = 'WITHDRAWAL' THEN -amount ELSE amount END), 0) FROM deposits")
    fun observeTotalSaved(): Flow<Long>

    @Query("SELECT COALESCE(SUM(CASE WHEN transactionType = 'WITHDRAWAL' THEN -amount ELSE amount END), 0) FROM deposits")
    suspend fun getTotalSavedOnce(): Long

    @Query("SELECT COALESCE(SUM(CASE WHEN transactionType = 'WITHDRAWAL' THEN -amount ELSE amount END), 0) FROM deposits WHERE targetId = :targetId")
    suspend fun getTotalSavedForTarget(targetId: Long): Long

    @Query("SELECT COUNT(DISTINCT dateKey) FROM deposits WHERE transactionType = 'DEPOSIT'")
    fun observeDepositDaysCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(deposit: DepositEntity): Long

    @Update
    suspend fun update(deposit: DepositEntity)

    @Query("DELETE FROM deposits")
    suspend fun deleteAll()
}

@Dao
interface ObligationDao {
    @Query("SELECT * FROM obligations ORDER BY dateKey DESC")
    fun observeAll(): Flow<List<ObligationEntity>>

    @Query("SELECT * FROM obligations")
    suspend fun getAllOnce(): List<ObligationEntity>

    @Query("SELECT * FROM obligations WHERE dateKey = :dateKey AND targetId = :targetId LIMIT 1")
    suspend fun getByDateAndTarget(dateKey: String, targetId: Long): ObligationEntity?

    @Query("SELECT * FROM obligations WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getByDate(dateKey: String): ObligationEntity?

    @Query("SELECT COUNT(*) FROM obligations WHERE status = 'MISSED'")
    fun observeMissedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM obligations WHERE status = 'FULFILLED'")
    fun observeFulfilledCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(obligation: ObligationEntity)

    @Query("DELETE FROM obligations WHERE targetId = :targetId")
    suspend fun deleteByTargetId(targetId: Long)

    @Query("DELETE FROM obligations")
    suspend fun deleteAll()
}

@Dao
interface HolidayDao {
    @Query("SELECT * FROM holidays ORDER BY dateKey ASC")
    fun observeAll(): Flow<List<HolidayEntity>>

    @Query("SELECT * FROM holidays ORDER BY dateKey ASC")
    suspend fun getAllOnce(): List<HolidayEntity>

    @Query("SELECT * FROM holidays WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getByDate(dateKey: String): HolidayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(holidays: List<HolidayEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(holiday: HolidayEntity)

    @Query("DELETE FROM holidays WHERE dateKey = :dateKey")
    suspend fun deleteByDate(dateKey: String)

    @Query("SELECT COUNT(*) FROM holidays")
    suspend fun count(): Int

    @Query("DELETE FROM holidays")
    suspend fun deleteAll()
}

@Dao
interface LockedAppDao {
    @Query("SELECT * FROM locked_apps ORDER BY appName ASC")
    fun observeAll(): Flow<List<LockedAppEntity>>

    @Query("SELECT * FROM locked_apps WHERE isEnabled = 1")
    suspend fun getEnabledOnce(): List<LockedAppEntity>

    @Query("SELECT * FROM locked_apps")
    suspend fun getAllOnce(): List<LockedAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(app: LockedAppEntity)

    @Query("DELETE FROM locked_apps WHERE packageName = :pkg")
    suspend fun deleteByPackage(pkg: String)

    @Query("DELETE FROM locked_apps")
    suspend fun deleteAll()
}
