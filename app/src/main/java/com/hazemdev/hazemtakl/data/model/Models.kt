package com.hazemdev.hazemtakl.data.model

import java.time.Instant

enum class MealType(
    val id: Int,
    val labelAr: String,
    val labelEn: String
) {
    BREAKFAST(1, "فطور الصباح", "Breakfast"),
    LUNCH(2, "الغداء", "Lunch"),
    DINNER(3, "العشاء", "Dinner");

    companion object {
        fun fromServer(menuType: Int? = null, mealTypeAr: String? = null): MealType {
            when (menuType) {
                1 -> return BREAKFAST
                2 -> return LUNCH
                3 -> return DINNER
            }
            val ar = mealTypeAr.orEmpty()
            return when {
                ar.contains("فطور") -> BREAKFAST
                ar.contains("غداء") -> LUNCH
                ar.contains("عشاء") -> DINNER
                else -> LUNCH
            }
        }
    }
}

enum class ReservationStatus(val key: String) {
    CONFIRMED("confirmed"),
    FAILED("failed"),
    INELIGIBLE("ineligible"),
    PENDING("pending");

    companion object {
        fun fromString(value: String): ReservationStatus =
            entries.firstOrNull { it.key == value || it.name.equals(value, ignoreCase = true) }
                ?: PENDING
    }
}

enum class AccommodationStatus(val key: String) {
    UNSPECIFIED("UNSPECIFIED"),
    NON_RESIDENT("NON_RESIDENT"),
    RESIDENT("RESIDENT");

    companion object {
        fun fromKey(key: String?): AccommodationStatus =
            entries.firstOrNull { it.key == key } ?: UNSPECIFIED
    }
}

data class BookingLocation(
    val id: Long = 0,
    val depotId: Int,
    val name: String,
    val nameFr: String? = null,
    val wilayaCode: String,
    val isResidence: Boolean = false,
    val residenceId: Int? = null,
    val isApproved: Boolean = false,
    val eligibleForAccommodation: Boolean? = null,
    val bookingEligibility: Boolean = true,
    val source: String = "manual"
) {
    val isValid: Boolean
        get() = depotId > 0 && wilayaCode.isNotBlank() && (name.isNotBlank() || !nameFr.isNullOrBlank())

    fun displayName(langCode: String): String =
        if (langCode == "en" && !nameFr.isNullOrBlank()) nameFr else name.ifBlank { nameFr.orEmpty() }
}

data class BookingLocationsFetchResult(
    val accommodationStatus: AccommodationStatus = AccommodationStatus.UNSPECIFIED,
    val residenceId: Int? = null,
    val residenceName: String? = null,
    val wilayaCode: String? = null,
    val locations: List<BookingLocation> = emptyList()
)

data class MealReservation(
    val serverId: Int? = null,
    val dateReserve: String,
    val mealType: MealType,
    val mealNameAr: String,
    val mealNameFr: String? = null,
    val depotId: Int? = null,
    val depotName: String? = null,
    val status: ReservationStatus,
    val verifiedAt: String,
    val errorMessage: String? = null
)

data class AuthSession(
    val matricule: String,
    val uuid: String,
    val progresToken: String,
    val onouToken: String? = null,
    val expirationIso: String? = null,
    val establishmentId: String? = null,
    val wilayaCode: String? = null,
    val accommodationStatus: AccommodationStatus = AccommodationStatus.UNSPECIFIED,
    val residenceId: Int? = null,
    val residenceName: String? = null,
    val discoveredLocations: List<BookingLocation> = emptyList()
) {
    val isExpired: Boolean
        get() {
            if (expirationIso.isNullOrBlank()) return false
            val exp = runCatching { Instant.parse(expirationIso) }.getOrNull() ?: return false
            return Instant.now().isAfter(exp.minusSeconds(120))
        }
}

data class OnouSessionResult(
    val token: String,
    val accommodationStatus: AccommodationStatus = AccommodationStatus.UNSPECIFIED,
    val residenceId: Int? = null,
    val residenceName: String? = null,
    val discoveredLocations: List<BookingLocation> = emptyList()
)

data class StudentProfile(
    val uuid: String,
    val matricule: String,
    val fullName: String,
    val nameFr: String? = null,
    val wilaya: String? = null,
    val establishmentId: String? = null,
    val establishmentName: String? = null,
    val academicYear: String? = null,
    val eligibleForAccommodation: Boolean? = null,
    val allowedDepotIds: List<Int> = emptyList()
)

data class ActivityLog(
    val id: Long? = null,
    val actionType: String,
    val status: String,
    val title: String,
    val details: String? = null,
    val createdAt: String
)

enum class CheckOutcome {
    SUCCESS,
    PARTIAL_SUCCESS,
    ALREADY_UP_TO_DATE,
    FAILURE
}

data class DateReservationSummary(
    val date: String,
    val breakfastConfirmed: Boolean,
    val lunchConfirmed: Boolean,
    val dinnerConfirmed: Boolean,
    val errorMessage: String? = null
) {
    val confirmedCount: Int
        get() = (if (breakfastConfirmed) 1 else 0) +
            (if (lunchConfirmed) 1 else 0) +
            (if (dinnerConfirmed) 1 else 0)

    val isFullyConfirmed: Boolean
        get() = breakfastConfirmed && lunchConfirmed && dinnerConfirmed
}

data class ReservationCheckResult(
    val outcome: CheckOutcome,
    val targetWindowDates: List<String>,
    val dateSummaries: List<DateReservationSummary>,
    val verifiedServerReservations: List<MealReservation>,
    val requestedCount: Int,
    val confirmedCount: Int,
    val lastReservedDate: String? = null,
    val nextScheduledRunDate: String? = null,
    val verifiedAt: String,
    val errorMessage: String? = null
)

data class SchedulerStateModel(
    val lastReservedDate: String? = null,
    val nextScheduledRunDate: String? = null,
    val lastSuccessfulSync: String? = null,
    val autoReserveEnabled: Boolean = false,
    val studentName: String? = null,
    val studentMatricule: String? = null,
    val establishmentName: String? = null,
    val wilayaCode: String? = null,
    val depotId: Int? = null,
    val depotName: String? = null,
    val excludeSaturday: Boolean = false,
    val accommodationStatus: AccommodationStatus = AccommodationStatus.UNSPECIFIED,
    val residenceId: Int? = null,
    val residenceName: String? = null,
    val allowedDepotIds: List<Int> = emptyList()
) {
    val hasValidBookingLocation: Boolean
        get() = !wilayaCode.isNullOrBlank() && (depotId != null && depotId > 0)

    val effectiveResidenceParam: Int
        get() = if (accommodationStatus == AccommodationStatus.RESIDENT && (residenceId ?: 0) > 0) {
            residenceId!!
        } else {
            0
        }
}
