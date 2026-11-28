package com.hazemdev.hazemtakl.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hazemdev.hazemtakl.background.SchedulerContract
import com.hazemdev.hazemtakl.core.errors.AppException
import com.hazemdev.hazemtakl.data.model.ActivityLog
import com.hazemdev.hazemtakl.data.model.MealReservation
import com.hazemdev.hazemtakl.data.model.ReservationCheckResult
import com.hazemdev.hazemtakl.data.model.SchedulerStateModel
import com.hazemdev.hazemtakl.data.repository.ReservationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReservationDashboardUiState(
    val isLoading: Boolean = true,
    val reservations: List<MealReservation> = emptyList(),
    val schedulerState: SchedulerStateModel = SchedulerStateModel(),
    val activityLogs: List<ActivityLog> = emptyList(),
    val lastResult: ReservationCheckResult? = null,
    val isBusy: Boolean = false,
    val errorMessage: String? = null
)

private data class TransientUiState(
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val lastResult: ReservationCheckResult? = null
)

class ReservationViewModel(
    private val repository: ReservationRepository,
    private val schedulerService: SchedulerContract
) : ViewModel() {

    private val transientState = MutableStateFlow(TransientUiState())

    val uiState: StateFlow<ReservationDashboardUiState> = combine(
        repository.observeReservations(),
        repository.observeSchedulerState(),
        repository.observeActivityLogs(50),
        transientState
    ) { reservations, scheduler, logs, transient ->
        ReservationDashboardUiState(
            isLoading = false,
            reservations = reservations,
            schedulerState = scheduler,
            activityLogs = logs,
            lastResult = transient.lastResult,
            isBusy = transient.isBusy,
            errorMessage = transient.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ReservationDashboardUiState()
    )

    fun checkAndBook3Days(langCode: String) {
        if (transientState.value.isBusy) return
        viewModelScope.launch {
            transientState.value = transientState.value.copy(isBusy = true, errorMessage = null)
            try {
                val result = repository.checkAndBook3Days(isAutomatic = false)
                transientState.value = TransientUiState(
                    isBusy = false,
                    errorMessage = result.errorMessage,
                    lastResult = result
                )
            } catch (e: AppException) {
                transientState.value = transientState.value.copy(
                    isBusy = false,
                    errorMessage = e.localizedMessage(langCode)
                )
            } catch (e: Exception) {
                transientState.value = transientState.value.copy(
                    isBusy = false,
                    errorMessage = e.localizedMessage ?: e.toString()
                )
            }
        }
    }

    fun syncFromServer(langCode: String) {
        if (transientState.value.isBusy) return
        viewModelScope.launch {
            transientState.value = transientState.value.copy(isBusy = true, errorMessage = null)
            try {
                repository.syncReservationsFromServer()
                transientState.value = transientState.value.copy(isBusy = false, errorMessage = null)
            } catch (e: AppException) {
                transientState.value = transientState.value.copy(
                    isBusy = false,
                    errorMessage = e.localizedMessage(langCode)
                )
            } catch (e: Exception) {
                transientState.value = transientState.value.copy(
                    isBusy = false,
                    errorMessage = e.localizedMessage ?: e.toString()
                )
            }
        }
    }

    fun toggleAutoReserve(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings(autoReserveEnabled = enabled)
            if (enabled) {
                schedulerService.schedulePeriodicSync()
            } else {
                schedulerService.cancelPeriodicSync()
            }
        }
    }

    fun updateSettings(
        wilayaCode: String? = null,
        depotId: Int? = null,
        excludeSaturday: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.updateSettings(
                wilayaCode = wilayaCode,
                depotId = depotId,
                excludeSaturday = excludeSaturday
            )
        }
    }

    class Factory(
        private val repository: ReservationRepository,
        private val schedulerService: SchedulerContract
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReservationViewModel(repository, schedulerService) as T
        }
    }
}
