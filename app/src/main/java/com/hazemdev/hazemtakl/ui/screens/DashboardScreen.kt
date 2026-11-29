package com.hazemdev.hazemtakl.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hazemdev.hazemtakl.R
import com.hazemdev.hazemtakl.data.model.AccommodationStatus
import com.hazemdev.hazemtakl.data.model.BookingLocation
import com.hazemdev.hazemtakl.data.model.MealReservation
import com.hazemdev.hazemtakl.data.model.MealType
import com.hazemdev.hazemtakl.data.model.ReservationStatus
import com.hazemdev.hazemtakl.ui.components.HazemRoyalBrandBanner
import com.hazemdev.hazemtakl.ui.components.RoyalActionButton
import com.hazemdev.hazemtakl.ui.components.RoyalDiagonalDivider
import com.hazemdev.hazemtakl.ui.components.RoyalLayeredCard
import com.hazemdev.hazemtakl.ui.components.RoyalLocationDropdown
import com.hazemdev.hazemtakl.ui.components.RoyalSectionHeader
import com.hazemdev.hazemtakl.ui.components.RoyalStatePanel
import com.hazemdev.hazemtakl.ui.components.RoyalTopAppBar
import com.hazemdev.hazemtakl.ui.theme.CairoFontFamily
import com.hazemdev.hazemtakl.ui.theme.HazemRoyalColors
import com.hazemdev.hazemtakl.ui.viewmodel.ReservationDashboardUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    uiState: ReservationDashboardUiState,
    langCode: String,
    onCheckAndBook: () -> Unit,
    onConfirmSingleBooking: () -> Unit,
    onSelectDate: (String) -> Unit,
    onSelectMeal: (MealType) -> Unit,
    onSyncFromServer: () -> Unit,
    onToggleAutoReserve: (Boolean) -> Unit,
    onSelectLocation: (BookingLocation) -> Unit,
    onNavigateToLocationPicker: (continueToBooking: Boolean) -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    var showConsentDialog by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onToggleAutoReserve(true)
    }

    fun enableAutoReserveWithPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onToggleAutoReserve(true)
        }
    }

    if (showConsentDialog) {
        AlertDialog(
            onDismissRequest = { showConsentDialog = false },
            containerColor = HazemRoyalColors.SecondaryBg,
            title = {
                Text(
                    text = stringResource(R.string.auto_consent_title),
                    color = HazemRoyalColors.BrightGold,
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.auto_consent_body),
                    color = HazemRoyalColors.PureWhite,
                    fontFamily = CairoFontFamily
                )
            },
            confirmButton = {
                FilledTonalButton(
                    onClick = {
                        showConsentDialog = false
                        enableAutoReserveWithPermission()
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = HazemRoyalColors.PrimaryRed,
                        contentColor = HazemRoyalColors.PureWhite
                    )
                ) {
                    Text(
                        text = stringResource(R.string.confirm),
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showConsentDialog = false }) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = HazemRoyalColors.SecondaryText,
                        fontFamily = CairoFontFamily
                    )
                }
            }
        )
    }

    Scaffold(
        containerColor = HazemRoyalColors.DarkBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            RoyalTopAppBar(
                titleContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HazemRoyalBrandBanner(height = 36.dp, compact = true)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "HAZEM ROYAL",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 17.sp,
                            letterSpacing = 0.8.sp,
                            color = HazemRoyalColors.PureWhite
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onNavigateToHistory,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("history_nav_button")
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(R.drawable.ic_receipt_long),
                            contentDescription = stringResource(R.string.reservations_details),
                            tint = HazemRoyalColors.BrightGold
                        )
                    }
                    IconButton(
                        onClick = onNavigateToSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_nav_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.settings_title),
                            tint = HazemRoyalColors.PureWhite
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = HazemRoyalColors.PrimaryRed)
            }
            return@Scaffold
        }

        val windowDates = uiState.windowDates
        val selectedDate = uiState.effectiveSelectedDate
        val pullState = rememberPullToRefreshState()

        PullToRefreshBox(
            isRefreshing = uiState.isBusy,
            onRefresh = onSyncFromServer,
            state = pullState,
            indicator = {
                Indicator(
                    modifier = Modifier.align(Alignment.TopCenter),
                    isRefreshing = uiState.isBusy,
                    state = pullState,
                    containerColor = HazemRoyalColors.SecondaryBg,
                    color = HazemRoyalColors.BrightGold
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxSize()
                        .testTag("dashboard_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Authenticated Student & Eligibility Card
                    item(key = "student_card") {
                        val s = uiState.schedulerState
                        RoyalLayeredCard(
                            borderColor = HazemRoyalColors.MetallicGold.copy(alpha = 0.55f),
                            showAccentStrip = true,
                            accentStripColor = HazemRoyalColors.PrimaryRed
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(HazemRoyalColors.DeepRed)
                                            .border(1.3.dp, HazemRoyalColors.MetallicGold, RoundedCornerShape(8.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = ImageVector.vectorResource(R.drawable.ic_restaurant),
                                            contentDescription = null,
                                            tint = HazemRoyalColors.PureWhite
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = s.studentName?.takeIf { it.isNotBlank() }
                                                ?: s.studentMatricule?.takeIf { it.isNotBlank() }
                                                ?: "HAZEM ROYAL",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = HazemRoyalColors.PureWhite,
                                            fontFamily = CairoFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 15.5.sp
                                        )
                                        val identityParts = listOfNotNull(
                                            s.studentMatricule?.takeIf { it.isNotBlank() && it != s.studentName },
                                            s.establishmentName?.takeIf { it.isNotBlank() }
                                        )
                                        if (identityParts.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = identityParts.joinToString(" • "),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                color = HazemRoyalColors.SecondaryText,
                                                fontFamily = CairoFontFamily,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onNavigateToSettings,
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = ImageVector.vectorResource(R.drawable.ic_tune),
                                            contentDescription = stringResource(R.string.settings_title),
                                            tint = HazemRoyalColors.BrightGold
                                        )
                                    }
                                }

                                // Eligibility Status Pill (full-width wrapping for small screens)
                                val eligibilityLabel = when (s.accommodationStatus) {
                                    AccommodationStatus.RESIDENT -> {
                                        val resDetail = s.residenceName?.takeIf { it.isNotBlank() }
                                            ?: s.residenceId?.let { "#$it" }
                                        if (resDetail != null) {
                                            "${stringResource(R.string.eligibility_resident)} • $resDetail"
                                        } else {
                                            stringResource(R.string.eligibility_resident)
                                        }
                                    }
                                    AccommodationStatus.NON_RESIDENT -> stringResource(R.string.eligibility_non_resident)
                                    AccommodationStatus.UNSPECIFIED -> null
                                }
                                if (eligibilityLabel != null) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(HazemRoyalColors.DarkBg)
                                            .border(
                                                1.dp,
                                                if (s.accommodationStatus == AccommodationStatus.RESIDENT) {
                                                    HazemRoyalColors.MetallicGold.copy(alpha = 0.65f)
                                                } else {
                                                    HazemRoyalColors.BorderDark
                                                },
                                                RoundedCornerShape(6.dp)
                                            )
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (s.accommodationStatus == AccommodationStatus.RESIDENT) {
                                                Icons.Rounded.Home
                                            } else {
                                                Icons.Rounded.LocationOn
                                            },
                                            contentDescription = null,
                                            tint = HazemRoyalColors.BrightGold,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = eligibilityLabel,
                                            color = HazemRoyalColors.PureWhite,
                                            fontFamily = CairoFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 1b. Unified Selected Booking Location Display (or Missing Location CTA)
                    if (uiState.schedulerState.hasValidBookingLocation) {
                        item(key = "selected_location_card") {
                            val s = uiState.schedulerState
                            val activeLocation = uiState.dropdownLocations.firstOrNull {
                                it.depotId == s.depotId && it.wilayaCode == s.wilayaCode
                            }
                            val isApprovedActive = activeLocation?.isApproved == true ||
                                (s.accommodationStatus == AccommodationStatus.RESIDENT &&
                                    !s.residenceName.isNullOrBlank() &&
                                    s.depotName == s.residenceName)

                            RoyalLayeredCard(
                                borderColor = if (isApprovedActive) {
                                    HazemRoyalColors.MetallicGold
                                } else {
                                    HazemRoyalColors.PrimaryRed.copy(alpha = 0.7f)
                                },
                                showAccentStrip = true,
                                accentStripColor = if (isApprovedActive) {
                                    HazemRoyalColors.MetallicGold
                                } else {
                                    HazemRoyalColors.PrimaryRed
                                },
                                modifier = Modifier.testTag("selected_location_card")
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = stringResource(R.string.selected_location_label),
                                            color = HazemRoyalColors.SecondaryText,
                                            fontFamily = CairoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(HazemRoyalColors.DeepRed.copy(alpha = 0.45f))
                                                .border(
                                                    1.dp,
                                                    HazemRoyalColors.PrimaryRed,
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .clickable { onNavigateToLocationPicker(false) }
                                                .minimumInteractiveComponentSize()
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                                .testTag("change_location_button"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.LocationOn,
                                                contentDescription = null,
                                                tint = HazemRoyalColors.BrightGold,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = stringResource(R.string.change_location_action),
                                                color = HazemRoyalColors.PureWhite,
                                                fontFamily = CairoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = s.depotName?.takeIf { it.isNotBlank() } ?: "#${s.depotId}",
                                        color = HazemRoyalColors.PureWhite,
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("selected_location_name_text")
                                    )

                                    Spacer(modifier = Modifier.height(6.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (isApprovedActive) {
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(HazemRoyalColors.MetallicGold.copy(alpha = 0.22f))
                                                    .border(
                                                        1.dp,
                                                        HazemRoyalColors.BrightGold.copy(alpha = 0.8f),
                                                        RoundedCornerShape(5.dp)
                                                    )
                                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Star,
                                                    contentDescription = null,
                                                    tint = HazemRoyalColors.BrightGold,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = stringResource(R.string.approved_accommodation_badge),
                                                    color = HazemRoyalColors.BrightGold,
                                                    fontFamily = CairoFontFamily,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 10.5.sp
                                                )
                                            }
                                        }
                                        Text(
                                            text = "#${s.depotId} • ${s.wilayaCode}",
                                            color = HazemRoyalColors.BrightGold,
                                            fontFamily = CairoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.testTag("selected_location_id_text")
                                        )
                                    }

                                    if (uiState.dropdownLocations.size > 1) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        RoyalLocationDropdown(
                                            locations = uiState.dropdownLocations,
                                            selectedDepotId = s.depotId,
                                            selectedWilayaCode = s.wilayaCode,
                                            onSelectLocation = onSelectLocation,
                                            label = stringResource(R.string.restaurant_dropdown_label),
                                            anchorTestTag = "restaurant_dropdown_anchor",
                                            menuTestTag = "restaurant_dropdown_menu"
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        item(key = "missing_location_banner") {
                            RoyalLayeredCard(
                                borderColor = HazemRoyalColors.BrightGold,
                                showAccentStrip = true,
                                accentStripColor = HazemRoyalColors.BrightGold
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Warning,
                                            contentDescription = null,
                                            tint = HazemRoyalColors.BrightGold
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = stringResource(R.string.no_location_title),
                                            color = HazemRoyalColors.BrightGold,
                                            fontFamily = CairoFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.no_location_body),
                                        color = HazemRoyalColors.PureWhite,
                                        fontFamily = CairoFontFamily,
                                        fontSize = 12.5.sp,
                                        lineHeight = 18.sp
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    FilledTonalButton(
                                        onClick = { onNavigateToLocationPicker(true) },
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = HazemRoyalColors.PrimaryRed,
                                            contentColor = HazemRoyalColors.PureWhite
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("configure_location_button")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.choose_or_change_location),
                                            fontFamily = CairoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Success / Error Feedback Banners
                    if (!uiState.bookingSuccessMessage.isNullOrBlank()) {
                        item(key = "success_banner") {
                            RoyalLayeredCard(
                                borderColor = HazemRoyalColors.SuccessGreen,
                                showAccentStrip = true,
                                accentStripColor = HazemRoyalColors.SuccessGreen,
                                modifier = Modifier.testTag("booking_success_banner")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = HazemRoyalColors.SuccessGreen
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = uiState.bookingSuccessMessage,
                                        color = HazemRoyalColors.PureWhite,
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp
                                    )
                                }
                            }
                        }
                    }

                    if (!uiState.errorMessage.isNullOrBlank()) {
                        item(key = "error_banner") {
                            RoyalLayeredCard(
                                borderColor = HazemRoyalColors.PrimaryRed,
                                showAccentStrip = true,
                                accentStripColor = HazemRoyalColors.PrimaryRed,
                                modifier = Modifier.testTag("booking_error_banner")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = HazemRoyalColors.PrimaryRed
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = uiState.errorMessage,
                                        color = HazemRoyalColors.PureWhite,
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.5.sp
                                    )
                                }
                            }
                        }
                    }

                    // 3. Stats & Primary Booking CTA
                    item(key = "stats_cta") {
                        val s = uiState.schedulerState
                        RoyalLayeredCard(borderColor = HazemRoyalColors.BorderDark) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    StatTile(
                                        label = stringResource(R.string.last_reserved_date),
                                        value = s.lastReservedDate ?: stringResource(R.string.not_set),
                                        accent = HazemRoyalColors.BrightGold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatTile(
                                        label = stringResource(R.string.next_scheduled_run),
                                        value = s.nextScheduledRunDate ?: stringResource(R.string.not_set),
                                        accent = HazemRoyalColors.PureWhite,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                RoyalActionButton(
                                    label = if (uiState.isBusy) {
                                        stringResource(R.string.checking_now)
                                    } else {
                                        stringResource(R.string.check_and_book_now)
                                    },
                                    icon = ImageVector.vectorResource(R.drawable.ic_bolt),
                                    isLoading = uiState.isBusy,
                                    enabled = s.hasValidBookingLocation && !uiState.isSubmittingBooking,
                                    onClick = onCheckAndBook,
                                    testTag = "check_and_book_button"
                                )
                            }
                        }
                    }

                    // 4. Auto-Reserve Toggle
                    item(key = "auto_reserve_toggle") {
                        val enabled = uiState.schedulerState.autoReserveEnabled
                        RoyalLayeredCard(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = ImageVector.vectorResource(R.drawable.ic_schedule),
                                    contentDescription = null,
                                    tint = HazemRoyalColors.BrightGold
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.auto_reserve_title),
                                        color = HazemRoyalColors.PureWhite,
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.5.sp
                                    )
                                    Text(
                                        text = stringResource(R.string.auto_reserve_subtitle),
                                        color = HazemRoyalColors.SecondaryText,
                                        fontFamily = CairoFontFamily,
                                        fontSize = 12.5.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = enabled,
                                    onCheckedChange = { newValue ->
                                        if (newValue) {
                                            showConsentDialog = true
                                        } else {
                                            onToggleAutoReserve(false)
                                        }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = HazemRoyalColors.BrightGold,
                                        checkedTrackColor = HazemRoyalColors.PrimaryRed,
                                        uncheckedThumbColor = HazemRoyalColors.SecondaryText,
                                        uncheckedTrackColor = HazemRoyalColors.DarkBg
                                    ),
                                    modifier = Modifier.testTag("auto_reserve_switch")
                                )
                            }
                        }
                    }

                    // 5. Divider & Rolling 3-Day Window Section
                    item(key = "window_header") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            RoyalDiagonalDivider()
                            Spacer(modifier = Modifier.height(10.dp))
                            RoyalSectionHeader(
                                title = stringResource(R.string.window_3_days),
                                icon = ImageVector.vectorResource(R.drawable.ic_calendar_month),
                                trailing = {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .border(
                                                1.dp,
                                                HazemRoyalColors.MetallicGold.copy(alpha = 0.6f),
                                                RoundedCornerShape(6.dp)
                                            )
                                            .clickable(onClick = onNavigateToHistory)
                                            .minimumInteractiveComponentSize()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = ImageVector.vectorResource(R.drawable.ic_history),
                                            contentDescription = stringResource(R.string.reservations_details),
                                            tint = HazemRoyalColors.BrightGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = HazemRoyalColors.BrightGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            )
                        }
                    }

                    if (windowDates.isNotEmpty()) {
                        item(key = "window_dates_and_meals") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    windowDates.forEachIndexed { index, dateStr ->
                                        val isSelected = dateStr == selectedDate
                                        val bgColor by animateColorAsState(
                                            targetValue = if (isSelected) {
                                                HazemRoyalColors.PrimaryRed
                                            } else {
                                                HazemRoyalColors.SecondaryBg
                                            },
                                            animationSpec = tween(160),
                                            label = "pill_bg"
                                        )
                                        val borderColor by animateColorAsState(
                                            targetValue = if (isSelected) {
                                                HazemRoyalColors.BrightGold
                                            } else {
                                                HazemRoyalColors.BorderDark
                                            },
                                            animationSpec = tween(160),
                                            label = "pill_border"
                                        )

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .drawBehind {
                                                    if (isSelected) {
                                                        val offset = 3.dp.toPx()
                                                        val corner = 8.dp.toPx()
                                                        drawRoundRect(
                                                            color = HazemRoyalColors.PureBlack,
                                                            topLeft = Offset(offset, offset),
                                                            size = size,
                                                            cornerRadius = CornerRadius(corner, corner)
                                                        )
                                                    }
                                                }
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(bgColor)
                                                .border(
                                                    width = if (isSelected) 1.8.dp else 1.2.dp,
                                                    color = borderColor,
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                                .clickable { onSelectDate(dateStr) }
                                                .padding(vertical = 10.dp, horizontal = 6.dp)
                                                .testTag("date_pill_$index"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = dateStr,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = HazemRoyalColors.PureWhite,
                                                fontFamily = CairoFontFamily,
                                                fontWeight = if (isSelected) FontWeight.Black else FontWeight.SemiBold,
                                                fontSize = 12.5.sp
                                            )
                                        }
                                    }
                                }

                                if (selectedDate != null) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    SelectedDayMealsCard(
                                        date = selectedDate,
                                        reservations = uiState.reservations,
                                        selectedMeal = uiState.selectedMeal,
                                        canConfirmBooking = uiState.canConfirmBooking,
                                        isSubmittingBooking = uiState.isSubmittingBooking,
                                        isSelectedMealConfirmed = uiState.isSelectedMealConfirmed,
                                        onSelectMeal = onSelectMeal,
                                        onConfirmSingleBooking = onConfirmSingleBooking
                                    )
                                }
                            }
                        }
                    }

                    // 6. Recent Activity Logs
                    item(key = "activity_header") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            RoyalSectionHeader(
                                title = stringResource(R.string.recent_activity),
                                icon = ImageVector.vectorResource(R.drawable.ic_bolt)
                            )
                        }
                    }

                    if (uiState.activityLogs.isEmpty()) {
                        item(key = "empty_activity") {
                            RoyalStatePanel(
                                icon = ImageVector.vectorResource(R.drawable.ic_hourglass_empty),
                                message = stringResource(R.string.no_activity_yet)
                            )
                        }
                    } else {
                        items(
                            items = uiState.activityLogs.take(15),
                            key = { log -> log.id ?: log.createdAt.hashCode() }
                        ) { log ->
                            val isSuccess = log.status == "success"
                            val isPartial = log.status == "partial"
                            val accent = when {
                                isSuccess -> HazemRoyalColors.SuccessGreen
                                isPartial -> HazemRoyalColors.BrightGold
                                else -> HazemRoyalColors.PrimaryRed
                            }
                            val statusIcon = when {
                                isSuccess -> Icons.Outlined.CheckCircle
                                isPartial -> Icons.Outlined.Info
                                else -> ImageVector.vectorResource(R.drawable.ic_error_outline)
                            }

                            RoyalLayeredCard(
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                showAccentStrip = true,
                                accentStripColor = accent
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = statusIcon,
                                        contentDescription = null,
                                        tint = accent
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = log.title,
                                            color = HazemRoyalColors.PureWhite,
                                            fontFamily = CairoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        if (!log.details.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = log.details,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                color = HazemRoyalColors.SecondaryText,
                                                fontFamily = CairoFontFamily,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(HazemRoyalColors.DarkBg)
            .border(1.dp, HazemRoyalColors.BorderDark, RoundedCornerShape(8.dp))
            .padding(10.dp)
    ) {
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = HazemRoyalColors.SecondaryText,
            fontFamily = CairoFontFamily,
            fontSize = 11.5.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = accent,
            fontFamily = CairoFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.5.sp
        )
    }
}

@Composable
private fun SelectedDayMealsCard(
    date: String,
    reservations: List<MealReservation>,
    selectedMeal: MealType?,
    canConfirmBooking: Boolean,
    isSubmittingBooking: Boolean,
    isSelectedMealConfirmed: Boolean,
    onSelectMeal: (MealType) -> Unit,
    onConfirmSingleBooking: () -> Unit
) {
    val dayMeals = reservations.filter {
        it.dateReserve == date && it.status == ReservationStatus.CONFIRMED
    }
    val hasB = dayMeals.any { it.mealType == MealType.BREAKFAST }
    val hasL = dayMeals.any { it.mealType == MealType.LUNCH }
    val hasD = dayMeals.any { it.mealType == MealType.DINNER }

    RoyalLayeredCard(
        borderColor = HazemRoyalColors.MetallicGold.copy(alpha = 0.5f),
        showAccentStrip = true,
        accentStripColor = HazemRoyalColors.MetallicGold
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = date,
                color = HazemRoyalColors.BrightGold,
                fontFamily = CairoFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 14.5.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isSelectedMealConfirmed) {
                    stringResource(R.string.reservation_already_confirmed_msg)
                } else {
                    stringResource(R.string.select_meal_prompt)
                },
                color = HazemRoyalColors.SecondaryText,
                fontFamily = CairoFontFamily,
                fontSize = 11.5.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MealTile(
                    label = stringResource(R.string.breakfast),
                    icon = ImageVector.vectorResource(R.drawable.ic_free_breakfast),
                    confirmed = hasB,
                    selected = selectedMeal == MealType.BREAKFAST,
                    onClick = { onSelectMeal(MealType.BREAKFAST) },
                    testTag = "meal_card_BREAKFAST",
                    modifier = Modifier.weight(1f)
                )
                MealTile(
                    label = stringResource(R.string.lunch),
                    icon = ImageVector.vectorResource(R.drawable.ic_lunch_dining),
                    confirmed = hasL,
                    selected = selectedMeal == MealType.LUNCH,
                    onClick = { onSelectMeal(MealType.LUNCH) },
                    testTag = "meal_card_LUNCH",
                    modifier = Modifier.weight(1f)
                )
                MealTile(
                    label = stringResource(R.string.dinner),
                    icon = ImageVector.vectorResource(R.drawable.ic_dinner_dining),
                    confirmed = hasD,
                    selected = selectedMeal == MealType.DINNER,
                    onClick = { onSelectMeal(MealType.DINNER) },
                    testTag = "meal_card_DINNER",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            RoyalActionButton(
                label = if (isSubmittingBooking) {
                    stringResource(R.string.submitting_reservation)
                } else {
                    stringResource(R.string.confirm_reservation_button)
                },
                icon = Icons.Rounded.CheckCircle,
                isLoading = isSubmittingBooking,
                enabled = canConfirmBooking,
                onClick = onConfirmSingleBooking,
                testTag = "confirm_booking_button"
            )
        }
    }
}

