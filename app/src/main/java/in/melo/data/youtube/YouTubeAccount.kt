/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.youtube

import `in`.melo.data.MeloStorageIds

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The Google account signed in to YouTube Music, as its account menu shows it. */
data class YouTubeAccountInfo(val name: String, val handle: String = "", val photoUrl: String? = null)

/** What the web client sends for a signed-in user: its cookies and the identities read from the page. */
internal data class YouTubeCredential(val cookie: String, val visitorData: String? = null, val dataSyncId: String? = null) {
    val sapisid: String? get() = cookieValue(cookie, "SAPISID") ?: cookieValue(cookie, "__Secure-3PAPISID")
}

/** A Google account kept on this device; one of them is the one in use. */
data class YouTubeSavedAccount(val id: String, val info: YouTubeAccountInfo)

/** The account's cookies were refused: it has to sign in again. */
class YouTubeAuthRequired(message: String) : java.io.IOException(message)

/**
 * The Google account used for YouTube Music playlists. The cookies come from Google's own sign-in
 * page, opened in a WebView, and are kept encrypted with a key from the Android Keystore.
 * The anonymous catalogue and audio requests never use them.
 */
object YouTubeAccount {
    @Volatile private var app: Context? = null
    /**
     * Reading what is kept takes the Keystore, which is slow, so [init] leaves it to a background
     * thread. Everything others see of the account goes through [ready] first: one that comes
     * before the reading is done waits for it, and never takes "not read yet" for "signed out".
     */
    private val kept = `in`.melo.utils.FirstUse(::read)
    private fun ready() { if (app != null) kept.ready() }
    private val mutableInfo = MutableStateFlow<YouTubeAccountInfo?>(null)
    val info: StateFlow<YouTubeAccountInfo?> get() { ready(); return mutableInfo }
    @Volatile private var credential: YouTubeCredential? = null

    /** Every account signed in on this device, in the order they were added. */
    private val mutableAccounts = MutableStateFlow<List<YouTubeSavedAccount>>(emptyList())
    val accounts: StateFlow<List<YouTubeSavedAccount>> get() { ready(); return mutableAccounts }
    private val mutableActiveId = MutableStateFlow<String?>(null)
    val activeId: StateFlow<String?> get() { ready(); return mutableActiveId }
    /** The credentials of every kept account, by id. Never logged. */
    private val vault = LinkedHashMap<String, YouTubeCredential>()

    fun init(context: Context) {
        if (app != null) return
        app = context.applicationContext
        kotlin.concurrent.thread(name = "youtube-account") { ready() }
    }

    private fun read() {
        credential = runCatching { load() }.getOrNull()
        val info = credential?.let { preferences?.getString(KEY_INFO, null) }?.let(::decodeInfo)
        mutableInfo.value = info
        val saved = runCatching { loadAccounts() }.getOrNull().orEmpty()
        synchronized(vault) {
            saved.forEach { (account, value) -> vault[account.id] = value }
            mutableAccounts.value = saved.map { it.first }
            // The account in use before several could be kept joins the list.
            val current = credential
            if (current != null && info != null) {
                val id = accountId(info)
                mutableActiveId.value = id
                if (id !in vault) { vault[id] = current; mutableAccounts.value += YouTubeSavedAccount(id, info); runCatching { writeAccounts() } }
            }
        }
    }

    /** Puts [id] in use: its cookies, its name and picture. Returns false for an unknown id. */
    fun switchTo(id: String): Boolean {
        ready()
        val (value, account) = synchronized(vault) {
            val value = vault[id] ?: return false
            value to (mutableAccounts.value.firstOrNull { it.id == id }?.info ?: return false)
        }
        if (mutableActiveId.value == id && credential != null) return true
        save(value, account)
        return true
    }

    /** Forgets [id] on this device. The one in use falls back to the next kept account, if any. */
    fun forget(id: String) {
        ready()
        if (mutableActiveId.value == id) { clear(); return }
        synchronized(vault) {
            vault.remove(id)
            mutableAccounts.value = mutableAccounts.value.filterNot { it.id == id }
            runCatching { writeAccounts() }
        }
    }

    val signedIn: Boolean get() = current() != null

    internal fun require(): YouTubeCredential = current() ?: throw YouTubeAuthRequired("Connect a Google account first.")
    internal fun current(): YouTubeCredential? { ready(); return credential }

    /** Blocking: checks the cookies with the account menu, then keeps them. */
    fun connect(cookie: String, visitorData: String?, dataSyncId: String?): YouTubeAccountInfo {
        val full = YouTubeCredential(cookie, visitorData?.takeIf(String::isNotBlank), dataSyncId?.takeIf(String::isNotBlank))
        // The identities read from the page can be refused (HTTP 403) while the cookies alone open the
        // account: without the brand-account delegation first, then without the page's visitor identity.
        val candidates = listOf(full, full.copy(dataSyncId = null), full.copy(visitorData = null, dataSyncId = null)).distinct()
        var refused: YouTubeFailure? = null
        // A session Google has just opened can be refused for a few seconds: each form is tried twice.
        for ((attempt, value) in candidates.withIndex()) repeat(2) { round ->
            try {
                val account = YouTubeLibrary.accountInfo(value)
                if (attempt > 0 || round > 0) `in`.melo.data.diagnostics.DiagnosticLog.record("youtube-account", "connected with fallback $attempt, try ${round + 1}")
                save(value, account)
                return account
            } catch (failure: YouTubeFailure) {
                if (failure.status != "403") throw failure
                refused = failure
                if (round == 0) Thread.sleep(CONNECT_RETRY_MS)
            }
        }
        throw refused ?: YouTubeAuthRequired("Google did not open a YouTube Music session.")
    }

