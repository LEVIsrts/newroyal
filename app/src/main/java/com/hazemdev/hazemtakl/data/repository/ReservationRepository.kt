package com.hazemdev.hazemtakl.data.repository

import com.hazemdev.hazemtakl.core.database.LocalDatabaseGateway
import com.hazemdev.hazemtakl.core.security.SecureStorageContract
import com.hazemdev.hazemtakl.data.model.ActivityLog
import com.hazemdev.hazemtakl.data.model.AuthSession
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

    suspend fun hasActiveSession(): Boolean = secureStorage.hasActiveCredentials()

    suspend fun login(matricule: String, password: String): AuthSession =
        progresService.login(matricule, password)

    suspend fun refreshSession(): AuthSession = progresService.refreshSession()

    suspend fun checkAndBook3Days(isAutomatic: Boolean = false): ReservationCheckResult =
        progresService.checkAndBook3Days(isAutomatic = isAutomatic)

    suspend fun getCachedReservations(): List<MealReservation> = database.getReservations()

    suspend fun syncReservationsFromServer(): List<MealReservation> {
        val serverList = progresService.getExistingReservations()
        database.replaceServerReservations(serverList)
        return serverList
    }

    suspend fun getSchedulerState(): SchedulerStateModel = database.getSchedulerState()

    suspend fun updateSettings(
        autoReserveEnabled: Boolean? = null,
        wilayaCode: String? = null,
        depotId: Int? = null,
        excludeSaturday: Boolean? = null
    ) {
        database.updateSchedulerState(
            autoReserveEnabled = autoReserveEnabled,
            wilayaCode = wilayaCode,
            depotId = depotId,
            excludeSaturday = excludeSaturday
        )
    }

    suspend fun getActivityLogs(): List<ActivityLog> = database.getActivityLogs()

    suspend fun logout(clearAll: Boolean = false) =
        progresService.logout(clearDatabase = clearAll)
}
