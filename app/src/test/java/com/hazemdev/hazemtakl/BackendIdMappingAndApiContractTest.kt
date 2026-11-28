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
import com.hazemdev.hazemtakl.data.model.MealType
import com.hazemdev.hazemtakl.data.remote.ProgresApiDataSource
import com.hazemdev.hazemtakl.data.repository.ReservationRepository
import com.hazemdev.hazemtakl.data.service.ProgresService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class ApiTestSecureStorage : SecureStorageContract {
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackendIdMappingAndApiContractTest {

    private lateinit var db: HazemDatabase
    private lateinit var gateway: LocalDatabaseGateway
    private lateinit var storage: ApiTestSecureStorage
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val capturedReserveRequests = mutableListOf<String>()
    private val capturedDeletePaths = mutableListOf<String>()
    private var simulatedReservationsJson = """{"data":[]}"""
    private var simulatedOnouLoginJson = "{}"
    private var simulatedProgresAuthJson = "{}"
    private var simulatedIndividuJson = """{"prenomArabe":"أمين","nomArabe":"بن علي"}"""
    private var simulatedEligibleLocationsStatus = 404
    private var simulatedEligibleLocationsJson = "[]"
    private var simulatedLocationsDirectoryStatus = 404
    private var simulatedLocationsDirectoryJson = "[]"

    private val mockInterceptor = Interceptor { chain ->
        val req = chain.request()
        val path = req.url.encodedPath
        val method = req.method
        val bodyStr = req.body?.let { body ->
            val buf = Buffer()
            body.writeTo(buf)
            buf.readUtf8()
        }.orEmpty()

        var code = 200
        val payload = when {
            path.endsWith("/authentication/v1/") -> simulatedProgresAuthJson
            path.endsWith("/loginpwebetu") -> simulatedOnouLoginJson
            path.endsWith("/eligible-locations") -> {
                code = simulatedEligibleLocationsStatus
                simulatedEligibleLocationsJson
            }
            path.endsWith("/locations") -> {
                code = simulatedLocationsDirectoryStatus
                simulatedLocationsDirectoryJson
            }
            method == "DELETE" && path.contains("/meal-reservations/") -> {
                capturedDeletePaths.add(path)
                val deletedId = path.substringAfterLast("/").toIntOrNull()
                if (deletedId != null) {
                    simulatedReservationsJson = """{"data":[]}"""
                }
                """{"canceled":true,"message":"Reservation cancelled"}"""
            }
            path.endsWith("/meal-reservations/student") -> simulatedReservationsJson
            path.endsWith("/reservemeal") -> {
                capturedReserveRequests.add(bodyStr)
                val reqObj = json.parseToJsonElement(bodyStr).jsonObject
                val detailsArr = reqObj["details"]!!.jsonArray
                val detailObj = json.parseToJsonElement(detailsArr.first().jsonPrimitive.content).jsonObject
                val targetDate = detailObj["date_reserve"]!!.jsonPrimitive.content
                val targetMenu = detailObj["menu_type"]!!.jsonPrimitive.content.toInt()
                val targetDepot = detailObj["idDepot"]!!.jsonPrimitive.content.toInt()
                simulatedReservationsJson = """
                    {
                      "data": [
                        {
                          "id": 9901,
                          "date_reserve": "$targetDate",
                          "menu_type": $targetMenu,
                          "mealtype_ar": "الغداء",
                          "id_depot": $targetDepot,
                          "depot_ar": "موقع مختار"
                        }
                      ]
                    }
                """.trimIndent()
                """{"data":[{"status":true,"message":"تم الحجز بنجاح"}]}"""
            }
            path.endsWith("/individu") -> simulatedIndividuJson
            path.endsWith("/dias") -> """[{"etablissementId":"EST-01","llEtablissementArabe":"جامعة اختبارية"}]"""
            else -> "{}"
        }

        Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code == 200) "OK" else "Error")
            .body(payload.toResponseBody("application/json; charset=utf-8".toMediaType()))
            .build()
    }

    private lateinit var dataSource: ProgresApiDataSource
    private lateinit var service: ProgresService
    private lateinit var repository: ReservationRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, HazemDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        gateway = LocalDatabaseGateway(db)
        storage = ApiTestSecureStorage()
        val client = OkHttpClient.Builder()
            .addInterceptor(mockInterceptor)
            .build()
        dataSource = ProgresApiDataSource(client)
        service = ProgresService(
            dataSource = dataSource,
            secureStorage = storage,
            database = gateway,
            connectivity = object : ConnectivityChecker {
                override fun hasNetworkConnection(): Boolean = true
            }
        )
        repository = ReservationRepository(
            progresService = service,
            database = gateway,
            secureStorage = storage
        )
        capturedReserveRequests.clear()
        capturedDeletePaths.clear()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `extracts numeric residence and central restaurant IDs from wrapped and string-encoded API payloads`() = runTest {
        simulatedProgresAuthJson = """
            {
              "token": "prog-jwt",
              "uuid": "student-uuid-01",
              "wilaya": "05"
            }
        """.trimIndent()

        // Test string-encoded IDs, wrapped data object, and separate residences + restaurants arrays
        simulatedOnouLoginJson = """
            {
              "token": "onou-jwt",
              "data": {
                "hebergement": true,
                "id_residence": "506",
                "residence_ar": "إقامة اختبارية 06",
                "residences": [
                  {
                    "idDepot": "5061",
                    "id_residence": "506",
                    "ll_depot_ar": "إقامة اختبارية 06",
                    "wilaya": "05",
                    "isApproved": true
                  },
                  {
                    "id_depot": 5041,
                    "residence": 504,
                    "depot_ar": "إقامة اختبارية 04",
                    "wilaya": "05"
                  }
                ],
                "restaurants": [
                  {
                    "depot_id": "201",
                    "name": "مطعم مركزي اختباري 01",
                    "wilaya_code": "05"
                  }
                ]
              }
            }
        """.trimIndent()

        simulatedReservationsJson = """
            {
              "data": [
                {
                  "id": 88,
                  "date_reserve": "${DateUtilsDz.generateRolling3DayWindow().first()}",
                  "menu_type": 1,
                  "mealtype_ar": "فطور الصباح",
                  "id_depot": 5061,
                  "depot_ar": "إقامة اختبارية 06"
                }
              ]
            }
        """.trimIndent()

        val session = repository.login("TEST_STUDENT_A", "password")
        assertEquals(AccommodationStatus.RESIDENT, session.accommodationStatus)
        assertEquals(506, session.residenceId)
        assertEquals(3, session.discoveredLocations.size)

        // Sync reservations from server history: must NOT clobber isApproved=true or isResidence metadata
        repository.syncReservationsFromServer()
        val stored = repository.observeBookingLocations().first()
        val approvedRes = stored.first { it.depotId == 5061 }
        val otherRes = stored.first { it.depotId == 5041 }
        val centralRest = stored.first { it.depotId == 201 }

        assertTrue(approvedRes.isApproved)
        assertTrue(approvedRes.isResidence)
        assertEquals(506, approvedRes.residenceId)
        assertEquals("إقامة اختبارية 06", approvedRes.name)

        assertFalse(otherRes.isApproved)
        assertTrue(otherRes.isResidence)
        assertEquals(504, otherRes.residenceId)

        assertFalse(centralRest.isApproved)
        assertFalse(centralRest.isResidence)
        assertEquals(null, centralRest.residenceId)
    }

    @Test
    fun `selecting central restaurant sends exact numeric depotId and never displayed name to reservemeal`() = runTest {
        simulatedProgresAuthJson = """{"token":"prog-jwt","uuid":"student-uuid-02","wilaya":"05"}"""
        simulatedOnouLoginJson = """
            {
              "token": "onou-jwt",
              "hebergement": true,
              "id_residence": 506,
              "residence_ar": "إقامة اختبارية 06",
              "depots": [
                {
                  "idDepot": 5061,
                  "id_residence": 506,
                  "ll_depot_ar": "إقامة اختبارية 06",
                  "isResidence": true,
                  "isApproved": true
                },
                {
                  "idDepot": 201,
                  "ll_depot_ar": "المطعم المركزي الاختباري 01",
                  "isResidence": false
                }
              ]
            }
        """.trimIndent()

        repository.login("TEST_STUDENT_B", "password")
        val central = repository.observeBookingLocations().first().first { it.depotId == 201 }

        // Select the central restaurant (backend ID = 201)
        repository.selectBookingLocation(central)
        val state = repository.getSchedulerState()
        assertEquals(201, state.depotId)
        assertEquals("المطعم المركزي الاختباري 01", state.depotName)
        assertEquals(506, state.residenceId)

        val targetDate = DateUtilsDz.generateRolling3DayWindow().first()
        repository.reserveSingleMeal(targetDate, MealType.LUNCH)

        assertEquals(1, capturedReserveRequests.size)
        val sentRoot = json.parseToJsonElement(capturedReserveRequests.first()).jsonObject
        assertEquals("05", sentRoot["wilaya"]!!.jsonPrimitive.content)
        assertEquals(506, sentRoot["residence"]!!.jsonPrimitive.content.toInt())

        val detailJson = sentRoot["details"]!!.jsonArray.first().jsonPrimitive.content
        val detailObj = json.parseToJsonElement(detailJson).jsonObject
        assertEquals(201, detailObj["idDepot"]!!.jsonPrimitive.content.toInt())
        assertEquals(MealType.LUNCH.id, detailObj["menu_type"]!!.jsonPrimitive.content.toInt())
        assertFalse(detailJson.contains("المطعم المركزي الاختباري 01"))
    }

    @Test
    fun `submitMealReservation rejects non-positive depotId or blank wilaya before HTTP call`() = runTest {
        var caught: AppException.ValidationException? = null
        try {
            dataSource.submitMealReservation(
                onouToken = "onou-jwt",
                uuid = "student-uuid-03",
                dateReserve = "2026-11-29",
                mealType = MealType.LUNCH,
                wilayaCode = "05",
                depotId = 0,
                residenceId = 0
            )
        } catch (e: AppException.ValidationException) {
            caught = e
        }
        assertTrue(caught != null)
        assertEquals(0, capturedReserveRequests.size)
    }

    @Test
    fun `fetches OpenAPI eligible-locations and StudentProfile allowedDepotIds and filters ineligible entries`() = runTest {
        simulatedProgresAuthJson = """{"token":"prog-jwt","uuid":"student-uuid-04"}"""
        simulatedIndividuJson = """
            {
              "nameAr": "سارة بن محمد",
              "nameFr": "Sara Benmohamed",
              "wilaya": "05",
              "eligibleForAccommodation": true,
              "allowedDepotIds": [51, 102]
            }
        """.trimIndent()
        simulatedOnouLoginJson = """{"token":"onou-jwt"}"""
        simulatedEligibleLocationsStatus = 200
        simulatedEligibleLocationsJson = """
            [
              {
                "id": 102,
                "nameAr": "الإقامة الجامعية الاختبارية 02",
                "nameFr": "Residence 2",
                "wilaya": "05",
                "type": "RESIDENCE",
                "eligibleForAccommodation": true,
                "bookingEligibility": true
              },
              {
                "id": 51,
                "nameAr": "المطعم المركزي الاختباري 01",
                "nameFr": "Restaurant 1",
                "wilaya": "05",
                "type": "RESTAURANT",
                "eligibleForAccommodation": false,
                "bookingEligibility": true
              },
              {
                "id": 999,
                "nameAr": "مطعم غير متاح",
                "nameFr": "Blocked Restaurant",
                "wilaya": "05",
                "type": "RESTAURANT",
                "eligibleForAccommodation": false,
                "bookingEligibility": false
              }
            ]
        """.trimIndent()

        repository.login("TEST_STUDENT_OPENAPI", "secret")
        val state = repository.getSchedulerState()
        assertEquals("05", state.wilayaCode)
        assertEquals(com.hazemdev.hazemtakl.data.model.AccommodationStatus.RESIDENT, state.accommodationStatus)
        assertEquals(listOf(51, 102), state.allowedDepotIds)

        val stored = repository.observeBookingLocations().first()
        assertEquals(3, stored.size)

        val uiState = com.hazemdev.hazemtakl.ui.viewmodel.ReservationDashboardUiState(
            isLoading = false,
            schedulerState = state,
            availableLocations = stored
        )
        // Location 999 has bookingEligibility=false and is excluded from eligibleLocations
        assertEquals(2, uiState.eligibleLocations.size)
        assertTrue(uiState.eligibleLocations.first().isApproved)
        assertEquals(102, uiState.eligibleLocations.first().depotId)
        assertEquals("Residence 2", uiState.eligibleLocations.first().displayName("en"))
    }

    @Test
    fun `falls back to locations directory on 404 eligible-locations and cancels reservation via DELETE`() = runTest {
        simulatedProgresAuthJson = """{"token":"prog-jwt","uuid":"student-uuid-05","wilaya":"05"}"""
        simulatedOnouLoginJson = """{"token":"onou-jwt"}"""
        simulatedEligibleLocationsStatus = 404
        simulatedLocationsDirectoryStatus = 200
        simulatedLocationsDirectoryJson = """
            [
              {
                "id": 51,
                "nameAr": "المطعم المركزي 01",
                "nameFr": "Restaurant 1",
                "wilaya": "05",
                "type": "RESTAURANT",
                "eligibleForAccommodation": false,
                "bookingEligibility": true
              }
            ]
        """.trimIndent()

        repository.login("TEST_STUDENT_FALLBACK", "secret")
        val stored = repository.observeBookingLocations().first()
        assertEquals(1, stored.size)
        assertEquals(51, stored.first().depotId)

        repository.selectBookingLocation(stored.first())
        val targetDate = DateUtilsDz.generateRolling3DayWindow().first()
        repository.reserveSingleMeal(targetDate, MealType.LUNCH)
        assertEquals(1, repository.getCachedReservations().size)

        val cancelRes = repository.cancelReservation(9901)
        assertTrue(cancelRes.accepted)
        assertEquals(listOf("/api/meal-reservations/9901"), capturedDeletePaths)
        assertEquals(0, repository.getCachedReservations().size)
    }
}
