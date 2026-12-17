package `in`.melo.auto

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.model.toSong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * The Android Auto media browser: Melo's library as a tree, played through the same [MeloModel]
 * as the phone, so the queue, shuffle, radio and history behave as they do there.
 *
 * Android Auto asks the session to set media items; Melo's own player sets them instead, through
 * [MeloModel.play], and the session is handed [PLAYED_BY_MELO], which [Gate] lets pass unapplied.
 */
@UnstableApi
internal class AutoLibrary(private val context: Context) : MediaLibrarySession.Callback {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    /** Collections shown so far, by node id, so a tap on one finds what it was. */
    private val collections = ConcurrentHashMap<String, Music>()
    /** Track lists shown so far, by node id: a tap plays the list it was shown in. */
    private val trackLists = ConcurrentHashMap<String, List<Music>>()
    private var holding = false

    private fun model(): MeloModel {
        if (!holding) { SharedModel.acquire(this); holding = true }
        return SharedModel.get(context)
    }

    fun close() {
        scope.cancel()
        if (holding) SharedModel.release(this)
        holding = false
    }

    override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult =
        if (controller.packageName == context.packageName || controller.isTrusted || controller.packageName in CAR_CLIENTS)
            super.onConnect(session, controller)
        else MediaSession.ConnectionResult.reject()

    override fun onGetLibraryRoot(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, params: LibraryParams?):
        ListenableFuture<LibraryResult<MediaItem>> {
        val extras = Bundle().apply {
            putBoolean(SEARCH_SUPPORTED, true)
            putInt(CONTENT_STYLE_BROWSABLE, STYLE_GRID)
            putInt(CONTENT_STYLE_PLAYABLE, STYLE_LIST)
        }
        // Android Auto asks for the "recent" root to offer resuming the last app played: Melo answers with its last song.
        if (params?.isRecent == true) {
            if (`in`.melo.playback.LastQueue.load(context) == null) return Futures.immediateFuture(LibraryResult.ofError(androidx.media3.session.SessionError.ERROR_NOT_SUPPORTED))
            return Futures.immediateFuture(LibraryResult.ofItem(folder(NODE_RESUME, context.getString(R.string.app_name)),
                LibraryParams.Builder().setRecent(true).setExtras(extras).build()))
        }
        return Futures.immediateFuture(LibraryResult.ofItem(
            folder(ROOT, context.getString(R.string.app_name)), LibraryParams.Builder().setExtras(extras).build()))
    }

    override fun onGetItem(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, mediaId: String):
        ListenableFuture<LibraryResult<MediaItem>> {
        val known = collections[mediaId]?.let { collectionItem(mediaId, it) }
        return Futures.immediateFuture(if (known != null) LibraryResult.ofItem(known, null)
            else LibraryResult.ofError(androidx.media3.session.SessionError.ERROR_BAD_VALUE))
    }

