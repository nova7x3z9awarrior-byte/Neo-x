package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.FolderEntity
import com.example.data.local.KinoXDatabase
import com.example.data.local.StreamEntity
import com.example.data.local.VideoEntity
import com.example.data.preferences.PlayerPreferencesRepository
import com.example.data.preferences.PlayerSettings
import com.example.data.repository.MediaRepository
import com.example.player.AspectMode
import com.example.player.DecoderMode
import com.example.player.ResumeMode
import com.example.player.SortOrder
import com.example.ui.theme.AccentPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryTab(val label: String) {
    FOLDERS("Folders"),
    VIDEOS("Videos"),
    STREAMS("Streams")
}

data class ActivePlaybackQueue(
    val items: List<VideoEntity> = emptyList(),
    val currentIndex: Int = 0
) {
    val currentVideo: VideoEntity? get() = items.getOrNull(currentIndex)
    val hasNext: Boolean get() = currentIndex in 0 until (items.size - 1)
    val hasPrevious: Boolean get() = currentIndex > 0
}

class KinoXViewModel(application: Application) : AndroidViewModel(application) {

    private val database = KinoXDatabase.getInstance(application)
    private val repository = MediaRepository(application, database.kinoXDao())
    val preferences = PlayerPreferencesRepository(application)

    val settings: StateFlow<PlayerSettings> = preferences.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PlayerSettings()
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedTab = MutableStateFlow(LibraryTab.FOLDERS)
    val selectedTab: StateFlow<LibraryTab> = _selectedTab.asStateFlow()

