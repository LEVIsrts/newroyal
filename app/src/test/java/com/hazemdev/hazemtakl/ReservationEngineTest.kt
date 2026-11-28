package com.hazemdev.hazemtakl

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hazemdev.hazemtakl.core.database.HazemDatabase
import com.hazemdev.hazemtakl.core.database.LocalDatabaseGateway
import com.hazemdev.hazemtakl.core.errors.AppException
import com.hazemdev.hazemtakl.core.network.ConnectivityChecker
import com.hazemdev.hazemtakl.core.security.SecureStorageContract
import com.hazemdev.hazemtakl.core.utils.DateUtilsDz
import com.hazemdev.hazemtakl.data.model.AccommodationStatus
import com.hazemdev.hazemtakl.data.model.AuthSession
import com.hazemdev.hazemtakl.data.model.BookingLocation
import com.hazemdev.hazemtakl.data.model.BookingLocationsFetchResult
import com.hazemdev.hazemtakl.data.model.CheckOutcome
import com.hazemdev.hazemtakl.data.model.MealReservation
import com.hazemdev.hazemtakl.data.model.MealType
import com.hazemdev.hazemtakl.data.model.OnouSessionResult
import com.hazemdev.hazemtakl.data.model.ReservationStatus
import com.hazemdev.hazemtakl.data.model.StudentProfile
import com.hazemdev.hazemtakl.data.remote.MealBookingAttemptResult
import com.hazemdev.hazemtakl.data.remote.ProgresDataSource
import com.hazemdev.hazemtakl.data.service.ProgresService
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class InMemorySecureStorage : SecureStorageContract {
    private val map = mutableMapOf<String, String>()

    override suspend fun saveCredentials(
        matricule: String,
        password: String,
        progresToken: String,
        onouToken: String?,
        uuid: String,
        establishmentId: String?,
        expirationIso: String?
    ) {
        map["mat"] = matricule
        map["pwd"] = password
        map["prog"] = progresToken
        onouToken?.let { map["onou"] = it }
        map["uuid"] = uuid
        establishmentId?.let { map["est"] = it }
        expirationIso?.let { map["exp"] = it }
    }

    override suspend fun getMatricule(): String? = map["mat"]
    override suspend fun getPassword(): String? = map["pwd"]
    override suspend fun getProgresToken(): String? = map["prog"]
    override suspend fun getOnouToken(): String? = map["onou"]
    override suspend fun getUuid(): String? = map["uuid"]
    override suspend fun getEstablishmentId(): String? = map["est"]
    override suspend fun getTokenExpiration(): String? = map["exp"]

    override suspend fun updateTokens(progresToken: String, onouToken: String?, expirationIso: String?) {
        map["prog"] = progresToken
        onouToken?.let { map["onou"] = it }
        expirationIso?.let { map["exp"] = it }
    }

    override suspend fun hasActiveCredentials(): Boolean =
        !map["mat"].isNullOrBlank() && !map["prog"].isNullOrBlank()

    override suspend fun clearAll() = map.clear()
}

private class FakeProgresDataSource : ProgresDataSource {
    val serverReservations = mutableListOf<MealReservation>()
    var reserveCallCount = 0
    var lastSubmittedWilaya: String? = null
    var lastSubmittedDepotId: Int? = null
    var lastSubmittedResidenceId: Int? = null

    var authWilayaToReturn: String? = "16"
    var authStatusToReturn: AccommodationStatus = AccommodationStatus.NON_RESIDENT
    var authResidenceIdToReturn: Int? = null
    var authLocationsToReturn: List<BookingLocation> = emptyList()

    override suspend fun login(
        matricule: String,
        password: String,
        wilayaCode: String?,
        residenceId: Int
    ): AuthSession = AuthSession(
        matricule = matricule,
        uuid = "test-uuid",
        progresToken = "prog-token",
        onouToken = "onou-token",
        wilayaCode = authWilayaToReturn ?: wilayaCode,
        accommodationStatus = authStatusToReturn,
        residenceId = authResidenceIdToReturn,
        discoveredLocations = authLocationsToReturn
    )

    override suspend fun exchangeOnouSession(
        progresToken: String,
        uuid: String,
        wilayaCode: String,
        residenceId: Int
    ): OnouSessionResult = OnouSessionResult(token = "onou-token")

    override suspend fun fetchStudentProfile(
        progresToken: String,
        uuid: String,
        matricule: String
    ): StudentProfile = StudentProfile(
        uuid = uuid,
        matricule = matricule,
        fullName = "طالب تجريبي",
        establishmentName = "جامعة اختبارية"
    )

    override suspend fun fetchExistingReservations(onouToken: String): List<MealReservation> =
        serverReservations.toList()

    override suspend fun submitMealReservation(
        onouToken: String,
        uuid: String,
        dateReserve: String,
        mealType: MealType,
        wilayaCode: String,
        depotId: Int,
        residenceId: Int
    ): MealBookingAttemptResult {
        reserveCallCount++
        lastSubmittedWilaya = wilayaCode
        lastSubmittedDepotId = depotId
        lastSubmittedResidenceId = residenceId
        serverReservations.add(
            MealReservation(
                serverId = 1000 + reserveCallCount,
                dateReserve = dateReserve,
                mealType = mealType,
                mealNameAr = mealType.labelAr,
                depotId = depotId,
                depotName = "مطعم مركزي",
                status = ReservationStatus.CONFIRMED,
                verifiedAt = DateUtilsDz.nowInAlgiersIso()
            )
        )
        return MealBookingAttemptResult(accepted = true, message = "تم الحجز بنجاح")
    }

