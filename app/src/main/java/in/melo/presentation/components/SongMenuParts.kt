/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.playback.failedCount
import `in`.melo.playback.isRunning
import `in`.melo.presentation.brutal.BrutalFill
import `in`.melo.presentation.brutal.BrutalQuickAction
import `in`.melo.presentation.brutal.BrutalQuickActions
import `in`.melo.presentation.brutal.BrutalSheetHeader
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.material.GoogleQuickAction
import `in`.melo.presentation.material.GoogleQuickActions
import `in`.melo.presentation.material.GoogleSheetHeader
import `in`.melo.presentation.material.GoogleTokens
import `in`.melo.presentation.utils.LocalReducedMotion
import `in`.melo.presentation.viewmodel.PlayerViewModel
import `in`.melo.sharedui.components.HeldItem
import `in`.melo.ui.glass.MeloAlertDialog
import `in`.melo.ui.glass.MeloHeldMenu
import `in`.melo.ui.glass.MeloMenuPopover
import `in`.melo.ui.glass.meloMenuColors
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.MeloMotion
import `in`.melo.ui.theme.artworkOutline
import `in`.melo.ui.theme.isAppleDesign
import `in`.melo.ui.theme.isBrutalDesign
import `in`.melo.ui.theme.isMaterialDesign
import `in`.melo.ui.theme.separator

/** Where a menu's rows are: first the menu itself, then the pages opened from it, the last one on screen. */
internal class MenuTrail(private val pages: () -> List<Int>, private val go: (List<Int>) -> Unit) {
    val shown: List<Int> get() = pages()
    fun open(page: Int) = go(pages() + page)
    fun back() = go(pages().dropLast(1))
}

/** Kept when the phone is turned, so the page that was open stays open. */
@Composable
internal fun rememberMenuTrail(): MenuTrail {
    var pages by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(ArrayList<Int>()) }
    return remember { MenuTrail({ pages }, { pages = ArrayList(it) }) }
}

/** The menu's own rows. */
internal const val MENU_ROWS = 0

/**
 * What a menu stands in: under the tile that was [held], hung off the button that opened it, or a
 * sheet. [content] is one page of it; a page opened from another slides in beside it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MenuFrame(
    trail: MenuTrail,
    held: HeldItem?,
    popover: Boolean,
    onDismiss: () -> Unit,
    onPreviewClick: () -> Unit,
    content: @Composable ColumnScope.(page: Int) -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val pages: @Composable () -> Unit = {
        AnimatedContent(
            targetState = trail.shown,
            transitionSpec = {
                if (reducedMotion) return@AnimatedContent (fadeIn(snap()) togetherWith fadeOut(snap())).using(SizeTransform(clip = true) { _, _ -> snap() })
                val slide = spring<IntOffset>(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)
                val from = if (targetState.size > initialState.size) 1 else -1
                (slideInHorizontally(slide) { it * from } + fadeIn(tween(MeloMotion.Fast)))
                    .togetherWith(slideOutHorizontally(slide) { -it * from / 3 } + fadeOut(tween(MeloMotion.Fast)))
                    .using(SizeTransform(clip = true) { _, _ -> spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow) })
            },
            contentAlignment = Alignment.TopStart,
            label = "menuPage",
        ) { shown -> Column(Modifier.fillMaxWidth()) { content(shown.lastOrNull() ?: MENU_ROWS) } }
    }
    when {
        // A tap on the lifted tile does what a tap on the tile itself would have.
        held != null -> CompositionLocalProvider(LocalMenuRows provides true) {
            MeloHeldMenu(held, onDismiss = onDismiss, onPreviewClick = onPreviewClick) { pages() }
        }
        popover -> CompositionLocalProvider(LocalMenuRows provides true) {
            MeloMenuPopover(expanded = true, onDismiss = onDismiss, width = PopoverWidth) { pages() }
        }
        else -> MeloBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.fillMaxWidth().belowStatusBar().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = if (isBrutalDesign()) 0.dp else 16.dp)) { pages() }
        }
    }
}

private val PopoverWidth = 288.dp

/** One of the buttons at the top of a menu. */
internal class MenuButton(
    val icon: ImageVector,
    val label: String,
    /** Filled in: what it does is already so. */
    val active: Boolean = false,
    /** How far something it started is, from 0 to 1. */
    val part: Float? = null,
    /** What a screen reader says for it, when that is more than its label. */
    val spoken: String? = null,
    /** Neo-Brutalism's yellow. */
    val play: Boolean = false,
    val onClick: () -> Unit,
)

