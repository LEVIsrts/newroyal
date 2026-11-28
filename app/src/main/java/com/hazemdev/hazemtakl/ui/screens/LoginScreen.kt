package com.hazemdev.hazemtakl.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hazemdev.hazemtakl.R
import com.hazemdev.hazemtakl.ui.components.HazemRoyalBrandBanner
import com.hazemdev.hazemtakl.ui.components.RoyalActionButton
import com.hazemdev.hazemtakl.ui.components.RoyalLayeredCard
import com.hazemdev.hazemtakl.ui.components.RoyalSectionHeader
import com.hazemdev.hazemtakl.ui.theme.CairoFontFamily
import com.hazemdev.hazemtakl.ui.theme.HazemRoyalColors
import com.hazemdev.hazemtakl.ui.viewmodel.AuthUiState

@Composable
fun LoginScreen(
    authState: AuthUiState,
    langCode: String,
    onLogin: (matricule: String, password: String) -> Unit
) {
    var matricule by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var obscurePassword by rememberSaveable { mutableStateOf(true) }
    var matriculeError by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordError by rememberSaveable { mutableStateOf<String?>(null) }

    val focusManager = LocalFocusManager.current
    val requiredMatriculeMsg = stringResource(R.string.validation_required_matricule)
    val requiredPasswordMsg = stringResource(R.string.validation_required_password)

    fun submit() {
        val mValid = matricule.trim().isNotEmpty()
        val pValid = password.isNotEmpty()
        matriculeError = if (mValid) null else requiredMatriculeMsg
        passwordError = if (pValid) null else requiredPasswordMsg
        if (mValid && pValid) {
            focusManager.clearFocus()
            onLogin(matricule.trim(), password)
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = HazemRoyalColors.SecondaryBg,
        unfocusedContainerColor = HazemRoyalColors.SecondaryBg,
        disabledContainerColor = HazemRoyalColors.SecondaryBg,
        focusedTextColor = HazemRoyalColors.PureWhite,
        unfocusedTextColor = HazemRoyalColors.PureWhite,
        focusedBorderColor = HazemRoyalColors.PrimaryRed,
        unfocusedBorderColor = HazemRoyalColors.BorderDark,
        focusedLabelColor = HazemRoyalColors.SecondaryText,
        unfocusedLabelColor = HazemRoyalColors.SecondaryText,
        cursorColor = HazemRoyalColors.BrightGold
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(
                        HazemRoyalColors.RadialCenterCrimson,
                        HazemRoyalColors.DarkBg
                    ),
                    center = Offset(540f, 220f),
                    radius = 1200f
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HazemRoyalBrandBanner(height = 112.dp)
            Spacer(modifier = Modifier.height(18.dp))

            RoyalSectionHeader(
                title = stringResource(R.string.login_title),
                icon = Icons.Rounded.Security
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.login_subtitle),
                color = HazemRoyalColors.SecondaryText,
                fontFamily = CairoFontFamily,
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(20.dp))

            RoyalLayeredCard(
                borderColor = HazemRoyalColors.BorderDark,
                showAccentStrip = true,
                accentStripColor = HazemRoyalColors.PrimaryRed
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = matricule,
                        onValueChange = {
                            matricule = it
                            matriculeError = null
                        },
                        enabled = !authState.isSubmitting,
                        singleLine = true,
                        isError = matriculeError != null,
                        supportingText = matriculeError?.let { err -> { Text(err) } },
                        label = { Text(stringResource(R.string.matricule_label)) },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.matricule_hint),
                                color = HazemRoyalColors.MutedHint
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Badge,
                                contentDescription = null,
                                tint = HazemRoyalColors.BrightGold
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        shape = RoundedCornerShape(8.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("matricule_input")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            passwordError = null
                        },
                        enabled = !authState.isSubmitting,
                        singleLine = true,
                        isError = passwordError != null,
                        supportingText = passwordError?.let { err -> { Text(err) } },
                        label = { Text(stringResource(R.string.password_label)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = HazemRoyalColors.BrightGold
                            )
                        },
                        trailingIcon = {
                            IconButton(onClick = { obscurePassword = !obscurePassword }) {
                                Icon(
                                    imageVector = if (obscurePassword) {
                                        Icons.Outlined.Visibility
                                    } else {
                                        Icons.Outlined.VisibilityOff
                                    },
                                    contentDescription = stringResource(R.string.toggle_password_cd),
                                    tint = HazemRoyalColors.SecondaryText
                                )
                            }
                        },
                        visualTransformation = if (obscurePassword) {
                            PasswordVisualTransformation()
                        } else {
                            VisualTransformation.None
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { submit() }
                        ),
                        shape = RoundedCornerShape(8.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("password_input")
                    )
                }
            }

            val errorText = authState.errorException?.localizedMessage(langCode)
                ?: authState.genericError

            if (!errorText.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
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
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = HazemRoyalColors.PrimaryRed
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = errorText,
                            color = HazemRoyalColors.PureWhite,
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            RoyalActionButton(
                label = if (authState.isSubmitting) {
                    stringResource(R.string.logging_in)
                } else {
                    stringResource(R.string.login_button)
                },
                icon = Icons.AutoMirrored.Rounded.Login,
                isLoading = authState.isSubmitting,
                onClick = { submit() },
                testTag = "login_button"
            )

            Spacer(modifier = Modifier.height(20.dp))

            RoyalLayeredCard(
                borderColor = HazemRoyalColors.MetallicGold.copy(alpha = 0.45f),
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = HazemRoyalColors.BrightGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.security_note),
                        color = HazemRoyalColors.SecondaryText,
                        fontFamily = CairoFontFamily,
                        fontSize = 12.5.sp
                    )
                }
            }
        }
    }
}
