/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.addons

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.util.Log
import `in`.melo.data.jiosaavn.JioSaavn
import `in`.melo.data.librivox.LibriVox
import `in`.melo.data.muzo.Muzo
import `in`.melo.data.preferences.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** A playable answer: where to read it from, and what it is. */
data class ResolvedStream(
    val addonId: String,
    val addonName: String,
    val trackId: String,
    val stream: AddonStream,
    /** The runtime of the row the URL came from; the URL itself does not say. */
    val durationSec: Int?,
) {
    val format: StreamFormat get() = StreamFormat.of(stream)
}

/** What an answer is, read from whatever the add-on stated. */
data class StreamFormat(val isLossless: Boolean?, val bitDepth: Int?, val sampleRateHz: Int?, val kbps: Int?) {
    val summary: String
        get() = listOfNotNull(
            when (isLossless) { true -> "lossless"; false -> "lossy"; null -> null },
            bitDepth?.let { "$it-bit" },
            sampleRateHz?.let { "%.1f kHz".format(it / 1000.0) },
            kbps?.let { "$it kbps" },
        ).joinToString(" ").ifEmpty { "unstated" }

    /** Ahead of [other]: lossless first, then bit depth and sample rate, then bitrate. */
    fun beats(other: StreamFormat?): Boolean {
        if (other == null) return true
        if (isLossless != other.isLossless) return isLossless == true
        if (isLossless == true) {
            val depth = (bitDepth ?: 0).compareTo(other.bitDepth ?: 0)
            if (depth != 0) return depth > 0
            val rate = (sampleRateHz ?: 0).compareTo(other.sampleRateHz ?: 0)
            if (rate != 0) return rate > 0
        }
        return (kbps ?: 0) > (other.kbps ?: 0)
    }

    companion object {
        private val LOSSLESS_CODECS = setOf("flac", "alac", "wav", "pcm", "aiff", "wavpack", "ape")
        private val LOSSY_CODECS = setOf("aac", "mp3", "mp4a", "opus", "vorbis", "ogg", "ac3", "eac3", "ec-3", "heaac", "he-aac")
        private val LOSSLESS_WORDS = Regex("""lossless|hi[-_ ]?res|flac|alac|\d{2}[-_ ]?bit""", RegexOption.IGNORE_CASE)
        private val LOSSY_WORDS = Regex("""\b(aac|mp3|opus|vorbis)\b|\d{2,3}\s*kbps""", RegexOption.IGNORE_CASE)

        fun of(stream: AddonStream): StreamFormat {
            val codec = stream.statedCodec
            val lossless = when {
                codec != null && LOSSLESS_CODECS.any { codec.startsWith(it) } -> true
                codec != null && LOSSY_CODECS.any { codec.startsWith(it) } -> false
                LOSSLESS_WORDS.containsMatchIn(stream.qualityText) -> true
                LOSSY_WORDS.containsMatchIn(stream.qualityText) -> false
                else -> null
            }
            return StreamFormat(lossless, stream.bits, stream.sampleRateHz, stream.kbps)
        }
    }
}

/**
 * Finds a queued track in the listener's add-ons ("Direct Source Stream"), searches
 * them for the Search screen, and opens a row picked there.
 *
 * Every call suspends on IO and may take seconds: add-ons resolve upstream.
 */
object AddonResolver {
    private const val TAG = "MeloAddons"

    /** Rows asked for per search: enough to hold the right recording among its covers. */
    private const val MATCH_CANDIDATES = 15
    /** Rows opened per add-on before giving up on it for a track. */
    private const val STREAM_ATTEMPTS = 3
    /** A lossless request still accepts a row within this much of the target's length. */
    private const val SAME_RECORDING_SEC = 3
    /** Rows this close to the queued track's runtime are the same recording; quality picks between them. */
    private const val SAME_RUNTIME_SEC = 2

    private val memory = CopyMemory()
    /** How long a lossy answer waits for the other add-ons, which may hold the lossless file. */
    private const val BETTER_WAIT_MS = 2_500L
    /** Appended to a track's key for a download's lookup. */
    private const val DOWNLOAD_KEY = "#download"
    /** Appended to a miss that allowed copies of unstated length. */
    private const val CHECKED_LATER = "#later"

