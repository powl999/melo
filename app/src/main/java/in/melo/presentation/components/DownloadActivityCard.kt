/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.playback.DownloadActivity
import `in`.melo.playback.MusicFolder
import `in`.melo.playback.downloadActivity
import `in`.melo.presentation.brutal.Brutal
import `in`.melo.presentation.brutal.ruleBelow
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.material.GoogleTokens
import `in`.melo.presentation.viewmodel.PlayerViewModel
import `in`.melo.ui.glass.MeloAlertDialog
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.isAppleDesign
import `in`.melo.ui.theme.isBrutalDesign
import `in`.melo.ui.theme.isMaterialDesign
import `in`.melo.ui.theme.separator
import `in`.melo.utils.formatSongCount

/** What downloads now and what did not finish, kept up to date. */
@Composable
internal fun rememberDownloadActivity(ui: PlayerViewModel): DownloadActivity {
    val collections by ui.downloadCollections.collectAsStateWithLifecycle()
    val downloads by ui.downloads.collectAsStateWithLifecycle()
    val preparing by ui.preparingDownloads.collectAsStateWithLifecycle()
    return remember(collections, downloads, preparing) { downloadActivity(collections.values, downloads, preparing) }
}

/** Whether a save to the Music folder is going on, or ended with something to say. */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun musicFolderSpeaks(): Boolean {
    val saving by MusicFolder.saving.collectAsStateWithLifecycle()
    val result by MusicFolder.result.collectAsStateWithLifecycle()
    return saving != null || result?.let { it.unsaved.isNotEmpty() || it.untagged > 0 } == true
}

/**
 * All that is going on with downloads, on top of the Downloaded page: what is being fetched, what
 * did not finish, and what is being copied to the Music folder. Nothing while there is none of it.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun DownloadActivityCard(ui: PlayerViewModel, activity: DownloadActivity, modifier: Modifier = Modifier) {
    val saving by MusicFolder.saving.collectAsStateWithLifecycle()
    val result by MusicFolder.result.collectAsStateWithLifecycle()
    val ended = result?.takeIf { saving == null && (it.unsaved.isNotEmpty() || it.untagged > 0) }
    var open by rememberSaveable { mutableStateOf(false) }
    var openFailed by rememberSaveable { mutableStateOf(false) }
    var openUnsaved by rememberSaveable { mutableStateOf(false) }
    var asking by remember { mutableStateOf<List<DownloadActivity.Running>?>(null) }
    if (activity.isEmpty && saving == null && ended == null) return
    ActivityFrame(modifier.animateContentSize()) {
        if (activity.running.isNotEmpty()) {
            Downloading(activity, open) { open = !open }
            if (open) {
                activity.running.forEach { going ->
                    RunningRow(going, activity.waiting) {
                        // A song goes at once; a list that has songs already says first what becomes of them.
                        if (going.item.kind == MusicKind.Track || going.completed == 0) ui.removeDownloads(going.item) else asking = listOf(going)
                    }
                }
                if (activity.running.size > 1) Part {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        MeloButton(stringResource(R.string.downloads_cancel_all), { asking = activity.running }, Modifier.padding(horizontal = 6.dp),
                            size = MeloButtonSize.Medium, style = MeloButtonStyle.Text, contentColor = LocalContentColor.current)
                    }
                }
            }
        }
        if (activity.failed.isNotEmpty()) {
            val many = activity.failed.size > 1
            val listed = many && (openFailed || activity.failed.size <= SHORT_LIST)
            ActionLine(
                MeloIcons.ErrorOutline, pluralStringResource(R.plurals.downloads_failed, activity.failed.size, activity.failed.size),
                when {
                    listed -> stringResource(R.string.downloads_failed_hint)
                    many -> activity.failed.joinToString(", ") { it.track.title }
                    else -> activity.failed[0].track.title
                },
                stringResource(if (many) R.string.downloads_retry_all else R.string.downloads_retry), { ui.retryDownloads(activity.toRetry) },
                onClick = if (activity.failed.size > SHORT_LIST) ({ openFailed = !openFailed }) else null,
            )
            if (listed) activity.failed.forEach { lost ->
                SongLine(lost.track, lost.track.subtitle, stringResource(R.string.downloads_give_up, lost.track.title)) { ui.giveUpDownload(lost.track) }
            }
        }
        saving?.let { now ->
            TextLine(
                stringResource(R.string.music_folder_saving, now.done + 1, now.total), now.title,
                lead = { if (isAppleDesign()) MeloProgressRing({ now.done / now.total.coerceAtLeast(1).toFloat() }, Modifier.size(26.dp)) else LeadIcon(MeloIcons.Storage) },
                end = { MeloRowIconButton(MusicFolder::stop) { Icon(MeloIcons.Close, stringResource(R.string.music_folder_stop)) } },
            )
        }
        if (ended != null) {
            val lost = ended.unsaved
            val close: @Composable () -> Unit = { MeloRowIconButton(MusicFolder::forgetResult) { Icon(MeloIcons.Close, stringResource(R.string.common_close)) } }
            if (lost.isNotEmpty()) {
                TextLine(stringResource(R.string.music_folder_unsaved_title), formatSongCount(lost.size), lead = { LeadIcon(MeloIcons.ErrorOutline) }, end = close, titleLines = 3)
                (if (openUnsaved) lost else lost.take(SHORT_LIST)).forEach { SongLine(it.track, stringResource(it.why.text)) }
                if (!openUnsaved && lost.size > SHORT_LIST) Part(onClick = { openUnsaved = true }) {
                    Text(stringResource(R.string.downloads_show_all, lost.size), Modifier.padding(horizontal = 16.dp, vertical = 14.dp), style = MaterialTheme.typography.labelLarge)
                }
            }
            if (ended.untagged > 0) Part {
                Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.music_folder_untagged, ended.untagged), Modifier.weight(1f).padding(vertical = 12.dp),
                        style = MaterialTheme.typography.bodySmall, color = secondInk())
                    if (lost.isEmpty()) close()
                }
            }
        }
    }
    asking?.let { these ->
        CancelDownloadsDialog(these, onDismiss = { asking = null }) {
            asking = null
            these.forEach { ui.removeDownloads(it.item) }
        }
    }
}

/** Asks before downloads are called off, and says that finished songs stay. */
@Composable
private fun CancelDownloadsDialog(these: List<DownloadActivity.Running>, onDismiss: () -> Unit, onCancel: () -> Unit) = MeloAlertDialog(
    onDismissRequest = onDismiss,
    title = {
        Text(if (these.size == 1) stringResource(R.string.downloads_cancel_one_title, these[0].item.title) else stringResource(R.string.downloads_cancel_all_title))
    },
    text = { Text(stringResource(R.string.downloads_cancel_text)) },
    confirmButton = { MeloButton(stringResource(R.string.downloads_cancel_confirm), onCancel, size = MeloButtonSize.Medium, containerColor = `in`.melo.ui.theme.meloDestructiveColor, contentColor = `in`.melo.ui.theme.meloOnStatusColor) },
    dismissButton = { MeloButton(stringResource(R.string.downloads_keep), onDismiss, size = MeloButtonSize.Medium, style = MeloButtonStyle.Text) },
)

