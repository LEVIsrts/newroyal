package com.hazemdev.hazemtakl.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hazemdev.hazemtakl.R
import com.hazemdev.hazemtakl.data.model.AccommodationStatus
import com.hazemdev.hazemtakl.data.model.BookingLocation
import com.hazemdev.hazemtakl.ui.components.BookingLocationCard
import com.hazemdev.hazemtakl.ui.components.RoyalActionButton
import com.hazemdev.hazemtakl.ui.components.RoyalDiagonalDivider
import com.hazemdev.hazemtakl.ui.components.RoyalLayeredCard
import com.hazemdev.hazemtakl.ui.components.RoyalSectionHeader
import com.hazemdev.hazemtakl.ui.components.RoyalStatePanel
import com.hazemdev.hazemtakl.ui.components.RoyalTopAppBar
import com.hazemdev.hazemtakl.ui.theme.CairoFontFamily
import com.hazemdev.hazemtakl.ui.theme.HazemRoyalColors
import com.hazemdev.hazemtakl.ui.viewmodel.ReservationDashboardUiState

@Composable
fun BookingLocationScreen(
    uiState: ReservationDashboardUiState,
    onRefreshLocations: () -> Unit,
    onConfirmLocation: (BookingLocation) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateBack: () -> Unit,
    autoRefreshOnEnter: Boolean = true
) {
    val eligibleLocations = uiState.dropdownLocations
    val schedulerState = uiState.schedulerState

    var selectedKey by rememberSaveable {
        mutableStateOf<String?>(
            if (schedulerState.hasValidBookingLocation) {
                "${schedulerState.wilayaCode}_${schedulerState.depotId}"
            } else {
                eligibleLocations.firstOrNull { it.isApproved }?.let { "${it.wilayaCode}_${it.depotId}" }
            }
        )
    }

    LaunchedEffect(Unit) {
        if (autoRefreshOnEnter) {
            onRefreshLocations()
        }
    }

    // Keep selection synced if current selectedKey is missing or newly discovered approved location arrives
    LaunchedEffect(eligibleLocations, schedulerState.depotId, schedulerState.wilayaCode) {
        val currentMatch = eligibleLocations.firstOrNull { "${it.wilayaCode}_${it.depotId}" == selectedKey }
        if (currentMatch == null) {
            val activeFromState = eligibleLocations.firstOrNull {
                it.depotId == schedulerState.depotId && it.wilayaCode == schedulerState.wilayaCode
            }
            val approvedDefault = eligibleLocations.firstOrNull { it.isApproved }
            val chosen = activeFromState ?: approvedDefault
            selectedKey = chosen?.let { "${it.wilayaCode}_${it.depotId}" }
        }
    }

    val selectedLocation = eligibleLocations.firstOrNull {
        "${it.wilayaCode}_${it.depotId}" == selectedKey && it.isValid
    }

    Scaffold(
        containerColor = HazemRoyalColors.DarkBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            RoyalTopAppBar(
                titleContent = {
                    Text(
                        text = stringResource(R.string.location_screen_title),
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("location_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd),
                            tint = HazemRoyalColors.PureWhite
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefreshLocations,
                        enabled = !uiState.isLoadingLocations,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("refresh_locations_button")
                    ) {
                        if (uiState.isLoadingLocations) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = HazemRoyalColors.BrightGold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.refresh_from_server),
                                tint = HazemRoyalColors.BrightGold
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = HazemRoyalColors.SecondaryBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = HazemRoyalColors.BorderDark, thickness = 1.5.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        RoyalActionButton(
                            label = stringResource(R.string.confirm_booking_location),
                            icon = Icons.Rounded.CheckCircle,
                            enabled = selectedLocation != null && !uiState.isLoadingLocations,
                            onClick = {
                                selectedLocation?.let(onConfirmLocation)
                            },
                            modifier = Modifier.widthIn(max = 600.dp),
                            testTag = "confirm_booking_location_button"
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .testTag("locations_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Student Profile & Instruction Card (adapted from reference UX)
                item(key = "location_header_card") {
                    RoyalLayeredCard(
                        borderColor = HazemRoyalColors.MetallicGold.copy(alpha = 0.65f),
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
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(HazemRoyalColors.DeepRed)
                                        .border(1.2.dp, HazemRoyalColors.MetallicGold, RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (schedulerState.accommodationStatus == AccommodationStatus.RESIDENT) {
                                            Icons.Rounded.Home
                                        } else {
                                            Icons.Rounded.LocationOn
                                        },
                                        contentDescription = null,
                                        tint = HazemRoyalColors.BrightGold
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = schedulerState.studentName?.takeIf { it.isNotBlank() }
                                            ?: schedulerState.studentMatricule?.takeIf { it.isNotBlank() }
                                            ?: "HAZEM ROYAL",
                                        color = HazemRoyalColors.PureWhite,
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val profileMeta = listOfNotNull(
                                        schedulerState.establishmentName?.takeIf { it.isNotBlank() },
                                        schedulerState.wilayaCode?.takeIf { it.isNotBlank() }?.let {
                                            "${stringResource(R.string.wilaya_label)}: $it"
                                        }
                                    ).joinToString(" • ")
                                    if (profileMeta.isNotEmpty()) {
                                        Text(
                                            text = profileMeta,
                                            color = HazemRoyalColors.SecondaryText,
                                            fontFamily = CairoFontFamily,
                                            fontSize = 12.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            if (schedulerState.accommodationStatus == AccommodationStatus.RESIDENT) {
                                val approvedName = schedulerState.residenceName?.takeIf { it.isNotBlank() }
                                    ?: eligibleLocations.firstOrNull { it.isApproved }?.name
                                    ?: schedulerState.residenceId?.let { "#$it" }
                                if (!approvedName.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(HazemRoyalColors.DarkBg)
                                            .border(
                                                1.dp,
                                                HazemRoyalColors.MetallicGold.copy(alpha = 0.6f),
                                                RoundedCornerShape(6.dp)
                                            )
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Home,
                                            contentDescription = null,
                                            tint = HazemRoyalColors.BrightGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = approvedName,
                                            color = HazemRoyalColors.BrightGold,
                                            fontFamily = CairoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(
                                    if (schedulerState.accommodationStatus == AccommodationStatus.RESIDENT) {
                                        R.string.location_welcome_resident
                                    } else {
                                        R.string.location_welcome_non_resident
                                    }
                                ),
                                color = HazemRoyalColors.PureWhite,
                                fontFamily = CairoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }

                // 2. Error State Banner
                if (!uiState.locationErrorMessage.isNullOrBlank()) {
                    item(key = "location_error_card") {
                        RoyalLayeredCard(
                            borderColor = HazemRoyalColors.PrimaryRed,
                            showAccentStrip = true,
                            accentStripColor = HazemRoyalColors.PrimaryRed
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = HazemRoyalColors.PrimaryRed
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = uiState.locationErrorMessage,
                                        color = HazemRoyalColors.PureWhite,
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.testTag("location_error_text")
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                FilledTonalButton(
                                    onClick = onRefreshLocations,
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = HazemRoyalColors.PrimaryRed,
                                        contentColor = HazemRoyalColors.PureWhite
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("retry_locations_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.retry),
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Loading State (when refreshing and no items yet)
                if (uiState.isLoadingLocations && eligibleLocations.isEmpty()) {
                    item(key = "locations_loading") {
                        RoyalLayeredCard(borderColor = HazemRoyalColors.BorderDark) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(
                                    color = HazemRoyalColors.PrimaryRed,
                                    modifier = Modifier.testTag("locations_loading_indicator")
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.loading_locations),
                                    color = HazemRoyalColors.SecondaryText,
                                    fontFamily = CairoFontFamily,
                                    fontSize = 13.5.sp
                                )
                            }
                        }
                    }
                } else if (eligibleLocations.isEmpty()) {
                    // 4. Empty State (Clear Arabic/English message, zero fake locations)
                    item(key = "locations_empty") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            RoyalStatePanel(
                                icon = ImageVector.vectorResource(R.drawable.ic_storefront),
                                message = "${stringResource(R.string.no_locations_available_title)}\n\n${stringResource(R.string.no_locations_available_body)}",
                                accentColor = HazemRoyalColors.BrightGold,
                                modifier = Modifier.testTag("locations_empty_panel")
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            FilledTonalButton(
                                onClick = onNavigateToSettings,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = HazemRoyalColors.SecondaryBg,
                                    contentColor = HazemRoyalColors.BrightGold
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .border(1.2.dp, HazemRoyalColors.MetallicGold, RoundedCornerShape(8.dp))
                                    .testTag("empty_open_settings_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.open_settings),
                                    fontFamily = CairoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else {
                    // 5. Eligible Locations List
                    item(key = "locations_section_header") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            RoyalDiagonalDivider()
                            Spacer(modifier = Modifier.height(6.dp))
                            RoyalSectionHeader(
                                title = stringResource(R.string.eligible_locations_title),
                                icon = ImageVector.vectorResource(R.drawable.ic_storefront)
                            )
                        }
                    }

                    items(
                        items = eligibleLocations,
                        key = { loc -> "${loc.wilayaCode}_${loc.depotId}" }
                    ) { loc ->
                        val locKey = "${loc.wilayaCode}_${loc.depotId}"
                        BookingLocationCard(
                            location = loc,
                            isSelected = selectedKey == locKey,
                            onSelect = {
                                if (loc.isValid) {
                                    selectedKey = locKey
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
