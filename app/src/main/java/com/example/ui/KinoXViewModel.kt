package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.FolderEntity
import com.example.data.local.KinoXDatabase
import com.example.data.local.PlaylistWithCount
import com.example.data.local.VaultVideoEntity
import com.example.data.local.VideoEntity
import com.example.data.preferences.PlayerPreferencesRepository
import com.example.data.preferences.PlayerSettings
import com.example.data.repository.MediaRepository
import com.example.data.vault.PrivateVaultManager
import com.example.data.vault.VaultAuthResult
import com.example.player.AspectMode
import com.example.player.DecoderMode
import com.example.player.FolderViewSize
import com.example.player.HomeQuickFilter
import com.example.player.ResumeMode
import com.example.player.SortOrder
import com.example.player.VideoOrientationMode
import com.example.ui.theme.AccentPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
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
    val preferences = PlayerPreferencesRepository(application)
    private val vaultManager = PrivateVaultManager(application, preferences)
    private val repository = MediaRepository(application, database.kinoXDao(), preferences, vaultManager)

    val settings: StateFlow<PlayerSettings> = preferences.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PlayerSettings()
    )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFolder = MutableStateFlow<FolderEntity?>(null)
    val selectedFolder: StateFlow<FolderEntity?> = _selectedFolder.asStateFlow()

    private val _activeQuickFilter = MutableStateFlow<HomeQuickFilter?>(null)
    val activeQuickFilter: StateFlow<HomeQuickFilter?> = _activeQuickFilter.asStateFlow()

    private val _selectedPlaylist = MutableStateFlow<PlaylistWithCount?>(null)
    val selectedPlaylist: StateFlow<PlaylistWithCount?> = _selectedPlaylist.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _hasMediaPermission = MutableStateFlow(false)
    val hasMediaPermission: StateFlow<Boolean> = _hasMediaPermission.asStateFlow()

    private var hasCompletedInitialScan = false
    private var pendingVaultVideo: VideoEntity? = null

    private val _playbackQueue = MutableStateFlow<ActivePlaybackQueue?>(null)
    val playbackQueue: StateFlow<ActivePlaybackQueue?> = _playbackQueue.asStateFlow()

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    private val _isVaultLocked = MutableStateFlow(true)
    val isVaultLocked: StateFlow<Boolean> = _isVaultLocked.asStateFlow()

    private val _isVaultBusy = MutableStateFlow(false)
    val isVaultBusy: StateFlow<Boolean> = _isVaultBusy.asStateFlow()

    private val _vaultError = MutableStateFlow<String?>(null)
    val vaultError: StateFlow<String?> = _vaultError.asStateFlow()

    val folders: StateFlow<List<FolderEntity>> = combine(
        repository.foldersFlow,
        _searchQuery
    ) { list, query ->
        if (query.isBlank()) list
        else list.filter { it.name.contains(query, ignoreCase = true) }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allVideos: StateFlow<List<VideoEntity>> = combine(
        repository.videosFlow,
        _searchQuery,
        settings
    ) { list, query, prefs ->
        val filtered = if (query.isBlank()) list
        else list.filter { it.title.contains(query, ignoreCase = true) }
        sortVideos(filtered, prefs.sortOrder)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayedVideos: StateFlow<List<VideoEntity>> = combine(
        repository.videosFlow,
        _searchQuery
    ) { list, query ->
        list.filter { it.lastPlayedAt > 0L }
            .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }
            .sortedByDescending { it.lastPlayedAt }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyAddedVideos: StateFlow<List<VideoEntity>> = combine(
        repository.videosFlow,
        _searchQuery
    ) { list, query ->
        list.filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }
            .sortedByDescending { it.addedAt }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteVideos: StateFlow<List<VideoEntity>> = combine(
        repository.videosFlow,
        _searchQuery
    ) { list, query ->
        list.filter { it.isFavorite }
            .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }
            .sortedBy { it.title.lowercase() }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unplayedVideos: StateFlow<List<VideoEntity>> = combine(
        repository.videosFlow,
        _searchQuery
    ) { list, query ->
        list.filter { it.lastPlayedAt == 0L && it.lastPositionMs < 2_000L }
            .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }
            .sortedByDescending { it.addedAt }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistWithCount>> = repository.playlistsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedPlaylistVideos: StateFlow<List<VideoEntity>> = _selectedPlaylist
        .flatMapLatest { playlist ->
            if (playlist == null) flowOf(emptyList())
            else repository.observeVideosForPlaylist(playlist.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultVideos: StateFlow<List<VaultVideoEntity>> = repository.vaultVideosFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultCount: StateFlow<Int> = repository.vaultCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        viewModelScope.launch {
            vaultManager.wipeTempPlaybackCache()
            runCatching { repository.ensureDemoVideosSeeded() }
        }
    }

    override fun onCleared() {
        super.onCleared()
        vaultManager.wipeTempPlaybackCache()
    }

    fun setMediaPermissionGranted(granted: Boolean, forceScan: Boolean = false) {
        val wasGranted = _hasMediaPermission.value
        _hasMediaPermission.value = granted
        if (granted && (forceScan || !wasGranted || !hasCompletedInitialScan)) {
            hasCompletedInitialScan = true
            scanDeviceFolders()
        }
    }

    fun scanDeviceFolders() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            runCatching {
                repository.ensureDemoVideosSeeded(force = false)
                repository.scanDeviceMediaStore()
            }
            _isScanning.value = false
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectQuickFilter(filter: HomeQuickFilter?) {
        _selectedFolder.value = null
        _selectedPlaylist.value = null
        _activeQuickFilter.value = if (_activeQuickFilter.value == filter) null else filter
    }

    fun openFolder(folder: FolderEntity?) {
        _selectedFolder.value = folder
        if (folder != null) {
            _activeQuickFilter.value = null
            _selectedPlaylist.value = null
        }
    }

    fun openPlaylist(playlist: PlaylistWithCount?) {
        _selectedPlaylist.value = playlist
    }

    fun setPipMode(inPip: Boolean) {
        _isInPipMode.value = inPip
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

    fun toggleFavorite(video: VideoEntity) {
        viewModelScope.launch { repository.toggleFavorite(video.uri, !video.isFavorite) }
    }

    fun createPlaylist(name: String, initialVideoUri: String? = null) {
        viewModelScope.launch {
            val id = repository.createPlaylist(name)
            if (initialVideoUri != null) repository.addVideoToPlaylist(id, initialVideoUri)
        }
    }

    fun deletePlaylist(playlist: PlaylistWithCount) {
        viewModelScope.launch {
            repository.deletePlaylist(playlist.id)
            if (_selectedPlaylist.value?.id == playlist.id) _selectedPlaylist.value = null
        }
    }

    fun addVideoToPlaylist(playlistId: Long, videoUri: String) {
        viewModelScope.launch { repository.addVideoToPlaylist(playlistId, videoUri) }
    }

    fun removeVideoFromPlaylist(playlistId: Long, videoUri: String) {
        viewModelScope.launch { repository.removeVideoFromPlaylist(playlistId, videoUri) }
    }

    // Private Vault
    fun queuePendingVaultVideo(video: VideoEntity) {
        pendingVaultVideo = video
    }

    private suspend fun processPendingVaultVideoIfAny() {
        val pending = pendingVaultVideo ?: return
        pendingVaultVideo = null
        val ok = repository.moveVideoToVault(pending)
        if (!ok) {
            _vaultError.value = "Unable to encrypt this video into the vault."
        } else if (pending.uri.startsWith("content://")) {
            _vaultError.value = "Encrypted copy saved in Vault; original remains in Gallery."
        }
    }

    fun setupVaultPin(pin: String) {
        viewModelScope.launch {
            _isVaultBusy.value = true
            val ok = vaultManager.setupPinAndUnlock(pin)
            _isVaultLocked.value = !ok
            _vaultError.value = if (ok) null else "Unable to initialize vault encryption."
            if (ok) processPendingVaultVideoIfAny()
            _isVaultBusy.value = false
        }
    }

    fun unlockVault(pin: String) {
        viewModelScope.launch {
            _isVaultBusy.value = true
            when (val result = vaultManager.verifyPinAndUnlock(pin)) {
                is VaultAuthResult.Success -> {
                    _isVaultLocked.value = false
                    _vaultError.value = null
                    processPendingVaultVideoIfAny()
                }
                is VaultAuthResult.LockedOut -> {
                    _isVaultLocked.value = true
                    _vaultError.value = "Too many attempts. Try again in ${result.remainingSeconds}s."
                }
                is VaultAuthResult.InvalidPin -> {
                    _isVaultLocked.value = true
                    _vaultError.value = "Incorrect PIN (${result.attemptsRemaining} attempts left)."
                }
                is VaultAuthResult.KeystoreError -> {
                    _isVaultLocked.value = true
                    _vaultError.value = "Vault key could not be decrypted. Existing data is preserved."
                }
            }
            _isVaultBusy.value = false
        }
    }

    fun changeVaultPin(currentPin: String, newPin: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isVaultBusy.value = true
            val ok = when (val result = vaultManager.changePin(currentPin, newPin)) {
                is VaultAuthResult.Success -> {
                    _vaultError.value = null
                    true
                }
                is VaultAuthResult.LockedOut -> {
                    _vaultError.value = "Too many attempts. Try again in ${result.remainingSeconds}s."
                    false
                }
                is VaultAuthResult.InvalidPin -> {
                    _vaultError.value = "Current PIN did not match (${result.attemptsRemaining} attempts left)."
                    false
                }
                is VaultAuthResult.KeystoreError -> {
                    _vaultError.value = "Vault key could not be decrypted. Existing data is preserved."
                    false
                }
            }
            _isVaultBusy.value = false
            onResult(ok)
        }
    }

    fun lockVault() {
        pendingVaultVideo = null
        vaultManager.lockVault()
        _isVaultLocked.value = true
        _vaultError.value = null
    }

    fun clearVaultError() {
        _vaultError.value = null
    }

    suspend fun loadVaultThumbnail(item: VaultVideoEntity): Bitmap? =
        vaultManager.getDecryptedThumbnail(item)

    fun moveVideoToVault(video: VideoEntity) {
        viewModelScope.launch {
            _isVaultBusy.value = true
            val ok = repository.moveVideoToVault(video)
            _vaultError.value = when {
                !ok -> "Unable to encrypt this video into the vault."
                video.uri.startsWith("content://") -> "Encrypted copy saved in Vault; original remains in Gallery."
                else -> null
            }
            _isVaultBusy.value = false
        }
    }

    fun importPickedVideosToVault(uris: List<Uri>) {
        viewModelScope.launch {
            _isVaultBusy.value = true
            val count = repository.importUrisToVault(uris)
            _vaultError.value = when {
                count == 0 -> "No videos could be encrypted into the vault."
                count < uris.size -> "Imported $count of ${uris.size} videos; originals remain in Gallery."
                uris.any { it.scheme == "content" } -> "Encrypted copy saved in Vault; originals remain in Gallery."
                else -> null
            }
            _isVaultBusy.value = false
        }
    }

    fun playVaultVideo(item: VaultVideoEntity) {
        viewModelScope.launch {
            _isVaultBusy.value = true
            val tempFile = vaultManager.decryptToTempPlaybackFile(item)
            _isVaultBusy.value = false
            if (tempFile != null) {
                val playable = VideoEntity(
                    uri = Uri.fromFile(tempFile).toString(),
                    folderUri = null,
                    title = item.title,
                    mimeType = "video/mp4",
                    durationMs = item.durationMs,
                    sizeBytes = item.sizeBytes,
                    width = item.width,
                    height = item.height
                )
                startPlayback(playable, listOf(playable))
            } else {
                _vaultError.value = "Failed to decrypt video."
            }
        }
    }

    fun restoreVaultVideo(item: VaultVideoEntity) {
        viewModelScope.launch {
            _isVaultBusy.value = true
            val ok = repository.restoreVaultVideo(item)
            if (!ok) {
                _vaultError.value = "Failed to restore video from vault."
            }
            _isVaultBusy.value = false
        }
    }

    fun deleteVaultVideo(item: VaultVideoEntity) {
        viewModelScope.launch {
            _isVaultBusy.value = true
            repository.deleteVaultVideo(item)
            _isVaultBusy.value = false
        }
    }

    fun openExternalUri(uri: Uri, titleOverride: String? = null) {
        viewModelScope.launch {
            val video = repository.ensureExternalUriTracked(uri, titleOverride)
            startPlayback(video, listOf(video))
        }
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
        vaultManager.wipeTempPlaybackCache()
    }

    fun saveVideoProgress(uri: String, positionMs: Long, durationMs: Long) {
        if (uri.contains("/vault_play/")) return
        viewModelScope.launch { repository.saveProgress(uri, positionMs, durationMs) }
    }

    fun deleteVideoEntry(video: VideoEntity) {
        viewModelScope.launch { repository.removeVideo(video.uri) }
    }

    // Default LIST -> COMPACT -> LARGE -> LIST
    fun cycleFolderViewSize() = viewModelScope.launch {
        val next = when (settings.value.folderViewSize) {
            FolderViewSize.LIST -> FolderViewSize.COMPACT
            FolderViewSize.COMPACT -> FolderViewSize.LARGE
            FolderViewSize.LARGE -> FolderViewSize.LIST
        }
        preferences.setFolderViewSize(next)
    }

    fun setFolderViewSize(size: FolderViewSize) = viewModelScope.launch {
        preferences.setFolderViewSize(size)
    }

    // Settings updates
    fun updateAccent(preset: AccentPreset) = viewModelScope.launch { preferences.setAccentPreset(preset) }
    fun updateDecoder(mode: DecoderMode) = viewModelScope.launch { preferences.setDefaultDecoder(mode) }
    fun updateAspectMode(mode: AspectMode) = viewModelScope.launch { preferences.setDefaultAspectMode(mode) }
    fun updateOrientationMode(mode: VideoOrientationMode) = viewModelScope.launch { preferences.setOrientationMode(mode) }
    fun updateDefaultSpeed(speed: Float) = viewModelScope.launch { preferences.setDefaultSpeed(speed) }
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
    fun updateAutoPlayNext(enabled: Boolean) = viewModelScope.launch { preferences.setAutoPlayNext(enabled) }
    fun updateSubtitleSize(size: Int) = viewModelScope.launch { preferences.setSubtitleFontSize(size) }
    fun updateSubtitlePos(pos: Int) = viewModelScope.launch { preferences.setSubtitlePosition(pos) }
    fun updateSubtitleColor(hex: String) = viewModelScope.launch { preferences.setSubtitleColorHex(hex) }
    fun updateSubtitleBold(bold: Boolean) = viewModelScope.launch { preferences.setSubtitleBold(bold) }
    fun updateKeepScreenOn(keep: Boolean) = viewModelScope.launch { preferences.setKeepScreenOn(keep) }
    fun updateRememberBrightness(remember: Boolean) = viewModelScope.launch { preferences.setRememberBrightness(remember) }
    fun saveBrightness(value: Float) = viewModelScope.launch { preferences.setSavedBrightness(value) }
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