@Composable
private fun MealTile(
    label: String,
    icon: ImageVector,
    confirmed: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> HazemRoyalColors.PrimaryRed
            confirmed -> HazemRoyalColors.DeepRed.copy(alpha = 0.45f)
            else -> HazemRoyalColors.DarkBg
        },
        animationSpec = tween(180),
        label = "meal_tile_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> HazemRoyalColors.BrightGold
            confirmed -> HazemRoyalColors.MetallicGold
            else -> HazemRoyalColors.BorderDark
        },
        animationSpec = tween(180),
        label = "meal_tile_border"
    )

    Column(
        modifier = modifier
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(
                width = if (selected || confirmed) 1.8.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(8.dp)
            )
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(vertical = 10.dp, horizontal = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (confirmed) ImageVector.vectorResource(R.drawable.ic_verified) else icon,
            contentDescription = null,
            tint = when {
                selected -> HazemRoyalColors.PureWhite
                confirmed -> HazemRoyalColors.BrightGold
                else -> HazemRoyalColors.SecondaryText
            },
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = label,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (selected || confirmed) HazemRoyalColors.PureWhite else HazemRoyalColors.SecondaryText,
            fontFamily = CairoFontFamily,
            fontWeight = if (selected || confirmed) FontWeight.ExtraBold else FontWeight.SemiBold,
            fontSize = 11.5.sp
        )
        if (confirmed) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.already_confirmed_badge),
                color = HazemRoyalColors.BrightGold,
                fontFamily = CairoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                maxLines = 1
            )
        }
    }
}