    private lateinit var app: Context

    fun init(context: Context) {
        if (!::app.isInitialized) app = context.applicationContext
        Muzo.init(app)
    }

    private val store get() = AddonStore.get(app)

    /**
     * The add-ons playback may use right now: enabled, and when an add-on asks for
     * a lossless-capable output, only while one is connected.
     */
    fun playbackAddons(): List<AddonConfig> {
        val all = enabledAddons()
        if (all.none { it.needsLosslessOutput }) return all
        val lossless = losslessOutputConnected()
        return all.filter { !it.needsLosslessOutput || lossless }
    }

    /**
     * The add-ons a download may be kept from: every enabled add-on whose manifest allows
     * downloads. Unlike playback, a download is a file written to storage, so it does not need
     * a lossless-capable output connected: excluding those add-ons here made a FLAC add-on
     * silently fall back to a lossy YouTube Music file on Bluetooth or speaker output.
     */
    fun downloadAddons(): List<AddonConfig> = enabledAddons().filter { it.allowDownloads }

    /** Whether the source [addonId] lets its files be kept outside itself. False for one that is not there any more. */
    fun allowsDownloads(addonId: String): Boolean = ::app.isInitialized && when (addonId) {
        JioSaavn.ID -> JioSaavn.config.allowDownloads
        LibriVox.ID -> LibriVox.config.allowDownloads
        // Its own downloads are allowed whether or not its key is set right now.
        Muzo.ID -> true
        else -> store.find(addonId)?.allowDownloads == true
    }

    /** The listener's enabled add-ons, best first, then Muzo when it has a key and is switched on. */
    private fun enabledAddons(): List<AddonConfig> = store.enabled() + listOfNotNull(Muzo.config())

    /** Whether any source besides YouTube Music could be asked for a track right now. */
    fun anySource(): Boolean = ::app.isInitialized && (playbackAddons().isNotEmpty() || jioSaavnOn())

    /** Whether the listener has JioSaavn switched on as a built-in source. */
    fun jioSaavnOn(): Boolean = ::app.isInitialized && SettingsStore.get(app).settings.value.jioSaavn

    /**
     * Whether Direct Source Stream applies at all: switched on, an add-on to ask, and the quality for
     * the connection in use set to Lossless, so mobile data set lower stays on YouTube Music.
     */
    fun directStreamActive(): Boolean {
        if (!::app.isInitialized) return false
        val settings = SettingsStore.get(app).settings.value
        return settings.directSourceStream &&
            `in`.melo.data.AudioQuality.current(app, settings) == `in`.melo.data.AudioQuality.LOSSLESS &&
            (playbackAddons().isNotEmpty() || jioSaavnOn())
    }

