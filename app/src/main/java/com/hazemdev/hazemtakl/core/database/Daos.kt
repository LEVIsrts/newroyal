package com.hazemdev.hazemtakl.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ReservationDao {
    @Query("SELECT * FROM reservations ORDER BY date_reserve ASC, meal_type ASC")
    fun observeReservations(): Flow<List<ReservationEntity>>

    @Query("SELECT * FROM reservations ORDER BY date_reserve ASC, meal_type ASC")
    suspend fun getReservations(): List<ReservationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ReservationEntity>)

    @Query("DELETE FROM reservations")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceServerReservations(items: List<ReservationEntity>) {
        deleteAll()
        if (items.isNotEmpty()) {
            insertAll(items)
        }
    }
}

@Dao
interface SchedulerStateDao {
    @Query("SELECT * FROM scheduler_state WHERE id = 1")
    fun observeState(): Flow<SchedulerStateEntity?>

    @Query("SELECT * FROM scheduler_state WHERE id = 1")
    suspend fun getState(): SchedulerStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertState(state: SchedulerStateEntity)
}

@Dao
interface BookingLocationDao {
    @Query("SELECT * FROM booking_locations ORDER BY is_approved DESC, is_residence DESC, id ASC")
    fun observeLocations(): Flow<List<BookingLocationEntity>>

    @Query("SELECT * FROM booking_locations ORDER BY is_approved DESC, is_residence DESC, id ASC")
    suspend fun getLocations(): List<BookingLocationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocation(location: BookingLocationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(locations: List<BookingLocationEntity>)

    @Query("DELETE FROM booking_locations")
    suspend fun deleteAll()
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs ORDER BY id DESC LIMIT :limit")
    fun observeLogs(limit: Int = 50): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs ORDER BY id DESC LIMIT :limit")
    suspend fun getLogs(limit: Int = 50): List<ActivityLogEntity>

    @Insert
    suspend fun insert(log: ActivityLogEntity)

    @Query("DELETE FROM activity_logs")
    suspend fun deleteAll()
}
