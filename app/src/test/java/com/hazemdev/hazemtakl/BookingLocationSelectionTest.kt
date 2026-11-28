package com.hazemdev.hazemtakl

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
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
import com.hazemdev.hazemtakl.data.model.SchedulerStateModel
import com.hazemdev.hazemtakl.data.model.StudentProfile
import com.hazemdev.hazemtakl.data.remote.MealBookingAttemptResult
import com.hazemdev.hazemtakl.data.remote.ProgresDataSource
import com.hazemdev.hazemtakl.data.repository.ReservationRepository
import com.hazemdev.hazemtakl.data.service.ProgresService
import com.hazemdev.hazemtakl.ui.screens.BookingLocationScreen
import com.hazemdev.hazemtakl.ui.theme.HazemRoyalTheme
import com.hazemdev.hazemtakl.ui.viewmodel.ReservationDashboardUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class TestLocationSecureStorage : SecureStorageContract {
    private val map = mutableMapOf(
        "mat" to "TEST_MATRICULE_LOC",
        "pwd" to "test-secret",
        "prog" to "prog-token",
        "onou" to "onou-token",
        "uuid" to "test-uuid"
    )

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
    }

    override suspend fun hasActiveCredentials(): Boolean = true
    override suspend fun clearAll() = map.clear()
}

private class TestLocationProgresDataSource : ProgresDataSource {
    var shouldFailLocationFetch: Boolean = false
    var returnedResult: BookingLocationsFetchResult = BookingLocationsFetchResult()
    var lastSubmittedDepotId: Int? = null
    var lastSubmittedResidenceId: Int? = null
    val reservations = mutableListOf<MealReservation>()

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
        wilayaCode = returnedResult.wilayaCode ?: wilayaCode,
        accommodationStatus = returnedResult.accommodationStatus,
        residenceId = returnedResult.residenceId,
        residenceName = returnedResult.residenceName,
        discoveredLocations = returnedResult.locations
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
        reservations.toList()

