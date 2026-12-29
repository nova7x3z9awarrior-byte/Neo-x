package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material3.HorizontalDivider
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
import com.example.music.data.AudioTrackItem
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaFolderLockIcon
import com.example.ui.theme.NexaSettingsGearIcon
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

private const val THREE_MINUTES_MS = 3L * 60L * 1000L
private const val ONE_HOUR_MS = 60L * 60L * 1000L

private data class StorageBucket(
    val count: Int = 0,
    val bytes: Long = 0L
)

private data class VideoStorageStats(
    val movies: StorageBucket,
    val longClips: StorageBucket,
    val shorts: StorageBucket,
    val hdVideos: StorageBucket,
    val totalBytes: Long
)

@Composable
fun MeScreen(
    rawVideos: List<VideoEntity>,
    dailyWatchMinutes: Map<String, Int>,
    hasVaultPin: Boolean,
    accentColor: Color,
    onOpenVault: () -> Unit,
    onOpenSettings: () -> Unit,
    musicTracks: List<AudioTrackItem> = emptyList(),
    dailyMusicMinutes: Map<String, Int> = emptyMap(),
    showMusicStats: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = NexaTheme.colors
    val labelMuted = if (palette.isDark) Color(0xFF8E959E) else palette.inkSecondary
    val legendMuted = if (palette.isDark) Color(0xFF9EA6B0) else palette.inkSecondary

    val storageStats = remember(rawVideos) {
        var moviesCount = 0
        var moviesBytes = 0L
        var longCount = 0
        var longBytes = 0L
        var shortsCount = 0
        var shortsBytes = 0L
        var hdCount = 0
        var hdBytes = 0L

        rawVideos.forEach { video ->
            val size = video.sizeBytes.coerceAtLeast(0L)
            val duration = video.durationMs.coerceAtLeast(0L)
            when {
                duration >= ONE_HOUR_MS -> {
                    moviesCount++
                    moviesBytes += size
                }
                duration >= THREE_MINUTES_MS -> {
                    longCount++
                    longBytes += size
                }
                else -> {
                    shortsCount++
                    shortsBytes += size
                }
            }

            if (video.width > 0 && video.height > 0) {
                val maxDim = maxOf(video.width, video.height)
                val minDim = minOf(video.width, video.height)
                if (maxDim >= 1260 || minDim >= 700) {
                    hdCount++
                    hdBytes += size
                }
            }
        }

        val total = moviesBytes + longBytes + shortsBytes
        VideoStorageStats(
            movies = StorageBucket(count = moviesCount, bytes = moviesBytes),
            longClips = StorageBucket(count = longCount, bytes = longBytes),
            shorts = StorageBucket(count = shortsCount, bytes = shortsBytes),
            hdVideos = StorageBucket(count = hdCount, bytes = hdBytes),
            totalBytes = total
        )
    }

    val durationSegmentBytes = remember(storageStats) {
        listOf(storageStats.movies.bytes, storageStats.longClips.bytes, storageStats.shorts.bytes)
    }
    val totalStorageBytes = storageStats.totalBytes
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

    val musicWeekDays = remember(dailyMusicMinutes) {
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayFmt = SimpleDateFormat("EEEEE", Locale.US)
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)
        (0..6).map {
            val key = keyFmt.format(cal.time)
            val initial = dayFmt.format(cal.time).uppercase(Locale.US)
            val mins = dailyMusicMinutes[key] ?: 0
            cal.add(Calendar.DAY_OF_YEAR, 1)
            WatchDayStat(key, initial, mins)
        }
    }
    var selectedMusicDayIndex by remember { mutableIntStateOf(6) }
    val activeMusicDay = musicWeekDays.getOrElse(selectedMusicDayIndex) { musicWeekDays.last() }
    val musicWeekAverageMinutes = remember(musicWeekDays) {
        musicWeekDays.sumOf { it.minutes } / 7.0
    }
    val maxMusicDayMinutes = remember(musicWeekDays) {
        musicWeekDays.maxOfOrNull { it.minutes }?.coerceAtLeast(1) ?: 1
    }
    val musicDeltaText = remember(activeMusicDay, musicWeekAverageMinutes, selectedMusicDayIndex) {
        if (musicWeekAverageMinutes <= 0.0) {
            if (selectedMusicDayIndex == 6) "Today" else "0m"
        } else {
            val pct = (((activeMusicDay.minutes - musicWeekAverageMinutes) / musicWeekAverageMinutes) * 100.0).roundToInt()
            if (pct >= 0) "+$pct%" else "$pct%"
        }
    }
    val totalMusicDurationMs = remember(musicTracks) {
        musicTracks.sumOf { it.durationMs.coerceAtLeast(0L) }
    }
    val totalMusicBytes = remember(musicTracks) {
        musicTracks.sumOf { it.sizeBytes.coerceAtLeast(0L) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgPlain)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Me",
            fontFamily = InterFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            letterSpacing = (-0.55).sp,
            color = palette.inkPrimary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
        )

        // 1. Video Storage Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.cardBg)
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
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val segmentColors = listOf(accentColor, VaultViolet, FavoritesRose)
                if (totalStorageBytes <= 0L) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(if (palette.isDark) Color(0xFF26282E) else palette.pillBg)
                    )
                } else {
                    val activeSegments = durationSegmentBytes.mapIndexedNotNull { index, bytes ->
                        if (bytes > 0L) {
                            val weight = (bytes.toFloat() / totalStorageBytes.toFloat()).coerceAtLeast(0.01f)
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

            Spacer(modifier = Modifier.height(12.dp))

            // Duration Breakdown (mutually exclusive: sums to 100% of total video storage)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StorageStatRow(
                    color = accentColor,
                    label = "Movies",
                    hint = "1h+",
                    bucket = storageStats.movies,
                    labelColor = palette.inkPrimary,
                    mutedColor = legendMuted,
                    valueColor = palette.inkPrimary
                )
                StorageStatRow(
                    color = VaultViolet,
                    label = "Long Clips",
                    hint = "3m+",
                    bucket = storageStats.longClips,
                    labelColor = palette.inkPrimary,
                    mutedColor = legendMuted,
                    valueColor = palette.inkPrimary
                )
                StorageStatRow(
                    color = FavoritesRose,
                    label = "Shorts",
                    hint = "<3m",
                    bucket = storageStats.shorts,
                    labelColor = palette.inkPrimary,
                    mutedColor = legendMuted,
                    valueColor = palette.inkPrimary
                )
            }

            Spacer(modifier = Modifier.height(11.dp))
            HorizontalDivider(color = palette.lineSubtle, thickness = 0.8.dp)
            Spacer(modifier = Modifier.height(10.dp))

            // HD Videos (separate resolution metric so duration bar never double-counts)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StorageStatRow(
                    color = OtherBlue,
                    label = "HD Videos",
                    hint = "720p+",
                    bucket = storageStats.hdVideos,
                    labelColor = palette.inkPrimary,
                    mutedColor = legendMuted,
                    valueColor = palette.inkPrimary
                )
                val hdFraction = if (totalStorageBytes > 0L) {
                    (storageStats.hdVideos.bytes.toFloat() / totalStorageBytes.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(if (palette.isDark) Color(0xFF22252B) else palette.pillBg)
                ) {
                    if (hdFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(hdFraction.coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(OtherBlue)
                        )
                    }
                }
            }
        }

        // 2. Weekly Watch Time Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.cardBg)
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
                        0.04f
                    } else {
                        (stat.minutes.toFloat() / maxDayMinutes.toFloat()).coerceIn(0.12f, 1f)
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

        // 3. Music Listening Time & Audio Library Card
        if (showMusicStats) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.cardBg)
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            text = "MUSIC LISTENING TIME",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.5.sp,
                            letterSpacing = 1.2.sp,
                            color = labelMuted
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatWatchMinutes(activeMusicDay.minutes),
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 23.sp,
                            color = palette.inkPrimary
                        )
                    }
                    Text(
                        text = musicDeltaText,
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
                    musicWeekDays.forEachIndexed { idx, stat ->
                        val isActive = idx == selectedMusicDayIndex
                        val barFraction = if (stat.minutes <= 0) {
                            0.04f
                        } else {
                            (stat.minutes.toFloat() / maxMusicDayMinutes.toFloat()).coerceIn(0.12f, 1f)
                        }
                        val inactiveBarColor = if (palette.isDark) Color(0xFF26282E) else palette.pillBg
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedMusicDayIndex = idx }
                                .testTag("me_music_day_$idx"),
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

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = palette.lineSubtle, thickness = 0.8.dp)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Audio Library",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.5.sp,
                        color = palette.inkPrimary
                    )
                    val audioSizeText = if (totalMusicBytes <= 0L) "0 MB" else formatFileSize(totalMusicBytes)
                    val audioDurText = formatAudioHoursMinutes(totalMusicDurationMs)
                    Text(
                        text = "${musicTracks.size} songs  ·  $audioDurText  ·  $audioSizeText",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 4. Quick Access Tiles (Private Vault & Settings only)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val vaultSubtitle = if (!hasVaultPin) "Set up PIN" else "PIN protected"
            QuickAccessTile(
                icon = {
                    NexaFolderLockIcon(
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                },
                title = "Private Vault",
                subtitle = vaultSubtitle,
                containerColor = VaultViolet,
                titleColor = Color.White,
                subtitleColor = Color.White.copy(alpha = 0.82f),
                onClick = onOpenVault,
                testTag = "me_private_vault_row",
                modifier = Modifier.weight(1f)
            )
            QuickAccessTile(
                icon = {
                    NexaSettingsGearIcon(
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                },
                title = "Settings",
                subtitle = "Preferences",
                containerColor = palette.cardBg,
                titleColor = palette.inkPrimary,
                subtitleColor = palette.inkSecondary,
                onClick = onOpenSettings,
                testTag = "me_settings_row",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun StorageStatRow(
    color: Color,
    label: String,
    hint: String,
    bucket: StorageBucket,
    labelColor: Color,
    mutedColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val sizeText = if (bucket.bytes <= 0L) "0 MB" else formatFileSize(bucket.bytes)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            fontFamily = InterFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.5.sp,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = hint,
            fontFamily = InterFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 11.sp,
            color = mutedColor,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${bucket.count}  ·  $sizeText",
            fontFamily = InterFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = valueColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun QuickAccessTile(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    containerColor: Color,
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
            Spacer(modifier = Modifier.height(2.dp))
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

private fun formatAudioHoursMinutes(durationMs: Long): String {
    val totalMinutes = (durationMs.coerceAtLeast(0L) / 60_000L).toInt()
    if (totalMinutes <= 0) return if (durationMs > 0L) "<1m" else "0m"
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}
