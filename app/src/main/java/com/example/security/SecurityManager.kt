package com.example.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.model.RelockTimeout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

data class EncryptedPinPayload(
    val cipherBase64: String,
    val ivBase64: String
)

object SecurityManager {
    private const val PBKDF2_ITERATIONS = 12_000
    private const val KEY_LENGTH_BITS = 256
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val HIDDEN_PIN_KEY_ALIAS = "zlauncher_hidden_pin_aes_key"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    private val secureRandom = SecureRandom()

    // In-memory unlock session timestamps for App Lock (cleared on screen-off or process restart)
    private val unlockedAt = ConcurrentHashMap<String, Long>()

    // Strictly in-memory one-time Hidden Apps session flag:
    // Automatically starts locked (false) on every launcher process start and resets on screen-off.
    private val _hiddenAppsSessionUnlocked = MutableStateFlow(false)
    val hiddenAppsSessionUnlocked: StateFlow<Boolean> = _hiddenAppsSessionUnlocked.asStateFlow()

    fun isHiddenAppsSessionUnlocked(): Boolean = _hiddenAppsSessionUnlocked.value

    fun unlockHiddenAppsSession() {
        _hiddenAppsSessionUnlocked.value = true
    }

    fun lockHiddenAppsSession() {
        _hiddenAppsSessionUnlocked.value = false
    }

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun hashSecret(secret: String, saltBase64: String): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val spec = PBEKeySpec(secret.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val derived = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encodeToString(derived, Base64.NO_WRAP)
    }

    fun verifySecret(input: String, expectedHashBase64: String, saltBase64: String): Boolean {
        if (input.isEmpty() || expectedHashBase64.isEmpty() || saltBase64.isEmpty()) return false
        val computed = hashSecret(input, saltBase64)
        val a = Base64.decode(computed, Base64.NO_WRAP)
        val b = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
        return MessageDigest.isEqual(a, b)
    }

    /**
     * Encrypts a salted PBKDF2 PIN verifier using an Android Keystore AES-256-GCM key.
     * Returns null if AndroidKeyStore is unavailable (e.g., non-device JVM test environments),
     * in which case the salted PBKDF2 hash/salt remains the verifier.
     */
    fun encryptHiddenPinVerifier(pin: String): EncryptedPinPayload? {
        return runCatching {
            val salt = generateSalt()
            val hash = hashSecret(pin, salt)
            val payloadJson = JSONObject().apply {
                put("hash", hash)
                put("salt", salt)
            }.toString()

            val secretKey = getOrCreateKeystoreAesKey() ?: return null
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val encryptedBytes = cipher.doFinal(payloadJson.toByteArray(Charsets.UTF_8))
            EncryptedPinPayload(
                cipherBase64 = Base64.encodeToString(encryptedBytes, Base64.NO_WRAP),
                ivBase64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            )
        }.getOrNull()
    }

    /**
     * Validates a user-entered PIN against the Android Keystore-encrypted verifier if present,
     * falling back to the stored PBKDF2 hash/salt when Keystore payload is absent or unavailable.
     */
    fun verifyHiddenPin(
        inputPin: String,
        cipherBase64: String,
        ivBase64: String,
        fallbackHashBase64: String,
        fallbackSaltBase64: String
    ): Boolean {
        if (inputPin.isEmpty()) return false
        if (cipherBase64.isNotEmpty() && ivBase64.isNotEmpty()) {
            val decrypted = runCatching {
                val secretKey = getOrCreateKeystoreAesKey() ?: return@runCatching null
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
                val spec = GCMParameterSpec(GCM_TAG_BITS, iv)
                cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)
                val plainBytes = cipher.doFinal(Base64.decode(cipherBase64, Base64.NO_WRAP))
                String(plainBytes, Charsets.UTF_8)
            }.getOrNull()

            if (decrypted != null) {
                val json = runCatching { JSONObject(decrypted) }.getOrNull()
                val hash = json?.optString("hash").orEmpty()
                val salt = json?.optString("salt").orEmpty()
                if (hash.isNotEmpty() && salt.isNotEmpty()) {
                    return verifySecret(inputPin, hash, salt)
                }
            }
        }
        return verifySecret(inputPin, fallbackHashBase64, fallbackSaltBase64)
    }

    private fun getOrCreateKeystoreAesKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(HIDDEN_PIN_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            HIDDEN_PIN_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setUnlockedDeviceRequired(false)
        }
        keyGenerator.init(builder.build())
        return keyGenerator.generateKey()
    }

    fun generateRecoveryBackupCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            repeat(12) { idx ->
                if (idx > 0 && idx % 4 == 0) append('-')
                append(chars[secureRandom.nextInt(chars.length)])
            }
        }
    }

    fun markUnlocked(key: String, nowMillis: Long = System.currentTimeMillis()) {
        unlockedAt[key] = nowMillis
    }

    fun isTemporarilyUnlocked(
        key: String,
        timeout: RelockTimeout,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (timeout == RelockTimeout.IMMEDIATE) return false
        val ts = unlockedAt[key] ?: return false
        if (timeout == RelockTimeout.SCREEN_OFF) return true
        return (nowMillis - ts) < timeout.millis
    }

    fun clearAllUnlocks() {
        unlockedAt.clear()
        _hiddenAppsSessionUnlocked.value = false
    }

    fun isBiometricAvailable(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        val result = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun showBiometricPrompt(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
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
                    if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_USER_CANCELED
                    ) {
                        onError(errString.toString())
                    }
                }
            }
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("Use PIN / Password")
            .build()
        prompt.authenticate(promptInfo)
    }
}