/** The sum of everything downloading. A tap opens the list of it. */
@Composable
private fun Downloading(activity: DownloadActivity, open: Boolean, onToggle: () -> Unit) {
    val count = activity.running.size
    val part = { activity.percent / 100f }
    val state = stringResource(if (open) R.string.downloads_list_open else R.string.downloads_list_closed)
    Part(onClick = onToggle, state = state) {
        LineContent(
            if (activity.waiting) stringResource(R.string.download_waiting_network) else pluralStringResource(R.plurals.downloads_running, count, count),
            when {
                activity.waiting -> pluralStringResource(R.plurals.downloads_waiting, count, count)
                activity.running.all { it.total == 0 } -> stringResource(R.string.download_preparing)
                else -> stringResource(R.string.downloads_percent_eta, activity.percent, etaText(activity.remainingSeconds))
            },
            lead = {
                if (activity.waiting) LeadIcon(MeloIcons.CloudOff)
                else if (isAppleDesign()) MeloProgressRing(part, Modifier.size(28.dp))
                else LeadIcon(MeloIcons.Download)
            },
            end = { Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { Icon(if (open) MeloIcons.KeyboardArrowUp else MeloIcons.KeyboardArrowDown, contentDescription = null, Modifier.size(22.dp)) } },
            subtitleLines = 2,
        )
        if (!activity.waiting && !isAppleDesign()) MeloProgressBar(
            Modifier.fillMaxWidth().padding(horizontal = if (isBrutalDesign()) 0.dp else 16.dp).padding(bottom = if (isBrutalDesign()) 0.dp else 12.dp), part,
        )
    }
}

@Composable
private fun etaText(seconds: Long?): String = when {
    seconds == null -> stringResource(R.string.download_eta_calculating)
    seconds < 60 -> stringResource(R.string.download_eta_seconds, seconds)
    else -> stringResource(R.string.download_eta_minutes, (seconds + 59) / 60)
}

/** One request of the open list, with a button that calls it off. */
@Composable
private fun RunningRow(going: DownloadActivity.Running, waiting: Boolean, onCancel: () -> Unit) = Part {
    LineContent(
        going.item.title,
        when {
            going.total == 0 -> stringResource(R.string.download_preparing)
            going.item.kind == MusicKind.Track -> stringResource(R.string.downloads_percent, going.percent)
            else -> stringResource(R.string.downloads_songs_of, going.completed, formatSongCount(going.total))
        },
        lead = {
            if (going.total == 0 && !waiting) MeloSpinner(Modifier.size(26.dp))
            else MeloProgressRing({ going.percent / 100f }, Modifier.size(30.dp), strokeWidth = 3.dp)
        },
        end = { MeloRowIconButton(onCancel) { Icon(MeloIcons.Close, stringResource(R.string.downloads_cancel_named, going.item.title)) } },
    )
}

