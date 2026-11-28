package com.hazemdev.hazemtakl

import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.hazemdev.hazemtakl.data.model.AccommodationStatus
import com.hazemdev.hazemtakl.data.model.BookingLocation
import com.hazemdev.hazemtakl.data.model.MealType
import com.hazemdev.hazemtakl.ui.components.HazemRoyalBrandBanner
import com.hazemdev.hazemtakl.ui.components.RoyalActionButton
import com.hazemdev.hazemtakl.ui.screens.BookingLocationScreen
import com.hazemdev.hazemtakl.ui.screens.DashboardScreen
import com.hazemdev.hazemtakl.ui.screens.LoginScreen
import com.hazemdev.hazemtakl.ui.screens.ReservationDetailScreen
import com.hazemdev.hazemtakl.ui.screens.SettingsScreen
import com.hazemdev.hazemtakl.ui.theme.HazemRoyalColors
import com.hazemdev.hazemtakl.ui.theme.HazemRoyalTheme
import com.hazemdev.hazemtakl.ui.viewmodel.AuthSessionState
import com.hazemdev.hazemtakl.ui.viewmodel.AuthViewModel
import com.hazemdev.hazemtakl.ui.viewmodel.ReservationDashboardUiState
import com.hazemdev.hazemtakl.ui.viewmodel.ReservationViewModel
import kotlinx.serialization.Serializable

@Serializable
data object DashboardRoute

@Serializable
data class BookingLocationRoute(val continueToBooking: Boolean = false)

@Serializable
data object ReservationDetailRoute

@Serializable
data object SettingsRoute

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        val container = (application as HazemRoyalApplication).container
        val savedLocale = container.preferencesManager.localeCode.value
        applyAppLocale(savedLocale)

        setContent {
            val langCode by container.preferencesManager.localeCode.collectAsStateWithLifecycle()
            val bioLockEnabled by container.preferencesManager.biometricLockEnabled.collectAsStateWithLifecycle()

            val authViewModel: AuthViewModel = viewModel(
                factory = AuthViewModel.Factory(
                    repository = container.reservationRepository,
                    schedulerService = container.schedulerService
                )
            )
            val authState by authViewModel.uiState.collectAsStateWithLifecycle()

            val layoutDirection = if (langCode == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                HazemRoyalTheme {
                    when (authState.sessionState) {
                        AuthSessionState.Loading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(HazemRoyalColors.DarkBg),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = HazemRoyalColors.PrimaryRed)
                            }
                        }

                        AuthSessionState.Unauthenticated -> {
                            LoginScreen(
                                authState = authState,
                                langCode = langCode,
                                onLogin = { matricule, password ->
                                    authViewModel.login(matricule, password)
                                }
                            )
                        }

                        AuthSessionState.Authenticated -> {
                            BiometricGate(
                                biometricLockEnabled = bioLockEnabled,
                                onTriggerBiometric = { title, subtitle, onResult ->
                                    container.biometricHelper.authenticate(
                                        activity = this@MainActivity,
                                        title = title,
                                        subtitle = subtitle,
                                        onResult = onResult
                                    )
                                }
                            ) {
                                val reservationViewModel: ReservationViewModel = viewModel(
                                    factory = ReservationViewModel.Factory(
                                        repository = container.reservationRepository,
                                        schedulerService = container.schedulerService
                                    )
                                )
                                val reservationState by reservationViewModel.uiState.collectAsStateWithLifecycle()

                                AuthenticatedNavHost(
                                    reservationState = reservationState,
                                    langCode = langCode,
                                    biometricLockEnabled = bioLockEnabled,
                                    onCheckAndBook = { reservationViewModel.checkAndBook3Days(langCode) },
                                    onConfirmSingleBooking = { reservationViewModel.confirmSingleReservation(langCode) },
                                    onSelectDate = { date -> reservationViewModel.selectDate(date) },
                                    onSelectMeal = { meal -> reservationViewModel.selectMeal(meal) },
                                    onSyncFromServer = { reservationViewModel.syncFromServer(langCode) },
                                    onCancelReservation = { reservationId ->
                                        reservationViewModel.cancelReservation(reservationId, langCode)
                                    },
                                    onRefreshLocations = { reservationViewModel.refreshBookingLocations(langCode) },
                                    onToggleAutoReserve = { enabled ->
                                        reservationViewModel.toggleAutoReserve(enabled)
                                    },
                                    onSelectLocation = { location, onConfirmed ->
                                        reservationViewModel.selectLocation(location, langCode, onConfirmed)
                                    },
                                    onUpdateSettings = { wilaya, depot, depotName, excludeSat, status, resId, clearRes, resName ->
                                        reservationViewModel.updateSettings(
                                            wilayaCode = wilaya,
                                            depotId = depot,
                                            depotName = depotName,
                                            excludeSaturday = excludeSat,
                                            accommodationStatus = status,
                                            residenceId = resId,
                                            clearResidence = clearRes,
                                            residenceName = resName
                                        )
                                    },
                                    onSetBiometricLock = { enabled ->
                                        container.preferencesManager.setBiometricLockEnabled(enabled)
                                    },
                                    onSetLanguage = { code ->
                                        container.preferencesManager.setLocaleCode(code)
                                        applyAppLocale(code)
                                    },
                                    onClearDataAndLogout = {
                                        authViewModel.logout(clearAll = true)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun applyAppLocale(langCode: String) {
        val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        if (current != langCode) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(langCode))
        }
    }
}

@Composable
private fun BiometricGate(
    biometricLockEnabled: Boolean,
    onTriggerBiometric: (title: String, subtitle: String, onResult: (Boolean) -> Unit) -> Unit,
    content: @Composable () -> Unit
) {
    var unlocked by rememberSaveable { mutableStateOf(!biometricLockEnabled) }
    var promptCompletedOnce by rememberSaveable { mutableStateOf(false) }

    val unlockTitle = stringResource(R.string.unlock_app)
    val unlockSubtitle = stringResource(R.string.biometric_prompt_subtitle)

    LaunchedEffect(biometricLockEnabled) {
        if (!biometricLockEnabled) {
            unlocked = true
        } else if (!unlocked && !promptCompletedOnce) {
            onTriggerBiometric(unlockTitle, unlockSubtitle) { ok ->
                unlocked = ok
                promptCompletedOnce = true
            }
        }
    }

    if (unlocked) {
        content()
        return
    }

    if (!promptCompletedOnce) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(HazemRoyalColors.DarkBg),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = HazemRoyalColors.PrimaryRed)
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HazemRoyalColors.DarkBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            HazemRoyalBrandBanner(height = 110.dp)
            Spacer(modifier = Modifier.height(24.dp))
            RoyalActionButton(
                label = unlockTitle,
                icon = ImageVector.vectorResource(R.drawable.ic_fingerprint),
                onClick = {
                    onTriggerBiometric(unlockTitle, unlockSubtitle) { ok ->
                        unlocked = ok
                    }
                },
                testTag = "unlock_biometric_button"
            )
        }
    }
}

