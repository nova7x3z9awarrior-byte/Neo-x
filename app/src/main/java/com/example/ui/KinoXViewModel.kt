package com.example.ui

import android.app.Application
import android.content.IntentSender
import android.database.ContentObserver
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BookmarkEntity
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
import com.example.player.SleepTimerAction
import com.example.player.SortOrder
import com.example.player.SubtitleFont
import com.example.player.VideoOrientationMode
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.ThemeMode
import coil.ImageLoader
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class ActivePlaybackQueue(
    val items: List<VideoEntity> = emptyList(),
    val currentIndex: Int = 0,
    val startAudioOnly: Boolean = false,
    val isBackgroundMinimized: Boolean = false,
    val playbackSessionId: Long = 0L
) {
    val currentVideo: VideoEntity? get() = items.getOrNull(currentIndex)
    val hasNext: Boolean get() = currentIndex in 0 until (items.size - 1)
    val hasPrevious: Boolean get() = currentIndex > 0
}

sealed class PendingDeletePrompt {
    abstract val intentSender: IntentSender

    data class VaultMove(
        override val intentSender: IntentSender,
        val vaultItems: List<VaultVideoEntity>,
        val originalVideos: List<VideoEntity>
    ) : PendingDeletePrompt()

    data class PermanentDelete(
        override val intentSender: IntentSender,
        val videoUris: List<String>,
        val folderTreeUris: List<String>,
        val deletedSoFarCount: Int = 0
    ) : PendingDeletePrompt()

    data class RenameVideo(
        override val intentSender: IntentSender,
        val video: VideoEntity,
        val requestedBaseName: String,
        val targetFileName: String
    ) : PendingDeletePrompt()
}

class KinoXViewModel(application: Application) : AndroidViewModel(application) {

    private val database = KinoXDatabase.getInstance(application)
    val preferences = PlayerPreferencesRepository(application)
    private val vaultManager = PrivateVaultManager(application, preferences)
    private val repository = MediaRepository(application, database.kinoXDao(), preferences, vaultManager)

    private val _isSettingsLoaded = MutableStateFlow(false)
    val isSettingsLoaded: StateFlow<Boolean> = _isSettingsLoaded.asStateFlow()

