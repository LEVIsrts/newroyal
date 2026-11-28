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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hazemdev.hazemtakl.core.database.HazemDatabase
import com.hazemdev.hazemtakl.core.database.LocalDatabaseGateway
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
import com.hazemdev.hazemtakl.ui.components.RoyalLocationDropdown
import com.hazemdev.hazemtakl.ui.screens.DashboardScreen
import com.hazemdev.hazemtakl.ui.theme.HazemRoyalTheme
import com.hazemdev.hazemtakl.ui.viewmodel.ReservationDashboardUiState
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

private class FlowTestSecureStorage : SecureStorageContract {
    private val map = mutableMapOf(
        "mat" to "TEST_MATRICULE_FLOW",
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

private class FlowTestProgresDataSource : ProgresDataSource {
    var acceptBooking: Boolean = true
    var rejectMessage: String = "المطعم غير متاح حالياً لهذه الوجبة"
    var submitCallCount: Int = 0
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
        wilayaCode = wilayaCode ?: "05"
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
        fullName = "طالب اختبار التدفق"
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
        submitCallCount++
        if (!acceptBooking) {
            return MealBookingAttemptResult(accepted = false, message = rejectMessage)
        }
        reservations.add(
            MealReservation(
                serverId = 1000 + submitCallCount,
                dateReserve = dateReserve,
                mealType = mealType,
                mealNameAr = mealType.labelAr,
                depotId = depotId,
                depotName = "المطعم الاختباري $depotId",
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
    ): BookingLocationsFetchResult = BookingLocationsFetchResult()
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h568dp-mdpi")
class BookingFlowAndDropdownTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: HazemDatabase
    private lateinit var gateway: LocalDatabaseGateway
    private lateinit var api: FlowTestProgresDataSource
    private lateinit var service: ProgresService
    private lateinit var repository: ReservationRepository

    private val sampleLocations = listOf(
        BookingLocation(
            id = 1,
            depotId = 50,
            name = "الإقامة الجامعية الاختبارية الرئيسية للطلبة المقيمين 06",
            wilayaCode = "05",
            isResidence = true,
            residenceId = 506,
            isApproved = true
        ),
        BookingLocation(
            id = 2,
            depotId = 51,
            name = "المطعم المركزي الجامعي رقم 01 ذو الاسم الطويل جداً للاختبار",
            wilayaCode = "05",
            isResidence = false
        ),
        BookingLocation(
            id = 3,
            depotId = 52,
            name = "المطعم المركزي الجامعي رقم 02",
            wilayaCode = "05",
            isResidence = false
        ),
        BookingLocation(
            id = 4,
            depotId = 53,
            name = "المطعم المركزي الجامعي رقم 03",
            wilayaCode = "05",
            isResidence = false
        ),
        BookingLocation(
            id = 5,
            depotId = 54,
            name = "المطعم المركزي الجامعي رقم 04",
            wilayaCode = "05",
            isResidence = false
        ),
        BookingLocation(
            id = 6,
            depotId = 55,
            name = "المطعم المركزي الجامعي رقم 05 - القطب الجامعي الجديد",
            wilayaCode = "05",
            isResidence = false
        )
    )

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, HazemDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        gateway = LocalDatabaseGateway(db)
        api = FlowTestProgresDataSource()
        service = ProgresService(
            dataSource = api,
            secureStorage = FlowTestSecureStorage(),
            database = gateway,
            connectivity = object : ConnectivityChecker {
                override fun hasNetworkConnection(): Boolean = true
            }
        )
        repository = ReservationRepository(
            progresService = service,
            database = gateway,
            secureStorage = FlowTestSecureStorage()
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `dashboard displays selected location cleanly without duplicate chip list and navigates on change`() {
        var changeLocationClicked = false
        val uiState = ReservationDashboardUiState(
            isLoading = false,
            schedulerState = SchedulerStateModel(
                studentName = "طالب مقيم",
                wilayaCode = "05",
                depotId = 50,
                depotName = sampleLocations.first().name,
                accommodationStatus = AccommodationStatus.RESIDENT,
                residenceId = 506,
                residenceName = sampleLocations.first().name
            ),
            availableLocations = sampleLocations
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HazemRoyalTheme {
                    DashboardScreen(
                        uiState = uiState,
                        langCode = "ar",
                        onCheckAndBook = {},
                        onConfirmSingleBooking = {},
                        onSelectDate = {},
                        onSelectMeal = {},
                        onSyncFromServer = {},
                        onToggleAutoReserve = {},
                        onSelectLocation = {},
                        onNavigateToLocationPicker = { changeLocationClicked = true },
                        onNavigateToHistory = {},
                        onNavigateToSettings = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("selected_location_card").assertIsDisplayed()
        composeRule.onNodeWithTag("selected_location_name_text").assertIsDisplayed()
        composeRule.onNodeWithTag("selected_location_id_text").assertIsDisplayed()
        // Old duplicate inline FilterChip bar must no longer exist
        composeRule.onNodeWithTag("location_chip_50").assertDoesNotExist()
        composeRule.onNodeWithTag("location_chip_51").assertDoesNotExist()

        composeRule.onNodeWithTag("change_location_button").performClick()
        assertTrue(changeLocationClicked)
    }

    @Test
    fun `responsive dropdown opens in overlay, scrolls vertically on small screen, selects item, and closes`() {
        var selectedLocation: BookingLocation? = null
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HazemRoyalTheme {
                    RoyalLocationDropdown(
                        locations = sampleLocations,
                        selectedDepotId = 50,
                        selectedWilayaCode = "05",
                        onSelectLocation = { selectedLocation = it }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("restaurant_dropdown_anchor").assertIsDisplayed()
        composeRule.onNodeWithTag("restaurant_dropdown_menu").assertDoesNotExist()

        composeRule.onNodeWithTag("restaurant_dropdown_anchor").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("restaurant_dropdown_menu").assertIsDisplayed()
        composeRule.onNodeWithTag("dropdown_location_item_55")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(55, selectedLocation?.depotId)
        assertEquals(sampleLocations.last().name, selectedLocation?.name)
        composeRule.onNodeWithTag("restaurant_dropdown_menu").assertDoesNotExist()
    }

    @Test
    fun `confirm booking button enforces disabled, enabled, loading, and already-confirmed states`() {
        val targetDate = DateUtilsDz.generateRolling3DayWindow().first()
        val baseState = ReservationDashboardUiState(
            isLoading = false,
            schedulerState = SchedulerStateModel(
                studentName = "طالب تجريبي",
                wilayaCode = "05",
                depotId = 51,
                depotName = "المطعم المركزي 01",
                accommodationStatus = AccommodationStatus.NON_RESIDENT
            ),
            selectedDate = targetDate,
            selectedMeal = null
        )

        assertFalse(baseState.canConfirmBooking)
        val readyState = baseState.copy(selectedMeal = MealType.LUNCH)
        assertTrue(readyState.canConfirmBooking)
        assertFalse(readyState.copy(isSubmittingBooking = true).canConfirmBooking)
        assertFalse(
            readyState.copy(
                reservations = listOf(
                    MealReservation(
                        dateReserve = targetDate,
                        mealType = MealType.LUNCH,
                        mealNameAr = MealType.LUNCH.labelAr,
                        status = ReservationStatus.CONFIRMED,
                        verifiedAt = "2026-11-28T10:00:00Z"
                    )
                )
            ).canConfirmBooking
        )

        var selectedMealClicked: MealType? = null
        var confirmClicked = false
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HazemRoyalTheme {
                    DashboardScreen(
                        uiState = readyState,
                        langCode = "ar",
                        onCheckAndBook = {},
                        onConfirmSingleBooking = { confirmClicked = true },
                        onSelectDate = {},
                        onSelectMeal = { selectedMealClicked = it },
                        onSyncFromServer = {},
                        onToggleAutoReserve = {},
                        onSelectLocation = {},
                        onNavigateToLocationPicker = {},
                        onNavigateToHistory = {},
                        onNavigateToSettings = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("meal_card_DINNER"))
        composeRule.onNodeWithTag("meal_card_DINNER").performClick()
        assertEquals(MealType.DINNER, selectedMealClicked)

        composeRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("confirm_booking_button"))
        composeRule.onNodeWithTag("confirm_booking_button")
            .assertIsEnabled()
            .performClick()
        assertTrue(confirmClicked)
    }

    @Test
    fun `confirm booking button stays disabled when meal selection is missing`() {
        val targetDate = DateUtilsDz.generateRolling3DayWindow().first()
        val missingMealState = ReservationDashboardUiState(
            isLoading = false,
            schedulerState = SchedulerStateModel(
                studentName = "طالب تجريبي",
                wilayaCode = "05",
                depotId = 51,
                depotName = "المطعم المركزي 01",
                accommodationStatus = AccommodationStatus.NON_RESIDENT
            ),
            selectedDate = targetDate,
            selectedMeal = null
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HazemRoyalTheme {
                    DashboardScreen(
                        uiState = missingMealState,
                        langCode = "ar",
                        onCheckAndBook = {},
                        onConfirmSingleBooking = {},
                        onSelectDate = {},
                        onSelectMeal = {},
                        onSyncFromServer = {},
                        onToggleAutoReserve = {},
                        onSelectLocation = {},
                        onNavigateToLocationPicker = {},
                        onNavigateToHistory = {},
                        onNavigateToSettings = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasTestTag("confirm_booking_button"))
        composeRule.onNodeWithTag("confirm_booking_button")
            .assertIsNotEnabled()
    }

    @Test
    fun `single meal reservation prevents duplicate backend calls and surfaces Arabic error on rejection`() = runTest {
        gateway.updateSchedulerState(
            wilayaCode = "05",
            depotId = 51,
            depotName = "المطعم المركزي 01",
            accommodationStatus = AccommodationStatus.NON_RESIDENT
        )
        val date = DateUtilsDz.generateRolling3DayWindow().first()

        // 1. Rejection surfaces Arabic message and does not falsely succeed
        api.acceptBooking = false
        api.rejectMessage = "الحجز مغلق لهذا المطعم حالياً"
        val rejected = repository.reserveSingleMeal(date, MealType.LUNCH)
        assertEquals(CheckOutcome.FAILURE, rejected.outcome)
        assertEquals("الحجز مغلق لهذا المطعم حالياً", rejected.errorMessage)
        assertEquals(1, api.submitCallCount)

        // 2. Genuine acceptance + backend verification confirms reservation
        api.acceptBooking = true
        val confirmed = repository.reserveSingleMeal(date, MealType.LUNCH)
        assertEquals(CheckOutcome.SUCCESS, confirmed.outcome)
        assertEquals(2, api.submitCallCount)

        // 3. Re-submitting same (date, meal) prevents duplicate submission
        val duplicate = repository.reserveSingleMeal(date, MealType.LUNCH)
        assertEquals(CheckOutcome.ALREADY_UP_TO_DATE, duplicate.outcome)
        assertEquals(2, api.submitCallCount)
    }
}
