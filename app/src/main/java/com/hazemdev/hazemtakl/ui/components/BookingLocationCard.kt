package com.hazemdev.hazemtakl.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hazemdev.hazemtakl.R
import com.hazemdev.hazemtakl.data.model.BookingLocation
import com.hazemdev.hazemtakl.ui.theme.CairoFontFamily
import com.hazemdev.hazemtakl.ui.theme.HazemRoyalColors

/**
 * Reusable Persona-styled selectable booking location card.
 * Highlights approved accommodation with metallic gold and clear selection state.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookingLocationCard(
    location: BookingLocation,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shape = RoundedCornerShape(10.dp)

    val containerColor by animateColorAsState(
        targetValue = when {
            isSelected -> HazemRoyalColors.DeepRed.copy(alpha = 0.36f)
            location.isApproved -> Color(0xFF1D1A12)
            else -> HazemRoyalColors.SecondaryBg
        },
        animationSpec = tween(durationMillis = 180),
        label = "location_card_bg"
    )

    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected -> HazemRoyalColors.BrightGold
            location.isApproved -> HazemRoyalColors.MetallicGold.copy(alpha = 0.85f)
            else -> HazemRoyalColors.PrimaryRed.copy(alpha = 0.45f)
        },
        animationSpec = tween(durationMillis = 180),
        label = "location_card_border"
    )

    val accentStripColor = when {
        isSelected -> HazemRoyalColors.BrightGold
        location.isApproved -> HazemRoyalColors.MetallicGold
        else -> HazemRoyalColors.PrimaryRed
    }

    val shadowColor = if (isSelected) {
        HazemRoyalColors.MetallicGold.copy(alpha = 0.65f)
    } else {
        HazemRoyalColors.PureBlack
    }

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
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
            .testTag("booking_location_card_${location.depotId}")
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .minimumInteractiveComponentSize()
                .clip(shape)
                .semantics { selected = isSelected }
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(color = HazemRoyalColors.BrightGold),
                    role = Role.RadioButton,
                    onClick = onSelect
                ),
            color = containerColor,
            shape = shape,
            border = BorderStroke(
                width = if (isSelected || location.isApproved) 1.8.dp else 1.2.dp,
                color = borderColor
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (location.isApproved) {
                            Brush.horizontalGradient(
                                colors = listOf(
                                    HazemRoyalColors.MetallicGold.copy(alpha = 0.12f),
                                    Color.Transparent
                                )
                            )
                        } else {
                            Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, Color.Transparent)
                            )
                        }
                    )
                    .drawBehind {
                        val stripWidth = 5.dp.toPx()
                        val left = if (isRtl) size.width - stripWidth else 0f
                        drawRect(
                            color = accentStripColor,
                            topLeft = Offset(left, 0f),
                            size = Size(stripWidth, size.height)
                        )
                    }
                    .padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Category icon tile
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when {
                                    location.isApproved -> HazemRoyalColors.MetallicGold.copy(alpha = 0.18f)
                                    isSelected -> HazemRoyalColors.PrimaryRed
                                    else -> HazemRoyalColors.DarkBg
                                }
                            )
                            .border(
                                width = 1.2.dp,
                                color = if (location.isApproved || isSelected) {
                                    HazemRoyalColors.MetallicGold
                                } else {
                                    HazemRoyalColors.BorderDark
                                },
                                shape = RoundedCornerShape(8.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (location.isResidence) {
                                Icons.Rounded.Home
                            } else {
                                ImageVector.vectorResource(R.drawable.ic_restaurant)
                            },
                            contentDescription = null,
                            tint = if (location.isApproved) {
                                HazemRoyalColors.BrightGold
                            } else {
                                HazemRoyalColors.PureWhite
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (location.isApproved) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = HazemRoyalColors.BrightGold,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = location.displayName(
                                    java.util.Locale.getDefault().language
                                ),
                                color = HazemRoyalColors.PureWhite,
                                fontFamily = CairoFontFamily,
                                fontWeight = if (location.isApproved || isSelected) {
                                    FontWeight.ExtraBold
                                } else {
                                    FontWeight.Bold
                                },
                                fontSize = 14.5.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }

                        Spacer(modifier = Modifier.height(5.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (location.isApproved) {
                                Box(
                                    modifier = Modifier
                                        .testTag("approved_badge_${location.depotId}")
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(HazemRoyalColors.MetallicGold.copy(alpha = 0.22f))
                                        .border(
                                            1.dp,
                                            HazemRoyalColors.BrightGold.copy(alpha = 0.8f),
                                            RoundedCornerShape(5.dp)
                                        )
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.approved_accommodation_badge),
                                        color = HazemRoyalColors.BrightGold,
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 10.5.sp,
                                        maxLines = 1
                                    )
                                }
                            } else {
                                Text(
                                    text = stringResource(
                                        if (location.isResidence) {
                                            R.string.location_type_residence
                                        } else {
                                            R.string.location_type_central_restaurant
                                        }
                                    ),
                                    color = HazemRoyalColors.SecondaryText,
                                    fontFamily = CairoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    maxLines = 1
                                )
                            }

                            Text(
                                text = "#${location.depotId} • ${location.wilayaCode}",
                                color = HazemRoyalColors.SecondaryText,
                                fontFamily = CairoFontFamily,
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )

                            val resId = location.residenceId
                            if (location.isResidence && resId != null && resId != location.depotId) {
                                Text(
                                    text = stringResource(R.string.residence_id_badge, resId),
                                    color = HazemRoyalColors.MetallicGold,
                                    fontFamily = CairoFontFamily,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Selection indicator circle
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) HazemRoyalColors.PrimaryRed else HazemRoyalColors.DarkBg
                            )
                            .border(
                                width = if (isSelected) 1.8.dp else 1.4.dp,
                                color = if (isSelected) HazemRoyalColors.BrightGold else HazemRoyalColors.BorderDark,
                                shape = CircleShape
                            )
                            .testTag("selection_indicator_${location.depotId}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.selected_badge),
                                tint = HazemRoyalColors.BrightGold,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
