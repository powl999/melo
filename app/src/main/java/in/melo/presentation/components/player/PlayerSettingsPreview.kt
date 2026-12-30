/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.melo.R
import `in`.melo.data.model.Song
import `in`.melo.data.preferences.AlbumArtQuality
import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.preferences.FullPlayerLoadingTweaks
import `in`.melo.presentation.components.LocalMaterialTheme
import `in`.melo.presentation.components.scoped.rememberSheetThemeState
import `in`.melo.presentation.viewmodel.PlayerSheetState
import `in`.melo.presentation.viewmodel.PlayerViewModel
import `in`.melo.ui.glass.backdrop.backdrops.layerBackdrop
import `in`.melo.ui.glass.backdrop.backdrops.rememberLayerBackdrop
import `in`.melo.ui.theme.DarkColorScheme
import `in`.melo.ui.theme.LocalMeloDarkTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The full player as [settings] would draw it, for the Player settings page: the same cover,
 * credits, scrubber, transport, backdrop and colours as the real player, laid out at this
 * phone's screen size and scaled down to [modifier]'s height.
 *
 * It shows the song that is loaded, or a sample when there is none. It only reads the player: its
 * buttons do nothing, it takes no touches, and it leaves the player's shared state alone.
 */
@Composable
internal fun PlayerSettingsPreview(ui: PlayerViewModel, settings: AppSettings, modifier: Modifier = Modifier) {
    val stable by ui.stablePlayerState.collectAsStateWithLifecycle()
    val queue by ui.queueFlow.collectAsStateWithLifecycle()
    val slice by ui.fullPlayerSlice.collectAsStateWithLifecycle()
    val loaded = stable.currentSong
    val samples = rememberPreviewSamples()
    val song = loaded ?: samples?.get(1)
    val description = stringResource(R.string.settings_preview_player_description)
    ScaledScreen(modifier.clearAndSetSemantics { contentDescription = description }) {
        if (song == null) return@ScaledScreen
        val previewQueue: ImmutableList<Song> = if (loaded != null && queue.isNotEmpty()) queue else samples ?: persistentListOf(song)
        val index = if (loaded != null && queue.isNotEmpty()) stable.currentMediaItemIndex else previewQueue.indexOfFirst { it.id == song.id }
        val position: () -> Long = if (loaded != null) ({ ui.currentPlaybackPosition.value }) else ({ SAMPLE_POSITION_MS })
        val duration = if (loaded != null) stable.totalDuration.takeIf { it > 0 } ?: song.duration else song.duration
        val format = if (loaded != null) slice.audioMetaText
            else SAMPLE_FORMAT.takeIf { settings.showPlayerFileInfo }
        PreviewPlayer(ui, settings, song, previewQueue, index, position, duration, format, playing = loaded == null || stable.isPlaying, real = loaded != null)
    }
}

