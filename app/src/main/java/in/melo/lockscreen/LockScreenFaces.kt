/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.lockscreen

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import `in`.melo.data.preferences.AlbumArtPaletteStyle
import `in`.melo.data.preferences.SettingsStore
import `in`.melo.data.model.toSong
import `in`.melo.playback.musicOf
import `in`.melo.presentation.components.CanvasClipPlayer
import `in`.melo.presentation.components.player.PlayerArtworkBackdrop
import `in`.melo.presentation.components.player.rememberMeshPalette
import `in`.melo.presentation.components.player.rememberPlayerCanvas
import `in`.melo.presentation.viewmodel.ColorSchemePair
import `in`.melo.presentation.viewmodel.ColorSchemeProcessor
import `in`.melo.ui.theme.BrutalFlex
import `in`.melo.ui.theme.BrutalPalette
import `in`.melo.ui.theme.BrutalTokens
import `in`.melo.ui.theme.GoogleFlex
import `in`.melo.ui.theme.GoogleFlexRound
import `in`.melo.ui.theme.SfProDisplay
import `in`.melo.ui.theme.brutalModeInk
import `in`.melo.ui.theme.brutalNameFamily
import `in`.melo.ui.theme.brutalReadablePage
import `in`.melo.ui.theme.materialColorScheme

/** Draws [ui] in its look. No face touches the app's own theme, so it can stand beside any of them. */
@Composable
internal fun LockFacePage(ui: LockUi, modifier: Modifier = Modifier) {
    // Lyrics are the whole of this look: a song without them gets the calm one.
    val face = if (ui.look.face == LockFace.LYRICS && ui.lines == null) LockFace.QUIET else ui.look.face
    Box(modifier.fillMaxSize()) {
        when (face) {
            LockFace.COVER -> CoverFace(ui)
            LockFace.QUIET -> QuietFace(ui)
            LockFace.MATERIAL -> MaterialFace(ui)
            LockFace.POSTER -> PosterFace(ui)
            LockFace.LYRICS -> LyricsFace(ui)
            LockFace.NIGHT -> NightFace(ui)
        }
    }
}

// Cover: the picture to the edges, the controls on one dark card.

@Composable
private fun CoverFace(ui: LockUi) {
    val art = ui.song.artworkUrl
    val accent = rememberMeshPalette(art).accent
    val clockInk = if (ui.look.clockColour == LockClockColour.SONG) LockInk.songClock(accent) else Color.White
    Box(Modifier.fillMaxSize().background(Color(0xFF121212))) {
        if (art != null) PlayerArtworkBackdrop(art, Modifier.fillMaxSize())
        if (ui.look.art == LockArt.FULL) FullCover(ui, Modifier.align(Alignment.TopCenter))
        LockFrame(
            gutter = 20.dp,
            top = { LockClockBlock(ui, clockInk, Color.White, SfProDisplay, FontWeight.Bold, Modifier.padding(top = 20.dp)) },
            middle = {
                if (ui.lyricsOpen) LockLyricLines(ui, Color.White, SfProDisplay, FontWeight.Bold, size = 32)
                else if (ui.look.art == LockArt.SQUARE) SquareCover(ui, RoundedCornerShape(20.dp))
            },
            bottom = {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Color.Black.copy(alpha = 0.42f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(30.dp))
                        .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LockCredits(ui, Color.White, Color.White.copy(alpha = 0.82f), SfProDisplay, Modifier.weight(1f))
                        LyricsButton(ui, LockIcons.Melo, Color.White)
                        LikeButton(ui, LockIcons.Melo, Color.White)
                    }
                    LockScrubber(ui, Color.White, Color.White.copy(alpha = 0.28f), family = SfProDisplay, times = Color.White.copy(alpha = 0.82f))
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                        SkipButton(ui, LockIcons.Melo, false, Color.White)
                        PlayButton(ui, LockIcons.Melo, Color.White)
                        SkipButton(ui, LockIcons.Melo, true, Color.White)
                    }
                }
            },
            foot = { LockFoot(ui, LockIcons.Melo, Color.White, SfProDisplay, Color.Black.copy(alpha = 0.42f)) },
        )
    }
}