// The card's own building blocks, each in every look ----------------------------------------------

private const val SHORT_LIST = 3

/** What holds the parts: a card in Melo's look, plain rows between two lines in Apple's, joined tones in Google's, a ruled strip in Neo-Brutalism's. */
@Composable
private fun ActivityFrame(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    when {
        isBrutalDesign() -> Column(modifier.fillMaxWidth(), content = content)
        isMaterialDesign() -> CompositionLocalProvider(LocalContentColor provides scheme.onSecondaryContainer) {
            Column(modifier.fillMaxWidth().padding(horizontal = GoogleTokens.Edge, vertical = 8.dp).clip(GoogleTokens.Group), verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
        }
        isAppleDesign() -> Column(modifier.fillMaxWidth()) { content(); Hairline() }
        else -> Column(
            modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(MeloLayout.PanelShape)
                .background(pageCardColor(scheme.surfaceContainer)).border(MeloLayout.Hairline, scheme.onSurface.copy(alpha = 0.16f), MeloLayout.PanelShape),
            content = content,
        )
    }
}

@Composable
private fun Hairline() = Box(Modifier.fillMaxWidth().height(MeloLayout.Hairline).background(MaterialTheme.colorScheme.separator))

@Composable
private fun secondInk() = if (isMaterialDesign()) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant

/** One part of the card. */
@Composable
private fun Part(onClick: (() -> Unit)? = null, state: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val ground = when {
        isBrutalDesign() -> Modifier.background(Brutal.cell).ruleBelow()
        isMaterialDesign() -> Modifier.background(MaterialTheme.colorScheme.secondaryContainer)
        else -> Modifier
    }
    Column(
        Modifier.fillMaxWidth().then(ground).then(
            if (onClick == null) Modifier
            else Modifier.clickable(role = Role.Button, onClick = onClick).then(if (state == null) Modifier else Modifier.semantics { stateDescription = state }),
        ),
    ) {
        // Over the first part it falls on the card's own edge.
        if (!isBrutalDesign() && !isMaterialDesign()) Hairline()
        content()
    }
}

@Composable
private fun LeadIcon(icon: ImageVector) = Icon(icon, contentDescription = null, Modifier.size(24.dp))

/** A line of the card: a mark, two lines of text and something at the end. With large text the mark leaves its room to the words. */
@Composable
private fun LineContent(
    title: String, subtitle: String, lead: @Composable () -> Unit, end: @Composable () -> Unit = {}, titleLines: Int = 2, subtitleLines: Int = 1,
) = Row(
    Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    if (!largeText()) Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { lead() }
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = titleLines, overflow = TextOverflow.Ellipsis)
        if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = secondInk(), maxLines = subtitleLines, overflow = TextOverflow.Ellipsis)
    }
    end()
}

@Composable
private fun largeText() = LocalDensity.current.fontScale >= 1.3f

@Composable
private fun TextLine(title: String, subtitle: String, lead: @Composable () -> Unit, end: @Composable () -> Unit, titleLines: Int = 2) =
    Part { LineContent(title, subtitle, lead, end, titleLines) }

/** A line with one thing to do about it, whose button takes a row of its own when the text is large. */
@Composable
private fun ActionLine(icon: ImageVector, title: String, subtitle: String, action: String, onAction: () -> Unit, onClick: (() -> Unit)?) = Part(onClick) {
    val button: @Composable (Modifier) -> Unit = {
        MeloButton(action, onAction, it, size = MeloButtonSize.Medium, style = if (isAppleDesign()) MeloButtonStyle.Text else MeloButtonStyle.Primary)
    }
    LineContent(title, subtitle, { LeadIcon(icon) }, end = { if (!largeText()) button(Modifier.padding(end = if (isAppleDesign()) 0.dp else 8.dp)) }, subtitleLines = 2)
    if (largeText()) button(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp))
}

/** A song that did not make it: its cover, its name and why or whose. */
@Composable
private fun SongLine(track: Music, subtitle: String, closes: String? = null, onClose: () -> Unit = {}) = Part {
    LineContent(
        track.title, subtitle,
        lead = {
            SmartImage(track.imageUrl, contentDescription = null, targetSize = SmartImageListTargetSize,
                shape = if (isMaterialDesign()) GoogleTokens.Cover else MeloLayout.ArtworkShape, modifier = Modifier.size(36.dp))
        },
        end = { if (closes != null) MeloRowIconButton(onClose) { Icon(MeloIcons.Close, closes) } },
        titleLines = 1,
    )
}