/** What the menu is about: its cover, name and line; what each look keeps beside them is given to it. */
@Composable
internal fun MenuHeader(
    artwork: String?,
    title: String,
    subtitle: String,
    round: Boolean = false,
    /** Plays what the menu is about when its cover is tapped, in Melo's and Apple's looks. */
    onPlay: (() -> Unit)? = null,
    /** Stands at the end in Melo's and Apple's looks. */
    onShare: (() -> Unit)? = null,
    liked: Boolean = false,
    /** Stands at the end in Google's and Neo-Brutalism's looks. */
    onLike: (() -> Unit)? = null,
) {
    if (isBrutalDesign()) {
        BrutalSheetHeader(artwork, title, subtitle, liked, onLike, circle = round)
        return
    }
    if (isMaterialDesign()) {
        GoogleSheetHeader(artwork, title, subtitle, liked, onLike, shape = if (round) CircleShape else GoogleTokens.Tile)
        return
    }
    val shape: Shape = if (round) CircleShape else MeloLayout.ArtworkShape
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val spoken = stringResource(R.string.menu_play_named, title)
        Box(
            Modifier.size(56.dp).clip(shape)
                .then(if (onPlay == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onPlay).semantics { contentDescription = spoken }),
            contentAlignment = Alignment.Center,
        ) {
            SmartImage(artwork, contentDescription = null, shape = shape, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().artworkOutline(shape))
            if (onPlay != null) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                Icon(MeloIcons.PlayArrow, contentDescription = null, Modifier.size(24.dp), tint = Color.White)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onShare != null) Box(
            Modifier.size(48.dp).clip(CircleShape)
                .then(if (isAppleDesign()) Modifier else Modifier.background(colors.onSurface.copy(alpha = TileFill)))
                .clickable(role = Role.Button, onClick = onShare),
            contentAlignment = Alignment.Center,
        ) { Icon(MeloIcons.Share, stringResource(R.string.detail_share), Modifier.size(20.dp), tint = if (isAppleDesign()) colors.primary else colors.onSurface) }
    }
}

/**
 * The actions a menu is mostly opened for, side by side. Melo's are glass tiles, Apple's circles
 * over their names, Google's one joined group and Neo-Brutalism's ruled cells. [paired], or with
 * large text, Melo's and Apple's stand two by two with the name beside the symbol.
 */
@Composable
internal fun MenuButtons(buttons: List<MenuButton>, paired: Boolean = false) {
    if (buttons.isEmpty()) return
    if (isBrutalDesign()) {
        BrutalQuickActions(buttons.map { BrutalQuickAction(it.icon, it.label, if (it.play) BrutalFill.PLAY else BrutalFill.CELL, onClick = it.onClick) })
        return
    }
    if (isMaterialDesign()) {
        GoogleQuickActions(buttons.map { GoogleQuickAction(it.icon, it.label, it.onClick) })
        ActionGroupSeparator()
        return
    }
    val twoByTwo = paired || LocalDensity.current.fontScale >= 1.3f
    val gap = if (isAppleDesign() && !twoByTwo) 0.dp else 8.dp
    Column(
        Modifier.fillMaxWidth().padding(horizontal = if (LocalMenuRows.current) 10.dp else 16.dp).padding(top = 4.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        (if (twoByTwo) buttons.chunked(2) else listOf(buttons)).forEach { line ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
                line.forEach { button ->
                    val at = Modifier.weight(1f).fillMaxHeight()
                    if (isAppleDesign() && !twoByTwo) CircleButton(button, at) else TileButton(button, twoByTwo, at)
                }
            }
        }
    }
}

/** How strong a menu button's own fill is over the menu. */
private const val TileFill = 0.09f

@Composable
private fun ButtonName(button: MenuButton, color: Color, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Center) {
    val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
    Text(
        button.label, modifier, style = style, color = color, textAlign = align, maxLines = 1, overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(style.fontSize * 0.75f, style.fontSize, style.fontSize * 0.05f),
    )
}

