package com.hazemdev.hazemtakl.data.repository

import com.hazemdev.hazemtakl.core.database.LocalDatabaseGateway
import com.hazemdev.hazemtakl.core.security.SecureStorageContract
import com.hazemdev.hazemtakl.data.model.AccommodationStatus
import com.hazemdev.hazemtakl.data.model.ActivityLog
import com.hazemdev.hazemtakl.data.model.AuthSession
import com.hazemdev.hazemtakl.data.model.BookingLocation
import com.hazemdev.hazemtakl.data.model.MealReservation
import com.hazemdev.hazemtakl.data.model.ReservationCheckResult
import com.hazemdev.hazemtakl.data.model.SchedulerStateModel
import com.hazemdev.hazemtakl.data.service.ProgresService
import kotlinx.coroutines.flow.Flow

class ReservationRepository(
    private val progresService: ProgresService,
    private val database: LocalDatabaseGateway,
    private val secureStorage: SecureStorageContract
) {
    fun observeReservations(): Flow<List<MealReservation>> = database.observeReservations()
    fun observeSchedulerState(): Flow<SchedulerStateModel> = database.observeSchedulerState()
    fun observeActivityLogs(limit: Int = 50): Flow<List<ActivityLog>> = database.observeActivityLogs(limit)
    fun observeBookingLocations(): Flow<List<BookingLocation>> = database.observeBookingLocations()

    suspend fun hasActiveSession(): Boolean = secureStorage.hasActiveCredentials()

    suspend fun login(matricule: String, password: String): AuthSession =
        progresService.login(matricule, password)

    suspend fun refreshSession(): AuthSession = progresService.refreshSession()

    suspend fun checkAndBook3Days(isAutomatic: Boolean = false): ReservationCheckResult =
        progresService.checkAndBook3Days(isAutomatic = isAutomatic)

    suspend fun reserveSingleMeal(
        dateReserve: String,
        mealType: com.hazemdev.hazemtakl.data.model.MealType
    ): ReservationCheckResult = progresService.reserveSingleMeal(dateReserve, mealType)

    suspend fun getCachedReservations(): List<MealReservation> = database.getReservations()

    suspend fun syncReservationsFromServer(): List<MealReservation> {
        val serverList = progresService.getExistingReservations()
        database.replaceServerReservations(serverList)
        return serverList
    }

    suspend fun getSchedulerState(): SchedulerStateModel = database.getSchedulerState()

    suspend fun refreshBookingLocations() = progresService.refreshBookingLocations()

    suspend fun selectBookingLocation(location: BookingLocation) {
        if (!location.isValid) {
            throw com.hazemdev.hazemtakl.core.errors.AppException.ValidationException(
                messageAr = "موقع الحجز المحدد غير صالح. يرجى اختيار موقع آخر.",
                messageEn = "Selected booking location is invalid. Please choose another location."
            )
        }
        val currentState = database.getSchedulerState()
        if (currentState.accommodationStatus != AccommodationStatus.RESIDENT && location.isResidence) {
            throw com.hazemdev.hazemtakl.core.errors.AppException.ValidationException(
                messageAr = "هذا الموقع مخصص للطلبة المقيمين بالإقامة الجامعية فقط.",
                messageEn = "This location is reserved for university residence students only."
            )
        }
        database.upsertBookingLocation(location)
        database.updateSchedulerState(
            wilayaCode = location.wilayaCode,
            depotId = location.depotId,
            depotName = location.name,
            residenceId = if (location.isResidence && location.isApproved) location.residenceId else null,
            residenceName = if (location.isResidence && location.isApproved) location.name else null
        )
    }

    suspend fun updateSettings(
        autoReserveEnabled: Boolean? = null,
        wilayaCode: String? = null,
        depotId: Int? = null,
        depotName: String? = null,
        excludeSaturday: Boolean? = null,
        accommodationStatus: AccommodationStatus? = null,
        residenceId: Int? = null,
        clearResidence: Boolean = false,
        residenceName: String? = null
    ) {
        val cleanWilaya = wilayaCode?.trim()?.takeIf { it.isNotEmpty() }
        val cleanDepotName = depotName?.trim()?.takeIf { it.isNotEmpty() }
        val cleanResName = residenceName?.trim()?.takeIf { it.isNotEmpty() }

        database.updateSchedulerState(
            autoReserveEnabled = autoReserveEnabled,
            wilayaCode = cleanWilaya,
            depotId = depotId,
            depotName = cleanDepotName,
            excludeSaturday = excludeSaturday,
            accommodationStatus = accommodationStatus,
            residenceId = residenceId,
            clearResidenceId = clearResidence,
            residenceName = cleanResName,
            clearResidenceName = clearResidence
        )

        if (cleanWilaya != null && depotId != null && depotId > 0) {
            val isRes = accommodationStatus == AccommodationStatus.RESIDENT
            database.upsertBookingLocation(
                BookingLocation(
                    depotId = depotId,
                    name = cleanDepotName ?: "#$depotId",
                    wilayaCode = cleanWilaya,
                    isResidence = isRes,
                    residenceId = if (isRes) residenceId else null,
                    source = "manual"
                )
            )
        }
    }

    suspend fun getActivityLogs(): List<ActivityLog> = database.getActivityLogs()

    suspend fun logout(clearAll: Boolean = false) =
        progresService.logout(clearDatabase = clearAll)
}
