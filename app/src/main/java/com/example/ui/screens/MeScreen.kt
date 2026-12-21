package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.VideoEntity
import com.example.player.HomeQuickFilter
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaQuickFilterIcon
import com.example.ui.theme.NexaTheme
import com.example.utils.formatFileSize
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private val VaultViolet = Color(0xFF8B5CFF)
private val FavoritesRose = Color(0xFFFF3E5E)
private val OtherBlue = Color(0xFF2E8BFF)
private val ContinueGreen = Color(0xFF3BE268)

private data class WatchDayStat(
    val dateKey: String,
    val dayInitial: String,
    val minutes: Int
)

@Composable
fun MeScreen(
    rawVideos: List<VideoEntity>,
    folderNamesByUri: Map<String, String>,
    vaultCount: Int,
    favoritesCount: Int,
    playlistsCount: Int,
    dailyWatchMinutes: Map<String, Int>,
    isVaultLocked: Boolean,
    hasVaultPin: Boolean,
    accentColor: Color,
    onOpenVault: () -> Unit,
    onOpenQuickFilter: (HomeQuickFilter) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = NexaTheme.colors
    val cardBorderColor = if (palette.isDark) Color(0xFF23262C) else palette.borderPopover
    val labelMuted = if (palette.isDark) Color(0xFF8E959E) else palette.inkSecondary
    val legendMuted = if (palette.isDark) Color(0xFF9EA6B0) else palette.inkSecondary

    val storageStats = remember(rawVideos, folderNamesByUri) {
        var moviesBytes = 0L
        var musicBytes = 0L
        var travelBytes = 0L
        var otherBytes = 0L

        rawVideos.forEach { video ->
            val folderName = video.folderUri?.let { folderNamesByUri[it] }.orEmpty().lowercase(Locale.US)
            val titleLower = video.title.lowercase(Locale.US)
            val size = video.sizeBytes.coerceAtLeast(0L)
            when {
                folderName.contains("movie") || folderName.contains("film") ||
                    folderName.contains("anime") || folderName.contains("series") ||
                    folderName.contains("4k") || video.height >= 2160 -> moviesBytes += size

                folderName.contains("music") || folderName.contains("song") ||
                    folderName.contains("audio") || folderName.contains("concert") ||
                    titleLower.contains("music") -> musicBytes += size

                folderName.contains("camera") || folderName.contains("dcim") ||
                    folderName.contains("travel") || folderName.contains("download") ||
                    folderName.contains("whatsapp") || folderName.contains("trip") ||
                    folderName.contains("screen") -> travelBytes += size

                else -> otherBytes += size
            }
        }
        val total = moviesBytes + musicBytes + travelBytes + otherBytes
        listOf(moviesBytes, musicBytes, travelBytes, otherBytes) to total
    }

    val categoryBytes = storageStats.first
    val totalStorageBytes = storageStats.second
    val totalStorageLabel = remember(totalStorageBytes) {
        if (totalStorageBytes <= 0L) "0 MB" else formatFileSize(totalStorageBytes)
    }

    val weekDays = remember(dailyWatchMinutes) {
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayFmt = SimpleDateFormat("EEEEE", Locale.US)
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)
        (0..6).map {
            val key = keyFmt.format(cal.time)
            val initial = dayFmt.format(cal.time).uppercase(Locale.US)
            val mins = dailyWatchMinutes[key] ?: 0
            cal.add(Calendar.DAY_OF_YEAR, 1)
            WatchDayStat(key, initial, mins)
        }
    }

    var selectedDayIndex by remember { mutableIntStateOf(6) }
    val activeDay = weekDays.getOrElse(selectedDayIndex) { weekDays.last() }
    val weekAverageMinutes = remember(weekDays) {
        val sum = weekDays.sumOf { it.minutes }
        sum / 7.0
    }
    val maxDayMinutes = remember(weekDays) {
        weekDays.maxOfOrNull { it.minutes }?.coerceAtLeast(1) ?: 1
    }
    val deltaText = remember(activeDay, weekAverageMinutes) {
        if (weekAverageMinutes <= 0.0) {
            if (selectedDayIndex == 6) "Today" else "0m"
        } else {
            val pct = (((activeDay.minutes - weekAverageMinutes) / weekAverageMinutes) * 100.0).roundToInt()
            if (pct >= 0) "+$pct%" else "$pct%"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgPlain)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Video Storage Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.cardBg)
                .border(1.dp, cardBorderColor, RoundedCornerShape(20.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = "VIDEO STORAGE",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.2.sp,
                        color = labelMuted
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = totalStorageLabel,
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 23.sp,
                        color = palette.inkPrimary
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(top = 3.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (palette.isDark) Color(0xFF1A1D21) else palette.pillBg)
                        .border(1.dp, if (palette.isDark) Color(0xFF272B31) else cardBorderColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${rawVideos.size} CLIPS",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.6.sp,
                        color = accentColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Segmented Storage Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(CircleShape)
                    .background(if (palette.isDark) Color(0xFF0E1013) else palette.thumbBg)
                    .border(1.dp, if (palette.isDark) Color(0xFF262930) else cardBorderColor, CircleShape)
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val segmentColors = listOf(accentColor, VaultViolet, FavoritesRose, OtherBlue)
                if (totalStorageBytes <= 0L) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(if (palette.isDark) Color(0xFF26282E) else palette.pillBg)
                    )
                } else {
                    val activeSegments = categoryBytes.mapIndexedNotNull { index, bytes ->
                        if (bytes > 0L) {
                            val weight = (bytes.toFloat() / totalStorageBytes.toFloat()).coerceAtLeast(0.06f)
                            index to weight
                        } else null
                    }
                    activeSegments.forEachIndexed { pos, (catIdx, weight) ->
                        val shape = when {
                            activeSegments.size == 1 -> CircleShape
                            pos == 0 -> RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp, topEnd = 3.dp, bottomEnd = 3.dp)
                            pos == activeSegments.lastIndex -> RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 50.dp, bottomEnd = 50.dp)
                            else -> RoundedCornerShape(3.dp)
                        }
                        Box(
                            modifier = Modifier
                                .weight(weight)
                                .fillMaxHeight()
                                .clip(shape)
                                .background(segmentColors[catIdx])
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 2x2 Legend
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StorageLegendItem(
                        color = accentColor,
                        label = "Movies & 4K",
                        textColor = legendMuted,
                        modifier = Modifier.weight(1f)
                    )
                    StorageLegendItem(
                        color = VaultViolet,
                        label = "Music Videos",
                        textColor = legendMuted,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StorageLegendItem(
                        color = FavoritesRose,
                        label = "Travel & Camera",
                        textColor = legendMuted,
                        modifier = Modifier.weight(1f)
                    )
                    StorageLegendItem(
                        color = OtherBlue,
                        label = "Other Videos",
                        textColor = legendMuted,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Weekly Watch Time Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.cardBg)
                .border(1.dp, cardBorderColor, RoundedCornerShape(20.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = "WEEKLY WATCH TIME",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.2.sp,
                        color = labelMuted
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatWatchMinutes(activeDay.minutes),
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 23.sp,
                        color = palette.inkPrimary
                    )
                }
                Text(
                    text = deltaText,
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = accentColor,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                weekDays.forEachIndexed { idx, stat ->
                    val isActive = idx == selectedDayIndex
                    val barFraction = if (stat.minutes <= 0) {
                        0.16f
                    } else {
                        (stat.minutes.toFloat() / maxDayMinutes.toFloat()).coerceIn(0.22f, 1f)
                    }
                    val inactiveBarColor = if (palette.isDark) Color(0xFF26282E) else palette.pillBg
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedDayIndex = idx }
                            .testTag("me_watch_day_$idx"),
                        verticalArrangement = Arrangement.Bottom,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 38.dp)
                                    .fillMaxWidth(0.88f)
                                    .fillMaxHeight(barFraction)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (isActive) accentColor else inactiveBarColor)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stat.dayInitial,
                            fontFamily = InterFamily,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp,
                            color = if (isActive) palette.inkPrimary else palette.inkSecondary
                        )
                    }
                }
            }
        }

        // 3. 2x2 Quick Access Tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val vaultSubtitle = when {
                !hasVaultPin -> "Set up PIN"
                isVaultLocked -> "$vaultCount locked"
                else -> "$vaultCount unlocked"
            }
            QuickAccessTile(
                icon = {
                    NexaQuickFilterIcon(
                        filter = HomeQuickFilter.PRIVATE_VAULT,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                },
                title = "Private Vault",
                subtitle = vaultSubtitle,
                containerColor = VaultViolet,
                borderColor = VaultViolet,
                titleColor = Color.White,
                subtitleColor = Color.White.copy(alpha = 0.82f),
                onClick = onOpenVault,
                testTag = "me_private_vault_row",
                modifier = Modifier.weight(1f)
            )
            QuickAccessTile(
                icon = {
                    NexaQuickFilterIcon(
                        filter = HomeQuickFilter.FAVORITES,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                },
                title = "Favorites",
                subtitle = "$favoritesCount saved",
                containerColor = FavoritesRose,
                borderColor = FavoritesRose,
                titleColor = Color.White,
                subtitleColor = Color.White.copy(alpha = 0.82f),
                onClick = { onOpenQuickFilter(HomeQuickFilter.FAVORITES) },
                testTag = "me_favorites_tile",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickAccessTile(
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                },
                title = "Settings",
                subtitle = "Preferences",
                containerColor = palette.cardBg,
                borderColor = cardBorderColor,
                titleColor = palette.inkPrimary,
                subtitleColor = palette.inkSecondary,
                onClick = onOpenSettings,
                testTag = "me_settings_row",
                modifier = Modifier.weight(1f)
            )
            QuickAccessTile(
                icon = {
                    NexaQuickFilterIcon(
                        filter = HomeQuickFilter.PLAYLISTS,
                        tint = ContinueGreen,
                        modifier = Modifier.size(18.dp)
                    )
                },
                title = "Playlists",
                subtitle = "$playlistsCount lists",
                containerColor = palette.cardBg,
                borderColor = cardBorderColor,
                titleColor = palette.inkPrimary,
                subtitleColor = palette.inkSecondary,
                onClick = { onOpenQuickFilter(HomeQuickFilter.PLAYLISTS) },
                testTag = "me_playlists_tile",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun StorageLegendItem(
    color: Color,
    label: String,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            fontFamily = InterFamily,
            fontSize = 11.5.sp,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickAccessTile(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    containerColor: Color,
    borderColor: Color,
    titleColor: Color,
    subtitleColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .heightIn(min = 94.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        icon()
        Spacer(modifier = Modifier.height(10.dp))
        Column {
            Text(
                text = title,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontFamily = InterFamily,
                fontSize = 11.sp,
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatWatchMinutes(minutes: Int): String {
    if (minutes <= 0) return "0m"
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "${h}h ${m.toString().padStart(2, '0')}m" else "${m}m"
}
