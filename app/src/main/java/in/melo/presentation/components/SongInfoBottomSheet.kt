/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.presentation.utils.shareMusic
import `in`.melo.presentation.utils.spotifyShareUrl
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import `in`.melo.data.isLocalPlaylist
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import `in`.melo.data.model.toMusic
import `in`.melo.R
import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.model.Song
import `in`.melo.data.model.Album
import `in`.melo.data.model.Artist
import `in`.melo.data.model.Playlist
import `in`.melo.presentation.viewmodel.PlayerViewModel
import `in`.melo.utils.formatDuration


/**
 * What can be done with a song. The daily actions come first; the rest is one tap deeper, on four
 * small pages: more, quality and source, and for the playing song sound and lyrics.
 */
@Composable
fun SongInfoBottomSheet(
    song: Song,
    isFavorite: Boolean,
    playerViewModel: PlayerViewModel,
    onToggleFavorite: () -> Unit,
    onDismiss: () -> Unit,
    onPlaySong: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddNextToQueue: () -> Unit,
    onNavigateToAlbum: () -> Unit,
    onNavigateToArtist: () -> Unit,
    onStartRadio: () -> Unit,
    removeFromListTrigger: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onRemoveFromDial: (() -> Unit)? = null,
    onAutomixOverview: (() -> Unit)? = null,
    /** The preferred canvas ([AppSettings.CANVAS_APPLE] or [AppSettings.CANVAS_SPOTIFY]) for the playing track, else null. */
    preferredCanvas: String? = null,
    onPreferredCanvasChange: (String) -> Unit = {},
    /** The sleep timer, with its running value, from the player. */
    sleepTimerPage: (@Composable (close: () -> Unit) -> Unit)? = null,
    sleepTimerValue: String? = null,
    /** The playing track's speed, and why it can't be changed when it can't. */
    speedPage: (@Composable () -> Unit)? = null,
    speedValue: String? = null,
    speedOff: String? = null,
    onAudioEffects: (() -> Unit)? = null,
    /** The lyrics offset controls, shown in place of the rows; null off the playing track. */
    lyricsOffsetPage: (@Composable () -> Unit)? = null,
    lyricsOffsetMillis: Int = 0,
    onResetLyrics: (() -> Unit)? = null,
    /** AutoMix on or off, for the playing track; null elsewhere. */
    automixEnabled: Boolean? = null,
    onToggleAutomix: () -> Unit = {},
    /** Opened from the player, on the song that is playing: Melo hangs it off the button, the other looks open a sheet. */
    asMenu: Boolean = false,
    /** The tile that was held, when the menu lifts it off the page and hangs under it. */
    held: `in`.melo.sharedui.components.HeldItem? = null,
) {
    val context = LocalContext.current
    val google = `in`.melo.ui.theme.isMaterialDesign()
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    val apple = `in`.melo.ui.theme.isAppleDesign()
    // Google's and Neo-Brutalism's looks: the like in the header, Artist and Album side by side.
    val joined = google || brutal
    val popover = asMenu && held == null && !joined && !apple
    val lifted = held != null
    val discovery by playerViewModel.model.discovery.collectAsStateWithLifecycle()
    // Likes are Spotify features: they need a Spotify track and an account.
    val canLike = song.source == `in`.melo.data.MusicSource.Spotify && discovery.spotifyEnabled || song.source == `in`.melo.data.MusicSource.YouTubeMusic
    val item = remember(song) { song.toMusic() }
    val trail = rememberMenuTrail()

    // What opens over the menu stands beside it, so turning a page never closes it.
    var addingToPlaylist by remember { mutableStateOf(false) }
    if (addingToPlaylist) AddToLocalPlaylistSheet(item, playerViewModel) { addingToPlaylist = false }
    var changingSource by remember { mutableStateOf(false) }
    if (changingSource) `in`.melo.presentation.components.sources.ChangeSourceSheet(song, playerViewModel) { changingSource = false; onDismiss() }
    val keep = rememberKeepOffline(item, playerViewModel)
    LaunchedEffect(song.id) { playerViewModel.refreshCachedAudio() }

    val pins by playerViewModel.model.pins.collectAsStateWithLifecycle()
    val pinned = pins.any { it.id == item.id }
    val offerable by `in`.melo.playback.LosslessUpgrade.offerable.collectAsStateWithLifecycle()
    val searching by `in`.melo.playback.LosslessUpgrade.searching.collectAsStateWithLifecycle()
    val canChangeSource = `in`.melo.data.sources.SourcePicks.canChange(item)
    val looking = searching == song.id
    val hasSources = canChangeSource || looking || offerable == song.id

    val share: () -> Unit = { context.shareMusic(item) }
    val play: () -> Unit = { onPlaySong(); onDismiss() }
    val likeButton = MenuButton(
        if (isFavorite) MeloIcons.Favorite else MeloIcons.FavoriteBorder, stringResource(if (isFavorite) R.string.menu_liked else R.string.menu_like), active = isFavorite,
        spoken = stringResource(if (isFavorite) R.string.song_info_cd_remove_from_favorites else R.string.song_info_cd_add_to_favorites), onClick = onToggleFavorite,
    )
    val playlistButton = MenuButton(MeloIcons.PlaylistAdd, stringResource(R.string.menu_playlist), spoken = stringResource(R.string.menu_add_to_playlist)) { addingToPlaylist = true }
    val nextButton = MenuButton(MeloIcons.PlaylistPlay, stringResource(R.string.swipe_action_next), onClick = onAddNextToQueue)
    val queueButton = MenuButton(MeloIcons.QueueMusic, stringResource(R.string.menu_queue), spoken = stringResource(R.string.song_info_cd_add_to_queue), onClick = onAddToQueue)
    val shareButton = MenuButton(MeloIcons.Share, stringResource(R.string.detail_share), onClick = share)
    val pinButton = MenuButton(
        if (pinned) MeloIcons.PushPinFill else MeloIcons.PushPin, stringResource(if (pinned) R.string.pin_remove else R.string.pin_add),
        spoken = stringResource(if (pinned) R.string.menu_remove_speed_dial else R.string.menu_add_speed_dial),
    ) { playerViewModel.togglePin(item) }

    val pinRow: @Composable () -> Unit = {
        ActionRow(
            if (pinned) MeloIcons.PushPinFill else MeloIcons.PushPin,
            stringResource(if (pinned) R.string.menu_remove_speed_dial else R.string.menu_add_speed_dial),
        ) { playerViewModel.togglePin(item) }
    }
    val dislikeRow: @Composable () -> Unit = {
        val disliked by playerViewModel.dislikedIds.collectAsStateWithLifecycle()
        val now = song.id in disliked
        ActionRow(
            MeloIcons.Block, stringResource(if (now) R.string.song_menu_dislike_undo else R.string.song_menu_dislike),
            tint = if (now) MaterialTheme.colorScheme.primary else null,
        ) { playerViewModel.toggleDislike(song); if (!now) onDismiss() }
    }
    val canvasRow: @Composable () -> Unit = {
        preferredCanvas?.let { current ->
            val spotify = current == AppSettings.CANVAS_SPOTIFY
            ActionRow(
                MeloIcons.MusicNote, stringResource(R.string.menu_canvas_source),
                value = stringResource(if (spotify) R.string.canvas_source_spotify else R.string.canvas_source_apple),
            ) { onPreferredCanvasChange(if (spotify) AppSettings.CANVAS_APPLE else AppSettings.CANVAS_SPOTIFY) }
        }
    }
    // For a song of the queue; the playing one has its sound on a page of its own.
    val effectsRow: @Composable () -> Unit = {
        onAudioEffects?.let { open -> ActionRow(MeloIcons.Tune, stringResource(R.string.song_menu_audio_effects), reason = stringResource(R.string.menu_audio_effects_hint)) { onDismiss(); open() } }
    }
    val infoRow: @Composable () -> Unit = { ActionRow(MeloIcons.Tag, stringResource(R.string.song_menu_info), leads = true) { trail.open(PAGE_INFO) } }
    val timerRow: @Composable () -> Unit = {
        if (sleepTimerPage != null) ActionRow(MeloIcons.Timer, stringResource(R.string.sleep_timer_title), value = sleepTimerValue ?: stringResource(R.string.menu_off), leads = true) { trail.open(PAGE_TIMER) }
    }
    val playerRows: @Composable () -> Unit = {
        timerRow()
        ActionRow(MeloIcons.Tune, stringResource(R.string.menu_sound), value = speedValue, leads = true) { trail.open(PAGE_SOUND) }
        if (lyricsOffsetPage != null || onResetLyrics != null) ActionRow(MeloIcons.Lyrics, stringResource(R.string.menu_lyrics), leads = true) { trail.open(PAGE_LYRICS) }
    }
    val placeRows: @Composable () -> Unit = {
        if (!song.isLocal) {
            val short = joined && !(google && lifted)
            val artist: @Composable () -> Unit = { ActionRow(MeloIcons.Person, stringResource(if (short) R.string.song_menu_tile_artist else R.string.menu_go_to_artist), onClick = onNavigateToArtist) }
            val album: @Composable () -> Unit = { ActionRow(MeloIcons.Album, stringResource(if (short) R.string.song_menu_tile_album else R.string.menu_go_to_album), onClick = onNavigateToAlbum) }
            if (short) HalfRows(artist, album) else { artist(); album() }
        }
    }
    val deeperRows: @Composable () -> Unit = {
        if (hasSources) ActionRow(MeloIcons.SwapHoriz, stringResource(R.string.menu_quality_source), leads = true) { trail.open(PAGE_QUALITY) }
        if (!song.isLocal) ActionRow(MeloIcons.MoreHoriz, stringResource(R.string.menu_more), leads = true) { trail.open(PAGE_MORE) }
        else {
            // A file on the phone has too little for a page of its own.
            infoRow()
            if (joined || lifted) pinRow()
            dislikeRow()
            HideArtistRow(item, playerViewModel, onDismiss)
            canvasRow()
            if (!asMenu) effectsRow()
        }
    }
    val removeRows: @Composable () -> Unit = {
        if (onRemoveFromPlaylist != null || removeFromListTrigger != null || onRemoveFromDial != null) {
            ActionGroupSeparator()
            ActionGroup {
                onRemoveFromPlaylist?.let { ActionRow(MeloIcons.Delete, stringResource(R.string.playlist_remove_track), red = true) { it(); onDismiss() } }
                removeFromListTrigger?.let { ActionRow(MeloIcons.Delete, stringResource(R.string.remove_from_queue), red = true, onClick = it) }
                onRemoveFromDial?.let { ActionRow(MeloIcons.Delete, stringResource(R.string.home_dial_remove), red = true) { it(); onDismiss() } }
            }
        }
    }
    val rows: @Composable () -> Unit = {
        if (!lifted && !popover) MenuHeader(
            song.albumArtUriString, song.title,
            listOf(song.displayArtist.ifBlank { if (song.isLocal) stringResource(R.string.menu_on_this_phone) else "" }, formatDuration(song.duration)).filter { it.isNotBlank() }.joinToString(" · "),
            onPlay = play.takeUnless { asMenu }, onShare = share.takeUnless { song.isLocal }, liked = isFavorite, onLike = onToggleFavorite.takeIf { canLike },
        )
        if (joined && !lifted) MenuButtons(buildList {
            if (asMenu) add(playlistButton) else add(MenuButton(MeloIcons.PlayArrow, stringResource(R.string.song_info_action_play), play = true, onClick = play))
            add(nextButton)
            add(queueButton)
            if (!song.isLocal) add(shareButton)
        }) else if (!joined) MenuButtons(buildList {
            if (canLike) add(likeButton)
            add(playlistButton)
            add(nextButton)
            if (song.isLocal) { add(queueButton); if (!lifted) add(pinButton) }
            else if (!lifted) add(keep.button())
        }, paired = popover)
        ActionGroup {
            if (lifted) ActionRow(MeloIcons.PlayArrow, stringResource(R.string.song_info_action_play), onClick = play)
            if (joined && lifted) ActionRow(MeloIcons.PlaylistPlay, stringResource(R.string.swipe_action_next), onClick = onAddNextToQueue)
            if (popover && !song.isLocal) ActionRow(MeloIcons.Share, stringResource(R.string.detail_share), onClick = share)
            if (!(joined && !lifted) && !(song.isLocal && !joined)) ActionRow(MeloIcons.QueueMusic, stringResource(R.string.song_info_cd_add_to_queue), onClick = onAddToQueue)
            if (joined && !asMenu) ActionRow(MeloIcons.PlaylistAdd, stringResource(R.string.menu_add_to_playlist)) { addingToPlaylist = true }
            if (joined && lifted && canLike) ActionRow(
                if (isFavorite) MeloIcons.Favorite else MeloIcons.FavoriteBorder, stringResource(if (isFavorite) R.string.menu_liked else R.string.menu_like),
                tint = if (isFavorite) MaterialTheme.colorScheme.primary else null, onClick = onToggleFavorite,
            )
            if (!song.isLocal) {
                if (joined || lifted) keep.row()
                ActionRow(MeloIcons.Radio, stringResource(R.string.menu_start_radio), onClick = onStartRadio)
                if (lifted) ActionRow(MeloIcons.Share, stringResource(R.string.detail_share), onClick = share)
            }
            if (joined && asMenu) playerRows() else if (!asMenu) timerRow()
            if (joined && !asMenu) placeRows()
        }
        if (!joined && asMenu) { ActionGroupSeparator(); ActionGroup { playerRows() } }
        if (!joined && !song.isLocal) { ActionGroupSeparator(); ActionGroup { placeRows() } }
        if (!(google && lifted)) ActionGroupSeparator()
        ActionGroup { if (joined && asMenu) placeRows(); deeperRows() }
        removeRows()
    }

    MenuFrame(trail, held, popover, onDismiss, onPreviewClick = onPlaySong) { page ->
        when (page) {
            PAGE_MORE -> MenuSubPage(stringResource(R.string.menu_more), null, trail::back) {
                ActionGroup { infoRow(); pinRow(); dislikeRow(); HideArtistRow(item, playerViewModel, onDismiss); if (!asMenu) effectsRow() }
                if (preferredCanvas != null) { MenuHeading(stringResource(R.string.menu_moving_cover)); ActionGroup { canvasRow() } }
                val cached by playerViewModel.cachedAudioIds.collectAsStateWithLifecycle()
                val sizes by playerViewModel.cachedAudioBytes.collectAsStateWithLifecycle()
                if (song.id in cached || rememberMusicFolderOffer(playerViewModel, item) != null) {
                    MenuHeading(stringResource(R.string.menu_on_this_phone))
                    ActionGroup {
                        MusicFolderRow(playerViewModel, item, onDismiss)
                        if (song.id in cached) ActionRow(
                            MeloIcons.Storage, stringResource(R.string.song_menu_remove_cache),
                            value = sizes[song.id]?.takeIf { it > 0 }?.let { `in`.melo.utils.formatByteSize(it) },
                        ) { playerViewModel.removeSongFromCache(song) }
                    }
                }
            }
            PAGE_QUALITY -> MenuSubPage(stringResource(R.string.menu_quality_source), null, trail::back) { ActionGroup {
                if (asMenu) PlayingNowRow(onAudioEffects?.let { open -> { onDismiss(); open() } })
                if (looking) ActionRow(MeloIcons.Refresh, stringResource(R.string.menu_searching_addons), reason = stringResource(R.string.menu_can_close), enabled = false) {}
                else if (offerable == song.id) ActionRow(MeloIcons.Quality, stringResource(R.string.menu_better_copy)) { `in`.melo.playback.LosslessUpgrade.askByHand(song.id) }
                if (canChangeSource) ActionRow(MeloIcons.SwapHoriz, stringResource(R.string.source_change), reason = stringResource(R.string.menu_change_source_hint), leads = true) { changingSource = true }
            } }
            PAGE_SOUND -> MenuSubPage(stringResource(R.string.menu_sound), null, trail::back) {
                ActionGroup {
                    if (speedPage != null) ActionRow(MeloIcons.Speed, stringResource(R.string.speed_title), value = speedValue, enabled = speedOff == null, reason = speedOff, leads = speedOff == null) { trail.open(PAGE_SPEED) }
                    onAudioEffects?.let { open -> ActionRow(MeloIcons.Tune, stringResource(R.string.song_menu_audio_effects), reason = stringResource(R.string.menu_audio_effects_hint), leads = true) { onDismiss(); open() } }
                }
                if (automixEnabled != null || onAutomixOverview != null) {
                    ActionGroupSeparator()
                    ActionGroup {
                        automixEnabled?.let { on -> ActionRow(MeloIcons.GraphicEq, stringResource(R.string.settings_automix_title), reason = stringResource(R.string.menu_automix_hint), checked = on, onClick = onToggleAutomix) }
                        onAutomixOverview?.let { open -> ActionRow(MeloIcons.Rows, stringResource(R.string.automix_overview), leads = true) { onDismiss(); open() } }
                    }
                }
            }
            PAGE_LYRICS -> MenuSubPage(stringResource(R.string.menu_lyrics), null, trail::back) { ActionGroup {
                if (lyricsOffsetPage != null) ActionRow(
                    MeloIcons.Timer, stringResource(R.string.menu_lyrics_timing), reason = stringResource(R.string.menu_lyrics_timing_hint), leads = true,
                    value = stringResource(R.string.menu_seconds, String.format(androidx.compose.ui.platform.LocalLocale.current.platformLocale, if (lyricsOffsetMillis == 0) "%.1f" else "%+.1f", lyricsOffsetMillis / 1000f)),
                ) { trail.open(PAGE_OFFSET) }
                onResetLyrics?.let { reset -> ActionRow(MeloIcons.Restore, stringResource(R.string.song_menu_fixes_reset_lyrics), reason = stringResource(R.string.menu_reset_lyrics_hint)) { reset(); trail.back() } }
            } }
            PAGE_INFO -> MenuSubPage(stringResource(R.string.song_menu_info), song.title, trail::back) { SongInfoPanel(song) }
            PAGE_TIMER -> MenuSubPage(stringResource(R.string.sleep_timer_title), null, trail::back) { sleepTimerPage?.invoke { trail.back(); onDismiss() } }
            PAGE_SPEED -> MenuSubPage(stringResource(R.string.speed_title), null, trail::back) { speedPage?.invoke() }
            PAGE_OFFSET -> MenuSubPage(stringResource(R.string.menu_lyrics_timing), null, trail::back) {
                Box(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) { lyricsOffsetPage?.invoke() }
            }
            else -> rows()
        }
    }
}

