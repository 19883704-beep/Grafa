package com.example.core.util

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Autenticador real mediante BiometricPrompt + credencial del dispositivo (PIN/Patrón/Contraseña)
 * para proteger la Bóveda Privada de medios sin almacenar contraseñas propias inseguras.
 */
object PrivateVaultAuthenticator {

    enum class CredentialAvailability {
        AVAILABLE,
        NONE_ENROLLED,
        UNAVAILABLE
    }

    fun checkAvailability(context: Context): CredentialAvailability {
        val manager = BiometricManager.from(context)
        val result = manager.canAuthenticate(supportedAuthenticators())
        return when (result) {
            BiometricManager.BIOMETRIC_SUCCESS -> CredentialAvailability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> CredentialAvailability.NONE_ENROLLED
            else -> CredentialAvailability.UNAVAILABLE
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        unavailableMessage: String,
        noCredentialMessage: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        when (checkAvailability(activity)) {
            CredentialAvailability.NONE_ENROLLED -> {
                onError(noCredentialMessage)
                return
            }
            CredentialAvailability.UNAVAILABLE -> {
                onError(unavailableMessage)
                return
            }
            CredentialAvailability.AVAILABLE -> Unit
        }

        val executor = ContextCompat.getMainExecutor(activity)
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
                    val ignoredCancel = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    if (!ignoredCancel) {
                        onError(errString.toString())
                    }
                }
            }
        )

        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(supportedAuthenticators())
        } else {
            @Suppress("DEPRECATION")
            builder.setDeviceCredentialAllowed(true)
        }

        runCatching {
            prompt.authenticate(builder.build())
        }.onFailure { err ->
            onError(err.localizedMessage ?: unavailableMessage)
        }
    }

    private fun supportedAuthenticators(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }
    }
}
