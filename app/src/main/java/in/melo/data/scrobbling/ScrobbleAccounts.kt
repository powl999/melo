/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.scrobbling

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * One connected scrobbling account. [secret] is the Last.fm-protocol session key or the
 * ListenBrainz token; the password used to get a session key is never kept.
 */
data class ScrobbleAccount(
    val service: ScrobbleService,
    val username: String,
    val secret: String,
    val enabled: Boolean = true,
    /** A key the user pasted, used instead of the one this build carries. */
    val apiKey: String = "",
    val apiSecret: String = "",
) {
    /** The id queued listens carry: never the credential itself. */
    val outboxAccount: String
        get() = service.key + ":" + username.trim().ifEmpty { ScrobbleOutbox.fingerprint(secret) }

    /** The client for a Last.fm-protocol service, or null for ListenBrainz or a build with no key. */
    fun lastFm(): LastFm? = service.lastFm(apiKey, apiSecret)
}

/** The client for this service with a pasted key, else the build's own. */
fun ScrobbleService.lastFm(apiKey: String = "", apiSecret: String = ""): LastFm? {
    val endpoint = endpoint ?: return null
    val (key, secret) = if (apiKey.isNotBlank() && apiSecret.isNotBlank()) apiKey.trim() to apiSecret.trim()
    else builtInCredentials() ?: return null
    return LastFm(endpoint, key, secret)
}

/**
 * Every connected scrobbling account, encrypted with a key that never leaves the Android
 * keystore. Shared by the settings page, the playback service and the retry worker.
 */
class ScrobbleAccounts private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("scrobble_accounts", Context.MODE_PRIVATE)
    private val mutableAccounts = MutableStateFlow(load())
    val accounts: StateFlow<Map<ScrobbleService, ScrobbleAccount>> = mutableAccounts.asStateFlow()

    /** The accounts that should receive listens right now. */
    fun active(): List<ScrobbleAccount> = mutableAccounts.value.values.filter { it.enabled && it.secret.isNotBlank() }

    fun save(account: ScrobbleAccount) {
        mutableAccounts.update { it + (account.service to account) }
        persist()
    }

    fun setEnabled(service: ScrobbleService, enabled: Boolean) {
        val current = mutableAccounts.value[service] ?: return
        save(current.copy(enabled = enabled))
    }

    fun remove(service: ScrobbleService) {
        mutableAccounts.update { it - service }
        persist()
    }

    private fun persist() {
        val root = JSONObject()
        mutableAccounts.value.values.forEach { account ->
            root.put(account.service.key, JSONObject()
                .put("username", account.username)
                .put("secret", account.secret)
                .put("enabled", account.enabled)
                .put("apiKey", account.apiKey)
                .put("apiSecret", account.apiSecret))
        }
        val clear = root.toString().encodeToByteArray()
        val blob = try {
            Cipher.getInstance(CIPHER).run {
                init(Cipher.ENCRYPT_MODE, key())
                check(iv.size == IV_SIZE)
                iv + doFinal(clear)
            }
        } finally {
            clear.fill(0)
        }
        // commit(): the retry worker may read the accounts from a fresh process right after.
        prefs.edit(commit = true) { putString(BLOB, Base64.encodeToString(blob, Base64.NO_WRAP)) }
    }

    private fun load(): Map<ScrobbleService, ScrobbleAccount> = try {
        val blob = prefs.getString(BLOB, null)
        val key = keyStore().getKey(KEY, null) as? SecretKey
        if (blob == null || key == null) emptyMap() else {
            val bytes = Base64.decode(blob, Base64.NO_WRAP)
            require(bytes.size > IV_SIZE)
            val clear = Cipher.getInstance(CIPHER).run {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes.copyOfRange(0, IV_SIZE)))
                doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE)
            }
            try {
                val root = JSONObject(clear.decodeToString())
                ScrobbleService.entries.mapNotNull { service ->
                    val json = root.optJSONObject(service.key) ?: return@mapNotNull null
                    ScrobbleAccount(
                        service = service,
                        username = json.optString("username"),
                        secret = json.optString("secret"),
                        enabled = json.optBoolean("enabled", true),
                        apiKey = json.optString("apiKey"),
                        apiSecret = json.optString("apiSecret"),
                    ).takeIf { it.secret.isNotBlank() }?.let { service to it }
                }.toMap()
            } finally {
                clear.fill(0)
            }
        }
    } catch (_: Exception) {
        emptyMap()
    }

    private fun key(): SecretKey = keyStore().getKey(KEY, null) as? SecretKey ?: KeyGenerator.getInstance(
        KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore",
    ).apply {
        init(KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build())
    }.generateKey()

    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    companion object {
        private const val KEY = "melo_scrobble_accounts"
        private const val BLOB = "accounts"
        private const val CIPHER = "AES/GCM/NoPadding"
        private const val IV_SIZE = 12

        @Volatile private var instance: ScrobbleAccounts? = null
        fun get(context: Context): ScrobbleAccounts = instance ?: synchronized(this) {
            instance ?: ScrobbleAccounts(context.applicationContext).also { instance = it }
        }
    }
}
