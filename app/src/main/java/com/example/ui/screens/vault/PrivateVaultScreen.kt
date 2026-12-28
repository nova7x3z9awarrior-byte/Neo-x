package com.example.ui.screens.vault

import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.VideoFile
import androidx.fragment.app.FragmentActivity
import coil.ImageLoader
import com.example.data.local.FolderEntity
import com.example.data.local.VaultVideoEntity
import com.example.data.local.VideoEntity
import com.example.data.vault.BiometricHelper
import com.example.data.vault.PrivateVaultManager
import com.example.player.SortOrder
import com.example.ui.components.NexaBottomSheetDialog
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaBackChevronIcon
import com.example.ui.theme.NexaPillSwitch
import com.example.ui.theme.NexaSelectAllIcon
import com.example.ui.theme.NexaSelectionCheckbox
import com.example.ui.theme.NexaSearchIcon
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.onAccentColor
import com.example.utils.formatDurationMs
import com.example.utils.formatFileSize

@Composable
fun PrivateVaultScreen(
    hasVaultPin: Boolean,
    isVaultLocked: Boolean,
    isDecoyVault: Boolean = false,
    vaultBiometricEnabled: Boolean,
    hasRecoverySecret: Boolean,
    hasDecoyPin: Boolean = false,
    vaultSortOrder: SortOrder,
    vaultSearchQuery: String,
    lockoutRemainingMs: Long,
    vaultVideos: List<VaultVideoEntity>,
    libraryVideos: List<VideoEntity> = emptyList(),
    libraryFolders: List<FolderEntity> = emptyList(),
    folderSizesBytes: Map<String, Long> = emptyMap(),
    isBusy: Boolean,
    vaultError: String?,
    accentColor: Color,
    videoImageLoader: ImageLoader? = null,
    loadThumbnail: suspend (VaultVideoEntity) -> Bitmap?,
    onSetupPin: (String, String?) -> Unit,
    onUnlockPin: (String) -> Unit,
    onUnlockWithBiometric: () -> Unit,
    onChangePin: (String, String, (Boolean) -> Unit) -> Unit,
    onSetDecoyPin: (String, String, (com.example.data.vault.VaultAuthResult) -> Unit) -> Unit = { _, _, _ -> },
    onRemoveDecoyPin: (String, (com.example.data.vault.VaultAuthResult) -> Unit) -> Unit = { _, _ -> },
    onUpdateRecoverySecret: (String, (Boolean) -> Unit) -> Unit,
    onResetPinWithRecovery: (String, String, (com.example.data.vault.VaultAuthResult) -> Unit) -> Unit,
    onResetPinWithBiometric: (String, (Boolean) -> Unit) -> Unit,
    onToggleVaultBiometric: (Boolean) -> Unit,
    onRefreshLockout: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onLockVault: () -> Unit,
    onImportPickedVideos: (List<Uri>) -> Unit,
    onImportLibraryVideos: (List<VideoEntity>) -> Unit = {},
    onPlayVaultVideo: (VaultVideoEntity) -> Unit,
    onPlayVaultVideoBackground: (VaultVideoEntity) -> Unit = onPlayVaultVideo,
    onRestoreVaultVideo: (VaultVideoEntity) -> Unit,
    onRestoreVaultVideos: (List<VaultVideoEntity>) -> Unit,
    onDeleteVaultVideo: (VaultVideoEntity) -> Unit,
    onDeleteVaultVideos: (List<VaultVideoEntity>) -> Unit,
    onClearError: () -> Unit,
    onPickerError: (String) -> Unit = {},
    onSuppressNextAutoLock: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = NexaTheme.colors
    val context = LocalContext.current
    val activity = context as? Activity
    val fragActivity = context as? FragmentActivity
    val biometricAvailable = remember(context) { BiometricHelper.canUseBiometricWeak(context) }

    // Block screenshots & recents thumbnails while inside Private Vault
    DisposableEffect(activity) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val isSelectionMode = selectedIds.isNotEmpty()
    var searchExpanded by remember { mutableStateOf(vaultSearchQuery.isNotEmpty()) }
    var actionItem by remember { mutableStateOf<VaultVideoEntity?>(null) }
    var confirmSingleDelete by remember { mutableStateOf<VaultVideoEntity?>(null) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showLibraryPickerSheet by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showDecoyPinDialog by remember { mutableStateOf(false) }
    var showRecoveryKeyDialog by remember { mutableStateOf(false) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var autoPromptedBio by remember { mutableStateOf(false) }
    var isExiting by remember { mutableStateOf(false) }

    val exitVault: () -> Unit = {
        if (!isExiting) {
            isExiting = true
            onBack()
        }
    }

    if (!showLibraryPickerSheet) {
        when {
            actionItem != null -> BackHandler { actionItem = null }
            showSortSheet -> BackHandler { showSortSheet = false }
            isSelectionMode -> BackHandler { selectedIds = emptySet() }
            searchExpanded -> BackHandler {
                searchExpanded = false
                onSearchQueryChange("")
            }
            else -> BackHandler { exitVault() }
        }
    }

    // Auto-prompt biometric when opening locked Vault with biometric enabled (never while exiting or locked out)
    LaunchedEffect(hasVaultPin, isVaultLocked, vaultBiometricEnabled, biometricAvailable, lockoutRemainingMs, isExiting) {
        onRefreshLockout()
        if (!isExiting &&
            hasVaultPin &&
            isVaultLocked &&
            vaultBiometricEnabled &&
            biometricAvailable &&
            lockoutRemainingMs <= 0L &&
            !autoPromptedBio
        ) {
            autoPromptedBio = true
            fragActivity?.let { act ->
                BiometricHelper.promptBiometric(
                    activity = act,
                    title = "Unlock Private Vault",
                    subtitle = "Confirm biometric to access encrypted videos",
                    negativeButtonText = "Use PIN",
                    onSuccess = { onUnlockWithBiometric() },
                    onCancelOrError = { err -> if (err != null) onPickerError(err) }
                )
            }
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) onImportPickedVideos(uris)
    }

    fun launchVideoPicker() {
        onSuppressNextAutoLock()
        runCatching {
            mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
        }.onFailure {
            onPickerError("Video picker is unavailable on this device.")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgPlain)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top header bar matching Zynk activity_vault.xml (Back-only on PIN screen; Title + Search + Info when unlocked)
            val selActive = isSelectionMode && !isVaultLocked && hasVaultPin
            val unlockedVisible = !isVaultLocked && hasVaultPin
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(palette.bgPlain)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (selActive) selectedIds = emptySet() else exitVault()
                    },
                    modifier = Modifier.testTag(if (selActive) "vault_clear_selection" else "vault_back_button")
                ) {
                    if (selActive) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear selection",
                            tint = palette.inkPrimary
                        )
                    } else {
                        NexaBackChevronIcon(
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                if (unlockedVisible) {
                    Text(
                        text = if (selActive) "${selectedIds.size} selected" else "Private Vault",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp)
                    )
                    if (!selActive) {
                        IconButton(
                            onClick = {
                                if (searchExpanded) {
                                    searchExpanded = false
                                    onSearchQueryChange("")
                                } else {
                                    searchExpanded = true
                                }
                            },
                            modifier = Modifier.testTag("vault_search_toggle_button")
                        ) {
                            NexaSearchIcon(
                                tint = if (searchExpanded) accentColor else palette.inkPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (!isDecoyVault) {
                            IconButton(
                                onClick = { showInfoDialog = true },
                                modifier = Modifier.testTag("vault_info_button")
                            ) {
                                Icon(Icons.Rounded.Info, contentDescription = "Vault settings", tint = palette.inkPrimary)
                            }
                        }
                    }
                }
            }

            if (unlockedVisible) {
                HorizontalDivider(color = palette.lineSubtle, thickness = 0.8.dp)
            }

            if (isBusy) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = accentColor, strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "Encrypting / decrypting securely...",
                        fontFamily = InterFamily,
                        fontSize = 12.5.sp,
                        color = palette.inkSecondary
                    )
                }
            }

            if (!isVaultLocked && hasVaultPin && !vaultError.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.borderPopover, RoundedCornerShape(10.dp))
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = vaultError,
                        fontFamily = InterFamily,
                        fontSize = 12.5.sp,
                        color = palette.inkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearError) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss message",
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (!hasVaultPin || isVaultLocked) {
                VaultPinGate(
                    isSetupMode = !hasVaultPin,
                    errorMessage = vaultError,
                    lockoutRemainingMs = lockoutRemainingMs,
                    biometricEnabled = vaultBiometricEnabled,
                    biometricAvailable = biometricAvailable,
                    hasRecoverySecret = hasRecoverySecret,
                    accentColor = accentColor,
                    onSetupComplete = { pin, recovery ->
                        onClearError()
                        onSetupPin(pin, recovery)
                    },
                    onUnlockPin = { pin ->
                        onClearError()
                        onUnlockPin(pin)
                    },
                    onTriggerBiometricUnlock = {
                        fragActivity?.let { act ->
                            BiometricHelper.promptBiometric(
                                activity = act,
                                title = "Unlock Private Vault",
                                subtitle = "Confirm biometric to access encrypted videos",
                                negativeButtonText = "Use PIN",
                                onSuccess = { onUnlockWithBiometric() },
                                onCancelOrError = { err -> if (err != null) onPickerError(err) }
                            )
                        }
                    },
                    onResetPinWithRecovery = onResetPinWithRecovery,
                    onTriggerBiometricForgotReset = { newPin, onDone ->
                        val act = fragActivity
                        if (act == null) {
                            onDone(false)
                        } else {
                            BiometricHelper.promptBiometric(
                                activity = act,
                                title = "Reset Vault PIN",
                                subtitle = "Verify biometric to set a new PIN",
                                negativeButtonText = "Cancel",
                                onSuccess = { onResetPinWithBiometric(newPin, onDone) },
                                onCancelOrError = { onDone(false) }
                            )
                        }
                    },
                    onLockoutExpired = onRefreshLockout,
                    onDigitTyped = onClearError
                )
            } else {
                // Collapsible Search Pill Drawer (matching Zynk header functionality)
                if (searchExpanded && !isSelectionMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .height(44.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.pillBg)
                            .border(1.dp, palette.borderPopover, RoundedCornerShape(16.dp))
                            .padding(start = 14.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NexaSearchIcon(tint = palette.inkSecondary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (vaultSearchQuery.isEmpty()) {
                                Text(
                                    "Search private videos...",
                                    fontFamily = InterFamily,
                                    fontSize = 14.sp,
                                    color = palette.inkSecondary
                                )
                            }
                            BasicTextField(
                                value = vaultSearchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                cursorBrush = SolidColor(accentColor),
                                textStyle = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = 14.sp,
                                    color = palette.inkPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vault_search_input")
                            )
                        }
                        if (vaultSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(palette.surfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = palette.inkPrimary, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                    }
                }

                // Zynk vaultSubBarBlock: count summary + Sort button + indented divider
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${vaultVideos.size} ${if (vaultVideos.size == 1) "video" else "videos"}",
                            fontFamily = InterFamily,
                            fontSize = 13.sp,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showSortSheet = true }
                                .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp)
                                .testTag("vault_sort_button"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Sort",
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Sort: ${vaultSortOrder.shortLabel}",
                                fontFamily = InterFamily,
                                fontSize = 13.5.sp,
                                color = palette.inkSecondary,
                                maxLines = 1
                            )
                        }
                    }
                    HorizontalDivider(
                        color = palette.lineSubtle,
                        thickness = 0.8.dp,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }

                if (vaultVideos.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 96.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Text(
                            text = if (vaultSearchQuery.isNotBlank()) "No matching videos" else "No private videos yet",
                            fontFamily = InterFamily,
                            fontSize = 14.5.sp,
                            color = palette.inkSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 4.dp, bottom = if (isSelectionMode) 84.dp else 96.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(vaultVideos, key = { it.id }, contentType = { "vault_video" }) { item ->
                            VaultVideoRow(
                                item = item,
                                isVaultLocked = isVaultLocked,
                                isSelectionMode = isSelectionMode,
                                isSelected = item.id in selectedIds,
                                accentColor = accentColor,
                                loadThumbnail = loadThumbnail,
                                onPlay = { onPlayVaultVideo(item) },
                                onToggleSelect = {
                                    selectedIds = if (item.id in selectedIds) selectedIds - item.id
                                    else selectedIds + item.id
                                },
                                onLongPress = { selectedIds = selectedIds + item.id },
                                onMoreClick = { actionItem = item }
                            )
                            HorizontalDivider(
                                color = palette.lineSubtle,
                                thickness = 0.6.dp,
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Long-press bottom selection action bar (matching Zynk vaultSelectionActionBar in KinoX theme)
        if (isSelectionMode && !isVaultLocked && hasVaultPin) {
            val allSelected = vaultVideos.isNotEmpty() && selectedIds.size == vaultVideos.size
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(palette.surfaceElevated)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .testTag("vault_selection_action_bar")
            ) {
                HorizontalDivider(color = palette.lineSubtle, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selectedIds = if (allSelected) emptySet()
                                else vaultVideos.map { it.id }.toSet()
                            }
                            .padding(vertical = 6.dp)
                            .testTag("vault_bar_select_all"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        NexaSelectAllIcon(
                            tint = if (allSelected) accentColor else palette.inkPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "All",
                            fontFamily = InterFamily,
                            fontSize = 10.5.sp,
                            color = if (allSelected) accentColor else palette.inkSecondary,
                            maxLines = 1
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                val targets = vaultVideos.filter { it.id in selectedIds }
                                selectedIds = emptySet()
                                onRestoreVaultVideos(targets)
                            }
                            .padding(vertical = 6.dp)
                            .testTag("vault_bar_restore"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = "Unlock and restore",
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Restore",
                            fontFamily = InterFamily,
                            fontSize = 10.5.sp,
                            color = palette.inkSecondary,
                            maxLines = 1
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { confirmBulkDelete = true }
                            .padding(vertical = 6.dp)
                            .testTag("vault_bar_delete"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = "Delete permanently",
                            tint = palette.danger,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Delete",
                            fontFamily = InterFamily,
                            fontSize = 10.5.sp,
                            color = palette.danger,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // + FAB opens themed folder picker directly
        if (!isVaultLocked && hasVaultPin && !isDecoyVault && !isSelectionMode && !showSortSheet && !showLibraryPickerSheet && actionItem == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(end = 20.dp, bottom = 20.dp)
                    .shadow(6.dp, RoundedCornerShape(16.dp))
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accentColor)
                    .clickable { showLibraryPickerSheet = true }
                    .testTag("vault_add_fab"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Lock videos",
                    tint = onAccentColor(accentColor),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Full-Screen Library-Style Folder & Video Picker
        if (showLibraryPickerSheet) {
            VaultFolderPickerScreen(
                folders = libraryFolders,
                videos = libraryVideos,
                folderSizesBytes = folderSizesBytes,
                accentColor = accentColor,
                imageLoader = videoImageLoader,
                onConfirm = { chosen ->
                    showLibraryPickerSheet = false
                    if (chosen.isNotEmpty()) onImportLibraryVideos(chosen)
                },
                onDismiss = { showLibraryPickerSheet = false }
            )
        }

        // Sort Bottom Sheet
        if (showSortSheet) {
            VaultSortSheet(
                currentOrder = vaultSortOrder,
                accentColor = accentColor,
                onSelect = {
                    onSortOrderChange(it)
                    showSortSheet = false
                },
                onDismiss = { showSortSheet = false }
            )
        }
    }

    if (showInfoDialog && !isDecoyVault) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            containerColor = palette.surfaceElevated,
            title = {
                Text(
                    "Vault Security",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                "Biometric unlock",
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = palette.inkPrimary
                            )
                            Text(
                                if (biometricAvailable) "Use fingerprint/face to unlock Vault" else "Not enrolled on device",
                                fontFamily = InterFamily,
                                fontSize = 12.sp,
                                color = palette.inkSecondary
                            )
                        }
                        NexaPillSwitch(
                            checked = vaultBiometricEnabled,
                            enabled = biometricAvailable || vaultBiometricEnabled,
                            accentColor = accentColor,
                            onCheckedChange = { wantOn ->
                                if (wantOn) {
                                    if (fragActivity != null && biometricAvailable) {
                                        BiometricHelper.promptBiometric(
                                            activity = fragActivity,
                                            title = "Enable Vault Biometric",
                                            subtitle = "Confirm biometric to turn on fingerprint/face unlock",
                                            negativeButtonText = "Cancel",
                                            onSuccess = { onToggleVaultBiometric(true) },
                                            onCancelOrError = {}
                                        )
                                    }
                                } else {
                                    if (fragActivity != null && biometricAvailable) {
                                        BiometricHelper.promptBiometric(
                                            activity = fragActivity,
                                            title = "Disable Vault Biometric",
                                            subtitle = "Confirm biometric to turn off",
                                            negativeButtonText = "Cancel",
                                            onSuccess = { onToggleVaultBiometric(false) },
                                            onCancelOrError = {}
                                        )
                                    } else {
                                        onToggleVaultBiometric(false)
                                    }
                                }
                            }
                        )
                    }
                    HorizontalDivider(color = palette.lineSubtle, thickness = 0.7.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.pillBg)
                            .clickable {
                                showInfoDialog = false
                                showRecoveryKeyDialog = true
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (hasRecoverySecret) "Change Recovery Key" else "Set Recovery Key",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = palette.inkPrimary
                        )
                        Text(
                            if (hasRecoverySecret) "Active" else "Required",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = accentColor
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.pillBg)
                            .clickable {
                                showInfoDialog = false
                                showChangePinDialog = true
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Change Vault PIN",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = palette.inkPrimary
                        )
                        Text("4 digits", fontFamily = InterFamily, fontSize = 12.sp, color = palette.inkSecondary)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.pillBg)
                            .clickable {
                                showInfoDialog = false
                                onClearError()
                                showDecoyPinDialog = true
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                            .testTag("vault_decoy_pin_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Decoy PIN",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = palette.inkPrimary
                        )
                        Text(
                            if (hasDecoyPin) "Active" else "Off",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = if (hasDecoyPin) accentColor else palette.inkSecondary
                        )
                    }
                    Text(
                        "NXC2 AES-256-CTR • Hardware KeyStore • Zero-disk streaming into libmpv • Restores to Movies/KinoX Vault.",
                        fontFamily = InterFamily,
                        fontSize = 11.5.sp,
                        color = palette.inkSecondary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) {
                    Text("Done", fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, color = accentColor)
                }
            }
        )
    }

    if (showRecoveryKeyDialog) {
        RecoveryKeyDialog(
            accentColor = accentColor,
            onSave = { secret ->
                onUpdateRecoverySecret(secret) { ok ->
                    if (ok) showRecoveryKeyDialog = false
                }
            },
            onDismiss = { showRecoveryKeyDialog = false }
        )
    }

    if (showChangePinDialog) {
        ChangePinDialog(
            accentColor = accentColor,
            errorMessage = vaultError,
            isBusy = isBusy,
            onClearError = onClearError,
            onSave = { oldPin, newPin ->
                onClearError()
                onChangePin(oldPin, newPin) { ok ->
                    if (ok) showChangePinDialog = false
                }
            },
            onDismiss = {
                onClearError()
                showChangePinDialog = false
            }
        )
    }

    if (showDecoyPinDialog && !isDecoyVault) {
        DecoyPinDialog(
            hasDecoyPin = hasDecoyPin,
            accentColor = accentColor,
            errorMessage = vaultError,
            isBusy = isBusy,
            onClearError = onClearError,
            onSave = { currentRealPin, decoyPin ->
                onClearError()
                onSetDecoyPin(currentRealPin, decoyPin) { res ->
                    if (res is com.example.data.vault.VaultAuthResult.Success) {
                        showDecoyPinDialog = false
                    }
                }
            },
            onRemove = { currentRealPin ->
                onClearError()
                onRemoveDecoyPin(currentRealPin) { res ->
                    if (res is com.example.data.vault.VaultAuthResult.Success) {
                        showDecoyPinDialog = false
                    }
                }
            },
            onDismiss = {
                onClearError()
                showDecoyPinDialog = false
            }
        )
    }

    actionItem?.let { item ->
        VaultItemActionSheet(
            item = item,
            onRestore = {
                actionItem = null
                onRestoreVaultVideo(item)
            },
            onDelete = {
                actionItem = null
                confirmSingleDelete = item
            },
            onDismiss = { actionItem = null }
        )
    }

    confirmSingleDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { confirmSingleDelete = null },
            containerColor = palette.surfaceElevated,
            title = { Text("Delete", fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, color = palette.inkPrimary) },
            text = {
                Text(
                    "1 file will be permanently deleted from Private Vault.",
                    fontFamily = InterFamily,
                    fontSize = 13.5.sp,
                    color = palette.inkSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = item
                    confirmSingleDelete = null
                    onDeleteVaultVideo(target)
                }) {
                    Text("Delete", fontFamily = InterFamily, fontWeight = FontWeight.Bold, color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSingleDelete = null }) {
                    Text("Cancel", fontFamily = InterFamily, color = palette.inkSecondary)
                }
            }
        )
    }

    if (confirmBulkDelete) {
        AlertDialog(
            onDismissRequest = { confirmBulkDelete = false },
            containerColor = palette.surfaceElevated,
            title = { Text("Delete Permanently?", fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, color = palette.inkPrimary) },
            text = {
                Text(
                    "Permanently erase ${selectedIds.size} encrypted video(s) from the Vault? This cannot be undone.",
                    fontFamily = InterFamily,
                    fontSize = 13.5.sp,
                    color = palette.inkSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val targets = vaultVideos.filter { it.id in selectedIds }
                    selectedIds = emptySet()
                    confirmBulkDelete = false
                    onDeleteVaultVideos(targets)
                }) {
                    Text("Delete", fontFamily = InterFamily, fontWeight = FontWeight.Bold, color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmBulkDelete = false }) {
                    Text("Cancel", fontFamily = InterFamily, color = palette.inkSecondary)
                }
            }
        )
    }
}