    /**
     * The add-on copy of a queued track, or null when no add-on holds that very
     * recording. Add-ons are asked side by side; the first lossless answer wins, and answers
     * arriving together are ordered by quality, then by the listener's order. A lossy answer
     * gives the others [BETTER_WAIT_MS], or as long as they need when nobody is waiting to hear it.
     * With [lossyFallback], JioSaavn is asked last, once no add-on held the track.
     * With [forDownload], only add-ons that allow downloads are asked, and only a plain
     * file is accepted, as that is what a download keeps.
     * A copy whose length neither its row nor its file states is taken only with [lengthCheckedLater],
     * by a caller that measures it before anything is heard.
     */
    internal suspend fun directStream(
        trackKey: String,
        target: AddonMatcher.Target,
        lossyFallback: Boolean = false,
        forDownload: Boolean = false,
        lengthCheckedLater: Boolean = false,
    ): ResolvedStream? = coroutineScope {
        if (target.title.isBlank()) return@coroutineScope null
        val addons = if (forDownload) downloadAddons() else playbackAddons()
        val saavn = JioSaavn.config.takeIf { lossyFallback && jioSaavnOn() && (!forDownload || it.allowDownloads) }
        if (addons.isEmpty() && saavn == null) return@coroutineScope null
        // A download's match is a file, which a stream's match need not be: each is kept apart.
        val key = if (forDownload) "$trackKey$DOWNLOAD_KEY" else trackKey
        // A miss without JioSaavn says nothing about a lookup that asks it too.
        val missKey = (if (saavn != null) "$key#${JioSaavn.ID}" else key) + (if (lengthCheckedLater) CHECKED_LATER else "")
        memory.missLeftMs(missKey).takeIf { it > 0 }?.let { left ->
            Log.d(TAG, "'${target.title}': nobody had it a moment ago; not asked again for ${left / 1000}s")
            return@coroutineScope null
        }
        val slack = SettingsStore.get(app).settings.value.addonLengthToleranceSec.coerceIn(1, 15)
        // A source that asked for a break is not heard this time, which is no answer about the track.
        val (resting, heard) = addons.partition { !forDownload && memory.isQuiet(it.id) }
        val looks = addons.associate { it.id to AddonLook(it.name) }
        resting.forEach { looks.getValue(it.id).failed("resting after HTTP 429") }

        // A row matched before is opened directly, without searching again.
        memory.match(key)?.let { match ->
            val config = (heard + listOfNotNull(saavn)).firstOrNull { it.id == match.addonId }
            if (config != null && !memory.isResting(config.id, match.row.id)) {
                val look = AddonLook(config.name)
                open(config, match.row, target, slack, forDownload, lengthCheckedLater, look)?.let {
                    Log.d(TAG, "'${target.title}' from ${it.addonName} again, by the row it matched before")
                    return@coroutineScope it
                }
                Log.d(TAG, "'${target.title}': ${look.name}'s row from before ${look.summary}; looking again")
            }
            memory.forgetMatch(key)
        }

        val rank = addons.withIndex().associate { (index, config) -> config.id to index }
        val running = heard.map { config -> async { matchAndStream(config, target, slack, forDownload, lengthCheckedLater, looks.getValue(config.id)) } }.toMutableList()
        var best: Pair<ResolvedStream, AddonTrack>? = null
        // Nobody waits to hear a download, or a copy looked for while the track already plays.
        val unhurried = forDownload || lengthCheckedLater
        var deadline = Long.MAX_VALUE
        var everyoneHeard = true
        try {
            while (running.isNotEmpty()) {
                val left = if (deadline == Long.MAX_VALUE) deadline else deadline - System.currentTimeMillis()
                val first = withTimeoutOrNull(left) { select<Deferred<Pair<ResolvedStream, AddonTrack>?>> { running.forEach { call -> call.onAwait { call } } } }
                if (first == null) {
                    everyoneHeard = false
                    Log.d(TAG, "'${target.title}': ${running.size} source(s) still looking; playing what there is")
                    break
                }
                val ready = listOf(first) + running.filter { it !== first && it.isCompleted }
                running -= ready.toSet()
                for (done in ready) {
                    val found = done.await() ?: continue
                    val held = best
                    val wins = held == null || found.first.format.beats(held.first.format) ||
                        (!held.first.format.beats(found.first.format) && rank.getValue(found.first.addonId) < rank.getValue(held.first.addonId))
                    if (wins) best = found
                }
                // One add-on's lossy copy is not settled for at once while another may hold the FLAC.
                if (best != null && best.first.format.isLossless == true) break
                if (best != null && !unhurried && deadline == Long.MAX_VALUE) deadline = System.currentTimeMillis() + BETTER_WAIT_MS
            }
        } finally {
            running.forEach { it.cancel() }
        }
        // A lossy answer from an add-on does not settle it: JioSaavn may hold a better one.
        val saavnLook = AddonLook(JioSaavn.NAME)
        if (saavn != null && (best == null || best.first.format.isLossless == false)) {
            val other = matchAndStream(saavn, target, slack, forDownload, lengthCheckedLater, saavnLook)
            if (other != null && other.first.format.beats(best?.first?.format)) best = other
        }
        // A source that failed, was too slow or has a row resting may do better soon: neither a miss nor a lossy copy stands for long then.
        val settled = everyoneHeard && looks.values.all { it.settled }
        val (stream, row) = best ?: run {
            memory.miss(missKey, settled && saavnLook.settled)
            return@coroutineScope null
        }
        memory.remember(key, stream.addonId, row, lossy = stream.format.isLossless == false, settled)
        Log.d(TAG, "${if (forDownload) "download" else "direct"}: '${target.title}' from ${stream.addonName} at ${stream.format.summary}")
        stream
    }

