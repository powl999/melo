/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.AtomicFile
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.exoplayer.offline.DownloadRequest
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import `in`.melo.data.LocalLibrary
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.addons.AddonResolver
import `in`.melo.data.isLocalTrack
import `in`.melo.data.tags.FlacTags
import `in`.melo.data.tags.Mp4Tags
import `in`.melo.data.tags.OpusToOgg
import `in`.melo.data.tags.SongTags
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream

/**
 * Copies finished downloads into the phone's Music/Melo folder, where other players find them. The
 * download itself stays as it is. A copy is seen by others only once all of it is written, and what
 * was cut short is taken away: at once, or at the next start when the phone stopped Melo.
 */
@UnstableApi
object MusicFolder {
    /** Why a song was not saved. */
    enum class Why { ADDON, NOT_DOWNLOADED, UNKNOWN_FILE, NO_SPACE, FAILED }

    /** What there is to save of a song, an album or a playlist. */
    data class Offer(
        /** Those an add-on keeps to itself among them: the result names them. */
        val tracks: List<Music>,
        /** How many of them can be saved, and what they take. */
        val count: Int,
        val bytes: Long,
    ) {
        val refused: Boolean get() = count == 0
    }

    data class Saving(val done: Int, val total: Int, val title: String)

    data class Unsaved(val track: Music, val why: Why)

    /** What came of the last save someone asked for. [untagged] files carry the song in their name only. */
    data class Result(
        val saved: Int, val already: Int, val untagged: Int, val unsaved: List<Unsaved>, val stopped: Boolean, val title: String,
    ) {
        val noSpace: Boolean get() = unsaved.any { it.why == Why.NO_SPACE }
    }

    private class NoSpace : IOException()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val turn = Mutex()
    private val jobs = java.util.Collections.synchronizedSet(HashSet<Job>())
    private var memory: MusicFolderMemory? = null