    override suspend fun cancelMealReservation(
        onouToken: String,
        reservationId: Int
    ): MealBookingAttemptResult = MealBookingAttemptResult(accepted = true, message = "تم الإلغاء")

    var throwOnFetchLocations: Boolean = false

    override suspend fun fetchAvailableBookingLocations(
        progresToken: String,
        onouToken: String?,
        uuid: String,
        wilayaCode: String?,
        residenceId: Int
    ): BookingLocationsFetchResult {
        if (throwOnFetchLocations) {
            throw AppException.NetworkException(statusCode = 503)
        }
        return BookingLocationsFetchResult(
            accommodationStatus = authStatusToReturn,
            residenceId = authResidenceIdToReturn,
            wilayaCode = authWilayaToReturn ?: wilayaCode,
            locations = authLocationsToReturn
        )
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReservationEngineTest {

    private lateinit var db: HazemDatabase
    private lateinit var gateway: LocalDatabaseGateway
    private lateinit var fakeApi: FakeProgresDataSource
    private lateinit var service: ProgresService

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, HazemDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        gateway = LocalDatabaseGateway(db)
        fakeApi = FakeProgresDataSource()
        service = ProgresService(
            dataSource = fakeApi,
            secureStorage = InMemorySecureStorage(),
            database = gateway,
            connectivity = object : ConnectivityChecker {
                override fun hasNetworkConnection(): Boolean = true
            }
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `rejects booking when no booking location is configured`() = runTest {
        fakeApi.authWilayaToReturn = null
        service.login("TEST_MATRICULE_001", "secret")

        var caught: AppException.ValidationException? = null
        try {
            service.checkAndBook3Days()
        } catch (e: AppException.ValidationException) {
            caught = e
        }
        assertTrue(caught != null)
        assertEquals(0, fakeApi.reserveCallCount)
    }

    @Test
    fun `books all missing meals across 3-day window and avoids duplicates`() = runTest {
        fakeApi.authWilayaToReturn = "16"
        fakeApi.authLocationsToReturn = listOf(
            BookingLocation(
                depotId = 72,
                name = "مطعم الحرم الجامعي",
                wilayaCode = "16",
                isResidence = false,
                source = "onou_login"
            )
        )
        service.login("TEST_MATRICULE_001", "secret")

        val stateAfterLogin = gateway.getSchedulerState()
        assertEquals("TEST_MATRICULE_001", stateAfterLogin.studentMatricule)
        assertEquals("16", stateAfterLogin.wilayaCode)
        assertEquals(72, stateAfterLogin.depotId)
        assertEquals(AccommodationStatus.NON_RESIDENT, stateAfterLogin.accommodationStatus)

        val first = service.checkAndBook3Days()
        assertEquals(CheckOutcome.SUCCESS, first.outcome)
        assertEquals(9, first.requestedCount)
        assertEquals(9, first.confirmedCount)
        assertEquals(9, fakeApi.reserveCallCount)
        assertEquals("16", fakeApi.lastSubmittedWilaya)
        assertEquals(72, fakeApi.lastSubmittedDepotId)
        assertEquals(0, fakeApi.lastSubmittedResidenceId)

        val second = service.checkAndBook3Days()
        assertEquals(CheckOutcome.ALREADY_UP_TO_DATE, second.outcome)
        assertEquals(9, second.confirmedCount)
        assertEquals(9, fakeApi.reserveCallCount)
    }

    @Test
    fun `resident student sends residenceId and discovers dining location`() = runTest {
        fakeApi.authWilayaToReturn = "25"
        fakeApi.authStatusToReturn = AccommodationStatus.RESIDENT
        fakeApi.authResidenceIdToReturn = 410
        fakeApi.authLocationsToReturn = listOf(
            BookingLocation(
                depotId = 88,
                name = "إقامة جامعية",
                wilayaCode = "25",
                isResidence = true,
                residenceId = 410,
                source = "onou_login"
            )
        )
        service.login("TEST_MATRICULE_002", "secret")

        val state = gateway.getSchedulerState()
        assertEquals(AccommodationStatus.RESIDENT, state.accommodationStatus)
        assertEquals(410, state.residenceId)
        assertTrue(state.hasValidBookingLocation)

        val result = service.checkAndBook3Days()
        assertEquals(CheckOutcome.SUCCESS, result.outcome)
        assertEquals(410, fakeApi.lastSubmittedResidenceId)
        assertEquals(88, fakeApi.lastSubmittedDepotId)
        assertFalse(gateway.getBookingLocations().isEmpty())
    }

    @Test
    fun `only books missing meals when some dates are already confirmed`() = runTest {
        service.login("TEST_MATRICULE_003", "secret")
        gateway.updateSchedulerState(wilayaCode = "16", depotId = 72)

        val window = DateUtilsDz.generateRolling3DayWindow()
        fakeApi.serverReservations.add(
            MealReservation(
                serverId = 100,
                dateReserve = window.first(),
                mealType = MealType.LUNCH,
                mealNameAr = "الغداء",
                status = ReservationStatus.CONFIRMED,
                verifiedAt = DateUtilsDz.nowInAlgiersIso()
            )
        )

        val result = service.checkAndBook3Days()
        assertEquals(CheckOutcome.SUCCESS, result.outcome)
        assertEquals(8, result.requestedCount)
        assertEquals(9, result.confirmedCount)
        assertEquals(8, fakeApi.reserveCallCount)
    }
}
