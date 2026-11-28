package com.hazemdev.hazemtakl.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.FreeBreakfast
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hazemdev.hazemtakl.R
import com.hazemdev.hazemtakl.core.utils.DateUtilsDz
import com.hazemdev.hazemtakl.data.model.MealReservation
import com.hazemdev.hazemtakl.data.model.MealType
import com.hazemdev.hazemtakl.data.model.ReservationStatus
import com.hazemdev.hazemtakl.ui.components.HazemRoyalBrandBanner
import com.hazemdev.hazemtakl.ui.components.RoyalActionButton
import com.hazemdev.hazemtakl.ui.components.RoyalDiagonalDivider
import com.hazemdev.hazemtakl.ui.components.RoyalLayeredCard
import com.hazemdev.hazemtakl.ui.components.RoyalSectionHeader
import com.hazemdev.hazemtakl.ui.components.RoyalStatePanel
import com.hazemdev.hazemtakl.ui.components.RoyalTopAppBar
import com.hazemdev.hazemtakl.ui.theme.CairoFontFamily
import com.hazemdev.hazemtakl.ui.theme.HazemRoyalColors
import com.hazemdev.hazemtakl.ui.viewmodel.ReservationDashboardUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: ReservationDashboardUiState,
    langCode: String,
    onCheckAndBook: () -> Unit,
    onSyncFromServer: () -> Unit,
    onToggleAutoReserve: (Boolean) -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    var selectedDateIndex by rememberSaveable { mutableIntStateOf(0) }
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
                            imageVector = Icons.Outlined.ReceiptLong,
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

        val windowDates = remember(uiState.schedulerState.excludeSaturday) {
            DateUtilsDz.generateRolling3DayWindow(
                excludeSaturday = uiState.schedulerState.excludeSaturday
            )
        }
        val safeIdx = if (windowDates.isEmpty()) 0 else selectedDateIndex.coerceIn(0, windowDates.lastIndex)
        val selectedDate = windowDates.getOrNull(safeIdx)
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
                        .fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Student & Restaurant Card
                    item(key = "student_card") {
                        val s = uiState.schedulerState
                        RoyalLayeredCard(
                            borderColor = HazemRoyalColors.MetallicGold.copy(alpha = 0.55f),
                            showAccentStrip = true,
                            accentStripColor = HazemRoyalColors.PrimaryRed
                        ) {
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
                                        imageVector = Icons.Rounded.Restaurant,
                                        contentDescription = null,
                                        tint = HazemRoyalColors.PureWhite
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = s.studentName?.takeIf { it.isNotBlank() } ?: "HAZEM ROYAL",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = HazemRoyalColors.PureWhite,
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.5.sp
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    val subText = if (!s.establishmentName.isNullOrBlank()) {
                                        "${s.establishmentName} • #${s.depotId}"
                                    } else {
                                        "${stringResource(R.string.depot_label)}: #${s.depotId} (${s.wilayaCode})"
                                    }
                                    Text(
                                        text = subText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        color = HazemRoyalColors.SecondaryText,
                                        fontFamily = CairoFontFamily,
                                        fontSize = 12.5.sp
                                    )
                                }
                                IconButton(
                                    onClick = onNavigateToSettings,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = stringResource(R.string.settings_title),
                                        tint = HazemRoyalColors.BrightGold
                                    )
                                }
                            }
                        }
                    }

                    // 2. Error / Feedback Banner
                    if (!uiState.errorMessage.isNullOrBlank()) {
                        item(key = "error_banner") {
                            RoyalLayeredCard(
                                borderColor = HazemRoyalColors.PrimaryRed,
                                showAccentStrip = true,
                                accentStripColor = HazemRoyalColors.PrimaryRed
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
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
                                    icon = Icons.Rounded.Bolt,
                                    isLoading = uiState.isBusy,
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
                                    imageVector = Icons.Rounded.Schedule,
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
                                icon = Icons.Rounded.CalendarMonth,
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
                                            imageVector = Icons.Rounded.History,
                                            contentDescription = stringResource(R.string.reservations_details),
                                            tint = HazemRoyalColors.BrightGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                                            contentDescription = null,
                                            tint = HazemRoyalColors.BrightGold,
                                            modifier = Modifier.size(12.dp)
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
                                        val isSelected = index == safeIdx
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
                                                .clickable { selectedDateIndex = index }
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
                                        reservations = uiState.reservations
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
                                icon = Icons.Outlined.Bolt
                            )
                        }
                    }

                    if (uiState.activityLogs.isEmpty()) {
                        item(key = "empty_activity") {
                            RoyalStatePanel(
                                icon = Icons.Rounded.HourglassEmpty,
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
                                else -> Icons.Outlined.ErrorOutline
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
    reservations: List<MealReservation>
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
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MealTile(
                    label = stringResource(R.string.breakfast),
                    icon = Icons.Rounded.FreeBreakfast,
                    confirmed = hasB,
                    modifier = Modifier.weight(1f)
                )
                MealTile(
                    label = stringResource(R.string.lunch),
                    icon = Icons.Rounded.LunchDining,
                    confirmed = hasL,
                    modifier = Modifier.weight(1f)
                )
                MealTile(
                    label = stringResource(R.string.dinner),
                    icon = Icons.Rounded.DinnerDining,
                    confirmed = hasD,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MealTile(
    label: String,
    icon: ImageVector,
    confirmed: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (confirmed) {
            HazemRoyalColors.DeepRed.copy(alpha = 0.45f)
        } else {
            HazemRoyalColors.DarkBg
        },
        animationSpec = tween(180),
        label = "meal_tile_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (confirmed) HazemRoyalColors.BrightGold else HazemRoyalColors.BorderDark,
        animationSpec = tween(180),
        label = "meal_tile_border"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(
                width = if (confirmed) 1.6.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(8.dp)
            )
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (confirmed) Icons.Rounded.Verified else icon,
            contentDescription = null,
            tint = if (confirmed) HazemRoyalColors.BrightGold else HazemRoyalColors.SecondaryText,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = label,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (confirmed) HazemRoyalColors.PureWhite else HazemRoyalColors.SecondaryText,
            fontFamily = CairoFontFamily,
            fontWeight = if (confirmed) FontWeight.ExtraBold else FontWeight.SemiBold,
            fontSize = 11.5.sp
        )
    }
}
