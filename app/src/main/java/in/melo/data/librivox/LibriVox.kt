/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.librivox

import android.util.Log
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.addons.AddonClient
import `in`.melo.data.addons.AddonConfig
import `in`.melo.data.addons.AddonStream
import `in`.melo.data.addons.AddonUris
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** A book as search lists it. */
data class AudiobookSummary(
    val id: String,
    val title: String,
    val author: String,
    /** As the catalogue writes it, `h:mm:ss`; blank when it gives none. */
    val runtime: String = "",
) {
    val coverUrl: String get() = LibriVox.coverOf(id)
}

/** One recorded section of a book: a chapter, or a few read together. */
data class AudiobookChapter(val fileName: String, val title: String, val durationSec: Int?)

data class Audiobook(
    val id: String,
    val title: String,
    val author: String,
    val description: String,
    val runtime: String,
    val language: String,
    val chapters: List<AudiobookChapter>,
) {
    val coverUrl: String get() = LibriVox.coverOf(id)
    val summary: AudiobookSummary get() = AudiobookSummary(id, title, author, runtime)

    /** Every chapter as a queue entry, in reading order. */
    fun tracks(): List<Music> = chapters.map { chapter ->
        Music(
            id = LibriVox.trackIdOf(id, chapter.fileName),
            title = chapter.title,
            subtitle = author,
            kind = MusicKind.Track,
            imageUrl = coverUrl,
            durationMs = (chapter.durationSec ?: 0) * 1000,
            album = title,
            quality = "MP3",
        )
    }
}

/** A page of search results, and whether asking for the next page can find more. */
data class AudiobookPage(val books: List<AudiobookSummary>, val hasMore: Boolean)

/**
 * LibriVox's public-domain audiobooks, read by volunteers. The recordings are kept in the
 * Internet Archive's `librivoxaudio` collection, which is searched (most listened first) and
 * read from directly: no account, no DRM, plain MP3 files.
 *
 * Chapters play as rows of a built-in add-on, `addon:librivox:<item>/<file>`, so the player
 * opens them through the add-on path and never falls back to a YouTube Music match.
 */
object LibriVox {
    const val ID = "librivox"
    const val NAME = "LibriVox"
    private const val TAG = "MeloLibriVox"
    private const val ARCHIVE = "https://archive.org"
    const val PAGE_SIZE = 30

    /** Stands in for an add-on in the resolver; never stored with the listener's add-ons. */
    val config = AddonConfig(id = ID, url = ARCHIVE, name = NAME, allowDownloads = true)