    /**
     * [copy] opened again with a new address, for one whose own may have run out; null when it is not
     * the row [key] matched or will not open.
     */
    internal suspend fun renewed(key: String, copy: ResolvedStream, target: AddonMatcher.Target): ResolvedStream? {
        val row = memory.match(key)?.takeIf { it.addonId == copy.addonId && it.row.id == copy.trackId }?.row ?: AddonTrack(id = copy.trackId, duration = copy.durationSec?.toDouble())
        val config = (playbackAddons() + JioSaavn.config).firstOrNull { it.id == copy.addonId && !memory.isQuiet(it.id) } ?: return null
        val look = AddonLook(config.name)
        val again = open(config, row, target, lengthToleranceSec(), lengthCheckedLater = true, look = look, fresh = true)
        if (again == null) Log.d(TAG, "'${target.title}': no new link from ${look.name}: ${look.summary}")
        return again
    }

    /**
     * Passes over the row of [copy] for a while, after its file was refused while it was wanted for
     * [key]. A [status] of 429 is the source asking for a break, for [retryAfterMs] when it says.
     */
    internal fun reject(key: String, copy: ResolvedStream, status: Int?, passing: Boolean, retryAfterMs: Long? = null) {
        val brief = passing || status == 429 || (status != null && status >= 500)
        memory.rest(key, copy.addonId, copy.trackId, if (brief) CopyMemory.PASSING_REST_MS else CopyMemory.REFUSED_REST_MS)
        if (status == 429) memory.quiet(copy.addonId, (retryAfterMs ?: CopyMemory.QUIET_MS).coerceIn(CopyMemory.QUIET_MS, CopyMemory.MOST_QUIET_MS))
    }

    /** Lets [key] be looked for again at once, refused rows included, when the listener asks for it by hand. */
    fun forgetMiss(key: String) {
        memory.wake(key)
        for (each in listOf(key, "$key$DOWNLOAD_KEY")) {
            for (asked in listOf(each, "$each#${JioSaavn.ID}")) {
                memory.forgetMiss(asked)
                memory.forgetMiss("$asked$CHECKED_LATER")
            }
        }
    }

    /** How far an add-on copy's length may differ from the track's, in seconds. */
    fun lengthToleranceSec(): Int =
        if (::app.isInitialized) SettingsStore.get(app).settings.value.addonLengthToleranceSec.coerceIn(1, 15) else 5

    /** Forgets what [key] matched, after its stream failed in the player. */
    fun forget(key: String) {
        memory.forgetMatch(key)
        for (asked in listOf(key, "$key#${JioSaavn.ID}")) {
            memory.miss(asked, settled = true)
            memory.miss("$asked$CHECKED_LATER", settled = true)
        }
    }

    private suspend fun matchAndStream(
        config: AddonConfig,
        target: AddonMatcher.Target,
        slack: Int,
        fileOnly: Boolean,
        lengthCheckedLater: Boolean,
        look: AddonLook,
    ): Pair<ResolvedStream, AddonTrack>? {
        val started = System.nanoTime()
        val found = copyFrom(config, target, slack, fileOnly, lengthCheckedLater, look)
        val took = "%.1f s".format(java.util.Locale.ROOT, (System.nanoTime() - started) / 1e9)
        Log.d(TAG, "${look.name}: '${target.title}' ${found?.let { "found at ${it.first.format.summary}" } ?: look.summary}, in $took")
        return found
    }

    private suspend fun copyFrom(
        config: AddonConfig,
        target: AddonMatcher.Target,
        slack: Int,
        fileOnly: Boolean,
        lengthCheckedLater: Boolean,
        look: AddonLook,
    ): Pair<ResolvedStream, AddonTrack>? = firstCopy(
        target, slack, config.name,
        // Muzo files songs by YouTube id, so a row under the queued id is that very recording.
        idOfRecording = target.videoId.takeIf { config.id == Muzo.ID },
        search = { query ->
            // An add-on that has nothing for one wording may still have it under the next.
            val found = attempt(config, look, onNotFound = emptyList()) { searchIn(config, query, target.title, target.artist) }?.take(MATCH_CANDIDATES)
            // A row whose file was refused lately leaves its place to the next one.
            val rows = found?.filter { fileOnly || !memory.isResting(config.id, it.id) }
            if (rows != null) look.searched(rows.size, AddonMatcher.ranked(rows, target).size, AddonMatcher.accepted(rows, target, slack).size, found.size - rows.size)
            rows
        },
        open = { row -> open(config, row, target, slack, fileOnly, lengthCheckedLater, look) },
    )

