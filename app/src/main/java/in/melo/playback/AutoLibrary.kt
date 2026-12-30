/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.CommandButton
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import `in`.melo.R
import `in`.melo.data.CatalogStore
import `in`.melo.data.HiddenArtists
import `in`.melo.data.ListeningHistoryStore
import `in`.melo.data.LocalPlaylistStore
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.PendingFavorites
import `in`.melo.data.decodePins
import `in`.melo.data.encodePins
import `in`.melo.data.isLocalPlaylist
import `in`.melo.data.isLocalTrack
import `in`.melo.data.librivox.AudiobookProgress
import `in`.melo.data.librivox.AudiobookSummary
import `in`.melo.data.librivox.LibriVox
import `in`.melo.data.preferences.CarButton
import `in`.melo.data.preferences.CarTab
import `in`.melo.data.preferences.SettingsStore
import `in`.melo.data.preferences.carButtonList
import `in`.melo.data.preferences.carLibraryList
import `in`.melo.data.preferences.carTabList
import `in`.melo.data.youtube.YTM_ALBUM_PREFIX
import `in`.melo.data.youtube.YTM_ARTIST_PREFIX
import `in`.melo.data.youtube.YTM_PLAYLIST_PREFIX
import `in`.melo.data.youtube.YTM_PODCAST_PREFIX
import `in`.melo.data.youtube.YouTubeMusic
import `in`.melo.data.youtube.YouTubePodcastShelf
import `in`.melo.data.youtube.YouTubePodcasts
import `in`.melo.data.youtube.isYouTubeTrack
import `in`.melo.data.youtube.youTubeVideoId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * What the app lends Android Auto while it runs: complete playlists, its likes, its shuffle and
 * its radio, done the way the app does them. Without it the car works from what is kept on the device.
 */
object AutoBridge {
    @Volatile var tracksOf: (suspend (Music) -> List<Music>)? = null
    @Volatile var isFavorite: ((String) -> Boolean)? = null
    @Volatile var toggleFavorite: ((Music) -> Unit)? = null
    @Volatile var shuffle: (() -> Unit)? = null
    @Volatile var startRadio: (() -> Unit)? = null
    /** The signed-in Spotify account's lyrics, which the car's lyrics ask first as the lyrics screen does. */
    @Volatile var lyricsSource: (() -> `in`.melo.data.SpotifyLyricsSource?)? = null
    private val mutableRevision = MutableStateFlow(0)
    /** Moves when a like or shuffle changes in the app, so the car's buttons show it. */
    val revision: StateFlow<Int> = mutableRevision.asStateFlow()
    fun changed() = mutableRevision.update { it + 1 }
}

/**
 * Melo in the car: the tabs and buttons chosen in the Car settings (Home, Liked Songs, Playlists and
 * Library, with Like, Shuffle, Repeat and Start Radio, until they are changed), search with songs,
 * albums, artists and playlists, and everything that has no tab of its own under Library.
 * Every list can come from what is kept on the device, so the car has something to show before
 * the phone's app was ever opened.
 */
internal class AutoLibrary(private val context: Context, private val scope: CoroutineScope) : MediaLibrarySession.Callback {
    private val history by lazy { ListeningHistoryStore(context).also { it.load() } }
    private val catalog by lazy { CatalogStore(context) }
    private val preferences by lazy { context.getSharedPreferences("music_library", 0) }
    private val settings = SettingsStore.get(context)
    private val holdToSeek = HoldToSeek()
    /** The lists last shown, so a tap plays the list it was made in. */
    private val shown = ConcurrentHashMap<String, List<Music>>()
    private val searches = ConcurrentHashMap<String, Found>()
    /** Albums, artists and playlists shown anywhere, so opening one knows what it is. */
    private val known = ConcurrentHashMap<String, Music>()
    private var session: MediaLibrarySession? = null
    private var shownButtons: String? = null

    private class Found(val tracks: List<Music>, val collections: List<Music>)

