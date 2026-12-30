/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.lockscreen

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LongState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import `in`.melo.R
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.utils.LocalReducedMotion
import `in`.melo.ui.theme.BrutalHeadingFlex
import `in`.melo.ui.theme.DotMatrixFamily
import `in`.melo.ui.theme.GoogleFlexRound
import java.util.Date
import java.util.Locale

/** What the lock screen player's controls do; the preview in Settings gives none of them anything to do. */
internal class LockActions(
    val toggle: () -> Unit = {},
    val next: () -> Unit = {},
    val previous: () -> Unit = {},
    val seek: (Long) -> Unit = {},
    val like: () -> Unit = {},
    val shuffle: () -> Unit = {},
    val repeat: () -> Unit = {},
    val lyrics: () -> Unit = {},
    val torch: () -> Unit = {},
    val camera: () -> Unit = {},
    val unlock: () -> Unit = {},
    val open: () -> Unit = {},
)

/** Everything a face draws from. */
@Stable
internal class LockUi(
    val look: LockScreenLook,
    val song: LockSong,
    val position: LongState,
    val now: Long,
    val lines: LockLines?,
    val line: Int,
    /** The lyrics stand where the cover does. */
    val lyricsOpen: Boolean,
    val torchOn: Boolean,
    /** A cover that moves may play here: never in the preview, nor with the screen off. */
    val live: Boolean,
    val actions: LockActions,
    /** The size of the lyrics' words beside their usual one. */
    val lyricsScale: Float = 1f,
)

/** One look's icons: Google's for Google's, Melo's own for the rest. */
internal class LockIcons(
    val play: ImageVector, val pause: ImageVector, val next: ImageVector, val previous: ImageVector,
    val liked: ImageVector, val like: ImageVector, val shuffle: ImageVector, val repeat: ImageVector, val repeatOne: ImageVector,
    val lyrics: ImageVector, val melo: ImageVector,
) {
    companion object {
        val Google by lazy {
            LockIcons(
                Icons.Rounded.PlayArrow, Icons.Rounded.Pause, Icons.Rounded.SkipNext, Icons.Rounded.SkipPrevious,
                Icons.Rounded.Favorite, Icons.Rounded.FavoriteBorder, Icons.Rounded.Shuffle, Icons.Rounded.Repeat, Icons.Rounded.RepeatOne,
                Icons.Rounded.Lyrics, Icons.Rounded.MusicNote,
            )
        }
        val Melo by lazy {
            with(MeloIcons.Own) {
                LockIcons(Play, Pause, SkipNext, SkipPrevious, Favorite, FavoriteBorder, Shuffle, Repeat, RepeatOne, Lyrics, MusicNote)
            }
        }
    }
}

/**
 * The page's skeleton: [top] and [bottom] keep their size and [middle] takes what is left, so big
 * text shrinks the picture and never covers a control. A wide window sets the controls beside it.
 */
@Composable
internal fun LockFrame(
    gutter: Dp,
    top: @Composable () -> Unit,
    middle: @Composable BoxScope.() -> Unit,
    bottom: @Composable () -> Unit,
    foot: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = gutter, vertical = 12.dp)) {
        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize(), Arrangement.spacedBy(gutter * 1.5f)) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                top()
                Box(Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp), Alignment.Center, content = middle)
            }
            Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(16.dp, Alignment.Bottom)) {
                bottom()
                foot()
            }
        } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            top()
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp), Alignment.Center, content = middle)
            Column(Modifier.widthIn(max = 560.dp), Arrangement.spacedBy(16.dp)) {
                bottom()
                foot()
            }
        }
    }
}

