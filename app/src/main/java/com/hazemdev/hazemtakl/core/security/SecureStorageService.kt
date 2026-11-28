package com.hazemdev.hazemtakl.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface SecureStorageContract {
    suspend fun saveCredentials(
        matricule: String,
        password: String,
        progresToken: String,
        onouToken: String? = null,
        uuid: String,
        establishmentId: String? = null,
        expirationIso: String? = null
    )

    suspend fun getMatricule(): String?
    suspend fun getPassword(): String?
    suspend fun getProgresToken(): String?
    suspend fun getOnouToken(): String?
    suspend fun getUuid(): String?
    suspend fun getEstablishmentId(): String?
    suspend fun getTokenExpiration(): String?

    suspend fun updateTokens(
        progresToken: String,
        onouToken: String? = null,
        expirationIso: String? = null
    )

    suspend fun hasActiveCredentials(): Boolean
    suspend fun clearAll()
}

/**
 * Encrypted credential storage backed by Android Keystore AES-256-GCM.
 */
class SecureStorageService(context: Context) : SecureStorageContract {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(1 + iv.size + encrypted.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String? {
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size < 2) return null
            val ivLen = combined[0].toInt() and 0xFF
            if (combined.size <= 1 + ivLen) return null
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val cipherText = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherText), StandardCharsets.UTF_8)
        }.getOrNull()
    }

    private suspend fun putSecure(key: String, value: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString(key, encrypt(value)).apply()
    }

    private suspend fun getSecure(key: String): String? = withContext(Dispatchers.IO) {
        val raw = prefs.getString(key, null) ?: return@withContext null
        val decrypted = decrypt(raw)
        if (decrypted == null) {
            prefs.edit().remove(key).apply()
        }
        decrypted
    }

    override suspend fun saveCredentials(
        matricule: String,
        password: String,
        progresToken: String,
        onouToken: String?,
        uuid: String,
        establishmentId: String?,
        expirationIso: String?
    ) {
        withContext(Dispatchers.IO) {
            val editor = prefs.edit()
            editor.putString(KEY_MATRICULE, encrypt(matricule))
            editor.putString(KEY_PASSWORD, encrypt(password))
            editor.putString(KEY_PROGRES_TOKEN, encrypt(progresToken))
            if (onouToken != null) editor.putString(KEY_ONOU_TOKEN, encrypt(onouToken))
            editor.putString(KEY_UUID, encrypt(uuid))
            if (establishmentId != null) editor.putString(KEY_ESTABLISHMENT_ID, encrypt(establishmentId))
            if (expirationIso != null) editor.putString(KEY_EXPIRATION, encrypt(expirationIso))
            editor.apply()
        }
    }

    override suspend fun getMatricule(): String? = getSecure(KEY_MATRICULE)
    override suspend fun getPassword(): String? = getSecure(KEY_PASSWORD)
    override suspend fun getProgresToken(): String? = getSecure(KEY_PROGRES_TOKEN)
    override suspend fun getOnouToken(): String? = getSecure(KEY_ONOU_TOKEN)
    override suspend fun getUuid(): String? = getSecure(KEY_UUID)
    override suspend fun getEstablishmentId(): String? = getSecure(KEY_ESTABLISHMENT_ID)
    override suspend fun getTokenExpiration(): String? = getSecure(KEY_EXPIRATION)

    override suspend fun updateTokens(
        progresToken: String,
        onouToken: String?,
        expirationIso: String?
    ) {
        withContext(Dispatchers.IO) {
            val editor = prefs.edit()
            editor.putString(KEY_PROGRES_TOKEN, encrypt(progresToken))
            if (onouToken != null) editor.putString(KEY_ONOU_TOKEN, encrypt(onouToken))
            if (expirationIso != null) editor.putString(KEY_EXPIRATION, encrypt(expirationIso))
            editor.apply()
        }
    }

    override suspend fun hasActiveCredentials(): Boolean {
        val mat = getMatricule()
        val tok = getProgresToken()
        return !mat.isNullOrBlank() && !tok.isNullOrBlank()
    }

    override suspend fun clearAll() {
        withContext(Dispatchers.IO) {
            prefs.edit().clear().apply()
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "hazem_royal_master_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "hazem_secure_prefs"

        private const val KEY_MATRICULE = "hz_matricule"
        private const val KEY_PASSWORD = "hz_password"
        private const val KEY_PROGRES_TOKEN = "hz_progres_token"
        private const val KEY_ONOU_TOKEN = "hz_onou_token"
        private const val KEY_UUID = "hz_uuid"
        private const val KEY_ESTABLISHMENT_ID = "hz_establishment_id"
        private const val KEY_EXPIRATION = "hz_token_expiration"
    }
}
