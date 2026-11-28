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

data class MealReservation(
    val serverId: Int? = null,
    val dateReserve: String,
    val mealType: MealType,
    val mealNameAr: String,
    val mealNameFr: String? = null,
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
    val establishmentId: String? = null
) {
    val isExpired: Boolean
        get() {
            if (expirationIso.isNullOrBlank()) return false
            val exp = runCatching { Instant.parse(expirationIso) }.getOrNull() ?: return false
            return Instant.now().isAfter(exp.minusSeconds(120))
        }
}

data class StudentProfile(
    val uuid: String,
    val matricule: String,
    val fullName: String,
    val establishmentId: String? = null,
    val establishmentName: String? = null,
    val academicYear: String? = null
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
    val establishmentName: String? = null,
    val wilayaCode: String = "05",
    val depotId: Int = 51,
    val excludeSaturday: Boolean = false
)
