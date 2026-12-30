/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import `in`.melo.data.sources.SourcePick
import `in`.melo.data.sources.SourcePicks
import androidx.media3.exoplayer.offline.DownloadProgress
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.SystemClock
import android.util.AtomicFile
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.offline.*
import `in`.melo.MainActivity
import `in`.melo.R
import `in`.melo.data.*
import `in`.melo.data.addons.AddonClient
import `in`.melo.data.addons.AddonMatcher
import `in`.melo.data.addons.AddonResolver
import `in`.melo.data.addons.AddonUris
import `in`.melo.data.addons.ResolvedStream
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.File
import java.util.concurrent.Executors

data class DownloadedTrack(
    val track: Music, val isComplete: Boolean, val percent: Float,
    val bytes: Long = 0, val totalBytes: Long = 0, val failed: Boolean = false,
    val queued: Boolean = false, val paused: Boolean = false,
    /** When the file finished downloading, in milliseconds; 0 until it has. */
    val completedAtMs: Long = 0,
)

/** Persistent user requests share track files; a foreground service owns preparation and transfer. */
@UnstableApi
object DownloadCenter {
    private var cache: SimpleCache? = null
    private var manager: DownloadManager? = null
    private var app: Context? = null
    private var records = linkedMapOf<String, DownloadCollection>()
    private var index: DefaultDownloadIndex? = null
    private val mutableReplacing = MutableStateFlow<Set<String>>(emptySet())
    /** Downloaded songs whose file is being fetched again from another copy; the old file plays meanwhile. */
    val replacing = mutableReplacing.asStateFlow()
    /** Picks whose file could not be fetched, so the usual copy is kept instead until another is picked. */
    private val refusedPicks = hashMapOf<String, SourcePick>()
    private val failed = hashSetOf<String>()
    private val failures = hashMapOf<String, () -> Unit>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutable = MutableStateFlow<Map<String, DownloadedTrack>>(emptyMap())
    val downloads = mutable.asStateFlow()
    private val mutableCollections = MutableStateFlow<Map<String, CollectionProgress>>(emptyMap())
    val collections = mutableCollections.asStateFlow()
    private val samples = ArrayDeque<Pair<Long, Long>>()
    private var speed = 0.0
    private var loaded = false
    private var migrateLegacy = false
    private var preparation: Pair<String, Job>? = null
    private var sweep: Job? = null
    private val mutableBytes = MutableStateFlow(0L)
    /** Bytes actually held by explicit downloads, refreshed once removals have been swept. */
    val storedBytes = mutableBytes.asStateFlow()

    @Synchronized fun cache(context: Context): SimpleCache = cache ?: SimpleCache(
        File(context.applicationContext.noBackupFilesDir, "offline-audio"), NoOpCacheEvictor(), AudioCache.database(context),
    ).also { cache = it }

