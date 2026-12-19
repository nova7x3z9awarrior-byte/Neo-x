package com.example.ui.screens.vault

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.VaultVideoEntity
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceElevated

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
    onChangePin: (String, String, (Boolean) -> Unit) -> Unit,
    onLockVault: () -> Unit,
    onImportPickedVideos: (List<Uri>) -> Unit,
    onPlayVaultVideo: (VaultVideoEntity) -> Unit,
    onRestoreVaultVideo: (VaultVideoEntity) -> Unit,
    onDeleteVaultVideo: (VaultVideoEntity) -> Unit,
    onClearError: () -> Unit,
    onSuppressNextAutoLock: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var showChangePinDialog by remember { mutableStateOf(false) }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) onImportPickedVideos(uris)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(horizontal = 18.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))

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
                        onSuppressNextAutoLock()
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
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(color = accentColor, strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text("Encrypting / decrypting securely...", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
            }
        }

        if (!isVaultLocked && hasVaultPin && !vaultError.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceElevated)
                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = vaultError,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClearError) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss message",
                        tint = InkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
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
        } else if (vaultVideos.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = accentColor, modifier = Modifier.size(48.dp))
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
                            onSuppressNextAutoLock()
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
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val displayError = localError ?: errorMessage

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = { Text("Change Vault PIN", color = InkPrimary) },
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
                    label = { Text("Current 4-digit PIN") },
                    singleLine = true,
                    isError = !displayError.isNullOrBlank()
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
                    label = { Text("New 4-digit PIN") },
                    singleLine = true
                )
                if (!displayError.isNullOrBlank()) {
                    Text(
                        text = displayError,
                        style = MaterialTheme.typography.bodySmall,
                        color = SignalCoral
                    )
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
                Text("Save PIN", color = accentColor)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = InkSecondary)
            }
        }
    )
}
