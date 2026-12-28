package com.example.ui.screens.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.vault.PrivateVaultManager
import com.example.data.vault.VaultAuthResult
import com.example.ui.theme.InterFamily
import com.example.ui.theme.NexaTheme
import com.example.ui.theme.onAccentColor
import com.example.utils.formatLockoutSeconds
import kotlinx.coroutines.delay

@Composable
internal fun VaultPinGate(
    isSetupMode: Boolean,
    errorMessage: String?,
    lockoutRemainingMs: Long,
    biometricEnabled: Boolean,
    biometricAvailable: Boolean,
    hasRecoverySecret: Boolean = true,
    accentColor: Color,
    onSetupComplete: (pin: String, recoverySecret: String?) -> Unit,
    onUnlockPin: (String) -> Unit,
    onTriggerBiometricUnlock: () -> Unit,
    onResetPinWithRecovery: (recoverySecret: String, newPin: String, onDone: (VaultAuthResult) -> Unit) -> Unit,
    onTriggerBiometricForgotReset: (newPin: String, onDone: (Boolean) -> Unit) -> Unit,
    onLockoutExpired: () -> Unit,
    onDigitTyped: () -> Unit
) {
    val palette = NexaTheme.colors
    var enteredPin by remember(isSetupMode) { mutableStateOf("") }
    var firstSetupPin by remember(isSetupMode) { mutableStateOf("") }
    // "create" -> "confirm" -> recovery dialog (with Skip + Save)
    var setupStep by remember(isSetupMode) { mutableStateOf("create") }
    var localPinError by remember(isSetupMode) { mutableStateOf<String?>(null) }
    var showRecoveryDialog by remember(isSetupMode) { mutableStateOf(false) }
    var showForgotDialog by remember { mutableStateOf(false) }
    var cursorVisible by remember { mutableStateOf(true) }

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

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

    // Blinking cursor matching Zynk VaultActivity
    LaunchedEffect(isLockedOut, showRecoveryDialog, showForgotDialog) {
        while (!isLockedOut && !showRecoveryDialog && !showForgotDialog) {
            cursorVisible = true
            delay(520L)
            cursorVisible = false
            delay(520L)
        }
    }

    // Auto-focus native numeric keyboard on entry and step changes
    LaunchedEffect(isSetupMode, setupStep, showRecoveryDialog, showForgotDialog, isLockedOut) {
        if (!showRecoveryDialog && !showForgotDialog && !isLockedOut) {
            delay(220L)
            runCatching {
                focusRequester.requestFocus()
                keyboardController?.show()
            }
        }
    }

    LaunchedEffect(errorMessage) {
        if (!errorMessage.isNullOrBlank() && !isSetupMode && enteredPin.length == PrivateVaultManager.PIN_LENGTH) {
            enteredPin = ""
        }
    }

    fun handlePinChanged(raw: String) {
        if (isLockedOut || showRecoveryDialog) return
        val digits = raw.filter(Char::isDigit).take(PrivateVaultManager.PIN_LENGTH)
        if (digits == enteredPin) return
        localPinError = null
        onDigitTyped()
        enteredPin = digits

        if (digits.length == PrivateVaultManager.PIN_LENGTH) {
            if (isSetupMode) {
                if (setupStep == "create") {
                    firstSetupPin = digits
                    setupStep = "confirm"
                    enteredPin = ""
                } else {
                    if (digits == firstSetupPin) {
                        keyboardController?.hide()
                        showRecoveryDialog = true
                    } else {
                        localPinError = "PINs do not match"
                        firstSetupPin = ""
                        setupStep = "create"
                        enteredPin = ""
                    }
                }
            } else {
                onUnlockPin(digits)
            }
        }
    }

    val promptText = when {
        isSetupMode && setupStep == "confirm" -> "Confirm your PIN"
        isSetupMode -> "Create 4-Digit PIN"
        else -> "Enter your PIN"
    }

    val lockoutLabel = formatLockoutSeconds(lockoutSeconds)
    val statusText = when {
        isLockedOut -> "Too many attempts • Locked for $lockoutLabel"
        !localPinError.isNullOrBlank() -> localPinError
        !errorMessage.isNullOrBlank() -> errorMessage
        else -> null
    }

    val bgInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgPlain)
            .clickable(interactionSource = bgInteraction, indication = null) {
                if (!isLockedOut && !showRecoveryDialog && !showForgotDialog) {
                    runCatching {
                        focusRequester.requestFocus()
                        keyboardController?.show()
                    }
                }
            }
    ) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 84.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Hero Badge (64dp rounded-18dp, KinoX theme colors)
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = promptText,
                fontFamily = InterFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = palette.inkPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            // 4 PIN Slots overlaid with transparent focusable BasicTextField so Android IME always opens reliably
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (!isLockedOut && !showRecoveryDialog && !showForgotDialog) {
                        runCatching {
                            focusRequester.requestFocus()
                            keyboardController?.show()
                        }
                    }
                }
            ) {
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
                                    fontSize = 24.sp,
                                    color = palette.inkPrimary
                                )
                                isActive && cursorVisible -> Text(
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
                BasicTextField(
                    value = enteredPin,
                    onValueChange = ::handlePinChanged,
                    enabled = !isLockedOut && !showRecoveryDialog && !showForgotDialog,
                    singleLine = true,
                    textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
                    cursorBrush = SolidColor(Color.Transparent),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (enteredPin.length == PrivateVaultManager.PIN_LENGTH) {
                                handlePinChanged(enteredPin)
                            }
                        }
                    ),
                    modifier = Modifier
                        .matchParentSize()
                        .alpha(0.01f)
                        .focusRequester(focusRequester)
                        .testTag("vault_hidden_pin_input")
                )
            }

            if (!statusText.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = statusText,
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = palette.danger,
                    textAlign = TextAlign.Center
                )
            }

            // Fingerprint button directly below PIN slots (matching Zynk btnBiometricPin)
            if (!isSetupMode && biometricEnabled && biometricAvailable && !isLockedOut) {
                Spacer(modifier = Modifier.height(20.dp))
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .clickable { onTriggerBiometricUnlock() }
                        .testTag("vault_biometric_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = "Unlock with fingerprint",
                        tint = accentColor,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            // Forgot PIN link — supports Recovery Key and/or enrolled Biometric reset
            if (!isSetupMode) {
                val canResetViaBio = biometricEnabled && biometricAvailable
                Spacer(modifier = Modifier.height(10.dp))
                if (hasRecoverySecret || canResetViaBio) {
                    Text(
                        text = when {
                            isLockedOut -> "Recovery locked ($lockoutLabel)"
                            hasRecoverySecret && canResetViaBio -> "Forgot PIN? Reset"
                            hasRecoverySecret -> "Forgot PIN? Use Recovery"
                            else -> "Forgot PIN? Use Biometric"
                        },
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (isLockedOut) palette.inkSecondary else accentColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !isLockedOut) { showForgotDialog = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("vault_forgot_pin_button")
                    )
                } else {
                    Text(
                        text = "No recovery key set",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    // Step 3: Skippable Recovery Key setup dialog (matching Zynk showRecoverySetupDialog + Skip)
    if (showRecoveryDialog) {
        RecoverySetupDialog(
            accentColor = accentColor,
            onSkip = {
                showRecoveryDialog = false
                onSetupComplete(firstSetupPin, null)
            },
            onSave = { recovery ->
                showRecoveryDialog = false
                onSetupComplete(firstSetupPin, recovery)
            },
            onCancel = {
                showRecoveryDialog = false
                firstSetupPin = ""
                setupStep = "create"
                enteredPin = ""
            }
        )
    }

    if (showForgotDialog) {
        ForgotPinDialog(
            hasRecoverySecret = hasRecoverySecret,
            biometricAvailable = biometricEnabled && biometricAvailable && !isLockedOut,
            isLockedOut = isLockedOut,
            lockoutSeconds = lockoutSeconds,
            accentColor = accentColor,
            onResetWithRecovery = { secret, newPin, onDone ->
                onResetPinWithRecovery(secret, newPin) { result ->
                    if (result is VaultAuthResult.Success) showForgotDialog = false
                    onDone(result)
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
private fun RecoverySetupDialog(
    accentColor: Color,
    onSkip: () -> Unit,
    onSave: (String) -> Unit,
    onCancel: () -> Unit
) {
    val palette = NexaTheme.colors
    var rec1 by remember { mutableStateOf("") }
    var rec2 by remember { mutableStateOf("") }
    var showRec1 by remember { mutableStateOf(false) }
    var showRec2 by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = palette.surfaceElevated,
        title = {
            Text(
                text = "Set Recovery Key",
                fontFamily = InterFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                color = palette.inkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Create a Recovery Key (at least 4 characters) to reset your Vault PIN if forgotten. If you skip, forgotten PINs cannot be reset.",
                    fontFamily = InterFamily,
                    fontSize = 13.sp,
                    color = palette.inkSecondary
                )
                OutlinedTextField(
                    value = rec1,
                    onValueChange = {
                        rec1 = it
                        err = null
                    },
                    label = { Text("Recovery Key / PIN", fontFamily = InterFamily) },
                    singleLine = true,
                    visualTransformation = if (showRec1) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showRec1 = !showRec1 }) {
                            Icon(
                                imageVector = if (showRec1) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showRec1) "Hide recovery key" else "Show recovery key",
                                tint = palette.inkSecondary
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = palette.borderPopover,
                        focusedTextColor = palette.inkPrimary,
                        unfocusedTextColor = palette.inkPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_recovery_setup_input")
                )
                OutlinedTextField(
                    value = rec2,
                    onValueChange = {
                        rec2 = it
                        err = null
                    },
                    label = { Text("Confirm Recovery Key / PIN", fontFamily = InterFamily) },
                    singleLine = true,
                    visualTransformation = if (showRec2) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showRec2 = !showRec2 }) {
                            Icon(
                                imageVector = if (showRec2) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showRec2) "Hide confirmation key" else "Show confirmation key",
                                tint = palette.inkSecondary
                            )
                        }
                    },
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
                    Text(
                        text = currentErr,
                        fontFamily = InterFamily,
                        fontSize = 12.sp,
                        color = palette.danger
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onSkip,
                modifier = Modifier.testTag("vault_recovery_skip_button")
            ) {
                Text(
                    text = "Skip",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkSecondary
                )
            }
        },
        confirmButton = {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accentColor)
                    .clickable {
                        val c1 = rec1.trim()
                        val c2 = rec2.trim()
                        when {
                            c1.length < PrivateVaultManager.MIN_RECOVERY_LENGTH ->
                                err = "Recovery key must be at least 4 characters."
                            c1 != c2 ->
                                err = "Recovery keys do not match."
                            else -> onSave(c1)
                        }
                    }
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .testTag("vault_recovery_confirm_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Save",
                    fontFamily = InterFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = onAccentColor(accentColor)
                )
            }
        }
    )
}

@Composable
private fun ForgotPinDialog(
    hasRecoverySecret: Boolean,
    biometricAvailable: Boolean,
    isLockedOut: Boolean,
    lockoutSeconds: Int,
    accentColor: Color,
    onResetWithRecovery: (String, String, (VaultAuthResult) -> Unit) -> Unit,
    onResetWithBiometric: (String, (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = NexaTheme.colors
    var recoveryKey by remember { mutableStateOf("") }
    var showRecoveryKey by remember { mutableStateOf(false) }
    var newPin by remember { mutableStateOf("") }
    var showNewPin by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    val lockoutLabel = formatLockoutSeconds(lockoutSeconds)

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
                    text = when {
                        isLockedOut -> "Too many attempts. Recovery is locked for $lockoutLabel."
                        hasRecoverySecret && biometricAvailable -> "Enter your new 4-digit PIN and verify with your recovery key or biometric."
                        biometricAvailable -> "Choose a new 4-digit PIN and verify with biometric."
                        else -> "Enter your recovery key and choose a new 4-digit PIN."
                    },
                    fontFamily = InterFamily,
                    fontSize = 12.5.sp,
                    color = if (isLockedOut) palette.danger else palette.inkSecondary
                )
                if (hasRecoverySecret) {
                    OutlinedTextField(
                        value = recoveryKey,
                        onValueChange = {
                            recoveryKey = it
                            localError = null
                        },
                        enabled = !isLockedOut,
                        label = { Text("Recovery key", fontFamily = InterFamily) },
                        singleLine = true,
                        visualTransformation = if (showRecoveryKey) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showRecoveryKey = !showRecoveryKey }) {
                                Icon(
                                    imageVector = if (showRecoveryKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showRecoveryKey) "Hide recovery key" else "Show recovery key",
                                    tint = palette.inkSecondary
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = palette.borderPopover,
                            focusedTextColor = palette.inkPrimary,
                            unfocusedTextColor = palette.inkPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_forgot_recovery_input")
                    )
                }
                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        if (it.length <= 4 && it.all(Char::isDigit)) {
                            newPin = it
                            localError = null
                        }
                    },
                    enabled = !isLockedOut,
                    label = { Text("New 4-digit PIN", fontFamily = InterFamily) },
                    singleLine = true,
                    visualTransformation = if (showNewPin) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    trailingIcon = {
                        IconButton(onClick = { showNewPin = !showNewPin }) {
                            Icon(
                                imageVector = if (showNewPin) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showNewPin) "Hide PIN" else "Show PIN",
                                tint = palette.inkSecondary
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = palette.borderPopover,
                        focusedTextColor = palette.inkPrimary,
                        unfocusedTextColor = palette.inkPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_forgot_new_pin_input")
                )
                if (biometricAvailable && !isLockedOut) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.pillBg)
                            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .clickable {
                                if (newPin.length != 4) {
                                    localError = "Enter a new 4-digit PIN first."
                                } else {
                                    localError = null
                                    onResetWithBiometric(newPin) { ok ->
                                        if (!ok) {
                                            localError = "Biometric verification cancelled or PIN matches Decoy PIN."
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                            .testTag("vault_forgot_biometric_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = "Reset with biometric",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Reset with Biometric",
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            color = accentColor
                        )
                    }
                }
                val currentLocalError = localError
                if (!isLockedOut && !currentLocalError.isNullOrBlank()) {
                    Text(currentLocalError, fontFamily = InterFamily, fontSize = 12.sp, color = palette.danger)
                }
            }
        },
        confirmButton = {
            if (hasRecoverySecret) {
                TextButton(
                    enabled = !isLockedOut,
                    onClick = {
                        when {
                            recoveryKey.trim().length < 4 -> localError = "Enter your recovery key (4+ chars)."
                            newPin.length != 4 -> localError = "New PIN must be exactly 4 digits."
                            else -> onResetWithRecovery(recoveryKey.trim(), newPin) { res ->
                                when (res) {
                                    is VaultAuthResult.Success -> Unit
                                    is VaultAuthResult.LockedOut ->
                                        localError = "Too many attempts. Locked for ${formatLockoutSeconds(res.remainingSeconds)}."
                                    is VaultAuthResult.InvalidPin ->
                                        localError = "Incorrect recovery key (${res.attemptsRemaining} attempts left)."
                                    is VaultAuthResult.KeystoreError ->
                                        localError = "Recovery key did not match or PIN is invalid."
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("vault_forgot_reset_confirm")
                ) {
                    Text(
                        text = if (isLockedOut) "Locked ($lockoutLabel)" else "Reset PIN",
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (isLockedOut) palette.inkSecondary else accentColor
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", fontFamily = InterFamily, color = palette.inkSecondary)
            }
        }
    )
}