    @Synchronized fun manager(context: Context): DownloadManager = manager ?: run {
        val application = context.applicationContext
        app = application
        if (!loaded) {
            val file = AtomicFile(File(application.noBackupFilesDir, "download-collections.json"))
            val stored = runCatching { file.openRead().bufferedReader().use { it.readText() } }.getOrNull()
            migrateLegacy = stored == null
            records = runCatching { decodeDownloadCollections(stored.orEmpty()) }
                .getOrDefault(emptyList()).associateByTo(linkedMapOf()) { it.item.id }
            mutableReplacing.value = runCatching { Replacements.decode(replacingFile(application).openRead().bufferedReader().use { it.readText() }) }
                .getOrDefault(emptySet())
            loaded = true
        }
        val executor = Executors.newFixedThreadPool(2)
        // Tracks are kept as their YouTube Music file, or as an add-on's file. YouTube Music files have no length before they are opened:
        // the chain writes them whole. Earlier Spotify HLS requests only ever need removing, which a
        // progressive downloader does by key; the sweep then releases their segments.
        val youtubeWriter = CacheDataSource.Factory().setCache(cache(application)).setCacheKeyFactory(AudioCache.keys)
            .setUpstreamDataSourceFactory(CacheDataSource.Factory().setCache(AudioCache.cache(application)).setCacheKeyFactory(AudioCache.keys)
                .setCacheWriteDataSinkFactory(null).setUpstreamDataSourceFactory(YouTubeDataSource.Factory(application)))
        // An add-on's file is fetched from its host as it is, under a key of its own.
        val addonWriter = CacheDataSource.Factory().setCache(cache(application))
            .setUpstreamDataSourceFactory(OkHttpDataSource.Factory(AddonClient.client))
        val downloaders = DownloaderFactory { request ->
            val writer = if (isAddonFileKey(request.customCacheKey)) addonWriter else youtubeWriter
            ProgressiveDownloader(MediaItem.Builder().setUri(request.uri).setCustomCacheKey(request.customCacheKey).build(), writer, executor)
        }
        DownloadManager(application, DefaultDownloadIndex(AudioCache.database(application)).also { index = it }, downloaders).also { created ->
            manager = created
            created.maxParallelDownloads = 2
            created.addListener(object : DownloadManager.Listener {
                override fun onInitialized(downloadManager: DownloadManager) {
                    // Existing 1.1.0 downloads have no collection metadata: preserve them as singles.
                    publish()
                    if (migrateLegacy) mutable.value.values.filter { entry -> records.values.none { record -> record.tracks.any { it.id == entry.track.id } } }
                        .forEach { records[it.track.id] = DownloadCollection(it.track, listOf(it.track)) }
                    migrateLegacy = false
                    val kept = records.values.flatMap { it.tracks }.mapTo(hashSetOf()) { it.id }
                    val orphaned = mutableListOf<String>()
                    downloadManager.downloadIndex.getDownloads().use { cursor -> while (cursor.moveToNext()) {
                        val request = cursor.download.request
                        // Spotify HLS files from the native-engine builds can no longer play:
                        // drop them, and their collections queue them again from YouTube Music.
                        val known = request.uri.scheme == YouTubeUris.SCHEME || isAddonFileKey(request.customCacheKey)
                        if (Replacements.isStaged(request.id)) continue
                        if (request.id !in kept || !known) orphaned.add(request.id)
                    } }
                    orphaned.forEach(downloadManager::removeDownload)
                    settleReplacements(application)
                    save(); publish()
                    // Also reclaims audio left behind by removals made before this sweep existed.
                    scheduleSweep()
                    MusicFolder.start(application)
                }
                override fun onDownloadChanged(downloadManager: DownloadManager, download: Download, finalException: Exception?) {
                    if (Replacements.isStaged(download.request.id)) settleReplacements(application)
                    else if (download.state == Download.STATE_FAILED) giveUpPick(download.request)
                    publish()
                    if (download.state == Download.STATE_COMPLETED) {
                        scope.launch(Dispatchers.IO) { AudioIndex.get(application).flush() }
                        MusicFolder.saveWaiting(application)
                    }
                }
                override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) {
                    decodedTracks.remove(download.request.id); publish(); scheduleSweep()
                    MusicFolder.downloadRemoved(application, download.request.id)
                }
            })
            scope.launch { SourcePicks.changes.collect { id -> pickChanged(application, id) } }
            scope.launch { NetworkMonitor.online.collect { online ->
                if (online) created.resumeDownloads() else created.pauseDownloads()
                samples.clear(); speed = 0.0; publish()
            } }
        }
    }

    /** The request of [trackId]'s finished download, or null while there is none. */
    internal fun finished(context: Context, trackId: String): DownloadRequest? = runCatching {
        manager(context).downloadIndex.getDownload(trackId)?.takeIf { it.state == Download.STATE_COMPLETED }?.request
    }.getOrNull()

    /** The finished download [trackId] plays from when Melo chooses its copy; offline, any it has. */
    internal fun usualFile(context: Context, trackId: String): DownloadRequest? = finished(context, trackId)
        ?.takeIf { PickFiles.mayPlay(it.customCacheKey, it.uri.toString(), trackId, null, NetworkMonitor.online.value) }

    // Another copy for a downloaded song -----------------------------------------------------------

    /** Whether [trackId]'s download is not the copy it should play from now, so it could be fetched again. */
    fun isOutdated(context: Context, trackId: String): Boolean {
        val request = finished(context, trackId) ?: return false
        val pick = SourcePicks.of(trackId) ?: return PickFiles.isPicked(request.customCacheKey)
        return !PickFiles.holds(request.customCacheKey, request.uri.toString(), trackId, pick)
    }

    /** Fetches [trackId]'s download again from the copy it plays from now. The old file stays until the new one is whole. */
    fun replace(context: Context, trackId: String) {
        val current = manager(context)
        refusedPicks.remove(trackId)
        // The new file must not share its name with the one it replaces.
        if (!isOutdated(context, trackId) || records.values.none { record -> record.tracks.any { it.id == trackId } }) return
        // A file still waiting from an earlier choice is not wanted any more.
        if (runCatching { current.downloadIndex.getDownload(Replacements.stagedId(trackId)) }.getOrNull() != null) {
            current.removeDownload(Replacements.stagedId(trackId))
        }
        setReplacing(mutableReplacing.value + trackId)
        publish()
        ContextCompat.startForegroundService(context.applicationContext, Intent(context, MeloDownloadService::class.java))
    }

    /** The pick of [trackId] changed: a download that is not finished yet starts again from the new copy. */
    fun pickChanged(context: Context, trackId: String) {
        refusedPicks.remove(trackId)
        val current = manager(context)
        if (preparation?.first == trackId) preparation?.second?.cancel()
        if (trackId in mutableReplacing.value) {
            if (isOutdated(context, trackId)) { replace(context, trackId); return }
            // Back to the copy its file already holds.
            setReplacing(mutableReplacing.value - trackId)
            if (runCatching { current.downloadIndex.getDownload(Replacements.stagedId(trackId)) }.getOrNull() != null) {
                current.removeDownload(Replacements.stagedId(trackId))
            }
            return
        }
        val entry = mutable.value[trackId] ?: return
        if (entry.isComplete || entry.queued) return
        failed.remove(trackId)
        current.removeDownload(trackId)
        publish()
        start(context)
    }

    private fun replacingFile(context: Context) = AtomicFile(File(context.noBackupFilesDir, "download-replacements.txt"))

    private fun setReplacing(ids: Set<String>) {
        if (mutableReplacing.value == ids) return
        mutableReplacing.value = ids
        val file = replacingFile(app ?: return)
        runCatching {
            val stream = file.startWrite()
            try { stream.write(Replacements.encode(ids).toByteArray()); file.finishWrite(stream) } catch (failure: Exception) { file.failWrite(stream); throw failure }
        }
    }

    /** Moves each staged file that is whole into its song's place, and drops those nobody can use. */
    private fun settleReplacements(context: Context) {
        val current = manager ?: return
        val store = index ?: return
        val kept = records.values.flatMap { it.tracks }.mapTo(hashSetOf()) { it.id }
        val staged = mutableListOf<Download>()
        current.downloadIndex.getDownloads().use { cursor -> while (cursor.moveToNext()) {
            if (Replacements.isStaged(cursor.download.request.id)) staged.add(cursor.download)
        } }
        for (download in staged) {
            if (download.state == Download.STATE_REMOVING || download.state == Download.STATE_RESTARTING) continue
            val song = Replacements.songOf(download.request.id)
            // Another copy was chosen while this one was on its way: the next round fetches that one.
            val pick = SourcePicks.of(song)
            val isWanted = if (pick == null) !PickFiles.isPicked(download.request.customCacheKey)
                else PickFiles.holds(download.request.customCacheKey, download.request.uri.toString(), song, pick)
            if (!isWanted && song in mutableReplacing.value) { current.removeDownload(download.request.id); continue }
            val step = Replacements.next(
                complete = download.state == Download.STATE_COMPLETED, failed = download.state == Download.STATE_FAILED,
                waitedFor = song in mutableReplacing.value, songKept = song in kept,
            )
            when (step) {
                Replacements.Step.WAIT -> Unit
                Replacements.Step.DROP -> {
                    if (download.state == Download.STATE_FAILED) replacementFailed(song, download.request)
                    current.removeDownload(download.request.id)
                    setReplacing(mutableReplacing.value - song)
                }
                Replacements.Step.SWAP -> {
                    // Written straight to the index: the manager would delete the bytes with the staged row.
                    // The song's row goes first, so a stop in between leaves a whole file and is finished at the next start.
                    store.putDownload(Download(
                        download.request.copyWithId(song), Download.STATE_COMPLETED, download.startTimeMs, download.updateTimeMs,
                        download.contentLength, Download.STOP_REASON_NONE, Download.FAILURE_REASON_NONE,
                        DownloadProgress().apply { bytesDownloaded = download.bytesDownloaded; percentDownloaded = 100f },
                    ))
                    store.removeDownload(download.request.id)
                    decodedTracks.remove(download.request.id); decodedTracks.remove(song)
                    setReplacing(mutableReplacing.value - song)
                    // Nothing refers to the old file any more, which releases it.
                    scheduleSweep()
                    publish()
                    MusicFolder.saveWaiting(context)
                }
            }
        }
        setReplacing(mutableReplacing.value intersect kept)
    }

    private fun replacementFailed(song: String, request: DownloadRequest?) {
        val title = mutable.value[song]?.track?.title ?: request?.let(::trackOf)?.title.orEmpty()
        val pick = SourcePicks.of(song)
        PickedPlayback.announce(title, pick ?: SourcePick("", "", "", "", null), PickedPlayback.Trouble.REPLACE)
    }

    /** A picked file that would not download gives way to the usual copy; the pick stays. */
    private fun giveUpPick(request: DownloadRequest) {
        val pick = SourcePicks.of(request.id) ?: return
        if (!PickFiles.isPicked(request.customCacheKey) || refusedPicks[request.id] == pick) return
        refusedPicks[request.id] = pick
        PickedPlayback.announce(trackOf(request)?.title.orEmpty(), pick, PickedPlayback.Trouble.DOWNLOAD)
        manager?.removeDownload(request.id)
    }

    /**
     * The request that keeps [pick] for [track], or null, told to the listener, when its source keeps to
     * streaming or will not open it. For a [replacement] nothing changes then, and the old file stays.
     */
    private suspend fun pickedRequest(context: Context, track: Music, pick: SourcePick, requestId: String, ceiling: Long?): DownloadRequest? {
        val data = encodePins(listOf(track)).toByteArray()
        if (pick.isYouTube) {
            val address = YouTubeUris.withCeiling(android.net.Uri.parse("${YouTubeUris.SCHEME}://track/${pick.rowId}"), ceiling)
            return DownloadRequest.Builder(requestId, address).setCustomCacheKey(PickFiles.videoKey(track.id, pick.rowId, ceiling)).setData(data).build()
        }
        AddonResolver.init(context)
        val allowed = AddonResolver.allowsDownloads(pick.sourceId)
        val found = if (!allowed) null else withContext(Dispatchers.IO) { AddonResolver.openPick(pick.sourceId, pick.rowId, forDownload = true) }
        if (found == null) {
            PickedPlayback.announce(track.title, pick, if (allowed) PickedPlayback.Trouble.DOWNLOAD else PickedPlayback.Trouble.KEEPS_TO_STREAMING)
            return null
        }
        return DownloadRequest.Builder(requestId, android.net.Uri.parse(found.stream.url))
            .setCustomCacheKey(PickFiles.rowKey(pick.sourceId, pick.rowId, track.id)).setData(data).build()
    }

    private fun scheduleSweep() {
        val context = app ?: return
        val current = manager ?: return
        sweep?.cancel()
        sweep = scope.launch(Dispatchers.IO) {
            delay(SWEEP_DELAY_MS)
            sweepOrphanedAudio(context, current)
        }
    }

    /** Removed downloads can leave audio behind (the segments of earlier Spotify HLS downloads,
     * which the progressive downloader cannot enumerate). Audio is keyed by file, so every audio
     * key no live download refers to is released. */
    private fun sweepOrphanedAudio(context: Context, current: DownloadManager) {
        val store = cache(context)
        val index = AudioIndex.get(context)
        val live = hashSetOf<String>()
        current.downloadIndex.getDownloads().use { cursor -> while (cursor.moveToNext()) {
            val download = cursor.download
            if (download.state == Download.STATE_REMOVING) continue
            // The key it was written under (a capped file has its own) and the file the index knows.
            val written = download.request.customCacheKey
            // A picked file says nothing of the song's own, which may be the one it replaced.
            val indexed = index.record(download.request.id)?.file?.hex?.let(AudioCache::key).takeUnless { PickFiles.isPicked(written) }
            // A live download whose file is unknown could share any key: keep everything.
            if (written == null && indexed == null) { mutableBytes.value = store.cacheSpace; return }
            written?.let(live::add)
            indexed?.let(live::add)
        } }
        store.keys.filter { (AudioCache.isAudioKey(it) || isAddonFileKey(it)) && it !in live }.forEach(store::removeResource)
        mutableBytes.value = store.cacheSpace
    }

    private fun save() {
        val context = app ?: return
        val file = AtomicFile(File(context.noBackupFilesDir, "download-collections.json"))
        val stream = file.startWrite()
        try { stream.write(encodeDownloadCollections(records.values).toByteArray()); file.finishWrite(stream) }
        catch (failure: Exception) { file.failWrite(stream); throw failure }
    }

    /**
     * Each download's track, decoded once. Publishing runs every second while anything
     * downloads, over every download there is, so decoding each one's JSON afresh every
     * time was thousands of throwaway objects a second for a large library.
     */
    private val decodedTracks = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Music>>()

    private fun trackOf(request: androidx.media3.exoplayer.offline.DownloadRequest): Music? {
        val fingerprint = request.data.contentHashCode()
        decodedTracks[request.id]?.let { (seen, track) -> if (seen == fingerprint) return track }
        val track = decodePins(request.data.decodeToString()).firstOrNull() ?: return null
        decodedTracks[request.id] = fingerprint to track
        return track
    }

    internal fun publish() {
        val current = manager ?: return
        val active = current.currentDownloads.associateBy { it.request.id }
        val found = linkedMapOf<String, DownloadedTrack>()
        val wanted = records.values.flatMap { it.tracks }.associateBy { it.id }
        // The index can change under the cursor while it is read (a removal, a finished
        // download), and the cursor then fails on a row that is no longer there. The next
        // publish, a second later, reads it whole; until then the last one stands.
        try { current.downloadIndex.getDownloads().use { cursor -> while (cursor.moveToNext()) {
            val download = active[cursor.download.request.id] ?: cursor.download
            if (Replacements.isStaged(download.request.id)) continue
            val track = trackOf(download.request) ?: continue
            if (!migrateLegacy && track.id !in wanted) continue
            if (download.state == Download.STATE_REMOVING) continue
            val complete = download.state == Download.STATE_COMPLETED
            val expected = download.contentLength.takeIf { it > 0 } ?: app?.let { AudioIndex.get(it).record(track.id)?.file?.expectedBytes } ?: 0
            val percent = if (complete) 100f else maxOf(download.percentDownloaded.coerceAtLeast(0f),
                if (expected > 0) (download.bytesDownloaded * 100f / expected).coerceAtMost(99.9f) else 0f)
            found[track.id] = DownloadedTrack(track, complete,
                percent, download.bytesDownloaded, expected,
                download.state == Download.STATE_FAILED, paused = !NetworkMonitor.online.value,
                completedAtMs = if (complete) download.updateTimeMs else 0)
        } } } catch (unreadable: IllegalStateException) {
            return
        } catch (unreadable: android.database.SQLException) {
            return
        }
        wanted.forEach { (id, track) -> if (id !in found) found[id] = DownloadedTrack(
            track, false, 0f, failed = id in failed, queued = true, paused = !NetworkMonitor.online.value,
        ) }
        mutable.value = found
        val now = SystemClock.elapsedRealtime()
        val bytes = found.values.sumOf { it.bytes }
        if (samples.lastOrNull()?.second?.let { bytes < it } == true) samples.clear()
        samples.addLast(now to bytes)
        while (samples.size > 2 && samples.first().first < now - 15_000) samples.removeFirst()
        val first = samples.first()
        speed = if (now - first.first >= 1_000) (bytes - first.second) * 1000.0 / (now - first.first) else 0.0
        mutableCollections.value = records.mapValues { (_, value) ->
            collectionProgress(value, found, failed, !NetworkMonitor.online.value, speed)
        }
    }

    fun start(context: Context) {
        manager(context); publish()
        if (context !is MeloDownloadService && hasWork()) ContextCompat.startForegroundService(context, Intent(context, MeloDownloadService::class.java))
    }

    fun enqueue(context: Context, item: Music, tracks: List<Music>, onFailure: () -> Unit = {}) {
        manager(context)
        val spotify = tracks.filterNot(Music::isLocalTrack)
        if (spotify.isEmpty()) return
        records[item.id] = DownloadCollection(item, spotify)
        spotify.forEach { track ->
            failed.remove(track.id); failures[track.id] = onFailure
            if (mutable.value[track.id]?.failed == true) manager?.removeDownload(track.id)
        }
        save(); publish()
        ContextCompat.startForegroundService(context.applicationContext, Intent(context, MeloDownloadService::class.java))
    }

    /** Compatibility for callers requesting an individual track. */
    fun add(context: Context, track: Music, onFailure: () -> Unit) = enqueue(context, track, listOf(track), onFailure)

    internal suspend fun prepareNext(): Boolean = coroutineScope {
        if (!NetworkMonitor.online.value) return@coroutineScope false
        val current = manager ?: return@coroutineScope false
        if (!current.isInitialized) return@coroutineScope false
        val tracks = records.values.flatMap { it.tracks }
        val waiting = tracks.firstOrNull { mutable.value[it.id]?.queued == true && it.id !in failed }
        // Songs with no file at all go before those that only change theirs.
        val replaced = if (waiting != null) null else tracks.firstOrNull {
            it.id in mutableReplacing.value && current.downloadIndex.getDownload(Replacements.stagedId(it.id)) == null
        }
        val track = waiting ?: replaced ?: return@coroutineScope false
        val operation = async(start = CoroutineStart.LAZY) { prepareTrack(track, current, replacement = waiting == null) }
        preparation = track.id to operation
        try { operation.start(); operation.await() }
        catch (cancelled: CancellationException) { currentCoroutineContext().ensureActive() }
        finally { if (preparation?.second === operation) preparation = null }
        publish()
        true
    }

    private suspend fun prepareTrack(track: Music, current: DownloadManager, replacement: Boolean) {
        val context = checkNotNull(app)
        val requestId = if (replacement) Replacements.stagedId(track.id) else track.id
        try {
            withContext(Dispatchers.IO) { AudioIndex.get(context).describe(track, played = false) }
            // YouTube Music tracks and Spotify tracks are both kept as their YouTube Music file, at
            // the download quality of the connection it is fetched on. A capped file has a key of
            // its own, which playback reads back from the request. At Lossless, an add-on that
            // allows downloads and holds the recording supplies the file instead.
            val settings = `in`.melo.data.preferences.SettingsStore.get(context).settings.value
            val quality = `in`.melo.data.AudioQuality.currentDownload(context, settings)
            // The listener's pick is kept as it is; one that cannot be leaves the usual copy.
            val pick = SourcePicks.of(track.id)?.takeIf { refusedPicks[track.id] != it }
            val picked = pick?.let { pickedRequest(context, track, it, requestId, quality.ceiling) }
            if (pick != null && picked == null) {
                refusedPicks[track.id] = pick
                // The file it has already stands.
                if (replacement) { setReplacing(mutableReplacing.value - track.id); return }
            }
            val address = YouTubeUris.of(track)
            // A video is kept as its song, under the video's own id so the library still finds it.
            val song = if (picked != null) null else SongFirst.find(address, SongFirst.PATIENT_MS)
            val addonFile = if (picked != null) null else addonFileFor(context, track, song, quality == `in`.melo.data.AudioQuality.LOSSLESS)
            val request = picked ?: if (addonFile != null) {
                DownloadRequest.Builder(requestId, android.net.Uri.parse(addonFile.stream.url))
                    .setCustomCacheKey(addonFileKey(addonFile.addonId, track.id))
                    .setData(encodePins(listOf(track)).toByteArray()).build()
            } else {
                val ceiling = quality.ceiling
                checkNotNull(address)
                val file = if (address.authority == "track") YouTubeUris.playing(address, song?.id ?: track.id) else address
                val key = if (song != null) YouTubeUris.songDownloadKey(track.id, ceiling) else YouTubeUris.cacheKey(track.id, ceiling)
                DownloadRequest.Builder(requestId, YouTubeUris.withCeiling(file, ceiling)).setCustomCacheKey(key)
                    .setData(encodePins(listOf(track)).toByteArray()).build()
            }
            // A user can cancel a collection while it is being prepared.
            if (records.values.any { record -> record.tracks.any { it.id == track.id } }) {
                current.addDownload(request)
                // Wait for the persistent index before selecting the next missing track.
                withTimeout(5_000) { while (current.downloadIndex.getDownload(requestId) == null) delay(50) }
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) {
            if (NetworkMonitor.online.value) {
                if (replacement) { setReplacing(mutableReplacing.value - track.id); replacementFailed(track.id, null) }
                else { failed.add(track.id); failures.remove(track.id)?.invoke() }
            }
        }
    }

    /**
     * The add-on file a download keeps, or null for the YouTube Music file. A row picked from an
     * add-on has no other source, so it fails when its add-on keeps to playback.
     */
    private suspend fun addonFileFor(context: Context, track: Music, song: Music?, lossless: Boolean): ResolvedStream? {
        AddonResolver.init(context)
        AddonUris.split(track.id)?.let { (addonId, rowId) ->
            return checkNotNull(withContext(Dispatchers.IO) { AddonResolver.streamRow(addonId, rowId, forDownload = true) })
        }
        if (!lossless) return null
        val wanted = song ?: track
        val target = AddonMatcher.Target(
            title = wanted.title,
            artist = wanted.subtitle,
            durationSec = (wanted.durationMs / 1000).takeIf { it > 0 },
            album = wanted.album.ifBlank { null },
            videoId = `in`.melo.data.muzo.MuzoCatalogue.videoIdOf(wanted.id),
        )
        return runCatching { withContext(Dispatchers.IO) { AddonResolver.directStream(track.id, target, forDownload = true) } }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()
    }

    internal fun hasWork(): Boolean = records.values.any { collection -> collection.tracks.any { track ->
        val state = mutable.value[track.id]
        track.id !in failed && state?.failed != true && state?.isComplete != true
    } } || mutableReplacing.value.isNotEmpty() || manager?.currentDownloads?.any { it.state == Download.STATE_REMOVING } == true || MusicFolder.busy

    fun remove(context: Context, itemId: String) {
        manager(context)
        // Removing a group or an explicit single preserves files referenced by other requests.
        val removed = records.remove(itemId) ?: return
        removeUnreferenced(removed.tracks.map { it.id })
    }

    fun cancel(context: Context, itemId: String) {
        manager(context)
        val removed = records[itemId] ?: return
        val completed = mutable.value.filterValues { it.isComplete }.keys
        records = cancelDownloadCollection(records, itemId, completed).toMap(linkedMapOf())
        removeUnreferenced(removed.tracks.map { it.id })
    }

    /** Stops wanting one song that would not download; the rest of what was asked for stays. */
    fun giveUp(context: Context, trackId: String) {
        manager(context)
        records = withoutTrack(records, trackId).toMap(linkedMapOf())
        removeUnreferenced(listOf(trackId))
    }

    private fun removeUnreferenced(candidates: List<String>) {
        save()
        val kept = records.values.flatMap { it.tracks }.mapTo(hashSetOf()) { it.id }
        preparation?.takeIf { it.first !in kept }?.second?.cancel()
        candidates.filterNot { it in kept }.forEach {
            manager?.removeDownload(it); failed.remove(it); failures.remove(it); refusedPicks.remove(it)
            if (it in mutableReplacing.value) { manager?.removeDownload(Replacements.stagedId(it)); setReplacing(mutableReplacing.value - it) }
        }
        publish()
    }
    fun removeAll(context: Context) {
        manager(context); records.clear(); preparation?.second?.cancel(); failed.clear(); failures.clear(); refusedPicks.clear(); setReplacing(emptySet()); save(); manager?.removeAllDownloads(); publish()
    }
    fun sizeBytes(context: Context): Long = cache(context).cacheSpace

    /** What a finished download's file is: its format as the file itself says, and its bitrate. */
    data class FileInfo(val mimeType: String?, val bitrateBps: Int?)

    fun fileInfo(context: Context, track: Music, bytes: Long): FileInfo {
        val mime = runCatching {
            val key = manager(context).downloadIndex.getDownload(track.id)?.request?.customCacheKey ?: track.id
            val file = cache(context).getCachedSpans(key).firstOrNull { it.isCached && it.file != null }?.file
            file?.inputStream()?.use { input -> ByteArray(12).also { input.read(it) } }?.let(::sniffMime)
        }.getOrNull()
        val bps = `in`.melo.data.fileBitrate(0, bytes, track.durationMs.toLong())
        return FileInfo(mime, `in`.melo.data.plausibleBitrate(mime, bps))
    }

    private fun sniffMime(head: ByteArray): String? {
        fun at(offset: Int, text: String) = text.indices.all { head[offset + it] == text[it].code.toByte() }
        return when {
            head[0] == 0x1A.toByte() && head[1] == 0x45.toByte() && head[2] == 0xDF.toByte() && head[3] == 0xA3.toByte() -> "audio/opus"
            at(4, "ftyp") -> "audio/mp4a-latm"
            at(0, "OggS") -> "audio/ogg"
            at(0, "fLaC") -> "audio/flac"
            at(0, "RIFF") -> "audio/wav"
            at(0, "ID3") || (head[0] == 0xFF.toByte() && head[1].toInt() and 0xE0 == 0xE0) -> "audio/mpeg"
            else -> null
        }
    }
    private const val SWEEP_DELAY_MS = 500L

}