@Composable
private fun TileButton(button: MenuButton, wide: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val apple = isAppleDesign()
    val shape = `in`.melo.ui.theme.meloRounded(16.dp)
    val fill = when {
        button.active -> if (apple) colors.primary else colors.onSurface
        apple -> colors.primary.copy(alpha = 0.14f)
        else -> colors.onSurface.copy(alpha = TileFill)
    }
    val ink = if (button.active) (if (apple) colors.onPrimary else colors.surface) else colors.onSurface
    val sign = if (apple && !button.active) colors.primary else ink
    val spoken = button.spoken
    val at = modifier.clip(shape).background(fill)
        .then(if (apple || button.active) Modifier else Modifier.border(MeloLayout.Hairline, colors.separator, shape))
        .clickable(role = Role.Button, onClick = button.onClick)
        .then(if (spoken != null) Modifier.semantics { contentDescription = spoken } else Modifier)
        .drawWithContent {
            drawContent()
            button.part?.let { drawRect(sign, Offset(0f, size.height - 3.dp.toPx()), Size(size.width * it.coerceIn(0f, 1f), 3.dp.toPx())) }
        }
    if (wide) Row(at.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(button.icon, contentDescription = null, Modifier.size(20.dp), tint = sign)
        ButtonName(button, ink, Modifier.weight(1f), TextAlign.Start)
    } else Column(at.heightIn(min = 64.dp).padding(horizontal = 4.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
        Icon(button.icon, contentDescription = null, Modifier.size(21.dp), tint = sign)
        ButtonName(button, ink)
    }
}

@Composable
private fun CircleButton(button: MenuButton, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val spoken = button.spoken
    Column(
        modifier.clip(MeloLayout.ArtworkShape).clickable(role = Role.Button, onClick = button.onClick)
            .then(if (spoken != null) Modifier.semantics { contentDescription = spoken } else Modifier)
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val ink = if (button.active) colors.onPrimary else colors.primary
        Box(
            Modifier.size(48.dp).background(if (button.active) colors.primary else colors.primary.copy(alpha = 0.14f), CircleShape).drawWithContent {
                drawContent()
                val line = 3.dp.toPx()
                button.part?.let { drawArc(ink, -90f, 360f * it.coerceIn(0f, 1f), false, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), style = Stroke(line)) }
            },
            contentAlignment = Alignment.Center,
        ) { Icon(button.icon, contentDescription = null, Modifier.size(21.dp), tint = ink) }
        ButtonName(button, if (LocalMenuRows.current) meloMenuColors().label else colors.onSurface)
    }
}

/** Two short rows in the place of one, in Google's and Neo-Brutalism's looks. */
@Composable
internal fun HalfRows(first: @Composable () -> Unit, second: @Composable () -> Unit) {
    val brutal = isBrutalDesign()
    val line = if (brutal) `in`.melo.presentation.brutal.Brutal.ink else Color.Transparent
    Row(
        Modifier.fillMaxWidth().drawWithContent {
            drawContent()
            if (brutal) drawRect(line, Offset(size.width / 2 - 1.dp.toPx(), 0f), Size(2.dp.toPx(), size.height))
        },
        horizontalArrangement = Arrangement.spacedBy(if (brutal) 0.dp else `in`.melo.sharedui.components.SEGMENT_ROW_GAP),
    ) {
        Box(Modifier.weight(1f)) { first() }
        Box(Modifier.weight(1f)) { second() }
    }
}

/** The name of a group of rows on a menu's page. */
@Composable
internal fun MenuHeading(text: String) {
    if (isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalGroupStrip(text)
        return
    }
    val quiet = if (LocalMenuRows.current) meloMenuColors().secondaryLabel else MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        text, Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 10.dp, bottom = 6.dp).semantics { heading() },
        style = MaterialTheme.typography.labelLarge, color = if (isMaterialDesign()) MaterialTheme.colorScheme.primary else quiet,
    )
}

/** How keeping something offline stands, as its button and its row in a menu say it. */
internal enum class KeptState { NOT, PREPARING, RUNNING, FAILED, DONE }

internal fun keptState(preparing: Boolean, entry: `in`.melo.playback.CollectionProgress?, running: Boolean, failed: Int): KeptState = when {
    entry?.isComplete == true -> KeptState.DONE
    preparing -> KeptState.PREPARING
    entry == null -> KeptState.NOT
    running -> KeptState.RUNNING
    failed > 0 || entry.failed -> KeptState.FAILED
    else -> KeptState.RUNNING
}