/** The cover across the top of the screen, dimmed behind the clock just as much as it needs and melting away below. */
@Composable
private fun FullCover(ui: LockUi, modifier: Modifier = Modifier) {
    if (ui.song.artworkUrl == null) return
    val still = rememberTopBrightness(ui.song.artworkUrl)
    var moving by remember(ui.song.id) { mutableStateOf(false) }
    val scrim = LockInk.scrimOver(if (moving) LockInk.UNKNOWN else still).coerceAtLeast(0.10f)
    val words = ui.look.clock != LockClock.OFF || ui.look.showDate
    BoxWithConstraints(modifier.fillMaxSize(), Alignment.TopCenter) {
        val wide = maxWidth > maxHeight
        Box(
            (if (wide) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(min(maxHeight * 0.72f, 1.45f * maxWidth)))
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (ui.lyricsOpen) drawRect(Color.Black.copy(alpha = LockInk.scrimOver(1f)))
                    else if (words) drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = scrim), 0.42f to Color.Black.copy(alpha = scrim), 0.62f to Color.Transparent))
                    if (wide) drawRect(Color.Black.copy(alpha = 0.3f))
                    else drawRect(Brush.verticalGradient(0.66f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                },
        ) { LockPicture(ui, Modifier.fillMaxSize(), onMoving = { moving = true }) }
    }
}

/** The biggest square the space allows, or nothing in a space too small for a picture to be worth it. */
@Composable
private fun SquareCover(ui: LockUi, shape: Shape, modifier: Modifier = Modifier, most: Dp = 420.dp, room: Dp = 0.dp) {
    if (ui.song.artworkUrl == null) return
    BoxWithConstraints(Modifier.fillMaxSize(), Alignment.Center) {
        val side = min(min(maxWidth, maxHeight) - room, most)
        if (side >= 72.dp) Box(Modifier.size(side).then(modifier).clip(shape)) { LockPicture(ui, Modifier.fillMaxSize()) }
    }
}

/** The cover, or the moving one some releases have. */
@Composable
private fun LockPicture(ui: LockUi, modifier: Modifier, onMoving: () -> Unit = {}) {
    Box(modifier) {
        AsyncImage(ui.song.artworkUrl, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        val item = ui.song.item
        if (ui.live && ui.look.animated && item != null) {
            val settings by SettingsStore.get(LocalContext.current).settings.collectAsStateWithLifecycle()
            val song = remember(ui.song.id) { musicOf(item).toSong() }
            val clip = rememberPlayerCanvas(song, enabled = true, overCellular = settings.canvasOverCellular)
            if (clip != null) {
                var shown by remember(clip) { mutableStateOf(false) }
                val playing = ui.song.playing
                CanvasClipPlayer(
                    clip, Modifier.fillMaxSize().graphicsLayer { alpha = if (shown) 1f else 0f }, playing = { playing },
                    onFirstFrame = { shown = true; onMoving() },
                )
            }
        }
    }
}

// Quiet: one flat shade, a square picture and controls with nothing behind them.

@Composable
private fun QuietFace(ui: LockUi) {
    val art = ui.song.artworkUrl
    val palette = rememberMeshPalette(art)
    val ground by animateColorAsState(if (art == null) Color(0xFF2C2C2E) else palette.calm, label = "lockCalm")
    val quiet = Color.White.copy(alpha = 0.78f)
    val full = ui.look.art == LockArt.FULL
    val clockInk = if (ui.look.clockColour == LockClockColour.SONG) LockInk.songClock(palette.accent) else Color.White
    Box(Modifier.fillMaxSize().background(ground)) {
        if (full) FullCover(ui, Modifier.align(Alignment.TopCenter))
        LockFrame(
            gutter = 28.dp,
            top = { LockClockBlock(ui, clockInk, if (full) Color.White else quiet, SfProDisplay, FontWeight.Medium, Modifier.padding(top = 12.dp), tallest = 88.dp) },
            middle = {
                if (ui.lyricsOpen) LockLyricLines(ui, Color.White, SfProDisplay, FontWeight.Bold, size = 32)
                else if (!full) SquareCover(ui, RoundedCornerShape(12.dp))
            },
            bottom = {
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LockCredits(ui, Color.White, quiet, SfProDisplay, Modifier.weight(1f), size = 23)
                        LyricsButton(ui, LockIcons.Melo, Color.White)
                        LikeButton(ui, LockIcons.Melo, Color.White)
                    }
                    LockScrubber(ui, Color.White, Color.White.copy(alpha = 0.24f), family = SfProDisplay, times = quiet)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                        SkipButton(ui, LockIcons.Melo, false, Color.White, glyph = 34.dp)
                        PlayButton(ui, LockIcons.Melo, Color.White, size = 72.dp, glyph = 48.dp)
                        SkipButton(ui, LockIcons.Melo, true, Color.White, glyph = 34.dp)
                    }
                }
            },
            foot = { LockFoot(ui, LockIcons.Melo, quiet, SfProDisplay, Color.White.copy(alpha = 0.10f), onGround = Color.White) },
        )
    }
}