/** Owns even the preparation phase, so leaving the activity never abandons a batch. */
@UnstableApi
class MeloDownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var worker: Job? = null
    private val notificationItems = linkedSetOf<String>()
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.downloads_channel), NotificationManager.IMPORTANCE_LOW))
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // First, before anything that reads the download index: the system allows only
        // seconds between the start and this call.
        try {
            startForeground(NOTIFICATION, notification())
        } catch (refused: IllegalStateException) {
            // Android 12+ refuses a start from the background (ForegroundServiceStartNotAllowed
            // is one of these), and Android 15 once the day's data-sync time is used up. The
            // downloads wait for the next time Melo is opened, which starts this again.
            DownloadCenter.manager(this).pauseDownloads()
            stopSelf(startId)
            return START_NOT_STICKY
        }
        lastStartId = startId
        DownloadCenter.start(this)
        if (worker?.isActive != true) worker = scope.launch {
            val updates = launch { while (isActive) {
                DownloadCenter.publish()
                getSystemService(NotificationManager::class.java).notify(NOTIFICATION, notification())
                delay(1_000)
            } }
            try {
                do {
                    if (!DownloadCenter.prepareNext()) delay(500)
                } while (DownloadCenter.hasWork())
            } finally {
                updates.cancel()
                withContext(NonCancellable + Dispatchers.IO) { AudioIndex.get(this@MeloDownloadService).flush() }
                stopForeground(STOP_FOREGROUND_REMOVE)
                // Not stopSelf(): a start that arrived meanwhile is owed its startForeground,
                // and stopping under it is a crash. That start's own command picks the work up.
                stopSelfResult(lastStartId)
            }
        }
        // Not sticky: a restart by the system comes from the background, where a data-sync
        // service may not start. Opening Melo resumes whatever is left.
        return START_NOT_STICKY
    }
    private var lastStartId = 0
    private fun notification(): Notification {
        val all = DownloadCenter.collections.value
        notificationItems.addAll(all.filterValues { !it.isComplete }.keys)
        val progress = all.filterKeys { it in notificationItems }.values.toList()
        val done = progress.sumOf { it.completed }
        val total = progress.sumOf { it.total }
        val percent = if (total == 0) 100 else progress.sumOf { it.percent * it.total } / total
        val eta = progress.mapNotNull { it.remainingSeconds }.maxOrNull()
        val replacing = DownloadCenter.replacing.value.firstOrNull()?.takeIf { progress.all { it.isComplete } }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val saving = MusicFolder.saving.value?.takeIf { progress.all { it.isComplete } }
        if (saving != null) return base(open).setContentTitle(saving.title)
            .setContentText(getString(R.string.music_folder_saving, saving.done + 1, saving.total))
            .setProgress(saving.total, saving.done, false).build()
        if (replacing != null) return base(open).setContentTitle(DownloadCenter.downloads.value[replacing]?.track?.title ?: getString(R.string.library_tab_downloads))
            .setContentText(getString(R.string.source_replacing)).setProgress(0, 0, true).build()
        val text = when {
            progress.any { it.paused } -> getString(R.string.download_waiting_network)
            progress.any { it.failed } -> getString(R.string.download_retry_needed)
            else -> downloadProgressText(this, percent, done, total, eta)
        }
        val title = progress.singleOrNull()?.collection?.item?.title ?: getString(R.string.library_tab_downloads)
        return base(open).setContentTitle(title).setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setProgress(100, percent, total == 0).build()
    }
    private fun base(open: PendingIntent) = NotificationCompat.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_stat_melo)
        .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setCategory(NotificationCompat.CATEGORY_PROGRESS)
    override fun onTimeout(startId: Int, fgsType: Int) { DownloadCenter.manager(this).pauseDownloads(); stopSelf() }
    override fun onDestroy() { scope.cancel(); super.onDestroy() }
    private companion object { val CHANNEL = `in`.melo.data.MeloStorageIds.downloadNotificationChannel; const val NOTIFICATION = 7301 }
}

fun downloadProgressText(context: Context, percent: Int, completed: Int, total: Int, seconds: Long?): String {
    val eta = seconds?.let { if (it < 60) context.getString(R.string.download_eta_seconds, it)
        else context.getString(R.string.download_eta_minutes, (it + 59) / 60) }
        ?: context.getString(R.string.download_eta_calculating)
    return context.getString(R.string.collection_download_progress, percent, completed, total, eta)
}
