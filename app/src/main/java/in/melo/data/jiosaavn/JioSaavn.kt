/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.jiosaavn

import android.util.Log
import `in`.melo.data.addons.AddonClient
import `in`.melo.data.addons.AddonConfig
import `in`.melo.data.addons.AddonStream
import `in`.melo.data.addons.AddonTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.IOException
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

@Serializable
internal data class SaavnArtist(val id: String = "", val name: String = "")

@Serializable
internal data class SaavnArtistMap(@SerialName("primary_artists") val primaryArtists: List<SaavnArtist> = emptyList())

@Serializable
internal data class SaavnMoreInfo(
    @SerialName("album_id") val albumId: String = "",
    val album: String = "",
    @SerialName("encrypted_media_url") val encryptedMediaUrl: String = "",
    /** Seconds, as a string. */
    val duration: String = "",
    /** `"true"` when a 320 kbps file exists. Often false, and asking the CDN for one anyway gets nothing. */
    @SerialName("320kbps") val has320: String = "",
    val artistMap: SaavnArtistMap = SaavnArtistMap(),
) {
    val supports320: Boolean get() = has320.equals("true", ignoreCase = true)
}

@Serializable
internal data class SaavnSong(
    val id: String = "",
    val title: String = "",
    val image: String = "",
    /** `"1"` or `"0"`. */
    @SerialName("explicit_content") val explicitContent: String = "",
    @SerialName("more_info") val moreInfo: SaavnMoreInfo = SaavnMoreInfo(),
) {
    val isExplicit: Boolean get() = explicitContent == "1" || explicitContent.equals("true", ignoreCase = true)
}

@Serializable
internal data class SaavnSearch(val results: List<SaavnSong> = emptyList())

/** A CDN address and the bitrate it really serves, when the address says. */
internal data class SaavnStream(val url: String, val kbps: Int?)

private val RENDITION = Regex("_(48|96|160|320)\\.(mp4|aac|mp3)(?=[?#]|$)", RegexOption.IGNORE_CASE)

/**
 * The best file the track has, keeping any query after the name. The catalogue names the 96 kbps
 * file and says whether a 320 one exists beside it; only then is the name rewritten. An address
 * that names no rendition is passed on as it is, with no bitrate claimed for it.
 */
internal fun selectBestSaavnStream(decryptedUrl: String, supports320: Boolean): SaavnStream? {
    if (decryptedUrl.isBlank()) return null
    val rendition = RENDITION.find(decryptedUrl) ?: return SaavnStream(decryptedUrl, null)
    val offered = rendition.groupValues[1].toInt()
    if (!supports320) return SaavnStream(decryptedUrl, offered)
    return SaavnStream(decryptedUrl.replaceRange(rendition.range, "_320.${rendition.groupValues[2]}"), 320)
}

/** Uncensored rows ahead of their clean duplicates, the order otherwise kept. */
internal fun prioritizeExplicit(songs: List<SaavnSong>): List<SaavnSong> = songs.sortedByDescending { it.isExplicit }

/** The 500 px cover over https, from the 50 or 150 px one search answers with. */
internal fun saavnArtwork(image: String): String? = image.ifBlank { null }
    ?.replace(Regex("150x150|50x50"), "500x500")
    ?.replace(Regex("^http://"), "https://")

/**
 * JioSaavn's public catalogue, as a built-in source beside the listener's add-ons: searched from the
 * Add-ons tab, and a fallback for Direct Source Stream. AAC up to 320 kbps; no account, no DRM.
 */
object JioSaavn {
    const val ID = "jiosaavn"
    const val NAME = "JioSaavn"
    private const val TAG = "MeloJioSaavn"
    private const val API = "https://www.jiosaavn.com/api.php"
    private const val DES_KEY = "38346591"

    /** At or under this, the file is worse than the YouTube Music copy it would replace. */
    internal const val MIN_USABLE_KBPS = 96

    /** Stands in for an add-on in the resolver and in rows; never stored with the listener's add-ons. */
    val config = AddonConfig(id = ID, url = API, name = NAME, allowDownloads = true)

