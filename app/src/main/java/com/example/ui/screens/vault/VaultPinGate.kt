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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCarbon

@Composable
internal fun VaultPinGate(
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
            .verticalScroll(rememberScrollState())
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

        val rows = remember {
            listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "DEL")
            )
        }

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
                                        if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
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
