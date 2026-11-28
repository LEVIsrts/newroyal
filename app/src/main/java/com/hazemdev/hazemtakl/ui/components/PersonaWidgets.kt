package com.hazemdev.hazemtakl.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hazemdev.hazemtakl.R
import com.hazemdev.hazemtakl.ui.theme.CairoFontFamily
import com.hazemdev.hazemtakl.ui.theme.HazemRoyalColors
import kotlin.math.roundToInt

/**
 * Layered Persona-inspired card with hard-edged 4dp offset shadow and optional 5dp start accent strip.
 */
@Composable
fun RoyalLayeredCard(
    modifier: Modifier = Modifier,
    borderColor: Color = HazemRoyalColors.BorderDark,
    shadowColor: Color = HazemRoyalColors.PureBlack,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    showAccentStrip: Boolean = false,
    accentStripColor: Color = HazemRoyalColors.PrimaryRed,
    content: @Composable () -> Unit
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = modifier.drawBehind {
            val offsetX = if (isRtl) -4.dp.toPx() else 4.dp.toPx()
            val offsetY = 4.dp.toPx()
            val radius = 10.dp.toPx()
            drawRoundRect(
                color = shadowColor,
                topLeft = Offset(offsetX, offsetY),
                size = size,
                cornerRadius = CornerRadius(radius, radius)
            )
        }
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = HazemRoyalColors.SecondaryBg,
            shape = shape,
            border = BorderStroke(1.6.dp, borderColor)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (showAccentStrip) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(5.dp)
                            .matchParentSize()
                    )
                    // Draw a full-height 5dp strip using drawBehind on the inner Box
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            if (showAccentStrip) {
                                val stripWidth = 5.dp.toPx()
                                val left = if (isRtl) size.width - stripWidth else 0f
                                drawRect(
                                    color = accentStripColor,
                                    topLeft = Offset(left, 0f),
                                    size = androidx.compose.ui.geometry.Size(stripWidth, size.height)
                                )
                            }
                        }
                        .padding(
                            if (showAccentStrip) {
                                PaddingValues(
                                    start = 14.dp,
                                    end = 16.dp,
                                    top = contentPadding.calculateTopPadding(),
                                    bottom = contentPadding.calculateBottomPadding()
                                )
                            } else {
                                contentPadding
                            }
                        )
                ) {
                    content()
                }
            }
        }
    }
}

/**
 * Angular Persona-style section header with slanted red & gold parallelogram bars.
 */
