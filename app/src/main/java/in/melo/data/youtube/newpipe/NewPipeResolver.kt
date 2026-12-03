/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.youtube.newpipe

import android.util.Log
import `in`.melo.BuildConfig
import `in`.melo.data.youtube.YouTubeAccount
import `in`.melo.data.youtube.YouTubeMusic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.AccountTerminatedException
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.PaidContentException
import org.schabi.newpipe.extractor.exceptions.PrivateContentException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.exceptions.SoundCloudGoPlusContentException
import org.schabi.newpipe.extractor.exceptions.UnsupportedContentInCountryException
import org.schabi.newpipe.extractor.exceptions.YoutubeMusicPremiumContentException
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * The fallback when InnerTubeX finds no stream that opens: NewPipe reads the watch page and solves
 * the signature and `n` parameter itself, so what it hands back is a playable address. It is the
 * last thing between the listener and silence, so it retries what is about this minute and stops
 * at once on what is about the track (age, region, a private or paid upload).
 */
internal object NewPipeResolver {
    private const val TAG = "MeloNewPipe"

    /** A progressive stream NewPipe resolved, ready to read. */
    class Stream(val url: String, val kbps: Int, val mimeType: String, val contentLength: Long?, val headers: Map<String, String>)

    /** The track itself cannot be played (age, region, private, paid); asking again will not change it. */
    class PermanentlyUnplayableException(reason: String) : IOException(reason)

    private val init by lazy { NewPipe.init(OkHttpDownloader()) }

    /**
     * The best progressive stream at or under [maxKbps], resolved once per [URL_TTL_MS]. Concurrent
     * asks for the same track share one extraction.
     */
    suspend fun resolve(videoId: String, maxKbps: Int): Stream {
        init
        unplayableReason(videoId)?.let { throw PermanentlyUnplayableException(it) }
        val key = "$videoId|$maxKbps"
        recent[key]?.takeIf { System.currentTimeMillis() - it.at < URL_TTL_MS }?.let { return it.stream }
        val deferred = synchronized(inFlight) {
            inFlight[key] ?: scope.async { resolveUncached(videoId, maxKbps) }.also { job ->
                inFlight[key] = job
                job.invokeOnCompletion { synchronized(inFlight) { inFlight.remove(key) } }
            }
        }
        val stream = deferred.await()
        remember(key, stream)
        return stream
    }

    /** The CDN refused an address NewPipe gave: the next ask resolves the track again. */
    fun onRefused(videoId: String) {
        recent.keys.removeAll { it.startsWith("$videoId|") }
    }

