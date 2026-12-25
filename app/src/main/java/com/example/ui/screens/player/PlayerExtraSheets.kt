package com.example.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected as semanticsSelected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BookmarkEntity
import com.example.data.local.PlaylistWithCount
import com.example.data.local.VideoEntity
import com.example.data.preferences.PlayerSettings
import com.example.player.AspectMode
import com.example.player.DecoderMode
import com.example.player.ResumeMode
import com.example.player.SleepTimerAction
import com.example.player.SubtitleFont
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.SurfaceElevated
import com.example.utils.formatDurationMs
import com.example.utils.formatDurationSeconds
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun DecoderSheetContent(
    currentMode: DecoderMode,
    softwareFallback: Boolean,
    fastLavcDecode: Boolean,
    accentColor: Color,
    onSelectMode: (DecoderMode) -> Unit,
    onSoftwareFallbackChange: (Boolean) -> Unit,
    onFastLavcChange: (Boolean) -> Unit
) {
    OverlaySheetTitle(title = "Video decoder")
    DecoderMode.entries.forEach { mode ->
        OverlayRadioRow(
            label = "${mode.label} — ${mode.description}",
            selected = currentMode == mode,
            accentColor = accentColor,
            onClick = { onSelectMode(mode) }
        )
    }
    Spacer(modifier = Modifier.height(6.dp))
    HorizontalDivider(color = SurfaceBorder, thickness = 1.dp)
    Spacer(modifier = Modifier.height(6.dp))
    SheetCheckboxRow(
        label = "Software fallback",
        checked = softwareFallback,
        accentColor = accentColor,
        onCheckedChange = onSoftwareFallbackChange
    )
    SheetCheckboxRow(
        label = "Fast lavc decode",
        checked = fastLavcDecode,
        accentColor = accentColor,
        onCheckedChange = onFastLavcChange
    )
}