    private val _selectedFolder = MutableStateFlow<FolderEntity?>(null)
    val selectedFolder: StateFlow<FolderEntity?> = _selectedFolder.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _playbackQueue = MutableStateFlow<ActivePlaybackQueue?>(null)
    val playbackQueue: StateFlow<ActivePlaybackQueue?> = _playbackQueue.asStateFlow()

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    val folders: StateFlow<List<FolderEntity>> = combine(
        repository.foldersFlow,
        _searchQuery
    ) { list, query ->
        if (query.isBlank()) list
        else list.filter { it.name.contains(query, ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allVideos: StateFlow<List<VideoEntity>> = combine(
        repository.videosFlow,
        _searchQuery,
        settings
    ) { list, query, prefs ->
        val filtered = if (query.isBlank()) list
        else list.filter { it.title.contains(query, ignoreCase = true) }
        sortVideos(filtered, prefs.sortOrder)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folderVideos: StateFlow<List<VideoEntity>> = combine(
        repository.videosFlow,
        _selectedFolder,
        _searchQuery,
        settings
    ) { list, folder, query, prefs ->
        if (folder == null) emptyList()
        else {
            val inFolder = list.filter { it.folderUri == folder.treeUri }
            val filtered = if (query.isBlank()) inFolder
            else inFolder.filter { it.title.contains(query, ignoreCase = true) }
            sortVideos(filtered, prefs.sortOrder)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lastPlayedVideo: StateFlow<VideoEntity?> = repository.lastPlayedVideoFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val streams: StateFlow<List<StreamEntity>> = repository.streamsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectTab(tab: LibraryTab) {
        _selectedTab.value = tab
        if (tab != LibraryTab.FOLDERS) {
            _selectedFolder.value = null
        }
    }

    fun openFolder(folder: FolderEntity?) {
        _selectedFolder.value = folder
    }

    fun setPipMode(inPip: Boolean) {
        _isInPipMode.value = inPip
    }

    fun addFolderTree(uri: Uri) {
        viewModelScope.launch {
            _isScanning.value = true
            runCatching { repository.addFolderTree(uri) }
            _isScanning.value = false
        }
    }

    fun rescanFolder(folder: FolderEntity) {
        viewModelScope.launch {
            _isScanning.value = true
            runCatching { repository.rescanFolder(folder) }
            _isScanning.value = false
        }
    }

    fun removeFolder(folder: FolderEntity) {
        viewModelScope.launch {
            repository.removeFolder(folder.treeUri)
            if (_selectedFolder.value?.treeUri == folder.treeUri) {
                _selectedFolder.value = null
            }
        }
    }

    fun addPickedVideos(uris: List<Uri>, playImmediately: Boolean = false) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isScanning.value = true
            val added = runCatching { repository.addPickedVideos(uris) }.getOrDefault(emptyList())
            _isScanning.value = false
            if (playImmediately && added.isNotEmpty()) {
                startPlayback(added.first(), added)
            }
        }
    }

    fun openExternalUri(uri: Uri, titleOverride: String? = null) {
        viewModelScope.launch {
            val video = repository.ensureExternalUriTracked(uri, titleOverride)
            startPlayback(video, listOf(video))
        }
    }

    fun openStreamUrl(title: String, url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            val saved = repository.addOrUpdateStream(title, url)
            val streamVideo = VideoEntity(
                uri = saved.url,
                folderUri = null,
                title = saved.title,
                mimeType = "video/*",
                lastPositionMs = saved.lastPositionMs
            )
            startPlayback(streamVideo, listOf(streamVideo))
        }
    }

    fun deleteStream(stream: StreamEntity) {
        viewModelScope.launch { repository.removeStream(stream.id) }
    }

    fun startPlayback(video: VideoEntity, queueList: List<VideoEntity>) {
        val list = if (queueList.isEmpty()) listOf(video) else queueList
        val idx = list.indexOfFirst { it.uri == video.uri }.coerceAtLeast(0)
        _playbackQueue.value = ActivePlaybackQueue(items = list, currentIndex = idx)
    }

    fun playNextInQueue(): VideoEntity? {
        val q = _playbackQueue.value ?: return null
        if (!q.hasNext) return null
        val nextIdx = q.currentIndex + 1
        _playbackQueue.value = q.copy(currentIndex = nextIdx)
        return q.items[nextIdx]
    }

    fun playPreviousInQueue(): VideoEntity? {
        val q = _playbackQueue.value ?: return null
        if (!q.hasPrevious) return null
        val prevIdx = q.currentIndex - 1
        _playbackQueue.value = q.copy(currentIndex = prevIdx)
        return q.items[prevIdx]
    }

    fun closePlayer() {
        _playbackQueue.value = null
    }

    fun saveVideoProgress(uri: String, positionMs: Long, durationMs: Long) {
        viewModelScope.launch {
            repository.saveProgress(uri, positionMs, durationMs)
        }
    }

    fun toggleFavorite(video: VideoEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(video.uri, !video.isFavorite)
        }
    }

    fun deleteVideoEntry(video: VideoEntity) {
        viewModelScope.launch {
            repository.removeVideo(video.uri)
        }
    }

    // Settings updates
    fun updateAccent(preset: AccentPreset) = viewModelScope.launch { preferences.setAccentPreset(preset) }
    fun updateDecoder(mode: DecoderMode) = viewModelScope.launch { preferences.setDefaultDecoder(mode) }
    fun updateAspectMode(mode: AspectMode) = viewModelScope.launch { preferences.setDefaultAspectMode(mode) }
    fun updateDoubleTapSeek(sec: Int) = viewModelScope.launch { preferences.setDoubleTapSeekSeconds(sec) }
    fun updateGestureBrightness(enabled: Boolean) = viewModelScope.launch { preferences.setGestureBrightness(enabled) }
    fun updateGestureVolume(enabled: Boolean) = viewModelScope.launch { preferences.setGestureVolume(enabled) }
    fun updateGestureSeek(enabled: Boolean) = viewModelScope.launch { preferences.setGestureSeek(enabled) }
    fun updateGestureDoubleTap(enabled: Boolean) = viewModelScope.launch { preferences.setGestureDoubleTap(enabled) }
    fun updateGestureLongPress2x(enabled: Boolean) = viewModelScope.launch { preferences.setGestureLongPress2x(enabled) }
    fun updateGesturePinchZoom(enabled: Boolean) = viewModelScope.launch { preferences.setGesturePinchZoom(enabled) }
    fun updateAutoHideMs(ms: Long) = viewModelScope.launch { preferences.setAutoHideControlsMs(ms) }
    fun updateResumeMode(mode: ResumeMode) = viewModelScope.launch { preferences.setResumeMode(mode) }
    fun updateVolumeBoost(enabled: Boolean) = viewModelScope.launch { preferences.setVolumeBoost(enabled) }
    fun updateBackgroundPlay(enabled: Boolean) = viewModelScope.launch { preferences.setBackgroundPlay(enabled) }
    fun updateAutoPlayNext(enabled: Boolean) = viewModelScope.launch { preferences.setAutoPlayNext(enabled) }
    fun updateSubtitleSize(size: Int) = viewModelScope.launch { preferences.setSubtitleFontSize(size) }
    fun updateSubtitlePos(pos: Int) = viewModelScope.launch { preferences.setSubtitlePosition(pos) }
    fun updateSubtitleColor(hex: String) = viewModelScope.launch { preferences.setSubtitleColorHex(hex) }
    fun updateSubtitleBold(bold: Boolean) = viewModelScope.launch { preferences.setSubtitleBold(bold) }
    fun updateKeepScreenOn(keep: Boolean) = viewModelScope.launch { preferences.setKeepScreenOn(keep) }
    fun updateRememberBrightness(remember: Boolean) = viewModelScope.launch { preferences.setRememberBrightness(remember) }
    fun saveBrightness(value: Float) = viewModelScope.launch { preferences.setSavedBrightness(value) }
    fun toggleFoldersGridView() = viewModelScope.launch { preferences.setFoldersGridView(!settings.value.foldersGridView) }
    fun updateSortOrder(order: SortOrder) = viewModelScope.launch { preferences.setSortOrder(order) }
    fun updatePitchCorrection(enabled: Boolean) = viewModelScope.launch { preferences.setAudioPitchCorrection(enabled) }

    private fun sortVideos(list: List<VideoEntity>, order: SortOrder): List<VideoEntity> {
        return when (order) {
            SortOrder.NAME_ASC -> list.sortedBy { it.title.lowercase() }
            SortOrder.DATE_DESC -> list.sortedByDescending { maxOf(it.lastPlayedAt, it.addedAt) }
            SortOrder.DURATION_DESC -> list.sortedByDescending { it.durationMs }
            SortOrder.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
        }
    }
}
