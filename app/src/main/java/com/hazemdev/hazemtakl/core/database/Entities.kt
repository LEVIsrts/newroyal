package com.hazemdev.hazemtakl.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.hazemdev.hazemtakl.data.model.AccommodationStatus
import com.hazemdev.hazemtakl.data.model.ActivityLog
import com.hazemdev.hazemtakl.data.model.BookingLocation
import com.hazemdev.hazemtakl.data.model.MealReservation
import com.hazemdev.hazemtakl.data.model.MealType
import com.hazemdev.hazemtakl.data.model.ReservationStatus
import com.hazemdev.hazemtakl.data.model.SchedulerStateModel

@Entity(
    tableName = "reservations",
    indices = [Index(value = ["date_reserve", "meal_type"], unique = true)]
)
data class ReservationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "server_id") val serverId: Int? = null,
    @ColumnInfo(name = "date_reserve") val dateReserve: String,
    @ColumnInfo(name = "meal_type") val mealType: Int,
    @ColumnInfo(name = "meal_name_ar") val mealNameAr: String,
    @ColumnInfo(name = "meal_name_fr") val mealNameFr: String? = null,
    @ColumnInfo(name = "depot_id") val depotId: Int? = null,
    @ColumnInfo(name = "depot_name") val depotName: String? = null,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "verified_at") val verifiedAt: String,
    @ColumnInfo(name = "error_message") val errorMessage: String? = null
) {
    fun toDomain(): MealReservation = MealReservation(
        serverId = serverId,
        dateReserve = dateReserve,
        mealType = MealType.fromServer(menuType = mealType),
        mealNameAr = mealNameAr,
        mealNameFr = mealNameFr,
        depotId = depotId,
        depotName = depotName,
        status = ReservationStatus.fromString(status),
        verifiedAt = verifiedAt,
        errorMessage = errorMessage
    )

    companion object {
        fun fromDomain(item: MealReservation): ReservationEntity = ReservationEntity(
            serverId = item.serverId,
            dateReserve = item.dateReserve,
            mealType = item.mealType.id,
            mealNameAr = item.mealNameAr,
            mealNameFr = item.mealNameFr,
            depotId = item.depotId,
            depotName = item.depotName,
            status = item.status.key,
            verifiedAt = item.verifiedAt,
            errorMessage = item.errorMessage
        )
    }
}

@Entity(tableName = "scheduler_state")
data class SchedulerStateEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "last_reserved_date") val lastReservedDate: String? = null,
    @ColumnInfo(name = "next_scheduled_run_date") val nextScheduledRunDate: String? = null,
    @ColumnInfo(name = "last_successful_sync") val lastSuccessfulSync: String? = null,
    @ColumnInfo(name = "auto_reserve_enabled") val autoReserveEnabled: Int = 0,
    @ColumnInfo(name = "student_name") val studentName: String? = null,
    @ColumnInfo(name = "student_matricule") val studentMatricule: String? = null,
    @ColumnInfo(name = "establishment_name") val establishmentName: String? = null,
    @ColumnInfo(name = "wilaya_code") val wilayaCode: String? = null,
    @ColumnInfo(name = "depot_id") val depotId: Int? = null,
    @ColumnInfo(name = "depot_name") val depotName: String? = null,
    @ColumnInfo(name = "exclude_saturday") val excludeSaturday: Int = 0,
    @ColumnInfo(name = "accommodation_status") val accommodationStatus: String = AccommodationStatus.UNSPECIFIED.key,
    @ColumnInfo(name = "residence_id") val residenceId: Int? = null,
    @ColumnInfo(name = "residence_name") val residenceName: String? = null,
    @ColumnInfo(name = "allowed_depot_ids") val allowedDepotIdsRaw: String? = null
) {
    fun toDomain(): SchedulerStateModel = SchedulerStateModel(
        lastReservedDate = lastReservedDate,
        nextScheduledRunDate = nextScheduledRunDate,
        lastSuccessfulSync = lastSuccessfulSync,
        autoReserveEnabled = autoReserveEnabled == 1,
        studentName = studentName,
        studentMatricule = studentMatricule,
        establishmentName = establishmentName,
        wilayaCode = wilayaCode,
        depotId = depotId,
        depotName = depotName,
        excludeSaturday = excludeSaturday == 1,
        accommodationStatus = AccommodationStatus.fromKey(accommodationStatus),
        residenceId = residenceId,
        residenceName = residenceName,
        allowedDepotIds = allowedDepotIdsRaw
            ?.split(',')
            ?.mapNotNull { it.trim().toIntOrNull()?.takeIf { id -> id > 0 } }
            ?.distinct()
            ?: emptyList()
    )
}

@Entity(
    tableName = "booking_locations",
    indices = [Index(value = ["depot_id", "wilaya_code"], unique = true)]
)
data class BookingLocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "depot_id") val depotId: Int,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "name_fr") val nameFr: String? = null,
    @ColumnInfo(name = "wilaya_code") val wilayaCode: String,
    @ColumnInfo(name = "is_residence") val isResidence: Int = 0,
    @ColumnInfo(name = "residence_id") val residenceId: Int? = null,
    @ColumnInfo(name = "is_approved") val isApproved: Int = 0,
    @ColumnInfo(name = "eligible_for_accommodation") val eligibleForAccommodation: Int? = null,
    @ColumnInfo(name = "booking_eligibility") val bookingEligibility: Int = 1,
    @ColumnInfo(name = "source") val source: String = "manual"
) {
    fun toDomain(): BookingLocation = BookingLocation(
        id = id,
        depotId = depotId,
        name = name,
        nameFr = nameFr,
        wilayaCode = wilayaCode,
        isResidence = isResidence == 1,
        residenceId = residenceId,
        isApproved = isApproved == 1,
        eligibleForAccommodation = eligibleForAccommodation?.let { it == 1 },
        bookingEligibility = bookingEligibility == 1,
        source = source
    )

    companion object {
        fun fromDomain(loc: BookingLocation): BookingLocationEntity = BookingLocationEntity(
            depotId = loc.depotId,
            name = loc.name,
            nameFr = loc.nameFr,
            wilayaCode = loc.wilayaCode,
            isResidence = if (loc.isResidence) 1 else 0,
            residenceId = loc.residenceId,
            isApproved = if (loc.isApproved) 1 else 0,
            eligibleForAccommodation = loc.eligibleForAccommodation?.let { if (it) 1 else 0 },
            bookingEligibility = if (loc.bookingEligibility) 1 else 0,
            source = loc.source
        )
    }
}

@Entity(tableName = "activity_logs")
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "action_type") val actionType: String,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "details") val details: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: String
) {
    fun toDomain(): ActivityLog = ActivityLog(
        id = id,
        actionType = actionType,
        status = status,
        title = title,
        details = details,
        createdAt = createdAt
    )

    companion object {
        fun fromDomain(log: ActivityLog): ActivityLogEntity = ActivityLogEntity(
            actionType = log.actionType,
            status = log.status,
            title = log.title,
            details = log.details,
            createdAt = log.createdAt
        )
    }
}
