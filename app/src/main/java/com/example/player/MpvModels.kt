package com.example.player

enum class DecoderMode(val label: String, val mpvValue: String, val description: String) {
    AUTO("Auto", "auto", "Automatic best decoder"),
    HW("HW", "mediacodec", "Hardware decoding (lowest battery)"),
    HW_PLUS("HW+", "mediacodec-copy", "Hardware copy (filters & stability)"),
    SW("SW", "no", "Software FFmpeg (all codecs/10-bit)")
}

enum class AspectMode(val label: String) {
    FIT("Fit"),
    FILL("Stretch"),
    CROP("Crop"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
    ORIGINAL("100%")
}

enum class LoopMode(val label: String) {
    OFF("Off"),
    ONE("Loop One"),
    ALL("Loop All")
}

enum class ResumeMode(val label: String) {
    ALWAYS("Always Resume"),
    ASK("Ask Every Time"),
    NEVER("Start Over")
}

enum class SortOrder(val label: String) {
    NAME_ASC("Name (A to Z)"),
    NAME_DESC("Name (Z to A)"),
    DATE_DESC("Date (New to Old)"),
    DATE_ASC("Date (Old to New)"),
    DURATION_DESC("Duration (Longest First)"),
    SIZE_DESC("Size (Largest First)")
}

enum class FolderViewSize(val label: String) {
    COMPACT("Compact"),
    LARGE("Large"),
    LIST("List")
}

enum class HomeQuickFilter(val label: String) {
    RECENTLY_PLAYED("Recently Played"),
    PRIVATE_VAULT("Private Vault"),
    RECENTLY_ADDED("Recently Added"),
    FAVORITES("Favorites"),
    PLAYLISTS("Playlists"),
    UNPLAYED("Unplayed Videos")
}

enum class VideoOrientationMode(val label: String) {
    VIDEO_AUTO("Auto (Video)"),
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait"),
    SENSOR("Device Sensor")
}

enum class SubtitleFont(val label: String) {
    ROBOTO("Roboto"),
    OUTFIT("Outfit"),
    PLUS_JAKARTA("Plus Jakarta"),
    SYSTEM("System")
}

enum class SleepTimerAction(val label: String) {
    PAUSE("Pause & Keep Open"),
    PAUSE_AND_CLOSE("Pause & Close Player")
}

data class TrackItem(
    val id: Int,
    val type: String, // "video", "audio", "sub"
    val title: String,
    val lang: String,
    val codec: String,
    val isSelected: Boolean,
    val isExternal: Boolean
)

data class MediaStats(
    val videoCodec: String = "—",
    val width: Int = 0,
    val height: Int = 0,
    val fps: Double = 0.0,
    val audioCodec: String = "—",
    val audioChannels: String = "—",
    val hwdecCurrent: String = "—",
    val cacheSeconds: Double = 0.0,
    val videoBitrateKbps: Long = 0L
)

data class PlaybackUiState(
    val isInitialized: Boolean = false,
    val isFileLoaded: Boolean = false,
    val isPaused: Boolean = false,
    val isMuted: Boolean = false,
    val isBuffering: Boolean = false,
    val isCompleted: Boolean = false,
    val durationSec: Double = 0.0,
    val speed: Float = 1.0f,
    val mpvVolume: Int = 100,
    val decoderMode: DecoderMode = DecoderMode.HW,
    val aspectMode: AspectMode = AspectMode.FIT,
    val loopMode: LoopMode = LoopMode.OFF,
    val audioDelaySec: Double = 0.0,
    val subDelaySec: Double = 0.0,
    val subSpeedPercent: Int = 100,
    val subFontSize: Int = 20,
    val subPosition: Int = 95,
    val audioPitchCorrection: Boolean = true,
    val abRepeatA: Double? = null,
    val abRepeatB: Double? = null,
    val tracks: List<TrackItem> = emptyList(),
    val stats: MediaStats = MediaStats(),
    val errorMessage: String? = null
)