// Material: the song's own colours, round figures and a wide play button.

@Composable
private fun rememberSongScheme(artworkUrl: String?, dark: Boolean): ColorScheme {
    val context = LocalContext.current
    val own = remember(context, dark) { materialColorScheme(context, dark) }
    val processor = remember(context) { ColorSchemeProcessor(context.applicationContext) }
    var pair by remember { mutableStateOf<ColorSchemePair?>(null) }
    LaunchedEffect(artworkUrl) {
        val style = AlbumArtPaletteStyle.fromStorageKey(SettingsStore.get(context).settings.value.palette)
        pair = artworkUrl?.let { processor.getOrGenerateColorScheme(it, style) }
    }
    return pair?.let { if (dark) it.dark else it.light } ?: own
}

@Composable
private fun MaterialFace(ui: LockUi) {
    val scheme = rememberSongScheme(ui.song.artworkUrl, isSystemInDarkTheme())
    MaterialTheme(scheme) {
        Box(Modifier.fillMaxSize().background(scheme.surface)) {
            LockFrame(
                gutter = 24.dp,
                top = {
                    LockClockBlock(
                        ui, scheme.primary, scheme.onSurfaceVariant, GoogleFlexRound, FontWeight(800), Modifier.padding(top = 8.dp),
                        align = Alignment.Start, dateFamily = GoogleFlex, tallest = 112.dp,
                    )
                },
                middle = {
                    if (ui.lyricsOpen) LockLyricLines(ui, scheme.onSurface, GoogleFlexRound, FontWeight(650), size = 28)
                    else SquareCover(ui, RoundedCornerShape(28.dp))
                },
                bottom = {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(scheme.secondaryContainer).padding(20.dp),
                        Arrangement.spacedBy(4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LockCredits(ui, scheme.onSecondaryContainer, scheme.onSecondaryContainer.copy(alpha = 0.84f), GoogleFlex, Modifier.weight(1f), weight = FontWeight(650))
                            LyricsButton(ui, LockIcons.Google, scheme.onSecondaryContainer)
                            LikeButton(ui, LockIcons.Google, scheme.onSecondaryContainer)
                        }
                        LockScrubber(ui, scheme.primary, scheme.onSecondaryContainer.copy(alpha = 0.22f), family = GoogleFlex, times = scheme.onSecondaryContainer, thick = 8.dp)
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                            val side = RoundedCornerShape(20.dp)
                            SkipButton(ui, LockIcons.Google, false, scheme.onSurface, Modifier.weight(1f), size = 64.dp, ground = scheme.surface, shape = side)
                            PlayButton(ui, LockIcons.Google, scheme.onPrimary, Modifier.weight(1.8f), size = 64.dp, glyph = 34.dp, ground = scheme.primary, shape = RoundedCornerShape(32.dp))
                            SkipButton(ui, LockIcons.Google, true, scheme.onSurface, Modifier.weight(1f), size = 64.dp, ground = scheme.surface, shape = side)
                        }
                    }
                },
                foot = { LockFoot(ui, LockIcons.Google, scheme.onSurface, GoogleFlex, scheme.surfaceContainerHighest, RoundedCornerShape(18.dp)) },
            )
        }
    }
}

