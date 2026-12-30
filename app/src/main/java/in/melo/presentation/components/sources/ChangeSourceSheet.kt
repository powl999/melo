/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components.sources

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.melo.R
import `in`.melo.data.addons.AddonResolver
import `in`.melo.data.model.Song
import `in`.melo.data.model.toMusic
import `in`.melo.data.sources.SourceGroup
import `in`.melo.data.sources.SourcePick
import `in`.melo.data.sources.SourcePicks
import `in`.melo.data.sources.SourceRow
import `in`.melo.data.sources.SourceSearch
import `in`.melo.data.youtube.TrackMatcher
import `in`.melo.playback.AddonPlayback
import `in`.melo.playback.DownloadCenter
import `in`.melo.playback.PickedPlayback
import `in`.melo.playback.SongFirst
import `in`.melo.playback.SourcePreview
import `in`.melo.presentation.brutal.BrutalSources
import `in`.melo.presentation.components.MeloBottomSheet
import `in`.melo.presentation.components.MeloButton
import `in`.melo.presentation.components.MeloButtonSize
import `in`.melo.presentation.components.MeloButtonStyle
import `in`.melo.presentation.material.GoogleSources
import `in`.melo.presentation.viewmodel.PlayerViewModel
import `in`.melo.together.Together
import `in`.melo.ui.glass.MeloAlertDialog
import `in`.melo.ui.theme.isAppleDesign
import `in`.melo.ui.theme.isBrutalDesign
import `in`.melo.ui.theme.isMaterialDesign
import `in`.melo.utils.formatDuration
import kotlinx.coroutines.delay

/** Everything the page shows and does, for each look to lay out its own way. */
internal class SourcePage(
    val song: Song,
    val query: String,
    val onQuery: (String) -> Unit,
    val onSearch: () -> Unit,
    val pick: SourcePick?,
    val groups: List<SourceGroup>,
    val preview: SourcePreview.State?,
    /** The copy being heard now, when this is the song playing and its copy is known. */
    val playing: SourcePick?,
    val musicPlays: Boolean,
    /** The song's download is another copy than the one it plays from. */
    val canReplace: Boolean,
    val isReplacing: Boolean,
    val inRoom: Boolean,
    val onAutomatic: () -> Unit,
    val onPreview: (SourceRow) -> Unit,
    val onUse: (SourceRow) -> Unit,
    val onRetry: (SourceGroup) -> Unit,
    val onReplace: () -> Unit,
) {
    fun isChosen(row: SourceRow) = row.pick.isSameCopy(pick)
    fun isPlaying(row: SourceRow) = row.pick.isSameCopy(playing)
    fun phaseOf(row: SourceRow): SourcePreview.Phase? = preview?.takeIf { row.pick.isSameCopy(it.pick) }?.phase
}

/** A row's second line: who, how long and how good, as far as the source says. */
@Composable
internal fun sourceDetails(row: SourceRow): String {
    val quality = when (row.quality) {
        SourceRow.Quality.HI_RES -> stringResource(R.string.quality_hi_res_lossless)
        SourceRow.Quality.LOSSLESS -> stringResource(R.string.quality_lossless)
        null -> row.kbps?.let { "$it kbps" }
    }
    val video = if (row.isVideo) stringResource(R.string.search_result_video) else null
    return listOfNotNull(row.pick.artist.ifBlank { null }, row.pick.durationSec?.let { formatDuration(it * 1000L) }, quality, video).joinToString(" · ")
}

/** The current pick in one line: its title, length and source. */
internal fun pickLine(pick: SourcePick): String =
    listOfNotNull(pick.title.ifBlank { null }, pick.artist.ifBlank { null }, pick.durationSec?.let { formatDuration(it * 1000L) }).joinToString(" · ")

@Composable
internal fun previewLabel(phase: SourcePreview.Phase?): String? = when (phase) {
    SourcePreview.Phase.LOADING -> stringResource(R.string.source_preview_loading)
    SourcePreview.Phase.PLAYING -> stringResource(R.string.source_preview_playing)
    SourcePreview.Phase.FAILED -> stringResource(R.string.source_preview_failed)
    null -> null
}

/** The copy [songId] is heard from, as far as it is known. */
private fun heardCopy(songId: String): SourcePick? {
    PickedPlayback.heard(songId)?.let { return it }
    AddonPlayback.served[songId]?.let { return SourcePick(it.addonId, it.trackId, "", "", null) }
    val heard = SongFirst.heardId(songId)
    val video = if (heard.startsWith("ytm:track:")) heard.removePrefix("ytm:track:") else TrackMatcher.known(heard)
    return video?.ifBlank { null }?.let { SourcePick(SourcePick.YOUTUBE, it, "", "", null) }
}

private fun saved(context: Context, song: Song, pick: SourcePick?): String =
    if (pick == null) context.getString(R.string.source_cleared, song.title)
    else context.getString(R.string.source_saved, song.title, pick.sourceName.ifBlank { pick.sourceId })

