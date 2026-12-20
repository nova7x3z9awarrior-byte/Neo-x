package com.example.ui.screens.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.vault.PrivateVaultManager
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.onAccentColor
import kotlinx.coroutines.delay

@Composable
internal fun VaultPinGate(
    isSetupMode: Boolean,
    errorMessage: String?,
    lockoutRemainingMs: Long,
    biometricEnabled: Boolean,
    biometricAvailable: Boolean,
    accentColor: Color,
    onSetupComplete: (pin: String, recoverySecret: String) -> Unit,
    onUnlockPin: (String) -> Unit,
    onTriggerBiometricUnlock: () -> Unit,
    onResetPinWithRecovery: (recoverySecret: String, newPin: String, onDone: (Boolean) -> Unit) -> Unit,
    onTriggerBiometricForgotReset: (newPin: String, onDone: (Boolean) -> Unit) -> Unit,
    onLockoutExpired: () -> Unit,
    onDigitTyped: () -> Unit
) {
    val palette = NexaTheme.colors
    var enteredPin by remember(isSetupMode) { mutableStateOf("") }
    var setupRecoveryStep by remember(isSetupMode) { mutableStateOf(false) }
    var recoveryInput by remember { mutableStateOf("") }
    var recoveryLocalError by remember { mutableStateOf<String?>(null) }
    var showForgotDialog by remember { mutableStateOf(false) }

    // Live 500ms lockout countdown
    var liveLockoutMs by remember(lockoutRemainingMs) { mutableLongStateOf(lockoutRemainingMs) }
    LaunchedEffect(lockoutRemainingMs) {
        liveLockoutMs = lockoutRemainingMs
        while (liveLockoutMs > 0L) {
            delay(500L)
            liveLockoutMs = (liveLockoutMs - 500L).coerceAtLeast(0L)
            if (liveLockoutMs == 0L) onLockoutExpired()
        }
    }
    val isLockedOut = liveLockoutMs > 0L
    val lockoutSeconds = ((liveLockoutMs + 999L) / 1000L).toInt().coerceAtLeast(0)

    LaunchedEffect(errorMessage) {
        if (!errorMessage.isNullOrBlank() && !isSetupMode && enteredPin.length == PrivateVaultManager.PIN_LENGTH) {
            enteredPin = ""
        }
    }

    if (isSetupMode && setupRecoveryStep) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Set Recovery Key",
                fontFamily = InterFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = palette.inkPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Required in case you forget your Vault PIN. Stored securely using salted PBKDF2 hashing.",
                fontFamily = InterFamily,
                fontSize = 13.sp,
                color = palette.inkSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedTextField(
                value = recoveryInput,
                onValueChange = {
                    recoveryInput = it
                    recoveryLocalError = null
                },
                label = { Text("Recovery key (min 4 characters)", fontFamily = InterFamily) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = palette.borderPopover,
                    focusedTextColor = palette.inkPrimary,
                    unfocusedTextColor = palette.inkPrimary,
                    focusedLabelColor = accentColor,
                    unfocusedLabelColor = palette.inkSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_recovery_setup_input")
            )
            if (!recoveryLocalError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = recoveryLocalError!!,
                    fontFamily = InterFamily,
                    fontSize = 12.5.sp,
                    color = palette.danger
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor)
                    .clickable {
                        val clean = recoveryInput.trim()
                        if (clean.length < PrivateVaultManager.MIN_RECOVERY_LENGTH) {
                            recoveryLocalError = "Recovery key must be at least 4 characters."
                        } else {
                            onSetupComplete(enteredPin, clean)
                        }
                    }
                    .testTag("vault_recovery_confirm_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Create Vault",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    color = onAccentColor(accentColor)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            TextButton(onClick = {
                setupRecoveryStep = false
                enteredPin = ""
            }) {
                Text("Back to PIN", fontFamily = InterFamily, color = palette.inkSecondary)
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(palette.accentSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isSetupMode) Icons.Rounded.Shield else Icons.Rounded.Lock,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(30.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (isSetupMode) "Create 4-Digit Vault PIN" else "Enter Vault PIN",
            fontFamily = InterFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 21.sp,
            color = palette.inkPrimary
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (isSetupMode) {
                "Next, you'll set a mandatory recovery key"
            } else if (isLockedOut) {
                "Too many attempts • Locked for ${lockoutSeconds}s"
            } else {
                "AES-256-CTR encrypted private storage"
            },
            fontFamily = InterFamily,
            fontSize = 12.5.sp,
            color = if (isLockedOut) palette.danger else palette.inkSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(22.dp))

        // 4 PIN boxes: 14dp rounded pillBg, 2dp accent stroke on active box vs 1dp borderPopover idle, "|" cursor in accent
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(PrivateVaultManager.PIN_LENGTH) { idx ->
                val filled = idx < enteredPin.length
                val isActive = idx == enteredPin.length && !isLockedOut
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.pillBg)
                        .border(
                            width = if (isActive) 2.dp else 1.dp,
                            color = if (isActive) accentColor else palette.borderPopover,
                            shape = RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        filled -> Text(
                            text = "•",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            color = palette.inkPrimary
                        )
                        isActive -> Text(
                            text = "|",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = accentColor
                        )
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank() && !isLockedOut) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = errorMessage,
                fontFamily = InterFamily,
                fontSize = 12.5.sp,
                color = palette.danger,
                textAlign = TextAlign.Center
            )
        } else {
            Spacer(modifier = Modifier.height(26.dp))
        }

        val keypadRows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf(if (!isSetupMode && biometricEnabled && biometricAvailable) "BIO" else "", "0", "DEL")
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            keypadRows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { key ->
                        when (key) {
                            "" -> Spacer(modifier = Modifier.size(68.dp, 54.dp))
                            "BIO" -> Box(
                                modifier = Modifier
                                    .size(68.dp, 54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.accentSoft)
                                    .clickable { onTriggerBiometricUnlock() }
                                    .testTag("vault_biometric_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Fingerprint,
                                    contentDescription = "Unlock with biometric",
                                    tint = accentColor,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            "DEL" -> Box(
                                modifier = Modifier
                                    .size(68.dp, 54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.pillBg)
                                    .clickable(enabled = !isLockedOut) {
                                        if (enteredPin.isNotEmpty()) {
                                            enteredPin = enteredPin.dropLast(1)
                                            onDigitTyped()
                                        }
                                    }
                                    .testTag("vault_key_del"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                    contentDescription = "Backspace",
                                    tint = palette.inkPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            else -> Box(
                                modifier = Modifier
                                    .size(68.dp, 54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.pillBg)
                                    .border(1.dp, palette.lineSubtle, RoundedCornerShape(14.dp))
                                    .clickable(enabled = !isLockedOut) {
                                        if (enteredPin.length < PrivateVaultManager.PIN_LENGTH) {
                                            onDigitTyped()
                                            enteredPin += key
                                            if (enteredPin.length == PrivateVaultManager.PIN_LENGTH) {
                                                if (isSetupMode) {
                                                    setupRecoveryStep = true
                                                } else {
                                                    onUnlockPin(enteredPin)
                                                }
                                            }
                                        }
                                    }
                                    .testTag("vault_key_$key"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = key,
                                    fontFamily = InterFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 21.sp,
                                    color = if (isLockedOut) palette.inkSecondary.copy(alpha = 0.4f) else palette.inkPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!isSetupMode) {
            Spacer(modifier = Modifier.height(14.dp))
            TextButton(
                onClick = { showForgotDialog = true },
                modifier = Modifier.testTag("vault_forgot_pin_button")
            ) {
                Text(
                    text = "Forgot PIN?",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    color = accentColor
                )
            }
        }
    }

    if (showForgotDialog) {
        ForgotPinDialog(
            biometricAvailable = biometricEnabled && biometricAvailable,
            accentColor = accentColor,
            onResetWithRecovery = { secret, newPin, onDone ->
                onResetPinWithRecovery(secret, newPin) { ok ->
                    if (ok) showForgotDialog = false
                    onDone(ok)
                }
            },
            onResetWithBiometric = { newPin, onDone ->
                onTriggerBiometricForgotReset(newPin) { ok ->
                    if (ok) showForgotDialog = false
                    onDone(ok)
                }
            },
            onDismiss = { showForgotDialog = false }
        )
    }
}

@Composable
private fun ForgotPinDialog(
    biometricAvailable: Boolean,
    accentColor: Color,
    onResetWithRecovery: (String, String, (Boolean) -> Unit) -> Unit,
    onResetWithBiometric: (String, (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    var recoveryKey by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        title = {
            Text(
                "Reset Vault PIN",
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                color = palette.inkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter your recovery key and a new 4-digit PIN" +
                        if (biometricAvailable) ", or verify with biometric." else ".",
                    fontFamily = InterFamily,
                    fontSize = 12.5.sp,
                    color = palette.inkSecondary
                )
                OutlinedTextField(
                    value = recoveryKey,
                    onValueChange = {
                        recoveryKey = it
                        localError = null
                    },
                    label = { Text("Recovery key", fontFamily = InterFamily) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = palette.borderPopover,
                        focusedTextColor = palette.inkPrimary,
                        unfocusedTextColor = palette.inkPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        if (it.length <= 4 && it.all(Char::isDigit)) {
                            newPin = it
                            localError = null
                        }
                    },
                    label = { Text("New 4-digit PIN", fontFamily = InterFamily) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = palette.borderPopover,
                        focusedTextColor = palette.inkPrimary,
                        unfocusedTextColor = palette.inkPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (biometricAvailable) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accentSoft)
                            .clickable {
                                if (newPin.length != 4) {
                                    localError = "Enter your new 4-digit PIN first."
                                } else {
                                    onResetWithBiometric(newPin) { ok ->
                                        if (!ok) localError = "Biometric verification failed."
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Reset with Biometric",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = accentColor
                        )
                    }
                }
                if (!localError.isNullOrBlank()) {
                    Text(localError!!, fontFamily = InterFamily, fontSize = 12.sp, color = palette.danger)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    recoveryKey.trim().length < 4 -> localError = "Enter your recovery key (4+ chars)."
                    newPin.length != 4 -> localError = "New PIN must be exactly 4 digits."
                    else -> onResetWithRecovery(recoveryKey.trim(), newPin) { ok ->
                        if (!ok) localError = "Recovery key did not match."
                    }
                }
            }) {
                Text("Reset PIN", fontFamily = InterFamily, fontWeight = FontWeight.Bold, color = accentColor)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", fontFamily = InterFamily, color = palette.inkSecondary)
            }
        }
    )
}
