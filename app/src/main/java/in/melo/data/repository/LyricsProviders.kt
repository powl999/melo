/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.repository

import androidx.annotation.StringRes
import `in`.melo.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.util.Base64
import java.util.Locale
import kotlin.math.abs

/**
 * The third-party lyrics services, in their default order. Each one receives the
 * title, artist, album and duration of the track, and nothing else, except that
 * [AMLL] files its lyrics by Spotify's track ID and is asked for that one.
 * [wordTimed] says whether it can return a timing for every word. A [late] one is asked only
 * while the others have no word timings yet.
 */
enum class LyricsProvider(val key: String, val label: String, @StringRes val detail: Int, val wordTimed: Boolean, val late: Boolean = false) {
    LRC_RED("lrcred", "lrc.red", R.string.lyrics_provider_lrcred, true),
    BETTER_LYRICS("betterlyrics", "BetterLyrics", R.string.lyrics_provider_betterlyrics, true),
    AMLL("amll", "AMLL", R.string.lyrics_provider_amll, true),
    LYRICS_PLUS("lyricsplus", "LyricsPlus", R.string.lyrics_provider_lyricsplus, true),
    UNISON("unison", "Unison", R.string.lyrics_provider_unison, true),
    LRCLIB("lrclib", "LRCLIB", R.string.lyrics_provider_lrclib, false),
    APPLE("apple", "Apple Music", R.string.lyrics_provider_apple, true, late = true),
    LRCMUX("lrcmux", "lrcmux", R.string.lyrics_provider_lrcmux, true, late = true),
    QQ("qq", "QQ Music", R.string.lyrics_provider_qq, true, late = true),
    NETEASE("netease", "NetEase", R.string.lyrics_provider_netease, true, late = true),
    KUGOU("kugou", "KuGou", R.string.lyrics_provider_kugou, true, late = true),
    SYNCLRC("synclrc", "SyncLRC", R.string.lyrics_provider_synclrc, true, late = true);

    companion object {
        fun of(key: String): LyricsProvider? = entries.firstOrNull { it.key == key }
    }
}

/** What a provider is asked: names as the catalogue shows them and a length in whole seconds. */
data class LyricsQuery(val title: String, val artist: String, val album: String, val seconds: Int, val spotifyId: String = "")

/**
 * The requests behind [LyricsProvider]. Every answer is returned as the raw document
 * (Apple-style TTML, enhanced LRC with word stamps, plain LRC or plain text), which
 * [in.melo.utils.LyricsUtils.parseLyrics] reads, so the saved copy keeps its word timings.
 */
internal class LyricsProviders(private val client: OkHttpClient) {
    @Volatile private var lyricsPlusHost: String? = null
    /** The last NetEase search, which two providers start from. */
    @Volatile private var netEaseFound: Pair<LyricsQuery, String?>? = null

    suspend fun fetch(provider: LyricsProvider, query: LyricsQuery): String? = when (provider) {
        LyricsProvider.LRC_RED -> lrcRed(query)
        LyricsProvider.BETTER_LYRICS -> betterLyrics(query)
        LyricsProvider.LYRICS_PLUS -> lyricsPlus(query)
        LyricsProvider.UNISON -> unison(query)
        LyricsProvider.LRCLIB -> null // Asked by LyricsRepository, which also offers its search results.
        LyricsProvider.KUGOU -> kuGou(query)
        LyricsProvider.AMLL -> amll(query)
        LyricsProvider.APPLE -> apple(query)
        LyricsProvider.LRCMUX -> lrcmux(query)
        LyricsProvider.QQ -> qq(query)
        LyricsProvider.NETEASE -> netEase(query)
        LyricsProvider.SYNCLRC -> syncLrc(query)
    }

    /** Apple-timed TTML filed by ISRC: a search for the recording, then its document. */
    private suspend fun lrcRed(query: LyricsQuery): String? {
        val search = "https://lrc.red/search.json".toHttpUrl().newBuilder()
            .addQueryParameter("q", "${query.title} ${query.artist}".trim()).build()
        val hits = get(search.toString())?.let { runCatching { JSONObject(it).optJSONArray("hits") }.getOrNull() } ?: return null
        val isrc = LyricsMatching.pickRecording(
            (0 until hits.length()).map { hits.getJSONObject(it) }.map {
                LyricsMatching.Candidate(it.optString("isrc"), it.optString("title"), it.optString("artist"), it.optDouble("duration", -1.0))
            },
            query,
        ) ?: return null
        return get("https://lrc.red/s/$isrc.ttml")?.takeIf(LyricsMatching::looksLikeTtml)
    }

