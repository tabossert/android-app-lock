package dev.al.applock

import android.app.Activity
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal

object Fingerprint {
    /** BiometricManager.BIOMETRIC_SUCCESS when a strong biometric is enrolled. */
    fun status(context: Context): Int =
        context.getSystemService(BiometricManager::class.java).canAuthenticate(BIOMETRIC_STRONG)

    /** Strong biometric only: no PIN or pattern fallback. */
    fun prompt(
        activity: Activity,
        title: CharSequence,
        onSuccess: () -> Unit,
        onCancel: () -> Unit,
        onError: (CharSequence) -> Unit,
    ): CancellationSignal {
        val signal = CancellationSignal()
        val executor = activity.mainExecutor
        BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setAllowedAuthenticators(BIOMETRIC_STRONG)
            .setNegativeButton(activity.getString(android.R.string.cancel), executor) { _, _ -> onCancel() }
            .build()
            .authenticate(signal, executor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()

                override fun onAuthenticationError(code: Int, message: CharSequence) {
                    when (code) {
                        BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED -> onCancel()
                        // Our own cancel (activity stopped); the next resume prompts again.
                        BiometricPrompt.BIOMETRIC_ERROR_CANCELED -> Unit
                        else -> onError(message)
                    }
                }
            })
        return signal
    }
}