    /**
     * Searches wording after wording until one of the queued recording's rows opens. [search] answers
     * null when the source cannot be reached, which ends the look; finding nothing, or rows that do
     * not open, goes on to the next wording.
     */
    internal suspend fun firstCopy(
        target: AddonMatcher.Target,
        slack: Int,
        source: String,
        idOfRecording: String?,
        search: suspend (String) -> List<AddonTrack>?,
        open: suspend (AddonTrack) -> ResolvedStream?,
    ): Pair<ResolvedStream, AddonTrack>? {
        val tried = HashSet<String>()
        for (query in AddonMatcher.queries(target)) {
            val candidates = search(query) ?: return null
            candidates.firstOrNull { idOfRecording != null && it.id == idOfRecording && tried.add(it.id) }?.let { row ->
                open(row)?.let { return it to row }
            }
            val matches = AddonMatcher.accepted(candidates, target, slack)
            // Said once per wording, so a copy left out for its length alone can be told from one never found.
            val otherLengths = if (target.durationSec == null) emptyList() else AddonMatcher.ranked(candidates, target).filter { it !in matches }
            if (otherLengths.isNotEmpty()) {
                val lengths = otherLengths.joinToString { row -> row.durationSec?.let { "${it}s" } ?: "no length" }
                runCatching { Log.d(TAG, "$source: ${otherLengths.size} match(es) for '${target.title}' left out at ±${slack}s of ${target.durationSec}s ($lengths)") }
            }
            streamBest(matches.filter { it.id !in tried }, target, maxOf(SAME_RECORDING_SEC, slack), open) { tried += it.id }?.let { return it }
        }
        return null
    }

    /**
     * [matches] in the order they are opened: the closest rows, best quality first, and only when
     * none of those opens, the rest of the accepted ones.
     */
    internal fun openingOrder(matches: List<AddonTrack>, target: AddonMatcher.Target, sameLengthSec: Int): List<List<AddonTrack>> {
        val closest = preferred(matches, target, sameLengthSec)
        val rest = matches.filterNot { it.isDolbyAtmos || it in closest }
        return listOf(closest, rest).filter { it.isNotEmpty() }
    }

    /** Hi-res ahead of CD quality ahead of lossy, keeping the match order within each. */
    internal fun preferred(matches: List<AddonTrack>, target: AddonMatcher.Target, sameLengthSec: Int): List<AddonTrack> {
        val sameLength = matches.filter { AddonMatcher.withinSeconds(it, target, sameLengthSec) }
        val stereo = sameLength.ifEmpty { matches }.filterNot { it.isDolbyAtmos }
        // The whole title goes ahead of a part of it or another spelling, whatever the quality.
        val pool = stereo.filter { AddonMatcher.sameTitle(it, target) }.ifEmpty { stereo }
        // Quality only chooses between rows that are the same recording as far as anything shows:
        // the queued track's own album, then a runtime within a couple of seconds of its own. A
        // better-sounding row from another release (another language) never wins on quality.
        val sameAlbum = pool.filter { AddonMatcher.sameAlbum(target.album, it.album) }
        val ofAlbum = sameAlbum.ifEmpty { pool }
        val sameRuntime = ofAlbum.filter { AddonMatcher.withinSeconds(it, target, SAME_RUNTIME_SEC) }
        return sameRuntime.ifEmpty { ofAlbum }
            .sortedByDescending { if (it.isHiRes) 2 else if (it.isLossless) 1 else 0 }
    }