@Composable
internal fun AspectZoomSheetContent(
    currentAspect: AspectMode,
    videoScale: Float,
    accentColor: Color,
    onSelectAspect: (AspectMode) -> Unit,
    onZoomChange: (Float) -> Unit,
    onReset: () -> Unit
) {
    val zoomPct = (videoScale * 100f).roundToInt()
    CompactSheetTitle(
        title = "Aspect Ratio & Zoom",
        trailing = {
            Text(
                text = "${currentAspect.label} · $zoomPct%",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor,
                maxLines = 1
            )
        }
    )
    Spacer(modifier = Modifier.height(8.dp))

    // 2 rows × 4 equal chips (36dp height, 3dp H gap, 12dp active radius)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(AspectMode.FIT, AspectMode.FILL, AspectMode.CROP, AspectMode.RATIO_16_9).forEach { mode ->
            SheetChip(
                label = mode.label,
                selected = currentAspect == mode,
                accentColor = accentColor,
                height = 36.dp,
                cornerRadius = 12.dp,
                onClick = { onSelectAspect(mode) },
                modifier = Modifier.weight(1f)
            )
        }
    }
    Spacer(modifier = Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SheetChip(
            label = AspectMode.RATIO_4_3.label,
            selected = currentAspect == AspectMode.RATIO_4_3,
            accentColor = accentColor,
            height = 36.dp,
            cornerRadius = 12.dp,
            onClick = { onSelectAspect(AspectMode.RATIO_4_3) },
            modifier = Modifier.weight(1f)
        )
        SheetChip(
            label = AspectMode.ORIGINAL.label,
            selected = currentAspect == AspectMode.ORIGINAL,
            accentColor = accentColor,
            height = 36.dp,
            cornerRadius = 12.dp,
            onClick = { onSelectAspect(AspectMode.ORIGINAL) },
            modifier = Modifier.weight(1f)
        )
        SheetChip(
            label = "150%",
            selected = abs(videoScale - 1.5f) < 0.04f,
            accentColor = accentColor,
            height = 36.dp,
            cornerRadius = 12.dp,
            onClick = { onZoomChange(1.5f) },
            modifier = Modifier.weight(1f)
        )
        SheetChip(
            label = "200%",
            selected = abs(videoScale - 2.0f) < 0.04f,
            accentColor = accentColor,
            height = 36.dp,
            cornerRadius = 12.dp,
            onClick = { onZoomChange(2.0f) },
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(modifier = Modifier.height(10.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Zoom",
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
            color = InkPrimary,
            modifier = Modifier.width(48.dp)
        )
        KinoXThinSlider(
            value = videoScale.coerceIn(0.5f, 3.0f),
            valueRange = 0.5f..3.0f,
            accentColor = accentColor,
            onValueChange = onZoomChange,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "$zoomPct%",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            ),
            color = accentColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(44.dp)
        )
    }

    Spacer(modifier = Modifier.height(10.dp))
    SheetActionButton(
        label = "Reset",
        accentColor = accentColor,
        filled = false,
        height = 38.dp,
        onClick = onReset,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
internal fun PictureRotateSheetContent(
    rotationDegrees: Int,
    mirrorFlip: Boolean,
    nightMode: Boolean,
    picBrightness: Int,
    picContrast: Int,
    picSaturation: Int,
    picGamma: Int,
    picSharpness: Int,
    deinterlaceMode: String,
    accentColor: Color,
    onSelectRotation: (Int) -> Unit,
    onToggleMirror: (Boolean) -> Unit,
    onToggleNightMode: (Boolean) -> Unit,
    onPicValuesChange: (brightness: Int, contrast: Int, saturation: Int, gamma: Int, sharpness: Int) -> Unit,
    onCycleDeinterlace: () -> Unit,
    onApplyFilters: () -> Unit,
    onReset: () -> Unit
) {
    CompactSheetTitle(title = "Picture & Rotate")
    Text(
        text = "Filters apply directly to video output (best in HW+ or SW mode).",
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
        color = InkSecondary,
        modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(0, 90, 180, 270).forEach { deg ->
            SheetChip(
                label = "${deg}°",
                selected = rotationDegrees == deg,
                accentColor = accentColor,
                height = 32.dp,
                cornerRadius = 10.dp,
                onClick = { onSelectRotation(deg) },
                modifier = Modifier.weight(1f)
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CompactSwitchPill(
            label = "Mirror",
            checked = mirrorFlip,
            accentColor = accentColor,
            onCheckedChange = onToggleMirror,
            modifier = Modifier.weight(1f)
        )
        CompactSwitchPill(
            label = "Night",
            checked = nightMode,
            accentColor = accentColor,
            onCheckedChange = onToggleNightMode,
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(modifier = Modifier.height(8.dp))
    FilterSliderRow(
        label = "Brightness",
        value = picBrightness,
        valueRange = -100f..100f,
        accentColor = accentColor,
        onValueChange = { onPicValuesChange(it, picContrast, picSaturation, picGamma, picSharpness) }
    )
    FilterSliderRow(
        label = "Contrast",
        value = picContrast,
        valueRange = -100f..100f,
        accentColor = accentColor,
        onValueChange = { onPicValuesChange(picBrightness, it, picSaturation, picGamma, picSharpness) }
    )
    FilterSliderRow(
        label = "Saturation",
        value = picSaturation,
        valueRange = -100f..100f,
        accentColor = accentColor,
        onValueChange = { onPicValuesChange(picBrightness, picContrast, it, picGamma, picSharpness) }
    )
    FilterSliderRow(
        label = "Gamma",
        value = picGamma,
        valueRange = -100f..100f,
        accentColor = accentColor,
        onValueChange = { onPicValuesChange(picBrightness, picContrast, picSaturation, it, picSharpness) }
    )
    FilterSliderRow(
        label = "Sharpness",
        value = picSharpness,
        valueRange = 0f..100f,
        accentColor = accentColor,
        onValueChange = { onPicValuesChange(picBrightness, picContrast, picSaturation, picGamma, it) }
    )

    Spacer(modifier = Modifier.height(4.dp))
    val deintLabel = when (deinterlaceMode) {
        "yes" -> "On"
        "auto" -> "Auto"
        else -> "Off"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceElevated)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onCycleDeinterlace)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Deinterlace",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
            color = InkPrimary
        )
        Text(
            text = "$deintLabel (tap to cycle)",
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
            color = accentColor
        )
    }

    Spacer(modifier = Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SheetActionButton(
            label = "Reset",
            accentColor = accentColor,
            filled = false,
            height = 38.dp,
            onClick = onReset,
            modifier = Modifier.weight(1f)
        )
        SheetActionButton(
            label = "Apply Filters",
            accentColor = accentColor,
            filled = true,
            height = 38.dp,
            onClick = onApplyFilters,
            modifier = Modifier.weight(1.5f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SubtitleStyleSheetContent(
    settings: PlayerSettings,
    accentColor: Color,
    onFontChange: (SubtitleFont) -> Unit,
    onSizeChange: (Int) -> Unit,
    onColorChange: (String) -> Unit,
    onBoxOpacityChange: (Float) -> Unit,
    onOutlineChange: (Float) -> Unit,
    onMarginChange: (Int) -> Unit,
    onLiftGapChange: (Int) -> Unit,
    onBoldChange: (Boolean) -> Unit,
    onShadowChange: (Boolean) -> Unit,
    onResetPosition: () -> Unit,
    onDone: () -> Unit
) {
    val colorSwatches = remember {
        listOf(
            Triple("#FFFFFFFF", Color.White, "White subtitle color"),
            Triple("#FFFF6B4A", Color(0xFFFF6B4A), "Coral subtitle color"),
            Triple("#FFFFD166", Color(0xFFFFD166), "Yellow subtitle color"),
            Triple("#FF90E0EF", Color(0xFF90E0EF), "Cyan subtitle color"),
            Triple("#FFC7C7CC", Color(0xFFC7C7CC), "Gray subtitle color")
        )
    }

    CompactSheetTitle(title = "Subtitle Appearance & Font")
    Spacer(modifier = Modifier.height(6.dp))

    SectionLabel("FONT STYLE")
    TwoColChipGrid(
        items = SubtitleFont.entries.map { it.label to (settings.subtitleFont == it) },
        accentColor = accentColor,
        onSelectIndex = { onFontChange(SubtitleFont.entries[it]) }
    )

    Spacer(modifier = Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Font Size",
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
            color = InkPrimary,
            modifier = Modifier.width(66.dp)
        )
        KinoXThinSlider(
            value = settings.subtitleFontSize.toFloat(),
            valueRange = 12f..56f,
            accentColor = accentColor,
            onValueChange = { onSizeChange(it.roundToInt()) },
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${settings.subtitleFontSize}sp",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            ),
            color = accentColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(42.dp)
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(16, 20, 26, 34).forEach { sp ->
            SheetChip(
                label = "${sp}sp",
                selected = settings.subtitleFontSize == sp,
                accentColor = accentColor,
                height = 32.dp,
                cornerRadius = 10.dp,
                onClick = { onSizeChange(sp) },
                modifier = Modifier.weight(1f)
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))
    SectionLabel("TEXT COLOR")
    Row(
        modifier = Modifier.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        colorSwatches.forEach { (hex, col, label) ->
            val isSelected = settings.subtitleColorHex.equals(hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(30.dp)
                    .semantics {
                        contentDescription = label
                        semanticsSelected = isSelected
                    }
                    .clip(CircleShape)
                    .background(col)
                    .border(
                        width = if (isSelected) 2.5.dp else 1.dp,
                        color = if (isSelected) SignalCoral else SurfaceBorder,
                        shape = CircleShape
                    )
                    .clickable { onColorChange(hex) }
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))
    SectionLabel("BACKGROUND BOX OPACITY")
    val opacityOptions = remember {
        listOf(0f to "Off", 0.25f to "25%", 0.5f to "50%", 0.75f to "75%", 1f to "100%")
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        opacityOptions.forEach { (op, label) ->
            SheetChip(
                label = label,
                selected = abs(settings.subtitleBoxOpacity - op) < 0.05f,
                accentColor = accentColor,
                height = 36.dp,
                cornerRadius = 12.dp,
                onClick = { onBoxOpacityChange(op) }
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))
    SectionLabel("OUTLINE / STROKE")
    val outlineOptions = remember {
        listOf(0f to "None", 1.5f to "Thin", 3f to "Medium", 5f to "Thick")
    }
    TwoColChipGrid(
        items = outlineOptions.map { (dpVal, label) ->
            label to (abs(settings.subtitleOutlineDp - dpVal) < 0.2f)
        },
        accentColor = accentColor,
        onSelectIndex = { onOutlineChange(outlineOptions[it].first) }
    )

    Spacer(modifier = Modifier.height(8.dp))
    SectionLabel("DEFAULT BOTTOM MARGIN")
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(8, 16, 24, 40, 56).forEach { dpVal ->
            SheetChip(
                label = "${dpVal}dp",
                selected = settings.subtitleBottomMarginDp == dpVal,
                accentColor = accentColor,
                height = 34.dp,
                cornerRadius = 10.dp,
                onClick = { onMarginChange(dpVal) }
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))
    SectionLabel("HUD LIFT GAP")
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(8, 12, 20, 32, 44).forEach { dpVal ->
            SheetChip(
                label = "${dpVal}dp",
                selected = settings.subtitleHudLiftGapDp == dpVal,
                accentColor = accentColor,
                height = 34.dp,
                cornerRadius = 10.dp,
                onClick = { onLiftGapChange(dpVal) }
            )
        }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SheetCheckboxRow(
            label = "Bold",
            checked = settings.subtitleBold,
            accentColor = accentColor,
            minHeight = 38.dp,
            fontSizeSp = 13f,
            onCheckedChange = onBoldChange,
            modifier = Modifier.weight(1f)
        )
        SheetCheckboxRow(
            label = "Drop Shadow",
            checked = settings.subtitleDropShadow,
            accentColor = accentColor,
            minHeight = 38.dp,
            fontSizeSp = 13f,
            onCheckedChange = onShadowChange,
            modifier = Modifier.weight(1f)
        )
    }

    Text(
        text = "Tip: Long-press caption on video to drag position, or pinch with two fingers to resize live.",
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
        color = InkSecondary,
        modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SheetActionButton(
            label = "Reset Pos",
            accentColor = accentColor,
            filled = false,
            height = 38.dp,
            onClick = onResetPosition,
            modifier = Modifier.weight(1f)
        )
        SheetActionButton(
            label = "Done",
            accentColor = accentColor,
            filled = true,
            height = 38.dp,
            onClick = onDone,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun SleepTimerSheetContent(
    sleepTimerMinutesRemaining: Int?,
    sleepAtEndOfVideo: Boolean,
    sleepAction: SleepTimerAction,
    accentColor: Color,
    onSelectAction: (SleepTimerAction) -> Unit,
    onSelectMinutes: (Int?) -> Unit,
    onSelectEndOfVideo: () -> Unit
) {
    val headerTitle = when {
        sleepAtEndOfVideo -> "Sleep Timer · End of Video"
        sleepTimerMinutesRemaining != null -> "Sleep Timer · ${sleepTimerMinutesRemaining}m left"
        else -> "Sleep Timer"
    }
    CompactSheetTitle(title = headerTitle)

    // Tappable expire-action toggle (12.5sp bold accent)
    val nextAction = if (sleepAction == SleepTimerAction.PAUSE) {
        SleepTimerAction.PAUSE_AND_CLOSE
    } else {
        SleepTimerAction.PAUSE
    }
    Text(
        text = "When timer ends: ${sleepAction.label} (tap to switch)",
        style = MaterialTheme.typography.labelMedium.copy(
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold
        ),
        color = accentColor,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelectAction(nextAction) }
            .padding(vertical = 6.dp)
    )

    Spacer(modifier = Modifier.height(4.dp))

    val rows = listOf(
        Triple("Off", !sleepAtEndOfVideo && sleepTimerMinutesRemaining == null) { onSelectMinutes(null) },
        Triple("15 min", !sleepAtEndOfVideo && sleepTimerMinutesRemaining == 15) { onSelectMinutes(15) },
        Triple("30 min", !sleepAtEndOfVideo && sleepTimerMinutesRemaining == 30) { onSelectMinutes(30) },
        Triple("45 min", !sleepAtEndOfVideo && sleepTimerMinutesRemaining == 45) { onSelectMinutes(45) },
        Triple("60 min", !sleepAtEndOfVideo && sleepTimerMinutesRemaining == 60) { onSelectMinutes(60) },
        Triple("90 min", !sleepAtEndOfVideo && sleepTimerMinutesRemaining == 90) { onSelectMinutes(90) },
        Triple("End of Video", sleepAtEndOfVideo) { onSelectEndOfVideo() }
    )
    rows.forEach { (label, selected, onClick) ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) accentColor.copy(alpha = 0.14f) else Color.Transparent)
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                ),
                color = if (selected) accentColor else InkPrimary
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
        }
    }
}

@Composable
internal fun AbRepeatSheetContent(
    abA: Double?,
    abB: Double?,
    accentColor: Color,
    onSetA: () -> Unit,
    onSetB: () -> Unit,
    onReset: () -> Unit
) {
    OverlaySheetTitle(title = "A–B repeat", bottomSpacing = 10.dp)
    val statusText = when {
        abA == null && abB == null -> "No loop points set."
        abA != null && abB == null -> "A: ${formatDurationSeconds(abA)}  ·  B: Not set"
        abA != null && abB != null -> "Looping ${formatDurationSeconds(abA)} → ${formatDurationSeconds(abB)}"
        else -> "B: ${formatDurationSeconds(abB ?: 0.0)}"
    }
    Text(
        text = statusText,
        style = MaterialTheme.typography.bodyMedium.copy(
            fontSize = 14.sp,
            fontFamily = JetBrainsMonoFamily
        ),
        color = if (abA != null || abB != null) accentColor else InkPrimary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp)
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SheetActionButton(
            label = "Set A",
            accentColor = accentColor,
            filled = abA == null,
            height = 42.dp,
            onClick = onSetA,
            modifier = Modifier.weight(1f)
        )
        SheetActionButton(
            label = "Set B",
            accentColor = accentColor,
            filled = abA != null && abB == null,
            height = 42.dp,
            onClick = onSetB,
            modifier = Modifier.weight(1f)
        )
        SheetActionButton(
            label = "Reset",
            accentColor = accentColor,
            filled = false,
            height = 42.dp,
            onClick = onReset,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun BookmarksSheetContent(
    isVaultItem: Boolean,
    bookmarks: List<BookmarkEntity>,
    currentPosMs: Long,
    accentColor: Color,
    onAddBookmark: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onDelete: (Long) -> Unit
) {
    OverlaySheetTitle(title = "Bookmarks", bottomSpacing = 12.dp)
    if (isVaultItem) {
        Text(
            text = "Bookmarks are disabled for Private Vault videos.",
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary
        )
        return
    }
    SheetActionButton(
        label = "+ Add Bookmark (${formatDurationMs(currentPosMs)})",
        accentColor = accentColor,
        filled = true,
        height = 42.dp,
        cornerRadius = 21.dp,
        onClick = onAddBookmark,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(10.dp))
    if (bookmarks.isEmpty()) {
        Text(
            text = "No bookmarks saved for this video yet.",
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary,
            modifier = Modifier.padding(vertical = 6.dp)
        )
        return
    }
    bookmarks.forEach { bm ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onSeekTo(bm.positionMs) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatDurationMs(bm.positionMs),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor,
                modifier = Modifier.widthIn(min = 60.dp),
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = bm.label.ifBlank { "Saved marker" },
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { onDelete(bm.id) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Delete bookmark",
                    tint = SignalCoral,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
internal fun ResumeModeSheetContent(
    currentMode: ResumeMode,
    accentColor: Color,
    onSelectMode: (ResumeMode) -> Unit
) {
    OverlaySheetTitle(title = "Resume behavior")
    ResumeMode.entries.forEach { mode ->
        OverlayRadioRow(
            label = mode.label,
            selected = currentMode == mode,
            accentColor = accentColor,
            onClick = { onSelectMode(mode) }
        )
    }
}

@Composable
internal fun PlayerPlaylistPickerContent(
    video: VideoEntity,
    playlists: List<PlaylistWithCount>,
    accentColor: Color,
    onAddExisting: (Long, String) -> Unit,
    onCreateAndAdd: (String, String) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    OverlaySheetTitle(title = "Add to playlist")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = newName,
            onValueChange = { newName = it },
            label = { Text("New playlist") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        SheetChip(
            label = "Create",
            selected = true,
            accentColor = accentColor,
            height = 42.dp,
            onClick = {
                if (newName.isNotBlank()) {
                    onCreateAndAdd(newName.trim(), video.uri)
                    newName = ""
                }
            }
        )
    }
    Spacer(modifier = Modifier.height(10.dp))
    playlists.forEach { pl ->
        OverlayRadioRow(
            label = "${pl.name} (${pl.videoCount})",
            selected = false,
            accentColor = accentColor,
            onClick = { onAddExisting(pl.id, video.uri) }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
        color = InkSecondary,
        maxLines = 1
    )
}

@Composable
private fun TwoColChipGrid(
    items: List<Pair<String, Boolean>>,
    accentColor: Color,
    onSelectIndex: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.chunked(2).forEachIndexed { rowIdx, pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                pair.forEachIndexed { colIdx, (label, selected) ->
                    val globalIdx = rowIdx * 2 + colIdx
                    SheetChip(
                        label = label,
                        selected = selected,
                        accentColor = accentColor,
                        height = 36.dp,
                        cornerRadius = 12.dp,
                        onClick = { onSelectIndex(globalIdx) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FilterSliderRow(
    label: String,
    value: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    onValueChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
            color = InkPrimary,
            maxLines = 1,
            modifier = Modifier.width(76.dp)
        )
        KinoXThinSlider(
            value = value.toFloat().coerceIn(valueRange.start, valueRange.endInclusive),
            valueRange = valueRange,
            accentColor = accentColor,
            onValueChange = { onValueChange(it.roundToInt()) },
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (valueRange.start < 0f) "%+d".format(value) else "$value",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (value != 0) accentColor else InkSecondary,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(44.dp)
        )
    }
}

@Composable
private fun CompactSwitchPill(
    label: String,
    checked: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceElevated)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
            color = InkPrimary
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = InkOnAccent,
                checkedTrackColor = accentColor,
                uncheckedTrackColor = SurfaceCarbon
            )
        )
    }
}

@Composable
private fun SheetCheckboxRow(
    label: String,
    checked: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    minHeight: androidx.compose.ui.unit.Dp = 42.dp,
    fontSizeSp: Float = 13.5f
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = maxOf(minHeight, 48.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (checked) accentColor else Color.Transparent)
                .border(
                    width = if (checked) 0.dp else 2.dp,
                    color = if (checked) Color.Transparent else InkSecondary.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(4.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = InkOnAccent,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.Medium
            ),
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SheetActionButton(
    label: String,
    accentColor: Color,
    filled: Boolean,
    height: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: androidx.compose.ui.unit.Dp = 12.dp
) {
    Box(
        modifier = modifier
            .heightIn(min = maxOf(height, 48.dp))
            .clip(RoundedCornerShape(cornerRadius))
            .background(if (filled) accentColor else SurfaceElevated)
            .border(
                width = 1.dp,
                color = if (filled) accentColor else SurfaceBorder,
                shape = RoundedCornerShape(cornerRadius)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (filled) InkOnAccent else InkPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
