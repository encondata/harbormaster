package com.encondata.harbormaster.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** A signed-in connection to one Harbor Master server. */
@Serializable
data class Session(
    val server: String,
    val clientId: String,
    val accessToken: String,
    val refreshToken: String,
    /** Epoch millis when the access token stops working. */
    val expiresAt: Long,
)

/** A sign-in that left for the browser and hasn't come back yet. Kept on disk in case Android stops the app meanwhile. */
@Serializable
data class PendingSignIn(val server: String, val clientId: String, val state: String, val verifier: String, val startedAt: Long)

/**
 * Stores the session encrypted with an Android Keystore key (AES-GCM, never leaves the device), plus
 * settings that aren't secret: the last server, each server's registered client id and the theme.
 */
class TokenStore(context: Context) {
    private val prefs = context.getSharedPreferences("harbormaster", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    var session: Session?
        get() = prefs.getString(KEY_SESSION, null)?.let { sealed ->
            runCatching { json.decodeFromString(Session.serializer(), open(sealed)) }.getOrNull()
        }
        set(value) {
            prefs.edit().apply {
                if (value == null) remove(KEY_SESSION) else putString(KEY_SESSION, seal(json.encodeToString(Session.serializer(), value)))
            }.apply()
        }

    var pending: PendingSignIn?
        get() = prefs.getString(KEY_PENDING, null)?.let { sealed ->
            runCatching { json.decodeFromString(PendingSignIn.serializer(), open(sealed)) }.getOrNull()
        }
        set(value) {
            prefs.edit().apply {
                if (value == null) remove(KEY_PENDING) else putString(KEY_PENDING, seal(json.encodeToString(PendingSignIn.serializer(), value)))
            }.apply()
        }

    var lastServer: String?
        get() = prefs.getString(KEY_SERVER, null)
        set(value) = prefs.edit().putString(KEY_SERVER, value).apply()

    var darkTheme: Boolean
        get() = prefs.getBoolean(KEY_DARK, false)
        set(value) = prefs.edit().putBoolean(KEY_DARK, value).apply()

    fun clientIdFor(server: String): String? = prefs.getString("client:$server", null)
    fun setClientId(server: String, clientId: String?) =
        prefs.edit().apply { if (clientId == null) remove("client:$server") else putString("client:$server", clientId) }.apply()

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private fun seal(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val out = cipher.iv + cipher.doFinal(plain.toByteArray())
        return Base64.encodeToString(out, Base64.NO_WRAP)
    }

    private fun open(sealed: String): String {
        val raw = Base64.decode(sealed, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw, 0, 12))
        return String(cipher.doFinal(raw, 12, raw.size - 12))
    }

    private companion object {
        const val KEY_ALIAS = "harbormaster-session"
        const val KEY_SESSION = "session"
        const val KEY_PENDING = "pending"
        const val KEY_SERVER = "server"
        const val KEY_DARK = "dark"
    }
}
