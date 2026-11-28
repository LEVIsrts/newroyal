package com.hazemdev.hazemtakl.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hazemdev.hazemtakl.R
import com.hazemdev.hazemtakl.data.model.BookingLocation
import com.hazemdev.hazemtakl.ui.theme.CairoFontFamily
import com.hazemdev.hazemtakl.ui.theme.HazemRoyalColors

/**
 * Responsive, RTL-aware, vertically scrollable dropdown selector for eligible booking locations.
 * Uses Material 3 ExposedDropdownMenu (Popup window overlay) so it opens cleanly in position,
 * never renders behind other widgets, never pushes surrounding layout, and closes on selection.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoyalLocationDropdown(
    locations: List<BookingLocation>,
    selectedDepotId: Int?,
    selectedWilayaCode: String?,
    onSelectLocation: (BookingLocation) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    anchorTestTag: String = "restaurant_dropdown_anchor",
    menuTestTag: String = "restaurant_dropdown_menu"
) {
    var expanded by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val layoutDirection = LocalLayoutDirection.current

    val selectedLocation = locations.firstOrNull {
        it.depotId == selectedDepotId &&
            (selectedWilayaCode.isNullOrBlank() || it.wilayaCode == selectedWilayaCode)
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "dropdown_chevron_rotation"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                color = HazemRoyalColors.SecondaryText,
                fontFamily = CairoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { next ->
                if (locations.isNotEmpty()) {
                    expanded = next
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = locations.isNotEmpty())
                    .minimumInteractiveComponentSize()
                    .testTag(anchorTestTag),
                shape = RoundedCornerShape(8.dp),
                color = HazemRoyalColors.DarkBg,
                border = BorderStroke(
                    width = if (expanded) 1.8.dp else 1.3.dp,
                    color = if (expanded || selectedLocation?.isApproved == true) {
                        HazemRoyalColors.BrightGold
                    } else {
                        HazemRoyalColors.PrimaryRed.copy(alpha = 0.7f)
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (selectedLocation?.isResidence == true) {
                            Icons.Rounded.Home
                        } else {
                            ImageVector.vectorResource(R.drawable.ic_restaurant)
                        },
                        contentDescription = null,
                        tint = if (selectedLocation?.isApproved == true) {
                            HazemRoyalColors.BrightGold
                        } else {
                            HazemRoyalColors.PrimaryRed
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedLocation?.displayName(
                                java.util.Locale.getDefault().language
                            ) ?: stringResource(R.string.restaurant_dropdown_placeholder),
                            color = if (selectedLocation != null) {
                                HazemRoyalColors.PureWhite
                            } else {
                                HazemRoyalColors.MutedHint
                            },
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (selectedLocation != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (selectedLocation.isApproved) {
                                    Text(
                                        text = stringResource(R.string.approved_accommodation_badge),
                                        color = HazemRoyalColors.BrightGold,
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 10.5.sp
                                    )
                                }
                                Text(
                                    text = "#${selectedLocation.depotId} • ${selectedLocation.wilayaCode}",
                                    color = HazemRoyalColors.SecondaryText,
                                    fontFamily = CairoFontFamily,
                                    fontSize = 11.sp
                                )
                                val selectedResId = selectedLocation.residenceId
                                if (selectedLocation.isResidence &&
                                    selectedResId != null &&
                                    selectedResId != selectedLocation.depotId
                                ) {
                                    Text(
                                        text = stringResource(R.string.residence_id_badge, selectedResId),
                                        color = HazemRoyalColors.MetallicGold,
                                        fontFamily = CairoFontFamily,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = HazemRoyalColors.BrightGold,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                scrollState = scrollState,
                shape = RoundedCornerShape(10.dp),
                containerColor = HazemRoyalColors.SecondaryBg,
                border = BorderStroke(1.5.dp, HazemRoyalColors.MetallicGold),
                modifier = Modifier
                    .exposedDropdownSize(matchTextFieldWidth = true)
                    .heightIn(max = 260.dp)
                    .testTag(menuTestTag)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                    locations.forEachIndexed { index, loc ->
                        val isItemSelected = loc.depotId == selectedDepotId &&
                            (selectedWilayaCode.isNullOrBlank() || loc.wilayaCode == selectedWilayaCode)

                        DropdownMenuItem(
                            onClick = {
                                expanded = false
                                onSelectLocation(loc)
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    when {
                                        isItemSelected -> HazemRoyalColors.DeepRed.copy(alpha = 0.42f)
                                        loc.isApproved -> Color(0xFF1D1A12)
                                        else -> Color.Transparent
                                    }
                                )
                                .testTag("dropdown_location_item_${loc.depotId}"),
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (isItemSelected) HazemRoyalColors.PrimaryRed
                                                else HazemRoyalColors.DarkBg
                                            )
                                            .border(
                                                1.dp,
                                                if (loc.isApproved || isItemSelected) {
                                                    HazemRoyalColors.MetallicGold
                                                } else {
                                                    HazemRoyalColors.BorderDark
                                                },
                                                RoundedCornerShape(6.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = when {
                                                loc.isApproved -> Icons.Rounded.Star
                                                loc.isResidence -> Icons.Rounded.Home
                                                else -> ImageVector.vectorResource(R.drawable.ic_restaurant)
                                            },
                                            contentDescription = null,
                                            tint = if (loc.isApproved || isItemSelected) {
                                                HazemRoyalColors.BrightGold
                                            } else {
                                                HazemRoyalColors.PureWhite
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = loc.displayName(
                                                java.util.Locale.getDefault().language
                                            ),
                                            color = HazemRoyalColors.PureWhite,
                                            fontFamily = CairoFontFamily,
                                            fontWeight = if (isItemSelected || loc.isApproved) {
                                                FontWeight.ExtraBold
                                            } else {
                                                FontWeight.SemiBold
                                            },
                                            fontSize = 13.5.sp,
                                            softWrap = true,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = if (loc.isApproved) {
                                                    stringResource(R.string.approved_accommodation_badge)
                                                } else if (loc.isResidence) {
                                                    stringResource(R.string.location_type_residence)
                                                } else {
                                                    stringResource(R.string.location_type_central_restaurant)
                                                },
                                                color = if (loc.isApproved) {
                                                    HazemRoyalColors.BrightGold
                                                } else {
                                                    HazemRoyalColors.SecondaryText
                                                },
                                                fontFamily = CairoFontFamily,
                                                fontWeight = if (loc.isApproved) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 11.sp
                                            )
                                            Text(
                                                text = "#${loc.depotId} • ${loc.wilayaCode}",
                                                color = HazemRoyalColors.SecondaryText,
                                                fontFamily = CairoFontFamily,
                                                fontSize = 11.sp
                                            )
                                            val itemResId = loc.residenceId
                                            if (loc.isResidence && itemResId != null && itemResId != loc.depotId) {
                                                Text(
                                                    text = stringResource(R.string.residence_id_badge, itemResId),
                                                    color = HazemRoyalColors.MetallicGold,
                                                    fontFamily = CairoFontFamily,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                    }
                                    if (isItemSelected) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = stringResource(R.string.selected_badge),
                                            tint = HazemRoyalColors.BrightGold,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        )
                        if (index < locations.lastIndex) {
                            HorizontalDivider(
                                color = HazemRoyalColors.BorderDark.copy(alpha = 0.65f),
                                thickness = 0.8.dp
                            )
                        }
                    }
                }
            }
        }
    }
}