    private suspend fun betterLyrics(query: LyricsQuery): String? {
        val url = "https://lyrics-api.boidu.dev/getLyrics".toHttpUrl().newBuilder()
            .addQueryParameter("s", query.title).addQueryParameter("a", query.artist)
            .apply {
                if (query.seconds > 0) addQueryParameter("d", query.seconds.toString())
                if (query.album.isNotBlank()) addQueryParameter("al", query.album)
            }.build()
        val body = get(url.toString()) ?: return null
        return runCatching { JSONObject(body).optString("ttml") }.getOrNull()?.takeIf(LyricsMatching::looksLikeTtml)
    }

    /**
     * Community mirrors of one backend, most of them down at any moment: the one that answered last
     * time is asked alone, then the others all at once, and the first real answer is kept.
     */
    private suspend fun lyricsPlus(query: LyricsQuery): String? {
        suspend fun ask(host: String): String? {
            val url = "$host/v2/lyrics/get".toHttpUrl().newBuilder()
                .addQueryParameter("title", query.title).addQueryParameter("artist", query.artist)
                .apply {
                    if (query.seconds > 0) addQueryParameter("duration", query.seconds.toString())
                    if (query.album.isNotBlank()) addQueryParameter("album", query.album)
                }.build()
            return get(url.toString())?.let(LyricsMatching::lyricsPlusToLrc)
        }
        lyricsPlusHost?.let { host -> ask(host)?.let { return it } }
        return withTimeoutOrNull(8_000) {
            channelFlow {
                LYRICS_PLUS_MIRRORS.filter { it != lyricsPlusHost }.forEach { host ->
                    launch { ask(host)?.let { send(host to it) } }
                }
            }.firstOrNull()
        }?.let { (host, lrc) -> lyricsPlusHost = host; lrc }
    }

    private suspend fun unison(query: LyricsQuery): String? {
        val url = "https://unison.boidu.dev/lyrics".toHttpUrl().newBuilder()
            .addQueryParameter("song", query.title).addQueryParameter("artist", query.artist)
            .apply {
                if (query.album.isNotBlank()) addQueryParameter("album", query.album)
                if (query.seconds > 0) addQueryParameter("duration", query.seconds.toString())
            }.build()
        val json = get(url.toString())?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return null
        if (!json.optBoolean("success")) return null
        return json.optJSONObject("data")?.optString("lyrics")?.takeIf { it.isNotBlank() && it != "null" }
    }

    /** A lyrics search near the track's length, then the word-timed file of the match, or its plain LRC. */
    private suspend fun kuGou(query: LyricsQuery): String? {
        // KuGou reads "artist - title", in that order, and finds nothing when several artists are named.
        val title = LyricsMatching.withoutBrackets(query.title)
        return kuGou(query, "${LyricsMatching.firstArtist(query.artist)} - $title") ?: kuGou(query, title)
    }

    private suspend fun kuGou(query: LyricsQuery, keyword: String): String? {
        val search = "https://lyrics.kugou.com/search".toHttpUrl().newBuilder()
            .addQueryParameter("ver", "1").addQueryParameter("man", "yes").addQueryParameter("client", "pc")
            .addQueryParameter("keyword", keyword)
            .apply { if (query.seconds > 0) addQueryParameter("duration", (query.seconds * 1000L).toString()) }
            .build()
        val candidates = getJson(search.toString())?.optJSONArray("candidates").objects()
        val match = LyricsMatching.pick(candidates.map {
            LyricsMatching.Candidate(it.optString("id"), it.optString("song"), it.optString("singer"), it.optDouble("duration", -1000.0) / 1000)
        }, query) ?: return null
        val accessKey = candidates.first { it.optString("id") == match }.optString("accesskey")
        suspend fun file(format: String): ByteArray? {
            val download = "https://lyrics.kugou.com/download".toHttpUrl().newBuilder()
                .addQueryParameter("ver", "1").addQueryParameter("client", "pc").addQueryParameter("fmt", format)
                .addQueryParameter("charset", "utf8").addQueryParameter("id", match).addQueryParameter("accesskey", accessKey).build()
            val content = getJson(download.toString())?.optString("content")?.takeIf(String::isNotEmpty) ?: return null
            return runCatching { Base64.getDecoder().decode(content) }.getOrNull()
        }
        return file("krc")?.let(LyricsFormats::openKrc)?.let(LyricsFormats::krcToLrc)?.let { LyricsMatching.withoutCredits(it, query) }
            ?: file("lrc")?.let { LyricsMatching.withoutCredits(String(it, Charsets.UTF_8), query) }
    }

