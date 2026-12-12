package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.VaultVideoEntity
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.SurfaceElevated
import com.example.utils.formatDurationMs
import com.example.utils.formatFileSize

@Composable
fun PrivateVaultScreen(
    hasVaultPin: Boolean,
    isVaultLocked: Boolean,
    vaultVideos: List<VaultVideoEntity>,
    isBusy: Boolean,
    vaultError: String?,
    accentColor: Color,
    loadThumbnail: suspend (VaultVideoEntity) -> Bitmap?,
    onSetupPin: (String) -> Unit,
    onUnlockPin: (String) -> Unit,
    onChangePin: (String, String) -> Unit,
    onLockVault: () -> Unit,
    onImportPickedVideos: (List<Uri>) -> Unit,
    onPlayVaultVideo: (VaultVideoEntity) -> Unit,
    onRestoreVaultVideo: (VaultVideoEntity) -> Unit,
    onDeleteVaultVideo: (VaultVideoEntity) -> Unit,
    onClearError: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var showChangePinDialog by remember { mutableStateOf(false) }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportPickedVideos(uris)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(horizontal = 18.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("vault_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = InkPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Private Vault",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary
                )
                Text(
                    text = if (isVaultLocked) "AES-256-GCM ENCRYPTED" else "${vaultVideos.size} SECURE VIDEOS",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = accentColor
                )
            }
            if (!isVaultLocked && hasVaultPin) {
                IconButton(
                    onClick = {
                        mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    modifier = Modifier.testTag("vault_add_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Import videos to vault", tint = accentColor)
                }
                IconButton(
                    onClick = { showChangePinDialog = true },
                    modifier = Modifier.testTag("vault_change_pin_button")
                ) {
                    Icon(Icons.Rounded.LockReset, contentDescription = "Change PIN", tint = InkPrimary)
                }
                IconButton(
                    onClick = onLockVault,
                    modifier = Modifier.testTag("vault_lock_now_button")
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Lock Vault", tint = SignalCoral)
                }
            }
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
                Text("Encrypting / decrypting securely...", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
            }
        }

        if (!hasVaultPin || isVaultLocked) {
            VaultPinGate(
                isSetupMode = !hasVaultPin,
                errorMessage = vaultError,
                accentColor = accentColor,
                onSubmitPin = { pin ->
                    onClearError()
                    if (!hasVaultPin) onSetupPin(pin) else onUnlockPin(pin)
                },
                onDigitTyped = onClearError
            )
        } else {
            if (vaultVideos.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Vault Is Empty",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Import videos with + or move any video from your library into the AES-256-GCM encrypted vault.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(accentColor)
                            .clickable {
                                mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = InkOnAccent)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Import Videos", style = MaterialTheme.typography.labelLarge, color = InkOnAccent)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(vaultVideos, key = { it.id }, contentType = { "vault_video" }) { item ->
                        VaultVideoRow(
                            item = item,
                            accentColor = accentColor,
                            loadThumbnail = loadThumbnail,
                            onPlay = { onPlayVaultVideo(item) },
                            onRestore = { onRestoreVaultVideo(item) },
                            onDelete = { onDeleteVaultVideo(item) }
                        )
                        HorizontalDivider(color = SurfaceBorder.copy(alpha = 0.4f), thickness = 0.6.dp)
                    }
                }
            }
        }
    }

    if (showChangePinDialog) {
        var oldPin by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            containerColor = SurfaceElevated,
            title = { Text("Change Vault PIN", color = InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = oldPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) oldPin = it },
                        label = { Text("Current PIN") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                        label = { Text("New PIN (4–6 digits)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (oldPin.length >= 4 && newPin.length >= 4) {
                            onChangePin(oldPin, newPin)
                            showChangePinDialog = false
                        }
                    }
                ) {
                    Text("Save PIN", color = accentColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) {
                    Text("Cancel", color = InkSecondary)
                }
            }
        )
    }
}

@Composable
private fun VaultPinGate(
    isSetupMode: Boolean,
    errorMessage: String?,
    accentColor: Color,
    onSubmitPin: (String) -> Unit,
    onDigitTyped: () -> Unit
) {
    var enteredPin by remember { mutableStateOf("") }
    var firstStepPin by remember { mutableStateOf<String?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    val activeError = localError ?: errorMessage
    val promptTitle = when {
        !isSetupMode -> "Enter Vault PIN"
        firstStepPin == null -> "Create Vault PIN"
        else -> "Confirm Vault PIN"
    }

    fun handleDigit(digit: String) {
        localError = null
        onDigitTyped()
        if (enteredPin.length < 4) {
            enteredPin += digit
            if (enteredPin.length == 4) {
                if (!isSetupMode) {
                    val submit = enteredPin
                    enteredPin = ""
                    onSubmitPin(submit)
                } else if (firstStepPin == null) {
                    firstStepPin = enteredPin
                    enteredPin = ""
                } else {
                    if (firstStepPin == enteredPin) {
                        val submit = enteredPin
                        firstStepPin = null
                        enteredPin = ""
                        onSubmitPin(submit)
                    } else {
                        localError = "PINs did not match. Try again."
                        firstStepPin = null
                        enteredPin = ""
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(34.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = promptTitle,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = InkPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isSetupMode) "4-digit PIN protects your encrypted videos" else "Enter your 4-digit PIN to decrypt",
            style = MaterialTheme.typography.bodyMedium,
            color = InkSecondary
        )

        Spacer(modifier = Modifier.height(22.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            repeat(4) { idx ->
                val filled = idx < enteredPin.length
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (filled) accentColor else SurfaceCarbon)
                        .border(1.5.dp, if (filled) accentColor else SurfaceBorder, CircleShape)
                )
            }
        }

        if (activeError != null) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(activeError, style = MaterialTheme.typography.labelMedium, color = SignalCoral)
        } else {
            Spacer(modifier = Modifier.height(28.dp))
        }

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", "DEL")
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    row.forEach { key ->
                        when (key) {
                            "" -> Spacer(modifier = Modifier.size(66.dp))
                            "DEL" -> Box(
                                modifier = Modifier
                                    .size(66.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (enteredPin.isNotEmpty()) {
                                            enteredPin = enteredPin.dropLast(1)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Delete", tint = InkSecondary)
                            }
                            else -> Box(
                                modifier = Modifier
                                    .size(66.dp)
                                    .clip(CircleShape)
                                    .background(SurfaceCarbon)
                                    .border(1.dp, SurfaceBorder, CircleShape)
                                    .clickable { handleDigit(key) }
                                    .testTag("pin_key_$key"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = InkPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultVideoRow(
    item: VaultVideoEntity,
    accentColor: Color,
    loadThumbnail: suspend (VaultVideoEntity) -> Bitmap?,
    onPlay: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    var thumbBitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(item.id) {
        thumbBitmap = loadThumbnail(item)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(116.dp)
                .height(68.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceCarbon),
            contentAlignment = Alignment.Center
        ) {
            val bmp = thumbBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(ObsidianBg.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
            }
            if (item.durationMs > 0L) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ObsidianBg)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = formatDurationMs(item.durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = InkPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = InkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "AES-256",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = InkOnAccent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accentColor)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                if (item.sizeBytes > 0L) {
                    Text(
                        text = formatFileSize(item.sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }
            }
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Vault item options", tint = InkSecondary)
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = SurfaceElevated
            ) {
                DropdownMenuItem(
                    text = { Text("Restore out of Vault", color = InkPrimary) },
                    onClick = {
                        menuExpanded = false
                        onRestore()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Delete Permanently", color = SignalCoral) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}
