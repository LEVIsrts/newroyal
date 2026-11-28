package com.hazemdev.hazemtakl.data.service

import com.hazemdev.hazemtakl.core.database.LocalDatabaseGateway
import com.hazemdev.hazemtakl.core.errors.AppException
import com.hazemdev.hazemtakl.core.network.ConnectivityChecker
import com.hazemdev.hazemtakl.core.security.SecureStorageContract
import com.hazemdev.hazemtakl.core.utils.DateUtilsDz
import com.hazemdev.hazemtakl.data.model.ActivityLog
import com.hazemdev.hazemtakl.data.model.AuthSession
import com.hazemdev.hazemtakl.data.model.CheckOutcome
import com.hazemdev.hazemtakl.data.model.DateReservationSummary
import com.hazemdev.hazemtakl.data.model.MealReservation
import com.hazemdev.hazemtakl.data.model.MealType
import com.hazemdev.hazemtakl.data.model.ReservationCheckResult
import com.hazemdev.hazemtakl.data.model.StudentProfile
import com.hazemdev.hazemtakl.data.remote.ProgresDataSource

class ProgresService(
    private val dataSource: ProgresDataSource,
    private val secureStorage: SecureStorageContract,
    private val database: LocalDatabaseGateway,
    private val connectivity: ConnectivityChecker
) {
    private fun ensureConnected() {
        if (!connectivity.hasNetworkConnection()) {
            throw AppException.NoInternetException()
        }
    }

    suspend fun login(matricule: String, password: String): AuthSession {
        ensureConnected()
        val state = database.getSchedulerState()
        val wilaya = state.wilayaCode

        val session = dataSource.login(
            matricule = matricule.trim(),
            password = password,
            wilayaCode = wilaya
        )

        secureStorage.saveCredentials(
            matricule = session.matricule,
            password = password,
            progresToken = session.progresToken,
            onouToken = session.onouToken,
            uuid = session.uuid,
            establishmentId = session.establishmentId,
            expirationIso = session.expirationIso
        )

        try {
            val profile = dataSource.fetchStudentProfile(
                progresToken = session.progresToken,
                uuid = session.uuid,
                matricule = session.matricule
            )
            database.updateSchedulerState(
                studentName = profile.fullName,
                establishmentName = profile.establishmentName
            )
        } catch (_: Exception) {
            database.updateSchedulerState(studentName = session.matricule)
        }

        database.insertActivityLog(
            ActivityLog(
                actionType = "login",
                status = "success",
                title = "تم تسجيل الدخول بنجاح",
                details = "تم التحقق من الحساب مباشرة مع منصة PROGRES.",
                createdAt = DateUtilsDz.nowInAlgiersIso()
            )
        )

        return session
    }

    suspend fun refreshSession(): AuthSession {
        ensureConnected()
        val matricule = secureStorage.getMatricule()
        val password = secureStorage.getPassword()
        if (matricule.isNullOrBlank() || password.isNullOrBlank()) {
            throw AppException.AuthException(
                messageAr = "انتهت الجلسة. يرجى تسجيل الدخول مجدداً.",
                messageEn = "Session expired and no saved credentials available."
            )
        }

        val state = database.getSchedulerState()
        val session = dataSource.login(
            matricule = matricule,
            password = password,
            wilayaCode = state.wilayaCode
        )

        secureStorage.updateTokens(
            progresToken = session.progresToken,
            onouToken = session.onouToken,
            expirationIso = session.expirationIso
        )
        return session
    }

    suspend fun getStudentProfile(): StudentProfile {
        ensureConnected()
        val token = secureStorage.getProgresToken()
        val uuid = secureStorage.getUuid()
        val matricule = secureStorage.getMatricule()
        if (token.isNullOrBlank() || uuid.isNullOrBlank() || matricule.isNullOrBlank()) {
            throw AppException.AuthException()
        }

        return try {
            dataSource.fetchStudentProfile(token, uuid, matricule)
        } catch (_: AppException.AuthException) {
            val renewed = refreshSession()
            dataSource.fetchStudentProfile(renewed.progresToken, renewed.uuid, renewed.matricule)
        }
    }

    private suspend fun requireOnouToken(): String {
        val onouToken = secureStorage.getOnouToken()
        if (!onouToken.isNullOrBlank()) return onouToken

        val progresToken = secureStorage.getProgresToken()
        val uuid = secureStorage.getUuid()
        if (!progresToken.isNullOrBlank() && !uuid.isNullOrBlank()) {
            val state = database.getSchedulerState()
            val exchanged = dataSource.exchangeOnouSession(
                progresToken = progresToken,
                uuid = uuid,
                wilayaCode = state.wilayaCode
            )
            secureStorage.updateTokens(
                progresToken = progresToken,
                onouToken = exchanged
            )
            return exchanged
        }
        throw AppException.AuthException()
    }

    suspend fun getExistingReservations(): List<MealReservation> {
        ensureConnected()
        val token = requireOnouToken()
        return try {
            dataSource.fetchExistingReservations(token)
        } catch (_: AppException.AuthException) {
            val renewed = refreshSession()
            val freshOnou = renewed.onouToken ?: renewed.progresToken
            dataSource.fetchExistingReservations(freshOnou)
        }
    }

    suspend fun checkAndBook3Days(isAutomatic: Boolean = false): ReservationCheckResult {
        ensureConnected()
        val now = DateUtilsDz.nowInAlgiers()
        val todayDate = now.toLocalDate()
        val nowIso = DateUtilsDz.nowInAlgiersIso()

        val state = database.getSchedulerState()
        val excludeSaturday = state.excludeSaturday
        val wilaya = state.wilayaCode
        val depotId = state.depotId

        var token = requireOnouToken()
        val uuid = secureStorage.getUuid().orEmpty()

        // 1. Retrieve current server reservation state
        val existing = getExistingReservations()

        // 2. Calculate rolling 3-day window
        val targetWindow = DateUtilsDz.generateRolling3DayWindow(
            anchorDate = todayDate,
            excludeSaturday = excludeSaturday
        )

        // 3. Identify missing meals & submit only eligible missing reservations
        var requestedCount = 0
        var lastAttemptError: String? = null

        for (date in targetWindow) {
            if (!DateUtilsDz.isDateEligible(date, anchorDate = todayDate, excludeSaturday = excludeSaturday)) {
                continue
            }

            for (meal in MealType.entries) {
                val alreadyConfirmed = existing.any {
                    it.dateReserve == date && it.mealType == meal
                }
                if (alreadyConfirmed) continue

                requestedCount++
                try {
                    val attempt = dataSource.submitMealReservation(
                        onouToken = token,
                        uuid = uuid,
                        dateReserve = date,
                        mealType = meal,
                        wilayaCode = wilaya,
                        depotId = depotId
                    )
                    if (!attempt.accepted) {
                        lastAttemptError = attempt.message
                    }
                } catch (_: AppException.AuthException) {
                    val renewed = refreshSession()
                    token = renewed.onouToken ?: renewed.progresToken
                    val retryAttempt = dataSource.submitMealReservation(
                        onouToken = token,
                        uuid = renewed.uuid,
                        dateReserve = date,
                        mealType = meal,
                        wilayaCode = wilaya,
                        depotId = depotId
                    )
                    if (!retryAttempt.accepted) {
                        lastAttemptError = retryAttempt.message
                    }
                } catch (e: AppException) {
                    lastAttemptError = e.messageAr
                }
            }
        }

        // 4. Verify every attempted reservation by re-querying the official platform
        val verifiedList = getExistingReservations()
        database.replaceServerReservations(verifiedList)

        // 5. Build per-date verification summaries
        val summaries = mutableListOf<DateReservationSummary>()
        var confirmedInWindow = 0

        for (date in targetWindow) {
            val b = verifiedList.any { it.dateReserve == date && it.mealType == MealType.BREAKFAST }
            val l = verifiedList.any { it.dateReserve == date && it.mealType == MealType.LUNCH }
            val d = verifiedList.any { it.dateReserve == date && it.mealType == MealType.DINNER }
            val summary = DateReservationSummary(
                date = date,
                breakfastConfirmed = b,
                lunchConfirmed = l,
                dinnerConfirmed = d,
                errorMessage = if (!b || !l || !d) lastAttemptError else null
            )
            summaries.add(summary)
            confirmedInWindow += summary.confirmedCount
        }

        val todayStr = DateUtilsDz.formatIsoDate(todayDate)
        val upcomingConfirmedDates = verifiedList
            .map { it.dateReserve }
            .filter { it >= todayStr }
            .distinct()
            .sorted()

        val lastReservedDate = when {
            upcomingConfirmedDates.isNotEmpty() -> upcomingConfirmedDates.last()
            targetWindow.isNotEmpty() -> targetWindow.last()
            else -> null
        }

        val nextRunDate = DateUtilsDz.calculateNextScheduledRunDate(
            lastReservedDate = lastReservedDate,
            fallbackAnchor = todayDate
        )

        // 6. Update scheduling state in Room
        database.updateSchedulerState(
            lastReservedDate = lastReservedDate,
            nextScheduledRunDate = nextRunDate,
            lastSuccessfulSync = nowIso
        )

        val allFull = summaries.all { it.isFullyConfirmed }
        val outcome = when {
            requestedCount == 0 && allFull -> CheckOutcome.ALREADY_UP_TO_DATE
            allFull -> CheckOutcome.SUCCESS
            confirmedInWindow > 0 -> CheckOutcome.PARTIAL_SUCCESS
            else -> CheckOutcome.FAILURE
        }

        database.insertActivityLog(
            ActivityLog(
                actionType = if (isAutomatic) "auto_check" else "manual_check",
                status = when (outcome) {
                    CheckOutcome.FAILURE -> "failure"
                    CheckOutcome.PARTIAL_SUCCESS -> "partial"
                    else -> "success"
                },
                title = if (outcome == CheckOutcome.FAILURE) {
                    "تعذر تأكيد الحجوزات"
                } else {
                    "تم فحص وتحديث حجوزات 3 أيام"
                },
                details = buildString {
                    append("تاريخ آخر حجز: ${lastReservedDate ?: "-"} | الموعد القادم: $nextRunDate")
                    if (!lastAttemptError.isNullOrBlank()) {
                        append(" | $lastAttemptError")
                    }
                },
                createdAt = nowIso
            )
        )

        return ReservationCheckResult(
            outcome = outcome,
            targetWindowDates = targetWindow,
            dateSummaries = summaries,
            verifiedServerReservations = verifiedList,
            requestedCount = if (requestedCount == 0) targetWindow.size * 3 else requestedCount,
            confirmedCount = confirmedInWindow,
            lastReservedDate = lastReservedDate,
            nextScheduledRunDate = nextRunDate,
            verifiedAt = nowIso,
            errorMessage = lastAttemptError
        )
    }

    suspend fun logout(clearDatabase: Boolean = false) {
        secureStorage.clearAll()
        if (clearDatabase) {
            database.clearAllUserData()
        } else {
            database.updateSchedulerState(autoReserveEnabled = false)
        }
    }
}