    /** An open collection of TTML files named after the track's ID on Spotify or NetEase. */
    private suspend fun amll(query: LyricsQuery): String? {
        suspend fun file(folder: String, id: String) =
            get("https://raw.githubusercontent.com/amll-dev/amll-ttml-db/main/$folder/$id.ttml")?.takeIf(LyricsMatching::looksLikeTtml)
        if (query.spotifyId.isNotEmpty()) file("spotify-lyrics", query.spotifyId)?.let { return it }
        return netEaseId(query)?.let { file("ncm-lyrics", it) }
    }

    /** The recording's number in Apple's public catalogue, then the lyrics filed under it. */
    private suspend fun apple(query: LyricsQuery): String? {
        val search = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
            .addQueryParameter("term", "${query.title} ${query.artist}".trim())
            .addQueryParameter("entity", "song").addQueryParameter("limit", "10")
            .apply { Locale.getDefault().country.takeIf { it.length == 2 }?.let { addQueryParameter("country", it) } }.build()
        val id = LyricsMatching.pick(getJson(search.toString())?.optJSONArray("results").objects().map {
            LyricsMatching.Candidate(it.optString("trackId"), it.optString("trackName"), it.optString("artistName"), it.optDouble("trackTimeMillis", -1000.0) / 1000)
        }, query) ?: return null
        val json = getJson("https://lyrics.paxsenix.org/apple-music/lyrics?id=$id") ?: return null
        return json.optString("ttmlContent").takeIf(LyricsMatching::looksLikeTtml)
            ?: sequenceOf("elrc", "lrc", "plain").map(json::optString).firstOrNull { it.isNotBlank() && it != "null" }
    }

    private suspend fun lrcmux(query: LyricsQuery): String? {
        val url = "https://api.lrcmux.dev/get".toHttpUrl().newBuilder()
            .addQueryParameter("title", query.title).addQueryParameter("artist", query.artist)
            .addQueryParameter("sources", "!kugou") // Asked on its own, so that its switch is respected.
            .apply {
                if (query.album.isNotBlank()) addQueryParameter("album", query.album)
                if (query.seconds > 0) addQueryParameter("duration", query.seconds.toString())
            }.build()
        val json = getJson(url.toString()) ?: return null
        val track = json.optJSONObject("track") ?: return null
        LyricsMatching.pick(listOf(LyricsMatching.Candidate("found", track.optString("title"), track.optString("artist"), track.optDouble("duration", -1.0))),
            query, anyArtist = true) ?: return null
        return json.optJSONArray("lines")?.let(LyricsFormats::lrcmuxToLrc)
    }