    private suspend fun streamBest(
        matches: List<AddonTrack>,
        target: AddonMatcher.Target,
        sameLengthSec: Int,
        open: suspend (AddonTrack) -> ResolvedStream?,
        onTried: (AddonTrack) -> Unit,
    ): Pair<ResolvedStream, AddonTrack>? {
        for (rows in openingOrder(matches, target, sameLengthSec)) {
            var settleFor: Pair<ResolvedStream, AddonTrack>? = null
            for (row in rows.take(STREAM_ATTEMPTS)) {
                onTried(row)
                val stream = open(row) ?: continue
                if (stream.format.isLossless != false) return stream to row
                // A lossy answer is kept in case nothing better comes, the best of them.
                if (settleFor == null || stream.format.beats(settleFor.first.format)) settleFor = stream to row
            }
            if (settleFor != null) return settleFor
        }
        return null
    }

    /**
     * Opens one row, refusing protected streams and files too small to hold the recording,
     * and with [fileOnly], anything but a plain file.
     */
    private suspend fun open(
        config: AddonConfig,
        row: AddonTrack,
        target: AddonMatcher.Target?,
        slack: Int,
        fileOnly: Boolean = false,
        lengthCheckedLater: Boolean = false,
        look: AddonLook = AddonLook(config.name),
        fresh: Boolean = false,
    ): ResolvedStream? {
        val answer = attempt(config, look, missing = { look.notOpened("HTTP 404") }) { streamFrom(config, row.id, fresh) }
        var stream = answer?.takeIf { it.url.isNotBlank() && it.error.isNullOrBlank() }
            ?: row.streamURL?.takeIf { it.isNotBlank() }?.let { AddonStream(url = it, format = row.format, audioQuality = row.audioQuality) }
            ?: run {
                // An error in place of an address is trouble at the source, not a track it lacks.
                if (answer != null && !answer.error.isNullOrBlank()) look.failed("answered with an error")
                else if (answer != null) look.notOpened("no address")
                return null
            }
        if (stream.isEncrypted) {
            look.notOpened("protected")
            Log.w(TAG, "${config.name} offered a protected stream for '${row.title}'; refused")
            return null
        }
        if (!stream.url.startsWith("https://") && !stream.url.startsWith("http://")) { look.notOpened("no web address"); return null }
        if (fileOnly && stream.transport != StreamTransport.File) { look.notOpened("not a plain file"); return null }
        val wanted = target?.durationSec
        val expected = wanted ?: row.durationSec
        val file = if (expected != null && stream.transport == StreamTransport.File) probe(config.name, stream.url) else null
        val bytes = file?.bytes
        // A row under the queued recording's own id is that recording whatever length it lists.
        val sameId = config.id == Muzo.ID && target?.videoId != null && row.id == target.videoId
        val measured = file?.head?.let(::flacSeconds)
        val length = copyLength(row.durationSec, measured, sameId)
        // A FLAC file is lossless whether or not the add-on thought to say so.
        if (file != null && isFlac(file.head) && StreamFormat.of(stream).isLossless == null) stream = stream.copy(codec = "flac")
        if (sameId && measured != null && (target.drift(measured) ?: 0) > slack) {
            look.notOpened("measures ${measured}s")
            Log.d(TAG, "${config.name}: '${row.title}' is filed under the track's own id but measures ${measured}s, outside ±${slack}s of ${wanted}s")
            return null
        }
        // Any other row has to have a length, stated or measured, to be told apart.
        if (wanted != null && row.durationSec == null && !sameId) {
            if (length == null && !lengthCheckedLater) {
                if (file == null && stream.transport == StreamTransport.File) look.failed("its file could not be read") else look.notOpened("states no length")
                Log.d(TAG, "${config.name}: '${row.title}' states no length and its file does not either; refused")
                return null
            }
            if (length != null && (target.drift(length) ?: 0) > slack) {
                look.notOpened("measures ${length}s")
                Log.d(TAG, "${config.name}: '${row.title}' measures ${length}s, outside ±${slack}s of ${wanted}s")
                return null
            }
        }
        val resolved = ResolvedStream(config.id, config.name, row.id, stream, length)
        if (expected != null && bytes != null && tooShort(bytes, resolved.format, expected, slack)) {
            look.notOpened("cut short")
            Log.w(TAG, "${config.name} served too little audio for '${row.title}' (a preview or a cut-off file)")
            return null
        }
        if (resolved.format.isLossless == true || resolved.format.kbps != null) return resolved
        // An answer without a bitrate would pass for no better than YouTube Music's.
        val kbps = (length ?: expected)?.let { measuredKbps(bytes, it) }
            ?: Muzo.LOSSY_KBPS.takeIf { config.id == Muzo.ID && resolved.format.isLossless == false } ?: return resolved
        return resolved.copy(stream = stream.copy(bitrate = kbps.toDouble()))
    }