@Composable
fun RoyalSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.size(width = 22.dp, height = 22.dp)) {
            val skew = 4.dp.toPx()
            val redPath = Path().apply {
                moveTo(skew, 0f)
                lineTo(skew + 8.dp.toPx(), 0f)
                lineTo(8.dp.toPx(), size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(redPath, color = HazemRoyalColors.PrimaryRed)

            val goldStart = 12.dp.toPx()
            val goldPath = Path().apply {
                moveTo(goldStart + skew, 0f)
                lineTo(goldStart + skew + 3.dp.toPx(), 0f)
                lineTo(goldStart + 3.dp.toPx(), size.height)
                lineTo(goldStart, size.height)
                close()
            }
            drawPath(goldPath, color = HazemRoyalColors.MetallicGold)
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = HazemRoyalColors.BrightGold,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium.copy(
                color = HazemRoyalColors.PureWhite,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.2.sp
            ),
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * Diagonal Persona-style separator bar (crimson red transitioning diagonally to metallic gold).
 */
@Composable
fun RoyalDiagonalDivider(
    modifier: Modifier = Modifier,
    height: Dp = 18.dp
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val midY = size.height / 2f
        val redEndX = size.width * 0.68f
        val goldStartX = size.width * 0.74f
        val lift = 5.dp.toPx()

        drawLine(
            color = HazemRoyalColors.PrimaryRed,
            start = Offset(0f, midY),
            end = Offset(redEndX, midY),
            strokeWidth = 2.dp.toPx()
        )
        drawLine(
            color = HazemRoyalColors.MetallicGold,
            start = Offset(redEndX, midY),
            end = Offset(goldStartX, midY - lift),
            strokeWidth = 1.4.dp.toPx()
        )
        drawLine(
            color = HazemRoyalColors.MetallicGold,
            start = Offset(goldStartX, midY - lift),
            end = Offset(size.width, midY - lift),
            strokeWidth = 1.4.dp.toPx()
        )
    }
}

/**
 * Primary action button with hard-edged metallic gold shadow and tactile press feedback.
 */
@Composable
fun RoyalActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val isInteractive = enabled && !isLoading
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shiftDp by animateDpAsState(
        targetValue = if (isPressed && isInteractive) 2.dp else 0.dp,
        animationSpec = tween(durationMillis = 90),
        label = "royal_btn_shift"
    )
    val shape = RoundedCornerShape(8.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                if (isInteractive && !isPressed) {
                    val shadowOffset = 3.dp.toPx()
                    val corner = 8.dp.toPx()
                    drawRoundRect(
                        color = HazemRoyalColors.MetallicGold,
                        topLeft = Offset(shadowOffset, shadowOffset),
                        size = size,
                        cornerRadius = CornerRadius(corner, corner)
                    )
                }
            }
            .offset {
                val px = shiftDp.toPx().roundToInt()
                IntOffset(px, px)
            }
    ) {
        Button(
            onClick = onClick,
            enabled = isInteractive,
            interactionSource = interactionSource,
            shape = shape,
            border = BorderStroke(1.3.dp, HazemRoyalColors.PureWhite),
            colors = ButtonDefaults.buttonColors(
                containerColor = HazemRoyalColors.PrimaryRed,
                contentColor = HazemRoyalColors.PureWhite,
                disabledContainerColor = HazemRoyalColors.DeepRed.copy(alpha = 0.5f),
                disabledContentColor = HazemRoyalColors.PureWhite.copy(alpha = 0.7f)
            ),
            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .minimumInteractiveComponentSize()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.2.dp,
                    color = HazemRoyalColors.BrightGold
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = HazemRoyalColors.PureWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                fontFamily = CairoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Official HAZEM THE ROYAL logo banner preserved without distortion (ContentScale.Fit).
 */
@Composable
fun HazemRoyalBrandBanner(
    modifier: Modifier = Modifier,
    height: Dp = 96.dp,
    compact: Boolean = false
) {
    val width = height * (16f / 9f)
    val cornerRadius = if (compact) 8.dp else 12.dp
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(width = width, height = height)
            .drawBehind {
                val offset = 3.dp.toPx()
                val corner = cornerRadius.toPx()
                drawRoundRect(
                    color = HazemRoyalColors.PureBlack,
                    topLeft = Offset(offset, offset),
                    size = size,
                    cornerRadius = CornerRadius(corner, corner)
                )
            }
            .clip(shape)
            .background(HazemRoyalColors.PrimaryRed)
            .border(1.5.dp, HazemRoyalColors.MetallicGold, shape),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.hazem_royal_logo),
            contentDescription = stringResource(R.string.logo_cd),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Reusable Persona-styled empty/error state panel.
 */
@Composable
fun RoyalStatePanel(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier,
    accentColor: Color = HazemRoyalColors.MetallicGold
) {
    RoyalLayeredCard(
        modifier = modifier,
        borderColor = accentColor,
        showAccentStrip = true,
        accentStripColor = accentColor
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = message,
                color = HazemRoyalColors.PureWhite,
                fontFamily = CairoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoyalTopAppBar(
    titleContent: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        TopAppBar(
            title = titleContent,
            navigationIcon = navigationIcon,
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = HazemRoyalColors.DarkBg,
                titleContentColor = HazemRoyalColors.PureWhite,
                navigationIconContentColor = HazemRoyalColors.PureWhite,
                actionIconContentColor = HazemRoyalColors.PureWhite
            )
        )
        HorizontalDivider(
            thickness = 3.dp,
            color = HazemRoyalColors.PrimaryRed
        )
    }
}
