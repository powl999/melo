/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.youtube

import `in`.melo.data.model.Song
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.time.LocalDate
import java.util.Locale

/** What the song info page shows besides what the track itself carries. Null fields read "unavailable". */
data class SongInfo(
    val album: String? = null,
    val releaseYear: String? = null,
    val releaseDate: String? = null,
    val views: String? = null,
    val likes: String? = null,
    val comments: String? = null,
    val failed: Boolean = false,
)

/** The upload's public counts, read off its watch page. Loaded only when the page is opened. */
object SongInfoRepository {
    private val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")

    /** The YouTube upload [song] plays from, or null for a file and a track with no YouTube Music id. */
    fun videoIdOf(song: Song): String? =
        (song.id.takeIf { it.startsWith(YTM_TRACK_PREFIX) }?.removePrefix(YTM_TRACK_PREFIX)?.substringBefore('?')
            // A Spotify track plays from the YouTube Music recording it was matched to.
            ?: TrackMatcher.known(song.id))?.takeIf(VIDEO_ID::matches)

    /** Blocking. Never throws but for cancellation: a page that cannot be read gives [SongInfo.failed]. */
    fun load(song: Song): SongInfo {
        val videoId = videoIdOf(song) ?: return SongInfo()
        return try {
            val request = Request.Builder()
                .url("https://www.youtube.com/watch?v=$videoId&hl=${YouTubeMusic.catalogueLanguage()}")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
                // "Reject all": answers the consent question an EU request is redirected to, opts into nothing.
                .header("Cookie", "SOCS=CAI")
                .build()
            val counts = YouTubeMusic.http.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "YouTube answered ${response.code}." }
                parse(response.body?.string().orEmpty(), videoId)
            }
            // The album the track is linked to, and its year from the album page.
            var album: String? = song.album.takeIf(String::isNotBlank)
            var year: String? = null
            val linked = runCatching {
                val link = YouTubePages.relations(videoId, song.title, song.artist)?.album
                album = album ?: link?.title
                link?.id?.removePrefix(YTM_ALBUM_PREFIX)?.let { id ->
                    val detail = YouTubePages.album(id)
                    album = album ?: detail.item.title
                    year = detail.item.note.takeIf { it.matches(Regex("(?:19|20)[0-9]{2}")) }
                }
            }
            counts.copy(album = album, releaseYear = year, failed = counts.failed || linked.isFailure)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            SongInfo(failed = true)
        }
    }

    internal fun parse(html: String, videoId: String): SongInfo {
        val scripts = Jsoup.parse(html).select("script").map { it.data() }
        val player = scripts.firstNotNullOfOrNull { extract(it, "ytInitialPlayerResponse") } ?: error("Missing player metadata")
        val details = player.optJSONObject("videoDetails") ?: JSONObject()
        check(details.optString("videoId") == videoId) { "Metadata belongs to another track" }
        val data = scripts.firstNotNullOfOrNull { extract(it, "ytInitialData") }
        // Only the playing video's own renderer: the recommendations beside it carry counts as well.
        val primary = data?.find("videoPrimaryInfoRenderer")?.firstOrNull()
        val oldLike = primary?.find("toggleButtonRenderer")?.firstOrNull {
            it.optJSONObject("defaultIcon")?.optString("iconType") == "LIKE"
        }?.optJSONObject("defaultText")?.text()
        val newLike = primary?.find("likeButtonViewModel")?.firstOrNull()
            ?.find("buttonViewModel")?.firstOrNull()?.optString("title")?.takeIf(String::isNotBlank)
        val comments = data?.find("commentsHeaderRenderer")?.firstNotNullOfOrNull { it.optJSONObject("countText")?.text()?.withCount() }
            ?: data?.find("commentsEntryPointHeaderRenderer")?.firstOrNull()?.optJSONObject("commentCount")?.text()?.withCount()
            ?: data?.find("engagementPanelSectionListRenderer")?.firstOrNull {
                it.optString("targetId") == "engagement-panel-comments-section" || it.optString("panelIdentifier") == "engagement-panel-comments-section"
            }?.find("engagementPanelTitleHeaderRenderer")?.firstOrNull()?.optJSONObject("contextualInfo")?.text()?.withCount()
        return SongInfo(
            releaseDate = releaseDate(details.optString("shortDescription")),
            views = details.optString("viewCount").takeIf { it.toLongOrNull()?.let { n -> n >= 0 } == true }?.let(::compactCount),
            likes = (newLike ?: oldLike)?.withCount(),
            comments = comments,
            failed = data == null,
        )
    }

    /** Catalogue uploads say so in their description; an upload date describes the video, never the recording. */
    private fun releaseDate(description: String?): String? {
        val date = description?.lineSequence()?.firstNotNullOfOrNull { line ->
            Regex("Released on:\\s*(\\d{4}-\\d{2}-\\d{2})", RegexOption.IGNORE_CASE).matchEntire(line.trim())?.groupValues?.get(1)
        } ?: return null
        return runCatching { LocalDate.parse(date).toString() }.getOrNull()
    }

    /** 950 → "950", 1234 → "1.2K", 2345678 → "2.3M": truncated, never rounded up. */
    internal fun compactCount(raw: String): String {
        val n = raw.toLongOrNull()?.takeIf { it >= 0 } ?: return raw
        val (unit, suffix) = when {
            n >= 1_000_000_000 -> 1_000_000_000L to "B"
            n >= 1_000_000 -> 1_000_000L to "M"
            n >= 1_000 -> 1_000L to "K"
            else -> return n.toString()
        }
        val whole = n / unit
        if (whole >= 10) return "$whole$suffix"
        val tenth = n % unit * 10 / unit
        return if (tenth == 0L) "$whole$suffix" else "$whole.$tenth$suffix"
    }

    /** The script's `name = {…}` object: balanced, so braces inside titles and trailing statements do not matter. */
    private fun extract(script: String, name: String): JSONObject? {
        val assignment = Regex("(?:var\\s+)?$name\\s*=\\s*").find(script) ?: return null
        val start = assignment.range.last + 1
        if (script.getOrNull(start) != '{') return null
        var depth = 0
        var quoted = false
        var escaped = false
        for (i in start until script.length) {
            val c = script[i]
            if (quoted) {
                if (escaped) escaped = false else if (c == '\\') escaped = true else if (c == '"') quoted = false
            } else when (c) {
                '"' -> quoted = true
                '{' -> depth++
                '}' -> if (--depth == 0) return runCatching { JSONObject(script.substring(start, i + 1)) }.getOrNull()
            }
        }
        return null
    }

    private fun String.withCount(): String? = takeIf { it.any(Char::isDigit) }

    private fun JSONObject.text(): String? = (optString("simpleText").takeIf(String::isNotBlank)
        ?: optJSONArray("runs")?.let { runs -> (0 until runs.length()).joinToString("") { runs.optJSONObject(it)?.optString("text").orEmpty() } })
        ?.takeIf(String::isNotBlank)

    /** Every object under [key], this one's own first, at any depth. */
    private fun Any?.find(key: String): List<JSONObject> = when (this) {
        is JSONObject -> listOfNotNull(optJSONObject(key)) + keys().asSequence().toList().flatMap { opt(it).find(key) }
        is JSONArray -> (0 until length()).flatMap { opt(it).find(key) }
        else -> emptyList()
    }
}
