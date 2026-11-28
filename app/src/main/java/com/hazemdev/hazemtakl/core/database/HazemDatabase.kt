package com.hazemdev.hazemtakl.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.hazemdev.hazemtakl.data.model.ActivityLog
import com.hazemdev.hazemtakl.data.model.MealReservation
import com.hazemdev.hazemtakl.data.model.SchedulerStateModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Database(
    entities = [
        ReservationEntity::class,
        SchedulerStateEntity::class,
        ActivityLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class HazemDatabase : RoomDatabase() {
    abstract fun reservationDao(): ReservationDao
    abstract fun schedulerStateDao(): SchedulerStateDao
    abstract fun activityLogDao(): ActivityLogDao

    companion object {
        @Volatile
        private var INSTANCE: HazemDatabase? = null

        fun getInstance(context: Context): HazemDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): HazemDatabase {
            return Room.databaseBuilder(
                appContext,
                HazemDatabase::class.java,
                "hazemtakl.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        db.execSQL(
                            """
                            INSERT OR IGNORE INTO scheduler_state (
                                id, auto_reserve_enabled, wilaya_code, depot_id, exclude_saturday
                            ) VALUES (1, 0, '05', 51, 0)
                            """.trimIndent()
                        )
                    }
                })
                .build()
        }
    }
}

class LocalDatabaseGateway(private val db: HazemDatabase) {
    private val reservationDao = db.reservationDao()
    private val schedulerStateDao = db.schedulerStateDao()
    private val activityLogDao = db.activityLogDao()

    fun observeReservations(): Flow<List<MealReservation>> =
        reservationDao.observeReservations().map { list -> list.map { it.toDomain() } }

    fun observeSchedulerState(): Flow<SchedulerStateModel> =
        schedulerStateDao.observeState().map { it?.toDomain() ?: SchedulerStateModel() }

    fun observeActivityLogs(limit: Int = 50): Flow<List<ActivityLog>> =
        activityLogDao.observeLogs(limit).map { list -> list.map { it.toDomain() } }

    suspend fun getReservations(): List<MealReservation> =
        reservationDao.getReservations().map { it.toDomain() }

    suspend fun replaceServerReservations(items: List<MealReservation>) {
        reservationDao.replaceServerReservations(items.map(ReservationEntity::fromDomain))
    }

    suspend fun getSchedulerState(): SchedulerStateModel {
        val current = schedulerStateDao.getState()
        if (current != null) return current.toDomain()
        val initial = SchedulerStateEntity()
        schedulerStateDao.upsertState(initial)
        return initial.toDomain()
    }

    suspend fun updateSchedulerState(
        lastReservedDate: String? = null,
        nextScheduledRunDate: String? = null,
        lastSuccessfulSync: String? = null,
        autoReserveEnabled: Boolean? = null,
        studentName: String? = null,
        establishmentName: String? = null,
        wilayaCode: String? = null,
        depotId: Int? = null,
        excludeSaturday: Boolean? = null
    ) {
        val existing = schedulerStateDao.getState() ?: SchedulerStateEntity()
        val updated = existing.copy(
            lastReservedDate = lastReservedDate ?: existing.lastReservedDate,
            nextScheduledRunDate = nextScheduledRunDate ?: existing.nextScheduledRunDate,
            lastSuccessfulSync = lastSuccessfulSync ?: existing.lastSuccessfulSync,
            autoReserveEnabled = autoReserveEnabled?.let { if (it) 1 else 0 } ?: existing.autoReserveEnabled,
            studentName = studentName ?: existing.studentName,
            establishmentName = establishmentName ?: existing.establishmentName,
            wilayaCode = wilayaCode ?: existing.wilayaCode,
            depotId = depotId ?: existing.depotId,
            excludeSaturday = excludeSaturday?.let { if (it) 1 else 0 } ?: existing.excludeSaturday
        )
        schedulerStateDao.upsertState(updated)
    }

    suspend fun insertActivityLog(log: ActivityLog) {
        activityLogDao.insert(ActivityLogEntity.fromDomain(log))
    }

    suspend fun getActivityLogs(limit: Int = 50): List<ActivityLog> =
        activityLogDao.getLogs(limit).map { it.toDomain() }

    suspend fun clearAllUserData() {
        reservationDao.deleteAll()
        activityLogDao.deleteAll()
        val existing = schedulerStateDao.getState() ?: SchedulerStateEntity()
        schedulerStateDao.upsertState(
            existing.copy(
                lastReservedDate = null,
                nextScheduledRunDate = null,
                lastSuccessfulSync = null,
                autoReserveEnabled = 0,
                studentName = null,
                establishmentName = null
            )
        )
    }
}
