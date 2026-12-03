/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.scrobbling

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.util.Locale

/**
 * The Last.fm scrobbling API, also spoken by Libre.fm and Sonosphere. One instance per service and
 * key: every call is signed with the key's secret, and the ones made for an account carry its
 * session key.
 */
class LastFm(
    private val endpoint: String,
    private val apiKey: String,
    private val secret: String,
) {
    @Serializable
    data class Session(val name: String, val key: String, val subscriber: Int = 0)

    @Serializable
    data class Authentication(val session: Session)

    @Serializable
    private data class LastFmError(val error: Int, val message: String)

    /** [code] is Last.fm's own error number, or the HTTP status when the answer was not one. */
    class LastFmException(val code: Int, override val message: String) : Exception(message)

    /**
     * Signs in with the account's username and password. Neither is kept; the session key is.
     * Libre.fm (GNU FM) takes no password field, only md5(username + md5(password)) as authToken.
     */
    suspend fun getMobileSession(username: String, password: String, asAuthToken: Boolean = false): Result<Authentication> = runCatching {
        val credential = if (asAuthToken) "authToken" to md5(username + md5(password)) else "password" to password
        json.decodeFromString<Authentication>(
            postAndRead("auth.getMobileSession", extra = mapOf("username" to username, credential)),
        )
    }

    private fun md5(text: String): String =
        MessageDigest.getInstance("MD5").digest(text.toByteArray()).joinToString("") { "%02x".format(Locale.ROOT, it) }

    suspend fun updateNowPlaying(
        sessionKey: String,
        artist: String,
        track: String,
        album: String? = null,
        duration: Int? = null,
    ): Result<String> = runCatching {
        postAndRead(
            "track.updateNowPlaying",
            sessionKey = sessionKey,
            extra = buildMap {
                put("artist", artist)
                put("track", track)
                album?.takeIf { it.isNotBlank() }?.let { put("album", it) }
                duration?.takeIf { it > 0 }?.let { put("duration", it.toString()) }
            },
        )
    }

    suspend fun scrobble(
        sessionKey: String,
        artist: String,
        track: String,
        timestamp: Long,
        album: String? = null,
        duration: Int? = null,
    ): Result<String> = runCatching {
        postAndRead(
            "track.scrobble",
            sessionKey = sessionKey,
            extra = buildMap {
                put("artist[0]", artist)
                put("track[0]", track)
                put("timestamp[0]", timestamp.toString())
                album?.takeIf { it.isNotBlank() }?.let { put("album[0]", it) }
                duration?.takeIf { it > 0 }?.let { put("duration[0]", it.toString()) }
            },
        )
    }

    private fun Map<String, String>.apiSig(): String {
        return md5(toSortedMap().entries.joinToString("") { it.key + it.value } + secret)
    }

    private fun HttpRequestBuilder.signedForm(method: String, sessionKey: String?, extra: Map<String, String>) {
        headers.append(HttpHeaders.UserAgent, USER_AGENT)
        val params = mutableMapOf("method" to method, "api_key" to apiKey).apply {
            sessionKey?.let { put("sk", it) }
            putAll(extra)
        }
        val signature = params.apiSig()
        setBody(FormDataContent(Parameters.build {
            params.forEach { (key, value) -> append(key, value) }
            append("api_sig", signature)
            append("format", "json")
        }))
    }

    private suspend fun postAndRead(method: String, sessionKey: String? = null, extra: Map<String, String> = emptyMap()): String {
        val response = client.post(endpoint) { signedForm(method, sessionKey, extra) }
        val text = response.bodyAsText()
        // Errors come back as {"error":n,"message":"…"}, often with a 4xx status too.
        if (text.contains("\"error\"")) {
            runCatching { json.decodeFromString<LastFmError>(text) }.getOrNull()?.let { throw LastFmException(it.error, it.message) }
        }
        if (!response.status.isSuccess()) throw LastFmException(response.status.value, response.status.description)
        return text
    }

    companion object {
        private const val USER_AGENT = "Melo (https://github.com/aarush-io/melo)"
        private val json = Json { isLenient = true; ignoreUnknownKeys = true }
        private val client by lazy { HttpClient(OkHttp) { expectSuccess = false } }

        /** Last.fm error codes that mean the session or the key is no good, so the user must sign in again. */
        val SIGNED_OUT_CODES = setOf(4, 9, 10, 26)
    }
}