    private val client by lazy {
        AddonClient.client.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    /** Books whose title or author holds every word of [query]; with none, the most listened. */
    suspend fun search(query: String, page: Int = 1): AudiobookPage {
        val url = "$ARCHIVE/advancedsearch.php".toHttpUrl().newBuilder()
            .addQueryParameter("q", searchQuery(query))
            .apply { listOf("identifier", "title", "creator", "runtime").forEach { addQueryParameter("fl[]", it) } }
            .addQueryParameter("sort[]", "downloads desc")
            .addQueryParameter("rows", PAGE_SIZE.toString())
            .addQueryParameter("page", page.coerceAtLeast(1).toString())
            .addQueryParameter("output", "json")
            .build()
        val body = get(url) ?: throw java.io.IOException("LibriVox could not be reached.")
        return parseSearch(body, page)
    }

    /** The book [id] with its chapters, or null when the archive has no such recording. */
    suspend fun book(id: String): Audiobook? {
        if (!isItemId(id)) return null
        val body = get("$ARCHIVE/metadata/$id".toHttpUrl()) ?: throw java.io.IOException("LibriVox could not be reached.")
        return parseBook(id, body)
    }

    /** The file behind a chapter row; built from the row itself, without asking the network. */
    fun stream(trackId: String): AddonStream? {
        val (item, file) = splitTrackId(trackId) ?: return null
        return AddonStream(url = streamUrl(item, file), format = "MP3", codec = "mp3")
    }

    fun coverOf(id: String): String = "$ARCHIVE/services/img/$id"

    fun trackIdOf(item: String, fileName: String): String = AddonUris.trackId(ID, "$item/$fileName")

    /** The book a queue id belongs to, and the chapter file, when it is a LibriVox chapter. */
    fun chapterOf(queueId: String): Pair<String, String>? {
        val (addon, track) = AddonUris.split(queueId) ?: return null
        return if (addon == ID) splitTrackId(track) else null
    }

    internal fun splitTrackId(trackId: String): Pair<String, String>? {
        val item = trackId.substringBefore('/', "")
        val file = trackId.substringAfter('/', "")
        if (!isItemId(item) || !isChapterFile(file)) return null
        return item to file
    }

    internal fun streamUrl(item: String, file: String): String =
        "$ARCHIVE/download/".toHttpUrl().newBuilder().addPathSegment(item).addPathSegments(file).build().toString()

    private val ITEM_ID = Regex("[A-Za-z0-9._-]+")
    private fun isItemId(id: String) = id.isNotEmpty() && id.length <= 120 && ITEM_ID.matches(id) && id != "." && id != ".."
    private fun isChapterFile(file: String) = file.isNotBlank() && file.endsWith(".mp3", ignoreCase = true) &&
        file.split('/').none { it.isEmpty() || it == "." || it == ".." }

    /** The archive's query language takes field searches; the words are reduced to plain letters and digits. */
    internal fun searchQuery(query: String): String {
        val words = query.lowercase().split(Regex("[^\\p{L}\\p{N}']+")).map { it.trim('\'') }.filter { it.isNotEmpty() }.take(8)
        val base = "collection:librivoxaudio AND mediatype:audio"
        if (words.isEmpty()) return base
        val all = words.joinToString(" AND ")
        return "$base AND (title:($all) OR creator:($all))"
    }

    internal fun parseSearch(body: String, page: Int): AudiobookPage {
        val response = JSONObject(body).optJSONObject("response") ?: return AudiobookPage(emptyList(), false)
        val docs = response.optJSONArray("docs") ?: JSONArray()
        val books = (0 until docs.length()).mapNotNull { i ->
            val doc = docs.optJSONObject(i) ?: return@mapNotNull null
            val id = doc.optString("identifier").takeIf(::isItemId) ?: return@mapNotNull null
            val title = text(doc.opt("title")).ifBlank { return@mapNotNull null }
            AudiobookSummary(id, cleanTitle(title), text(doc.opt("creator")), text(doc.opt("runtime")))
        }
        val found = response.optInt("numFound", 0)
        return AudiobookPage(books, page * PAGE_SIZE < found)
    }

    internal fun parseBook(id: String, body: String): Audiobook? {
        val root = JSONObject(body)
        val meta = root.optJSONObject("metadata") ?: return null
        val files = root.optJSONArray("files") ?: return null
        val mp3s = (0 until files.length()).mapNotNull { files.optJSONObject(it) }
            .filter { it.optString("name").endsWith(".mp3", ignoreCase = true) && isChapterFile(it.optString("name")) }
        // The original encode (about 128 kbps) where there is one, the 64 kbps copy otherwise.
        val chosen = FORMAT_PREFERENCE.firstNotNullOfOrNull { format ->
            mp3s.filter { it.optString("format").equals(format, ignoreCase = true) }.takeIf { it.isNotEmpty() }
        } ?: mp3s
        val chapters = chosen
            .sortedWith(compareBy<JSONObject>({ trackNumber(it.optString("track")) ?: Int.MAX_VALUE }, { it.optString("name") }))
            .map { file ->
                val name = file.optString("name")
                AudiobookChapter(
                    fileName = name,
                    title = text(file.opt("title")).ifBlank { name.substringAfterLast('/').removeSuffix(".mp3").removeSuffix("_64kb") },
                    durationSec = parseLength(file.optString("length")),
                )
            }
        if (chapters.isEmpty()) return null
        return Audiobook(
            id = id,
            title = cleanTitle(text(meta.opt("title")).ifBlank { id }),
            author = text(meta.opt("creator")),
            description = plainText(text(meta.opt("description"))),
            runtime = text(meta.opt("runtime")),
            language = text(meta.opt("language")),
            chapters = chapters,
        )
    }

    private val FORMAT_PREFERENCE = listOf("VBR MP3", "128Kbps MP3", "64Kbps MP3")

    /** `"3/37"` or `"3"`. */
    internal fun trackNumber(track: String): Int? = track.substringBefore('/').trim().toIntOrNull()

    /** Seconds from `"1133.07"`, `"18:52"` or `"1:02:03"`. */
    internal fun parseLength(length: String): Int? {
        val value = length.trim().ifEmpty { return null }
        if (':' !in value) return value.toDoubleOrNull()?.takeIf { it > 0 }?.toInt()
        val parts = value.split(':').map { it.trim().toDoubleOrNull() ?: return null }
        if (parts.size > 3) return null
        return parts.fold(0.0) { total, part -> total * 60 + part }.toInt().takeIf { it > 0 }
    }

    /** The catalogue's titles are often suffixed with the project, which the page already says. */
    private fun cleanTitle(title: String): String = title.replace(Regex("\\s*\\((?:LibriVox|Librivox)[^)]*\\)\\s*$"), "").trim()

    /** Fields come as a string, or as a list of them. */
    private fun text(value: Any?): String = when (value) {
        is JSONArray -> (0 until value.length()).map { value.optString(it) }.filter(String::isNotBlank).joinToString(", ")
        null, JSONObject.NULL -> ""
        else -> value.toString()
    }.trim()

    /** Descriptions are HTML; the page shows them as plain paragraphs. */
    internal fun plainText(html: String): String = html
        .replace(Regex("(?i)<br\\s*/?>|</p>"), "\n")
        .replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ").replace("&quot;", "\"").replace("&#039;", "'").replace("&apos;", "'")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
        .lines().joinToString("\n") { it.trim() }
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()

    private suspend fun get(url: HttpUrl): String? = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) { Log.w(TAG, "HTTP ${response.code}"); null } else response.body?.string()
            }
        }.onFailure { Log.w(TAG, "request: ${it.javaClass.simpleName}") }.getOrNull()
    }
}
