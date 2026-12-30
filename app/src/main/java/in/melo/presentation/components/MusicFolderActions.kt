/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.playback.ASK_FIRST_BYTES
import `in`.melo.playback.MusicFolder
import `in`.melo.presentation.brutal.BrutalUndoBar
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.viewmodel.PlayerViewModel
import `in`.melo.ui.glass.MeloAlertDialog
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.isAppleDesign
import `in`.melo.ui.theme.isBrutalDesign
import `in`.melo.utils.formatByteSize
import `in`.melo.utils.formatSongCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** What of [item], a song, an album or a playlist, can be saved to the Music folder; null while none of it is downloaded. */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun rememberMusicFolderOffer(ui: PlayerViewModel, item: Music): MusicFolder.Offer? {
    val app = LocalContext.current.applicationContext
    val offer by produceState<MusicFolder.Offer?>(null, item.id) {
        // The lists change every second while something downloads; what counts is which songs are complete.
        val complete = if (item.kind == MusicKind.Track) ui.downloads.map { if (it[item.id]?.isComplete == true) listOf(item) else emptyList() }
            else ui.downloadCollections.map { all -> all[item.id]?.takeIf { it.completed > 0 }?.let { it.completed to it.collection.tracks } }
                .distinctUntilChanged().map { it?.second.orEmpty() }
        complete.distinctUntilChanged().collect { tracks ->
            value = if (tracks.isEmpty()) null else withContext(Dispatchers.IO) { MusicFolder.offer(app, tracks) }
        }
    }
    return offer
}

/**
 * Starts a save: asks for the storage permission where Android wants one, and says first how much
 * room a large one takes. [onStarted] runs once it is under way, so a menu stays open until then.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun rememberMusicFolderSave(onStarted: () -> Unit = {}): (MusicFolder.Offer, String) -> Unit {
    val context = LocalContext.current
    val started by rememberUpdatedState(onStarted)
    var asked by remember { mutableStateOf<Pair<MusicFolder.Offer, String>?>(null) }
    var weighing by remember { mutableStateOf<Pair<MusicFolder.Offer, String>?>(null) }
    val go: (Pair<MusicFolder.Offer, String>) -> Unit = { (offer, title) -> MusicFolder.save(context, offer.tracks, title); started() }
    val weigh: (Pair<MusicFolder.Offer, String>) -> Unit = {
        if (it.first.count > 1 && it.first.bytes >= ASK_FIRST_BYTES) weighing = it else go(it)
    }
    val permission = rememberMusicFolderPermission { granted -> asked?.let { asked = null; if (granted) weigh(it) } }
    weighing?.let { request ->
        MeloAlertDialog(
            onDismissRequest = { weighing = null },
            title = { Text(stringResource(R.string.music_folder_confirm_title)) },
            text = {
                Text(stringResource(R.string.music_folder_confirm_text, formatSongCount(request.first.count), formatByteSize(request.first.bytes)))
            },
            confirmButton = {
                MeloButton(stringResource(R.string.common_save), onClick = { weighing = null; go(request) }, size = MeloButtonSize.Medium)
            },
            dismissButton = {
                MeloButton(stringResource(R.string.common_cancel), onClick = { weighing = null }, size = MeloButtonSize.Medium, style = MeloButtonStyle.Text)
            },
        )
    }
    return { offer, title ->
        if (MusicFolder.needsPermission(context)) { asked = offer to title; permission() } else weigh(offer to title)
    }
}

/** Asks for the storage permission Android 8 and 9 want; a refusal is met with why it is needed and the way to grant it. */
@Composable
internal fun rememberMusicFolderPermission(onAnswer: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    var refused by remember { mutableStateOf(false) }
    val answer by rememberUpdatedState(onAnswer)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refused = !granted
        answer(granted)
    }
    if (refused) MeloAlertDialog(
        onDismissRequest = { refused = false },
        title = { Text(stringResource(R.string.music_folder_permission_title)) },
        text = { Text(stringResource(R.string.music_folder_permission_text)) },
        confirmButton = {
            MeloButton(stringResource(R.string.music_folder_permission_open), onClick = {
                refused = false
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }, size = MeloButtonSize.Medium)
        },
        dismissButton = {
            MeloButton(stringResource(R.string.common_cancel), onClick = { refused = false }, size = MeloButtonSize.Medium, style = MeloButtonStyle.Text)
        },
    )
    return { launcher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) }
}

