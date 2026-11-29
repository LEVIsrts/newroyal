package com.hazemdev.hazemtakl.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hazemdev.hazemtakl.background.SchedulerContract
import com.hazemdev.hazemtakl.core.errors.AppException
import com.hazemdev.hazemtakl.core.utils.DateUtilsDz
import com.hazemdev.hazemtakl.data.model.AccommodationStatus
import com.hazemdev.hazemtakl.data.model.ActivityLog
import com.hazemdev.hazemtakl.data.model.BookingLocation
import com.hazemdev.hazemtakl.data.model.CheckOutcome
import com.hazemdev.hazemtakl.data.model.DefaultResidencesCatalog
import com.hazemdev.hazemtakl.data.model.MealReservation
import com.hazemdev.hazemtakl.data.model.MealType
import com.hazemdev.hazemtakl.data.model.ReservationCheckResult
import com.hazemdev.hazemtakl.data.model.ReservationStatus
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
    val availableLocations: List<BookingLocation> = emptyList(),
    val selectedDate: String? = null,
    val selectedMeal: MealType? = null,
    val lastResult: ReservationCheckResult? = null,
    val isBusy: Boolean = false,
    val isSubmittingBooking: Boolean = false,
    val isLoadingLocations: Boolean = false,
    val errorMessage: String? = null,
    val bookingSuccessMessage: String? = null,
    val locationErrorMessage: String? = null
) {
    val windowDates: List<String>
        get() = DateUtilsDz.generateRolling3DayWindow(
            excludeSaturday = schedulerState.excludeSaturday
        )

    val effectiveSelectedDate: String?
        get() {
            val dates = windowDates
            if (dates.isEmpty()) return null
            return selectedDate?.takeIf { it in dates } ?: dates.first()
        }

    val isSelectedMealConfirmed: Boolean
        get() {
            val date = effectiveSelectedDate ?: return false
            val meal = selectedMeal ?: return false
            return reservations.any {
                it.dateReserve == date &&
                    it.mealType == meal &&
                    it.status == ReservationStatus.CONFIRMED
            }
        }

    val canConfirmBooking: Boolean
        get() = schedulerState.hasValidBookingLocation &&
            !effectiveSelectedDate.isNullOrBlank() &&
            selectedMeal != null &&
            !isSelectedMealConfirmed &&
            !isBusy &&
            !isSubmittingBooking

    val eligibleLocations: List<BookingLocation>
        get() {
            val status = schedulerState.accommodationStatus
            val activeResidenceId = schedulerState.residenceId
            val activeWilaya = schedulerState.wilayaCode
            val allowedIds = schedulerState.allowedDepotIds
            return availableLocations
                .filter { loc ->
                    val wilayaOk = activeWilaya.isNullOrBlank() || loc.wilayaCode == activeWilaya
                    val allowedOk = allowedIds.isEmpty() || loc.depotId in allowedIds
                    val eligibilityOk = when (status) {
                        AccommodationStatus.NON_RESIDENT -> !loc.isResidence
                        AccommodationStatus.UNSPECIFIED -> !loc.isResidence
                        AccommodationStatus.RESIDENT ->
                            !loc.isResidence ||
                                activeResidenceId == null ||
                                loc.residenceId == null ||
                                loc.residenceId == activeResidenceId ||
                                loc.isApproved ||
                                (allowedIds.isNotEmpty() && loc.depotId in allowedIds)
                    }
                    loc.isValid && loc.bookingEligibility && wilayaOk && allowedOk && eligibilityOk
                }
                .map { loc ->
                    val approvedForStudent = status == AccommodationStatus.RESIDENT &&
                        loc.isResidence &&
                        (loc.isApproved || loc.eligibleForAccommodation == true ||
                            (activeResidenceId != null && loc.residenceId == activeResidenceId))
                    loc.copy(isApproved = approvedForStudent)
                }
                .sortedWith(
                    compareByDescending<BookingLocation> { it.isApproved }
                        .thenByDescending { !it.isResidence }
                        .thenBy { it.depotId }
                )
        }

    val dropdownLocations: List<BookingLocation>
        get() = if (schedulerState.accommodationStatus == AccommodationStatus.NON_RESIDENT) {
            eligibleLocations
        } else {
            DefaultResidencesCatalog.mergeWith(
                liveLocations = eligibleLocations,
                wilayaFilter = schedulerState.wilayaCode
            )
        }
}

