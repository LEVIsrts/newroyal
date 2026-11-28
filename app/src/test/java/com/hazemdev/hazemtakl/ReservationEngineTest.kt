package com.hazemdev.hazemtakl

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hazemdev.hazemtakl.core.database.HazemDatabase
import com.hazemdev.hazemtakl.core.database.LocalDatabaseGateway
import com.hazemdev.hazemtakl.core.network.ConnectivityChecker
import com.hazemdev.hazemtakl.core.security.SecureStorageContract
import com.hazemdev.hazemtakl.core.utils.DateUtilsDz
import com.hazemdev.hazemtakl.data.model.AuthSession
import com.hazemdev.hazemtakl.data.model.CheckOutcome
import com.hazemdev.hazemtakl.data.model.MealReservation
import com.hazemdev.hazemtakl.data.model.MealType
import com.hazemdev.hazemtakl.data.model.ReservationStatus
import com.hazemdev.hazemtakl.data.model.StudentProfile
import com.hazemdev.hazemtakl.data.remote.MealBookingAttemptResult
import com.hazemdev.hazemtakl.data.remote.ProgresDataSource
import com.hazemdev.hazemtakl.data.service.ProgresService
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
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

    override suspend fun login(matricule: String, password: String, wilayaCode: String): AuthSession =
        AuthSession(
            matricule = matricule,
            uuid = "test-uuid",
            progresToken = "prog-token",
            onouToken = "onou-token"
        )

    override suspend fun exchangeOnouSession(progresToken: String, uuid: String, wilayaCode: String): String =
        "onou-token"

    override suspend fun fetchStudentProfile(progresToken: String, uuid: String, matricule: String): StudentProfile =
        StudentProfile(uuid = uuid, matricule = matricule, fullName = "طالب تجريبي", establishmentName = "جامعة باتنة 2")

    override suspend fun fetchExistingReservations(onouToken: String): List<MealReservation> =
        serverReservations.toList()

    override suspend fun submitMealReservation(
        onouToken: String,
        uuid: String,
        dateReserve: String,
        mealType: MealType,
        wilayaCode: String,
        depotId: Int
    ): MealBookingAttemptResult {
        reserveCallCount++
        serverReservations.add(
            MealReservation(
                serverId = 1000 + reserveCallCount,
                dateReserve = dateReserve,
                mealType = mealType,
                mealNameAr = mealType.labelAr,
                depotName = "مطعم مركزي",
                status = ReservationStatus.CONFIRMED,
                verifiedAt = DateUtilsDz.nowInAlgiersIso()
            )
        )
        return MealBookingAttemptResult(accepted = true, message = "تم الحجز بنجاح")
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReservationEngineTest {

    private lateinit var db: HazemDatabase
    private lateinit var fakeApi: FakeProgresDataSource
    private lateinit var service: ProgresService

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, HazemDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fakeApi = FakeProgresDataSource()
        service = ProgresService(
            dataSource = fakeApi,
            secureStorage = InMemorySecureStorage(),
            database = LocalDatabaseGateway(db),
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
    fun `books all missing meals across 3-day window and avoids duplicates`() = runTest {
        service.login("202435115302", "secret")

        val first = service.checkAndBook3Days()
        assertEquals(CheckOutcome.SUCCESS, first.outcome)
        assertEquals(9, first.requestedCount)
        assertEquals(9, first.confirmedCount)
        assertEquals(9, fakeApi.reserveCallCount)

        val second = service.checkAndBook3Days()
        assertEquals(CheckOutcome.ALREADY_UP_TO_DATE, second.outcome)
        assertEquals(9, second.confirmedCount)
        assertEquals(9, fakeApi.reserveCallCount)
    }

    @Test
    fun `only books missing meals when some dates are already confirmed`() = runTest {
        service.login("202435115302", "secret")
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