/** Keeping [item] offline: how it stands and what a tap does about it. Calling it off and removing it ask first. */
internal class KeepOffline(val state: KeptState, val percent: Int, val onClick: () -> Unit) {
    @Composable
    fun button(): MenuButton = when (state) {
        KeptState.NOT -> MenuButton(MeloIcons.Download, stringResource(R.string.download_action), onClick = onClick)
        KeptState.PREPARING -> MenuButton(MeloIcons.Download, stringResource(R.string.menu_download_preparing), spoken = stringResource(R.string.download_cancel), onClick = onClick)
        KeptState.RUNNING -> MenuButton(
            MeloIcons.Close, stringResource(R.string.downloads_percent, percent), part = percent / 100f,
            spoken = stringResource(R.string.download_progress, percent) + ". " + stringResource(R.string.download_cancel), onClick = onClick,
        )
        KeptState.FAILED -> MenuButton(MeloIcons.Refresh, stringResource(R.string.menu_download_again), onClick = onClick)
        KeptState.DONE -> MenuButton(MeloIcons.Check, stringResource(R.string.menu_downloaded), spoken = stringResource(R.string.menu_downloaded) + ". " + stringResource(R.string.download_remove), onClick = onClick)
    }

    @Composable
    fun row() = when (state) {
        KeptState.NOT -> ActionRow(MeloIcons.Download, stringResource(R.string.download_action), onClick = onClick)
        KeptState.PREPARING -> ActionRow(MeloIcons.Close, stringResource(R.string.download_cancel), reason = stringResource(R.string.download_preparing), onClick = onClick)
        KeptState.RUNNING -> ActionRow(MeloIcons.Close, stringResource(R.string.download_cancel), value = stringResource(R.string.downloads_percent, percent), onClick = onClick)
        KeptState.FAILED -> ActionRow(MeloIcons.Refresh, stringResource(R.string.menu_download_again), reason = stringResource(R.string.menu_download_failed), onClick = onClick)
        KeptState.DONE -> ActionRow(MeloIcons.DownloadDone, stringResource(R.string.download_remove), onClick = onClick)
    }
}

@Composable
internal fun rememberKeepOffline(item: Music, ui: PlayerViewModel): KeepOffline {
    val collections by ui.downloadCollections.collectAsStateWithLifecycle()
    val downloads by ui.downloads.collectAsStateWithLifecycle()
    val preparations by ui.downloadPreparations.collectAsStateWithLifecycle()
    val entry = collections[item.id]
    val state = keptState(item.id in preparations, entry, entry?.isRunning(downloads) == true, entry?.failedCount(downloads) ?: 0)
    var asking by remember { mutableStateOf<KeptState?>(null) }
    when (asking) {
        KeptState.DONE -> AskFirst(
            stringResource(R.string.menu_remove_download_title), stringResource(R.string.menu_remove_download_text, item.title),
            stringResource(R.string.download_remove), stringResource(R.string.common_cancel), { asking = null },
        ) { ui.removeDownloads(item) }
        null -> Unit
        else -> AskFirst(
            stringResource(R.string.downloads_cancel_one_title, item.title),
            if (item.kind == MusicKind.Track) null else stringResource(R.string.downloads_cancel_text),
            stringResource(R.string.downloads_cancel_confirm), stringResource(R.string.downloads_keep), { asking = null },
        ) { ui.removeDownloads(item) }
    }
    return KeepOffline(state, entry?.percent?.coerceIn(0, 100) ?: 0) {
        when (state) {
            KeptState.NOT -> ui.toggleDownloadItem(item)
            KeptState.FAILED -> ui.retryDownloads(listOf(item))
            else -> asking = state
        }
    }
}

@Composable
private fun AskFirst(title: String, text: String?, yes: String, no: String, onDismiss: () -> Unit, onYes: () -> Unit) = MeloAlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = text?.let { { Text(it) } },
    confirmButton = {
        MeloButton(yes, { onDismiss(); onYes() }, size = MeloButtonSize.Medium, containerColor = `in`.melo.ui.theme.meloDestructiveColor, contentColor = `in`.melo.ui.theme.meloOnStatusColor)
    },
    dismissButton = { MeloButton(no, onDismiss, size = MeloButtonSize.Medium, style = MeloButtonStyle.Text) },
)

/** What is playing, in a few words: "FLAC, 48 kHz" or "AAC, 256 kbps"; null while the player has not said. */
internal fun playingFormat(mime: String?, lossless: Boolean?, sampleRateHz: Int?, bitrateKbps: Int?): String? {
    val codec = mime?.substringAfter('/')?.ifBlank { null }?.let { `in`.melo.data.audioFormatName(it) } ?: return null
    val more = if (lossless == true) sampleRateHz?.takeIf { it > 0 }?.let {
        val khz = it / 1000.0
        (if (khz % 1.0 == 0.0) khz.toInt().toString() else khz.toString()) + " kHz"
    } else bitrateKbps?.takeIf { it > 0 }?.let { "$it kbps" }
    return listOfNotNull(codec, more).joinToString(", ")
}