    val settings: StateFlow<PlayerSettings> = preferences.settingsFlow
        .onEach { _isSettingsLoaded.value = true }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = PlayerSettings()
        )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _vaultSearchQuery = MutableStateFlow("")
    val vaultSearchQuery: StateFlow<String> = _vaultSearchQuery.asStateFlow()

    private val _selectedFolder = MutableStateFlow<FolderEntity?>(null)
    val selectedFolder: StateFlow<FolderEntity?> = _selectedFolder.asStateFlow()

    private val _activeQuickFilter = MutableStateFlow<HomeQuickFilter?>(null)
    val activeQuickFilter: StateFlow<HomeQuickFilter?> = _activeQuickFilter.asStateFlow()

    private val _selectedPlaylist = MutableStateFlow<PlaylistWithCount?>(null)
    val selectedPlaylist: StateFlow<PlaylistWithCount?> = _selectedPlaylist.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _isInitialScanPending = MutableStateFlow(true)
    val isInitialScanPending: StateFlow<Boolean> = _isInitialScanPending.asStateFlow()

    private val _hasMediaPermission = MutableStateFlow(false)
    val hasMediaPermission: StateFlow<Boolean> = _hasMediaPermission.asStateFlow()

    private val _hasPartialMediaAccess = MutableStateFlow(false)
    val hasPartialMediaAccess: StateFlow<Boolean> = _hasPartialMediaAccess.asStateFlow()

    private var hasCompletedInitialScan = false
    private var pendingVaultVideos: List<VideoEntity> = emptyList()
    private var mediaObserverRegistered = false
    private var silentScanJob: Job? = null
    private var isSilentScanning = false
    private var lastSilentScanMs = 0L

    private val mediaContentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            scheduleDebouncedSilentScan()
        }
    }

    private val _pendingDeletePrompt = MutableStateFlow<PendingDeletePrompt?>(null)
    val pendingDeletePrompt: StateFlow<PendingDeletePrompt?> = _pendingDeletePrompt.asStateFlow()

    private val _uiMessage = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiMessage: kotlinx.coroutines.flow.SharedFlow<String> = _uiMessage

    private val _playbackQueue = MutableStateFlow<ActivePlaybackQueue?>(null)
    val playbackQueue: StateFlow<ActivePlaybackQueue?> = _playbackQueue.asStateFlow()

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    private val _isVaultLocked = MutableStateFlow(true)
    val isVaultLocked: StateFlow<Boolean> = _isVaultLocked.asStateFlow()

    private val _isDecoyVault = MutableStateFlow(false)
    val isDecoyVault: StateFlow<Boolean> = _isDecoyVault.asStateFlow()

    private val _isVaultBusy = MutableStateFlow(false)
    val isVaultBusy: StateFlow<Boolean> = _isVaultBusy.asStateFlow()

    private val _vaultError = MutableStateFlow<String?>(null)
    val vaultError: StateFlow<String?> = _vaultError.asStateFlow()

    private val _vaultLockoutRemainingMs = MutableStateFlow(0L)
    val vaultLockoutRemainingMs: StateFlow<Long> = _vaultLockoutRemainingMs.asStateFlow()

    private val _appLockLockoutRemainingMs = MutableStateFlow(0L)
    val appLockLockoutRemainingMs: StateFlow<Long> = _appLockLockoutRemainingMs.asStateFlow()

    private val _isPlayerActivelyPlaying = MutableStateFlow(false)
    val isPlayerActivelyPlaying: StateFlow<Boolean> = _isPlayerActivelyPlaying.asStateFlow()

    private val _isPlayerAudioOnly = MutableStateFlow(false)
    val isPlayerAudioOnly: StateFlow<Boolean> = _isPlayerAudioOnly.asStateFlow()

    private val _activeVideoDimensions = MutableStateFlow(16 to 9)
    val activeVideoDimensions: StateFlow<Pair<Int, Int>> = _activeVideoDimensions.asStateFlow()

    private val _activePlayerError = MutableStateFlow<String?>(null)
    val activePlayerError: StateFlow<String?> = _activePlayerError.asStateFlow()

    private var nextPlaybackSessionId = 0L

    @Volatile
    var sessionGeneration: Int = 0
        private set

    private val savedScrollPositions = mutableMapOf<String, Pair<Int, Int>>()

    fun getSavedScrollPosition(key: String): Pair<Int, Int> =
        savedScrollPositions[key] ?: (0 to 0)

    fun saveScrollPosition(key: String, index: Int, offset: Int) {
        savedScrollPositions[key] = index to offset
    }

    private data class VideoDisplayPrefs(
        val renamedTitles: Map<String, String>,
        val hiddenFolderUris: Set<String>,
        val hiddenVideoUris: Set<String>,
        val showFileExtensions: Boolean
    )

    private data class FolderListPrefs(
        val renamedTitles: Map<String, String>,
        val hiddenFolderUris: Set<String>,
        val hiddenVideoUris: Set<String>,
        val sortOrder: SortOrder
    )

    private val videoDisplayPrefsFlow = settings
        .map {
            VideoDisplayPrefs(
                renamedTitles = it.renamedTitles,
                hiddenFolderUris = it.hiddenFolderUris,
                hiddenVideoUris = it.hiddenVideoUris,
                showFileExtensions = it.showFileExtensions
            )
        }
        .distinctUntilChanged()

    private val folderListPrefsFlow = settings
        .map {
            FolderListPrefs(
                renamedTitles = it.renamedTitles,
                hiddenFolderUris = it.hiddenFolderUris,
                hiddenVideoUris = it.hiddenVideoUris,
                sortOrder = it.sortOrder
            )
        }
        .distinctUntilChanged()

    private val sortOrderFlow = settings
        .map { it.sortOrder }
        .distinctUntilChanged()

    private val renamedTitlesFlow = settings
        .map { it.renamedTitles }
        .distinctUntilChanged()

    private val vaultSortOrderFlow = settings
        .map { it.vaultSortOrder }
        .distinctUntilChanged()

    // Unfiltered videos with applied user rename overrides, hidden-item filtering & extension display
    val rawVideos: StateFlow<List<VideoEntity>> = combine(
        repository.videosFlow,
        videoDisplayPrefsFlow
    ) { list, prefs ->
        val renamed = prefs.renamedTitles
        val hiddenFolders = prefs.hiddenFolderUris
        val hiddenVideos = prefs.hiddenVideoUris
        list.filter {
            (it.folderUri == null || it.folderUri !in hiddenFolders) && it.uri !in hiddenVideos
        }.map { v ->
            val override = renamed[v.uri]
            val baseTitle = if (!override.isNullOrBlank()) override else v.title
            val displayTitle = applyExtensionDisplay(
                title = baseTitle,
                video = v,
                hasCustomRename = !override.isNullOrBlank(),
                showExtension = prefs.showFileExtensions
            )
            if (displayTitle != v.title) v.copy(title = displayTitle) else v
        }
    }.distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folderSizesBytes: StateFlow<Map<String, Long>> = rawVideos
        .map { videos ->
            videos.groupBy { it.folderUri.orEmpty() }
                .mapValues { (_, items) -> items.sumOf { it.sizeBytes } }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val newVideoCountsByFolder: StateFlow<Map<String, Int>> = rawVideos
        .map { videos ->
            val cutoffMs = System.currentTimeMillis() - (7L * 24L * 60L * 60L * 1000L)
            videos.groupBy { it.folderUri.orEmpty() }
                .mapValues { (_, items) ->
                    items.count { it.lastPlayedAt == 0L && it.lastPositionMs == 0L && it.addedAt >= cutoffMs }
                }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val folders: StateFlow<List<FolderEntity>> = combine(
        repository.foldersFlow,
        rawVideos,
        _searchQuery,
        folderListPrefsFlow
    ) { list, videos, query, prefs ->
        val hiddenFolders = prefs.hiddenFolderUris
        val renamed = prefs.renamedTitles
        val grouped = videos.groupBy { it.folderUri.orEmpty() }
        val sizeByFolder = grouped.mapValues { (_, items) -> items.sumOf { it.sizeBytes } }
        val latestDateByFolder = grouped.mapValues { (_, items) -> items.maxOfOrNull { it.addedAt } ?: 0L }
        val visible = list
            .filter { it.treeUri !in hiddenFolders }
            .map { f ->
                val override = renamed[f.treeUri]
                val visibleItems = grouped[f.treeUri]
                val updatedCount = visibleItems?.size ?: 0
                f.copy(
                    name = if (!override.isNullOrBlank()) override else f.name,
                    videoCount = if (prefs.hiddenVideoUris.isNotEmpty() || visibleItems != null) updatedCount else f.videoCount
                )
            }
        val filtered = if (query.isBlank()) visible
        else visible.filter { it.name.contains(query, ignoreCase = true) }
        sortFolders(filtered, prefs.sortOrder, sizeByFolder, latestDateByFolder)
    }.distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allVideos: StateFlow<List<VideoEntity>> = combine(
        rawVideos,
        repository.foldersFlow,
        _searchQuery,
        renamedTitlesFlow,
        sortOrderFlow
    ) { list, folderList, query, renamed, sortOrder ->
        val folderNames = folderList.associate { f ->
            val override = renamed[f.treeUri]
            f.treeUri to (if (!override.isNullOrBlank()) override else f.name)
        }
        val trimmedQuery = query.trim()
        val filtered = if (trimmedQuery.isEmpty()) list
        else list.filter { video ->
            video.title.contains(trimmedQuery, ignoreCase = true) ||
                (video.folderUri?.let { folderNames[it] }?.contains(trimmedQuery, ignoreCase = true) == true)
        }
        sortVideos(filtered, sortOrder)
    }.distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folderVideos: StateFlow<List<VideoEntity>> = combine(
        rawVideos,
        _selectedFolder,
        _searchQuery,
        sortOrderFlow
    ) { list, folder, query, sortOrder ->
        if (folder == null) emptyList()
        else {
            val inFolder = list.filter { it.folderUri == folder.treeUri }
            val filtered = if (query.isBlank()) inFolder
            else inFolder.filter { it.title.contains(query, ignoreCase = true) }
            sortVideos(filtered, sortOrder)
        }
    }.distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayedVideos: StateFlow<List<VideoEntity>> = combine(
        rawVideos,
        _searchQuery,
        sortOrderFlow
    ) { list, query, sortOrder ->
        val filtered = list.filter { it.lastPlayedAt > 0L }
            .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }
        sortVideos(filtered, sortOrder)
    }.distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyAddedVideos: StateFlow<List<VideoEntity>> = combine(
        rawVideos,
        _searchQuery,
        sortOrderFlow
    ) { list, query, sortOrder ->
        val filtered = list.filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }
        sortVideos(filtered, sortOrder)
    }.distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteVideos: StateFlow<List<VideoEntity>> = combine(
        rawVideos,
        _searchQuery,
        sortOrderFlow
    ) { list, query, sortOrder ->
        val filtered = list.filter { it.isFavorite }
            .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }
        sortVideos(filtered, sortOrder)
    }.distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val continueVideos: StateFlow<List<VideoEntity>> = combine(
        rawVideos,
        _searchQuery,
        sortOrderFlow
    ) { list, query, sortOrder ->
        val filtered = list.filter {
            it.lastPositionMs >= 2_000L && (it.durationMs <= 0L || it.lastPositionMs < it.durationMs * 0.96)
        }.filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }
        sortVideos(filtered, sortOrder)
    }.distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lastPlayedVideo: StateFlow<VideoEntity?> = rawVideos
        .map { list ->
            list.maxByOrNull { it.lastPlayedAt }?.takeIf { it.lastPlayedAt > 0L }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val playlists: StateFlow<List<PlaylistWithCount>> = repository.playlistsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedPlaylistVideos: StateFlow<List<VideoEntity>> = combine(
        _selectedPlaylist.flatMapLatest { playlist ->
            if (playlist == null) flowOf(emptyList())
            else repository.observeVideosForPlaylist(playlist.id)
        },
        _searchQuery,
        videoDisplayPrefsFlow,
        sortOrderFlow
    ) { list, query, prefs, sortOrder ->
        val renamed = prefs.renamedTitles
        val hiddenFolders = prefs.hiddenFolderUris
        val hiddenVideos = prefs.hiddenVideoUris
        val mapped = list
            .filter { (it.folderUri == null || it.folderUri !in hiddenFolders) && it.uri !in hiddenVideos }
            .map { v ->
                val override = renamed[v.uri]
                val baseTitle = if (!override.isNullOrBlank()) override else v.title
                val displayTitle = applyExtensionDisplay(
                    title = baseTitle,
                    video = v,
                    hasCustomRename = !override.isNullOrBlank(),
                    showExtension = prefs.showFileExtensions
                )
                if (displayTitle != v.title) v.copy(title = displayTitle) else v
            }
        val filtered = if (query.isBlank()) mapped
        else mapped.filter { it.title.contains(query, ignoreCase = true) }
        sortVideos(filtered, sortOrder)
    }.distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultVideos: StateFlow<List<VaultVideoEntity>> = combine(
        repository.vaultVideosFlow.onEach { vaultManager.syncVaultItemsIndex(it) },
        _vaultSearchQuery,
        vaultSortOrderFlow,
        _isDecoyVault,
        _isVaultLocked
    ) { list, query, vaultSortOrder, isDecoy, isLocked ->
        if (isLocked || isDecoy) {
            emptyList()
        } else {
            val filtered = if (query.isBlank()) list
            else list.filter { it.title.contains(query, ignoreCase = true) }
            sortVaultVideos(filtered, vaultSortOrder)
        }
    }.distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultCount: StateFlow<Int> = repository.vaultCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeVideoBookmarks: StateFlow<List<BookmarkEntity>> = _playbackQueue
        .flatMapLatest { q ->
            val uri = q?.currentVideo?.uri
            if (uri == null || isVaultStreamUri(uri)) flowOf(emptyList())
            else repository.observeBookmarksForVideo(uri)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            runCatching { repository.recoverIncompleteVaultOperations() }
            refreshVaultLockout()
            refreshAppLockLockout()
            runCatching { repository.clearLegacyDemoEntries() }
        }
    }

    override fun onCleared() {
        super.onCleared()
        unregisterMediaObserver()
        silentScanJob?.cancel()
        vaultManager.wipeTempPlaybackCache()
    }

    private fun registerMediaObserver() {
        if (mediaObserverRegistered) return
        runCatching {
            getApplication<Application>().contentResolver.registerContentObserver(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                true,
                mediaContentObserver
            )
            mediaObserverRegistered = true
        }
    }

    private fun unregisterMediaObserver() {
        if (!mediaObserverRegistered) return
        runCatching {
            getApplication<Application>().contentResolver.unregisterContentObserver(mediaContentObserver)
        }
        mediaObserverRegistered = false
    }

    private fun scheduleDebouncedSilentScan() {
        if (!_hasMediaPermission.value) return
        silentScanJob?.cancel()
        silentScanJob = viewModelScope.launch {
            delay(1_500L)
            silentScanIfNeeded(minIntervalMs = 2_500L)
        }
    }

    fun silentScanIfNeeded(minIntervalMs: Long = 4_000L) {
        if (!_hasMediaPermission.value || _isScanning.value || isSilentScanning) return
        val now = SystemClock.elapsedRealtime()
        if (lastSilentScanMs > 0L && (now - lastSilentScanMs) < minIntervalMs) return
        lastSilentScanMs = now
        isSilentScanning = true
        viewModelScope.launch {
            try {
                runCatching { repository.scanDeviceMediaStore() }
            } finally {
                isSilentScanning = false
            }
        }
    }

    private fun isVaultStreamUri(uri: String): Boolean =
        com.example.data.vault.VaultContentProvider.isVaultUri(uri, getApplication<Application>().packageName)

    private fun runInitialScan() {
        if (!_hasMediaPermission.value || _isScanning.value || isSilentScanning) return
        viewModelScope.launch {
            val hasCachedEntries = runCatching { repository.hasLibraryEntries() }.getOrDefault(false)
            if (hasCachedEntries) {
                _isInitialScanPending.value = false
                silentScanIfNeeded(minIntervalMs = 0L)
                return@launch
            }
            _isScanning.value = true
            _isInitialScanPending.value = false
            lastSilentScanMs = SystemClock.elapsedRealtime()
            val startedMs = SystemClock.elapsedRealtime()
            try {
                runCatching {
                    repository.scanDeviceMediaStore()
                }
                val elapsed = SystemClock.elapsedRealtime() - startedMs
                val minVisibleMs = 850L
                if (elapsed < minVisibleMs) {
                    delay(minVisibleMs - elapsed)
                }
            } finally {
                _isScanning.value = false
                _isInitialScanPending.value = false
            }
        }
    }

    fun setMediaPermissionGranted(granted: Boolean, partialOnly: Boolean = false, forceScan: Boolean = false) {
        val wasGranted = _hasMediaPermission.value
        _hasMediaPermission.value = granted
        _hasPartialMediaAccess.value = partialOnly
        if (granted) {
            registerMediaObserver()
            if (forceScan) {
                hasCompletedInitialScan = true
                lastSilentScanMs = SystemClock.elapsedRealtime()
                _isInitialScanPending.value = false
                scanDeviceFolders()
            } else if (!wasGranted || !hasCompletedInitialScan) {
                hasCompletedInitialScan = true
                runInitialScan()
            }
        } else {
            unregisterMediaObserver()
        }
    }

    fun scanDeviceFolders() {
        if (!_hasMediaPermission.value || _isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            _isInitialScanPending.value = false
            lastSilentScanMs = SystemClock.elapsedRealtime()
            try {
                runCatching {
                    repository.scanDeviceMediaStore()
                }
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setVaultSearchQuery(query: String) {
        _vaultSearchQuery.value = query
    }

    fun selectQuickFilter(filter: HomeQuickFilter?) {
        _selectedFolder.value = null
        _selectedPlaylist.value = null
        _activeQuickFilter.value = if (_activeQuickFilter.value == filter) null else filter
    }

    fun openQuickFilterFromMe(filter: HomeQuickFilter) {
        _selectedFolder.value = null
        _selectedPlaylist.value = null
        _searchQuery.value = ""
        _activeQuickFilter.value = filter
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
        deleteFoldersBatch(listOf(folder))
    }

    fun hideFolder(folder: FolderEntity) {
        viewModelScope.launch {
            runCatching { repository.hideFolder(folder.treeUri) }
            if (_selectedFolder.value?.treeUri == folder.treeUri) {
                _selectedFolder.value = null
            }
            _uiMessage.tryEmit("Folder hidden")
        }
    }

    fun hideFolders(foldersToHide: List<FolderEntity>) {
        if (foldersToHide.isEmpty()) return
        viewModelScope.launch {
            foldersToHide.forEach { folder ->
                runCatching { repository.hideFolder(folder.treeUri) }
            }
            val current = _selectedFolder.value?.treeUri
            if (current != null && foldersToHide.any { it.treeUri == current }) {
                _selectedFolder.value = null
            }
            _uiMessage.tryEmit(
                if (foldersToHide.size == 1) "Folder hidden"
                else "${foldersToHide.size} folders hidden"
            )
        }
    }

    fun unhideAllHiddenItems() {
        viewModelScope.launch {
            runCatching { preferences.clearAllHidden() }
            scanDeviceFolders()
        }
    }

    fun hideVideos(videos: List<VideoEntity>) {
        if (videos.isEmpty()) return
        val uris = videos.map { it.uri }
        viewModelScope.launch {
            runCatching { repository.hideVideos(uris) }
            _uiMessage.tryEmit(
                if (videos.size == 1) "Video hidden"
                else "${videos.size} videos hidden"
            )
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            runCatching { repository.clearWatchHistory() }
        }
    }

    fun clearThumbnailCaches(imageLoader: ImageLoader) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { imageLoader.memoryCache?.clear() }
            runCatching { imageLoader.diskCache?.clear() }
            val app = getApplication<Application>()
            runCatching { File(app.cacheDir, "video_thumbs").deleteRecursively() }
            runCatching { com.example.utils.VideoThumbCache.clear(app) }
            runCatching { File(app.cacheDir, "mpv_cache").deleteRecursively() }
        }
    }

    fun addSafFolder(uri: Uri) {
        viewModelScope.launch {
            _isScanning.value = true
            runCatching { repository.addSafFolder(uri) }
            _isScanning.value = false
        }
    }

    fun removeSafFolder(treeUri: String) {
        viewModelScope.launch {
            runCatching { repository.removeSafFolder(treeUri) }
            if (_selectedFolder.value?.treeUri == treeUri) {
                _selectedFolder.value = null
            }
        }
    }

    fun rescanSafFolder(treeUri: String) {
        viewModelScope.launch {
            _isScanning.value = true
            runCatching {
                val folder = folders.value.firstOrNull { it.treeUri == treeUri }
                    ?: FolderEntity(
                        treeUri = treeUri,
                        name = "Custom Folder",
                        colorIndex = kotlin.math.abs(treeUri.hashCode()) % 6
                    )
                repository.rescanFolder(folder)
            }
            _isScanning.value = false
        }
    }

    fun renameFolder(folder: FolderEntity, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val res = runCatching { repository.renameFolderOnDisk(folder, clean) }
                .getOrDefault(MediaRepository.RenameFolderResult(false, folder))
            if (_selectedFolder.value?.treeUri == folder.treeUri) {
                _selectedFolder.value = res.updatedFolder
            }
            _uiMessage.tryEmit(if (res.renamedOnDisk) "Folder renamed on device" else "Display name updated")
        }
    }

    fun renameVideo(video: VideoEntity, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            when (val outcome = runCatching { repository.renameVideoOnDisk(video, clean) }
                .getOrDefault(MediaRepository.RenameVideoOutcome.Failed)) {
                is MediaRepository.RenameVideoOutcome.RenamedOnDisk -> {
                    _uiMessage.tryEmit("File renamed on device")
                }
                is MediaRepository.RenameVideoOutcome.DisplayOnlyRenamed -> {
                    _uiMessage.tryEmit("Display name updated")
                }
                is MediaRepository.RenameVideoOutcome.PendingPermission -> {
                    _pendingDeletePrompt.value = PendingDeletePrompt.RenameVideo(
                        intentSender = outcome.intentSender,
                        video = outcome.video,
                        requestedBaseName = outcome.requestedBaseName,
                        targetFileName = outcome.targetFileName
                    )
                }
                is MediaRepository.RenameVideoOutcome.Failed -> {
                    _uiMessage.tryEmit("Rename failed")
                }
            }
        }
    }

    fun confirmPendingVideoRename(prompt: PendingDeletePrompt.RenameVideo) {
        _pendingDeletePrompt.value = null
        viewModelScope.launch {
            when (runCatching {
                repository.finalizePendingVideoRename(prompt.video, prompt.requestedBaseName, prompt.targetFileName)
            }.getOrDefault(MediaRepository.RenameVideoOutcome.Failed)) {
                is MediaRepository.RenameVideoOutcome.RenamedOnDisk -> {
                    _uiMessage.tryEmit("File renamed on device")
                }
                is MediaRepository.RenameVideoOutcome.DisplayOnlyRenamed -> {
                    _uiMessage.tryEmit("Display name updated")
                }
                else -> {
                    _uiMessage.tryEmit("Rename failed")
                }
            }
        }
    }

    fun cancelPendingVideoRename() {
        _pendingDeletePrompt.value = null
        _uiMessage.tryEmit("Rename cancelled")
    }

    fun deleteVideosBatch(videos: List<VideoEntity>) {
        if (videos.isEmpty()) return
        viewModelScope.launch {
            when (val res = runCatching { repository.permanentlyDeleteVideos(videos) }
                .getOrDefault(MediaRepository.PermanentDeleteOutcome.Failed)) {
                is MediaRepository.PermanentDeleteOutcome.Deleted -> {
                    _uiMessage.tryEmit(
                        if (res.count == 1) "Video permanently deleted"
                        else "${res.count} videos permanently deleted"
                    )
                }
                is MediaRepository.PermanentDeleteOutcome.PendingPermission -> {
                    _pendingDeletePrompt.value = PendingDeletePrompt.PermanentDelete(
                        intentSender = res.intentSender,
                        videoUris = res.videoUris,
                        folderTreeUris = res.folderTreeUris,
                        deletedSoFarCount = res.deletedSoFarCount
                    )
                }
                is MediaRepository.PermanentDeleteOutcome.Failed -> {
                    _uiMessage.tryEmit("Some files could not be deleted from storage")
                }
            }
        }
    }

    fun deleteFoldersBatch(foldersToDelete: List<FolderEntity>) {
        if (foldersToDelete.isEmpty()) return
        viewModelScope.launch {
            when (val res = runCatching { repository.permanentlyDeleteFolders(foldersToDelete) }
                .getOrDefault(MediaRepository.PermanentDeleteOutcome.Failed)) {
                is MediaRepository.PermanentDeleteOutcome.Deleted -> {
                    val current = _selectedFolder.value?.treeUri
                    if (current != null && foldersToDelete.any { it.treeUri == current }) {
                        _selectedFolder.value = null
                    }
                    _uiMessage.tryEmit(
                        if (foldersToDelete.size == 1) "Folder permanently deleted"
                        else "${foldersToDelete.size} folders permanently deleted"
                    )
                }
                is MediaRepository.PermanentDeleteOutcome.PendingPermission -> {
                    _pendingDeletePrompt.value = PendingDeletePrompt.PermanentDelete(
                        intentSender = res.intentSender,
                        videoUris = res.videoUris,
                        folderTreeUris = res.folderTreeUris,
                        deletedSoFarCount = res.deletedSoFarCount
                    )
                }
                is MediaRepository.PermanentDeleteOutcome.Failed -> {
                    val current = _selectedFolder.value?.treeUri
                    if (current != null && foldersToDelete.any { it.treeUri == current }) {
                        _selectedFolder.value = null
                    }
                    _uiMessage.tryEmit("Some files could not be deleted from storage")
                }
            }
        }
    }

    fun toggleFavorite(video: VideoEntity) {
        if (isVaultStreamUri(video.uri)) {
            _uiMessage.tryEmit("Private Vault videos cannot be favorited")
            return
        }
        viewModelScope.launch { runCatching { repository.toggleFavorite(video.uri, !video.isFavorite) } }
    }

    fun createPlaylist(name: String, initialVideoUri: String? = null) {
        if (initialVideoUri != null && isVaultStreamUri(initialVideoUri)) {
            _uiMessage.tryEmit("Private Vault videos cannot be added to playlists")
            return
        }
        viewModelScope.launch {
            val id = repository.createPlaylist(name)
            if (initialVideoUri != null) repository.addVideoToPlaylist(id, initialVideoUri)
        }
    }

    fun createPlaylistWithVideos(name: String, videoUris: List<String>) {
        val allowed = videoUris.filterNot { isVaultStreamUri(it) }
        viewModelScope.launch {
            val id = repository.createPlaylist(name)
            allowed.forEach { uri -> repository.addVideoToPlaylist(id, uri) }
        }
    }

    fun deletePlaylist(playlist: PlaylistWithCount) {
        viewModelScope.launch {
            repository.deletePlaylist(playlist.id)
            if (_selectedPlaylist.value?.id == playlist.id) _selectedPlaylist.value = null
        }
    }

    fun addVideoToPlaylist(playlistId: Long, videoUri: String) {
        if (isVaultStreamUri(videoUri)) {
            _uiMessage.tryEmit("Private Vault videos cannot be added to playlists")
            return
        }
        viewModelScope.launch { repository.addVideoToPlaylist(playlistId, videoUri) }
    }

    fun addVideosToPlaylist(playlistId: Long, videoUris: List<String>) {
        val allowed = videoUris.filterNot { isVaultStreamUri(it) }
        viewModelScope.launch {
            allowed.forEach { uri -> repository.addVideoToPlaylist(playlistId, uri) }
        }
    }

    fun removeVideoFromPlaylist(playlistId: Long, videoUri: String) {
        viewModelScope.launch { repository.removeVideoFromPlaylist(playlistId, videoUri) }
    }

    fun logWatchMinutes(minutes: Int) {
        if (minutes <= 0) return
        viewModelScope.launch { preferences.addWatchMinutes(minutes) }
    }

    fun logWatchSeconds(seconds: Int) {
        if (seconds <= 0) return
        viewModelScope.launch { preferences.addWatchSeconds(seconds) }
    }

    fun updateEqSettings(enabled: Boolean, preampDb: Float, bandsDb: List<Float>) = viewModelScope.launch {
        preferences.setEqSettings(enabled, preampDb, bandsDb)
    }

    fun updateLoudnessNormalization(enabled: Boolean) = viewModelScope.launch {
        preferences.setLoudnessNormalization(enabled)
    }

    fun updateExactSeek(enabled: Boolean) = viewModelScope.launch {
        preferences.setExactSeek(enabled)
    }

    fun updateNightMode(enabled: Boolean) = viewModelScope.launch { preferences.setNightMode(enabled) }
    fun updateDeinterlaceMode(mode: String) = viewModelScope.launch { preferences.setDeinterlaceMode(mode) }
    fun updatePictureFilters(brightness: Int, contrast: Int, saturation: Int, gamma: Int, sharpness: Int) =
        viewModelScope.launch {
            preferences.setPictureFilters(brightness, contrast, saturation, gamma, sharpness)
        }

    suspend fun getSavedAudioTrackId(videoUri: String): Int? =
        runCatching { preferences.getSavedAudioTrackId(videoUri) }.getOrNull()

    fun saveAudioTrackId(videoUri: String, trackId: Int) {
        viewModelScope.launch { preferences.saveAudioTrackId(videoUri, trackId) }
    }

    suspend fun getSavedSubtitleTrackId(videoUri: String): Int? =
        runCatching { preferences.getSavedSubtitleTrackId(videoUri) }.getOrNull()

    fun saveSubtitleTrackId(videoUri: String, trackId: Int) {
        viewModelScope.launch { preferences.saveSubtitleTrackId(videoUri, trackId) }
    }

    // Private Vault
    fun queuePendingVaultVideo(video: VideoEntity) {
        pendingVaultVideos = listOf(video)
    }

    fun queuePendingVaultVideos(videos: List<VideoEntity>) {
        pendingVaultVideos = videos
    }

    private suspend fun processPendingVaultVideoIfAny() {
        val pending = pendingVaultVideos
        if (pending.isEmpty()) return
        pendingVaultVideos = emptyList()
        moveVideosToVaultBatchSuspend(pending)
    }

    private suspend fun moveVideosToVaultBatchSuspend(videos: List<VideoEntity>) {
        if (videos.isEmpty()) return
        _isVaultBusy.value = true
        try {
            if (!repository.hasEnoughStorageForVault(videos)) {
                val msg = "Not enough free device storage to encrypt video(s) into Vault."
                _vaultError.value = msg
                _uiMessage.tryEmit(msg)
                return
            }
            when (val outcome = runCatching { repository.moveVideosToVaultBatch(videos) }
                .getOrDefault(MediaRepository.VaultBatchMoveOutcome.Failed)) {
                is MediaRepository.VaultBatchMoveOutcome.Success -> {
                    if (outcome.remainingOriginalsCount > 0) {
                        val msg = "Encrypted ${outcome.movedCount} video(s) into Vault; ${outcome.remainingOriginalsCount} original(s) could not be deleted and remain in Library."
                        _vaultError.value = msg
                        _uiMessage.tryEmit(msg)
                    } else {
                        _vaultError.value = null
                        _uiMessage.tryEmit(
                            if (outcome.movedCount == 1) "Moved 1 video to Private Vault"
                            else "Moved ${outcome.movedCount} videos to Private Vault"
                        )
                    }
                }
                is MediaRepository.VaultBatchMoveOutcome.PendingDelete -> {
                    _pendingDeletePrompt.value = PendingDeletePrompt.VaultMove(
                        intentSender = outcome.intentSender,
                        vaultItems = outcome.vaultItems,
                        originalVideos = outcome.originalVideos
                    )
                }
                is MediaRepository.VaultBatchMoveOutcome.Failed -> {
                    val msg = "Unable to encrypt selected video(s) into the vault."
                    _vaultError.value = msg
                    _uiMessage.tryEmit(msg)
                }
            }
        } finally {
            _isVaultBusy.value = false
        }
    }

    fun refreshVaultLockout() {
        viewModelScope.launch {
            _vaultLockoutRemainingMs.value = runCatching { vaultManager.getRemainingLockoutMs() }.getOrDefault(0L)
        }
    }

    fun setupVaultPin(pin: String, recoverySecret: String?) {
        viewModelScope.launch {
            _isVaultBusy.value = true
            try {
                val cleanRecovery = recoverySecret?.trim()?.takeIf { it.isNotEmpty() }
                val ok = runCatching { vaultManager.setupPinAndUnlock(pin, cleanRecovery) }.getOrDefault(false)
                _isVaultLocked.value = !ok
                _vaultError.value = if (ok) null else "Enter a 4-digit PIN (recovery key must be 4+ characters if set)."
                if (ok) runCatching { processPendingVaultVideoIfAny() }
            } finally {
                _isVaultBusy.value = false
            }
        }
    }

    fun unlockVault(pin: String) {
        viewModelScope.launch {
            _isVaultBusy.value = true
            try {
                val result = runCatching { vaultManager.verifyPinAndUnlock(pin) }
                    .getOrDefault(VaultAuthResult.KeystoreError)
                when (result) {
                    is VaultAuthResult.Success -> {
                        val isDecoy = vaultManager.isDecoyMode()
                        _isDecoyVault.value = isDecoy
                        _isVaultLocked.value = false
                        _vaultLockoutRemainingMs.value = 0L
                        _vaultError.value = null
                        if (!isDecoy) {
                            runCatching { processPendingVaultVideoIfAny() }
                        }
                    }
                    is VaultAuthResult.LockedOut -> {
                        _isVaultLocked.value = true
                        _vaultLockoutRemainingMs.value = vaultManager.getRemainingLockoutMs()
                            .coerceAtLeast(result.remainingSeconds * 1000L)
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
            } finally {
                _isVaultBusy.value = false
            }
        }
    }

    fun verifyVaultPin(pin: String, onResult: (VaultAuthResult) -> Unit) {
        viewModelScope.launch {
            val result = runCatching { vaultManager.verifyPinOnly(pin) }
                .getOrDefault(VaultAuthResult.KeystoreError)
            if (result is VaultAuthResult.LockedOut) {
                _vaultLockoutRemainingMs.value = vaultManager.getRemainingLockoutMs()
                    .coerceAtLeast(result.remainingSeconds * 1000L)
            }
            onResult(result)
        }
    }

    fun unlockVaultWithBiometric() {
        viewModelScope.launch {
            val ok = runCatching { vaultManager.unlockWithBiometric() }.getOrDefault(false)
            if (ok) {
                _isDecoyVault.value = false
                _isVaultLocked.value = false
                _vaultLockoutRemainingMs.value = 0L
                _vaultError.value = null
                runCatching { processPendingVaultVideoIfAny() }
            } else {
                _vaultError.value = "Unable to unlock vault with biometrics."
            }
        }
    }

    fun changeVaultPin(currentPin: String, newPin: String, onResult: (Boolean) -> Unit = {}) {
        if (_isDecoyVault.value) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            _isVaultBusy.value = true
            val ok = try {
                when (val result = runCatching { vaultManager.changePin(currentPin, newPin) }
                    .getOrDefault(VaultAuthResult.KeystoreError)) {
                    is VaultAuthResult.Success -> {
                        _vaultError.value = null
                        true
                    }
                    is VaultAuthResult.LockedOut -> {
                        _vaultLockoutRemainingMs.value = vaultManager.getRemainingLockoutMs()
                        _vaultError.value = "Too many attempts. Try again in ${result.remainingSeconds}s."
                        false
                    }
                    is VaultAuthResult.InvalidPin -> {
                        _vaultError.value = "Current PIN did not match (${result.attemptsRemaining} attempts left)."
                        false
                    }
                    is VaultAuthResult.KeystoreError -> {
                        _vaultError.value = "Choose a different 4-digit PIN (cannot match your Decoy PIN)."
                        false
                    }
                }
            } finally {
                _isVaultBusy.value = false
            }
            onResult(ok)
        }
    }

    fun setDecoyVaultPin(
        currentRealPin: String,
        decoyPin: String,
        onResult: (VaultAuthResult) -> Unit = {}
    ) {
        if (_isDecoyVault.value) {
            onResult(VaultAuthResult.KeystoreError)
            return
        }
        viewModelScope.launch {
            _isVaultBusy.value = true
            val result = try {
                runCatching { vaultManager.setDecoyPin(currentRealPin, decoyPin) }
                    .getOrDefault(VaultAuthResult.KeystoreError)
            } finally {
                _isVaultBusy.value = false
            }
            when (result) {
                is VaultAuthResult.Success -> _vaultError.value = null
                is VaultAuthResult.LockedOut -> {
                    _vaultLockoutRemainingMs.value = vaultManager.getRemainingLockoutMs()
                        .coerceAtLeast(result.remainingSeconds * 1000L)
                    _vaultError.value = "Too many attempts. Try again in ${result.remainingSeconds}s."
                }
                is VaultAuthResult.InvalidPin -> {
                    _vaultError.value = "Current PIN did not match (${result.attemptsRemaining} attempts left)."
                }
                is VaultAuthResult.KeystoreError -> {
                    _vaultError.value = "Decoy PIN must be different from your Vault PIN."
                }
            }
            onResult(result)
        }
    }

    fun removeDecoyVaultPin(
        currentRealPin: String,
        onResult: (VaultAuthResult) -> Unit = {}
    ) {
        if (_isDecoyVault.value) {
            onResult(VaultAuthResult.KeystoreError)
            return
        }
        viewModelScope.launch {
            _isVaultBusy.value = true
            val result = try {
                runCatching { vaultManager.removeDecoyPin(currentRealPin) }
                    .getOrDefault(VaultAuthResult.KeystoreError)
            } finally {
                _isVaultBusy.value = false
            }
            when (result) {
                is VaultAuthResult.Success -> _vaultError.value = null
                is VaultAuthResult.LockedOut -> {
                    _vaultLockoutRemainingMs.value = vaultManager.getRemainingLockoutMs()
                        .coerceAtLeast(result.remainingSeconds * 1000L)
                    _vaultError.value = "Too many attempts. Try again in ${result.remainingSeconds}s."
                }
                is VaultAuthResult.InvalidPin -> {
                    _vaultError.value = "Current PIN did not match (${result.attemptsRemaining} attempts left)."
                }
                is VaultAuthResult.KeystoreError -> {
                    _vaultError.value = "Unable to remove Decoy PIN."
                }
            }
            onResult(result)
        }
    }

    fun updateRecoverySecret(secret: String, onResult: (Boolean) -> Unit = {}) {
        if (_isDecoyVault.value) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val ok = runCatching { vaultManager.setRecoverySecret(secret) }.getOrDefault(false)
            if (!ok) _vaultError.value = "Recovery key must be at least 4 characters."
            onResult(ok)
        }
    }

    fun resetPinWithRecovery(
        recoverySecret: String,
        newPin: String,
        onResult: (VaultAuthResult) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isVaultBusy.value = true
            val result = try {
                runCatching { vaultManager.resetPinWithRecoveryDetailed(recoverySecret, newPin) }
                    .getOrDefault(VaultAuthResult.KeystoreError)
            } finally {
                _isVaultBusy.value = false
            }
            when (result) {
                is VaultAuthResult.Success -> {
                    _isVaultLocked.value = false
                    _vaultLockoutRemainingMs.value = 0L
                    _vaultError.value = null
                }
                is VaultAuthResult.LockedOut -> {
                    _vaultLockoutRemainingMs.value = vaultManager.getRemainingLockoutMs()
                        .coerceAtLeast(result.remainingSeconds * 1000L)
                    _vaultError.value = "Too many attempts. Try again in ${result.remainingSeconds}s."
                }
                is VaultAuthResult.InvalidPin -> {
                    _vaultError.value = "Incorrect recovery key (${result.attemptsRemaining} attempts left)."
                }
                is VaultAuthResult.KeystoreError -> {
                    _vaultError.value = "Recovery key did not match or PIN is invalid."
                }
            }
            onResult(result)
        }
    }

    fun refreshAppLockLockout() {
        viewModelScope.launch {
            _appLockLockoutRemainingMs.value = runCatching { vaultManager.getRemainingAppLockLockoutMs() }.getOrDefault(0L)
        }
    }

    fun setAppLockPin(pin: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = runCatching { vaultManager.setAppLockPin(pin) }.getOrDefault(false)
            if (ok) _appLockLockoutRemainingMs.value = 0L
            onResult(ok)
        }
    }

    fun verifyAppLockPin(pin: String, onResult: (VaultAuthResult) -> Unit) {
        viewModelScope.launch {
            val res = runCatching { vaultManager.verifyAppLockPin(pin) }
                .getOrDefault(VaultAuthResult.KeystoreError)
            if (res is VaultAuthResult.LockedOut) {
                _appLockLockoutRemainingMs.value = vaultManager.getRemainingAppLockLockoutMs()
                    .coerceAtLeast(res.remainingSeconds * 1000L)
            } else if (res is VaultAuthResult.Success) {
                _appLockLockoutRemainingMs.value = 0L
            }
            onResult(res)
        }
    }

    fun resetPinWithBiometric(newPin: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isVaultBusy.value = true
            val ok = try {
                runCatching { vaultManager.resetPinWithBiometric(newPin) }.getOrDefault(false)
            } finally {
                _isVaultBusy.value = false
            }
            if (ok) {
                _isVaultLocked.value = false
                _vaultLockoutRemainingMs.value = 0L
                _vaultError.value = null
            }
            onResult(ok)
        }
    }

    fun lockVault() {
        sessionGeneration++
        pendingVaultVideos = emptyList()
        vaultManager.lockVault()
        _isDecoyVault.value = false
        _isVaultLocked.value = true
        _vaultSearchQuery.value = ""
        _vaultError.value = null
    }

    fun clearVaultError() {
        _vaultError.value = null
    }

    fun reportVaultError(message: String) {
        _vaultError.value = message
    }

    suspend fun loadVaultThumbnail(item: VaultVideoEntity): Bitmap? =
        runCatching {
            vaultManager.getDecryptedThumbnail(item) { recoveredPath ->
                repository.updateVaultThumbPath(item.id, recoveredPath)
            }
        }.getOrNull()

    fun moveVideoToVault(video: VideoEntity) = moveVideosToVault(listOf(video))

    fun moveVideosToVault(videos: List<VideoEntity>) {
        if (videos.isEmpty()) return
        viewModelScope.launch { moveVideosToVaultBatchSuspend(videos) }
    }

    fun confirmPendingVaultMove(prompt: PendingDeletePrompt.VaultMove) {
        _pendingDeletePrompt.value = null
        viewModelScope.launch {
            _isVaultBusy.value = true
            try {
                when (val outcome = runCatching {
                    repository.finalizePendingBatchVaultMove(prompt.vaultItems, prompt.originalVideos)
                }.getOrDefault(MediaRepository.VaultBatchMoveOutcome.Failed)) {
                    is MediaRepository.VaultBatchMoveOutcome.PendingDelete -> {
                        _pendingDeletePrompt.value = PendingDeletePrompt.VaultMove(
                            intentSender = outcome.intentSender,
                            vaultItems = outcome.vaultItems,
                            originalVideos = outcome.originalVideos
                        )
                    }
                    is MediaRepository.VaultBatchMoveOutcome.Success -> {
                        if (outcome.remainingOriginalsCount > 0) {
                            val msg = "Encrypted video(s) into Vault; ${outcome.remainingOriginalsCount} original(s) could not be deleted and remain in Library."
                            _vaultError.value = msg
                            _uiMessage.tryEmit(msg)
                        } else {
                            _vaultError.value = null
                            _uiMessage.tryEmit("Moved to Private Vault")
                        }
                    }
                    is MediaRepository.VaultBatchMoveOutcome.Failed -> {
                        val msg = "Could not finish removing original video(s)."
                        _vaultError.value = msg
                        _uiMessage.tryEmit(msg)
                    }
                }
            } finally {
                _isVaultBusy.value = false
            }
        }
    }

    fun rollbackPendingVaultMove(prompt: PendingDeletePrompt.VaultMove) {
        _pendingDeletePrompt.value = null
        viewModelScope.launch {
            _isVaultBusy.value = true
            try {
                runCatching { repository.rollbackPendingBatchVaultMove(prompt.vaultItems) }
                val msg = "Move to Vault cancelled. Encrypted copy removed."
                _vaultError.value = msg
                _uiMessage.tryEmit(msg)
            } finally {
                _isVaultBusy.value = false
            }
        }
    }

    fun confirmPendingPermanentDelete(prompt: PendingDeletePrompt.PermanentDelete) {
        _pendingDeletePrompt.value = null
        viewModelScope.launch {
            when (val res = runCatching {
                repository.finalizeApprovedPermanentDelete(
                    videoUris = prompt.videoUris,
                    folderTreeUris = prompt.folderTreeUris,
                    deletedSoFarCount = prompt.deletedSoFarCount
                )
            }.getOrDefault(MediaRepository.PermanentDeleteOutcome.Failed)) {
                is MediaRepository.PermanentDeleteOutcome.PendingPermission -> {
                    _pendingDeletePrompt.value = PendingDeletePrompt.PermanentDelete(
                        intentSender = res.intentSender,
                        videoUris = res.videoUris,
                        folderTreeUris = res.folderTreeUris,
                        deletedSoFarCount = res.deletedSoFarCount
                    )
                }
                is MediaRepository.PermanentDeleteOutcome.Deleted -> {
                    val current = _selectedFolder.value?.treeUri
                    if (current != null && prompt.folderTreeUris.any { it == current }) {
                        _selectedFolder.value = null
                    }
                    _uiMessage.tryEmit(
                        when {
                            prompt.folderTreeUris.isNotEmpty() ->
                                if (prompt.folderTreeUris.size == 1) "Folder permanently deleted"
                                else "${prompt.folderTreeUris.size} folders permanently deleted"
                            res.count <= 1 -> "Video permanently deleted"
                            else -> "${res.count} videos permanently deleted"
                        }
                    )
                }
                is MediaRepository.PermanentDeleteOutcome.Failed -> {
                    _uiMessage.tryEmit("Some files could not be deleted from storage")
                }
            }
        }
    }

    fun cancelPendingPermanentDelete() {
        _pendingDeletePrompt.value = null
        _uiMessage.tryEmit("Delete cancelled")
    }

    fun importPickedVideosToVault(uris: List<Uri>) {
        if (uris.isEmpty() || _isDecoyVault.value) return
        viewModelScope.launch {
            _isVaultBusy.value = true
            try {
                val count = runCatching { repository.importUrisToVault(uris) }.getOrDefault(0)
                _vaultError.value = when {
                    count == 0 -> "No videos could be encrypted into the vault."
                    count < uris.size -> "Imported $count of ${uris.size} videos; originals remain in Gallery."
                    uris.any { it.scheme == "content" } -> "Encrypted copy saved in Vault; originals remain in Gallery."
                    else -> null
                }
            } finally {
                _isVaultBusy.value = false
            }
        }
    }

    fun playVaultVideo(item: VaultVideoEntity, audioOnly: Boolean = false) {
        if (!vaultManager.isUnlocked() || vaultManager.isDecoyMode()) {
            _vaultError.value = "Vault is locked."
            return
        }
        val streamUri = vaultManager.getVaultStreamUri(item)
        val playable = VideoEntity(
            uri = streamUri.toString(),
            folderUri = null,
            title = item.title,
            mimeType = vaultManager.resolveMimeTypeForTitle(item.title),
            durationMs = item.durationMs,
            sizeBytes = item.sizeBytes,
            width = item.width,
            height = item.height
        )
        startPlayback(playable, listOf(playable), audioOnly = audioOnly)
    }

    fun restoreVaultVideo(item: VaultVideoEntity) = restoreVaultVideos(listOf(item))

    fun restoreVaultVideos(items: List<VaultVideoEntity>) {
        if (items.isEmpty() || _isDecoyVault.value) return
        viewModelScope.launch {
            _isVaultBusy.value = true
            try {
                var restored = 0
                items.forEach { item ->
                    val res = runCatching { repository.restoreVaultVideo(item) }.getOrNull()
                    if (res?.success == true) restored++
                }
                if (restored > 0) {
                    runCatching { repository.scanDeviceMediaStore() }
                }
                _vaultError.value = if (restored == 0) {
                    "Failed to restore selected videos."
                } else {
                    "Restored $restored video(s) to Movies/KinoX Vault."
                }
            } finally {
                _isVaultBusy.value = false
            }
        }
    }

    fun deleteVaultVideo(item: VaultVideoEntity) = deleteVaultVideos(listOf(item))

    fun deleteVaultVideos(items: List<VaultVideoEntity>) {
        if (items.isEmpty() || _isDecoyVault.value) return
        viewModelScope.launch {
            _isVaultBusy.value = true
            try {
                items.forEach { runCatching { repository.deleteVaultVideo(it) } }
            } finally {
                _isVaultBusy.value = false
            }
        }
    }

    fun openExternalUri(uri: Uri, titleOverride: String? = null) {
        viewModelScope.launch {
            val video = runCatching { repository.ensureExternalUriTracked(uri, titleOverride) }.getOrNull()
            if (video != null) {
                startPlayback(video, listOf(video))
            }
        }
    }

    fun startPlayback(video: VideoEntity, queueList: List<VideoEntity>, audioOnly: Boolean = false) {
        val list = if (queueList.isEmpty()) listOf(video) else queueList
        val idx = list.indexOfFirst { it.uri == video.uri }.coerceAtLeast(0)
        val sessionId = ++nextPlaybackSessionId
        _activePlayerError.value = null
        _isPlayerAudioOnly.value = audioOnly
        _activeVideoDimensions.value = (video.width.takeIf { it > 0 } ?: 16) to (video.height.takeIf { it > 0 } ?: 9)
        _playbackQueue.value = ActivePlaybackQueue(
            items = list,
            currentIndex = idx,
            startAudioOnly = audioOnly,
            isBackgroundMinimized = audioOnly,
            playbackSessionId = sessionId
        )
    }

    fun updateLivePlayerStatus(
        isPlaying: Boolean,
        isAudioOnly: Boolean,
        width: Int,
        height: Int,
        errorMessage: String? = null
    ) {
        _isPlayerActivelyPlaying.value = isPlaying
        _isPlayerAudioOnly.value = isAudioOnly
        _activePlayerError.value = errorMessage
        if (width > 0 && height > 0) {
            _activeVideoDimensions.value = width to height
        }
    }

    fun playNextInQueue(): VideoEntity? {
        val q = _playbackQueue.value ?: return null
        if (!q.hasNext) return null
        val nextIdx = q.currentIndex + 1
        val nextVideo = q.items[nextIdx]
        _playbackQueue.value = q.copy(currentIndex = nextIdx)
        if (nextVideo.width > 0 && nextVideo.height > 0) {
            _activeVideoDimensions.value = nextVideo.width to nextVideo.height
        }
        return nextVideo
    }

    fun playPreviousInQueue(): VideoEntity? {
        val q = _playbackQueue.value ?: return null
        if (!q.hasPrevious) return null
        val prevIdx = q.currentIndex - 1
        val prevVideo = q.items[prevIdx]
        _playbackQueue.value = q.copy(currentIndex = prevIdx)
        if (prevVideo.width > 0 && prevVideo.height > 0) {
            _activeVideoDimensions.value = prevVideo.width to prevVideo.height
        }
        return prevVideo
    }

    fun addBookmark(videoUri: String, positionMs: Long, label: String = "") {
        if (isVaultStreamUri(videoUri)) return
        viewModelScope.launch { repository.addBookmark(videoUri, positionMs, label) }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { repository.deleteBookmark(id) }
    }

    fun minimizePlayerToBackground() {
        _playbackQueue.value = _playbackQueue.value?.copy(isBackgroundMinimized = true)
    }

    fun restorePlayerFromBackground() {
        _playbackQueue.value = _playbackQueue.value?.copy(isBackgroundMinimized = false)
    }

    fun closePlayer() {
        _playbackQueue.value = null
        _isPlayerActivelyPlaying.value = false
        _isPlayerAudioOnly.value = false
        _activePlayerError.value = null
        vaultManager.wipeTempPlaybackCache()
    }

    fun saveVideoProgress(uri: String, positionMs: Long, durationMs: Long) {
        if (isVaultStreamUri(uri)) return
        val safePos = positionMs.coerceAtLeast(0L)
        val now = System.currentTimeMillis()
        _playbackQueue.value?.let { q ->
            var changed = false
            val updatedItems = q.items.map { item ->
                if (item.uri == uri) {
                    changed = true
                    item.copy(
                        lastPositionMs = safePos,
                        durationMs = if (durationMs > 0L) durationMs else item.durationMs,
                        lastPlayedAt = now
                    )
                } else {
                    item
                }
            }
            if (changed) {
                _playbackQueue.value = q.copy(items = updatedItems)
            }
        }
        viewModelScope.launch { repository.saveProgress(uri, safePos, durationMs) }
    }

    fun deleteVideoEntry(video: VideoEntity) {
        deleteVideosBatch(listOf(video))
    }

    fun cycleFolderViewSize() = viewModelScope.launch {
        preferences.setFolderViewSize(FolderViewSize.LIST)
    }

    fun setFolderViewSize(size: FolderViewSize) = viewModelScope.launch {
        preferences.setFolderViewSize(size)
    }

    // Settings updates
    fun updateThemeMode(mode: ThemeMode) = viewModelScope.launch { preferences.setThemeMode(mode) }
    fun updateAccent(preset: AccentPreset) = viewModelScope.launch { preferences.setAccentPreset(preset) }
    fun updateAppLockEnabled(enabled: Boolean) = viewModelScope.launch { preferences.setAppLockEnabled(enabled) }
    fun updateVaultBiometricEnabled(enabled: Boolean) = viewModelScope.launch { preferences.setVaultBiometricEnabled(enabled) }
    fun updateVaultSortOrder(order: SortOrder) = viewModelScope.launch { preferences.setVaultSortOrder(order) }
    fun updateDetailedVideoBadges(enabled: Boolean) = viewModelScope.launch { preferences.setDetailedVideoBadges(enabled) }
    fun updateShowRemainingTime(show: Boolean) = viewModelScope.launch { preferences.setShowRemainingTime(show) }
    fun updateShowMusicTab(show: Boolean) = viewModelScope.launch { preferences.setShowMusicTab(show) }
    fun updateMusicSpeedChangerEnabled(enabled: Boolean) = viewModelScope.launch { preferences.setMusicSpeedChangerEnabled(enabled) }
    fun updateMusicPlayOverOtherMedia(enabled: Boolean) = viewModelScope.launch { preferences.setMusicPlayOverOtherMedia(enabled) }
    fun updateMusicCrossfadeSeconds(seconds: Int) = viewModelScope.launch { preferences.setMusicCrossfadeSeconds(seconds) }
    fun updateShowMeVideoStorage(show: Boolean) = viewModelScope.launch { preferences.setShowMeVideoStorage(show) }
    fun updateShowMeWeeklyWatchTime(show: Boolean) = viewModelScope.launch { preferences.setShowMeWeeklyWatchTime(show) }
    fun updateShowMeMusicListeningTime(show: Boolean) = viewModelScope.launch { preferences.setShowMeMusicListeningTime(show) }
    fun resetAllUiSettings() = viewModelScope.launch { preferences.resetUiPreferencesToDefaults() }
    fun updateDecoder(mode: DecoderMode) = viewModelScope.launch { preferences.setDefaultDecoder(mode) }
    fun updateSoftwareFallback(enabled: Boolean) = viewModelScope.launch { preferences.setSoftwareFallback(enabled) }
    fun updateFastLavcDecode(enabled: Boolean) = viewModelScope.launch { preferences.setFastLavcDecode(enabled) }
    fun markStoragePermissionRequestedOnce() = viewModelScope.launch { preferences.setStoragePermissionRequestedOnce(true) }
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
    fun updateVolumeSwipeOnRight(onRight: Boolean) = viewModelScope.launch { preferences.setVolumeSwipeOnRight(onRight) }
    fun updateSwipeSeekSpanSeconds(seconds: Int) = viewModelScope.launch { preferences.setSwipeSeekSpanSeconds(seconds) }
    fun updatePinchZoomSensitivity(sens: String) = viewModelScope.launch { preferences.setPinchZoomSensitivity(sens) }
    fun updateLongPressFastSpeed(speed: Float) = viewModelScope.launch { preferences.setLongPressFastSpeed(speed) }
    fun updateMaxVolumeLimit(limit: Int) = viewModelScope.launch { preferences.setMaxVolumeLimit(limit) }
    fun updatePauseOtherAudioApps(enabled: Boolean) = viewModelScope.launch { preferences.setPauseOtherAudioApps(enabled) }
    fun updateAutoHideMs(ms: Long) = viewModelScope.launch { preferences.setAutoHideControlsMs(ms) }
    fun updateResumeMode(mode: ResumeMode) = viewModelScope.launch { preferences.setResumeMode(mode) }
    fun updateVolumeBoost(enabled: Boolean) = viewModelScope.launch { preferences.setVolumeBoost(enabled) }
    fun updateAutoPlayNext(enabled: Boolean) = viewModelScope.launch { preferences.setAutoPlayNext(enabled) }
    fun updateRememberAspectRatio(remember: Boolean) = viewModelScope.launch { preferences.setRememberAspectRatio(remember) }
    fun updateShowSubtitles(enabled: Boolean) = viewModelScope.launch { preferences.setShowSubtitles(enabled) }
    fun updateSubtitleSize(size: Int) = viewModelScope.launch { preferences.setSubtitleFontSize(size) }
    fun updateSubtitlePos(pos: Int) = viewModelScope.launch { preferences.setSubtitlePosition(pos) }
    fun updateSubtitleFont(font: SubtitleFont) = viewModelScope.launch { preferences.setSubtitleFont(font) }
    fun updateSubtitleColor(hex: String) = viewModelScope.launch { preferences.setSubtitleColorHex(hex) }
    fun updateSubtitleBold(bold: Boolean) = viewModelScope.launch { preferences.setSubtitleBold(bold) }
    fun updateSubtitleDropShadow(enabled: Boolean) = viewModelScope.launch { preferences.setSubtitleDropShadow(enabled) }
    fun updateSubtitleBoxOpacity(opacity: Float) = viewModelScope.launch { preferences.setSubtitleBoxOpacity(opacity) }
    fun updateSubtitleOutlineDp(widthDp: Float) = viewModelScope.launch { preferences.setSubtitleOutlineDp(widthDp) }
    fun updateSubtitleBottomMarginDp(marginDp: Int) = viewModelScope.launch { preferences.setSubtitleBottomMarginDp(marginDp) }
    fun updateSubtitleHudLiftGapDp(gapDp: Int) = viewModelScope.launch { preferences.setSubtitleHudLiftGapDp(gapDp) }
    fun updateSubtitleOffset(xFrac: Float, yFrac: Float) = viewModelScope.launch { preferences.setSubtitleOffset(xFrac, yFrac) }
    fun resetSubtitlePosition() = viewModelScope.launch { preferences.resetSubtitlePosition() }
    fun updateHudLayout(layout: com.example.player.PlayerHudLayout) = viewModelScope.launch { preferences.setHudLayout(layout) }
    fun resetHudLayout() = viewModelScope.launch { preferences.resetHudLayout() }
    fun updateKeepScreenOn(keep: Boolean) = viewModelScope.launch { preferences.setKeepScreenOn(keep) }
    fun updateRememberBrightness(remember: Boolean) = viewModelScope.launch { preferences.setRememberBrightness(remember) }
    fun saveBrightness(value: Float) = viewModelScope.launch { preferences.setSavedBrightness(value) }
    fun updateSortOrder(order: SortOrder) {
        savedScrollPositions.clear()
        viewModelScope.launch { preferences.setSortOrder(order) }
    }
    fun updateHomeShowAllVideos(showAll: Boolean) = viewModelScope.launch {
        preferences.setHomeShowAllVideos(showAll)
    }
    fun updateBackgroundAudio(enabled: Boolean) = viewModelScope.launch { preferences.setBackgroundAudio(enabled) }
    fun updatePipAutoEnabled(enabled: Boolean) = viewModelScope.launch {
        if (enabled) {
            preferences.setPipPermissionPromptHandled(true)
        }
        preferences.setPipAutoEnabled(enabled)
    }
    fun markPipPermissionPromptHandled(allowAutoPip: Boolean) = viewModelScope.launch {
        preferences.setPipPermissionPromptHandled(true)
        preferences.setPipAutoEnabled(allowAutoPip)
    }
    fun updatePauseOnUnplug(enabled: Boolean) = viewModelScope.launch { preferences.setPauseOnUnplug(enabled) }
    fun updateSleepTimerDefault(action: SleepTimerAction) = viewModelScope.launch { preferences.setSleepTimerDefault(action) }
    fun updateAutoLoadSubtitles(enabled: Boolean) = viewModelScope.launch { preferences.setAutoLoadSubtitles(enabled) }
    fun updatePreferredSubLang(lang: String) = viewModelScope.launch { preferences.setPreferredSubLang(lang) }
    fun updateSubtitleEncoding(encoding: String) = viewModelScope.launch { preferences.setSubtitleEncoding(encoding) }
    fun updateVolBrightSensitivity(sensitivity: Float) = viewModelScope.launch { preferences.setVolBrightSensitivity(sensitivity) }
    fun updateShowFileExtensions(show: Boolean) = viewModelScope.launch { preferences.setShowFileExtensions(show) }
    fun updateShowHiddenFiles(show: Boolean) {
        viewModelScope.launch {
            preferences.setShowHiddenFiles(show)
            scanDeviceFolders()
        }
    }
    fun updatePitchCorrection(enabled: Boolean) = viewModelScope.launch { preferences.setAudioPitchCorrection(enabled) }

    private fun applyExtensionDisplay(
        title: String,
        video: VideoEntity,
        hasCustomRename: Boolean,
        showExtension: Boolean
    ): String {
        if (hasCustomRename) return title
        val knownExts = setOf(
            "mp4", "mkv", "mov", "webm", "avi", "m4v", "3gp", "flv", "ts", "m2ts",
            "wmv", "mpg", "mpeg", "ogv", "vob", "rmvb"
        )
        val dotIdx = title.lastIndexOf('.')
        val existingExt = if (dotIdx in 1 until title.length - 1) {
            title.substring(dotIdx + 1).lowercase(Locale.US).takeIf { it in knownExts }
        } else null

        if (!showExtension) {
            return if (existingExt != null) title.substring(0, dotIdx) else title
        }
        if (existingExt != null) return title

        val uriSegment = runCatching { Uri.parse(video.uri).lastPathSegment }.getOrNull().orEmpty()
        val uriDot = uriSegment.lastIndexOf('.')
        val fromUri = if (uriDot in 1 until uriSegment.length - 1) {
            uriSegment.substring(uriDot + 1).lowercase(Locale.US).takeIf { it in knownExts }
        } else null
        val fromMime = when (video.mimeType.lowercase(Locale.US)) {
            "video/mp4" -> "mp4"
            "video/x-matroska" -> "mkv"
            "video/quicktime" -> "mov"
            "video/webm" -> "webm"
            "video/x-msvideo", "video/avi" -> "avi"
            "video/3gpp" -> "3gp"
            "video/mp2t" -> "ts"
            "video/x-flv" -> "flv"
            "video/x-ms-wmv" -> "wmv"
            "video/mpeg" -> "mpg"
            "video/ogg" -> "ogv"
            else -> null
        }
        val resolvedExt = fromUri ?: fromMime ?: return title
        return "$title.$resolvedExt"
    }

    private fun sortVideos(list: List<VideoEntity>, order: SortOrder): List<VideoEntity> {
        return when (order) {
            SortOrder.NAME_ASC -> list.sortedWith(compareBy({ it.title.lowercase(Locale.ROOT) }, { it.uri }))
            SortOrder.NAME_DESC -> list.sortedWith(compareByDescending<VideoEntity> { it.title.lowercase(Locale.ROOT) }.thenBy { it.uri })
            SortOrder.DATE_DESC -> list.sortedWith(compareByDescending<VideoEntity> { it.addedAt }.thenBy { it.title.lowercase(Locale.ROOT) })
            SortOrder.DATE_ASC -> list.sortedWith(compareBy<VideoEntity> { it.addedAt }.thenBy { it.title.lowercase(Locale.ROOT) })
            SortOrder.SIZE_DESC -> list.sortedWith(compareByDescending<VideoEntity> { it.sizeBytes }.thenBy { it.title.lowercase(Locale.ROOT) })
            SortOrder.SIZE_ASC -> list.sortedWith(compareBy<VideoEntity> { it.sizeBytes }.thenBy { it.title.lowercase(Locale.ROOT) })
        }
    }

    private fun sortFolders(
        list: List<FolderEntity>,
        order: SortOrder,
        sizes: Map<String, Long>,
        latestDates: Map<String, Long>
    ): List<FolderEntity> {
        return when (order) {
            SortOrder.NAME_ASC -> list.sortedWith(compareBy({ it.name.lowercase(Locale.ROOT) }, { it.treeUri }))
            SortOrder.NAME_DESC -> list.sortedWith(compareByDescending<FolderEntity> { it.name.lowercase(Locale.ROOT) }.thenBy { it.treeUri })
            SortOrder.DATE_DESC -> list.sortedWith(compareByDescending<FolderEntity> { latestDates[it.treeUri] ?: it.addedAt }.thenBy { it.name.lowercase(Locale.ROOT) })
            SortOrder.DATE_ASC -> list.sortedWith(compareBy<FolderEntity> { latestDates[it.treeUri] ?: it.addedAt }.thenBy { it.name.lowercase(Locale.ROOT) })
            SortOrder.SIZE_DESC -> list.sortedWith(compareByDescending<FolderEntity> { sizes[it.treeUri] ?: 0L }.thenBy { it.name.lowercase(Locale.ROOT) })
            SortOrder.SIZE_ASC -> list.sortedWith(compareBy<FolderEntity> { sizes[it.treeUri] ?: 0L }.thenBy { it.name.lowercase(Locale.ROOT) })
        }
    }

    private fun sortVaultVideos(list: List<VaultVideoEntity>, order: SortOrder): List<VaultVideoEntity> {
        return when (order) {
            SortOrder.NAME_ASC -> list.sortedWith(compareBy({ it.title.lowercase(Locale.ROOT) }, { it.id }))
            SortOrder.NAME_DESC -> list.sortedWith(compareByDescending<VaultVideoEntity> { it.title.lowercase(Locale.ROOT) }.thenBy { it.id })
            SortOrder.DATE_DESC -> list.sortedWith(compareByDescending<VaultVideoEntity> { it.addedAt }.thenBy { it.title.lowercase(Locale.ROOT) })
            SortOrder.DATE_ASC -> list.sortedWith(compareBy<VaultVideoEntity> { it.addedAt }.thenBy { it.title.lowercase(Locale.ROOT) })
            SortOrder.SIZE_DESC -> list.sortedWith(compareByDescending<VaultVideoEntity> { it.sizeBytes }.thenBy { it.title.lowercase(Locale.ROOT) })
            SortOrder.SIZE_ASC -> list.sortedWith(compareBy<VaultVideoEntity> { it.sizeBytes }.thenBy { it.title.lowercase(Locale.ROOT) })
        }
    }
}