@Composable
private fun PreviewPlayer(
    ui: PlayerViewModel,
    settings: AppSettings,
    song: Song,
    queue: ImmutableList<Song>,
    index: Int,
    position: () -> Long,
    duration: Long,
    format: String?,
    /** Whether the song shows as playing: a sample always does, a loaded song as it is. */
    playing: Boolean,
    /** A loaded song, not a sample: it shows the lyric line the player has for it. */
    real: Boolean,
) {
    val art = song.albumArtUriString
    val schemeFlow = remember(art) { art?.takeIf(String::isNotBlank)?.let(ui::getAlbumColorSchemeFlow) }
    val schemePair = schemeFlow?.collectAsStateWithLifecycle()?.value
    val look = `in`.melo.data.preferences.PlayerLook.of(settings)
    // The colours the player sheet works out, from the same inputs.
    val theme = rememberSheetThemeState(
        activePlayerSchemePair = schemePair,
        isDarkTheme = LocalMeloDarkTheme.current,
        songColours = look.songColours,
        currentSong = song,
        themedAlbumArtUri = art.takeIf { schemePair != null },
        systemColorScheme = MaterialTheme.colorScheme,
    )
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    val artworkGradient = look.backdrop != `in`.melo.data.preferences.PlayerBackdrop.NONE
    // The progress bar moves while the song shows as playing, and keeps still where motion is turned down.
    val moving = playing && !`in`.melo.presentation.utils.LocalReducedMotion.current
    `in`.melo.presentation.components.PlayerThemeProvider(look, theme.albumColorScheme, art) {
    CompositionLocalProvider(LocalPlayerPreview provides true) {
        val playerGlass = rememberLayerBackdrop()
        val coverGlass = rememberLayerBackdrop()
        val playerAndCover = `in`.melo.ui.glass.backdrop.backdrops.rememberCombinedBackdrop(playerGlass, coverGlass)
        Box(Modifier.fillMaxSize().background(theme.playerAreaBackground)) {
            if (artworkGradient) {
                val backdrop = Modifier.matchParentSize().layerBackdrop(playerGlass)
                PlayerBackdropLayer(look.backdrop, art, backdrop)
            }
            CompositionLocalProvider(LocalPlayerGlassBackdrop provides playerAndCover.takeIf { artworkGradient }) {
                val palette = playerPalette(artworkGradient)
                val fullBleed = look.fullCover
                val chromeVeil = if (fullBleed && artworkGradient) Color.Black.copy(alpha = 0.22f) else Color.Transparent
                val tweaks = remember { FullPlayerLoadingTweaks() }
                val expanded = { 1f }
                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = {
                        PlayerTopBar(
                            alpha = expanded,
                            collapseIcon = R.drawable.rounded_keyboard_arrow_down_24,
                            collapseDescription = R.string.player_cd_collapse,
                            chromeDark = palette.chromeDark,
                            chromeContent = palette.chromeContent,
                            chromeVeil = chromeVeil,
                            inTogetherRoom = false,
                            onCollapse = {},
                            onTogether = {},
                            onCast = {},
                            onQueue = {},
                            onMenu = if (settings.showPlayerMenuButton) ({}) else null,
                            overCover = fullBleed,
                        )
                    },
                ) { padding ->
                    FullPlayerPortraitContent(
                        paddingValues = padding,
                        fullBleed = fullBleed,
                        albumCoverSection = { coverModifier ->
                            CompositionLocalProvider(LocalPlayerGlassBackdrop provides null) {
                                FullPlayerAlbumCoverSection(
                                    fullBleed = fullBleed,
                                    song = song,
                                    currentPlaybackQueue = queue,
                                    currentMediaItemIndex = index,
                                    carouselStyle = settings.carouselStyle,
                                    loadingTweaks = tweaks,
                                    isSheetDragGestureActive = false,
                                    expansionFractionProvider = expanded,
                                    currentSheetState = PlayerSheetState.EXPANDED,
                                    isPlayingProvider = { playing },
                                    playWhenReadyProvider = { playing },
                                    placeholderColor = palette.placeholder,
                                    placeholderOnColor = palette.placeholderOn,
                                    albumArtQuality = AlbumArtQuality.HIGH,
                                    coverMix = settings.albumCoverMix,
                                    requestedScrollIndex = null,
                                    onSongSelected = { _, _ -> },
                                    onAlbumClick = {},
                                    modifier = coverModifier.layerBackdrop(coverGlass),
                                )
                            }
                        },
                        lyricStripSection = {
                            // The lines the player already has for the song; the preview never looks them up.
                            if (real) {
                                val stable by ui.stablePlayerState.collectAsStateWithLifecycle()
                                val offset by ui.lyricsSyncOffset.collectAsStateWithLifecycle()
                                `in`.melo.presentation.components.CurrentLyricStrip(
                                    synced = stable.lyrics?.synced,
                                    hasPlainLyrics = !stable.lyrics?.plain.isNullOrEmpty(),
                                    loading = stable.isLoadingLyrics,
                                    trackKey = song.id,
                                    positionFlow = ui.currentPlaybackPosition,
                                    offsetMs = offset,
                                    isPlaying = playing,
                                    durationMs = duration,
                                    ink = palette.onBase,
                                    onClick = {},
                                )
                            }
                        },
                        songMetadataSection = {
                            FullPlayerSongMetadataSection(
                                song = song,
                                currentSongArtists = emptyList(),
                                loadingTweaks = tweaks,
                                isSheetDragGestureActive = false,
                                expansionFractionProvider = expanded,
                                currentSheetState = PlayerSheetState.EXPANDED,
                                placeholderColor = palette.placeholder,
                                placeholderOnColor = palette.placeholderOn,
                                isLandscape = false,
                                onLyricsClick = {},
                                playerOnBaseColor = palette.onBase,
                                playerViewModel = null,
                                chipColor = palette.onAccent.copy(alpha = 0.8f),
                                chipContentColor = palette.chromeContent,
                                onQueueClick = {},
                                onArtistClick = {},
                                isPlayingProvider = { false },
                            )
                        },
                        playerProgressSection = {
                            FullPlayerProgressSection(
                                song = song,
                                audioMetaText = format,
                                qualityUpgrading = false,
                                currentPositionProvider = position,
                                totalDurationValue = duration,
                                onSeek = {},
                                expansionFractionProvider = expanded,
                                isPlayingProvider = { moving },
                                currentSheetState = PlayerSheetState.EXPANDED,
                                progressActiveColor = if (`in`.melo.ui.theme.isMaterialDesign()) LocalMaterialTheme.current.primary else palette.onBase,
                                playerOnBaseColor = palette.onBase,
                                progressStyle = `in`.melo.data.preferences.DesignSettings.drawnProgressStyle(settings.playerProgressStyle, settings.designSystem),
                                allowRealtimeUpdates = true,
                                isSheetDragGestureActive = false,
                                loadingTweaks = tweaks,
                            )
                        },
                        controlsSection = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                FullPlayerControlsSection(
                                    loadingTweaks = tweaks,
                                    isSheetDragGestureActive = false,
                                    expansionFractionProvider = expanded,
                                    currentSheetState = PlayerSheetState.EXPANDED,
                                    placeholderColor = palette.placeholder,
                                    placeholderOnColor = palette.placeholderOn,
                                    isPlayingProvider = { playing },
                                    isBufferingProvider = { false },
                                    onPrevious = {},
                                    onPlayPause = {},
                                    onNext = {},
                                    transportPlayPauseColors = palette.playPause,
                                    transportSkipColors = palette.skip,
                                    isShuffleEnabledProvider = { false },
                                    shuffleTransitionInProgress = false,
                                    repeatModeProvider = { 0 },
                                    isFavoriteProvider = { false },
                                    onShuffleToggle = {},
                                    onRepeatToggle = {},
                                    onFavoriteToggle = {},
                                    autoplayOnProvider = { settings.autoplaySimilarSongs },
                                    onAutoplayToggle = {},
                                    toggleGap = LocalDeckSpread.current.transport,
                                )
                                AudioStatsCaption(
                                    format = format,
                                    ink = palette.onBase,
                                    onClick = null,
                                    reserveSpace = settings.showPlayerFileInfo,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
    }
}

/**
 * Lays [content] out at this phone's full screen size, then scales it to the height it is given,
 * so a preview shows the screen as it is rather than squeezed into a smaller box. Touches stop here.
 */
@Composable
internal fun ScaledScreen(modifier: Modifier, content: @Composable () -> Unit) {
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    val screenHeight = configuration.screenHeightDp.dp
    Layout(
        content = {
            Box { content() }
            // Over the screen, taking every touch, so nothing in the preview reacts.
            Box(Modifier.pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            })
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val fullWidth = screenWidth.roundToPx()
        val fullHeight = screenHeight.roundToPx()
        val scale = if (constraints.hasBoundedHeight) constraints.maxHeight / fullHeight.toFloat()
            else constraints.maxWidth / fullWidth.toFloat()
        val width = (fullWidth * scale).toInt().coerceAtMost(constraints.maxWidth)
        val height = (fullHeight * scale).toInt()
        val screen = measurables[0].measure(Constraints.fixed(fullWidth, fullHeight))
        val shield = measurables[1].measure(Constraints.fixed(width, height))
        layout(width, height) {
            screen.placeWithLayer(0, 0) {
                scaleX = scale
                scaleY = scale
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
            }
            shield.place(0, 0)
        }
    }
}

/**
 * Six sample songs with drawn covers of different colours, for when nothing is loaded. The
 * covers are written once to the app's cache, so the player's own image loading and colour
 * extraction read them like any other cover.
 */
@Composable
internal fun rememberPreviewSamples(): ImmutableList<Song>? {
    val context = LocalContext.current
    val title = stringResource(R.string.settings_preview_sample_title)
    val artist = stringResource(R.string.settings_preview_sample_artist)
    val samples by produceState<ImmutableList<Song>?>(null, title, artist) {
        value = withContext(Dispatchers.IO) {
            SAMPLE_COVERS.mapIndexed { i, colours ->
                Song(
                    // Every other one from YouTube Music, so the source badges show both kinds.
                    id = if (i % 2 == 0) "preview:sample:$i" else "${`in`.melo.data.youtube.YTM_TRACK_PREFIX}preview_sample_$i",
                    title = "$title ${i + 1}",
                    artist = artist,
                    album = title,
                    quality = SAMPLE_QUALITY,
                    albumArtUriString = sampleCover(context, i, colours),
                    duration = SAMPLE_DURATION_MS,
                )
            }.let { persistentListOf(*it.toTypedArray()) }
        }
    }
    return samples
}

private fun sampleCover(context: Context, index: Int, colours: Pair<Int, Int>): String {
    val file = File(File(context.cacheDir, "settings_preview").apply { mkdirs() }, "cover_v1_$index.png")
    if (!file.exists()) {
        val size = 600
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), colours.first, colours.second, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null
        paint.color = android.graphics.Color.argb(70, 255, 255, 255)
        canvas.drawCircle(size * 0.68f, size * 0.36f, size * 0.22f, paint)
        paint.color = android.graphics.Color.argb(50, 0, 0, 0)
        canvas.drawCircle(size * 0.30f, size * 0.74f, size * 0.30f, paint)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
    return android.net.Uri.fromFile(file).toString()
}

private val SAMPLE_COVERS = listOf(
    0xFF1E6F8C.toInt() to 0xFF0B1F3A.toInt(),
    0xFFFF7A59.toInt() to 0xFF6A2C91.toInt(),
    0xFFF2C14E.toInt() to 0xFFB8321E.toInt(),
    0xFF5BC0A0.toInt() to 0xFF1D4E3A.toInt(),
    0xFF8E7CFF.toInt() to 0xFF24195C.toInt(),
    0xFFE85D8E.toInt() to 0xFF3A1230.toInt(),
)

private const val SAMPLE_DURATION_MS = 214_000L
private const val SAMPLE_POSITION_MS = 81_000L
private const val SAMPLE_FORMAT = "FLAC · 44.1 kHz · 16-bit"
private const val SAMPLE_QUALITY = "FLAC"
