/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.youtube.innertubex

import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.webkit.CookieManager
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.InnerTubeLogLevel
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.PoTokenResult
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.innertubex.extraction.TokenProviderCapabilities
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.generateClientPlaybackNonce
import com.metrolist.innertubex.models.YouTubeLocale
import `in`.melo.BuildConfig
import `in`.melo.data.youtube.YouTubeAccount
import `in`.melo.data.youtube.YouTubeMusic
import `in`.melo.data.youtube.innertubex.potoken.PoTokenGenerator
import `in`.melo.data.youtube.innertubex.potoken.PoTokenWebView
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * YouTube stream extraction through InnerTubeX: its live-benchmarked client catalog scores every
 * client for the track at hand and its runtime health, solves the player's cipher, and mints the
 * BotGuard PoTokens the web clients need in a hidden WebView.
 */
internal object InnerTubeXResolver {

    private const val TAG = "MeloInnerTubeX"

    /** A stream InnerTubeX found, and the identity its media fetch has to wear. */
    class Extracted(
        val videoId: String,
        val url: String,
        val kbps: Int,
        val mimeType: String,
        val codecs: String?,
        val contentLength: Long?,
        val loudnessDb: Double?,
        val clientName: String,
        /** InnerTubeX's catalog id for the exact client variant; what exclusions key on. */
        val profileId: String,
        val headers: Map<String, String>,
        val userAgent: String?,
    )

    @Volatile private var prefs: android.content.SharedPreferences? = null
    @Volatile private var poTokens: TokenProvider? = null
    @Volatile private var playerDir: File? = null
    private var warmup: Job? = null

    /** Whether [init] ran; extraction is skipped until it has. */
    val ready: Boolean get() = prefs != null

    fun init(context: Context) {
        if (prefs != null) return
        val app = context.applicationContext
        synchronized(this) {
            if (prefs != null) return
            val webViewSupported by lazy { runCatching { CookieManager.getInstance() }.isSuccess }
            poTokens = PoTokenGenerator(
                createMinter = { PoTokenWebView.getNewPoTokenGenerator(app) },
                available = { webViewSupported },
            ).asTokenProvider()
            playerDir = File(app.filesDir, "innertubex_players").apply { mkdirs() }
            prefs = app.getSharedPreferences("innertubex_player_config", Context.MODE_PRIVATE)
        }
        scope.launch {
            cipherService.setPreprocessedPlayerCache(::readPlayer, ::writePlayer)
            warm(WARM_DELAY_MS)
        }
    }

    /**
     * Pays the cold costs before a track needs them: the player config, the cipher solver and the
     * BotGuard WebView behind the web clients' PoToken.
     */
    private fun warm(delayMs: Long) {
        warmup?.cancel()
        warmup = scope.launch {
            delay(delayMs)
            val start = SystemClock.elapsedRealtime()
            runCatching {
                applySession()
                extractor.prewarm()
            }.onFailure { if (it is CancellationException) throw it }
                .onFailure { Log.w(TAG, "warm-up failed: ${it.javaClass.simpleName}") }
                .onSuccess { debug("warmed in ${SystemClock.elapsedRealtime() - start}ms") }
        }
    }

    /** The connected account's cookies, its visitor identity, and the catalogue's locale. */
    private fun applySession() {
        val account = YouTubeAccount.current()?.takeIf { it.sapisid != null }
        innerTube.cookie = account?.cookie
        innerTube.visitorData = account?.visitorData ?: YouTubeMusic.ensureVisitorData()
        innerTube.locale = YouTubeLocale(gl = YouTubeMusic.contentRegion(), hl = YouTubeMusic.catalogueLanguage())
    }

    /** Preprocessed players, kept across processes so only a new player version is solved again. */
    private fun readPlayer(key: String): String? =
        playerDir?.let { File(it, key) }?.takeIf { it.isFile }?.readText()

    private fun writePlayer(key: String, value: String?) {
        val dir = playerDir ?: return
        val file = File(dir, key)
        if (value == null) {
            file.delete()
            return
        }
        val tmp = File(dir, "$key.tmp")
        tmp.writeText(value)
        tmp.renameTo(file)
        // Players rotate every few days; only the newest are worth their megabytes.
        dir.listFiles()?.filter { !it.name.endsWith(".tmp") }?.sortedByDescending { it.lastModified() }
            ?.drop(KEPT_PLAYERS)?.forEach { it.delete() }
    }