/** Lets the listener choose which copy of [song] plays, now and from then on. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangeSourceSheet(song: Song, ui: PlayerViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val search = remember(song.id) { SourceSearch(scope) }
    val previewer = remember(song.id) { SourcePreview(context, scope) }
    val groups by search.groups.collectAsStateWithLifecycle()
    val preview by previewer.state.collectAsStateWithLifecycle()
    val picks by SourcePicks.picks.collectAsStateWithLifecycle()
    val player by ui.stablePlayerState.collectAsStateWithLifecycle()
    val replacing by DownloadCenter.replacing.collectAsStateWithLifecycle()
    val downloads by DownloadCenter.downloads.collectAsStateWithLifecycle()
    val room by Together.state.collectAsStateWithLifecycle()
    val pick = picks[song.id]
    var query by rememberSaveable(song.id) {
        val tags = `in`.melo.data.trackTags(song.toMusic().subtitle, song.album)
        mutableStateOf("${song.title} ${`in`.melo.data.ArtistCredits.primary(tags.artist)}".trim())
    }
    /** The music was playing when a preview took over, so it goes on afterwards. */
    var resumes by remember { mutableStateOf(false) }
    var asksToReplace by remember { mutableStateOf(false) }
    LaunchedEffect(song.id) { AddonResolver.init(context); search.search(query) }

    fun musicWanted() = ui.stablePlayerState.value.playWhenReady
    fun endPreview(resume: Boolean) {
        previewer.stop()
        if (resume && resumes && !musicWanted()) ui.playPause()
        resumes = false
    }
    // A preview that ended by itself hands back to the music as well.
    LaunchedEffect(preview == null || preview?.phase == SourcePreview.Phase.FAILED) {
        if (preview == null || preview?.phase == SourcePreview.Phase.FAILED) { if (resumes) { if (!musicWanted()) ui.playPause(); resumes = false } }
    }
    // The music was started again from outside the page: it wins.
    LaunchedEffect(player.isPlaying) {
        if (player.isPlaying && preview != null) { delay(PAUSE_SETTLE_MS); if (musicWanted()) { resumes = false; previewer.stop() } }
    }
    DisposableEffect(previewer) { onDispose { endPreview(resume = true) } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { endPreview(resume = true) }

    // Which copy plays settles a moment after the song starts, and nothing announces it.
    var playing by remember { mutableStateOf<SourcePick?>(null) }
    val isCurrent = player.currentSong?.id == song.id
    LaunchedEffect(isCurrent) { while (true) { playing = if (isCurrent) heardCopy(song.id) else null; delay(HEARD_EVERY_MS) } }

    val outdated = remember(pick, replacing, downloads[song.id]?.completedAtMs) { DownloadCenter.isOutdated(context, song.id) }
    val allowed = pick == null || pick.isYouTube || AddonResolver.allowsDownloads(pick.sourceId)

    fun choose(next: SourcePick?) {
        endPreview(resume = true)
        SourcePicks.choose(song.id, next)
        ui.sendToast(saved(context, song, next))
        val keeps = next == null || next.isYouTube || AddonResolver.allowsDownloads(next.sourceId)
        if (keeps && DownloadCenter.isOutdated(context, song.id)) asksToReplace = true else onDismiss()
    }

    val page = SourcePage(
        song = song, query = query, onQuery = { query = it }, onSearch = { keyboard?.hide(); endPreview(resume = true); search.search(query) },
        pick = pick, groups = groups, preview = preview, playing = playing, musicPlays = player.isPlaying,
        canReplace = outdated && allowed && song.id !in replacing, isReplacing = song.id in replacing, inRoom = room.inRoom,
        onAutomatic = { if (pick != null) choose(null) },
        onPreview = { row ->
            if (preview?.pick?.isSameCopy(row.pick) == true && preview?.phase != SourcePreview.Phase.FAILED) endPreview(resume = true)
            else {
                if (musicWanted()) { resumes = true; ui.playPause() }
                previewer.play(row.pick)
            }
        },
        onUse = { row -> if (row.pick.isSameCopy(pick)) onDismiss() else choose(row.pick) },
        onRetry = { search.retry(it.id) },
        onReplace = { DownloadCenter.replace(context, song.id) },
    )
    MeloBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        // Rows arrive one source after another, so the page keeps one height rather than jumping.
        val height = `in`.melo.sharedui.adaptive.currentWindowLayout.height * 0.88f
        val room = Modifier.fillMaxWidth().heightIn(min = height, max = height)
        when {
            isMaterialDesign() -> GoogleSources(page, room)
            isBrutalDesign() -> BrutalSources(page, room)
            isAppleDesign() -> AppleSources(page, room)
            else -> MeloSources(page, room)
        }
    }
    if (asksToReplace) MeloAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.source_replace_title)) },
        text = { Text(stringResource(R.string.source_replace_text)) },
        confirmButton = {
            MeloButton(stringResource(R.string.source_replace), { DownloadCenter.replace(context, song.id); onDismiss() },
                size = MeloButtonSize.Medium, style = MeloButtonStyle.Text)
        },
        dismissButton = {
            MeloButton(stringResource(R.string.source_replace_not), onDismiss, size = MeloButtonSize.Medium, style = MeloButtonStyle.Text)
        },
    )
}

private const val HEARD_EVERY_MS = 1_000L
private const val PAUSE_SETTLE_MS = 700L
