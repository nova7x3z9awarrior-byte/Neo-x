package com.example.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.player.HudControlGroup
import com.example.player.HudControlTransform
import com.example.player.PlayerHudLayout
import com.example.ui.theme.onAccentColor
import kotlin.math.roundToInt

/**
 * Floating live player controls layout customizer:
 * Lets the user resize, shorten/lengthen, and nudge each HUD control group in real time
 * while seeing the actual player OSD live behind it. Can toggle dock position Top/Bottom.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlayerControlsCustomizerOverlay(
    draftLayout: PlayerHudLayout,
    accentColor: Color,
    onDraftChange: (PlayerHudLayout) -> Unit,
    onSave: (PlayerHudLayout) -> Unit,
    onCancel: () -> Unit
) {
    var selectedGroup by remember { mutableStateOf(HudControlGroup.TOOL_ROW) }
    var dockAtTop by remember { mutableStateOf(true) }
    val current = draftLayout.get(selectedGroup)

    val safeHorizontalInsets = WindowInsets.navigationBarsIgnoringVisibility
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal)
    val safeVerticalInset = if (dockAtTop) {
        WindowInsets.statusBarsIgnoringVisibility
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Top)
    } else {
        WindowInsets.navigationBarsIgnoringVisibility
            .only(WindowInsetsSides.Bottom)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(safeHorizontalInsets)
    ) {
        val isLandscape = maxWidth >= maxHeight
        val cardWidth = if (isLandscape) minOf(maxWidth * 0.62f, 440.dp) else maxWidth - 24.dp
        val maxScrollHeight = if (isLandscape) maxHeight * 0.42f else maxHeight * 0.48f

        Column(
            modifier = Modifier
                .align(if (dockAtTop) Alignment.TopCenter else Alignment.BottomCenter)
                .windowInsetsPadding(safeVerticalInset)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .width(cardWidth)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xEB151518))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("controls_customizer_panel")
        ) {
            // Header row: title + dock toggle + Reset All
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Controls Layout",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable { dockAtTop = !dockAtTop }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("customizer_dock_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = "Move panel top or bottom",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (dockAtTop) "Bottom" else "Top",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = "Reset All",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onDraftChange(PlayerHudLayout.DEFAULT) }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("customizer_reset_all")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Wrap all group selector chips so Lock, Aspect Ratio, Progress Bar & Start Over are all immediately visible
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HudControlGroup.entries.forEach { group ->
                    val selected = group == selectedGroup
                    Box(
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (selected) accentColor else Color.White.copy(alpha = 0.08f)
                            )
                            .clickable { selectedGroup = group }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("customizer_group_${group.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = group.label,
                            fontSize = 11.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) onAccentColor(accentColor) else Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Sliders for selected group
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxScrollHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                CustomizerSliderRow(
                    label = "Size",
                    valueText = "${(current.scale * 100f).roundToInt()}%",
                    value = current.scale,
                    valueRange = 0.65f..1.50f,
                    accentColor = accentColor,
                    onValueChange = { next ->
                        onDraftChange(draftLayout.update(selectedGroup, current.copy(scale = next)))
                    }
                )

                if (selectedGroup.supportsWidth) {
                    CustomizerSliderRow(
                        label = "Length",
                        valueText = "${(current.widthFactor * 100f).roundToInt()}%",
                        value = current.widthFactor,
                        valueRange = 0.40f..1.08f,
                        accentColor = accentColor,
                        onValueChange = { next ->
                            onDraftChange(draftLayout.update(selectedGroup, current.copy(widthFactor = next)))
                        }
                    )
                }

                CustomizerSliderRow(
                    label = "Left / Right",
                    valueText = "${current.offsetXDp.roundToInt()} dp",
                    value = current.offsetXDp,
                    valueRange = -100f..100f,
                    accentColor = accentColor,
                    onValueChange = { next ->
                        onDraftChange(draftLayout.update(selectedGroup, current.copy(offsetXDp = next)))
                    }
                )

                CustomizerSliderRow(
                    label = "Up / Down",
                    valueText = "${current.offsetYDp.roundToInt()} dp",
                    value = current.offsetYDp,
                    valueRange = -100f..100f,
                    accentColor = accentColor,
                    onValueChange = { next ->
                        onDraftChange(draftLayout.update(selectedGroup, current.copy(offsetYDp = next)))
                    }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 1.dp)
            Spacer(modifier = Modifier.height(8.dp))

            // Footer buttons: Reset group | Cancel | Done (Save)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Reset",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onDraftChange(
                                draftLayout.update(
                                    selectedGroup,
                                    PlayerHudLayout.DEFAULT.get(selectedGroup)
                                )
                            )
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag("customizer_reset_group")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(50))
                            .clickable(onClick = onCancel)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("customizer_cancel_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White
                        )
                    }

                    Box(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(50))
                            .background(accentColor)
                            .clickable { onSave(draftLayout) }
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .testTag("customizer_done_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Done",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = onAccentColor(accentColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomizerSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.9f),
            maxLines = 1,
            modifier = Modifier.width(78.dp)
        )
        KinoXThinSlider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            valueRange = valueRange,
            accentColor = accentColor,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = valueText,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.85f),
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 50.dp)
        )
    }
}
