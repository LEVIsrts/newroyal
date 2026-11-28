package com.hazemdev.hazemtakl.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.hazemdev.hazemtakl.data.model.AccommodationStatus
import com.hazemdev.hazemtakl.data.model.ActivityLog
import com.hazemdev.hazemtakl.data.model.BookingLocation
import com.hazemdev.hazemtakl.data.model.MealReservation
import com.hazemdev.hazemtakl.data.model.SchedulerStateModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Database(
    entities = [
        ReservationEntity::class,
        SchedulerStateEntity::class,
        ActivityLogEntity::class,
        BookingLocationEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class HazemDatabase : RoomDatabase() {
    abstract fun reservationDao(): ReservationDao
    abstract fun schedulerStateDao(): SchedulerStateDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun bookingLocationDao(): BookingLocationDao

    companion object {
        @Volatile
        private var INSTANCE: HazemDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE reservations ADD COLUMN depot_id INTEGER")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS scheduler_state_new (
                        id INTEGER NOT NULL PRIMARY KEY,
                        last_reserved_date TEXT,
                        next_scheduled_run_date TEXT,
                        last_successful_sync TEXT,
                        auto_reserve_enabled INTEGER NOT NULL DEFAULT 0,
                        student_name TEXT,
                        student_matricule TEXT,
                        establishment_name TEXT,
                        wilaya_code TEXT,
                        depot_id INTEGER,
                        depot_name TEXT,
                        exclude_saturday INTEGER NOT NULL DEFAULT 0,
                        accommodation_status TEXT NOT NULL DEFAULT 'UNSPECIFIED',
                        residence_id INTEGER,
                        residence_name TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO scheduler_state_new (
                        id, last_reserved_date, next_scheduled_run_date, last_successful_sync,
                        auto_reserve_enabled, student_name, establishment_name,
                        wilaya_code, depot_id, exclude_saturday
                    )
                    SELECT
                        id, last_reserved_date, next_scheduled_run_date, last_successful_sync,
                        auto_reserve_enabled, student_name, establishment_name,
                        wilaya_code, depot_id, exclude_saturday
                    FROM scheduler_state
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE scheduler_state")
                db.execSQL("ALTER TABLE scheduler_state_new RENAME TO scheduler_state")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS booking_locations (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        depot_id INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        wilaya_code TEXT NOT NULL,
                        is_residence INTEGER NOT NULL DEFAULT 0,
                        residence_id INTEGER,
                        source TEXT NOT NULL DEFAULT 'manual'
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_booking_locations_depot_id_wilaya_code ON booking_locations (depot_id, wilaya_code)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE booking_locations ADD COLUMN is_approved INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE booking_locations ADD COLUMN name_fr TEXT")
                db.execSQL("ALTER TABLE booking_locations ADD COLUMN eligible_for_accommodation INTEGER")
                db.execSQL("ALTER TABLE booking_locations ADD COLUMN booking_eligibility INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE scheduler_state ADD COLUMN allowed_depot_ids TEXT")
            }
        }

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
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        db.execSQL(
                            """
                            INSERT OR IGNORE INTO scheduler_state (
                                id, auto_reserve_enabled, exclude_saturday, accommodation_status
                            ) VALUES (1, 0, 0, 'UNSPECIFIED')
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
    private val bookingLocationDao = db.bookingLocationDao()

    fun observeReservations(): Flow<List<MealReservation>> =
        reservationDao.observeReservations().map { list -> list.map { it.toDomain() } }

    fun observeSchedulerState(): Flow<SchedulerStateModel> =
        schedulerStateDao.observeState().map { it?.toDomain() ?: SchedulerStateModel() }

    fun observeActivityLogs(limit: Int = 50): Flow<List<ActivityLog>> =
        activityLogDao.observeLogs(limit).map { list -> list.map { it.toDomain() } }

    fun observeBookingLocations(): Flow<List<BookingLocation>> =
        bookingLocationDao.observeLocations().map { list -> list.map { it.toDomain() } }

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
        studentMatricule: String? = null,
        establishmentName: String? = null,
        wilayaCode: String? = null,
        depotId: Int? = null,
        depotName: String? = null,
        excludeSaturday: Boolean? = null,
        accommodationStatus: AccommodationStatus? = null,
        residenceId: Int? = null,
        clearResidenceId: Boolean = false,
        residenceName: String? = null,
        clearResidenceName: Boolean = false,
        allowedDepotIds: List<Int>? = null
    ) {
        val existing = schedulerStateDao.getState() ?: SchedulerStateEntity()
        val updated = existing.copy(
            lastReservedDate = lastReservedDate ?: existing.lastReservedDate,
            nextScheduledRunDate = nextScheduledRunDate ?: existing.nextScheduledRunDate,
            lastSuccessfulSync = lastSuccessfulSync ?: existing.lastSuccessfulSync,
            autoReserveEnabled = autoReserveEnabled?.let { if (it) 1 else 0 } ?: existing.autoReserveEnabled,
            studentName = studentName ?: existing.studentName,
            studentMatricule = studentMatricule ?: existing.studentMatricule,
            establishmentName = establishmentName ?: existing.establishmentName,
            wilayaCode = wilayaCode ?: existing.wilayaCode,
            depotId = depotId ?: existing.depotId,
            depotName = depotName ?: existing.depotName,
            excludeSaturday = excludeSaturday?.let { if (it) 1 else 0 } ?: existing.excludeSaturday,
            accommodationStatus = accommodationStatus?.key ?: existing.accommodationStatus,
            residenceId = if (clearResidenceId) null else (residenceId ?: existing.residenceId),
            residenceName = if (clearResidenceName) null else (residenceName ?: existing.residenceName),
            allowedDepotIdsRaw = allowedDepotIds?.let { list ->
                list.filter { it > 0 }.distinct().joinToString(",")
            } ?: existing.allowedDepotIdsRaw
        )
        schedulerStateDao.upsertState(updated)
    }

    suspend fun getBookingLocations(): List<BookingLocation> =
        bookingLocationDao.getLocations().map { it.toDomain() }

    suspend fun upsertBookingLocation(location: BookingLocation) {
        bookingLocationDao.upsertLocation(BookingLocationEntity.fromDomain(location))
    }

    suspend fun upsertBookingLocations(locations: List<BookingLocation>) {
        if (locations.isNotEmpty()) {
            bookingLocationDao.upsertAll(locations.map(BookingLocationEntity::fromDomain))
        }
    }

    suspend fun insertActivityLog(log: ActivityLog) {
        activityLogDao.insert(ActivityLogEntity.fromDomain(log))
    }

    suspend fun getActivityLogs(limit: Int = 50): List<ActivityLog> =
        activityLogDao.getLogs(limit).map { it.toDomain() }

    suspend fun clearAllUserData() {
        reservationDao.deleteAll()
        activityLogDao.deleteAll()
        bookingLocationDao.deleteAll()
        schedulerStateDao.upsertState(SchedulerStateEntity())
    }
}