/** The clock and the date. The clock is fitted to the width it has rather than to the text size. */
@Composable
internal fun LockClockBlock(
    ui: LockUi,
    ink: Color,
    dateInk: Color,
    family: FontFamily,
    weight: FontWeight,
    modifier: Modifier = Modifier,
    align: Alignment.Horizontal = Alignment.CenterHorizontally,
    dateFamily: FontFamily = family,
    /** The tallest the figures of a large or stacked clock get. */
    tallest: Dp = 118.dp,
) {
    val look = ui.look
    if (look.clock == LockClock.OFF && !look.showDate) return
    val (chosen, heavy) = when (look.clockFont) {
        LockClockFont.FACE -> family to weight
        LockClockFont.ROUND -> GoogleFlexRound to FontWeight(700)
        LockClockFont.WIDE -> BrutalHeadingFlex to FontWeight(900)
        LockClockFont.DOTS -> DotMatrixFamily to FontWeight.Bold
    }
    val time = lockTime(ui.now)
    Column(modifier.fillMaxWidth(), horizontalAlignment = align) {
        if (look.showDate) Text(
            lockDate(ui.now), color = dateInk, fontFamily = dateFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        when (look.clock) {
            LockClock.OFF -> Unit
            LockClock.COMPACT -> FittedFigures(listOf(time.first + ":" + time.second), ink, chosen, heavy, 0.34f, 44.dp, align)
            LockClock.LARGE -> FittedFigures(listOf(time.first + ":" + time.second), ink, chosen, heavy, 0.86f, tallest, align)
            LockClock.STACKED -> FittedFigures(listOf(time.first.padStart(2, '0'), time.second), ink, chosen, heavy, 0.56f, tallest, align)
        }
    }
}

@Composable
private fun FittedFigures(
    rows: List<String>, ink: Color, family: FontFamily, weight: FontWeight, share: Float, tallest: Dp, align: Alignment.Horizontal,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val spoken = rows.joinToString(":")
    BoxWithConstraints(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = spoken }) {
        // Fitted to zeros, so the clock keeps its size from one minute to the next.
        val shape = rows.map { row -> row.map { if (it.isDigit()) '0' else it }.joinToString("") }
        val style = TextStyle(
            fontFamily = family, fontWeight = weight, fontFeatureSettings = "tnum",
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            // Figures have nothing below the line: the space kept for it would hold two rows apart.
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        )
        val size = remember(shape, family, weight, maxWidth, tallest, density) {
            val sample = with(density) { 100.dp.toSp() }
            val width = with(density) { shape.maxOf { measurer.measure(it, style.copy(fontSize = sample), maxLines = 1, softWrap = false).size.width }.toDp() }
            (100.dp * (maxWidth * share / width)).coerceAtMost(tallest)
        }
        val text = with(density) { size.toSp() }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = align) {
            rows.forEach {
                Text(it, color = ink, style = style.copy(fontSize = text, lineHeight = text * if (rows.size > 1) 0.86f else 1.05f), maxLines = 1, softWrap = false)
            }
        }
    }
}

/** Hours and minutes as the phone writes them. */
@Composable
private fun lockTime(now: Long): Pair<String, String> {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    return remember(now, locale, context) {
        val date = Date(now)
        java.text.SimpleDateFormat(if (DateFormat.is24HourFormat(context)) "HH" else "h", locale).format(date) to
            java.text.SimpleDateFormat("mm", locale).format(date)
    }
}

@Composable
private fun lockDate(now: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(now, locale) {
        java.text.SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale).format(Date(now))
            .replaceFirstChar { it.titlecase(locale) }
    }
}

/** A control with a touch target of at least 48dp, whatever its picture's size. */
@Composable
internal fun LockButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    glyph: Dp = 26.dp,
    ground: Color = Color.Transparent,
    shape: Shape = CircleShape,
    line: Dp = 0.dp,
    lineColour: Color = tint,
    enabled: Boolean = true,
) {
    Box(
        modifier.sizeIn(minWidth = size, minHeight = size).clip(shape).background(ground)
            .then(if (line > 0.dp) Modifier.border(line, lineColour, shape) else Modifier)
            .clickable(enabled = enabled, onClickLabel = label, role = Role.Button, onClick = onClick),
        Alignment.Center,
    ) { Icon(icon, label, Modifier.size(glyph), tint = if (enabled) tint else tint.copy(alpha = 0.38f)) }
}