    override suspend fun submitMealReservation(
        onouToken: String,
        uuid: String,
        dateReserve: String,
        mealType: MealType,
        wilayaCode: String,
        depotId: Int,
        residenceId: Int
    ): MealBookingAttemptResult {
        lastSubmittedDepotId = depotId
        lastSubmittedResidenceId = residenceId
        reservations.add(
            MealReservation(
                serverId = 900 + reservations.size,
                dateReserve = dateReserve,
                mealType = mealType,
                mealNameAr = mealType.labelAr,
                depotId = depotId,
                depotName = returnedResult.locations.firstOrNull { it.depotId == depotId }?.name,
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

    override suspend fun fetchAvailableBookingLocations(
        progresToken: String,
        onouToken: String?,
        uuid: String,
        wilayaCode: String?,
        residenceId: Int
    ): BookingLocationsFetchResult {
        if (shouldFailLocationFetch) {
            throw AppException.NetworkException(statusCode = 500)
        }
        return returnedResult
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class BookingLocationSelectionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: HazemDatabase
    private lateinit var gateway: LocalDatabaseGateway
    private lateinit var api: TestLocationProgresDataSource
    private lateinit var service: ProgresService
    private lateinit var repository: ReservationRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, HazemDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        gateway = LocalDatabaseGateway(db)
        api = TestLocationProgresDataSource()
        service = ProgresService(
            dataSource = api,
            secureStorage = TestLocationSecureStorage(),
            database = gateway,
            connectivity = object : ConnectivityChecker {
                override fun hasNetworkConnection(): Boolean = true
            }
        )
        repository = ReservationRepository(
            progresService = service,
            database = gateway,
            secureStorage = TestLocationSecureStorage()
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `1_resident_with_approved_accommodation_displays_badge_and_prioritizes_location`() {
        val approved = BookingLocation(
            id = 1,
            depotId = 56,
            name = "الإقامة الجامعية الاختبارية 06",
            wilayaCode = "05",
            isResidence = true,
            residenceId = 506,
            isApproved = true
        )
        val central = BookingLocation(
            id = 2,
            depotId = 10,
            name = "المطعم المركزي الاختباري",
            wilayaCode = "05",
            isResidence = false
        )
        val uiState = ReservationDashboardUiState(
            isLoading = false,
            schedulerState = SchedulerStateModel(
                studentName = "طالب مقيم",
                wilayaCode = "05",
                accommodationStatus = AccommodationStatus.RESIDENT,
                residenceId = 506,
                residenceName = "الإقامة الجامعية الاختبارية 06"
            ),
            availableLocations = listOf(central, approved)
        )

        assertEquals(56, uiState.eligibleLocations.first().depotId)
        assertTrue(uiState.eligibleLocations.first().isApproved)

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HazemRoyalTheme {
                    BookingLocationScreen(
                        uiState = uiState,
                        onRefreshLocations = {},
                        onConfirmLocation = {},
                        onNavigateToSettings = {},
                        onNavigateBack = {},
                        autoRefreshOnEnter = false
                    )
                }
            }
        }

        composeRule.onNodeWithTag("locations_list")
            .performScrollToNode(hasTestTag("booking_location_card_56"))
        composeRule.onNodeWithTag("booking_location_card_56").assertIsDisplayed()
        composeRule.onNodeWithTag("approved_badge_56", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("إقامتك المعتمدة").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_booking_location_button").assertIsEnabled()
    }

    @Test
    fun `2_non_resident_hides_residence_locations_and_never_shows_approved_badge`() {
        val fakeResidence = BookingLocation(
            id = 1,
            depotId = 56,
            name = "إقامة جامعية غير مؤهلة",
            wilayaCode = "05",
            isResidence = true,
            residenceId = 506,
            isApproved = true
        )
        val central = BookingLocation(
            id = 2,
            depotId = 20,
            name = "المطعم المركزي 01",
            wilayaCode = "05",
            isResidence = false
        )
        val uiState = ReservationDashboardUiState(
            isLoading = false,
            schedulerState = SchedulerStateModel(
                studentName = "طالب خارجي",
                wilayaCode = "05",
                accommodationStatus = AccommodationStatus.NON_RESIDENT
            ),
            availableLocations = listOf(fakeResidence, central)
        )

        assertEquals(1, uiState.eligibleLocations.size)
        assertEquals(20, uiState.eligibleLocations.first().depotId)
        assertFalse(uiState.eligibleLocations.first().isApproved)

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HazemRoyalTheme {
                    BookingLocationScreen(
                        uiState = uiState,
                        onRefreshLocations = {},
                        onConfirmLocation = {},
                        onNavigateToSettings = {},
                        onNavigateBack = {},
                        autoRefreshOnEnter = false
                    )
                }
            }
        }

        composeRule.onNodeWithTag("locations_list")
            .performScrollToNode(hasTestTag("booking_location_card_20"))
        composeRule.onNodeWithTag("booking_location_card_20").assertIsDisplayed()
        composeRule.onNodeWithTag("booking_location_card_56").assertDoesNotExist()
        composeRule.onNodeWithText("إقامتك المعتمدة").assertDoesNotExist()
    }

    @Test
    fun `3_multiple_eligible_locations_allow_switching_and_confirming_selected_card`() {
        val loc1 = BookingLocation(
            id = 1,
            depotId = 101,
            name = "المطعم المركزي 01",
            wilayaCode = "16",
            isResidence = false
        )
        val loc2 = BookingLocation(
            id = 2,
            depotId = 102,
            name = "المطعم المركزي 02",
            wilayaCode = "16",
            isResidence = false
        )
        var confirmedLocation: BookingLocation? = null
        val uiState = ReservationDashboardUiState(
            isLoading = false,
            schedulerState = SchedulerStateModel(
                studentName = "طالب متعدد الخيارات",
                wilayaCode = "16",
                accommodationStatus = AccommodationStatus.NON_RESIDENT
            ),
            availableLocations = listOf(loc1, loc2)
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HazemRoyalTheme {
                    BookingLocationScreen(
                        uiState = uiState,
                        onRefreshLocations = {},
                        onConfirmLocation = { confirmedLocation = it },
                        onNavigateToSettings = {},
                        onNavigateBack = {},
                        autoRefreshOnEnter = false
                    )
                }
            }
        }

        composeRule.onNodeWithTag("confirm_booking_location_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("locations_list")
            .performScrollToNode(hasTestTag("booking_location_card_102"))
        composeRule.onNodeWithTag("booking_location_card_102").performClick()
        composeRule.onNodeWithTag("confirm_booking_location_button").assertIsEnabled()
        composeRule.onNodeWithTag("confirm_booking_location_button").performClick()

        assertEquals(102, confirmedLocation?.depotId)
        assertEquals("المطعم المركزي 02", confirmedLocation?.name)
    }

    @Test
    fun `4_empty_locations_shows_arabic_empty_state_and_disables_confirm_button`() {
        val uiState = ReservationDashboardUiState(
            isLoading = false,
            schedulerState = SchedulerStateModel(
                studentName = "طالب بدون مواقع",
                wilayaCode = "16",
                accommodationStatus = AccommodationStatus.NON_RESIDENT
            ),
            availableLocations = emptyList()
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HazemRoyalTheme {
                    BookingLocationScreen(
                        uiState = uiState,
                        onRefreshLocations = {},
                        onConfirmLocation = {},
                        onNavigateToSettings = {},
                        onNavigateBack = {},
                        autoRefreshOnEnter = false
                    )
                }
            }
        }

        composeRule.onNodeWithTag("locations_empty_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("empty_open_settings_button").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_booking_location_button").assertIsNotEnabled()
    }

    @Test
    fun `5a_api_loading_state_displays_progress_indicator`() {
        val loadingState = ReservationDashboardUiState(
            isLoading = false,
            isLoadingLocations = true,
            availableLocations = emptyList()
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HazemRoyalTheme {
                    BookingLocationScreen(
                        uiState = loadingState,
                        onRefreshLocations = {},
                        onConfirmLocation = {},
                        onNavigateToSettings = {},
                        onNavigateBack = {},
                        autoRefreshOnEnter = false
                    )
                }
            }
        }
        composeRule.onNodeWithTag("locations_loading_indicator").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_booking_location_button").assertIsNotEnabled()
    }