@Composable
private fun VaultItemActionSheet(
    item: VaultVideoEntity,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    val meta = remember(item.durationMs, item.sizeBytes) {
        buildList {
            if (item.durationMs > 0L) add(formatDurationMs(item.durationMs))
            if (item.sizeBytes > 0L) add(formatFileSize(item.sizeBytes))
            add("Encrypted")
        }.joinToString(" · ")
    }

    NexaBottomSheetDialog(
        sheetBackground = palette.surfaceElevated,
        isDark = palette.isDark,
        onDismiss = onDismiss,
        cornerRadius = 26.dp,
        maxWidth = 480.dp,
        horizontalPadding = 20.dp,
        topPadding = 12.dp,
        bottomPadding = 6.dp,
        bottomInsetExtra = 4.dp,
        testTag = "vault_item_action_sheet"
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 12.dp)
                .width(40.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(palette.toggleOff)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp)
                .padding(bottom = 10.dp)
        ) {
            Text(
                text = item.title,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (meta.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = meta,
                    fontFamily = InterFamily,
                    fontSize = 12.sp,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        HorizontalDivider(color = palette.lineSubtle, thickness = 0.8.dp)
        Spacer(modifier = Modifier.height(6.dp))

        VaultSheetActionRow(Icons.Rounded.LockOpen, "Unlock & Restore", palette.inkSilver, palette.inkSilver, onRestore)
        VaultSheetActionRow(Icons.Rounded.DeleteForever, "Delete Permanently", palette.danger, palette.danger, onDelete)
    }
}

@Composable
private fun VaultSheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    labelColor: Color,
    iconTint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            fontFamily = InterFamily,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun VaultSortSheet(
    currentOrder: SortOrder,
    accentColor: Color,
    onSelect: (SortOrder) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    val sheetBg = if (palette.isDark) Color(0xFF16181B) else palette.surfaceElevated
    val handleBg = if (palette.isDark) Color(0xFF3A3E46) else palette.borderPopover
    val ringOff = if (palette.isDark) Color(0xFF3E434C) else palette.borderPopover
    val dividerColor = if (palette.isDark) Color(0xFF22252B) else palette.lineSubtle
    val checkInk = onAccentColor(accentColor)

    NexaBottomSheetDialog(
        sheetBackground = sheetBg,
        isDark = palette.isDark,
        onDismiss = onDismiss,
        scrimAlpha = 0.70f,
        cornerRadius = 24.dp,
        horizontalPadding = 16.dp,
        topPadding = 10.dp,
        bottomPadding = 8.dp,
        bottomInsetExtra = 6.dp,
        testTag = "vault_sort_sheet"
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .width(40.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(handleBg)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Sort Vault",
            fontFamily = InterFamily,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = palette.inkPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = dividerColor, thickness = 1.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
        ) {
            val entries = SortOrder.entries
            entries.forEachIndexed { idx, order ->
                val selected = order == currentOrder
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelect(order)
                            onDismiss()
                        }
                        .padding(horizontal = 4.dp, vertical = 14.dp)
                        .testTag("vault_sort_sheet_option_$idx"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = order.label,
                        fontFamily = InterFamily,
                        fontSize = 14.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) palette.inkPrimary else palette.inkSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(if (selected) accentColor else Color.Transparent)
                            .then(
                                if (selected) Modifier
                                else Modifier.border(2.dp, ringOff, CircleShape)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = checkInk,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
                if (idx < entries.lastIndex) {
                    HorizontalDivider(
                        color = if (palette.isDark) Color(0xFF1E2025) else palette.lineSubtle,
                        thickness = 0.75.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun RecoveryKeyDialog(
    accentColor: Color,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    var secret by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        title = { Text("Update Recovery Key", fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, color = palette.inkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Used to reset your Vault PIN if forgotten. Minimum 4 characters.",
                    fontFamily = InterFamily,
                    fontSize = 12.5.sp,
                    color = palette.inkSecondary
                )
                OutlinedTextField(
                    value = secret,
                    onValueChange = {
                        secret = it
                        err = null
                    },
                    label = { Text("New recovery key", fontFamily = InterFamily) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = palette.borderPopover,
                        focusedTextColor = palette.inkPrimary,
                        unfocusedTextColor = palette.inkPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                val currentErr = err
                if (!currentErr.isNullOrBlank()) {
                    Text(currentErr, fontFamily = InterFamily, fontSize = 12.sp, color = palette.danger)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val clean = secret.trim()
                if (clean.length < PrivateVaultManager.MIN_RECOVERY_LENGTH) {
                    err = "Recovery key must be at least 4 characters."
                } else {
                    onSave(clean)
                }
            }) {
                Text("Save", fontFamily = InterFamily, fontWeight = FontWeight.Bold, color = accentColor)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", fontFamily = InterFamily, color = palette.inkSecondary)
            }
        }
    )
}

@Composable
private fun ChangePinDialog(
    accentColor: Color,
    errorMessage: String?,
    isBusy: Boolean,
    onClearError: () -> Unit,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val displayError = localError ?: errorMessage

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        title = { Text("Change Vault PIN", fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, color = palette.inkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = oldPin,
                    onValueChange = {
                        if (it.length <= 4 && it.all(Char::isDigit)) {
                            oldPin = it
                            localError = null
                            onClearError()
                        }
                    },
                    label = { Text("Current 4-digit PIN", fontFamily = InterFamily) },
                    singleLine = true,
                    isError = !displayError.isNullOrBlank(),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = palette.borderPopover,
                        focusedTextColor = palette.inkPrimary,
                        unfocusedTextColor = palette.inkPrimary
                    )
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        if (it.length <= 4 && it.all(Char::isDigit)) {
                            newPin = it
                            localError = null
                            onClearError()
                        }
                    },
                    label = { Text("New 4-digit PIN", fontFamily = InterFamily) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = palette.borderPopover,
                        focusedTextColor = palette.inkPrimary,
                        unfocusedTextColor = palette.inkPrimary
                    )
                )
                if (!displayError.isNullOrBlank()) {
                    Text(displayError, fontFamily = InterFamily, fontSize = 12.sp, color = palette.danger)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isBusy,
                onClick = {
                    when {
                        oldPin.length != 4 -> localError = "Enter your 4-digit current PIN."
                        newPin.length != 4 -> localError = "New PIN must be exactly 4 digits."
                        oldPin == newPin -> localError = "New PIN must be different from current PIN."
                        else -> onSave(oldPin, newPin)
                    }
                }
            ) {
                Text("Save PIN", fontFamily = InterFamily, fontWeight = FontWeight.Bold, color = accentColor)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", fontFamily = InterFamily, color = palette.inkSecondary)
            }
        }
    )
}

@Composable
private fun DecoyPinDialog(
    hasDecoyPin: Boolean,
    accentColor: Color,
    errorMessage: String?,
    isBusy: Boolean,
    onClearError: () -> Unit,
    onSave: (String, String) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    var realPin by remember { mutableStateOf("") }
    var decoyPin by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val displayError = localError ?: errorMessage

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        title = {
            Text(
                text = if (hasDecoyPin) "Manage Decoy PIN" else "Set Decoy PIN",
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                color = palette.inkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Entering this PIN opens an empty vault without revealing your hidden videos.",
                    fontFamily = InterFamily,
                    fontSize = 12.5.sp,
                    color = palette.inkSecondary
                )
                OutlinedTextField(
                    value = realPin,
                    onValueChange = {
                        if (it.length <= 4 && it.all(Char::isDigit)) {
                            realPin = it
                            localError = null
                            onClearError()
                        }
                    },
                    label = { Text("Current Vault PIN", fontFamily = InterFamily) },
                    singleLine = true,
                    isError = !displayError.isNullOrBlank(),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = palette.borderPopover,
                        focusedTextColor = palette.inkPrimary,
                        unfocusedTextColor = palette.inkPrimary
                    )
                )
                OutlinedTextField(
                    value = decoyPin,
                    onValueChange = {
                        if (it.length <= 4 && it.all(Char::isDigit)) {
                            decoyPin = it
                            localError = null
                            onClearError()
                        }
                    },
                    label = { Text(if (hasDecoyPin) "New Decoy PIN (optional to remove)" else "4-digit Decoy PIN", fontFamily = InterFamily) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = palette.borderPopover,
                        focusedTextColor = palette.inkPrimary,
                        unfocusedTextColor = palette.inkPrimary
                    )
                )
                if (!displayError.isNullOrBlank()) {
                    Text(displayError, fontFamily = InterFamily, fontSize = 12.sp, color = palette.danger)
                }
                if (hasDecoyPin) {
                    TextButton(
                        enabled = !isBusy,
                        onClick = {
                            if (realPin.length != 4) {
                                localError = "Enter your 4-digit Vault PIN to remove."
                            } else {
                                onRemove(realPin)
                            }
                        },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text("Remove Decoy PIN", fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, color = palette.danger)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isBusy,
                onClick = {
                    when {
                        realPin.length != 4 -> localError = "Enter your current 4-digit Vault PIN."
                        decoyPin.length != 4 -> localError = "Decoy PIN must be exactly 4 digits."
                        realPin == decoyPin -> localError = "Decoy PIN must be different from your Vault PIN."
                        else -> onSave(realPin, decoyPin)
                    }
                }
            ) {
                Text("Save Decoy PIN", fontFamily = InterFamily, fontWeight = FontWeight.Bold, color = accentColor)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", fontFamily = InterFamily, color = palette.inkSecondary)
            }
        }
    )
}
