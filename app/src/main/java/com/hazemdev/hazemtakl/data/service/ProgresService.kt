package com.hazemdev.hazemtakl.data.service

import com.hazemdev.hazemtakl.core.database.LocalDatabaseGateway
import com.hazemdev.hazemtakl.core.errors.AppException
import com.hazemdev.hazemtakl.core.network.ConnectivityChecker
import com.hazemdev.hazemtakl.core.security.SecureStorageContract
import com.hazemdev.hazemtakl.core.utils.DateUtilsDz
import com.hazemdev.hazemtakl.data.model.AccommodationStatus
import com.hazemdev.hazemtakl.data.model.ActivityLog
import com.hazemdev.hazemtakl.data.model.AuthSession
import com.hazemdev.hazemtakl.data.model.BookingLocation
import com.hazemdev.hazemtakl.data.model.CheckOutcome
import com.hazemdev.hazemtakl.data.model.DateReservationSummary
import com.hazemdev.hazemtakl.data.model.MealReservation
import com.hazemdev.hazemtakl.data.model.MealType
import com.hazemdev.hazemtakl.data.model.ReservationCheckResult
import com.hazemdev.hazemtakl.data.model.SchedulerStateModel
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

    private suspend fun upsertPreservingAuthoritativeMetadata(locations: List<BookingLocation>) {
        if (locations.isEmpty()) return
        val existingByKey = database.getBookingLocations().associateBy { it.depotId to it.wilayaCode }
        val merged = locations.map { next ->
            val existing = existingByKey[next.depotId to next.wilayaCode]
            if (existing == null) {
                next
            } else {
                val existingFallbackName = existing.name.isBlank() || existing.name.startsWith("#")
                val nextRealName = next.name.isNotBlank() && !next.name.startsWith("#")
                next.copy(
                    name = if (!existingFallbackName && !nextRealName) existing.name else next.name,
                    nameFr = next.nameFr ?: existing.nameFr,
                    isResidence = next.isResidence || existing.isResidence,
                    residenceId = next.residenceId ?: existing.residenceId,
                    isApproved = next.isApproved || existing.isApproved,
                    eligibleForAccommodation = next.eligibleForAccommodation ?: existing.eligibleForAccommodation,
                    bookingEligibility = next.bookingEligibility
                )
            }
        }
        database.upsertBookingLocations(merged)
    }

    private suspend fun persistSessionMetadata(
        session: AuthSession,
        previousState: SchedulerStateModel
    ) {
        if (session.discoveredLocations.isNotEmpty()) {
            upsertPreservingAuthoritativeMetadata(session.discoveredLocations)
        }

        val effectiveStatus = when {
            session.accommodationStatus != AccommodationStatus.UNSPECIFIED -> session.accommodationStatus
            else -> previousState.accommodationStatus
        }

        val matchingLocation = if (previousState.depotId == null) {
            session.discoveredLocations.firstOrNull { loc ->
                when (effectiveStatus) {
                    AccommodationStatus.NON_RESIDENT -> !loc.isResidence
                    AccommodationStatus.RESIDENT ->
                        loc.isApproved || previousState.residenceId == null || loc.residenceId == null || loc.residenceId == previousState.residenceId
                    AccommodationStatus.UNSPECIFIED -> true
                }
            }
        } else null

        val enrichedExistingName = if (
            previousState.depotId != null &&
            (previousState.depotName.isNullOrBlank() || previousState.depotName.startsWith("#"))
        ) {
            session.discoveredLocations
                .firstOrNull { it.depotId == previousState.depotId && !it.name.startsWith("#") }
                ?.name
        } else null

        database.updateSchedulerState(
            studentMatricule = session.matricule,
            wilayaCode = session.wilayaCode ?: matchingLocation?.wilayaCode,
            depotId = matchingLocation?.depotId,
            depotName = matchingLocation?.name ?: enrichedExistingName,
            accommodationStatus = effectiveStatus,
            residenceId = session.residenceId,
            residenceName = session.residenceName
        )
    }

    suspend fun login(matricule: String, password: String): AuthSession {
        ensureConnected()
        val state = database.getSchedulerState()

        val session = dataSource.login(
            matricule = matricule.trim(),
            password = password,
            wilayaCode = state.wilayaCode,
            residenceId = state.effectiveResidenceParam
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

        persistSessionMetadata(session, state)

        try {
            val profile = dataSource.fetchStudentProfile(
                progresToken = session.progresToken,
                uuid = session.uuid,
                matricule = session.matricule
            )
            val profileStatus = when (profile.eligibleForAccommodation) {
                true -> AccommodationStatus.RESIDENT
                false -> AccommodationStatus.NON_RESIDENT
                null -> null
            }
            val currentAfterMeta = database.getSchedulerState()
            database.updateSchedulerState(
                studentName = profile.fullName,
                studentMatricule = profile.matricule,
                establishmentName = profile.establishmentName,
                wilayaCode = if (currentAfterMeta.wilayaCode.isNullOrBlank()) profile.wilaya else null,
                accommodationStatus = if (currentAfterMeta.accommodationStatus == AccommodationStatus.UNSPECIFIED) {
                    profileStatus
                } else null,
                allowedDepotIds = profile.allowedDepotIds.takeIf { it.isNotEmpty() }
            )
        } catch (_: Exception) {
            database.updateSchedulerState(
                studentName = session.matricule,
                studentMatricule = session.matricule
            )
        }

        if (session.discoveredLocations.isEmpty()) {
            runCatching { refreshBookingLocations() }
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
            wilayaCode = state.wilayaCode,
            residenceId = state.effectiveResidenceParam
        )

        secureStorage.updateTokens(
            progresToken = session.progresToken,
            onouToken = session.onouToken,
            expirationIso = session.expirationIso
        )
        persistSessionMetadata(session, state)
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
            val wilaya = state.wilayaCode?.takeIf { it.isNotBlank() }
                ?: throw AppException.ValidationException(
                    messageAr = "يرجى تحديد رمز الولاية وموقع الإطعام من الإعدادات أولاً.",
                    messageEn = "Please configure your Wilaya code and dining location in Settings first."
                )

            val exchanged = dataSource.exchangeOnouSession(
                progresToken = progresToken,
                uuid = uuid,
                wilayaCode = wilaya,
                residenceId = state.effectiveResidenceParam
            )
            secureStorage.updateTokens(
                progresToken = progresToken,
                onouToken = exchanged.token
            )
            if (exchanged.discoveredLocations.isNotEmpty()) {
                database.upsertBookingLocations(exchanged.discoveredLocations)
            }
            if (exchanged.accommodationStatus != AccommodationStatus.UNSPECIFIED) {
                database.updateSchedulerState(
                    accommodationStatus = exchanged.accommodationStatus,
                    residenceId = exchanged.residenceId,
                    residenceName = exchanged.residenceName
                )
            }
            return exchanged.token
        }
        throw AppException.AuthException()
    }

    private suspend fun learnLocationsFromReservations(
        reservations: List<MealReservation>,
        state: SchedulerStateModel
    ) {
        val wilaya = state.wilayaCode?.takeIf { it.isNotBlank() } ?: return
        val existingByKey = database.getBookingLocations().associateBy { it.depotId to it.wilayaCode }
        val discovered = reservations.mapNotNull { item ->
            val dId = item.depotId?.takeIf { it > 0 } ?: return@mapNotNull null
            val realName = item.depotName?.trim()?.takeIf { it.isNotEmpty() }
            val existing = existingByKey[dId to wilaya]
            if (existing != null) {
                val existingIsFallback = existing.name.isBlank() || existing.name.startsWith("#")
                if (existingIsFallback && realName != null) {
                    existing.copy(name = realName)
                } else {
                    null
                }
            } else {
                BookingLocation(
                    depotId = dId,
                    name = realName ?: "#$dId",
                    wilayaCode = wilaya,
                    isResidence = state.accommodationStatus == AccommodationStatus.RESIDENT,
                    residenceId = state.residenceId,
                    isApproved = false,
                    source = "server_history"
                )
            }
        }.distinctBy { it.depotId to it.wilayaCode }

        if (discovered.isNotEmpty()) {
            database.upsertBookingLocations(discovered)
        }

        if ((state.depotName.isNullOrBlank() || state.depotName.startsWith("#")) && state.depotId != null) {
            val matchedName = reservations
                .firstOrNull { it.depotId == state.depotId && !it.depotName.isNullOrBlank() }
                ?.depotName
                ?: reservations.mapNotNull { it.depotName?.takeIf { n -> n.isNotBlank() } }
                    .distinct()
                    .singleOrNull()
            if (!matchedName.isNullOrBlank()) {
                database.updateSchedulerState(depotName = matchedName)
            }
        }
    }

    suspend fun getExistingReservations(): List<MealReservation> {
        ensureConnected()
        val token = requireOnouToken()
        val list = try {
            dataSource.fetchExistingReservations(token)
        } catch (_: AppException.AuthException) {
            val renewed = refreshSession()
            val freshOnou = renewed.onouToken ?: renewed.progresToken
            dataSource.fetchExistingReservations(freshOnou)
        }
        val state = database.getSchedulerState()
        learnLocationsFromReservations(list, state)
        return list
    }

    suspend fun refreshBookingLocations(): com.hazemdev.hazemtakl.data.model.BookingLocationsFetchResult {
        ensureConnected()
        val state = database.getSchedulerState()
        var progresToken = secureStorage.getProgresToken()
        var onouToken = secureStorage.getOnouToken()
        var uuid = secureStorage.getUuid()

        if (progresToken.isNullOrBlank() || uuid.isNullOrBlank()) {
            val renewed = refreshSession()
            progresToken = renewed.progresToken
            onouToken = renewed.onouToken
            uuid = renewed.uuid
        }

        val result = try {
            dataSource.fetchAvailableBookingLocations(
                progresToken = progresToken,
                onouToken = onouToken,
                uuid = uuid,
                wilayaCode = state.wilayaCode,
                residenceId = state.effectiveResidenceParam
            )
        } catch (_: AppException.AuthException) {
            val renewed = refreshSession()
            dataSource.fetchAvailableBookingLocations(
                progresToken = renewed.progresToken,
                onouToken = renewed.onouToken,
                uuid = renewed.uuid,
                wilayaCode = renewed.wilayaCode ?: state.wilayaCode,
                residenceId = state.effectiveResidenceParam
            )
        }

        if (result.locations.isNotEmpty()) {
            upsertPreservingAuthoritativeMetadata(result.locations)
        }
        val latestState = database.getSchedulerState()
        val shouldUpdateStatus = result.accommodationStatus != AccommodationStatus.UNSPECIFIED
        val shouldUpdateWilaya = latestState.wilayaCode.isNullOrBlank() && !result.wilayaCode.isNullOrBlank()
        if (shouldUpdateStatus || shouldUpdateWilaya) {
            database.updateSchedulerState(
                wilayaCode = if (shouldUpdateWilaya) result.wilayaCode else null,
                accommodationStatus = if (shouldUpdateStatus) result.accommodationStatus else null,
                residenceId = result.residenceId,
                residenceName = result.residenceName
            )
        }
        return result
    }

    suspend fun checkAndBook3Days(isAutomatic: Boolean = false): ReservationCheckResult {
        ensureConnected()
        val state = database.getSchedulerState()
        if (!state.hasValidBookingLocation) {
            throw AppException.ValidationException(
                messageAr = "لم يتم تحديد موقع حجز صالح (الولاية ومعرّف المطعم). يرجى اختيار موقع الحجز من الإعدادات.",
                messageEn = "No valid booking location configured. Please select your dining location in Settings."
            )
        }

        val now = DateUtilsDz.nowInAlgiers()
        val todayDate = now.toLocalDate()
        val nowIso = DateUtilsDz.nowInAlgiersIso()

        val excludeSaturday = state.excludeSaturday
        val wilaya = state.wilayaCode!!
        val depotId = state.depotId!!
        val residenceId = state.effectiveResidenceParam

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
                        depotId = depotId,
                        residenceId = residenceId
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
                        depotId = depotId,
                        residenceId = residenceId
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

    suspend fun reserveSingleMeal(
        dateReserve: String,
        mealType: MealType
    ): ReservationCheckResult {
        ensureConnected()
        val state = database.getSchedulerState()
        if (!state.hasValidBookingLocation) {
            throw AppException.ValidationException(
                messageAr = "لم يتم تحديد موقع حجز صالح (الولاية ومعرّف المطعم). يرجى اختيار مكان الحجز أولاً.",
                messageEn = "No valid booking location configured. Please select your booking location first."
            )
        }

        val now = DateUtilsDz.nowInAlgiers()
        val todayDate = now.toLocalDate()
        val nowIso = DateUtilsDz.nowInAlgiersIso()
        val excludeSaturday = state.excludeSaturday

        if (!DateUtilsDz.isDateEligible(dateReserve, anchorDate = todayDate, excludeSaturday = excludeSaturday)) {
            throw AppException.ValidationException(
                messageAr = "التاريخ المحدد ($dateReserve) غير مؤهل للحجز.",
                messageEn = "Selected date ($dateReserve) is not eligible for reservation."
            )
        }

        val wilaya = state.wilayaCode!!
        val depotId = state.depotId!!
        val residenceId = state.effectiveResidenceParam

        var token = requireOnouToken()
        val uuid = secureStorage.getUuid().orEmpty()

        val existing = getExistingReservations()
        val alreadyConfirmed = existing.any {
            it.dateReserve == dateReserve && it.mealType == mealType
        }
        if (alreadyConfirmed) {
            database.replaceServerReservations(existing)
            return ReservationCheckResult(
                outcome = CheckOutcome.ALREADY_UP_TO_DATE,
                targetWindowDates = listOf(dateReserve),
                dateSummaries = listOf(
                    DateReservationSummary(
                        date = dateReserve,
                        breakfastConfirmed = mealType == MealType.BREAKFAST || existing.any { it.dateReserve == dateReserve && it.mealType == MealType.BREAKFAST },
                        lunchConfirmed = mealType == MealType.LUNCH || existing.any { it.dateReserve == dateReserve && it.mealType == MealType.LUNCH },
                        dinnerConfirmed = mealType == MealType.DINNER || existing.any { it.dateReserve == dateReserve && it.mealType == MealType.DINNER }
                    )
                ),
                verifiedServerReservations = existing,
                requestedCount = 0,
                confirmedCount = 1,
                lastReservedDate = state.lastReservedDate,
                nextScheduledRunDate = state.nextScheduledRunDate,
                verifiedAt = nowIso,
                errorMessage = null
            )
        }

        var attemptError: String? = null
        try {
            val attempt = dataSource.submitMealReservation(
                onouToken = token,
                uuid = uuid,
                dateReserve = dateReserve,
                mealType = mealType,
                wilayaCode = wilaya,
                depotId = depotId,
                residenceId = residenceId
            )
            if (!attempt.accepted) {
                attemptError = attempt.message
            }
        } catch (_: AppException.AuthException) {
            val renewed = refreshSession()
            token = renewed.onouToken ?: renewed.progresToken
            val retryAttempt = dataSource.submitMealReservation(
                onouToken = token,
                uuid = renewed.uuid,
                dateReserve = dateReserve,
                mealType = mealType,
                wilayaCode = wilaya,
                depotId = depotId,
                residenceId = residenceId
            )
            if (!retryAttempt.accepted) {
                attemptError = retryAttempt.message
            }
        } catch (e: AppException) {
            attemptError = e.messageAr
        }

        val verifiedList = getExistingReservations()
        database.replaceServerReservations(verifiedList)

        val b = verifiedList.any { it.dateReserve == dateReserve && it.mealType == MealType.BREAKFAST }
        val l = verifiedList.any { it.dateReserve == dateReserve && it.mealType == MealType.LUNCH }
        val d = verifiedList.any { it.dateReserve == dateReserve && it.mealType == MealType.DINNER }
        val targetConfirmed = when (mealType) {
            MealType.BREAKFAST -> b
            MealType.LUNCH -> l
            MealType.DINNER -> d
        }

        val todayStr = DateUtilsDz.formatIsoDate(todayDate)
        val upcomingConfirmedDates = verifiedList
            .map { it.dateReserve }
            .filter { it >= todayStr }
            .distinct()
            .sorted()

        val lastReservedDate = upcomingConfirmedDates.lastOrNull() ?: state.lastReservedDate
        val nextRunDate = DateUtilsDz.calculateNextScheduledRunDate(
            lastReservedDate = lastReservedDate,
            fallbackAnchor = todayDate
        )

        if (targetConfirmed) {
            database.updateSchedulerState(
                lastReservedDate = lastReservedDate,
                nextScheduledRunDate = nextRunDate,
                lastSuccessfulSync = nowIso
            )
        }

        val outcome = if (targetConfirmed) CheckOutcome.SUCCESS else CheckOutcome.FAILURE
        val finalError = if (targetConfirmed) {
            null
        } else {
            attemptError?.takeIf { it.isNotBlank() }
                ?: "تعذر تأكيد حجز ${mealType.labelAr} ليوم $dateReserve لدى منصة ONOU."
        }

        database.insertActivityLog(
            ActivityLog(
                actionType = "single_meal_book",
                status = if (targetConfirmed) "success" else "failure",
                title = if (targetConfirmed) {
                    "تم تأكيد حجز ${mealType.labelAr}"
                } else {
                    "تعذر تأكيد حجز ${mealType.labelAr}"
                },
                details = buildString {
                    append("التاريخ: $dateReserve | الموقع: ${state.depotName ?: "#$depotId"}")
                    if (!finalError.isNullOrBlank()) {
                        append(" | $finalError")
                    }
                },
                createdAt = nowIso
            )
        )

        return ReservationCheckResult(
            outcome = outcome,
            targetWindowDates = listOf(dateReserve),
            dateSummaries = listOf(
                DateReservationSummary(
                    date = dateReserve,
                    breakfastConfirmed = b,
                    lunchConfirmed = l,
                    dinnerConfirmed = d,
                    errorMessage = finalError
                )
            ),
            verifiedServerReservations = verifiedList,
            requestedCount = 1,
            confirmedCount = if (targetConfirmed) 1 else 0,
            lastReservedDate = lastReservedDate,
            nextScheduledRunDate = nextRunDate,
            verifiedAt = nowIso,
            errorMessage = finalError
        )
    }

    suspend fun cancelReservation(
        reservationId: Int
    ): com.hazemdev.hazemtakl.data.remote.MealBookingAttemptResult {
        ensureConnected()
        var token = requireOnouToken()
        val result = try {
            dataSource.cancelMealReservation(onouToken = token, reservationId = reservationId)
        } catch (_: AppException.AuthException) {
            val renewed = refreshSession()
            token = renewed.onouToken ?: renewed.progresToken
            dataSource.cancelMealReservation(onouToken = token, reservationId = reservationId)
        }

        if (result.accepted) {
            val refreshed = getExistingReservations()
            database.replaceServerReservations(refreshed)
            database.insertActivityLog(
                ActivityLog(
                    actionType = "cancel_reservation",
                    status = "success",
                    title = "تم إلغاء الحجز #$reservationId",
                    details = result.message,
                    createdAt = DateUtilsDz.nowInAlgiersIso()
                )
            )
        }
        return result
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