    @Test
    fun `5b_api_error_state_displays_error_and_triggers_retry`() {
        var retried = false
        val errorState = ReservationDashboardUiState(
            isLoading = false,
            isLoadingLocations = false,
            locationErrorMessage = "تعذر الاتصال بخادم الإطعام"
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HazemRoyalTheme {
                    BookingLocationScreen(
                        uiState = errorState,
                        onRefreshLocations = { retried = true },
                        onConfirmLocation = {},
                        onNavigateToSettings = {},
                        onNavigateBack = {},
                        autoRefreshOnEnter = false
                    )
                }
            }
        }
        composeRule.onNodeWithTag("location_error_text").assertIsDisplayed()
        composeRule.onNodeWithTag("retry_locations_button").performClick()
        assertTrue(retried)
    }

    @Test
    fun `6_invalid_location_selection_is_rejected_without_corrupting_state`() = runTest {
        val invalidLoc = BookingLocation(
            depotId = 0,
            name = "",
            wilayaCode = ""
        )
        var caught: AppException.ValidationException? = null
        try {
            repository.selectBookingLocation(invalidLoc)
        } catch (e: AppException.ValidationException) {
            caught = e
        }
        assertTrue(caught != null)
        assertFalse(repository.getSchedulerState().hasValidBookingLocation)
    }

    @Test
    fun `7_successful_location_refresh_selection_and_continuation_to_reservation`() = runTest {
        val approved = BookingLocation(
            depotId = 77,
            name = "الإقامة الجامعية الاختبارية",
            wilayaCode = "31",
            isResidence = true,
            residenceId = 310,
            isApproved = true
        )
        api.returnedResult = BookingLocationsFetchResult(
            accommodationStatus = AccommodationStatus.RESIDENT,
            residenceId = 310,
            residenceName = "الإقامة الجامعية الاختبارية",
            wilayaCode = "31",
            locations = listOf(approved)
        )
        gateway.updateSchedulerState(wilayaCode = "31")

        val fetched = repository.refreshBookingLocations()
        assertEquals(1, fetched.locations.size)

        val storedLocations = repository.observeBookingLocations().first()
        val uiState = ReservationDashboardUiState(
            isLoading = false,
            schedulerState = repository.getSchedulerState(),
            availableLocations = storedLocations
        )
        assertEquals(1, uiState.eligibleLocations.size)
        assertTrue(uiState.eligibleLocations.first().isApproved)

        repository.selectBookingLocation(uiState.eligibleLocations.first())
        val updatedState = repository.getSchedulerState()
        assertEquals("31", updatedState.wilayaCode)
        assertEquals(77, updatedState.depotId)
        assertEquals("الإقامة الجامعية الاختبارية", updatedState.depotName)

        val bookingResult = repository.checkAndBook3Days(isAutomatic = false)
        assertEquals(CheckOutcome.SUCCESS, bookingResult.outcome)
        assertEquals(77, api.lastSubmittedDepotId)
        assertEquals(310, api.lastSubmittedResidenceId)
    }
}