private const val PAGE_INFO = 1
private const val PAGE_MORE = 2
private const val PAGE_QUALITY = 3
private const val PAGE_SOUND = 4
private const val PAGE_LYRICS = 5
private const val PAGE_TIMER = 6
private const val PAGE_SPEED = 7
private const val PAGE_OFFSET = 8

/** What the player is playing right now, once it has said. */
@Composable
private fun PlayingNowRow(onOpen: (() -> Unit)?) {
    val now by `in`.melo.playback.AudioPipeline.current.collectAsStateWithLifecycle()
    val format = playingFormat(now.mimeType, now.isLossless, now.sampleRateHz, now.bitrateKbps) ?: return
    val from = when (now.sourceKind) {
        `in`.melo.playback.AudioPipeline.SourceKind.YouTube -> stringResource(R.string.pipeline_source_youtube)
        // Some add-ons put account details after their name; the name is enough here.
        `in`.melo.playback.AudioPipeline.SourceKind.Addon -> now.addonName?.substringBefore(" · ")?.trim()?.ifEmpty { null }
        else -> null
    }
    ActionRow(
        MeloIcons.Quality, stringResource(R.string.menu_playing_now),
        value = if (now.isLossless == true) stringResource(R.string.menu_lossless) else null,
        reason = if (from == null) format else stringResource(R.string.menu_playing_from, format, from),
        leads = onOpen != null,
    ) { onOpen?.invoke() }
}