@Composable
internal fun PlayButton(
    ui: LockUi, icons: LockIcons, tint: Color, modifier: Modifier = Modifier, size: Dp = 64.dp, glyph: Dp = 40.dp,
    ground: Color = Color.Transparent, shape: Shape = CircleShape, line: Dp = 0.dp, lineColour: Color = tint,
) = LockButton(
    if (ui.song.playing) icons.pause else icons.play,
    stringResource(if (ui.song.playing) R.string.melo_pause else R.string.common_play),
    tint, ui.actions.toggle, modifier, size, glyph, ground, shape, line, lineColour,
)

@Composable
internal fun SkipButton(
    ui: LockUi, icons: LockIcons, forward: Boolean, tint: Color, modifier: Modifier = Modifier, size: Dp = 56.dp, glyph: Dp = 30.dp,
    ground: Color = Color.Transparent, shape: Shape = CircleShape, line: Dp = 0.dp, lineColour: Color = tint,
) = LockButton(
    if (forward) icons.next else icons.previous,
    stringResource(if (forward) R.string.melo_next else R.string.melo_previous),
    tint, if (forward) ui.actions.next else ui.actions.previous, modifier, size, glyph, ground, shape, line, lineColour,
    enabled = !forward || ui.song.hasNext,
)

@Composable
internal fun LikeButton(ui: LockUi, icons: LockIcons, tint: Color, modifier: Modifier = Modifier) {
    val liked = ui.song.liked ?: return
    LockButton(
        if (liked) icons.liked else icons.like,
        stringResource(if (liked) R.string.player_remove_from_liked else R.string.car_like),
        tint, ui.actions.like, modifier,
    )
}

/** Opens or closes the lyrics; absent for a song without timed ones. */
@Composable
internal fun LyricsButton(ui: LockUi, icons: LockIcons, tint: Color, modifier: Modifier = Modifier) {
    if (ui.lines == null || ui.look.face == LockFace.LYRICS) return
    LockButton(
        icons.lyrics, stringResource(if (ui.lyricsOpen) R.string.lock_screen_hide_lyrics else R.string.common_lyrics),
        if (ui.lyricsOpen) tint else tint.copy(alpha = 0.8f), ui.actions.lyrics, modifier,
    )
}