    /** Starts keeping the car's buttons in step with the player and the app. */
    fun attach(session: MediaLibrarySession) {
        this.session = session
        // Previous and Next keep their places; Melo's buttons go beside them.
        session.setSessionExtras(Bundle().apply {
            putBoolean(MediaConstants.EXTRAS_KEY_SLOT_RESERVATION_SEEK_TO_PREV, true)
            putBoolean(MediaConstants.EXTRAS_KEY_SLOT_RESERVATION_SEEK_TO_NEXT, true)
        })
        session.player.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                if (events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_REPEAT_MODE_CHANGED, Player.EVENT_TIMELINE_CHANGED))
                    refreshButtons()
                if (cars.isNotEmpty() && events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_TIMELINE_CHANGED))
                    session.notifyChildrenChanged(QUEUE, (player.mediaItemCount - player.currentMediaItemIndex).coerceAtLeast(0), null)
                if (events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_POSITION_DISCONTINUITY))
                    keepBookPlace(player)
            }
        })
        scope.launch { AutoBridge.revision.collect { refreshButtons() } }
        HiddenArtists.load(context)
        scope.launch { HiddenArtists.list.drop(1).collect { session.notifyChildrenChanged(HOME, homeShelves().size, null) } }
        scope.launch {
            settings.settings.map { it.carTabList() to it.carLibraryList() }.distinctUntilChanged().collect { (tabs, library) ->
                session.notifyChildrenChanged(ROOT, tabs.size, null)
                session.notifyChildrenChanged(LIBRARY, library.size, null)
            }
        }
        scope.launch { settings.settings.map { it.carButtonList() to it.carLyrics }.distinctUntilChanged().collect { refreshButtons() } }
    }

    private var bookPlace: Job? = null

    /** Moves the bookmark of the audiobook that plays, which the app does only while it is open. */
    private fun keepBookPlace(player: Player) {
        fun save() = player.currentMediaItem?.let { AudiobookProgress.record(context, it.mediaId, player.currentPosition) }
        val chapter = player.currentMediaItem?.mediaId?.let(LibriVox::chapterOf) != null
        if (chapter) save()
        bookPlace?.cancel()
        bookPlace = if (!chapter || !player.isPlaying) null else scope.launch {
            while (true) { delay(BOOK_PLACE_MS); save() }
        }
    }

    private fun refreshButtons() {
        val session = session ?: return
        val buttons = buttons(session.player)
        val key = buttons.joinToString { "${it.sessionCommand?.customAction}:${it.icon}" }
        if (key == shownButtons) return
        shownButtons = key
        session.setMediaButtonPreferences(buttons)
    }

    /** Melo itself, the system's own controllers, and Android Auto on the phone or in the car. */
    override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
        if (!(controller.packageName == context.packageName || controller.isTrusted || session.isMediaNotificationController(controller) ||
                session.isAutoCompanionController(controller) || session.isAutomotiveController(controller)))
            return MediaSession.ConnectionResult.reject()
        val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon().apply {
            CAR_COMMANDS.forEach { add(SessionCommand(it, Bundle.EMPTY)) }
        }.build()
        return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
            .setAvailableSessionCommands(commands)
            .setMediaButtonPreferences(buttons(session.player))
            .build()
    }

    /** Told whether a car shows Melo, as Android Auto and Android Automotive connect and leave. Main thread. */
    var onCarPresence: ((Boolean) -> Unit)? = null
    private val cars = mutableSetOf<MediaSession.ControllerInfo>()

    override fun onPostConnect(session: MediaSession, controller: MediaSession.ControllerInfo) {
        if ((session.isAutoCompanionController(controller) || session.isAutomotiveController(controller)) && cars.add(controller))
            onCarPresence?.invoke(true)
    }

    override fun onDisconnected(session: MediaSession, controller: MediaSession.ControllerInfo) {
        if (cars.remove(controller)) onCarPresence?.invoke(cars.isNotEmpty())
    }

    /**
     * Next or Previous on Android Auto's screen. Keys on the wheel come through [onMediaButtonEvent];
     * they reach this one, like Melo's own buttons and the phone's, under Melo's or the system's name.
     */
    override fun onPlayerCommandRequest(session: MediaSession, controller: MediaSession.ControllerInfo, playerCommand: Int): Int {
        val direction = when (playerCommand) {
            Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> HoldToSeek.Direction.Ahead
            Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> HoldToSeek.Direction.Back
            else -> null
        }
        if (direction != null && controller.packageName != context.packageName && controller.packageName != SYSTEM_UI &&
            seekForHold(session.player, direction, repeated = false)) return SessionResult.RESULT_INFO_SKIPPED
        return super.onPlayerCommandRequest(session, controller, playerCommand)
    }

    /** The Next and Previous keys on the wheel. Outside a car these are a headset's, which always skip. */
    override fun onMediaButtonEvent(session: MediaSession, controllerInfo: MediaSession.ControllerInfo, intent: Intent): Boolean {
        val key = androidx.core.content.IntentCompat.getParcelableExtra(intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
        val direction = when (key?.keyCode) {
            KeyEvent.KEYCODE_MEDIA_NEXT -> HoldToSeek.Direction.Ahead
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> HoldToSeek.Direction.Back
            else -> null
        }
        if (key != null && direction != null && key.action == KeyEvent.ACTION_DOWN && cars.isNotEmpty() &&
            seekForHold(session.player, direction, repeated = key.repeatCount > 0)) return true
        return super.onMediaButtonEvent(session, controllerInfo, intent)
    }

    /** Seeks when this press belongs to a hold and holding is switched on; false leaves the press to skip. */
    private fun seekForHold(player: Player, direction: HoldToSeek.Direction, repeated: Boolean): Boolean {
        if (!settings.settings.value.carHoldToSeek) return false
        val place = holdToSeek.onPress(direction, android.os.SystemClock.elapsedRealtime(), HoldToSeek.Place(
            player.currentMediaItemIndex, player.currentMediaItem?.mediaId, player.currentPosition, player.duration.coerceAtLeast(0L),
        ), repeated) ?: return false
        // The queue's window moves as it plays, so the song is found by its id when its index went to another.
        val index = place.index.takeIf { it < player.mediaItemCount && player.getMediaItemAt(it).mediaId == place.mediaId }
            ?: (0 until player.mediaItemCount).firstOrNull { player.getMediaItemAt(it).mediaId == place.mediaId }
        if (index == null || index == player.currentMediaItemIndex) player.seekTo(place.positionMs) else player.seekTo(index, place.positionMs)
        return true
    }

    override fun onCustomCommand(
        session: MediaSession, controller: MediaSession.ControllerInfo, customCommand: SessionCommand, args: Bundle,
    ): ListenableFuture<SessionResult> {
        val player = session.player
        when (customCommand.customAction) {
            COMMAND_LIKE -> toggleLike(player)
            COMMAND_SHUFFLE -> AutoBridge.shuffle?.invoke() ?: CarQueue.toggleShuffle(context, player)
            COMMAND_RADIO -> startRadio(player)
            COMMAND_REPEAT -> player.repeatMode = when (player.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            COMMAND_BACK -> player.seekTo((player.currentPosition - SKIP_BACK_MS).coerceAtLeast(0L))
            COMMAND_AHEAD -> player.seekTo(player.currentPosition.plus(SKIP_AHEAD_MS)
                .let { to -> if (player.duration > 0) to.coerceAtMost(player.duration) else to })
            COMMAND_LYRICS -> settings.update { it.copy(carLyrics = !it.carLyrics) }
            else -> return super.onCustomCommand(session, controller, customCommand, args)
        }
        refreshButtons()
        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
    }

    /** The buttons chosen in the Car settings, each showing its state. */
    private fun buttons(player: Player): List<CommandButton> {
        val track = player.currentMediaItem?.let(::musicOf)
        return settings.settings.value.carButtonList().mapNotNull { button(it, player, track) }
    }

    private fun button(which: CarButton, player: Player, track: Music?): CommandButton? = when (which) {
        CarButton.Like -> if (track == null || !canLike(track)) null else {
            val liked = isLiked(track)
            button(COMMAND_LIKE, if (liked) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED,
                if (liked) R.drawable.ic_car_liked else R.drawable.ic_car_like,
                if (liked) R.string.player_remove_from_liked else R.string.car_like)
        }
        CarButton.Shuffle -> {
            val shuffled = CarQueue.shuffleOn(context)
            button(COMMAND_SHUFFLE, if (shuffled) CommandButton.ICON_SHUFFLE_ON else CommandButton.ICON_SHUFFLE_OFF,
                if (shuffled) R.drawable.ic_car_shuffle else R.drawable.ic_car_shuffle_off,
                if (shuffled) R.string.car_shuffle_on else R.string.car_shuffle_off)
        }
        CarButton.Repeat -> when (player.repeatMode) {
            Player.REPEAT_MODE_ONE -> button(COMMAND_REPEAT, CommandButton.ICON_REPEAT_ONE, R.drawable.ic_car_repeat_one, R.string.car_repeat_one)
            Player.REPEAT_MODE_ALL -> button(COMMAND_REPEAT, CommandButton.ICON_REPEAT_ALL, R.drawable.ic_car_repeat, R.string.car_repeat_all)
            else -> button(COMMAND_REPEAT, CommandButton.ICON_REPEAT_OFF, R.drawable.ic_car_repeat_off, R.string.car_repeat_off)
        }
        CarButton.Radio -> if (track == null || track.isLocalTrack) null
            else button(COMMAND_RADIO, CommandButton.ICON_RADIO, R.drawable.ic_car_radio, R.string.car_start_radio)
        CarButton.SkipBack -> button(COMMAND_BACK, CommandButton.ICON_SKIP_BACK_10, null, R.string.car_skip_back)
        CarButton.SkipAhead -> button(COMMAND_AHEAD, CommandButton.ICON_SKIP_FORWARD_30, null, R.string.car_skip_ahead)
        CarButton.Lyrics -> if (settings.settings.value.carLyrics) button(COMMAND_LYRICS, CommandButton.ICON_SUBTITLES, null, R.string.car_lyrics_on)
            else button(COMMAND_LYRICS, CommandButton.ICON_SUBTITLES_OFF, null, R.string.car_lyrics_off)
    }

    /** One button; without [drawable] the car draws the standard icon. All go beside the controls, never in place of Previous or Next. */
    private fun button(action: String, icon: Int, drawable: Int?, name: Int) = CommandButton.Builder(icon)
        .setSessionCommand(SessionCommand(action, Bundle.EMPTY))
        .apply { if (drawable != null) setCustomIconResId(drawable) }
        .setSlots(CommandButton.SLOT_OVERFLOW)
        .setDisplayName(context.getString(name))
        .build()

    /** YouTube Music, device files and Spotify tracks; heart stays visible with the phone UI closed. */
    private fun canLike(track: Music) = track.isYouTubeTrack || track.isLocalTrack ||
        track.id.startsWith("spotify:track:")

    private fun isLiked(track: Music): Boolean {
        AutoBridge.isFavorite?.invoke(track.id)?.let { return it }
        if (track.id.startsWith("spotify:track:")) {
            val baseline = library()?.savedTrackUris?.contains(track.id) == true
            return PendingFavorites.effectiveSaved(preferences, track.id, baseline)
        }
        return deviceLikes().any { it.id == track.id }
    }

    /** Whether [item] is liked, for the lock screen player; null for a song that cannot be. */
    fun liked(item: MediaItem): Boolean? = musicOf(item).takeIf(::canLike)?.let(::isLiked)

    fun shuffled(): Boolean = CarQueue.shuffleOn(context)

    /** The lock screen player's Like: the car's, so it works with the app closed and acts on the song playing now. */
    fun toggleLiked(player: Player) {
        toggleLike(player)
        AutoBridge.changed()
    }

    fun toggleShuffled(player: Player) {
        AutoBridge.shuffle?.invoke() ?: CarQueue.toggleShuffle(context, player)
        refreshButtons()
        AutoBridge.changed()
    }

    private fun deviceLikes() = decodePins(preferences.getString(KEY_LIKES, null))

    private fun toggleLike(player: Player) {
        val track = player.currentMediaItem?.let(::musicOf) ?: return
        if (!canLike(track)) return
        AutoBridge.toggleFavorite?.let { toggle -> toggle(track); return }
        if (track.id.startsWith("spotify:track:")) {
            // Same pending queue MeloModel flushes to Spotify when the app opens.
            PendingFavorites.toggle(preferences, track, currentlySaved = isLiked(track))
            refreshButtons()
            return
        }
        // YouTube Music / local: kept on the device, and YouTube Music hears of it when signed in.
        val likes = deviceLikes()
        val liked = likes.none { it.id == track.id }
        val next = if (liked) listOf(if (track.isLocalTrack) track else track.copy(mediaUri = null)) + likes else likes.filterNot { it.id == track.id }
        preferences.edit().putString(KEY_LIKES, encodePins(next)).apply()
        refreshButtons()
        val videoId = track.youTubeVideoId ?: return
        if (!`in`.melo.data.youtube.YouTubeAccount.signedIn) return
        scope.launch(Dispatchers.IO) { runCatching { `in`.melo.data.youtube.YouTubeLibrary.like(videoId, liked) } }
    }

    /** The songs after the current one become its radio; the current song plays on. */
    private fun startRadio(player: Player) {
        AutoBridge.startRadio?.let { start -> start(); return }
        val seed = player.currentMediaItem?.let(::musicOf) ?: return
        if (seed.isLocalTrack) return
        scope.launch {
            val radio = withContext(Dispatchers.IO) { runCatching { radioOf(seed) }.getOrNull() }
            if (!radio.isNullOrEmpty()) CarQueue.replaceUpNext(context, player, seed.id, radio)
        }
    }

    private fun radioOf(seed: Music): List<Music> {
        val videoId = seed.youTubeVideoId ?: `in`.melo.data.youtube.TrackMatcher.resolve(`in`.melo.data.youtube.MatchQuery(
            key = seed.id, title = seed.title, artists = seed.subtitle, durationMs = seed.durationMs, album = seed.album,
        )) ?: return emptyList()
        return `in`.melo.data.youtube.YouTubeMusic.watchQueue("RDAMVM$videoId", videoId, limit = 50)
            .filterNot { it.youTubeVideoId == videoId || `in`.melo.data.AutoplayQueue.isSameRecording(it, seed) }
            .let { HiddenArtists.station(it, seed) }
    }

    /** The car's play button with nothing loaded: what was playing when Melo last stopped. */
    override fun onPlaybackResumption(
        mediaSession: MediaSession, controller: MediaSession.ControllerInfo, isForPlayback: Boolean,
    ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = future {
        val snapshot = LastQueue.load(context)
        if (snapshot == null) {
            val (queue, start) = autoQueue(context, recents(), 0)
            MediaSession.MediaItemsWithStartPosition(queue, start, 0L)
        } else {
            val (queue, start) = autoQueue(context, snapshot.entries.map { it.track }, snapshot.index, reorder = false)
            MediaSession.MediaItemsWithStartPosition(queue, start, snapshot.positionMs)
        }
    }

    override fun onGetLibraryRoot(
        session: MediaLibrarySession, browser: MediaSession.ControllerInfo, params: LibraryParams?,
    ): ListenableFuture<LibraryResult<MediaItem>> {
        val recent = params?.isRecent == true
        val extras = styleExtras(grid = false).apply { putBoolean(SEARCH_SUPPORTED, true) }
        val root = folder(if (recent) RECENTS else ROOT, context.getString(R.string.app_name), MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
        return Futures.immediateFuture(LibraryResult.ofItem(root, LibraryParams.Builder().setExtras(extras).build()))
    }

    override fun onGetChildren(
        session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String,
        page: Int, pageSize: Int, params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = future {
        val items = children(parentId)
        val grid = parentId == HOME || parentId == PLAYLISTS || parentId == ALBUMS || parentId == ARTISTS || parentId == PODCASTS || parentId == AUDIOBOOKS
        LibraryResult.ofItemList(ImmutableList.copyOf(page(items, page, pageSize)), LibraryParams.Builder().setExtras(styleExtras(grid)).build())
    }

    override fun onGetItem(
        session: MediaLibrarySession, browser: MediaSession.ControllerInfo, mediaId: String,
    ): ListenableFuture<LibraryResult<MediaItem>> = future {
        val item = when {
            mediaId == ROOT -> folder(ROOT, context.getString(R.string.app_name), MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
            mediaId.startsWith(COLLECTION_PREFIX) -> mediaId.removePrefix(COLLECTION_PREFIX).let { id -> collectionItem(known[id] ?: guess(id)) }
            else -> CarTab.entries.map(::folderOf).firstOrNull { it.mediaId == mediaId } ?: decodeTrackId(mediaId)?.let { (parent, id) ->
                (shown[parent] ?: tracksOf(parent)).firstOrNull { it.id == id }?.let { trackItem(parent, it) }
            }
        }
        if (item != null) LibraryResult.ofItem(item, null) else LibraryResult.ofError(androidx.media3.session.SessionError.ERROR_BAD_VALUE)
    }

    override fun onSearch(
        session: MediaLibrarySession, browser: MediaSession.ControllerInfo, query: String, params: LibraryParams?,
    ): ListenableFuture<LibraryResult<Void>> = future {
        val found = search(query)
        searches[query] = found
        session.notifySearchResultChanged(browser, query, found.tracks.size + found.collections.size, params)
        LibraryResult.ofVoid()
    }

    override fun onGetSearchResult(
        session: MediaLibrarySession, browser: MediaSession.ControllerInfo, query: String,
        page: Int, pageSize: Int, params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = future {
        val found = searches[query] ?: search(query).also { searches[query] = it }
        val parent = SEARCH_PREFIX + query
        shown[parent] = found.tracks
        val songs = context.getString(R.string.library_tab_songs)
        val items = found.tracks.map { trackItem(parent, it, group = songs) } +
            found.collections.map { collectionItem(it, group = context.getString(groupOf(it.kind)), single = true) }
        LibraryResult.ofItemList(ImmutableList.copyOf(page(items, page, pageSize)), LibraryParams.Builder().setExtras(styleExtras(grid = true)).build())
    }

    /**
     * A tapped track plays the list it was shown in, from that track, and one of the queue plays the
     * queue on from there. A voice request ("play … on Melo") arrives as a search query and plays what
     * it named: a song, an artist, an album or a playlist.
     */
    override fun onSetMediaItems(
        mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>,
        startIndex: Int, startPositionMs: Long,
    ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
        // Melo's own queue already carries its addresses: it plays exactly as sent, at once, so the
        // prepare and play that follow it find it in place.
        if (mediaItems.isNotEmpty() && mediaItems.all { it.localConfiguration != null }) {
            return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(mediaItems, startIndex, startPositionMs))
        }
        return carItems(mediaItems, startIndex, startPositionMs)
    }

    private fun carItems(
        mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long,
    ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = future {
        val first = mediaItems.firstOrNull()
        val query = first?.requestMetadata?.searchQuery
        val single = first?.takeIf { mediaItems.size == 1 && query == null }?.mediaId
        val chosen = single?.let(::decodeTrackId)
        if (chosen?.first == QUEUE) queueFrom(chosen.second)?.let { return@future it }
        if (single?.startsWith(RESUME_PREFIX) == true) return@future bookFrom(single.removePrefix(RESUME_PREFIX), null)
        if (chosen?.first?.startsWith(COLLECTION_PREFIX + BOOK_PREFIX) == true)
            return@future bookFrom(chosen.first.removePrefix(COLLECTION_PREFIX + BOOK_PREFIX), chosen.second)
        // Episodes are heard in the order they are listed.
        val spoken = chosen != null && isPodcast(chosen.first)
        if (spoken) CarQueue.ensureShuffleOff(context)
        val (tracks, index) = when {
            query != null -> (if (query.isBlank()) recents() else asked(VoiceRequest.of(query) { key -> first.requestMetadata.extras?.getString(key) })) to 0
            first != null && mediaItems.size == 1 && first.mediaId.startsWith(SHUFFLE_PLAY_PREFIX) -> {
                val parent = first.mediaId.removePrefix(SHUFFLE_PLAY_PREFIX)
                val list = shown[parent] ?: tracksOf(parent)
                CarQueue.ensureShuffleOn(context)
                val at = list.indices.randomOrNull() ?: 0
                list to at
            }
            first != null && mediaItems.size == 1 -> decodeTrackId(first.mediaId)?.let { (parent, id) ->
                val list = shown[parent] ?: tracksOf(parent)
                list to list.indexOfFirst { it.id == id }.coerceAtLeast(0)
            } ?: (tracksOf(first.mediaId) to 0)
            else -> mediaItems.mapNotNull { item -> decodeTrackId(item.mediaId)?.let { (parent, id) -> shown[parent]?.firstOrNull { it.id == id } } } to
                startIndex.coerceAtLeast(0)
        }
        val (queue, start) = autoQueue(context, tracks, index)
        MediaSession.MediaItemsWithStartPosition(queue, start, if (query != null) 0L else startPositionMs.coerceAtLeast(0L))
    }

    /** The queue as it is, from the row tapped in it; null when that song has left it. */
    private suspend fun queueFrom(row: String): MediaSession.MediaItemsWithStartPosition? = withContext(Dispatchers.Main) {
        val player = session?.player ?: return@withContext null
        val items = (0 until player.mediaItemCount).map(player::getMediaItemAt)
        val index = queueIndex(items.map { it.mediaId }, row) ?: return@withContext null
        MediaSession.MediaItemsWithStartPosition(items, index, 0L)
    }

    /** The book [id] in reading order from the chapter [trackId], or from the place kept in it. */
    private suspend fun bookFrom(id: String, trackId: String?): MediaSession.MediaItemsWithStartPosition {
        val book = LibriVox.book(id) ?: throw java.io.IOException("No such book")
        val mark = AudiobookProgress.of(context, id)
        val tracks = book.tracks()
        val index = (if (trackId != null) tracks.indexOfFirst { it.id == trackId } else book.chapters.indexOfFirst { it.fileName == mark?.fileName }).coerceAtLeast(0)
        val chapter = book.chapters[index]
        // The chapter with the bookmark goes on from it, as on the book's page.
        val position = if (mark?.fileName == chapter.fileName) mark.positionMs else 0L
        CarQueue.ensureShuffleOff(context)
        AudiobookProgress.start(context, book.summary, chapter.fileName, position)
        val (queue, start) = autoQueue(context, tracks, index, reorder = false)
        return MediaSession.MediaItemsWithStartPosition(queue, start, position)
    }

    /** The songs a voice request means; what a plain search finds when nothing carries the name it gave. */
    private suspend fun asked(request: VoiceRequest): List<Music> {
        val library = library()
        suspend fun open(item: Music?): List<Music>? = item?.let { known[it.id] = it; collectionTracks(it.id) }
            ?.filter { it.kind == MusicKind.Track }?.takeIf { it.isNotEmpty() }
        when (request.focus) {
            VoiceRequest.Focus.Playlist -> {
                // The listener's own come before anyone else's of that name.
                if (VoiceRequest.score(request.name, context.getString(R.string.liked_title)) == 3) liked().takeIf { it.isNotEmpty() }?.let { return it }
                open(VoiceRequest.best(playlists(), request.name))?.let { return it }
            }
            VoiceRequest.Focus.Album -> open(VoiceRequest.best(library?.albums.orEmpty(), request.name, request.artist)
                ?.takeIf { VoiceRequest.score(request.name, it.title) == 3 })?.let { return it }
            else -> Unit
        }
        val found = search(request.searchText)
        val kind = when (request.focus) {
            VoiceRequest.Focus.Playlist -> MusicKind.Playlist
            VoiceRequest.Focus.Album -> MusicKind.Album
            VoiceRequest.Focus.Artist -> MusicKind.Artist
            VoiceRequest.Focus.Song -> {
                val song = VoiceRequest.best(found.tracks, request.name, request.artist)
                return if (song == null) found.tracks else listOf(song) + found.tracks.filterNot { it.id == song.id }
            }
            VoiceRequest.Focus.Anything -> return found.tracks
        }
        return open(VoiceRequest.best(found.collections.filter { it.kind == kind }, request.name, request.artist.takeIf { kind == MusicKind.Album }.orEmpty()))
            ?: found.tracks
    }

    override fun onAddMediaItems(
        mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>,
    ): ListenableFuture<MutableList<MediaItem>> = future {
        mediaItems.flatMap { item ->
            // Items that already carry an address are the app's own and pass through as they are.
            if (item.localConfiguration != null) return@flatMap listOf(item)
            val query = item.requestMetadata.searchQuery
            val tracks = when {
                query != null -> asked(VoiceRequest.of(query) { key -> item.requestMetadata.extras?.getString(key) }).take(1)
                item.mediaId.startsWith(SHUFFLE_PLAY_PREFIX) -> {
                    val parent = item.mediaId.removePrefix(SHUFFLE_PLAY_PREFIX)
                    CarQueue.ensureShuffleOn(context)
                    val list = shown[parent] ?: tracksOf(parent)
                    if (list.isEmpty()) emptyList() else listOf(list.random())
                }
                else -> decodeTrackId(item.mediaId)?.let { (parent, id) -> (shown[parent] ?: tracksOf(parent)).filter { it.id == id } }
                    ?: tracksOf(item.mediaId)
            }
            tracks.map { playableItem(context, it) }
        }.toMutableList()
    }

    private suspend fun children(parentId: String): List<MediaItem> = when (parentId) {
        ROOT -> tabs()
        HOME -> home()
        LIBRARY -> settings.settings.value.carLibraryList().map(::folderOf)
        QUEUE -> queue()
        PODCASTS -> podcasts()
        AUDIOBOOKS -> audiobooks()
        PLAYLISTS -> playlists().map { collectionItem(it) }.ifEmpty { listOf(note(R.string.auto_empty_playlists)) }
        ALBUMS -> library()?.albums.orEmpty().map { collectionItem(it) }.ifEmpty { listOf(note(R.string.auto_empty_albums)) }
        ARTISTS -> library()?.artists.orEmpty().map { collectionItem(it) }.ifEmpty { listOf(note(R.string.auto_empty_artists)) }
        else -> {
            val downloaded = downloadedIds()
            val tracks = tracksOf(parentId).also { shown[parentId] = it }
            if (tracks.isEmpty()) {
                listOf(note(if (parentId == DOWNLOADS) R.string.auto_empty_downloads else R.string.auto_empty_list))
            } else {
                val songs = tracks.map { trackItem(parentId, it, downloaded = it.id in downloaded) }
                // Spotify-style row at the top of an opened playlist / album / artist / liked list.
                if (parentId.startsWith(COLLECTION_PREFIX + BOOK_PREFIX)) {
                    listOfNotNull(resumeItem(parentId.removePrefix(COLLECTION_PREFIX + BOOK_PREFIX), tracks)) + songs
                } else if (!isPodcast(parentId) && (parentId.startsWith(COLLECTION_PREFIX) || parentId == LIKED)) {
                    listOf(shufflePlayItem(parentId)) + songs
                } else {
                    songs
                }
            }
        }
    }

    /** The tabs along the top of the car's screen. */
    private fun tabs(): List<MediaItem> = settings.settings.value.carTabList().map(::folderOf)

    /** A list as a tab or as a folder of Library. */
    private fun folderOf(tab: CarTab): MediaItem = when (tab) {
        CarTab.Home -> folder(HOME, context.getString(R.string.nav_bar_home), MediaMetadata.MEDIA_TYPE_FOLDER_MIXED, icon = R.drawable.ic_car_home)
        CarTab.Liked -> folder(LIKED, context.getString(R.string.liked_title), MediaMetadata.MEDIA_TYPE_PLAYLIST, icon = R.drawable.ic_car_liked)
        CarTab.Playlists -> folder(PLAYLISTS, context.getString(R.string.library_tab_playlists), MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS, icon = R.drawable.ic_car_playlists)
        CarTab.Library -> folder(LIBRARY, context.getString(R.string.nav_bar_library), MediaMetadata.MEDIA_TYPE_FOLDER_MIXED, icon = R.drawable.ic_car_library)
        CarTab.Queue -> folder(QUEUE, context.getString(R.string.queue_title), MediaMetadata.MEDIA_TYPE_PLAYLIST, icon = R.drawable.ic_car_queue)
        CarTab.Recent -> folder(RECENTS, context.getString(R.string.home_recent), MediaMetadata.MEDIA_TYPE_PLAYLIST, playable = true, icon = R.drawable.ic_car_recent)
        CarTab.Podcasts -> folder(PODCASTS, context.getString(R.string.nav_bar_podcasts), MediaMetadata.MEDIA_TYPE_FOLDER_PODCASTS, icon = R.drawable.ic_car_podcasts)
        CarTab.Audiobooks -> folder(AUDIOBOOKS, context.getString(R.string.audiobooks_title), MediaMetadata.MEDIA_TYPE_FOLDER_AUDIO_BOOKS, icon = R.drawable.ic_car_audiobooks)
        CarTab.Downloads -> folder(DOWNLOADS, context.getString(R.string.library_tab_downloads), MediaMetadata.MEDIA_TYPE_PLAYLIST, playable = true, icon = R.drawable.ic_car_downloads)
        CarTab.Albums -> folder(ALBUMS, context.getString(R.string.library_tab_albums), MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS, icon = R.drawable.ic_car_albums)
        CarTab.Artists -> folder(ARTISTS, context.getString(R.string.library_tab_artists), MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS, icon = R.drawable.ic_car_artists)
    }

    /** The playing song and what follows it, each row knowing its place, as a song can be queued twice. */
    private suspend fun queue(): List<MediaItem> {
        val rows = withContext(Dispatchers.Main) {
            val player = session?.player ?: return@withContext emptyList()
            (player.currentMediaItemIndex.coerceAtLeast(0) until player.mediaItemCount).map { it to musicOf(player.getMediaItemAt(it)) }
        }
        val downloaded = downloadedIds()
        return rows.map { (index, track) -> trackItem(QUEUE, track, downloaded = track.id in downloaded, id = queueRow(index, track.id)) }
            .ifEmpty { listOf(note(R.string.queue_tracks_empty)) }
    }

    /** Podcasts as their tab in the app shows them: episodes to play and shows to open. */
    private suspend fun podcasts(): List<MediaItem> = podcastShelves().flatMapIndexed { index, shelf ->
        val parent = PODCAST_SHELF_PREFIX + index
        shown[parent] = shelf.items.filter { it.kind == MusicKind.Track }
        shelf.items.take(PODCAST_SHELF_ITEMS).map { item ->
            if (item.kind == MusicKind.Track) trackItem(parent, item, group = shelf.title) else collectionItem(item, group = shelf.title, single = true)
        }
    }.ifEmpty { listOf(note(R.string.auto_empty_podcasts)) }

    /** The feed the app keeps while it is fresh, a new one otherwise, and the old one when that fails. */
    private suspend fun podcastShelves(): List<YouTubePodcastShelf> {
        val listener = YouTubePodcasts.listenerKey()
        val region = YouTubeMusic.contentRegion()
        val kept = YouTubePodcasts.cached(context, listener, region)
        val now = System.currentTimeMillis()
        if (kept != null && now - kept.savedAtMs < PODCASTS_FRESH_MS) return kept.feed.shelves
        val loaded = withTimeoutOrNull(LOAD_TIMEOUT_MS) { runCatching { YouTubePodcasts.home() }.getOrNull() }
        if (loaded != null) YouTubePodcasts.saveCache(context, listener, region, loaded, now)
        return (loaded ?: kept?.feed)?.shelves.orEmpty()
    }

    @Volatile private var popularBooks: List<AudiobookSummary> = emptyList()

    /** The books being listened to, then the most listened of the catalogue. */
    private suspend fun audiobooks(): List<MediaItem> {
        val going = AudiobookProgress.bookmarks(context).value.map { it.book }
        if (popularBooks.isEmpty()) popularBooks = withTimeoutOrNull(LOAD_TIMEOUT_MS) { runCatching { LibriVox.search("").books }.getOrNull() }.orEmpty()
        val continued = context.getString(R.string.audiobooks_continue)
        val popular = context.getString(R.string.audiobooks_popular)
        return (going.map { collectionItem(it.asMusic(), group = continued, single = true) } +
            popularBooks.filter { book -> going.none { it.id == book.id } }.map { collectionItem(it.asMusic(), group = popular, single = true) })
            .ifEmpty { listOf(note(R.string.auto_empty_audiobooks)) }
    }

    private fun AudiobookSummary.asMusic() = Music(BOOK_PREFIX + id, title, author, MusicKind.Playlist, imageUrl = coverUrl)

    /** Goes on from the place kept in the book [id], at the top of its chapters. */
    private fun resumeItem(id: String, chapters: List<Music>): MediaItem? {
        val mark = AudiobookProgress.of(context, id) ?: return null
        val chapter = chapters.firstOrNull { LibriVox.chapterOf(it.id)?.second == mark.fileName } ?: return null
        val time = android.text.format.DateUtils.formatElapsedTime(mark.positionMs / 1000)
        return MediaItem.Builder().setMediaId(RESUME_PREFIX + id).setMediaMetadata(MediaMetadata.Builder()
            .setTitle(context.getString(R.string.audiobooks_resume, chapter.title, time)).setArtworkUri(artwork(chapter))
            .setIsBrowsable(false).setIsPlayable(true).setMediaType(MediaMetadata.MEDIA_TYPE_AUDIO_BOOK_CHAPTER).build()).build()
    }

    private fun isPodcast(parentId: String) = parentId.startsWith(PODCAST_SHELF_PREFIX) || parentId.startsWith(COLLECTION_PREFIX + YTM_PODCAST_PREFIX)

    /** Home as the app shows it: what was just played, then the shelves of the last home feed. */
    private fun home(): List<MediaItem> {
        val downloaded = downloadedIds()
        val recentTitle = context.getString(R.string.home_recent)
        val recent = recents().also { shown[RECENTS] = it }.take(HOME_RECENTS)
            .map { trackItem(RECENTS, it, group = recentTitle, downloaded = it.id in downloaded) }
        val shelves = homeShelves().flatMapIndexed { index, (title, items) ->
            val parent = HOME_SHELF_PREFIX + index
            shown[parent] = items.filter { it.kind == MusicKind.Track }
            items.map { item ->
                if (item.kind == MusicKind.Track) trackItem(parent, item, group = title, downloaded = item.id in downloaded)
                else collectionItem(item, group = title, single = true)
            }
        }
        return (recent + shelves).ifEmpty { listOf(note(R.string.auto_empty_home)) }
    }

    /** The home feed the app last kept on the device, a few items per shelf. */
    private fun homeShelves() = homeShelves(preferences.getString(KEY_HOME_FEED, null))

    /** The tracks of a folder, a shelf, or a playlist, album or artist. */
    private suspend fun tracksOf(parentId: String): List<Music> = when {
        parentId == RECENTS -> recents()
        parentId == LIKED -> liked()
        parentId == DOWNLOADS -> downloads()
        parentId.startsWith(HOME_SHELF_PREFIX) -> homeShelves().getOrNull(parentId.removePrefix(HOME_SHELF_PREFIX).toIntOrNull() ?: -1)?.second.orEmpty()
        parentId.startsWith(PODCAST_SHELF_PREFIX) -> podcastShelves().getOrNull(parentId.removePrefix(PODCAST_SHELF_PREFIX).toIntOrNull() ?: -1)?.items.orEmpty()
        parentId.startsWith(SEARCH_PREFIX) -> searches[parentId.removePrefix(SEARCH_PREFIX)]?.tracks.orEmpty()
        parentId.startsWith(COLLECTION_PREFIX) -> parentId.removePrefix(COLLECTION_PREFIX).let { id ->
            HiddenArtists.songsOf(known[id] ?: guess(id), collectionTracks(id))
        }
        else -> emptyList()
    }.filter { it.kind == MusicKind.Track }

    private fun recents(): List<Music> = history.entries.value.asSequence().map { it.track }.distinctBy { it.id }.take(LIST_LIMIT).toList()

    /** The songs liked in Melo and the Spotify library's saved tracks, most recent first. */
    private fun liked(): List<Music> = (deviceLikes() + library()?.savedTracks.orEmpty()).distinctBy { it.id }

    private fun downloads(): List<Music> {
        DownloadCenter.manager(context)
        return DownloadCenter.downloads.value.values.filter { it.isComplete }.map { it.track }
    }

    private fun downloadedIds(): Set<String> = runCatching { downloads().mapTo(HashSet(), Music::id) }.getOrDefault(emptySet())

    @Volatile private var cachedLibrary: Pair<Pair<Long, Long>, `in`.melo.data.HomeLibrary?>? = null

    /** Read once per saved version: a large library takes a while to read, and every folder asks for it. */
    private fun library(): `in`.melo.data.HomeLibrary? {
        val version = catalog.libraryVersion()
        cachedLibrary?.takeIf { it.first == version }?.let { return it.second }
        return runCatching { catalog.loadLibrary() }.getOrNull().also { cachedLibrary = version to it }
    }

    private fun playlists(): List<Music> =
        LocalPlaylistStore(context).playlists.value.map { it.asMusic() } + library()?.playlists.orEmpty()

    /** What a collection is when only its id is known, from the id's own form. */
    private fun guess(id: String): Music {
        val library = library()
        (playlists() + library?.albums.orEmpty() + library?.artists.orEmpty()).firstOrNull { it.id == id }?.let { return it }
        val kind = when {
            id.startsWith(YTM_ALBUM_PREFIX) || id.startsWith("spotify:album:") -> MusicKind.Album
            id.startsWith(YTM_ARTIST_PREFIX) || id.startsWith("spotify:artist:") -> MusicKind.Artist
            else -> MusicKind.Playlist
        }
        return Music(id, "", "", kind)
    }

    private suspend fun collectionTracks(id: String): List<Music> {
        if (id.isLocalPlaylistId()) return LocalPlaylistStore(context).get(id)?.tracks.orEmpty()
        if (id.startsWith(BOOK_PREFIX)) return withTimeoutOrNull(LOAD_TIMEOUT_MS) { runCatching { LibriVox.book(id.removePrefix(BOOK_PREFIX)) }.getOrNull() }?.tracks().orEmpty()
        if (id.startsWith(YTM_PODCAST_PREFIX)) return withTimeoutOrNull(LOAD_TIMEOUT_MS) { runCatching { YouTubePodcasts.show(id).episodes }.getOrNull() }.orEmpty()
        val item = known[id] ?: guess(id)
        // The app loads a list completely, as its own pages do.
        AutoBridge.tracksOf?.let { load -> withTimeoutOrNull(LOAD_TIMEOUT_MS) { runCatching { load(item) }.getOrNull() } }
            ?.takeIf { it.isNotEmpty() }?.let { return it }
        runCatching { catalog.loadDetail(id)?.tracks }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { return it }
        // Neither: YouTube Music's own page for it.
        return withTimeoutOrNull(LOAD_TIMEOUT_MS) {
            runCatching {
                when {
                    id.startsWith(YTM_PLAYLIST_PREFIX) -> `in`.melo.data.youtube.YouTubeMusic.playlist(id.removePrefix(YTM_PLAYLIST_PREFIX)).tracks
                    id.startsWith(YTM_ALBUM_PREFIX) -> `in`.melo.data.youtube.YouTubePages.album(id.removePrefix(YTM_ALBUM_PREFIX)).tracks
                    id.startsWith(YTM_ARTIST_PREFIX) -> `in`.melo.data.youtube.YouTubePages.artist(id.removePrefix(YTM_ARTIST_PREFIX)).tracks
                    else -> null
                }
            }.getOrNull()
        }.orEmpty()
    }

    /** Songs, then albums, artists and playlists; offline, what the device already knows by that name. */
    private suspend fun search(query: String): Found {
        val text = query.trim()
        if (text.length < 2) return Found(emptyList(), emptyList())
        val online = withTimeoutOrNull(LOAD_TIMEOUT_MS) { runCatching { `in`.melo.data.youtube.YouTubePages.searchAll(text) }.getOrNull() }.orEmpty()
        val songs = online.filter { it.kind == MusicKind.Track }.ifEmpty {
            withTimeoutOrNull(LOAD_TIMEOUT_MS) { runCatching { `in`.melo.data.youtube.YouTubeMusic.search(text).tracks }.getOrNull() }.orEmpty()
        }
        val collections = listOf(MusicKind.Album, MusicKind.Artist, MusicKind.Playlist)
            .flatMap { kind -> online.filter { it.kind == kind }.take(SEARCH_COLLECTIONS) }
        if (songs.isNotEmpty() || collections.isNotEmpty()) return Found(songs.take(SEARCH_SONGS), collections)
        val wanted = text.lowercase()
        fun Music.matches() = title.lowercase().contains(wanted) || subtitle.lowercase().contains(wanted)
        val library = library()
        return Found(
            (recents() + liked() + downloads()).distinctBy { it.id }.filter { it.matches() },
            (library?.albums.orEmpty() + library?.artists.orEmpty() + playlists()).filter { it.matches() },
        )
    }

    private fun groupOf(kind: MusicKind) = when (kind) {
        MusicKind.Album -> R.string.library_tab_albums
        MusicKind.Artist -> R.string.library_tab_artists
        else -> R.string.library_tab_playlists
    }

    private fun folder(id: String, title: String, type: Int, playable: Boolean = false, icon: Int? = null) = MediaItem.Builder().setMediaId(id)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setIsBrowsable(true).setIsPlayable(playable)
            .setArtworkUri(icon?.let(::resourceUri)).setMediaType(type).build()).build()

    /** Playable leaf at the top of a browsed list: turns shuffle on and starts that list. */
    private fun shufflePlayItem(parentId: String) = MediaItem.Builder().setMediaId(SHUFFLE_PLAY_PREFIX + parentId)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(context.getString(R.string.common_shuffle_play))
                .setArtworkUri(resourceUri(R.drawable.ic_car_shuffle))
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .build(),
        ).build()

    private fun collectionItem(item: Music, group: String? = null, single: Boolean = false): MediaItem {
        known[item.id] = item
        val type = when (item.kind) {
            MusicKind.Album -> MediaMetadata.MEDIA_TYPE_ALBUM
            MusicKind.Artist -> MediaMetadata.MEDIA_TYPE_ARTIST
            else -> MediaMetadata.MEDIA_TYPE_PLAYLIST
        }
        return MediaItem.Builder().setMediaId(COLLECTION_PREFIX + item.id)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(item.title).setSubtitle(item.subtitle.ifBlank { null })
                // Browsable only: a tap opens the track list instead of playing at once.
                .setArtist(item.subtitle.ifBlank { null }).setArtworkUri(artwork(item)).setIsBrowsable(true).setIsPlayable(false)
                .setMediaType(type).setExtras(itemExtras(group, if (single) STYLE_GRID else null, downloaded = false)).build()).build()
    }

    private fun trackItem(parent: String, track: Music, group: String? = null, downloaded: Boolean = false, id: String = track.id) =
        MediaItem.Builder().setMediaId(encodeTrackId(parent, id))
            .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.subtitle).setSubtitle(track.subtitle)
                .setAlbumTitle(track.album.ifBlank { null }).setArtworkUri(artwork(track))
                .setIsBrowsable(false).setIsPlayable(true).setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .setExtras(itemExtras(group, null, downloaded)).build()).build()

    private fun itemExtras(group: String?, style: Int?, downloaded: Boolean): Bundle? {
        if (group == null && style == null && !downloaded) return null
        return Bundle().apply {
            if (group != null) putString(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE, group)
            if (style != null) putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_SINGLE_ITEM, style)
            if (downloaded) putLong(DOWNLOAD_STATUS, DOWNLOADED)
        }
    }

    private fun note(text: Int) = MediaItem.Builder().setMediaId(NOTE)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(context.getString(text)).setIsBrowsable(false).setIsPlayable(false).build()).build()

    /** Web covers go through [CarArtworkProvider]: the car draws only content:// artwork. */
    private fun artwork(item: Music): Uri? = `in`.melo.data.largestSpotifyImage(item.imageUrl)?.let { url ->
        when {
            url.startsWith("http") -> CarArtworkProvider.uriFor(context, url)
            url.startsWith("content") -> Uri.parse(url)
            else -> null
        }
    }

    /** A tab or folder icon, drawn by the car from Melo's own resources. */
    private fun resourceUri(id: Int): Uri = Uri.Builder().scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
        .authority(context.packageName).appendPath(context.resources.getResourceTypeName(id))
        .appendPath(context.resources.getResourceEntryName(id)).build()

    /** Runs [block] off the main thread; a failure is an empty answer, never a crash in the car. */
    private fun <T> future(block: suspend () -> T): ListenableFuture<T> {
        val result = SettableFuture.create<T>()
        scope.launch(Dispatchers.IO) {
            try { result.set(block()) }
            catch (cancelled: CancellationException) { result.cancel(false); throw cancelled }
            catch (failure: Exception) { result.setException(failure) }
        }
        return result
    }

    companion object {
        const val ROOT = "auto:root"
        const val HOME = "auto:home"
        const val LIBRARY = "auto:library"
        const val RECENTS = "auto:recents"
        const val LIKED = "auto:liked"
        const val PLAYLISTS = "auto:playlists"
        const val ALBUMS = "auto:albums"
        const val ARTISTS = "auto:artists"
        const val DOWNLOADS = "auto:downloads"
        const val QUEUE = "auto:queue"
        const val PODCASTS = "auto:podcasts"
        const val AUDIOBOOKS = "auto:audiobooks"
        private const val NOTE = "auto:note"
        const val COLLECTION_PREFIX = "auto:c:"
        const val SEARCH_PREFIX = "auto:s:"
        const val HOME_SHELF_PREFIX = "auto:h:"
        const val SHUFFLE_PLAY_PREFIX = "auto:shuffle:"
        const val PODCAST_SHELF_PREFIX = "auto:p:"
        /** A book opened as a list, and the row that goes on where it was left. */
        private const val BOOK_PREFIX = "melo:book:"
        private const val RESUME_PREFIX = "auto:resume:"
        /** Between the list a track was shown in and the track: never part of either id. */
        private const val SEPARATOR = '\u001F'
        private const val LIST_LIMIT = 200
        private const val HOME_RECENTS = 8
        private const val HOME_SHELVES = 8
        private const val HOME_SHELF_ITEMS = 10
        private const val SEARCH_SONGS = 20
        private const val SEARCH_COLLECTIONS = 6
        private const val PODCAST_SHELF_ITEMS = 12
        private const val PODCASTS_FRESH_MS = 6L * 60 * 60 * 1000
        private const val LOAD_TIMEOUT_MS = 8_000L
        private const val BOOK_PLACE_MS = 5_000L
        private const val SKIP_BACK_MS = 10_000L
        private const val SKIP_AHEAD_MS = 30_000L
        private const val SYSTEM_UI = "com.android.systemui"
        private const val KEY_LIKES = "youtube_likes"
        private const val KEY_HOME_FEED = "home_feed"

        /** The shelves of the saved Home [feed] a car shows, without hidden artists. */
        internal fun homeShelves(feed: String?): List<Pair<String, List<Music>>> = runCatching {
            val json = org.json.JSONObject(feed ?: return emptyList())
            if (json.optInt("version") != 1) return emptyList()
            val shelves = json.optJSONArray("shelves") ?: return emptyList()
            (0 until shelves.length()).mapNotNull { index ->
                val shelf = shelves.optJSONObject(index) ?: return@mapNotNull null
                val rows = shelf.optJSONArray("items") ?: return@mapNotNull null
                val items = (0 until rows.length()).mapNotNull { at ->
                    val row = rows.optJSONObject(at) ?: return@mapNotNull null
                    val kind = MusicKind.entries.firstOrNull { it.name == row.optString("kind") } ?: return@mapNotNull null
                    if (kind != MusicKind.Track && kind != MusicKind.Album && kind != MusicKind.Playlist && kind != MusicKind.Artist) return@mapNotNull null
                    Music(
                        id = row.optString("id"), title = row.optString("title"),
                        subtitle = `in`.melo.data.mendSavedSubtitle(row.optString("subtitle"), kind), kind = kind,
                        imageUrl = row.optString("image").takeIf(String::isNotBlank), durationMs = row.optInt("duration"),
                        album = row.optString("album"), note = row.optString("note"), isVideo = row.optBoolean("isVideo"),
                    ).takeIf { it.id.isNotBlank() && it.title.isNotBlank() }
                }.filter(HiddenArtists::allows).take(HOME_SHELF_ITEMS)
                shelf.optString("title").takeIf { it.isNotBlank() && items.isNotEmpty() }?.let { it to items }
            }.take(HOME_SHELVES)
        }.getOrDefault(emptyList())

        private const val SEARCH_SUPPORTED = "android.media.browse.SEARCH_SUPPORTED"
        private const val DOWNLOAD_STATUS = "android.media.extra.DOWNLOAD_STATUS"
        private const val DOWNLOADED = 2L

        const val COMMAND_LIKE = "in.melo.car.LIKE"
        const val COMMAND_SHUFFLE = "in.melo.car.SHUFFLE"
        const val COMMAND_REPEAT = "in.melo.car.REPEAT"
        const val COMMAND_RADIO = "in.melo.car.RADIO"
        const val COMMAND_BACK = "in.melo.car.BACK"
        const val COMMAND_AHEAD = "in.melo.car.AHEAD"
        const val COMMAND_LYRICS = "in.melo.car.LYRICS"
        private val CAR_COMMANDS = listOf(COMMAND_LIKE, COMMAND_SHUFFLE, COMMAND_REPEAT, COMMAND_RADIO, COMMAND_BACK, COMMAND_AHEAD, COMMAND_LYRICS)

        /** A queue row's id: its place in the player, and the song expected there. */
        fun queueRow(index: Int, trackId: String) = "$index/$trackId"

        /** Where the song of [row] is in the queue [ids] now: the nearest to where it was listed. */
        fun queueIndex(ids: List<String>, row: String): Int? {
            val at = row.substringBefore('/').toIntOrNull() ?: return null
            val id = row.substringAfter('/')
            return ids.indices.filter { ids[it] == id }.minByOrNull { kotlin.math.abs(it - at) }
        }

        fun encodeTrackId(parent: String, trackId: String) = "$parent$SEPARATOR$trackId"
        fun decodeTrackId(mediaId: String): Pair<String, String>? {
            val at = mediaId.indexOf(SEPARATOR)
            return if (at <= 0 || at == mediaId.lastIndex) null else mediaId.substring(0, at) to mediaId.substring(at + 1)
        }

        /** A page of [items] as the browser asked for it; a negative or empty request is the whole list. */
        fun <T> page(items: List<T>, page: Int, pageSize: Int): List<T> {
            if (page < 0 || pageSize <= 0 || pageSize == Int.MAX_VALUE) return items
            val from = page.toLong() * pageSize
            if (from >= items.size) return emptyList()
            return items.subList(from.toInt(), minOf(items.size, (from + pageSize).toInt()))
        }

        private fun String.isLocalPlaylistId() = Music(this, "", "", MusicKind.Playlist).isLocalPlaylist

        /** Grid or list for the browsable items, list for playable ones; both spellings the car hosts read. */
        private fun styleExtras(grid: Boolean) = Bundle().apply {
            val browsable = if (grid) STYLE_GRID else STYLE_LIST
            putBoolean("android.media.browse.CONTENT_STYLE_SUPPORTED", true)
            putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, browsable)
            putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, STYLE_LIST)
            putInt("androidx.media.MediaBrowserCompat.Extras.CONTENT_STYLE_BROWSABLE_HINT", browsable)
            putInt("androidx.media.MediaBrowserCompat.Extras.CONTENT_STYLE_PLAYABLE_HINT", STYLE_LIST)
        }
        private const val STYLE_LIST = 1
        private const val STYLE_GRID = 2
    }
}
