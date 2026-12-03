/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.scrobbling

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * ListenBrainz's submit endpoint. Every call reports the HTTP status, so the queue can tell a
 * token the user must replace (401) from an outage worth waiting out (503).
 */
object ListenBrainz {
    private const val TAG = "MeloScrobble"
    private const val SUBMIT_URL = "https://api.listenbrainz.org/1/submit-listens"
    private const val VALIDATE_URL = "https://api.listenbrainz.org/1/validate-token"

    /** No HTTP answer at all: connection refused, timeout, DNS failure. */
    const val HTTP_TRANSPORT_FAILURE = -1

    private val client by lazy { OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build() }

    /** The user the token belongs to, or null when ListenBrainz refuses it. */
    suspend fun validate(token: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(VALIDATE_URL).addHeader("Authorization", "Token $token").build()
            client.newCall(request).execute().use { response ->
                val body = org.json.JSONObject(response.body?.string().orEmpty())
                if (!body.optBoolean("valid")) throw IllegalArgumentException(body.optString("message").ifBlank { "Invalid token" })
                body.optString("user_name")
            }
        }
    }

    suspend fun submitPlayingNow(token: String, artist: String, track: String, album: String?, durationMs: Long): Int {
        val metadata = trackMetadata(artist, track, album, durationMs, "")
        return post(token, "{\"listen_type\":\"playing_now\",\"payload\":[{$metadata}]}", "playing_now")
    }

    /** Submits one finished listen and reports the HTTP status. */
    suspend fun submitListen(
        token: String,
        artist: String,
        track: String,
        album: String?,
        durationSeconds: Int?,
        listenedAtSeconds: Long,
    ): Int {
        if (token.isBlank()) return 401
        val durationMs = (durationSeconds ?: 0).coerceAtLeast(0) * 1000L
        val listenedAt = if (listenedAtSeconds < MIN_LISTEN_TIMESTAMP) System.currentTimeMillis() / 1000L else listenedAtSeconds
        val metadata = trackMetadata(artist, track, album, durationMs, "")
        return post(token, "{\"listen_type\":\"single\",\"payload\":[{\"listened_at\":$listenedAt,$metadata}]}", "single")
    }

    private fun trackMetadata(artist: String, track: String, album: String?, durationMs: Long, extra: String): String {
        // The API rejects a zero or negative duration_ms, and it is optional.
        val durationPart = if (durationMs > 0) "\"duration_ms\":$durationMs," else ""
        val releasePart = album?.takeIf { it.isNotBlank() }?.let { "\"release_name\":\"${escapeJson(it)}\"," }.orEmpty()
        return "\"track_metadata\":{\"artist_name\":\"${escapeJson(artist)}\"," +
            "\"track_name\":\"${escapeJson(track)}\",$releasePart\"additional_info\":{" +
            "$durationPart$extra\"media_player\":\"Melo\",\"submission_client\":\"Melo\"}}"
    }

    private suspend fun post(token: String, bodyJson: String, label: String): Int = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(SUBMIT_URL)
                .post(bodyJson.toRequestBody("application/json".toMediaType()))
                .addHeader("Authorization", "Token $token")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) Log.w(TAG, "ListenBrainz $label refused: ${response.code}")
                response.code
            }
        } catch (failure: Exception) {
            Log.w(TAG, "ListenBrainz $label failed: ${failure.javaClass.simpleName}")
            HTTP_TRANSPORT_FAILURE
        }
    }

    internal fun escapeJson(s: String): String = buildString {
        for (c in s) {
            when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
            }
        }
    }

    internal const val MIN_LISTEN_TIMESTAMP = 1_033_430_400L
}

/**
 * The first credited artist, for services that do not handle joint credits well. A name with no
 * separator is kept whole, so "AC/DC" stays intact.
 */
internal fun String.primaryArtist(): String =
    split(PRIMARY_ARTIST_SEPARATOR, limit = 2).first().trim().ifBlank { this }

private val PRIMARY_ARTIST_SEPARATOR = Regex("""\s*,\s*|\s+&\s+|\s+＆\s+""")