/** The same menu as a track's, for an album, an artist or a playlist. */
@Composable
fun EntityOptionsSheet(
    item: Music,
    playerViewModel: PlayerViewModel,
    onOpen: () -> Unit,
    onOpenArtist: () -> Unit,
    onStartRadio: () -> Unit,
    onRemoveFromDial: (() -> Unit)? = null,
    /** The tile that was held, when the menu lifts it off the page and hangs under it. */
    held: `in`.melo.sharedui.components.HeldItem? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val ui = playerViewModel
    val google = `in`.melo.ui.theme.isMaterialDesign()
    val joined = google || `in`.melo.ui.theme.isBrutalDesign()
    val lifted = held != null
    val trail = rememberMenuTrail()
    val saved by ui.model.favorites.collectAsStateWithLifecycle()
    val isSaved = item.id in saved
    val canSave = item.kind == MusicKind.Album || item.kind == MusicKind.Artist
    val canShare = item.spotifyShareUrl() != null
    val canKeep = !`in`.melo.data.isLocalTrackId(item.id)
    val hasRadio = !(item.id == ui.likedSongs.id || item.id.startsWith("local:"))
    val hasArtist = item.kind == MusicKind.Album && !item.id.startsWith("local:")

    var addingToPlaylist by remember { mutableStateOf(false) }
    if (addingToPlaylist) AddToLocalPlaylistSheet(item, ui) { addingToPlaylist = false }
    var deleting by remember { mutableStateOf(false) }
    if (deleting) DeletePlaylistDialog(ui.model, item, onDismiss = { deleting = false; onDismiss() })
    val keep = rememberKeepOffline(item, ui)

    val like: () -> Unit = { ui.model.toggleFavorite(item) }
    val share: () -> Unit = { context.shareMusic(item) }
    val play: () -> Unit = { ui.playItem(item); onDismiss() }
    val shuffle: () -> Unit = { ui.shuffleItem(item); onDismiss() }
    val next: () -> Unit = { ui.addItemNext(item); onDismiss() }
    val queue: () -> Unit = { ui.addItemToQueue(item); onDismiss() }
    val open: () -> Unit = { onDismiss(); onOpen() }
    val openIcon = when (item.kind) {
        MusicKind.Artist -> MeloIcons.Person
        MusicKind.Album -> MeloIcons.Album
        else -> MeloIcons.QueueMusic
    }
    val openLabel = stringResource(
        when (item.kind) {
            MusicKind.Artist -> R.string.open_artist
            MusicKind.Album -> R.string.open_album
            else -> R.string.open_playlist
        },
    )
    val likeLabel = stringResource(if (isSaved) R.string.menu_in_library else R.string.menu_like)
    val playButton = MenuButton(MeloIcons.PlayArrow, stringResource(R.string.song_info_action_play), play = true, onClick = play)
    val queueButton = MenuButton(MeloIcons.QueueMusic, stringResource(R.string.menu_queue), spoken = stringResource(R.string.song_info_cd_add_to_queue), onClick = queue)

    MenuFrame(trail, held, popover = false, onDismiss = onDismiss, onPreviewClick = onOpen) { page ->
        if (page == PAGE_MORE) {
            MenuSubPage(stringResource(R.string.menu_more), null, trail::back) {
                val pins by ui.model.pins.collectAsStateWithLifecycle()
                val pinned = pins.any { it.id == item.id }
                ActionGroup {
                    ActionRow(
                        if (pinned) MeloIcons.PushPinFill else MeloIcons.PushPin,
                        stringResource(if (pinned) R.string.menu_remove_speed_dial else R.string.menu_add_speed_dial),
                    ) { ui.togglePin(item) }
                    if (item.kind == MusicKind.Artist) HideArtistRow(item, ui, onDismiss)
                    if (item.kind == MusicKind.Playlist) {
                        val export = rememberPlaylistCsvExport(ui.model)
                        ActionRow(MeloIcons.TableChart, stringResource(R.string.playlist_export_csv)) { export(item) }
                    }
                }
                if (canKeep && rememberMusicFolderOffer(ui, item) != null) {
                    MenuHeading(stringResource(R.string.menu_on_this_phone))
                    ActionGroup { MusicFolderRow(ui, item, onDismiss) }
                }
                if (item.kind == MusicKind.Playlist) {
                    val library by ui.model.library.collectAsStateWithLifecycle()
                    val discovery by ui.model.discovery.collectAsStateWithLifecycle()
                    val youTubePlaylists by ui.model.youTubePlaylists.collectAsStateWithLifecycle()
                    val inLibrary = item.isLocalPlaylist || (discovery.spotifyEnabled && item.id.startsWith("spotify:playlist:") &&
                        library.content?.playlists?.any { it.id == item.id } == true) || youTubePlaylists.any { it.id == item.id }
                    if (inLibrary) {
                        MenuHeading(stringResource(R.string.menu_in_your_library))
                        ActionGroup { ActionRow(MeloIcons.Delete, stringResource(R.string.playlist_delete), red = true) { deleting = true } }
                    }
                }
            }
            return@MenuFrame
        }
        if (!lifted) MenuHeader(
            item.imageUrl, item.title, item.subtitle.ifBlank { item.kind.label }, round = item.kind == MusicKind.Artist,
            onShare = share.takeIf { canShare }, liked = isSaved, onLike = like.takeIf { canSave },
        )
        if (!joined) MenuButtons(buildList {
            add(playButton)
            add(MenuButton(MeloIcons.Shuffle, stringResource(R.string.common_shuffle), onClick = shuffle))
            if (canSave) add(MenuButton(if (isSaved) MeloIcons.Favorite else MeloIcons.FavoriteBorder, likeLabel, active = isSaved, onClick = like)) else add(queueButton)
            if (canKeep && !lifted) add(keep.button())
        }) else if (!lifted) MenuButtons(buildList {
            add(playButton)
            add(MenuButton(MeloIcons.PlaylistPlay, stringResource(R.string.swipe_action_next), onClick = next))
            add(queueButton)
            if (canShare) add(MenuButton(MeloIcons.Share, stringResource(R.string.detail_share), onClick = share))
        })
        val short = joined && !(google && lifted)
        val places: @Composable () -> Unit = {
            val opens: @Composable () -> Unit = { ActionRow(openIcon, if (short && hasArtist) stringResource(R.string.menu_open) else openLabel, onClick = open) }
            val artist: @Composable () -> Unit = { ActionRow(MeloIcons.Person, stringResource(if (short) R.string.song_menu_tile_artist else R.string.menu_go_to_artist), onClick = onOpenArtist) }
            if (short && hasArtist) HalfRows(opens, artist) else { opens(); if (hasArtist) artist() }
            ActionRow(MeloIcons.MoreHoriz, stringResource(R.string.menu_more), leads = true) { trail.open(PAGE_MORE) }
        }
        ActionGroup {
            if (joined && lifted) ActionRow(MeloIcons.PlayArrow, stringResource(R.string.song_info_action_play), onClick = play)
            if (joined) ActionRow(MeloIcons.Shuffle, stringResource(R.string.common_shuffle), onClick = shuffle)
            if (!joined || lifted) ActionRow(MeloIcons.PlaylistPlay, stringResource(R.string.swipe_action_next), onClick = next)
            if (if (joined) lifted else canSave) ActionRow(MeloIcons.QueueMusic, stringResource(R.string.song_info_cd_add_to_queue), onClick = queue)
            ActionRow(MeloIcons.PlaylistAdd, stringResource(R.string.menu_add_to_playlist)) { addingToPlaylist = true }
            if (joined && lifted && canSave) ActionRow(
                if (isSaved) MeloIcons.Favorite else MeloIcons.FavoriteBorder, likeLabel, tint = if (isSaved) MaterialTheme.colorScheme.primary else null, onClick = like,
            )
            if (canKeep && (joined || lifted)) keep.row()
            if (hasRadio) ActionRow(MeloIcons.Radio, stringResource(R.string.menu_start_radio), onClick = onStartRadio)
            if (canShare && lifted) ActionRow(MeloIcons.Share, stringResource(R.string.detail_share), onClick = share)
            if (joined) places()
        }
        if (!joined) { ActionGroupSeparator(); ActionGroup { places() } }
        onRemoveFromDial?.let { remove ->
            ActionGroupSeparator()
            ActionGroup { ActionRow(MeloIcons.Delete, stringResource(R.string.home_dial_remove), red = true) { remove(); onDismiss() } }
        }
    }
}