/** The menu row of something downloaded. Greyed, with the reason, when its add-on keeps its files. */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun MusicFolderRow(ui: PlayerViewModel, item: Music, onDismiss: () -> Unit) {
    val save = rememberMusicFolderSave(onDismiss)
    val offer = rememberMusicFolderOffer(ui, item) ?: return
    ActionRow(
        MeloIcons.Save, stringResource(R.string.music_folder_save), enabled = !offer.refused,
        reason = if (offer.refused) stringResource(R.string.music_folder_refused) else null,
    ) { save(offer, item.title) }
}

/** What came of a save, in one line. */
@androidx.annotation.OptIn(UnstableApi::class)
private fun MusicFolder.Result.line(context: Context): String = when {
    noSpace -> context.getString(R.string.music_folder_full, saved + already, unsaved.size)
    stopped -> context.getString(R.string.music_folder_stopped, saved + already)
    unsaved.isNotEmpty() -> context.getString(R.string.music_folder_partly, saved + already, unsaved.size)
    saved + already == 1 && title.isNotBlank() -> context.getString(if (saved == 1) R.string.music_folder_saved_one else R.string.music_folder_already_one, title)
    saved == 0 -> context.getString(R.string.music_folder_already_many)
    else -> context.getString(R.string.music_folder_saved_many, formatSongCount(saved))
}

/** Says how a save ended: a passing message when all went well, and one with a way to the list when songs are missing. */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun MusicFolderNotice(onShow: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val host = remember { SnackbarHostState() }
    val show = stringResource(R.string.music_folder_show)
    val open by rememberUpdatedState(onShow)
    LaunchedEffect(host) {
        MusicFolder.finished.collect { result ->
            if (result.unsaved.isEmpty()) Toast.makeText(context, result.line(context), Toast.LENGTH_LONG).show()
            else if (host.showSnackbar(result.line(context), show, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) open()
        }
    }
    SnackbarHost(host, modifier) { data ->
        if (isBrutalDesign()) BrutalUndoBar(data.visuals.message, data::performAction, data::dismiss, NoticeMillis, wraps = true, action = show)
        else MeloSnackbar(data, maxLines = Int.MAX_VALUE)
    }
}

/** How far a save is, with a way to stop it, then the songs that could not be saved and why. Nothing while there is neither. */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun MusicFolderStatus(modifier: Modifier = Modifier) {
    val saving by MusicFolder.saving.collectAsStateWithLifecycle()
    val result by MusicFolder.result.collectAsStateWithLifecycle()
    val now = saving
    val ended = result?.takeIf { it.unsaved.isNotEmpty() || it.untagged > 0 }
    if (now == null && ended == null) return
    MeloCard(modifier.fillMaxWidth(), shape = MeloLayout.PanelShape, color = pageCardColor(MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.fillMaxWidth().padding(MeloLayout.Space4), verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
            if (now != null) {
                val part = { now.done / now.total.coerceAtLeast(1).toFloat() }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.music_folder_saving, now.done + 1, now.total), style = MaterialTheme.typography.titleSmall)
                        Text(now.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                    if (isAppleDesign()) MeloProgressRing(part, Modifier.size(22.dp))
                    MeloIconButton(MeloIcons.Close, stringResource(R.string.music_folder_stop), onClick = MusicFolder::stop)
                }
                if (!isAppleDesign()) MeloProgressBar(Modifier.fillMaxWidth(), part)
            } else if (ended != null) {
                if (ended.unsaved.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.music_folder_unsaved_title), Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.titleSmall)
                        MeloIconButton(MeloIcons.Close, stringResource(R.string.common_close), onClick = MusicFolder::forgetResult)
                    }
                    ended.unsaved.take(MOST_LISTED).forEach { left ->
                        Column {
                            Text(left.track.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(stringResource(left.why.text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (ended.unsaved.size > MOST_LISTED) Text("+${ended.unsaved.size - MOST_LISTED}", style = MaterialTheme.typography.bodyMedium)
                }
                if (ended.untagged > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.music_folder_untagged, ended.untagged), Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (ended.unsaved.isEmpty()) MeloIconButton(MeloIcons.Close, stringResource(R.string.common_close), onClick = MusicFolder::forgetResult)
                }
            }
        }
    }
}

@get:androidx.annotation.OptIn(UnstableApi::class)
internal val MusicFolder.Why.text: Int get() = when (this) {
    MusicFolder.Why.ADDON -> R.string.music_folder_refused
    MusicFolder.Why.NOT_DOWNLOADED -> R.string.music_folder_why_download
    MusicFolder.Why.UNKNOWN_FILE -> R.string.music_folder_why_file
    MusicFolder.Why.NO_SPACE -> R.string.music_folder_why_space
    MusicFolder.Why.FAILED -> R.string.music_folder_why_failed
}

private const val NoticeMillis = 10_000L
private const val MOST_LISTED = 20
