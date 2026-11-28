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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.hazemdev.hazemtakl.data.model.MealReservation
import com.hazemdev.hazemtakl.ui.components.RoyalLayeredCard
import com.hazemdev.hazemtakl.ui.components.RoyalStatePanel
import com.hazemdev.hazemtakl.ui.components.RoyalTopAppBar
import com.hazemdev.hazemtakl.ui.theme.CairoFontFamily
import com.hazemdev.hazemtakl.ui.theme.HazemRoyalColors
import com.hazemdev.hazemtakl.ui.viewmodel.ReservationDashboardUiState

@Composable
fun ReservationDetailScreen(
    uiState: ReservationDashboardUiState,
    onRefreshFromServer: () -> Unit,
    onNavigateBack: () -> Unit,
    onCancelReservation: (Int) -> Unit = {}
) {
    var pendingCancelItem by remember { mutableStateOf<MealReservation?>(null) }

    pendingCancelItem?.let { target ->
        val serverId = target.serverId
        AlertDialog(
            onDismissRequest = { pendingCancelItem = null },
            containerColor = HazemRoyalColors.SecondaryBg,
            title = {
                Text(
                    text = stringResource(R.string.cancel_reservation_confirm_title),
                    color = HazemRoyalColors.BrightGold,
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    text = "${stringResource(R.string.cancel_reservation_confirm_body)}\n${target.dateReserve} — ${target.mealNameAr}",
                    color = HazemRoyalColors.PureWhite,
                    fontFamily = CairoFontFamily
                )
            },
            confirmButton = {
                FilledTonalButton(
                    onClick = {
                        pendingCancelItem = null
                        if (serverId != null && serverId > 0) {
                            onCancelReservation(serverId)
                        }
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = HazemRoyalColors.PrimaryRed,
                        contentColor = HazemRoyalColors.PureWhite
                    ),
                    modifier = Modifier.testTag("confirm_cancel_reservation_button")
                ) {
                    Text(
                        text = stringResource(R.string.confirm),
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCancelItem = null }) {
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
                    Text(
                        text = stringResource(R.string.reservations_details),
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.minimumInteractiveComponentSize()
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
                        onClick = onRefreshFromServer,
                        enabled = !uiState.isBusy,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("refresh_reservations_button")
                    ) {
                        if (uiState.isBusy) {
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
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = HazemRoyalColors.PrimaryRed)
                    }
                }
                uiState.reservations.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        RoyalStatePanel(
                            icon = ImageVector.vectorResource(R.drawable.ic_receipt_long),
                            message = stringResource(R.string.no_reservations),
                            accentColor = HazemRoyalColors.MetallicGold
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = uiState.reservations,
                            key = { item -> "${item.dateReserve}_${item.mealType.id}" }
                        ) { item ->
                            RoyalLayeredCard(
                                borderColor = HazemRoyalColors.MetallicGold.copy(alpha = 0.45f),
                                showAccentStrip = true,
                                accentStripColor = HazemRoyalColors.PrimaryRed,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(HazemRoyalColors.DarkBg)
                                            .border(1.dp, HazemRoyalColors.BorderDark, RoundedCornerShape(8.dp))
                                            .padding(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = ImageVector.vectorResource(R.drawable.ic_confirmation_number),
                                            contentDescription = null,
                                            tint = HazemRoyalColors.BrightGold,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${item.dateReserve} — ${item.mealNameAr}",
                                            color = HazemRoyalColors.PureWhite,
                                            fontFamily = CairoFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.5.sp
                                        )
                                        val meta = listOfNotNull(
                                            item.depotName?.takeIf { it.isNotBlank() },
                                            item.serverId?.let { "#$it" }
                                        ).joinToString(" • ")
                                        if (meta.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = meta,
                                                color = HazemRoyalColors.SecondaryText,
                                                fontFamily = CairoFontFamily,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = ImageVector.vectorResource(R.drawable.ic_verified),
                                        contentDescription = null,
                                        tint = HazemRoyalColors.BrightGold
                                    )
                                    val sid = item.serverId
                                    if (sid != null && sid > 0) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        IconButton(
                                            onClick = { pendingCancelItem = item },
                                            enabled = !uiState.isBusy,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("cancel_reservation_button_$sid")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.cancel_reservation_cd),
                                                tint = HazemRoyalColors.PrimaryRed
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