    /** A delegation the service refused: requests go on as the main account. */
    internal fun dropDelegation() {
        ready()
        val current = credential ?: return
        if (current.dataSyncId == null) return
        val updated = current.copy(dataSyncId = null)
        credential = updated
        runCatching { write(updated) }
        `in`.melo.data.diagnostics.DiagnosticLog.record("youtube-account", "delegation refused, using the main account")
    }

    internal fun save(value: YouTubeCredential, account: YouTubeAccountInfo) {
        ready()
        val id = accountId(account)
        synchronized(vault) {
            vault[id] = value
            val list = mutableAccounts.value
            mutableAccounts.value = if (list.any { it.id == id }) list.map { if (it.id == id) YouTubeSavedAccount(id, account) else it }
                else list + YouTubeSavedAccount(id, account)
            mutableActiveId.value = id
        }
        credential = value
        write(value)
        runCatching { writeAccounts() } // a new account, or its new name and picture
        preferences?.edit { putString(KEY_INFO, encodeInfo(account)) }
        mutableInfo.value = account
        `in`.melo.data.youtube.innertubex.InnerTubeXResolver.onSessionChanged()
        `in`.melo.data.youtube.newpipe.NewPipeResolver.onSessionChanged()
    }

    /** Google rotates some cookies on its responses: the stored ones follow. */
    internal fun updateCookies(setCookies: List<String>) {
        ready()
        val current = credential ?: return
        if (setCookies.isEmpty()) return
        val merged = mergeCookies(current.cookie, setCookies)
        if (merged == current.cookie) return
        val updated = current.copy(cookie = merged)
        credential = updated
        runCatching { write(updated) }
    }

    /**
     * Signs the account in use out of this device. Another kept account takes its place; with
     * none left, every stored credential and the key are removed.
     */
    fun clear() {
        ready()
        val next = synchronized(vault) {
            mutableActiveId.value?.let { id -> vault.remove(id); mutableAccounts.value = mutableAccounts.value.filterNot { it.id == id } }
            mutableActiveId.value = null
            mutableAccounts.value.firstOrNull()?.let { account -> vault[account.id]?.let { account to it } }
        }
        if (next != null) {
            runCatching { writeAccounts() }
            save(next.second, next.first.info)
            return
        }
        credential = null
        mutableInfo.value = null
        synchronized(vault) { vault.clear(); mutableAccounts.value = emptyList() }
        preferences?.edit { remove(KEY_CREDENTIAL); remove(KEY_INFO); remove(KEY_ACCOUNTS) }
        runCatching { keyStore().deleteEntry(KEY_ALIAS) }
        `in`.melo.data.youtube.innertubex.InnerTubeXResolver.onSessionChanged()
        `in`.melo.data.youtube.newpipe.NewPipeResolver.onSessionChanged()
    }

    private val preferences get() = app?.getSharedPreferences("youtube_account", Context.MODE_PRIVATE)

    private fun load(): YouTubeCredential? {
        val blob = preferences?.getString(KEY_CREDENTIAL, null) ?: return null
        return credentialOf(JSONObject(decrypt(blob) ?: return null))
    }

    /** The account in use, and its copy in the list of kept accounts. */
    private fun write(value: YouTubeCredential) {
        preferences?.edit { putString(KEY_CREDENTIAL, encrypt(credentialJson(value).toString())) }
        synchronized(vault) {
            val id = mutableActiveId.value ?: return
            if (vault[id] == value && preferences?.contains(KEY_ACCOUNTS) == true) return
            vault[id] = value
        }
        writeAccounts()
    }

    private fun loadAccounts(): List<Pair<YouTubeSavedAccount, YouTubeCredential>> {
        val blob = preferences?.getString(KEY_ACCOUNTS, null) ?: return emptyList()
        val array = org.json.JSONArray(decrypt(blob) ?: return emptyList())
        return (0 until array.length()).mapNotNull { index ->
            val json = array.optJSONObject(index) ?: return@mapNotNull null
            val info = decodeInfo(json.optString("info")) ?: return@mapNotNull null
            YouTubeSavedAccount(json.getString("id"), info) to (credentialOf(json) ?: return@mapNotNull null)
        }
    }