    override fun onGetChildren(
        session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String,
        page: Int, pageSize: Int, params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = future {
        val children = children(parentId)
        val from = (page * pageSize).coerceAtLeast(0)
        val shown = if (pageSize in 1 until Int.MAX_VALUE) children.drop(from).take(pageSize) else children
        LibraryResult.ofItemList(shown, params)
    }

    private suspend fun children(parentId: String): List<MediaItem> {
        val model = model()
        return when (parentId) {
            ROOT -> buildList {
                add(folder(NODE_RECENT, context.getString(R.string.auto_recent), R.drawable.auto_recent))
                add(folder(NODE_LIKED, context.getString(R.string.auto_liked), R.drawable.auto_liked, playableList = true))
                add(folder(NODE_PLAYLISTS, context.getString(R.string.auto_playlists), R.drawable.auto_playlists))
                add(folder(NODE_ALBUMS, context.getString(R.string.albums), R.drawable.auto_albums))
                add(folder(NODE_DEVICE, context.getString(R.string.auto_device), R.drawable.auto_device, playableList = true))
            }
            NODE_RECENT -> mixed(NODE_RECENT, model.recent.value)
            NODE_RESUME -> {
                val snapshot = `in`.melo.playback.LastQueue.load(context) ?: return emptyList()
                val list = snapshot.entries.map { it.track }
                trackLists[NODE_RESUME] = list
                listOfNotNull(list.getOrNull(snapshot.index)?.let { trackItem(NODE_RESUME, snapshot.index, it) })
            }
            NODE_PLAYLISTS -> {
                val library = loadedLibrary(model)
                collectionsOf(model.localPlaylists.value.map { it.asMusic() } + library?.playlists.orEmpty())
            }
            NODE_ALBUMS -> collectionsOf(loadedLibrary(model)?.albums.orEmpty() + loadedLibrary(model)?.artists.orEmpty())
            NODE_LIKED -> tracks(NODE_LIKED, model.tracksOf(likedSongs()))
            NODE_DEVICE -> {
                if (model.localTracks.value.isEmpty()) model.refreshLocalTracks()
                tracks(NODE_DEVICE, withTimeoutOrNull(5_000) { model.localTracks.first { it.isNotEmpty() } }.orEmpty())
            }
            else -> {
                val item = collections[parentId] ?: return emptyList()
                tracks(parentId, model.tracksOf(item))
            }
        }
    }

    private suspend fun loadedLibrary(model: MeloModel) =
        model.library.value.content ?: withTimeoutOrNull(8_000) { model.library.first { it.content != null } }?.content

    private fun likedSongs() = Music(MeloModel.LIKED_SONGS, context.getString(R.string.auto_liked), "", MusicKind.Playlist)

    /** The recent list holds both collections and single tracks. */
    private fun mixed(node: String, items: List<Music>): List<MediaItem> {
        val singles = items.filter { it.kind == MusicKind.Track }
        trackLists[node] = singles
        var trackIndex = 0
        return items.map { item ->
            if (item.kind == MusicKind.Track) trackItem(node, trackIndex++, item)
            else collectionItem(remember(item), item)
        }
    }

    private fun collectionsOf(items: List<Music>) = items.distinctBy { it.id }.map { collectionItem(remember(it), it) }

    private fun remember(item: Music): String = (COLLECTION + item.id).also { collections[it] = item }

    private fun tracks(node: String, list: List<Music>): List<MediaItem> {
        val playable = list.filter { it.kind == MusicKind.Track }
        trackLists[node] = playable
        return playable.take(MAX_TRACKS).mapIndexed { index, track -> trackItem(node, index, track) }
    }

    override fun onSearch(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, query: String, params: LibraryParams?):
        ListenableFuture<LibraryResult<Void>> {
        scope.launch {
            val found = search(query)
            session.notifySearchResultChanged(browser, query, found.size, params)
        }
        return Futures.immediateFuture(LibraryResult.ofVoid())
    }

    override fun onGetSearchResult(
        session: MediaLibrarySession, browser: MediaSession.ControllerInfo, query: String,
        page: Int, pageSize: Int, params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = future {
        val node = SEARCH + query
        val found = trackLists[node] ?: search(query)
        val items = found.mapIndexed { index, track -> trackItem(node, index, track) }
        val from = (page * pageSize).coerceAtLeast(0)
        LibraryResult.ofItemList(if (pageSize in 1 until Int.MAX_VALUE) items.drop(from).take(pageSize) else items, params)
    }

    /** Spotify first when signed in, then YouTube Music, then the files on the phone. */
    private suspend fun search(query: String): List<Music> {
        val model = model()
        val found = listOf(MeloModel.TRACKS_SPOTIFY, MeloModel.TRACKS_YOUTUBE, MeloModel.TRACKS_FILES).firstNotNullOfOrNull { source ->
            runCatching { model.searchTracks(query, source) }.getOrNull()?.takeIf { it.isNotEmpty() }
        }.orEmpty().take(MAX_SEARCH)
        trackLists[SEARCH + query] = found
        return found
    }

    /**
     * Android Auto (and the system's media controls) resume the last app played when the car connects.
     * Melo's own player puts back its last queue when it starts; the session is then handed the
     * placeholder that leaves that queue in place.
     */
    override fun onPlaybackResumption(mediaSession: MediaSession, controller: MediaSession.ControllerInfo, isForPlayback: Boolean):
        ListenableFuture<MediaSession.MediaItemsWithStartPosition> = future {
        val model = model()
        val loaded = withTimeoutOrNull(5_000) { model.player.state.first { it.queue.isNotEmpty() } }
        if (loaded == null) throw UnsupportedOperationException("Nothing to resume")
        MediaSession.MediaItemsWithStartPosition(listOf(PLAYED_BY_MELO), 0, C.TIME_UNSET)
    }

    override fun onSetMediaItems(
        mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>,
        startIndex: Int, startPositionMs: Long,
    ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
        // Melo's own controller sets ready media items: those pass through as they are.
        if (controller.packageName == context.packageName && mediaItems.all { it.localConfiguration != null })
            return super.onSetMediaItems(mediaSession, controller, mediaItems, startIndex, startPositionMs)
        val first = mediaItems.getOrNull(startIndex.coerceAtLeast(0)) ?: mediaItems.firstOrNull()
        return future {
            val target = first?.let { resolve(it) }
            if (target == null) {
                MediaSession.MediaItemsWithStartPosition(mediaItems, startIndex, startPositionMs)
            } else {
                val (queue, index) = target
                model().play(queue, index)
                MediaSession.MediaItemsWithStartPosition(listOf(PLAYED_BY_MELO), 0, C.TIME_UNSET)
            }
        }
    }

    /** The list and position a tapped or spoken item stands for. */
    private suspend fun resolve(item: MediaItem): Pair<List<Music>, Int>? {
        val query = item.requestMetadata.searchQuery
        if (item.mediaId.isEmpty() && query != null) {
            val found = if (query.isBlank()) model().recent.value.filter { it.kind == MusicKind.Track } else search(query)
            return found.takeIf { it.isNotEmpty() }?.let { it to 0 }
        }
        val parts = item.mediaId.split(SEPARATOR)
        if (parts.size == 3 && parts[0] == TRACK_PREFIX) {
            val node = parts[1]
            val list = trackLists[node] ?: runCatching { children(node) }.getOrNull()?.let { trackLists[node] }
            val index = parts[2].toIntOrNull()
            if (list != null && index != null && index in list.indices) return list to index
        }
        // A whole list, played from its row: liked songs, the phone's files, a playlist or album.
        val collection = when (item.mediaId) {
            NODE_LIKED -> likedSongs()
            NODE_DEVICE -> return model().localTracks.value.takeIf { it.isNotEmpty() }?.let { it to 0 }
            else -> collections[item.mediaId]
        } ?: return null
        val tracks = model().tracksOf(collection).filter { it.kind == MusicKind.Track }
        return tracks.takeIf { it.isNotEmpty() }?.let { it to 0 }
    }

    override fun onAddMediaItems(mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>):
        ListenableFuture<MutableList<MediaItem>> {
        if (controller.packageName == context.packageName) return super.onAddMediaItems(mediaSession, controller, mediaItems)
        // Android Auto adds to the queue only through Melo's own player; nothing raw reaches the player.
        return future {
            mediaItems.forEach { item -> resolve(item)?.let { (list, index) -> model().ui.addSongToQueue(list[index].toSong()) } }
            mutableListOf()
        }
    }

    private fun folder(id: String, title: String, icon: Int? = null, playableList: Boolean = false) = MediaItem.Builder().setMediaId(id)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setIsBrowsable(true).setIsPlayable(playableList)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
            .apply { if (icon != null) setArtworkUri(AutoArtwork.resource(context, icon)) }
            .setExtras(Bundle().apply { putInt(CONTENT_STYLE_BROWSABLE, STYLE_LIST); putInt(CONTENT_STYLE_PLAYABLE, STYLE_LIST) })
            .build()).build()

    private fun collectionItem(id: String, item: Music) = MediaItem.Builder().setMediaId(id)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(item.title).setSubtitle(item.subtitle.ifBlank { null })
            .setArtist(item.subtitle.ifBlank { null })
            .setIsBrowsable(true).setIsPlayable(true)
            .setMediaType(when (item.kind) {
                MusicKind.Album -> MediaMetadata.MEDIA_TYPE_ALBUM
                MusicKind.Artist -> MediaMetadata.MEDIA_TYPE_ARTIST
                else -> MediaMetadata.MEDIA_TYPE_PLAYLIST
            })
            .setArtworkUri(AutoArtwork.uri(context, item.imageUrl))
            .setExtras(Bundle().apply { putInt(CONTENT_STYLE_PLAYABLE, STYLE_LIST) })
            .build()).build()

