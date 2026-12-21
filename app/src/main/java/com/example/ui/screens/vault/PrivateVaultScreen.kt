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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.material.icons.rounded.SelectAll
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
import com.example.data.local.VaultVideoEntity
import com.example.data.local.VideoEntity
import com.example.data.vault.BiometricHelper
import com.example.data.vault.PrivateVaultManager
import com.example.player.SortOrder
import com.example.ui.components.NexaBottomSheetDialog
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaPillSwitch
import com.example.ui.theme.NexaSelectionCheckbox
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.onAccentColor
import com.example.utils.formatDurationMs
import com.example.utils.formatFileSize

@Composable
fun PrivateVaultScreen(
    hasVaultPin: Boolean,
    isVaultLocked: Boolean,
    vaultBiometricEnabled: Boolean,
    hasRecoverySecret: Boolean,
    vaultSortOrder: SortOrder,
    vaultSearchQuery: String,
    lockoutRemainingMs: Long,
    vaultVideos: List<VaultVideoEntity>,
    libraryVideos: List<VideoEntity> = emptyList(),
    isBusy: Boolean,
    vaultError: String?,
    accentColor: Color,
    loadThumbnail: suspend (VaultVideoEntity) -> Bitmap?,
    onSetupPin: (String, String?) -> Unit,
    onUnlockPin: (String) -> Unit,
    onUnlockWithBiometric: () -> Unit,
    onChangePin: (String, String, (Boolean) -> Unit) -> Unit,
    onUpdateRecoverySecret: (String, (Boolean) -> Unit) -> Unit,
    onResetPinWithRecovery: (String, String, (Boolean) -> Unit) -> Unit,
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
    var showAddOptionsSheet by remember { mutableStateOf(false) }
    var showLibraryPickerSheet by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showRecoveryKeyDialog by remember { mutableStateOf(false) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var autoPromptedBio by remember { mutableStateOf(false) }

    when {
        actionItem != null -> BackHandler { actionItem = null }
        showLibraryPickerSheet -> BackHandler { showLibraryPickerSheet = false }
        showAddOptionsSheet -> BackHandler { showAddOptionsSheet = false }
        showSortSheet -> BackHandler { showSortSheet = false }
        isSelectionMode -> BackHandler { selectedIds = emptySet() }
        searchExpanded -> BackHandler {
            searchExpanded = false
            onSearchQueryChange("")
        }
        else -> BackHandler { onBack() }
    }

    // Auto-prompt biometric when opening locked Vault with biometric enabled
    LaunchedEffect(hasVaultPin, isVaultLocked, vaultBiometricEnabled, biometricAvailable) {
        onRefreshLockout()
        if (hasVaultPin && isVaultLocked && vaultBiometricEnabled && biometricAvailable && !autoPromptedBio) {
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
        if (!isVaultLocked) {
            autoPromptedBio = false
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
                        if (selActive) selectedIds = emptySet() else onBack()
                    },
                    modifier = Modifier.testTag(if (selActive) "vault_clear_selection" else "vault_back_button")
                ) {
                    Icon(
                        imageVector = if (selActive) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = if (selActive) "Clear selection" else "Back",
                        tint = palette.inkPrimary
                    )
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
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search vault",
                                tint = if (searchExpanded) accentColor else palette.inkPrimary
                            )
                        }
                        IconButton(
                            onClick = { showInfoDialog = true },
                            modifier = Modifier.testTag("vault_info_button")
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = "Vault settings", tint = palette.inkPrimary)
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
                        Icon(Icons.Rounded.Search, contentDescription = "Search vault", tint = palette.inkSecondary, modifier = Modifier.size(18.dp))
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
                        Icon(
                            imageVector = Icons.Rounded.SelectAll,
                            contentDescription = "Select all",
                            tint = if (allSelected) accentColor else palette.inkPrimary,
                            modifier = Modifier.size(18.dp)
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

        // + FAB matching Zynk 52dp size/position with KinoX accent theme
        if (!isVaultLocked && hasVaultPin && !isSelectionMode && !showSortSheet && !showAddOptionsSheet && !showLibraryPickerSheet && actionItem == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(end = 20.dp, bottom = 20.dp)
                    .shadow(6.dp, RoundedCornerShape(16.dp))
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accentColor)
                    .clickable { showAddOptionsSheet = true }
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

        // Add Options Bottom Sheet
        if (showAddOptionsSheet) {
            VaultAddOptionsSheet(
                libraryCount = libraryVideos.size,
                accentColor = accentColor,
                onPickLibrary = {
                    showAddOptionsSheet = false
                    showLibraryPickerSheet = true
                },
                onPickGallery = {
                    showAddOptionsSheet = false
                    launchVideoPicker()
                },
                onDismiss = { showAddOptionsSheet = false }
            )
        }

        // In-App KinoX Library Picker Bottom Sheet
        if (showLibraryPickerSheet) {
            VaultLibraryPickerSheet(
                videos = libraryVideos,
                accentColor = accentColor,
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

    if (showInfoDialog) {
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

    actionItem?.let { item ->
        VaultItemActionSheet(
            item = item,
            accentColor = accentColor,
            onPlay = {
                actionItem = null
                onPlayVaultVideo(item)
            },
            onPlayInBackground = {
                actionItem = null
                onPlayVaultVideoBackground(item)
            },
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
    accentColor: Color,
    onPlay: () -> Unit,
    onPlayInBackground: () -> Unit,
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
        bottomInsetExtra = 6.dp,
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

        VaultSheetActionRow(Icons.Rounded.PlayArrow, "Play", palette.inkPrimary, accentColor, onPlay)
        VaultSheetActionRow(Icons.Rounded.Headphones, "Play in background", palette.inkSilver, palette.inkSilver, onPlayInBackground)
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
    val backdropInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.48f))
                .clickable(interactionSource = backdropInteraction, indication = null, onClick = onDismiss)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    .background(palette.surfaceElevated)
                    .clickable(interactionSource = sheetInteraction, indication = null, onClick = {})
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 24.dp, vertical = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 14.dp)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(palette.lineSubtle)
                )
                Text(
                    text = "Sort Vault",
                    fontFamily = InterFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                SortOrder.entries.forEach { order ->
                    val selected = order == currentOrder
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) palette.accentSoft else Color.Transparent)
                            .clickable { onSelect(order) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .border(2.dp, if (selected) accentColor else palette.inkSecondary.copy(alpha = 0.6f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(accentColor))
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = order.label,
                            fontFamily = InterFamily,
                            fontSize = 14.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) accentColor else palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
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
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = palette.borderPopover,
                        focusedTextColor = palette.inkPrimary,
                        unfocusedTextColor = palette.inkPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!err.isNullOrBlank()) {
                    Text(err!!, fontFamily = InterFamily, fontSize = 12.sp, color = palette.danger)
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
private fun VaultAddOptionsSheet(
    libraryCount: Int,
    accentColor: Color,
    onPickLibrary: () -> Unit,
    onPickGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    val backdropInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.52f))
                .clickable(interactionSource = backdropInteraction, indication = null, onClick = onDismiss)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    .background(palette.surfaceElevated)
                    .clickable(interactionSource = sheetInteraction, indication = null, onClick = {})
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 14.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(palette.lineSubtle)
            )
            Text(
                text = "Add to Private Vault",
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.5.sp,
                color = palette.inkPrimary,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.pillBg)
                    .border(1.dp, palette.borderPopover, RoundedCornerShape(14.dp))
                    .clickable(onClick = onPickLibrary)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("vault_add_from_library"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = accentColor, modifier = Modifier.size(19.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Import from KinoX Library",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "$libraryCount video${if (libraryCount == 1) "" else "s"} available • encrypt & move",
                        fontFamily = InterFamily,
                        fontSize = 12.sp,
                        color = palette.inkSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.pillBg)
                    .border(1.dp, palette.borderPopover, RoundedCornerShape(14.dp))
                    .clickable(onClick = onPickGallery)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("vault_add_from_gallery"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surfaceHover),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = palette.inkPrimary, modifier = Modifier.size(19.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pick from Device Gallery",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "Copies encrypted video into Vault (original stays in Gallery)",
                        fontFamily = InterFamily,
                        fontSize = 12.sp,
                        color = palette.inkSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
    }
}

@Composable
private fun VaultLibraryPickerSheet(
    videos: List<VideoEntity>,
    accentColor: Color,
    onConfirm: (List<VideoEntity>) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    val backdropInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }
    var search by remember { mutableStateOf("") }
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }

    val filtered = remember(videos, search) {
        val q = search.trim()
        if (q.isEmpty()) videos else videos.filter { it.title.contains(q, ignoreCase = true) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable(interactionSource = backdropInteraction, indication = null, onClick = onDismiss)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    .background(palette.surfaceElevated)
                    .clickable(interactionSource = sheetInteraction, indication = null, onClick = {})
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 12.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(palette.lineSubtle)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Select Videos (${selectedUris.size})",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.5.sp,
                    color = palette.inkPrimary
                )
                TextButton(onClick = onDismiss) {
                    Text("Cancel", fontFamily = InterFamily, color = palette.inkSecondary)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.pillBg)
                    .border(1.dp, palette.borderPopover, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.inkSecondary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (search.isEmpty()) {
                        Text("Search library videos...", fontFamily = InterFamily, fontSize = 13.sp, color = palette.inkSecondary)
                    }
                    BasicTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        cursorBrush = SolidColor(accentColor),
                        textStyle = TextStyle(fontFamily = InterFamily, fontSize = 13.sp, color = palette.inkPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (videos.isEmpty()) "No library videos available" else "No matching videos",
                        fontFamily = InterFamily,
                        fontSize = 13.5.sp,
                        color = palette.inkSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filtered, key = { it.uri }) { video ->
                        val checked = video.uri in selectedUris
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (checked) palette.accentSoft else Color.Transparent)
                                .clickable {
                                    selectedUris = if (checked) selectedUris - video.uri else selectedUris + video.uri
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NexaSelectionCheckbox(
                                isSelected = checked,
                                accentColor = accentColor
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Icon(
                                imageVector = Icons.Rounded.VideoFile,
                                contentDescription = null,
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = video.title,
                                    fontFamily = InterFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.5.sp,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val dur = if (video.durationMs > 0L) formatDurationMs(video.durationMs) else ""
                                val sz = if (video.sizeBytes > 0L) formatFileSize(video.sizeBytes) else ""
                                val meta = listOf(dur, sz).filter { it.isNotEmpty() }.joinToString(" · ")
                                if (meta.isNotEmpty()) {
                                    Text(
                                        text = meta,
                                        fontFamily = InterFamily,
                                        fontSize = 11.5.sp,
                                        color = palette.inkSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selectedUris.isNotEmpty()) accentColor else palette.pillBg)
                    .clickable(enabled = selectedUris.isNotEmpty()) {
                        onConfirm(videos.filter { it.uri in selectedUris })
                    }
                    .testTag("vault_library_import_confirm"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (selectedUris.isEmpty()) "Select videos to move" else "Move ${selectedUris.size} to Vault",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = if (selectedUris.isNotEmpty()) onAccentColor(accentColor) else palette.inkSecondary
                )
            }
        }
    }
    }
}