/** A page that takes the place of the rows: a back arrow and title over a hairline, Back returns to the rows. */
@Composable
private fun MenuSubPage(title: String, subtitle: String?, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    androidx.activity.compose.BackHandler(onBack = onBack)
    val colors = `in`.melo.ui.glass.meloMenuColors()
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            MeloRowIconButton(onClick = onBack) {
                Icon(MeloIcons.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = colors.label, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                androidx.compose.material3.Text(title, color = colors.label, fontSize = `in`.melo.ui.theme.meloTextSize(17.sp, androidx.compose.material3.MaterialTheme.typography.titleMedium), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                subtitle?.let {
                    androidx.compose.material3.Text(it, color = colors.secondaryLabel, fontSize = `in`.melo.ui.theme.meloTextSize(13.sp, androidx.compose.material3.MaterialTheme.typography.bodyMedium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (`in`.melo.ui.theme.isBrutalDesign()) Box(Modifier.fillMaxWidth().height(2.dp).background(`in`.melo.presentation.brutal.Brutal.ink))
        else Spacer(Modifier.height(4.dp))
        content()
        if (!`in`.melo.ui.theme.isBrutalDesign()) Spacer(Modifier.height(6.dp))
    }
}

/** What the track's upload says about it: album, release date, views, likes and comments, a spinner while they load. */
@Composable
private fun SongInfoPanel(song: Song) {
    val colors = `in`.melo.ui.glass.meloMenuColors()
    var retry by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    val info by androidx.compose.runtime.produceState<`in`.melo.data.youtube.SongInfo?>(null, song.id, retry) {
        value = null
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { `in`.melo.data.youtube.SongInfoRepository.load(song) }
    }
    val unavailable = stringResource(R.string.song_info_unavailable)
    val loaded = info
    @Composable
    fun row(label: Int, value: String?, waiting: Boolean = loaded == null) = SongInfoRow(stringResource(label), value ?: unavailable.takeIf { !waiting }, colors)
    row(R.string.song_info_album_label, loaded?.album ?: song.album.takeIf(String::isNotBlank))
    row(R.string.song_info_release_date, loaded?.releaseDate ?: loaded?.releaseYear ?: song.year.takeIf { it > 0 }?.toString())
    row(R.string.song_info_views, loaded?.views)
    row(R.string.song_info_likes, loaded?.likes)
    row(R.string.song_info_comments, loaded?.comments)
    if (loaded?.failed == true) {
        androidx.compose.material3.Text(
            stringResource(R.string.song_info_error),
            color = MaterialTheme.colorScheme.error, fontSize = `in`.melo.ui.theme.meloTextSize(12.sp, androidx.compose.material3.MaterialTheme.typography.bodySmall),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
        ActionRow(MeloIcons.Refresh, stringResource(R.string.song_info_retry)) { retry++ }
    }
}

/** Label on the left, value on the right; a small spinner stands in for the value while it loads. */
@Composable
private fun SongInfoRow(label: String, value: String?, colors: `in`.melo.ui.glass.MeloMenuColors) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Text(label, color = colors.secondaryLabel, fontSize = `in`.melo.ui.theme.meloTextSize(15.sp, androidx.compose.material3.MaterialTheme.typography.bodyMedium))
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (value == null) {
                CircularProgressIndicator(Modifier.size(14.dp), color = colors.secondaryLabel, strokeWidth = 1.75.dp)
            } else {
                androidx.compose.material3.Text(value, color = colors.label, fontSize = `in`.melo.ui.theme.meloTextSize(15.sp, androidx.compose.material3.MaterialTheme.typography.bodyMedium), textAlign = androidx.compose.ui.text.style.TextAlign.End, maxLines = 2)
            }
        }
    }
}

/** Hides the artist of [item] from suggestions, or shows them again; nothing for a song whose artist isn't known. */
@Composable
private fun HideArtistRow(item: Music, playerViewModel: PlayerViewModel, onDismiss: () -> Unit) {
    val hidden by `in`.melo.data.HiddenArtists.list.collectAsStateWithLifecycle()
    val hiddenNow = `in`.melo.data.HiddenArtists.hiding(item, hidden)
    val artist = hiddenNow ?: `in`.melo.data.HiddenArtists.leadOf(item) ?: return
    ActionRow(
        icon = if (hiddenNow != null) MeloIcons.Visibility else MeloIcons.VisibilityOff,
        label = stringResource(if (hiddenNow != null) R.string.artist_show_again else R.string.artist_hide),
        reason = artist.name.takeIf { item.kind == MusicKind.Track && it.isNotBlank() },
        tint = if (hiddenNow != null) MaterialTheme.colorScheme.primary else null,
    ) { playerViewModel.toggleHiddenArtist(item); onDismiss() }
}