/** Title and artist, one line each. */
@Composable
internal fun LockCredits(
    ui: LockUi, ink: Color, quiet: Color, family: FontFamily, modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start, size: Int = 21, weight: FontWeight = FontWeight.Bold,
) {
    Column(modifier) {
        Text(
            ui.song.title, Modifier.fillMaxWidth(), color = ink, fontFamily = family, fontWeight = weight, fontSize = size.sp,
            lineHeight = (size * 1.25f).sp, textAlign = align, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (ui.song.artist.isNotBlank()) Text(
            ui.song.artist, Modifier.fillMaxWidth(), color = quiet, fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 16.sp,
            lineHeight = 21.sp, textAlign = align, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The song's progress: drag or tap to move in it. Only the line redraws as the song plays. */
@Composable
internal fun LockScrubber(
    ui: LockUi, ink: Color, track: Color, modifier: Modifier = Modifier, family: FontFamily? = null, times: Color? = null,
    thick: Dp = 6.dp, square: Boolean = false, outline: Color? = null,
) {
    val duration = ui.song.durationMs
    if (duration <= 0) return
    var dragged by remember(ui.song.id) { mutableStateOf<Float?>(null) }
    val seek = rememberUpdatedState(ui.actions.seek)
    val fraction = { dragged ?: (ui.position.longValue.toFloat() / duration).coerceIn(0f, 1f) }
    val name = stringResource(R.string.lock_screen_position)
    val seconds by remember(ui.position, duration) { derivedStateOf { ui.position.longValue / 1000 } }
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().height(36.dp)
                .semantics {
                    contentDescription = name
                    progressBarRangeInfo = ProgressBarRangeInfo((seconds * 1000f / duration).coerceIn(0f, 1f), 0f..1f)
                    setProgress { seek.value((it * duration).toLong()); true }
                }
                .pointerInput(ui.song.id, duration) {
                    detectTapGestures { seek.value((it.x / size.width * duration).toLong().coerceIn(0, duration)) }
                }
                .pointerInput(ui.song.id, duration) {
                    fun at(x: Float) { dragged = (x / size.width).coerceIn(0f, 1f) }
                    detectHorizontalDragGestures(
                        onDragStart = { at(it.x) },
                        onDragEnd = { dragged?.let { seek.value((it * duration).toLong()) }; dragged = null },
                        onDragCancel = { dragged = null },
                    ) { change, _ -> change.consume(); at(change.position.x) }
                }
                .drawBehind {
                    val high = (if (dragged != null && !square) thick * 1.6f else thick).toPx()
                    val top = (size.height - high) / 2
                    val round = if (square) CornerRadius.Zero else CornerRadius(high / 2)
                    val edge = if (outline != null) 2.dp.toPx() else 0f
                    val wide = size.width - edge * 2
                    if (outline != null) drawRect(outline, Offset(0f, top - edge), Size(size.width, high + edge * 2))
                    drawRoundRect(track, Offset(edge, top), Size(wide, high), round)
                    drawRoundRect(ink, Offset(edge, top), Size((wide * fraction()).coerceAtLeast(if (square) 0f else high), high), round)
                },
        )
        if (times != null) {
            val shown = dragged?.let { (it * duration / 1000).toLong() } ?: seconds
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                listOf(lockLength(shown), "-" + lockLength((duration / 1000 - shown).coerceAtLeast(0))).forEach {
                    Text(it, color = times, fontFamily = family, fontSize = 13.sp, fontWeight = FontWeight.Medium, style = TextStyle(fontFeatureSettings = "tnum"))
                }
            }
        }
    }
}

internal fun lockLength(seconds: Long): String =
    if (seconds >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
    else String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)

/** The line being sung with the ones round it. It moves once a line, so it costs next to nothing between them. */
@Composable
internal fun LockLyricLines(
    ui: LockUi, ink: Color, family: FontFamily, weight: FontWeight, modifier: Modifier = Modifier, size: Int = 32, after: Int = 2,
) {
    val lines = ui.lines ?: return
    val words = size * ui.lyricsScale
    val still = LocalReducedMotion.current
    BoxWithConstraints(modifier.fillMaxWidth(), Alignment.CenterStart) {
        // A short space keeps the sung line and drops what comes round it.
        val roomy = maxHeight > 260.dp
        AnimatedContent(
            targetState = ui.line,
            transitionSpec = {
                if (still) fadeIn() togetherWith fadeOut()
                else (slideInVertically { it / 5 } + fadeIn()) togetherWith (slideOutVertically { -it / 5 } + fadeOut())
            },
            label = "lockLyrics",
        ) { at ->
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
                if (roomy) lines.lines.getOrNull(at - 1)?.takeIf { it.line.isNotBlank() }?.let {
                    Text(it.line, Modifier.graphicsLayer { alpha = 0.6f }, color = ink, fontFamily = family, fontWeight = weight, fontSize = (words * 0.62f).sp, lineHeight = (words * 0.8f).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val sung = lines.lines.getOrNull(at)
                Text(
                    sung?.line?.trim().orEmpty().ifEmpty { "\u266A" }, color = ink, fontFamily = family, fontWeight = weight,
                    fontSize = words.sp, lineHeight = (words * 1.2f).sp, maxLines = 4, overflow = TextOverflow.Ellipsis,
                )
                (sung?.romanization ?: sung?.translation)?.takeIf(String::isNotBlank)?.let {
                    Text(it, Modifier.graphicsLayer { alpha = 0.75f }, color = ink, fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 17.sp * ui.lyricsScale, lineHeight = 22.sp * ui.lyricsScale, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (roomy) lines.lines.drop(at + 1).filter { it.line.isNotBlank() }.take(after).forEach {
                    Text(it.line, Modifier.graphicsLayer { alpha = 0.6f }, color = ink, fontFamily = family, fontWeight = weight, fontSize = (words * 0.62f).sp, lineHeight = (words * 0.8f).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** The two chosen shortcuts, with the way to unlock between them. */
@Composable
internal fun LockFoot(
    ui: LockUi, icons: LockIcons, ink: Color, family: FontFamily, ground: Color, shape: Shape = CircleShape,
    line: Dp = 0.dp, lineColour: Color = ink, onGround: Color = ink,
) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        ShortcutButton(ui, ui.look.left, icons, onGround, ground, shape, line, lineColour)
        val label = stringResource(R.string.lock_screen_unlock)
        Column(
            Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(if (shape == CircleShape) 24.dp else 0.dp))
                .clickable(role = Role.Button, onClickLabel = label, onClick = ui.actions.unlock),
            Arrangement.Center, Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Rounded.KeyboardArrowUp, null, Modifier.size(20.dp), tint = ink)
            Text(label, color = ink, fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
        }
        ShortcutButton(ui, ui.look.right, icons, onGround, ground, shape, line, lineColour)
    }
}

@Composable
private fun ShortcutButton(
    ui: LockUi, shortcut: LockShortcut, icons: LockIcons, ink: Color, ground: Color, shape: Shape, line: Dp, lineColour: Color,
) {
    @Composable
    fun button(icon: ImageVector, @StringRes label: Int, on: Boolean = false, act: () -> Unit) = LockButton(
        icon, stringResource(label), if (on) onInk(ink) else ink, act, size = 52.dp, glyph = 24.dp,
        ground = if (on) ink else ground, shape = shape, line = line, lineColour = lineColour,
    )
    when (shortcut) {
        LockShortcut.NONE -> Box(Modifier.size(52.dp))
        LockShortcut.TORCH -> button(
            Icons.Rounded.FlashlightOn, if (ui.torchOn) R.string.lock_screen_torch_off else R.string.lock_screen_torch_on, ui.torchOn, ui.actions.torch,
        )
        LockShortcut.CAMERA -> button(Icons.Rounded.CameraAlt, R.string.lock_screen_camera, act = ui.actions.camera)
        LockShortcut.OPEN -> button(icons.melo, R.string.lock_screen_open_melo, act = ui.actions.open)
        LockShortcut.LIKE -> if (ui.song.liked == null) Box(Modifier.size(52.dp)) else button(
            if (ui.song.liked) icons.liked else icons.like,
            if (ui.song.liked) R.string.player_remove_from_liked else R.string.car_like, act = ui.actions.like,
        )
        LockShortcut.LYRICS -> if (ui.lines == null || ui.look.face == LockFace.LYRICS) Box(Modifier.size(52.dp)) else button(
            icons.lyrics, if (ui.lyricsOpen) R.string.lock_screen_hide_lyrics else R.string.common_lyrics, ui.lyricsOpen, ui.actions.lyrics,
        )
        LockShortcut.SHUFFLE -> button(
            icons.shuffle, if (ui.song.shuffle) R.string.car_shuffle_on else R.string.car_shuffle_off, ui.song.shuffle, ui.actions.shuffle,
        )
        LockShortcut.REPEAT -> button(
            if (ui.song.repeat == Player.REPEAT_MODE_ONE) icons.repeatOne else icons.repeat,
            when (ui.song.repeat) {
                Player.REPEAT_MODE_ONE -> R.string.car_repeat_one
                Player.REPEAT_MODE_ALL -> R.string.car_repeat_all
                else -> R.string.car_repeat_off
            },
            ui.song.repeat != Player.REPEAT_MODE_OFF, ui.actions.repeat,
        )
    }
}

/** What is drawn on a control filled with [ink]. */
private fun onInk(ink: Color): Color = if (ink.red * 0.3f + ink.green * 0.6f + ink.blue * 0.1f > 0.5f) Color.Black else Color.White