    /** A new or removed account changes what can be played. */
    fun onSessionChanged() {
        unplayable.clear()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = HashMap<String, Deferred<Stream>>()

    private suspend fun resolveUncached(videoId: String, maxKbps: Int): Stream = try {
        newPipeStream(videoId) { underCeiling(it, maxKbps) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: LinkageError) {
        throw IOException("Stream resolution cannot run on this device: $e", e)
    } catch (e: Exception) {
        Log.w(TAG, "resolve failed: ${e.javaClass.simpleName}")
        permanentReason(e)?.let { reason ->
            rememberUnplayable(videoId, reason)
            throw PermanentlyUnplayableException(reason)
        }
        // The player and the read-ahead only expect an IOException from a data source: anything else
        // the extractor throws would escape them and take the app down.
        throw e as? IOException ?: IOException("Stream resolution failed: ${e.javaClass.simpleName}", e)
    }

    private suspend fun newPipeStream(videoId: String, select: (List<Pair<Int, AudioStream>>) -> AudioStream?): Stream {
        var failure: Exception? = null
        repeat(EXTRACTION_ATTEMPTS) { attempt ->
            if (attempt > 0) delay(EXTRACTION_RETRY_MS * attempt)
            try {
                return extractStream(videoId, select)
            } catch (e: CancellationException) {
                throw e
            } catch (e: LinkageError) {
                // A method this Android version lacks: the same answer every time, and an Error let
                // through here would take the player's loader thread down with it.
                throw IOException("Extractor cannot run on this device: $e", e)
            } catch (e: Exception) {
                // A verdict about the track is final; anything else is worth another go.
                if (permanentReason(e) != null) throw e
                Log.w(TAG, "extraction attempt ${attempt + 1} of $EXTRACTION_ATTEMPTS failed: ${e.javaClass.simpleName}")
                failure = e
            }
        }
        throw failure ?: IOException("Track unavailable: no audio streams")
    }

    /**
     * One extraction at a time across the app: running the player script through Rhino is CPU work
     * on state NewPipe shares process-wide, and concurrent runs slow each other down manyfold.
     */
    private val extractionGate = Mutex()

    private suspend fun extractStream(videoId: String, select: (List<Pair<Int, AudioStream>>) -> AudioStream?): Stream =
        extractionGate.withLock {
            withContext(Dispatchers.IO) {
                val started = System.currentTimeMillis()
                val extractor = ServiceList.YouTube.getStreamExtractor("https://www.youtube.com/watch?v=$videoId")
                extractor.fetchPage()
                // Progressive only: DASH and HLS entries carry a manifest, not an address.
                val candidates = extractor.audioStreams.filter {
                    !it.content.isNullOrBlank() && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP
                }
                val stream = select(candidates.map { it.averageBitrate to it }) ?: throw IOException("Track unavailable: no audio streams")
                if (BuildConfig.DEBUG) Log.d(TAG, "picked ${stream.format?.name} @ ${stream.averageBitrate}kbps in ${System.currentTimeMillis() - started}ms")
                // Already playable: the extractor solved the cipher and `n` while building the list.
                val url = stream.content
                Stream(
                    url = url, kbps = stream.averageBitrate, mimeType = stream.format?.mimeType.orEmpty(),
                    contentLength = url.toHttpUrlOrNull()?.queryParameter("clen")?.toLongOrNull(),
                    headers = mediaHeadersFor(url),
                )
            }
        }

    /** Highest at or under [maxKbps]; if every one is above it, the cheapest, since some audio beats none. */
    internal fun <T> underCeiling(candidates: List<Pair<Int, T>>, maxKbps: Int): T? {
        if (candidates.isEmpty()) return null
        val withinBudget = candidates.filter { it.first <= maxKbps }
        return (withinBudget.maxByOrNull { it.first } ?: candidates.minByOrNull { it.first })?.second
    }

    private fun permanentReason(e: Throwable): String? = when (e) {
        is PermanentlyUnplayableException -> e.message ?: "This track cannot be played"
        is AgeRestrictedContentException ->
            if (YouTubeAccount.current() == null) "This track is age-restricted. Sign in to YouTube to play it."
            else "YouTube will not serve this age-restricted track to this app."
        is GeographicRestrictionException -> "This track isn't available in your country"
        is UnsupportedContentInCountryException -> "This track isn't available in your country"
        is PaidContentException -> "This track is paid content"
        is YoutubeMusicPremiumContentException -> "This track needs YouTube Music Premium"
        is PrivateContentException -> "This track is private"
        is AccountTerminatedException -> "The channel behind this track was terminated"
        is SoundCloudGoPlusContentException -> "This track needs SoundCloud Go+"
        // Any other verdict YouTube gives about the video itself, such as a copyright claim. A sign-in
        // or bot check is about the session, not the track, and may pass on the next try.
        is ContentNotAvailableException -> unavailableReason(e.message.orEmpty())
        // The classification has to survive being wrapped, or it never fires.
        else -> e.cause?.takeIf { it !== e }?.let(::permanentReason)
    }

    /** The reason behind a generic refusal, or null when the refusal is about the session. */
    internal fun unavailableReason(message: String): String? {
        if (SESSION_REFUSAL.containsMatchIn(message)) return null
        CLAIM.find(message)?.let { match -> return "This track was blocked by a copyright claim from ${match.groupValues[1].trim()}" }
        if (COPYRIGHT.containsMatchIn(message)) return "This track was blocked by a copyright claim"
        return "This track isn't available on YouTube"
    }

    private val SESSION_REFUSAL = Regex("""LOGIN_REQUIRED|not a bot|sign in to confirm""", RegexOption.IGNORE_CASE)
    private val CLAIM = Regex("""claimed content by ([^".]+)""", RegexOption.IGNORE_CASE)
    private val COPYRIGHT = Regex("""copyright|claimed content""", RegexOption.IGNORE_CASE)

    // ---- Verdicts and memo ----------------------------------------------------------------------

    private class Verdict(val reason: String, val at: Long)
    private val unplayable = ConcurrentHashMap<String, Verdict>()

    private fun unplayableReason(videoId: String): String? {
        val verdict = unplayable[videoId] ?: return null
        if (System.currentTimeMillis() - verdict.at < UNPLAYABLE_TTL_MS) return verdict.reason
        unplayable.remove(videoId, verdict)
        return null
    }

    private fun rememberUnplayable(videoId: String, reason: String) {
        unplayable[videoId] = Verdict(reason, System.currentTimeMillis())
    }

    private class Resolved(val stream: Stream, val at: Long)
    private val recent = ConcurrentHashMap<String, Resolved>()

    private fun remember(key: String, stream: Stream) {
        recent[key] = Resolved(stream, System.currentTimeMillis())
        if (recent.size > MAX_REMEMBERED) recent.entries.minByOrNull { it.value.at }?.let { recent.remove(it.key) }
    }

    // ---- Media headers --------------------------------------------------------------------------

    /** The headers a media fetch for [url] must carry to match the client that minted it. */
    internal fun mediaHeadersFor(url: String): Map<String, String> {
        val parsed = url.toHttpUrlOrNull()
        val name = parsed?.queryParameter("c")?.uppercase(Locale.ROOT)
        val version = parsed?.queryParameter("cver")
        val (agent, origin) = when {
            name == null -> IOS_AGENT to null
            name.startsWith("IOS") -> (if (version == IOS_RECENT_VERSION) IOS_RECENT_AGENT else IOS_AGENT) to null
            name == "ANDROID_VR" -> (if (version == VR_LEGACY_VERSION) VR_LEGACY_AGENT else VR_AGENT) to null
            name == "ANDROID_MUSIC" -> ANDROID_MUSIC_AGENT to null
            name.startsWith("ANDROID") -> ANDROID_AGENT to null
            name.startsWith("TVHTML5") -> TV_AGENT to YOUTUBE_ORIGIN
            name == "WEB_REMIX" -> WEB_AGENT to MUSIC_ORIGIN
            name.startsWith("WEB") || name == "MWEB" -> WEB_AGENT to YOUTUBE_ORIGIN
            name == "VISIONOS" -> YoutubeParsingHelper.getVisionOsUserAgent(NewPipe.getPreferredLocalization()) to null
            else -> IOS_AGENT to null
        }
        return buildMap {
            put("User-Agent", agent)
            origin?.let { put("Origin", it); put("Referer", "$it/") }
        }
    }

    // ---- Downloader -----------------------------------------------------------------------------

    /**
     * NewPipe's requests, through Melo's OkHttp client on a pool of its own: a pooled connection the
     * far end silently dropped hangs instead of failing, and the watch page must never inherit one.
     */
    private val extractorClient by lazy {
        YouTubeMusic.http.newBuilder()
            .connectionPool(ConnectionPool(4, 30, TimeUnit.SECONDS))
            .pingInterval(PING_INTERVAL_SECONDS, TimeUnit.SECONDS)
            .callTimeout(EXTRACTOR_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    private class OkHttpDownloader : Downloader() {
        override fun execute(request: Request): Response {
            // "What plays next", asked by fetchPage() and never read here, is by far the slowest call
            // and can hang the whole extraction. Answered with an empty envelope long enough for the
            // library's fifty-character floor.
            if (NEXT_ENDPOINT in request.url()) return Response(200, "OK", emptyMap(), EMPTY_NEXT_RESPONSE, request.url())
            val builder = okhttp3.Request.Builder()
                .method(request.httpMethod(), request.dataToSend()?.toRequestBody())
                .url(request.url())
            var hasUserAgent = false
            request.headers().forEach { (name, values) ->
                if (name.equals("User-Agent", ignoreCase = true) && values.isNotEmpty()) hasUserAgent = true
                when {
                    values.size > 1 -> { builder.removeHeader(name); values.forEach { builder.addHeader(name, it) } }
                    values.size == 1 -> builder.header(name, values[0])
                }
            }
            // Chrome: under another agent the player script fails to parse.
            if (!hasUserAgent) builder.header("User-Agent", WEB_AGENT)
            val started = System.currentTimeMillis()
            val response = try {
                extractorClient.newCall(builder.build()).execute()
            } catch (e: Exception) {
                Log.w(TAG, "extractor fetch failed after ${System.currentTimeMillis() - started}ms ${request.httpMethod()} ${pathOf(request.url())}: ${e.javaClass.simpleName}")
                throw e
            }
            if (response.code == 429) {
                response.close()
                throw ReCaptchaException("reCaptcha Challenge requested", request.url())
            }
            return Response(response.code, response.message, response.headers.toMultimap(), response.body?.string(), response.request.url.toString())
        }

        private fun pathOf(url: String) = url.toHttpUrlOrNull()?.let { it.host + it.encodedPath } ?: "?"
    }

    private const val NEXT_ENDPOINT = "/youtubei/v1/next"
    private const val EMPTY_NEXT_RESPONSE = """{"responseContext":{},"contents":{},"currentVideoEndpoint":{},"trackingParams":""}"""
    private const val PING_INTERVAL_SECONDS = 5L
    /** A healthy request lands well under a second; past this, a fresh try is cheaper than waiting. */
    private const val EXTRACTOR_TIMEOUT_SECONDS = 5L
    private const val EXTRACTION_ATTEMPTS = 3
    private const val EXTRACTION_RETRY_MS = 1000L
    private const val UNPLAYABLE_TTL_MS = 10 * 60 * 1000L
    private const val URL_TTL_MS = 20 * 60 * 1000L
    private const val MAX_REMEMBERED = 32

    private const val MUSIC_ORIGIN = "https://music.youtube.com"
    private const val YOUTUBE_ORIGIN = "https://www.youtube.com"
    private const val WEB_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"
    private const val IOS_AGENT = "com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
    private const val IOS_RECENT_VERSION = "21.29.1"
    private const val IOS_RECENT_AGENT = "com.google.ios.youtube/21.29.1 (iPhone16,2; U; CPU iOS 18_5 like Mac OS X;)"
    private const val ANDROID_AGENT = "com.google.android.youtube/21.26.364 (Linux; U; Android 15; en_US; Pixel 9 Pro; Build/AP4A.250205.002; Cronet/132.0.6834.79) gzip"
    private const val ANDROID_MUSIC_AGENT = "com.google.android.apps.youtube.music/8.39.42 (Linux; U; Android 15; en_US; Pixel 9 Pro; Build/AP4A.250205.002) gzip"
    private const val VR_AGENT = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
    private const val VR_LEGACY_VERSION = "1.43.32"
    private const val VR_LEGACY_AGENT = "com.google.android.apps.youtube.vr.oculus/1.43.32 (Linux; U; Android 12; en_US; Quest 3; Build/SQ3A.220605.009.A1; Cronet/107.0.5284.2)"
    private const val TV_AGENT = "Mozilla/5.0(SMART-TV; Linux; Tizen 4.0.0.2) AppleWebkit/605.1.15 (KHTML, like Gecko) SamsungBrowser/9.2 TV Safari/605.1.15"
}