// Poster: a printed page in the song's flat colour, with thick lines and blocks that stand off it.

@Composable
private fun PosterFace(ui: LockUi) {
    val dark = isSystemInDarkTheme()
    val accent = rememberMeshPalette(ui.song.artworkUrl).accent.takeIf { ui.song.artworkUrl != null }
    val ink = brutalModeInk(dark)
    val page = remember(accent, dark) { brutalReadablePage(accent ?: if (dark) BrutalPalette.NightPaper else BrutalPalette.Yellow, dark) }
    val cell = if (dark) BrutalPalette.NightRaised else BrutalPalette.PaperRaised
    val shadow = if (dark) BrutalPalette.NightShadow else ink
    val line = BrutalTokens.Heavy
    Box(Modifier.fillMaxSize().background(page)) {
        LockFrame(
            gutter = 20.dp,
            top = {
                if (ui.look.clock != LockClock.OFF || ui.look.showDate) HardBlock(cell, ink, shadow, Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    LockClockBlock(
                        ui, ink, ink, brutalNameFamily(133), FontWeight(950), Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        align = Alignment.Start, dateFamily = BrutalFlex, tallest = 104.dp,
                    )
                }
            },
            middle = {
                if (ui.lyricsOpen) LockLyricLines(ui, ink, BrutalFlex, FontWeight(900), size = 28)
                else SquareCover(
                    ui, RectangleShape, room = BrutalTokens.ShadowLarge,
                    modifier = Modifier.hardShadow(shadow, BrutalTokens.ShadowLarge).background(ink).padding(line),
                )
            },
            bottom = {
                Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                ui.song.title, color = ink, fontFamily = brutalNameFamily(97), fontWeight = FontWeight(950), fontSize = 30.sp,
                                lineHeight = 34.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                            if (ui.song.artist.isNotBlank()) Text(
                                ui.song.artist, color = ink, fontFamily = BrutalFlex, fontWeight = FontWeight(700), fontSize = 16.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        LyricsButton(ui, LockIcons.Melo, ink)
                        LikeButton(ui, LockIcons.Melo, ink)
                    }
                    LockScrubber(ui, ink, cell, thick = 12.dp, square = true, outline = ink)
                    HardBlock(cell, ink, shadow, Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                            SkipButton(ui, LockIcons.Melo, false, ink, Modifier.weight(1f), size = 64.dp, shape = RectangleShape)
                            Box(Modifier.fillMaxHeight().width(line).background(ink))
                            PlayButton(ui, LockIcons.Melo, BrutalPalette.Ink, Modifier.weight(1.4f), size = 64.dp, glyph = 34.dp, ground = BrutalPalette.Yellow, shape = RectangleShape)
                            Box(Modifier.fillMaxHeight().width(line).background(ink))
                            SkipButton(ui, LockIcons.Melo, true, ink, Modifier.weight(1f), size = 64.dp, shape = RectangleShape)
                        }
                    }
                }
            },
            foot = { LockFoot(ui, LockIcons.Melo, ink, BrutalFlex, cell, RectangleShape, BrutalTokens.Border, ink) },
        )
    }
}

private fun Modifier.hardShadow(colour: Color, by: Dp) = drawWithContent {
    drawRect(colour, androidx.compose.ui.geometry.Offset(by.toPx(), by.toPx()), size)
    drawContent()
}