    /**
     * A row picked from the Add-ons search, opened as it is. [forDownload] asks for a plain
     * file from an add-on that allows downloads.
     */
    suspend fun streamRow(addonId: String, trackId: String, forDownload: Boolean = false): ResolvedStream? {
        val config = when (addonId) {
            JioSaavn.ID -> JioSaavn.config
            Muzo.ID -> Muzo.config()
            LibriVox.ID -> LibriVox.config
            else -> store.find(addonId)
        } ?: return null
        if (forDownload && !config.allowDownloads) return null
        val row = AddonTrack(id = trackId)
        return open(config, row, target = null, slack = 0, fileOnly = forDownload)
    }

    /**
     * A row the listener picked for one of their songs, opened as it is, or null when its source is gone,
     * switched off, without its key, resting, or will not open it.
     */
    internal suspend fun openPick(sourceId: String, rowId: String, forDownload: Boolean = false): ResolvedStream? {
        if (!::app.isInitialized) return null
        val sources = (if (forDownload) downloadAddons() else playbackAddons()) + listOfNotNull(JioSaavn.config.takeIf { jioSaavnOn() })
        if (sources.none { it.id == sourceId } || (!forDownload && memory.isQuiet(sourceId))) return null
        return streamRow(sourceId, rowId, forDownload)
    }

    /** The sources besides YouTube Music that are switched on: Muzo and JioSaavn, then the listener's add-ons. */
    internal fun sourcesToSearch(): List<AddonConfig> = if (!::app.isInitialized) emptyList() else
        listOfNotNull(Muzo.config(), JioSaavn.config.takeIf { jioSaavnOn() }) + store.enabled()

    /** [config]'s rows for [query]; null when it could not be heard. */
    internal suspend fun searchSource(config: AddonConfig, query: String): List<AddonTrack>? =
        attempt(config, onNotFound = emptyList()) { searchIn(config, query) }?.filterNot { it.id.isBlank() || it.title.isBlank() }

    /** Every enabled add-on's rows for [query], in the listener's order of add-ons, then Muzo's and JioSaavn's. */
    suspend fun search(query: String): List<Pair<AddonConfig, AddonTrack>> = coroutineScope {
        (enabledAddons() + listOfNotNull(JioSaavn.config.takeIf { jioSaavnOn() })).map { config ->
            async {
                attempt(config) { searchIn(config, query) }
                    .orEmpty().filterNot { it.id.isBlank() || it.title.isBlank() }.map { config to it }
            }
        }.awaitAll().flatten()
    }

    private suspend fun searchIn(config: AddonConfig, query: String, title: String = "", artist: String = ""): List<AddonTrack> =
        if (config.id == JioSaavn.ID) JioSaavn.search(query)
        else store.client(config).search(query, AddonClient.TIER_LOSSLESS, title = title, artist = artist).getOrThrow()

    private suspend fun streamFrom(config: AddonConfig, trackId: String, fresh: Boolean = false): AddonStream? =
        if (config.id == JioSaavn.ID) JioSaavn.stream(trackId)
        else if (config.id == LibriVox.ID) LibriVox.stream(trackId)
        else store.client(config).stream(trackId, AddonClient.TIER_LOSSLESS, fresh).getOrThrow()

    private class FileProbe(val bytes: Long?, val head: ByteArray)