    private fun writeAccounts() {
        val array = org.json.JSONArray()
        synchronized(vault) {
            mutableAccounts.value.forEach { account ->
                val value = vault[account.id] ?: return@forEach
                array.put(credentialJson(value).put("id", account.id).put("info", encodeInfo(account.info)))
            }
        }
        preferences?.edit { putString(KEY_ACCOUNTS, encrypt(array.toString())) }
    }

    private fun credentialJson(value: YouTubeCredential) = JSONObject().put("cookie", value.cookie)
        .put("visitorData", value.visitorData.orEmpty()).put("dataSyncId", value.dataSyncId.orEmpty())

    private fun credentialOf(json: JSONObject): YouTubeCredential? = json.optString("cookie").takeIf(String::isNotBlank)?.let { cookie ->
        YouTubeCredential(
            cookie,
            json.optString("visitorData").takeIf(String::isNotBlank),
            json.optString("dataSyncId").takeIf(String::isNotBlank),
        )
    }

    private fun decrypt(blob: String): String? {
        val key = keyStore().getKey(KEY_ALIAS, null) as? SecretKey ?: return null
        val bytes = Base64.decode(blob, Base64.NO_WRAP)
        val clear = Cipher.getInstance(CIPHER).run {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes.copyOfRange(0, IV_SIZE)))
            doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE)
        }
        return try { clear.decodeToString() } finally { clear.fill(0) }
    }

    private fun encrypt(text: String): String {
        val key = keyStore().getKey(KEY_ALIAS, null) as? SecretKey ?: KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore",
        ).apply {
            init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build())
        }.generateKey()
        val clear = text.encodeToByteArray()
        val blob = Cipher.getInstance(CIPHER).run {
            init(Cipher.ENCRYPT_MODE, key)
            check(iv.size == IV_SIZE)
            try { iv + doFinal(clear) } finally { clear.fill(0) }
        }
        return Base64.encodeToString(blob, Base64.NO_WRAP)
    }

    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun encodeInfo(info: YouTubeAccountInfo) = JSONObject().put("name", info.name).put("handle", info.handle)
        .put("photo", info.photoUrl.orEmpty()).toString()

    private fun decodeInfo(text: String): YouTubeAccountInfo? = runCatching {
        val json = JSONObject(text)
        YouTubeAccountInfo(json.getString("name"), json.optString("handle"), json.optString("photo").takeIf(String::isNotBlank))
    }.getOrNull()

    private const val CONNECT_RETRY_MS = 2_500L
    private val KEY_ALIAS = MeloStorageIds.youtubeAccountKeyAlias
    private const val KEY_CREDENTIAL = "credential"
    private const val KEY_INFO = "info"
    private const val KEY_ACCOUNTS = "accounts"
    private const val CIPHER = "AES/GCM/NoPadding"
    private const val IV_SIZE = 12
}

/**
 * One id per channel: the handle names a channel (a brand account has its own), and the name
 * stands in for an account that has no handle yet.
 */
internal fun accountId(info: YouTubeAccountInfo): String =
    info.handle.trim().lowercase().ifBlank { "name:" + info.name.trim().lowercase() }

/** The `Authorization` value of the web client: SHA-1 of "seconds SAPISID origin", in hexadecimal. */
internal fun sapisidHash(sapisid: String, origin: String, nowSeconds: Long): String {
    val digest = MessageDigest.getInstance("SHA-1").digest("$nowSeconds $sapisid $origin".toByteArray())
    return "SAPISIDHASH ${nowSeconds}_" + digest.joinToString("") { "%02x".format(it) }
}

internal fun cookieValue(cookie: String, name: String): String? = cookie.split(';')
    .map(String::trim).firstOrNull { it.startsWith("$name=") }?.substringAfter('=')?.takeIf(String::isNotEmpty)

/** `Set-Cookie` values applied to a `Cookie` header: new values replace old ones, expired cookies are removed. */
internal fun mergeCookies(cookie: String, setCookies: List<String>): String {
    val values = LinkedHashMap<String, String>()
    cookie.split(';').map(String::trim).filter { '=' in it }.forEach { values[it.substringBefore('=')] = it.substringAfter('=') }
    setCookies.forEach { header ->
        val pair = header.substringBefore(';').trim()
        if ('=' !in pair) return@forEach
        val name = pair.substringBefore('=')
        val value = pair.substringAfter('=')
        val attributes = header.split(';').drop(1).map { it.trim().lowercase() }
        val expired = value.isEmpty() || attributes.any { it == "max-age=0" || it.startsWith("max-age=-") } ||
            attributes.any { it.startsWith("expires=") && it.contains("1970") }
        if (expired) values.remove(name) else values[name] = value
    }
    return values.entries.joinToString("; ") { "${it.key}=${it.value}" }
}

/**
 * The page id of a brand account: `DATASYNC_ID` reads "pageId||accountId" for a brand account and
 * "accountId||" for the main one, which needs no delegation.
 */
internal fun delegatedPageId(dataSyncId: String?): String? {
    val parts = dataSyncId?.split("||") ?: return null
    return parts.getOrNull(0)?.takeIf { parts.size >= 2 && it.isNotBlank() && parts[1].isNotBlank() }
}