    /** A quick search that gives IDs only, then the details and lyrics of its closest names in one request. */
    private suspend fun qq(query: LyricsQuery): String? {
        suspend fun search(words: String): List<Long> {
            val url = "https://c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg".toHttpUrl().newBuilder()
                .addQueryParameter("format", "json").addQueryParameter("key", words).build()
            val named = getJson(url.toString(), QQ_SITE)?.optJSONObject("data")?.optJSONObject("song")?.optJSONArray("itemlist").objects()
                .map { LyricsMatching.Candidate(it.optString("id"), it.optString("name"), it.optString("singer"), -1.0) }
            return LyricsMatching.matching(named, query, anyArtist = true).mapNotNull { it.id.toLongOrNull() }.take(3)
        }
        val title = LyricsMatching.withoutBrackets(query.title)
        // An artist's name in another script finds nothing here, where the title alone does.
        val ids = search("$title ${LyricsMatching.firstArtist(query.artist)}".trim()).ifEmpty { search(title) }
        if (ids.isEmpty()) return null
        val ask = JSONObject().put("comm", JSONObject().put("ct", "19").put("cv", "1859").put("uin", "0"))
        ids.forEach { id ->
            ask.put("song$id", JSONObject().put("module", "music.pf_song_detail_svr").put("method", "get_song_detail_yqq")
                .put("param", JSONObject().put("song_id", id).put("song_type", 0)))
            ask.put("lyric$id", JSONObject().put("module", "music.musichallSong.PlayLyricInfo").put("method", "GetPlayLyricInfo")
                .put("param", JSONObject().put("songID", id).put("crypt", 1).put("ct", 19).put("cv", 1859).put("qrc", 1).put("trans", 0).put("roma", 0).put("type", 0)))
        }
        // This server drops a connection now and then; the same request goes through the second time.
        suspend fun reply() = getJson("https://u.y.qq.com/cgi-bin/musicu.fcg", QQ_SITE, ask.toString())
        val reply = reply() ?: reply() ?: return null
        val match = LyricsMatching.pick(ids.mapNotNull { id ->
            val track = reply.optJSONObject("song$id")?.optJSONObject("data")?.optJSONObject("track_info") ?: return@mapNotNull null
            LyricsMatching.Candidate("$id", track.optString("name"), track.optJSONArray("singer").names(), track.optDouble("interval", -1.0))
        }, query) ?: return null
        val file = reply.optJSONObject("lyric$match")?.optJSONObject("data")?.optString("lyric") ?: return null
        return LyricsFormats.openQrc(file)?.let(LyricsFormats::qrcToLrc)?.let { LyricsMatching.withoutCredits(it, query) }
    }

    private suspend fun netEaseId(query: LyricsQuery): String? {
        netEaseFound?.takeIf { it.first == query }?.let { return it.second }
        val search = "https://music.163.com/api/search/get".toHttpUrl().newBuilder().addQueryParameter("type", "1").addQueryParameter("limit", "10")
            .addQueryParameter("s", "${LyricsMatching.withoutBrackets(query.title)} ${query.artist}".trim()).build()
        val songs = (getJson(search.toString(), NETEASE_SITE) ?: return null).optJSONObject("result")?.optJSONArray("songs").objects()
        val id = LyricsMatching.pick(songs.map {
            LyricsMatching.Candidate(it.optString("id"), it.optString("name"), it.optJSONArray("artists").names(), it.optDouble("duration", -1000.0) / 1000)
        }, query)
        netEaseFound = query to id
        return id
    }

    private suspend fun netEase(query: LyricsQuery): String? {
        val id = netEaseId(query) ?: return null
        val json = getJson("https://music.163.com/api/song/lyric/v1?id=$id&cp=false&tv=0&lv=0&rv=0&kv=0&yv=0&ytv=0&yrv=0", NETEASE_SITE) ?: return null
        fun text(name: String) = json.optJSONObject(name)?.optString("lyric")?.takeIf(String::isNotBlank)
        return text("yrc")?.let(LyricsFormats::yrcToLrc)?.let { LyricsMatching.withoutCredits(it, query) }
            ?: text("lrc")?.let { LyricsMatching.withoutCredits(it, query) }
    }

    private suspend fun syncLrc(query: LyricsQuery): String? {
        val url = "https://api.synclrc.dev/lyrics".toHttpUrl().newBuilder()
            .addQueryParameter("track", query.title).addQueryParameter("artist", query.artist)
            .apply { if (query.seconds > 0) addQueryParameter("duration", query.seconds.toString()) }.build()
        val json = getJson(url.toString()) ?: return null
        LyricsMatching.pick(listOf(LyricsMatching.Candidate("found", json.optString("track"), json.optString("artist"), json.optDouble("duration", -1.0))),
            query, anyArtist = true) ?: return null
        return sequenceOf("karaoke", "synced", "plain").map(json::optString).firstOrNull { it.isNotBlank() && it != "null" }
    }

    private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull(::optJSONObject)
    private fun JSONArray?.names(): String = objects().joinToString(", ") { it.optString("name") }

    private suspend fun getJson(url: String, site: String? = null, body: String? = null): JSONObject? =
        get(url, site, body)?.let { runCatching { JSONObject(it) }.getOrNull() }