    /** The installed PoToken provider, or one that can mint nothing before [init]. */
    private val tokenProvider = object : TokenProvider {
        override val capabilities: TokenProviderCapabilities
            get() = poTokens?.capabilities ?: TokenProviderCapabilities(providers = emptySet(), usesWebView = false)

        override suspend fun getPoToken(videoId: String, visitorData: String, cookie: String?): PoTokenResult? =
            poTokens?.getPoToken(videoId, visitorData, cookie)

        override suspend fun close() {
            poTokens?.close()
        }
    }

    private val http = HttpClient(OkHttp) {
        engine { preconfigured = YouTubeMusic.http }
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true })
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 20_000
        }
        expectSuccess = false
    }

    private val logger = InnerTubeLogger { event ->
        if (event.level == InnerTubeLogLevel.DEBUG && !BuildConfig.DEBUG) return@InnerTubeLogger
        val details = if (event.details.isEmpty()) "" else event.details.entries.joinToString(prefix = " [", postfix = "]") { "${it.key}=${it.value}" }
        val line = "${event.tag}: ${event.message}$details"
        if (event.level == InnerTubeLogLevel.INFO || event.level == InnerTubeLogLevel.DEBUG) debug(line) else Log.w(TAG, line)
    }

    private val repository = object : PlayerConfigRepository {
        override val enabled: Boolean get() = prefs != null
        override val sourceUrl: String = PLAYER_CONFIG_URL
        override val defaultSourceUrl: String = PLAYER_CONFIG_URL
        override var cachedJson: String
            get() = prefs?.getString("json", null).orEmpty()
            set(value) { prefs?.edit()?.putString("json", value)?.apply() }
        override var cachedAtMs: Long
            get() = prefs?.getLong("cached_at_ms", 0L) ?: 0L
            set(value) { prefs?.edit()?.putLong("cached_at_ms", value)?.apply() }
        override var cachedSourceUrl: String
            get() = prefs?.getString("source_url", null).orEmpty()
            set(value) { prefs?.edit()?.putString("source_url", value)?.apply() }
        override var cachedEtag: String
            get() = prefs?.getString("etag", null).orEmpty()
            set(value) { prefs?.edit()?.putString("etag", value)?.apply() }
    }

    private val innerTube = InnerTube(http, logger = logger)
    private val remoteStore = RemotePlayerConfigStore(http, repository, logger)
    private val cipherService = YouTubeCipherService(http, remoteStore, logger)
    private val extractor = InnerTubeExtractor(
        configParser = YtConfigParserImpl(http, innerTube, remoteStore, logger),
        cipherService = cipherService,
        innerTube = innerTube,
        tokenProvider = tokenProvider,
        logger = logger,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** What each minted URL was, so its refusal can be attributed. */
    private val minted = ConcurrentHashMap<String, Extracted>()

    /** Recent answers, reused across seeks until their address is near expiry. */
    private val recent = ConcurrentHashMap<String, Pair<Extracted, Long>>()

    /** Clients refused a track, by videoId, and until when. */
    private val excluded = ConcurrentHashMap<String, ConcurrentHashMap<String, Long>>()

    /**
     * InnerTubeX picks one format per ask and has no bitrate ceiling of its own: [maxKbps] only
     * chooses between its smallest and best rungs.
     *
     * [uploaded] says [videoId] opened only with the account before: InnerTubeX then uses the
     * authenticated clients only, login cookies first.
     *
     * [premium] sends an Opus ask to the signed-in clients first: only they are offered Premium's
     * ~256 kbps Opus (itag 774), where the anonymous ones top out at itag 251. Signed out,
     * InnerTubeX ignores it.
     *
     * @return a stream for [videoId], or null when every client InnerTubeX would try is refused or
     *   [skipClients] has ruled it out.
     */
    suspend fun extract(
        videoId: String,
        maxKbps: Int,
        skipClients: Set<String> = emptySet(),
        uploaded: Boolean = false,
        premium: Boolean = false,
    ): Extracted? {
        val key = "$videoId|$maxKbps|$uploaded|$premium"
        if (skipClients.isEmpty()) recent[key]?.let { (cached, until) ->
            if (System.currentTimeMillis() < until && minted.containsKey(cached.url)) return cached
            recent.remove(key)
        }
        applySession()
        // Premium's rung is ~256 kbps; a ceiling under that couldn't keep it.
        val premiumOpus = premium && maxKbps >= PREMIUM_OPUS_KBPS
        val stream = extractor.extract(
            videoId = videoId,
            hints = ContentHints(isUploaded = true.takeIf { uploaded })
                .withPremium(premiumOpus)
                .withStreamCapabilities(allowHls = false, allowSabr = false, allowBoundedRange = true),
            excludedClients = excludedFor(videoId) + skipClients,
            audioQuality = when {
                maxKbps <= LOW_KBPS -> AudioQuality.LOW
                premiumOpus -> AudioQuality.HIGH
                else -> AudioQuality.AUTO
            },
            clientPlaybackNonce = generateClientPlaybackNonce(),
        ) ?: return null
        check(stream.sabrBootstrap == null) { "SABR is not supported by this playback engine" }
        val extracted = Extracted(
            videoId = videoId,
            url = stream.audioUrl,
            kbps = (stream.bitrate ?: 0) / 1000,
            mimeType = stream.mimeType.orEmpty(),
            codecs = stream.codecs?.takeIf(String::isNotBlank),
            contentLength = stream.audioUrl.let(::contentLengthOf),
            loudnessDb = stream.loudnessDb,
            clientName = stream.clientName,
            profileId = stream.profileId,
            headers = stream.headers,
            userAgent = stream.headers.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value,
        )
        if (minted.size >= MAX_REMEMBERED) minted.clear()
        minted[extracted.url] = extracted
        expiryOf(extracted.url)?.let { recent[key] = extracted to it - EXPIRY_MARGIN_MS }
        debug("${extracted.profileId} ${extracted.mimeType} ${extracted.codecs.orEmpty()} ${extracted.kbps} kbps")
        return extracted
    }

    private fun expiryOf(url: String): Long? =
        Regex("[?&]expire=(\\d+)").find(url)?.groupValues?.get(1)?.toLongOrNull()?.times(1000)

    private fun contentLengthOf(url: String): Long? =
        Regex("[?&]clen=(\\d+)").find(url)?.groupValues?.get(1)?.toLongOrNull()

    /**
     * Records that googlevideo refused [url].
     *
     * @return the videoId it was minted for, or null when InnerTubeX did not mint it.
     */
    fun onRefused(url: String): String? {
        val refused = minted.remove(url) ?: return null
        exclude(refused.videoId, refused.profileId)
        // A refused ciphered URL is the signal the remote cipher config may be stale; it has its own cooldown.
        scope.launch { runCatching { cipherService.refreshAfterStreamRejection() } }
        return refused.videoId
    }

    fun exclude(videoId: String, profileId: String) {
        Log.w(TAG, "$profileId refused a track; skipping it for that track")
        recent.keys.removeAll { it.startsWith("$videoId|") }
        excluded.getOrPut(videoId) { ConcurrentHashMap() }[profileId] = SystemClock.elapsedRealtime() + EXCLUDE_MS
    }

    /** On every sign-in and sign-out: a new cookie or visitor means a new player config and PoToken binding. */
    fun onSessionChanged() {
        excluded.clear()
        minted.clear()
        recent.clear()
        if (prefs != null) warm(0)
    }

    private fun excludedFor(videoId: String): Set<String> {
        val entries = excluded[videoId] ?: return emptySet()
        val now = SystemClock.elapsedRealtime()
        entries.entries.removeAll { it.value <= now }
        return entries.keys.toSet()
    }

    private fun debug(line: String) {
        if (BuildConfig.DEBUG) Log.d(TAG, line)
    }

    private const val PLAYER_CONFIG_URL =
        "https://raw.githubusercontent.com/ZemerTeam/zemer-cipher/master/library/src/main/assets/player_configs.json"
    private const val LOW_KBPS = 64
    /** Itag 774, Premium's Opus rung. */
    private const val PREMIUM_OPUS_KBPS = 256
    private const val EXCLUDE_MS = 10 * 60 * 1000L
    private const val MAX_REMEMBERED = 64
    /** Off the cold-start path; the first tap on a track is rarely sooner. */
    private const val WARM_DELAY_MS = 2_000L
    private const val KEPT_PLAYERS = 3
    private const val EXPIRY_MARGIN_MS = 5 * 60 * 1000L
}