    private fun trackItem(node: String, index: Int, track: Music) = MediaItem.Builder()
        .setMediaId(listOf(TRACK_PREFIX, node, index.toString()).joinToString(SEPARATOR))
        .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.subtitle).setSubtitle(track.subtitle)
            .setAlbumTitle(track.album.ifBlank { null })
            .setDurationMs(track.durationMs.toLong().takeIf { it > 0 })
            .setIsBrowsable(false).setIsPlayable(true).setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .setArtworkUri(AutoArtwork.uri(context, track.imageUrl))
            .build()).build()

    private fun <T> future(block: suspend () -> T): ListenableFuture<T> {
        val result = SettableFuture.create<T>()
        scope.launch {
            try { result.set(block()) } catch (failure: Throwable) { result.setException(failure) }
        }
        return result
    }

    /**
     * Wraps the session's player. The placeholder item stands for a queue Melo's own player has
     * already been asked to load: setting it would replace that queue, so it is dropped here.
     */
    class Gate(player: Player) : ForwardingPlayer(player) {
        private fun placeholder(items: List<MediaItem>) = items.size == 1 && items[0].mediaId == PLAYED_BY_MELO.mediaId
        override fun setMediaItems(mediaItems: MutableList<MediaItem>) { if (!placeholder(mediaItems)) super.setMediaItems(mediaItems) }
        override fun setMediaItems(mediaItems: MutableList<MediaItem>, resetPosition: Boolean) {
            if (!placeholder(mediaItems)) super.setMediaItems(mediaItems, resetPosition)
        }
        override fun setMediaItems(mediaItems: MutableList<MediaItem>, startIndex: Int, startPositionMs: Long) {
            if (!placeholder(mediaItems)) super.setMediaItems(mediaItems, startIndex, startPositionMs)
        }
        override fun setMediaItem(mediaItem: MediaItem) { if (!placeholder(listOf(mediaItem))) super.setMediaItem(mediaItem) }
        override fun setMediaItem(mediaItem: MediaItem, resetPosition: Boolean) {
            if (!placeholder(listOf(mediaItem))) super.setMediaItem(mediaItem, resetPosition)
        }
        override fun setMediaItem(mediaItem: MediaItem, startPositionMs: Long) {
            if (!placeholder(listOf(mediaItem))) super.setMediaItem(mediaItem, startPositionMs)
        }
    }

    companion object {
        val PLAYED_BY_MELO: MediaItem = MediaItem.Builder().setMediaId("melo:played-by-melo").setUri(Uri.EMPTY).build()
        private val CAR_CLIENTS = setOf(
            "com.google.android.projection.gearhead",
            "com.google.android.carassistant",
            "com.google.android.googlequicksearchbox",
            "com.google.android.apps.automotive.media",
        )
        private const val ROOT = "melo:root"
        private const val NODE_RECENT = "melo:recent"
        private const val NODE_LIKED = "melo:liked"
        private const val NODE_PLAYLISTS = "melo:playlists"
        private const val NODE_ALBUMS = "melo:albums"
        private const val NODE_DEVICE = "melo:device"
        private const val NODE_RESUME = "melo:resume"
        private const val COLLECTION = "melo:c:"
        private const val SEARCH = "melo:s:"
        private const val TRACK_PREFIX = "melo:t"
        private const val SEPARATOR = "\u001F"
        private const val MAX_TRACKS = 500
        private const val MAX_SEARCH = 30
        private const val SEARCH_SUPPORTED = "android.media.browse.SEARCH_SUPPORTED"
        private const val CONTENT_STYLE_BROWSABLE = "android.media.browse.CONTENT_STYLE_BROWSABLE_HINT"
        private const val CONTENT_STYLE_PLAYABLE = "android.media.browse.CONTENT_STYLE_PLAYABLE_HINT"
        private const val STYLE_LIST = 1
        private const val STYLE_GRID = 2
    }
}