    /** [site] is the page a service expects its requests to come from; [body] makes the request a POST. */
    private suspend fun get(url: String, site: String? = null, body: String? = null): String? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(url).header("User-Agent", "Melo").header("Accept", "application/json")
            site?.let { request.header("Referer", it) }
            body?.let { request.post(it.toRequestBody("application/json".toMediaType())) }
            client.newCall(request.build()).execute().use { response -> if (response.isSuccessful) response.body?.string() else null }
        }.getOrNull()
    }

    private companion object {
        const val QQ_SITE = "https://y.qq.com/"
        const val NETEASE_SITE = "https://music.163.com/"
        val LYRICS_PLUS_MIRRORS = listOf(
            "https://lyricsplus.prjktla.my.id",
            "https://lyricsplus.atomix.one",
            "https://lyricsplus.binimum.org",
            "https://lyricsplus.prjktla.workers.dev",
            "https://lyricsplus-seven.vercel.app",
            "https://lyrics-plus-backend.vercel.app",
        )
    }
}

/** The parts of the providers that need no network, kept apart so they can be tested. */
internal object LyricsMatching {
    data class Candidate(val id: String, val title: String, val artist: String, val seconds: Double)

    private val ISRC = Regex("[A-Z]{2}[A-Z0-9]{3}\\d{7}")
    private val BRACKETS = Regex("[(\\[（][^)\\]）]*[)\\]）]")
    private val ARTIST_SPLIT = Regex("\\s*(?:,|&|;|/|\\s+and\\s+|\\s+x\\s+|\\s+feat\\.?\\s+|\\s+ft\\.?\\s+|\\s+with\\s+)\\s*", RegexOption.IGNORE_CASE)

    /** Words that make a bracket or a " - " suffix name a different recording, not a reissue. */
    private val VERSION_WORDS = setOf(
        "live", "remix", "mix", "acoustic", "unplugged", "instrumental", "karaoke", "cappella", "acapella",
        "demo", "edit", "version", "cover", "sped", "slowed", "reverb", "nightcore", "extended", "orchestral",
    )

    /** The ISRC of the search hit that is this recording, or null when none clearly is. See [matching]. */
    fun pickRecording(hits: List<Candidate>, query: LyricsQuery): String? = pick(hits.filter { ISRC.matches(it.id) }, query, otherScripts = false)

    /** The ID of the closest in length of the hits that are [matching]. */
    fun pick(hits: List<Candidate>, query: LyricsQuery, anyArtist: Boolean = false, otherScripts: Boolean = true): String? =
        matching(hits, query, anyArtist, otherScripts).minByOrNull { gap(it, query) }?.id

    /**
     * The hits that are this recording: same title outside brackets, the same version words, a shared
     * artist and a length within three seconds. With [otherScripts], an artist written in another
     * script passes when both lengths are known. [anyArtist] leaves the artist to a service that
     * was asked for it by name but may credit only one of several.
     */
    fun matching(hits: List<Candidate>, query: LyricsQuery, anyArtist: Boolean = false, otherScripts: Boolean = true): List<Candidate> {
        val title = core(query.title)
        val version = versionWords(query.title)
        val artists = artists(query.artist)
        return hits.filter { hit ->
            hit.id.isNotBlank() && core(hit.title) == title && versionWords(hit.title) == version && gap(hit, query) <= 3.0 &&
                (anyArtist || artists.isEmpty() || artists(hit.artist).any { it in artists } ||
                    otherScripts && query.seconds > 0 && hit.seconds > 0 && latin(hit.artist) != latin(query.artist))
        }
    }

    private fun gap(hit: Candidate, query: LyricsQuery) = if (query.seconds > 0 && hit.seconds > 0) abs(hit.seconds - query.seconds) else 0.0
    private fun latin(value: String) = value.any { it.isLetter() && Character.UnicodeScript.of(it.code) == Character.UnicodeScript.LATIN }

    fun firstArtist(value: String): String = value.split(ARTIST_SPLIT).firstOrNull(String::isNotBlank)?.trim() ?: value

    fun withoutBrackets(value: String): String = value.replace(BRACKETS, "").trim().ifEmpty { value }

    fun looksLikeTtml(value: String): Boolean = value.contains("<tt", ignoreCase = true) && value.contains("<p", ignoreCase = true)