    private val mutableSaving = MutableStateFlow<Saving?>(null)
    val saving = mutableSaving.asStateFlow()
    private val mutableResult = MutableStateFlow<Result?>(null)
    /** Stays until the next save, so the list of what could not be saved can be opened later. */
    val result = mutableResult.asStateFlow()
    private val mutableFinished = MutableSharedFlow<Result>(extraBufferCapacity = 4)
    /** Each save someone asked for, as it ends. */
    val finished = mutableFinished.asSharedFlow()
    private val mutableChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST)
    /** A copy, or the download of one, came or went: the phone's own music is to be read again. */
    val changes = mutableChanges.asSharedFlow()

    /** Whether something is being written, so the download service stays for it. */
    val busy: Boolean get() = jobs.isNotEmpty()

    /** Before Android 10 the shared folders are open only with the storage permission. */
    fun needsPermission(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

    // What can be saved --------------------------------------------------------------------------

    /** What [tracks] have to save, or null when none of them is downloaded. Reads the download index. */
    fun offer(context: Context, tracks: List<Music>): Offer? {
        val downloads = DownloadCenter.downloads.value
        val done = tracks.distinctBy { it.id }.mapNotNull { downloads[it.id] }
            .filter { it.isComplete && !it.track.isLocalTrack && it.track.kind == MusicKind.Track }
        if (done.isEmpty()) return null
        val allowed = done.filter { entry -> DownloadCenter.finished(context, entry.track.id)?.let(::mayLeave) == true }
        return Offer(done.map { it.track }, allowed.size, allowed.sumOf { it.bytes })
    }

    /** An add-on that keeps its files to itself keeps them here too, and so does one that is no longer there to ask. */
    private fun mayLeave(request: DownloadRequest): Boolean {
        val key = request.customCacheKey
        if (!isAddonFileKey(key)) return true
        return AddonResolver.allowsDownloads(addonOf(key!!, request.id) ?: return false)
    }

    // Saving -------------------------------------------------------------------------------------

    /** Saves the downloads among [tracks]; [title] is what the message at the end calls them. */
    fun save(context: Context, tracks: List<Music>, title: String) {
        val app = context.applicationContext
        run { saveAll(app, tracks.distinctBy { it.id }, title, byItself = false) }
        // A whole album goes on when Melo leaves the screen; one song is written before that matters.
        if (tracks.size > 1) try {
            ContextCompat.startForegroundService(app, android.content.Intent(app, MeloDownloadService::class.java))
        } catch (refused: IllegalStateException) { Log.w(TAG, "saving without the download service", refused) }
    }

    /** Puts the last result away once it has been read. */
    fun forgetResult() { mutableResult.value = null }

    fun stop() { synchronized(jobs) { jobs.toList() }.forEach { it.cancel() } }

    /**
     * Whether downloads are saved as they finish. Switched on, it starts with the ones that finish
     * from then on; what was downloaded before is left for its own menu.
     */
    suspend fun saveNewDownloads(context: Context, on: Boolean) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (on != (remembered(app).since > 0)) {
            remember(app) { it.copy(since = if (on) System.currentTimeMillis() else 0, tries = emptyMap()) }
        }
    }

    /** Saves what finished downloading since [saveNewDownloads] was switched on and is not in the folder yet. */
    internal fun saveWaiting(context: Context) {
        val app = context.applicationContext
        run {
            if (remembered(app).since <= 0 || needsPermission(app)) return@run
            val waiting = waitingForMusicFolder(DownloadCenter.downloads.value.values, remembered(app)).map { it.track }
            if (waiting.isNotEmpty()) saveAll(app, waiting, "", byItself = true)
        }
    }

    /** At a start: takes away a file the last run did not finish, then goes on with new downloads. */
    internal fun start(context: Context) {
        val app = context.applicationContext
        run {
            val half = remembered(app).writing ?: return@run
            runCatching { discard(app, half) }.onFailure { Log.w(TAG, "a half-written file is still there", it) }
            remember(app) { it.copy(writing = null) }
        }
        saveWaiting(app)
    }

    /** The download of [trackId] is gone: from now on its copy is a song of the phone like any other. */
    internal fun downloadRemoved(context: Context, trackId: String) {
        val app = context.applicationContext
        scope.launch { if (remembered(app).copies.any { it.trackId == trackId }) mutableChanges.tryEmit(Unit) }
    }

    /**
     * The names in the folder that are copies of songs Melo still keeps as downloads, so the scan of
     * the phone's music does not list those songs a second time.
     */
    internal fun namesOfDownloads(context: Context): Set<String> {
        val copies = remembered(context.applicationContext).copies
        if (copies.isEmpty()) return emptySet()
        return copies.filter { DownloadCenter.finished(context, it.trackId) != null }.mapTo(HashSet()) { it.name }
    }

    private fun run(work: suspend () -> Unit) {
        val job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) { turn.withLock { work() } }
        jobs += job
        job.invokeOnCompletion { jobs -= job }
        job.start()
    }

    private suspend fun saveAll(app: Context, tracks: List<Music>, title: String, byItself: Boolean) {
        var saved = 0
        var already = 0
        var untagged = 0
        var stopped = false
        val unsaved = ArrayList<Unsaved>()
        try {
            for ((index, track) in tracks.withIndex()) {
                currentCoroutineContext().ensureActive()
                mutableSaving.value = Saving(index, tracks.size, track.title)
                val why = try {
                    when (saveOne(app, track)) {
                        Saved.TAGGED -> saved++
                        Saved.NAME_ONLY -> { saved++; untagged++ }
                        Saved.ALREADY -> already++
                    }
                    null
                } catch (refused: Refused) { refused.why
                } catch (full: NoSpace) { Why.NO_SPACE
                } catch (cancelled: CancellationException) { throw cancelled
                } catch (failure: Exception) {
                    Log.w(TAG, "could not save a download to the Music folder", failure)
                    Why.FAILED
                }
                if (why == null) continue
                unsaved += Unsaved(track, why)
                // Without room the rest would fail one by one; they are listed as they are.
                if (why == Why.NO_SPACE) { tracks.drop(index + 1).forEach { unsaved += Unsaved(it, Why.NO_SPACE) }; break }
                if (byItself) remember(app) { it.copy(tries = it.tries + (track.id to (it.tries[track.id] ?: 0) + 1)) }
            }
        } catch (cancelled: CancellationException) {
            stopped = true
        } finally {
            mutableSaving.value = null
            if (saved > 0) mutableChanges.tryEmit(Unit)
        }
        val outcome = Result(saved, already, untagged, unsaved, stopped, title)
        // What Melo does by itself is only worth a word when the phone is full.
        if (!byItself || outcome.noSpace) { mutableResult.value = outcome; mutableFinished.tryEmit(outcome) }
    }

    private enum class Saved { TAGGED, NAME_ONLY, ALREADY }
    private class Refused(val why: Why) : IOException()

    private suspend fun saveOne(app: Context, track: Music): Saved {
        val entry = DownloadCenter.downloads.value[track.id]?.takeIf { it.isComplete } ?: throw Refused(Why.NOT_DOWNLOADED)
        val request = DownloadCenter.finished(app, track.id) ?: throw Refused(Why.NOT_DOWNLOADED)
        if (!mayLeave(request)) throw Refused(Why.ADDON)
        remembered(app).copyOf(track.id, entry.completedAtMs)?.let { copy ->
            if (stillThere(app, copy)) return Saved.ALREADY
            remember(app) { it.copy(copies = it.copies - copy) }
        }
        val source = KeptFile(app, request, entry.bytes)
        if (source.length <= 0 || !source.isWhole()) throw Refused(Why.NOT_DOWNLOADED)
        val job = currentCoroutineContext()
        val head = source.read(0, minOf(HEAD_BYTES, source.length).toInt())
        val found = SoundFile.of(head) ?: throw Refused(Why.UNKNOWN_FILE)
        val file = tagged(app, entry.track, source, found, job)
            // A file that cannot take the details is still saved as it is, under its name.
            ?: Outcome(found, source.length, found.namesItsSong(head)) { sink, step -> source.copy(0, source.length, sink, step) }
        val kind = file.kind
        val length = file.length
        val name = "${soundFileName(entry.track.title, entry.track.subtitle)}.${kind.ending}"
        val copy = { at: String, into: String -> MusicFolderCopy(track.id, at, entry.completedAtMs, into) }
        earlierCopy(app, name, length)?.let { place ->
            remember(app) { it.copy(copies = it.copies + copy(name, place)) }
            return Saved.ALREADY
        }
        if (freeBytes() < length + SPARE_BYTES) throw NoSpace()
        val body: (OutputStream) -> Unit = { sink ->
            var written = 0L
            file.write(sink) { count -> written += count; job.ensureActive() }
            if (written != length) throw IOException("wrote $written of $length bytes")
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) writeRow(app, name, kind, body) { at, into -> copy(at, into) }
            else writeFile(app, name, kind, body) { at, into -> copy(at, into) }
        } catch (failure: IOException) {
            if (isOutOfSpace(failure) || freeBytes() < SPARE_BYTES / 4) throw NoSpace()
            throw failure
        }
        return if (file.tagged) Saved.TAGGED else Saved.NAME_ONLY
    }

    /** The file a download becomes in the folder: [length] is exact, and [write] tells each step how many bytes it wrote. */
    private class Outcome(val kind: SoundFile, val length: Long, val tagged: Boolean, val write: (OutputStream, (Int) -> Unit) -> Unit)

    /** [source] with the song's title, artist, album and cover in it, or null when it cannot take them. */
    private suspend fun tagged(app: Context, track: Music, source: KeptFile, kind: SoundFile, job: kotlin.coroutines.CoroutineContext): Outcome? {
        if (kind != SoundFile.M4A && kind != SoundFile.FLAC && kind != SoundFile.MATROSKA) return null
        val tags = SongTags(track.title, track.subtitle, track.album, cover(app, track.imageUrl))
        val read = { at: Long, count: Int -> job.ensureActive(); source.read(at, count) }
        return try {
            // Opus comes in WebM, where nobody looks for a song's name; in an Ogg file they do.
            if (kind == SoundFile.MATROSKA) OpusToOgg.length(source.length, tags, read)?.let { length ->
                Outcome(SoundFile.OGG, length, true) { sink, step ->
                    OpusToOgg.write(source.length, tags, read, object : OutputStream() {
                        override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)
                        override fun write(b: ByteArray, off: Int, len: Int) { sink.write(b, off, len); step(len) }
                    })
                }
            } else (if (kind == SoundFile.FLAC) FlacTags.patch(source.length, tags, read) else Mp4Tags.patch(source.length, tags, read))?.let { patch ->
                Outcome(kind, source.length + patch.growth, true) { sink, step ->
                    source.copy(0, patch.from, sink, step)
                    sink.write(patch.replacement); step(patch.replacement.size)
                    source.copy(patch.until, source.length, sink, step)
                }
            }
        } catch (cancelled: CancellationException) { throw cancelled
        } catch (failure: Exception) { Log.w(TAG, "the song's details were left out", failure); null }
    }

    /** The bytes of a download, read from where it is kept and nowhere else: a missing one is an error, never a request. */
    private class KeptFile(app: Context, private val request: DownloadRequest, reported: Long) {
        private val store = DownloadCenter.cache(app)
        private val key = request.customCacheKey ?: request.id
        val length: Long = ContentMetadata.getContentLength(store.getContentMetadata(key)).takeIf { it > 0 } ?: reported
        private val sources = CacheDataSource.Factory().setCache(store).setCacheKeyFactory { key }
            .setCacheWriteDataSinkFactory(null).setUpstreamDataSourceFactory(null)

        fun isWhole(): Boolean = store.isCached(key, 0, length)

        fun read(at: Long, count: Int): ByteArray {
            val out = ByteArrayOutputStream(count)
            copy(at, at + count, out) {}
            return out.toByteArray()
        }

        fun copy(from: Long, until: Long, sink: OutputStream, step: (Int) -> Unit) {
            if (until <= from) return
            val source = sources.createDataSource()
            try {
                source.open(DataSpec.Builder().setUri(request.uri).setKey(key).setPosition(from).setLength(until - from).build())
                val buffer = ByteArray(BUFFER_BYTES)
                var left = until - from
                while (left > 0) {
                    val count = source.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
                    if (count == C.RESULT_END_OF_INPUT) throw IOException("the download ends early")
                    sink.write(buffer, 0, count)
                    left -= count
                    step(count)
                }
            } finally { runCatching { source.close() } }
        }
    }

    // The folder ---------------------------------------------------------------------------------

    /** Writes a MediaStore row that stays hidden from everyone until it is whole. */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writeRow(app: Context, name: String, kind: SoundFile, body: (OutputStream) -> Unit, copy: (String, String) -> MusicFolderCopy) {
        val resolver = app.contentResolver
        val row = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, name)
            put(MediaStore.Audio.Media.MIME_TYPE, typeOf(kind))
            put(MediaStore.Audio.Media.RELATIVE_PATH, FOLDER)
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }) ?: throw IOException("no row for the file")
        try {
            remember(app) { it.copy(writing = row.toString()) }
            (resolver.openOutputStream(row, "w") ?: throw IOException("no way to write the file")).use(body)
            // The phone gives a file another name when the wanted one is taken.
            val given = resolver.query(row, arrayOf(MediaStore.Audio.Media.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: name
            // Known as a copy before it can be seen, or a scan in between would list it twice.
            remember(app) { it.copy(copies = it.copies + copy(given, row.toString())) }
            val shown = resolver.update(row, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
            if (shown != 1) throw IOException("the file could not be shown")
        } catch (failure: Throwable) {
            runCatching { resolver.delete(row, null, null) }
            remember(app) { known -> known.copy(writing = null, copies = known.copies.filterNot { it.place == row.toString() }) }
            throw failure
        }
        remember(app) { it.copy(writing = null) }
    }

    /** Before Android 10: written beside its place under a hidden name, then moved into it. */
    private fun writeFile(app: Context, name: String, kind: SoundFile, body: (OutputStream) -> Unit, copy: (String, String) -> MusicFolderCopy) {
        val folder = folder()
        if (!folder.isDirectory && !folder.mkdirs()) throw IOException("the folder could not be made")
        val part = File(folder, ".${name.hashCode().toUInt()}$PART")
        val target = generateSequence(0) { it + 1 }
            .map { File(folder, if (it == 0) name else "${name.substringBeforeLast('.')} ($it).${kind.ending}") }.first { !it.exists() }
        try {
            remember(app) { it.copy(writing = part.path) }
            part.outputStream().use { sink -> body(sink); sink.fd.sync() }
            remember(app) { it.copy(copies = it.copies + copy(target.name, target.path)) }
            if (!part.renameTo(target)) throw IOException("the file could not be moved into place")
        } catch (failure: Throwable) {
            part.delete()
            remember(app) { known -> known.copy(writing = null, copies = known.copies.filterNot { it.place == target.path }) }
            throw failure
        }
        remember(app) { it.copy(writing = null) }
        MediaScannerConnection.scanFile(app, arrayOf(target.path), arrayOf(typeOf(kind)), null)
    }

    /** Takes away what [place] holds if it is unfinished, and only then. */
    private fun discard(app: Context, place: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (place.startsWith("content:")) app.contentResolver.delete(Uri.parse(place), "${MediaStore.Audio.Media.IS_PENDING} = 1", null)
        } else if (place.endsWith(PART)) File(place).delete()
        remember(app) { known -> known.copy(copies = known.copies.filterNot { it.place == place && !stillThere(app, it) }) }
    }

    private fun stillThere(app: Context, copy: MusicFolderCopy): Boolean =
        if (!copy.place.startsWith("content:")) File(copy.place).exists()
        else runCatching {
            app.contentResolver.query(Uri.parse(copy.place), arrayOf(MediaStore.Audio.Media._ID), null, null, null)?.use { it.moveToFirst() }
        }.getOrNull() == true

    /**
     * A file an earlier install of Melo left in the folder under this name and of about this size.
     * The size may differ by what a cover takes.
     */
    private fun earlierCopy(app: Context, name: String, length: Long): String? {
        val known = remembered(app).copies.mapTo(HashSet()) { it.name }
        if (name in known) return null
        fun near(size: Long) = kotlin.math.abs(size - length) <= maxOf(length / 100, COVER_SLACK_BYTES)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return File(folder(), name).takeIf { it.isFile && near(it.length()) }?.path
        }
        if (!LocalLibrary(app).hasPermission()) return null
        return runCatching {
            val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            app.contentResolver.query(
                collection, arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.SIZE),
                "${MediaStore.Audio.Media.RELATIVE_PATH} = ? AND ${MediaStore.Audio.Media.DISPLAY_NAME} = ?", arrayOf(FOLDER, name), null,
            )?.use { rows -> if (rows.moveToFirst() && near(rows.getLong(1))) "$collection/${rows.getLong(0)}" else null }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun folder(): File = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Melo")

    @Suppress("DEPRECATION")
    private fun freeBytes(): Long = Environment.getExternalStorageDirectory().usableSpace

    /** What this phone files the ending under; a type that does not match it earns the file a second ending. */
    private fun typeOf(kind: SoundFile): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(kind.ending)?.takeIf { it.startsWith("audio/") } ?: kind.mime

    private fun isOutOfSpace(failure: Throwable): Boolean = generateSequence(failure) { it.cause }.take(6).any {
        (it as? android.system.ErrnoException)?.errno == android.system.OsConstants.ENOSPC || it.message?.contains("ENOSPC") == true
    }

    /** The cover as a picture to put in the file: from the phone when it is there, and not waited for long. */
    private suspend fun cover(app: Context, url: String?): ByteArray? {
        if (url.isNullOrBlank()) return null
        return try {
            withTimeoutOrNull(COVER_WAIT_MS) {
                val request = ImageRequest.Builder(app).data(url).size(COVER_PX).allowHardware(false).build()
                val bitmap = ((app.imageLoader.execute(request) as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
                    ?: return@withTimeoutOrNull null
                ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray().takeIf { it.isNotEmpty() }
            }
        } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { null }
    }

    // Memory -------------------------------------------------------------------------------------

    private fun file(app: Context) = AtomicFile(File(app.noBackupFilesDir, "music-folder.json"))

    @Synchronized private fun remembered(app: Context): MusicFolderMemory = memory ?: runCatching {
        file(app).openRead().bufferedReader().use { it.readText() }
    }.getOrNull().let { if (it == null) MusicFolderMemory() else MusicFolderMemory.decode(it) }.also { memory = it }

    @Synchronized private fun remember(app: Context, change: (MusicFolderMemory) -> MusicFolderMemory) {
        val next = change(remembered(app))
        if (next == memory) return
        val file = file(app)
        val stream = file.startWrite()
        try { stream.write(next.encode().toByteArray()); file.finishWrite(stream) }
        catch (failure: IOException) { file.failWrite(stream); throw failure }
        memory = next
    }

    private const val TAG = "MusicFolder"
    /** As MediaStore writes it, the slash at the end included. */
    internal const val FOLDER = "Music/Melo/"
    private const val PART = ".part"
    private const val BUFFER_BYTES = 64 * 1024
    private const val HEAD_BYTES = 64L * 1024
    private const val COVER_PX = 800
    private const val COVER_WAIT_MS = 8_000L
    private const val COVER_SLACK_BYTES = 512L * 1024
}
