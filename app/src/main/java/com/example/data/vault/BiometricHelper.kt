package com.example.data.vault

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

object BiometricHelper {

    private const val BIOMETRIC_ANY =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK

    fun canUseBiometricStrong(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        return manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    fun canUseBiometricWeak(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        return manager.canAuthenticate(BIOMETRIC_ANY) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun canUseDeviceCredential(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        val authenticators = BIOMETRIC_ANY or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun promptBiometric(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        negativeButtonText: String = "Use PIN",
        onSuccess: () -> Unit,
        onCancelOrError: (String?) -> Unit
    ) {
        if (!canUseBiometricWeak(activity)) {
            onCancelOrError("Biometric authentication is not available or not enrolled on this device.")
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText(negativeButtonText)
            .setAllowedAuthenticators(BIOMETRIC_ANY)
            .build()

        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    val isUserCancel = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_CANCELED
                    onCancelOrError(if (isUserCancel) null else errString.toString())
                }
            }
        )
        runCatching {
            prompt.authenticate(promptInfo)
        }.onFailure {
            onCancelOrError("Unable to start biometric prompt.")
        }
    }

    fun promptDeviceCredential(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onCancelOrError: (String?) -> Unit
    ) {
        if (!canUseDeviceCredential(activity)) {
            onCancelOrError("No biometric or device screen lock is set up.")
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val authenticators = BIOMETRIC_ANY or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        @Suppress("DEPRECATION")
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(authenticators)
            .build()

        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    val isUserCancel = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_CANCELED
                    onCancelOrError(if (isUserCancel) null else errString.toString())
                }
            }
        )
        runCatching {
            prompt.authenticate(promptInfo)
        }.onFailure {
            onCancelOrError("Unable to open device lock prompt.")
        }
    }
}
