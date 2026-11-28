package com.hazemdev.hazemtakl.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hazemdev.hazemtakl.R
import com.hazemdev.hazemtakl.ui.components.RoyalActionButton
import com.hazemdev.hazemtakl.ui.components.RoyalDiagonalDivider
import com.hazemdev.hazemtakl.ui.components.RoyalLayeredCard
import com.hazemdev.hazemtakl.ui.components.RoyalSectionHeader
import com.hazemdev.hazemtakl.ui.components.RoyalTopAppBar
import com.hazemdev.hazemtakl.ui.theme.CairoFontFamily
import com.hazemdev.hazemtakl.ui.theme.HazemRoyalColors
import com.hazemdev.hazemtakl.ui.viewmodel.ReservationDashboardUiState
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    uiState: ReservationDashboardUiState,
    currentLangCode: String,
    biometricLockEnabled: Boolean,
    onUpdateSettings: (wilayaCode: String?, depotId: Int?, excludeSaturday: Boolean?) -> Unit,
    onSetBiometricLock: (Boolean) -> Unit,
    onSetLanguage: (String) -> Unit,
    onClearDataAndLogout: () -> Unit,
    onNavigateBack: () -> Unit
) {
    var wilayaText by rememberSaveable { mutableStateOf(uiState.schedulerState.wilayaCode) }
    var depotText by rememberSaveable { mutableStateOf(uiState.schedulerState.depotId.toString()) }
    var initialized by rememberSaveable { mutableStateOf(false) }
    var depotError by rememberSaveable { mutableStateOf<String?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val settingsSavedText = stringResource(R.string.settings_saved)
    val invalidDepotText = stringResource(R.string.validation_invalid_depot)

    LaunchedEffect(uiState.isLoading, uiState.schedulerState) {
        if (!initialized && !uiState.isLoading) {
            wilayaText = uiState.schedulerState.wilayaCode
            depotText = uiState.schedulerState.depotId.toString()
            initialized = true
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = HazemRoyalColors.SecondaryBg,
            title = {
                Text(
                    text = stringResource(R.string.clear_data),
                    color = HazemRoyalColors.PrimaryRed,
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.clear_data_confirm),
                    color = HazemRoyalColors.PureWhite,
                    fontFamily = CairoFontFamily
                )
            },
            confirmButton = {
                FilledTonalButton(
                    onClick = {
                        showClearDialog = false
                        onClearDataAndLogout()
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
                TextButton(onClick = { showClearDialog = false }) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = HazemRoyalColors.SecondaryText,
                        fontFamily = CairoFontFamily
                    )
                }
            }
        )
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = HazemRoyalColors.SecondaryBg,
        unfocusedContainerColor = HazemRoyalColors.SecondaryBg,
        focusedTextColor = HazemRoyalColors.PureWhite,
        unfocusedTextColor = HazemRoyalColors.PureWhite,
        focusedBorderColor = HazemRoyalColors.PrimaryRed,
        unfocusedBorderColor = HazemRoyalColors.BorderDark,
        focusedLabelColor = HazemRoyalColors.SecondaryText,
        unfocusedLabelColor = HazemRoyalColors.SecondaryText,
        cursorColor = HazemRoyalColors.BrightGold
    )

    Scaffold(
        containerColor = HazemRoyalColors.DarkBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            RoyalTopAppBar(
                titleContent = {
                    Text(
                        text = stringResource(R.string.settings_title),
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
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                RoyalSectionHeader(
                    title = stringResource(R.string.depot_label),
                    icon = Icons.Rounded.Storefront
                )
                Spacer(modifier = Modifier.height(10.dp))

                RoyalLayeredCard(
                    showAccentStrip = true,
                    accentStripColor = HazemRoyalColors.PrimaryRed
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = wilayaText,
                            onValueChange = { wilayaText = it },
                            singleLine = true,
                            label = { Text(stringResource(R.string.wilaya_label)) },
                            shape = RoundedCornerShape(8.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wilaya_input")
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = depotText,
                            onValueChange = {
                                depotText = it
                                depotError = null
                            },
                            singleLine = true,
                            isError = depotError != null,
                            supportingText = depotError?.let { err -> { Text(err) } },
                            label = { Text(stringResource(R.string.depot_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(8.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("depot_input")
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        RoyalActionButton(
                            label = stringResource(R.string.save_settings),
                            icon = Icons.Rounded.Save,
                            onClick = {
                                val parsedDepot = depotText.trim().toIntOrNull()
                                if (depotText.isNotBlank() && parsedDepot == null) {
                                    depotError = invalidDepotText
                                    return@RoyalActionButton
                                }
                                onUpdateSettings(
                                    wilayaText.trim().takeIf { it.isNotEmpty() },
                                    parsedDepot,
                                    null
                                )
                                scope.launch {
                                    snackbarHostState.showSnackbar(settingsSavedText)
                                }
                            },
                            testTag = "save_settings_button"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                RoyalDiagonalDivider()
                Spacer(modifier = Modifier.height(10.dp))

                RoyalLayeredCard(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsSwitchRow(
                            title = stringResource(R.string.exclude_saturday),
                            subtitle = stringResource(R.string.exclude_saturday_sub),
                            checked = uiState.schedulerState.excludeSaturday,
                            onCheckedChange = { checked ->
                                onUpdateSettings(null, null, checked)
                            },
                            switchTestTag = "exclude_saturday_switch"
                        )
                        HorizontalDivider(color = HazemRoyalColors.BorderDark)
                        SettingsSwitchRow(
                            title = stringResource(R.string.biometric_lock),
                            subtitle = stringResource(R.string.biometric_lock_sub),
                            checked = biometricLockEnabled,
                            onCheckedChange = onSetBiometricLock,
                            switchTestTag = "biometric_lock_switch"
                        )
                        HorizontalDivider(color = HazemRoyalColors.BorderDark)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.language_label),
                                color = HazemRoyalColors.PureWhite,
                                fontFamily = CairoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            SingleChoiceSegmentedButtonRow(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val options = listOf(
                                    "ar" to stringResource(R.string.lang_arabic),
                                    "en" to stringResource(R.string.lang_english)
                                )
                                options.forEachIndexed { index, (code, label) ->
                                    val selected = currentLangCode == code
                                    SegmentedButton(
                                        selected = selected,
                                        onClick = { onSetLanguage(code) },
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = index,
                                            count = options.size
                                        ),
                                        icon = {},
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.2.dp,
                                            color = if (selected) {
                                                HazemRoyalColors.BrightGold
                                            } else {
                                                HazemRoyalColors.BorderDark
                                            }
                                        ),
                                        colors = SegmentedButtonDefaults.colors(
                                            activeContainerColor = HazemRoyalColors.PrimaryRed,
                                            activeContentColor = HazemRoyalColors.PureWhite,
                                            inactiveContainerColor = HazemRoyalColors.DarkBg,
                                            inactiveContentColor = HazemRoyalColors.SecondaryText
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("language_${code}_button")
                                    ) {
                                        Text(
                                            text = label,
                                            fontFamily = CairoFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.5.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Button(
                    onClick = { showClearDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.6.dp, HazemRoyalColors.PrimaryRed),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HazemRoyalColors.DestructiveDark,
                        contentColor = HazemRoyalColors.PureWhite
                    ),
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("clear_data_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteForever,
                        contentDescription = null,
                        tint = HazemRoyalColors.BrightGold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.clear_data),
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = HazemRoyalColors.PureWhite,
                fontFamily = CairoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp
            )
            Text(
                text = subtitle,
                color = HazemRoyalColors.SecondaryText,
                fontFamily = CairoFontFamily,
                fontSize = 12.sp
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = HazemRoyalColors.BrightGold,
                checkedTrackColor = HazemRoyalColors.PrimaryRed,
                uncheckedThumbColor = HazemRoyalColors.SecondaryText,
                uncheckedTrackColor = HazemRoyalColors.DarkBg
            ),
            modifier = Modifier.testTag(switchTestTag)
        )
    }
}