    /**
     * LyricsPlus' JSON as enhanced LRC: each line stamped, each syllable stamped, and spaces kept
     * where the service put them, since they are what joins syllables into words.
     */
    fun lyricsPlusToLrc(body: String): String? {
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val lines = json.optJSONArray("lyrics") ?: return null
        // Untimed lyrics ("None", every line at 0) are plain text: stamped, they would all
        // land on one moment and pass for synced lyrics that never move.
        val untimed = json.optString("type").equals("None", ignoreCase = true) ||
            (0 until lines.length()).all { (lines.optJSONObject(it)?.optLong("time") ?: 0L) == 0L }
        if (untimed) {
            return (0 until lines.length())
                .mapNotNull { lines.optJSONObject(it)?.optString("text")?.replace('\n', ' ')?.trim() }
                .filter { it.isNotEmpty() && !UNTIMED_HEADER.matches(it) }
                .joinToString("\n")
                .takeIf { it.isNotBlank() }
        }
        val out = buildString {
            for (index in 0 until lines.length()) {
                val line = lines.optJSONObject(index) ?: continue
                if (!line.has("time")) continue
                val start = line.optLong("time")
                val syllables = line.optJSONArray("syllabus") ?: JSONArray()
                val body = if (syllables.length() > 0) buildString {
                    for (s in 0 until syllables.length()) {
                        val syllable = syllables.optJSONObject(s) ?: continue
                        val text = syllable.optString("text").replace('\n', ' ')
                        if (text.isBlank()) { if (text.isNotEmpty()) append(' '); continue }
                        append('<').append(stamp(syllable.optLong("time", start))).append('>').append(text)
                    }
                } else line.optString("text").replace('\n', ' ')
                if (body.isBlank()) continue
                append('[').append(stamp(start)).append(']').append(body.trimEnd()).append('\n')
            }
        }
        return out.takeIf { it.isNotBlank() }
    }

    /** The "Lyrics :" heading some untimed documents open with. */
    private val UNTIMED_HEADER = Regex("^lyrics\\s*[:：]?$", RegexOption.IGNORE_CASE)
    private val STAMPED = Regex("^\\[\\d{2}:\\d{2}[.:]\\d{2,3}](.*)$")
    private val WORD_STAMP = Regex("<\\d{2}:\\d{2}\\.\\d{3}>")
    private val CREDIT = Regex("^[^:：]{1,24}[:：].+")

    /**
     * KuGou, QQ Music and NetEase open and close their files with the song's name and credits
     * (lyricist, composer…) stamped as if sung, and answer an instrumental with a single "pure
     * music" notice. All are removed; a file with nothing else is no lyrics at all.
     */
    fun withoutCredits(lrc: String, query: LyricsQuery? = null): String? {
        val lines = lrc.lines().map(String::trim).filter { STAMPED.matches(it) }
        fun text(line: String) = STAMPED.matchEntire(line)!!.groupValues[1].replace(WORD_STAMP, "").trim()
        fun names(line: String) = query != null && line.contains(" - ") &&
            normalized(line).let { it.startsWith(core(query.title)) && artists(query.artist).any { artist -> it.contains(artist) } }
        var from = if (lines.isNotEmpty() && names(text(lines[0]))) 1 else 0
        // The opening run only: a title line, then credits. A sung line ends it.
        for (index in 0 until minOf(40, lines.size)) {
            if (CREDIT.matches(text(lines[index]))) from = index + 1 else if (index > 0 && index >= from) break
        }
        var until = lines.size
        for (index in lines.indices.reversed().take(6)) { if (index >= from && CREDIT.matches(text(lines[index]))) until = index else break }
        val kept = if (from < until) lines.subList(from, until) else emptyList()
        val sung = kept.map(::text).filter(String::isNotEmpty)
        if (sung.isEmpty() || sung.all { it.contains("纯音乐") }) return null
        return kept.joinToString("\n")
    }

    private fun stamp(ms: Long): String = LyricsFormats.stamp(ms)

    private fun core(title: String): String = normalized(title.replace(BRACKETS, " ").substringBefore(" - ")).ifEmpty { normalized(title) }

    private fun versionWords(title: String): Set<String> {
        val extras = BRACKETS.findAll(title).joinToString(" ") { it.value } + " " + title.substringAfter(" - ", "")
        return normalized(extras).split(' ').filter { it in VERSION_WORDS }.toSet()
    }

    private fun artists(value: String): Set<String> = value.split(ARTIST_SPLIT).map(::normalized).filter(String::isNotEmpty).toSet()

    private fun normalized(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").lowercase(Locale.ROOT)
        .map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("")
        .replace(Regex("\\s+"), " ").trim()
}