    private val json = Json { isLenient = true; ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }

    private val client by lazy {
        AddonClient.client.newBuilder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    /** Up to ten rows for [query], explicit versions first. */
    suspend fun search(query: String): List<AddonTrack> {
        val body = call("search.getResults", "q" to query, "p" to "1", "n" to "10")
        val found = runCatching { json.decodeFromString(SaavnSearch.serializer(), body).results }
            .onFailure { Log.w(TAG, "search: ${it.javaClass.simpleName}") }
            .getOrDefault(emptyList())
        return prioritizeExplicit(found).filter { it.id.isNotBlank() && it.title.isNotBlank() }.map(::rowOf)
    }

    /** The playable file of track [id], or null when it has none worth playing. */
    suspend fun stream(id: String): AddonStream? {
        val body = call("song.getDetails", "pids" to id)
        // Details come keyed by the id asked for, not in the `songs` list search uses; both are read.
        val song = runCatching {
            val root = json.parseToJsonElement(body) as? JsonObject ?: return null
            val element = (root["songs"] as? JsonArray)?.firstOrNull() ?: root.values.firstOrNull { it is JsonObject } ?: return null
            json.decodeFromJsonElement(SaavnSong.serializer(), element)
        }.onFailure { Log.w(TAG, "details: ${it.javaClass.simpleName}") }.getOrNull() ?: return null
        val best = selectBestSaavnStream(decrypt(song.moreInfo.encryptedMediaUrl), song.moreInfo.supports320) ?: return null
        if (best.kbps != null && best.kbps <= MIN_USABLE_KBPS) {
            Log.d(TAG, "'${song.title}' has only ${best.kbps} kbps; not played")
            return null
        }
        return AddonStream(url = best.url, format = "AAC", codec = "aac", bitrate = best.kbps?.toDouble())
    }

    internal fun rowOf(song: SaavnSong) = AddonTrack(
        id = song.id,
        title = song.title.unescaped(),
        artist = song.moreInfo.artistMap.primaryArtists.joinToString(", ") { it.name.unescaped() },
        album = song.moreInfo.album.unescaped(),
        duration = song.moreInfo.duration.toDoubleOrNull(),
        artworkURL = saavnArtwork(song.image),
        format = "AAC",
        audioQuality = if (song.moreInfo.supports320) "320 kbps" else "",
    )

    /** Throws when the catalogue cannot be reached: that says nothing about whether it has the song. */
    private suspend fun call(method: String, vararg params: Pair<String, String>): String = withContext(Dispatchers.IO) {
        val url: HttpUrl = API.toHttpUrl().newBuilder()
            .addQueryParameter("__call", method)
            .addQueryParameter("_format", "json")
            .addQueryParameter("_marker", "0")
            .addQueryParameter("api_version", "4")
            .addQueryParameter("ctx", "android")
            .apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }
            .build()
        val request = Request.Builder().url(url)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            // The catalogue answers by region; these ask for the Indian one, where it is complete.
            .header("X-Forwarded-For", "49.36.0.1")
            .header("X-Real-IP", "49.36.0.1")
            .header("Accept-Language", "en-IN,en;q=0.9")
            .header("Cookie", "explicit_content=1")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("$method: HTTP ${response.code}")
            response.body?.string() ?: throw IOException("$method: empty answer")
        }
    }

    /** The media address is DES-encrypted with the catalogue's published key. */
    internal fun decrypt(encrypted: String): String {
        if (encrypted.isBlank()) return ""
        return runCatching {
            val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(DES_KEY.toByteArray(Charsets.UTF_8), "DES"))
            String(cipher.doFinal(Base64.getMimeDecoder().decode(encrypted.trim())), Charsets.UTF_8).trim()
        }.onFailure { Log.w(TAG, "decrypt: ${it.javaClass.simpleName}") }.getOrDefault("")
    }

    /** Search titles arrive HTML-escaped (`&quot;`, `&amp;`). */
    private fun String.unescaped(): String = replace("&quot;", "\"").replace("&#039;", "'").replace("&apos;", "'")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")

    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
}