@Composable
private fun AuthenticatedNavHost(
    reservationState: ReservationDashboardUiState,
    langCode: String,
    biometricLockEnabled: Boolean,
    onCheckAndBook: () -> Unit,
    onConfirmSingleBooking: () -> Unit,
    onSelectDate: (String) -> Unit,
    onSelectMeal: (MealType) -> Unit,
    onSyncFromServer: () -> Unit,
    onCancelReservation: (Int) -> Unit,
    onRefreshLocations: () -> Unit,
    onToggleAutoReserve: (Boolean) -> Unit,
    onSelectLocation: (BookingLocation, onConfirmed: (() -> Unit)?) -> Unit,
    onUpdateSettings: (
        wilayaCode: String?,
        depotId: Int?,
        depotName: String?,
        excludeSaturday: Boolean?,
        accommodationStatus: AccommodationStatus?,
        residenceId: Int?,
        clearResidence: Boolean,
        residenceName: String?
    ) -> Unit,
    onSetBiometricLock: (Boolean) -> Unit,
    onSetLanguage: (String) -> Unit,
    onClearDataAndLogout: () -> Unit
) {
    val navController = rememberNavController()
    var guidedToLocationPickerOnce by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(
        reservationState.isLoading,
        reservationState.schedulerState.hasValidBookingLocation,
        reservationState.eligibleLocations.size
    ) {
        if (!guidedToLocationPickerOnce &&
            !reservationState.isLoading &&
            !reservationState.schedulerState.hasValidBookingLocation &&
            reservationState.eligibleLocations.isNotEmpty()
        ) {
            guidedToLocationPickerOnce = true
            navController.navigate(BookingLocationRoute(continueToBooking = false)) {
                launchSingleTop = true
            }
        }
    }

    val slideDirectionStart = AnimatedContentTransitionScope.SlideDirection.Start
    val slideDirectionEnd = AnimatedContentTransitionScope.SlideDirection.End

    NavHost(
        navController = navController,
        startDestination = DashboardRoute,
        enterTransition = {
            slideIntoContainer(slideDirectionStart, animationSpec = tween(220)) +
                fadeIn(animationSpec = tween(220))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(180))
        },
        popEnterTransition = {
            fadeIn(animationSpec = tween(180))
        },
        popExitTransition = {
            slideOutOfContainer(slideDirectionEnd, animationSpec = tween(180)) +
                fadeOut(animationSpec = tween(180))
        }
    ) {
        composable<DashboardRoute> {
            DashboardScreen(
                uiState = reservationState,
                langCode = langCode,
                onCheckAndBook = onCheckAndBook,
                onConfirmSingleBooking = onConfirmSingleBooking,
                onSelectDate = onSelectDate,
                onSelectMeal = onSelectMeal,
                onSyncFromServer = onSyncFromServer,
                onToggleAutoReserve = onToggleAutoReserve,
                onSelectLocation = { loc -> onSelectLocation(loc, null) },
                onNavigateToLocationPicker = { continueToBooking ->
                    navController.navigate(BookingLocationRoute(continueToBooking = continueToBooking)) {
                        launchSingleTop = true
                    }
                },
                onNavigateToHistory = {
                    navController.navigate(ReservationDetailRoute) {
                        launchSingleTop = true
                    }
                },
                onNavigateToSettings = {
                    navController.navigate(SettingsRoute) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable<BookingLocationRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<BookingLocationRoute>()
            BookingLocationScreen(
                uiState = reservationState,
                onRefreshLocations = onRefreshLocations,
                onConfirmLocation = { location ->
                    onSelectLocation(location) {
                        navController.popBackStack()
                        if (route.continueToBooking) {
                            onCheckAndBook()
                        }
                    }
                },
                onNavigateToSettings = {
                    navController.navigate(SettingsRoute) {
                        launchSingleTop = true
                    }
                },
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable<ReservationDetailRoute> {
            ReservationDetailScreen(
                uiState = reservationState,
                onRefreshFromServer = onSyncFromServer,
                onNavigateBack = { navController.popBackStack() },
                onCancelReservation = onCancelReservation
            )
        }

        composable<SettingsRoute> {
            SettingsScreen(
                uiState = reservationState,
                currentLangCode = langCode,
                biometricLockEnabled = biometricLockEnabled,
                onUpdateSettings = onUpdateSettings,
                onSetBiometricLock = onSetBiometricLock,
                onSetLanguage = onSetLanguage,
                onClearDataAndLogout = onClearDataAndLogout,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