private data class TransientUiState(
    val selectedDate: String? = null,
    val selectedMeal: MealType? = null,
    val isBusy: Boolean = false,
    val isSubmittingBooking: Boolean = false,
    val isLoadingLocations: Boolean = false,
    val errorMessage: String? = null,
    val bookingSuccessMessage: String? = null,
    val locationErrorMessage: String? = null,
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
        repository.observeBookingLocations(),
        transientState
    ) { reservations, scheduler, logs, locations, transient ->
        ReservationDashboardUiState(
            isLoading = false,
            reservations = reservations,
            schedulerState = scheduler,
            activityLogs = logs,
            availableLocations = locations,
            selectedDate = transient.selectedDate,
            selectedMeal = transient.selectedMeal,
            lastResult = transient.lastResult,
            isBusy = transient.isBusy,
            isSubmittingBooking = transient.isSubmittingBooking,
            isLoadingLocations = transient.isLoadingLocations,
            errorMessage = transient.errorMessage,
            bookingSuccessMessage = transient.bookingSuccessMessage,
            locationErrorMessage = transient.locationErrorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ReservationDashboardUiState()
    )

    fun selectDate(date: String) {
        transientState.value = transientState.value.copy(
            selectedDate = date,
            errorMessage = null,
            bookingSuccessMessage = null
        )
    }

    fun selectMeal(meal: MealType) {
        val current = transientState.value.selectedMeal
        transientState.value = transientState.value.copy(
            selectedMeal = if (current == meal) null else meal,
            errorMessage = null,
            bookingSuccessMessage = null
        )
    }

    fun confirmSingleReservation(langCode: String) {
        val snapshot = uiState.value
        if (snapshot.isSubmittingBooking || snapshot.isBusy) return
        val date = snapshot.effectiveSelectedDate
        val meal = snapshot.selectedMeal
        if (!snapshot.schedulerState.hasValidBookingLocation || date.isNullOrBlank() || meal == null) {
            transientState.value = transientState.value.copy(
                errorMessage = if (langCode == "ar") {
                    "يرجى اختيار مكان الحجز والتاريخ والوجبة أولاً"
                } else {
                    "Please select a valid booking location, date, and meal first"
                },
                bookingSuccessMessage = null
            )
            return
        }
        if (snapshot.isSelectedMealConfirmed) {
            transientState.value = transientState.value.copy(
                errorMessage = if (langCode == "ar") {
                    "هذه الوجبة محجوزة ومؤكدة مسبقاً لهذا التاريخ"
                } else {
                    "This meal is already confirmed for the selected date"
                },
                bookingSuccessMessage = null
            )
            return
        }

        viewModelScope.launch {
            transientState.value = transientState.value.copy(
                isSubmittingBooking = true,
                errorMessage = null,
                bookingSuccessMessage = null
            )
            try {
                val result = repository.reserveSingleMeal(dateReserve = date, mealType = meal)
                val successMsg = when (result.outcome) {
                    CheckOutcome.SUCCESS -> if (langCode == "ar") {
                        "تم تأكيد حجز ${meal.labelAr} ليوم $date بنجاح لدى منصة ONOU"
                    } else {
                        "${meal.labelEn} reservation confirmed for $date"
                    }
                    CheckOutcome.ALREADY_UP_TO_DATE -> if (langCode == "ar") {
                        "وجبة ${meal.labelAr} ليوم $date مؤكدة مسبقاً على الخادم"
                    } else {
                        "${meal.labelEn} for $date is already confirmed on the server"
                    }
                    else -> null
                }
                transientState.value = transientState.value.copy(
                    isSubmittingBooking = false,
                    lastResult = result,
                    bookingSuccessMessage = successMsg,
                    errorMessage = if (successMsg == null) {
                        result.errorMessage ?: if (langCode == "ar") {
                            "تعذر تأكيد الحجز لدى منصة ONOU"
                        } else {
                            "Could not confirm reservation with ONOU"
                        }
                    } else null
                )
            } catch (e: AppException) {
                transientState.value = transientState.value.copy(
                    isSubmittingBooking = false,
                    bookingSuccessMessage = null,
                    errorMessage = e.localizedMessage(langCode)
                )
            } catch (e: Exception) {
                transientState.value = transientState.value.copy(
                    isSubmittingBooking = false,
                    bookingSuccessMessage = null,
                    errorMessage = e.localizedMessage ?: e.toString()
                )
            }
        }
    }

    fun checkAndBook3Days(langCode: String) {
        if (transientState.value.isBusy || transientState.value.isSubmittingBooking) return
        viewModelScope.launch {
            transientState.value = transientState.value.copy(
                isBusy = true,
                errorMessage = null,
                bookingSuccessMessage = null
            )
            try {
                val result = repository.checkAndBook3Days(isAutomatic = false)
                val successMsg = when (result.outcome) {
                    CheckOutcome.SUCCESS -> if (langCode == "ar") {
                        "تم فحص وتأكيد جميع وجبات نافذة الـ 3 أيام بنجاح"
                    } else {
                        "3-day meal reservations verified and confirmed"
                    }
                    CheckOutcome.ALREADY_UP_TO_DATE -> if (langCode == "ar") {
                        "جميع وجبات نافذة الـ 3 أيام مؤكدة مسبقاً"
                    } else {
                        "All 3-day window meals are already confirmed"
                    }
                    else -> null
                }
                transientState.value = transientState.value.copy(
                    isBusy = false,
                    bookingSuccessMessage = successMsg,
                    errorMessage = result.errorMessage,
                    lastResult = result
                )
            } catch (e: AppException) {
                transientState.value = transientState.value.copy(
                    isBusy = false,
                    bookingSuccessMessage = null,
                    errorMessage = e.localizedMessage(langCode)
                )
            } catch (e: Exception) {
                transientState.value = transientState.value.copy(
                    isBusy = false,
                    bookingSuccessMessage = null,
                    errorMessage = e.localizedMessage ?: e.toString()
                )
            }
        }
    }

    fun syncFromServer(langCode: String) {
        if (transientState.value.isBusy || transientState.value.isSubmittingBooking) return
        viewModelScope.launch {
            transientState.value = transientState.value.copy(
                isBusy = true,
                errorMessage = null,
                bookingSuccessMessage = null
            )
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

    fun cancelReservation(reservationId: Int, langCode: String) {
        if (transientState.value.isBusy || transientState.value.isSubmittingBooking) return
        viewModelScope.launch {
            transientState.value = transientState.value.copy(
                isBusy = true,
                errorMessage = null,
                bookingSuccessMessage = null
            )
            try {
                val res = repository.cancelReservation(reservationId)
                transientState.value = transientState.value.copy(
                    isBusy = false,
                    bookingSuccessMessage = if (res.accepted) res.message else null,
                    errorMessage = if (!res.accepted) res.message else null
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

    fun refreshBookingLocations(langCode: String) {
        if (transientState.value.isLoadingLocations) return
        viewModelScope.launch {
            transientState.value = transientState.value.copy(
                isLoadingLocations = true,
                locationErrorMessage = null
            )
            try {
                repository.refreshBookingLocations()
                transientState.value = transientState.value.copy(
                    isLoadingLocations = false,
                    locationErrorMessage = null
                )
            } catch (e: AppException) {
                transientState.value = transientState.value.copy(
                    isLoadingLocations = false,
                    locationErrorMessage = e.localizedMessage(langCode)
                )
            } catch (e: Exception) {
                transientState.value = transientState.value.copy(
                    isLoadingLocations = false,
                    locationErrorMessage = e.localizedMessage ?: e.toString()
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

    fun selectLocation(location: BookingLocation, langCode: String = "ar", onConfirmed: (() -> Unit)? = null) {
        viewModelScope.launch {
            try {
                repository.selectBookingLocation(location)
                transientState.value = transientState.value.copy(
                    locationErrorMessage = null,
                    errorMessage = null,
                    bookingSuccessMessage = null
                )
                onConfirmed?.invoke()
            } catch (e: AppException) {
                transientState.value = transientState.value.copy(
                    locationErrorMessage = e.localizedMessage(langCode),
                    errorMessage = e.localizedMessage(langCode)
                )
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: e.toString()
                transientState.value = transientState.value.copy(
                    locationErrorMessage = msg,
                    errorMessage = msg
                )
            }
        }
    }

    fun updateSettings(
        wilayaCode: String? = null,
        depotId: Int? = null,
        depotName: String? = null,
        excludeSaturday: Boolean? = null,
        accommodationStatus: AccommodationStatus? = null,
        residenceId: Int? = null,
        clearResidence: Boolean = false,
        residenceName: String? = null
    ) {
        viewModelScope.launch {
            repository.updateSettings(
                wilayaCode = wilayaCode,
                depotId = depotId,
                depotName = depotName,
                excludeSaturday = excludeSaturday,
                accommodationStatus = accommodationStatus,
                residenceId = residenceId,
                clearResidence = clearResidence,
                residenceName = residenceName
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
