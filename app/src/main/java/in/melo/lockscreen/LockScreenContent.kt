/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.lockscreen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import `in`.melo.R
import `in`.melo.data.model.SyncedLine
import `in`.melo.data.preferences.AppSettings
import `in`.melo.presentation.components.player.ScaledScreen
import `in`.melo.presentation.utils.LocalReducedMotion
import `in`.melo.presentation.utils.observeReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** The lock screen player itself: what [link] plays, in the look [settings] ask for. */
@Composable
internal fun LockScreenContent(
    link: LockScreenLink,
    settings: AppSettings,
    torchOn: Boolean,
    onTorch: () -> Unit,
    onCamera: () -> Unit,
    onUnlock: () -> Unit,
    onOpenMelo: () -> Unit,
) {
    val look = remember(settings) { LockScreenLook.of(settings) }
    val real by rememberLockSong(link)
    val song = real?.let { if (look.hideDetails) it.withoutDetails(stringResource(R.string.lock_screen_hidden_song)) else it } ?: return
    val position = rememberLockPosition(link, song)
    val lines = if (look.hideDetails) null else rememberLockLines(song, settings)
    val line = rememberLockLine(link, song, lines)
    var lyricsOpen by rememberSaveable { mutableStateOf(false) }
    val now = rememberLockTime()
    val live = rememberInFront()
    val actions = remember(link, onTorch, onCamera, onUnlock, onOpenMelo) {
        LockActions(
            link::toggle, link::next, link::previous, link::seek, link::like, link::shuffle, link::repeat,
            { lyricsOpen = !lyricsOpen }, onTorch, onCamera, onUnlock, onOpenMelo,
        )
    }
    LockTheme {
        LockFacePage(
            LockUi(look, song, position, now, lines, line, lyricsOpen && lines != null, torchOn, live, actions, `in`.melo.data.preferences.lockLyricsScale(settings.lyricsTextScale)),
            Modifier.lockSwipes(onUp = onUnlock, onNext = link::next, onPrevious = link::previous),
        )
    }
}

/** Colours for what a face leaves to Material, such as a press. It never touches the app's own theme. */
@Composable
private fun LockTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalReducedMotion provides observeReducedMotion()) {
        MaterialTheme(darkColorScheme(), content = content)
    }
}

private fun LockSong.withoutDetails(name: String) = copy(title = name, artist = "", artworkUrl = null, item = null)

/** The time, moved on at each minute and as soon as the screen lights up. */
@Composable
private fun rememberLockTime(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(MINUTE_MS - now % MINUTE_MS)
            }
        }
    }
    return now
}

@Composable
private fun rememberInFront(): Boolean {
    val state by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    return state.isAtLeast(Lifecycle.State.RESUMED)
}

/** Up unlocks and sideways skips; the page follows the finger and settles back if it is let go early. */
@Composable
private fun Modifier.lockSwipes(onUp: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit): Modifier {
    val scope = rememberCoroutineScope()
    val forwardIsLeft = LocalLayoutDirection.current == LayoutDirection.Ltr
    val moved = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val up by rememberUpdatedState(onUp)
    val next by rememberUpdatedState(onNext)
    val previous by rememberUpdatedState(onPrevious)
    return fillMaxSize().pointerInput(forwardIsLeft) {
        val far = 96.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var total = Offset.Zero
            // A drag the scrubber has taken is not offered here.
            val start = awaitTouchSlopOrCancellation(down.id) { change, over -> change.consume(); total = over } ?: return@awaitEachGesture
            val upright = abs(total.y) > abs(total.x)
            val finished = drag(start.id) { change ->
                total += change.positionChange()
                change.consume()
                val shown = if (upright) Offset(0f, total.y.coerceAtMost(0f)) else Offset(total.x * 0.35f, 0f)
                scope.launch { moved.snapTo(shown) }
            }
            if (finished) when {
                upright && total.y < -far -> up()
                !upright && total.x < -far -> if (forwardIsLeft) next() else previous()
                !upright && total.x > far -> if (forwardIsLeft) previous() else next()
            }
            scope.launch { moved.animateTo(Offset.Zero, spring(stiffness = 500f)) }
        }
    }.graphicsLayer {
        translationX = moved.value.x
        translationY = moved.value.y * 0.5f
        alpha = 1f - (-moved.value.y / size.height).coerceIn(0f, 0.6f)
    }
}

/** The lock screen as [settings] would draw it, for Settings: at the phone's own size, scaled down, taking no touches. */
@Composable
internal fun LockScreenPreview(settings: AppSettings, title: String, artist: String, artworkUrl: String?, modifier: Modifier = Modifier) {
    val look = remember(settings) { LockScreenLook.of(settings) }
    val description = stringResource(R.string.settings_lock_screen_preview_description)
    val sung = listOf(R.string.lock_screen_sample_line_1, R.string.lock_screen_sample_line_2, R.string.lock_screen_sample_line_3, R.string.lock_screen_sample_line_4)
        .mapIndexed { at, text -> SyncedLine(at * 4_000, stringResource(text)) }
    val position = remember { mutableLongStateOf(SAMPLE_POSITION_MS) }
    val song = LockSong("preview", title, artist, artworkUrl, SAMPLE_LENGTH_MS, playing = true, liked = true)
    val shown = if (look.hideDetails) song.withoutDetails(stringResource(R.string.lock_screen_hidden_song)) else song
    ScaledScreen(modifier.clearAndSetSemantics { contentDescription = description }) {
        LockTheme {
            LockFacePage(
                LockUi(
                    look, shown, position, rememberLockTime(), LockLines("preview", sung).takeIf { !look.hideDetails }, 1,
                    lyricsOpen = false, torchOn = false, live = false, actions = LockActions(),
                    lyricsScale = `in`.melo.data.preferences.lockLyricsScale(settings.lyricsTextScale),
                ),
            )
        }
    }
}

private const val MINUTE_MS = 60_000L
private const val SAMPLE_POSITION_MS = 74_000L
private const val SAMPLE_LENGTH_MS = 201_000L