@Composable
private fun HardBlock(ground: Color, ink: Color, shadow: Color, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.padding(end = BrutalTokens.Shadow, bottom = BrutalTokens.Shadow).hardShadow(shadow, BrutalTokens.Shadow)
            .background(ground).border(BrutalTokens.Heavy, ink).padding(BrutalTokens.Heavy),
    ) { content() }
}

// Lyrics: the words are the picture; the song itself is one small row.

@Composable
private fun LyricsFace(ui: LockUi) {
    val art = ui.song.artworkUrl
    val clockInk = if (ui.look.clockColour == LockClockColour.SONG) LockInk.songClock(rememberMeshPalette(art).accent) else Color.White
    Box(Modifier.fillMaxSize().background(Color(0xFF121212))) {
        if (art != null) PlayerArtworkBackdrop(art, Modifier.fillMaxSize())
        // The words cross the whole page, so all of it is held as dark as a card.
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.34f)))
        LockFrame(
            gutter = 26.dp,
            top = { LockClockBlock(ui, clockInk, Color.White, SfProDisplay, FontWeight.Bold, Modifier.padding(top = 8.dp), align = Alignment.Start) },
            middle = { LockLyricLines(ui, Color.White, SfProDisplay, FontWeight.ExtraBold, size = 38, after = 3) },
            bottom = {
                Column(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                        if (art != null) Box(Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))) { LockPicture(ui, Modifier.fillMaxSize()) }
                        LockCredits(ui, Color.White, Color.White.copy(alpha = 0.82f), SfProDisplay, Modifier.weight(1f), size = 18)
                        LikeButton(ui, LockIcons.Melo, Color.White)
                    }
                    LockScrubber(ui, Color.White, Color.White.copy(alpha = 0.28f), thick = 4.dp)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                        SkipButton(ui, LockIcons.Melo, false, Color.White)
                        PlayButton(ui, LockIcons.Melo, Color.White)
                        SkipButton(ui, LockIcons.Melo, true, Color.White)
                    }
                }
            },
            foot = { LockFoot(ui, LockIcons.Melo, Color.White, SfProDisplay, Color.White.copy(alpha = 0.12f)) },
        )
    }
}

// Night: black, with the clock as the only bright thing.

@Composable
private fun NightFace(ui: LockUi) {
    val clockInk = if (ui.look.clockColour == LockClockColour.SONG) LockInk.songClock(rememberMeshPalette(ui.song.artworkUrl).accent) else Color(0xFFE8E8E8)
    val dim = Color(0xFFA6A6A6)
    // The page moves a little every minute, so a lit screen never burns one picture in.
    val step = (ui.now / 60_000L).toInt()
    Box(Modifier.fillMaxSize().background(Color.Black).offset(x = (step % 5 - 2) * 2.dp, y = (step / 5 % 5 - 2) * 2.dp)) {
        LockFrame(
            gutter = 32.dp,
            top = {},
            middle = {
                if (ui.lyricsOpen) LockLyricLines(ui, clockInk, SfProDisplay, FontWeight.SemiBold, size = 26, after = 1)
                else LockClockBlock(ui, clockInk, dim, SfProDisplay, FontWeight.Medium, tallest = 190.dp)
            },
            bottom = {
                Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    LockCredits(ui, Color(0xFFD0D0D0), dim, SfProDisplay, align = androidx.compose.ui.text.style.TextAlign.Center, size = 18, weight = FontWeight.Medium)
                    LockScrubber(ui, dim, Color(0xFF2A2A2A), thick = 3.dp)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                        LikeButton(ui, LockIcons.Melo, dim)
                        SkipButton(ui, LockIcons.Melo, false, dim, glyph = 24.dp)
                        PlayButton(ui, LockIcons.Melo, Color(0xFFD0D0D0), glyph = 32.dp)
                        SkipButton(ui, LockIcons.Melo, true, dim, glyph = 24.dp)
                        LyricsButton(ui, LockIcons.Melo, dim)
                    }
                }
            },
            foot = { LockFoot(ui, LockIcons.Melo, dim, SfProDisplay, Color(0xFF161616)) },
        )
    }
}