    /** Reads a plain file's size and its first bytes, which in a FLAC state its length. */
    private suspend fun probe(name: String, url: String): FileProbe? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(url).header("Range", "bytes=0-${FLAC_HEAD - 1}").get().build()
            probeClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "$name: its file answered HTTP ${response.code}")
                    return@use null
                }
                val bytes = when (response.code) {
                    206 -> response.header("Content-Range")?.substringAfterLast('/')?.trim()?.toLongOrNull()
                    200 -> response.header("Content-Length")?.toLongOrNull()
                    else -> null
                }?.takeIf { it > 0 }
                val source = response.body?.source()
                val head = if (source?.request(FLAC_HEAD.toLong()) == true) source.readByteArray(FLAC_HEAD.toLong()) else ByteArray(0)
                FileProbe(bytes, head)
            }
        }.getOrNull()
    }

    /**
     * The length a copy is known by: what its row lists, or what its file measures when the row lists
     * none. For a row under the track's own id ([sameId]) only the file counts: a catalogue can list
     * the wrong length for the right recording, and the player measures a copy whose file states none.
     */
    internal fun copyLength(listed: Int?, measured: Int?, sameId: Boolean): Int? =
        if (sameId) measured else listed ?: measured

    /** The length a FLAC file's first block states, in seconds; null for anything else or when it is left out. */
    internal fun flacSeconds(head: ByteArray): Int? {
        if (head.size < FLAC_HEAD || !isFlac(head) || (head[4].toInt() and 0x7F) != 0) return null
        fun at(index: Int) = head[index].toLong() and 0xFF
        val rate = (at(18) shl 12) or (at(19) shl 4) or (at(20) shr 4)
        val samples = ((at(21) and 0x0F) shl 32) or (at(22) shl 24) or (at(23) shl 16) or (at(24) shl 8) or at(25)
        if (rate == 0L || samples == 0L) return null
        return ((samples + rate / 2) / rate).toInt()
    }

    internal fun isFlac(head: ByteArray): Boolean = head.size >= 4 && String(head, 0, 4, Charsets.ISO_8859_1) == "fLaC"

    /** The bitrate a whole file of [bytes] runs at, or null when the figure could not be a lossy song's. */
    internal fun measuredKbps(bytes: Long?, durationSec: Int): Int? {
        if (bytes == null || bytes <= 0 || durationSec <= 0) return null
        return (bytes * 8 / 1000 / durationSec).toInt().takeIf { it in LOSSY_FLOOR_KBPS..LOSSY_CEILING_KBPS }
    }

    /**
     * Whether [bytes] cannot hold [expectedSec] of audio even at the lowest bitrate
     * the stated format could have: 200 kbps for lossless, 64 kbps for lossy.
     */
    internal fun tooShort(bytes: Long, format: StreamFormat, expectedSec: Int, slackSec: Int): Boolean {
        if (bytes <= 0 || expectedSec <= 0) return false
        val floorKbps = if (format.isLossless == true) LOSSLESS_FLOOR_KBPS
        else minOf(format.kbps?.takeIf { it > 0 } ?: LOSSY_FLOOR_KBPS, LOSSY_FLOOR_KBPS)
        val mostSec = bytes * 8.0 / (floorKbps * 1000.0)
        return mostSec < expectedSec - slackSec
    }

    /** The FLAC marker, a block header and the STREAMINFO block. */
    private const val FLAC_HEAD = 42
    private const val LOSSLESS_FLOOR_KBPS = 200
    private const val LOSSY_FLOOR_KBPS = 64
    private const val LOSSY_CEILING_KBPS = 512

    private val probeClient by lazy { AddonClient.client.newBuilder().callTimeout(4, TimeUnit.SECONDS).build() }

    /** Wired, USB and HDMI outputs carry lossless as it is; Bluetooth re-encodes it. */
    fun losslessOutputConnected(): Boolean {
        val audio = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in LOSSLESS_OUTPUTS }
    }

    private val LOSSLESS_OUTPUTS = setOf(
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY,
        AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_LINE_ANALOG, AudioDeviceInfo.TYPE_LINE_DIGITAL,
    )

    /** One add-on's failure is that add-on missing the track, never the whole lookup failing. */
    private suspend fun <T> attempt(
        config: AddonConfig, look: AddonLook = AddonLook(config.name), onNotFound: T? = null, missing: () -> Unit = {}, block: suspend () -> T,
    ): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: AddonNotFound) {
        missing()
        onNotFound
    } catch (e: Exception) {
        val reason = reasonOf(e)
        Log.w(TAG, "${config.name}: $reason")
        look.failed(reason)
        null
    }
}
