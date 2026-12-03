package `in`.melo.tv

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOn
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.RepeatOneOn
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.ShuffleOn
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.presentation.components.player.PlayerMeshBackdrop
import kotlinx.coroutines.flow.SharedFlow

/** Full-screen Now Playing: artwork, the transport, and what plays next. */
@Composable
fun TvNowPlayingScreen(model: MeloModel, keys: SharedFlow<Int>, onClose: () -> Unit) {
    val playback by model.player.state.collectAsState()
    val track = playback.track ?: return
    val liked = rememberLiked(model, track)
    BackHandler(onBack = onClose)
    // The remote's own seek keys skip ten seconds, wherever focus is.
    LaunchedEffect(keys) {
        keys.collect { code ->
            val state = model.player.state.value
            when (code) {
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> model.player.seek((state.positionMs + 10_000).coerceAtMost(state.durationMs.coerceAtLeast(0)))
                KeyEvent.KEYCODE_MEDIA_REWIND -> model.player.seek((state.positionMs - 10_000).coerceAtLeast(0))
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize().background(TvGlass.Canvas)) {
        // The phone's full-player backdrop: the cover's colours blended into one mesh.
        PlayerMeshBackdrop(artworkUrl = tvArtwork(track.imageUrl, 300), modifier = Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f))),
            ),
        )
        Column(modifier = Modifier.fillMaxSize().padding(top = 44.dp, bottom = 12.dp)) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 72.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(44.dp),
            ) {
                TvArtwork(url = track.imageUrl, shape = RoundedCornerShape(14.dp), px = 800, modifier = Modifier.size(230.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(track.title, style = TvType.LargeTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(track.subtitle, style = TvType.Headline, color = TvGlass.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(18.dp))
                    TvProgress(positionMs = playback.positionMs, durationMs = playback.durationMs.takeIf { it > 0 } ?: track.durationMs)
                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.focusGroup(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TvRoundButton(
                            icon = if (playback.shuffle) Icons.Rounded.ShuffleOn else Icons.Rounded.Shuffle,
                            contentDescription = stringResource(R.string.tv_shuffle),
                            active = playback.shuffle,
                            onClick = { model.player.shuffle() },
                            size = 42.dp,
                        )
                        TvRoundButton(Icons.Rounded.SkipPrevious, stringResource(R.string.tv_previous), onClick = { model.player.previous() })
                        TvRoundButton(
                            icon = if (playback.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.tv_play_pause),
                            onClick = { model.player.toggle() },
                            size = 60.dp,
                            modifier = Modifier.tvInitialFocus(),
                        )
                        TvRoundButton(Icons.Rounded.SkipNext, stringResource(R.string.tv_next), onClick = { model.player.next() })
                        TvRoundButton(
                            icon = when (playback.repeat) {
                                Player.REPEAT_MODE_ONE -> Icons.Rounded.RepeatOneOn
                                Player.REPEAT_MODE_ALL -> Icons.Rounded.RepeatOn
                                else -> Icons.Rounded.Repeat
                            },
                            contentDescription = stringResource(R.string.tv_repeat),
                            active = playback.repeat != Player.REPEAT_MODE_OFF,
                            onClick = { model.player.repeat() },
                            size = 42.dp,
                        )
                        Spacer(Modifier.size(10.dp))
                        TvRoundButton(
                            icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = stringResource(R.string.tv_like),
                            active = liked,
                            onClick = { model.toggleFavorite(track) },
                            size = 42.dp,
                        )
                        TvRoundButton(
                            icon = Icons.Rounded.Radio,
                            contentDescription = stringResource(R.string.tv_radio),
                            onClick = { model.startRadioHere() },
                            size = 42.dp,
                        )
                    }
                }
            }
            val upNext = remember(playback.queue, playback.index) {
                playback.queue.withIndex().drop(playback.index + 1).take(40).toList()
            }
            if (upNext.isNotEmpty()) {
                TvShelf(title = stringResource(R.string.tv_up_next), items = upNext, key = { "${it.value.id}#${it.index}" }) { entry ->
                    TvLockup(
                        title = entry.value.title,
                        subtitle = entry.value.subtitle,
                        artworkUrl = entry.value.imageUrl,
                        onClick = { model.player.seekToItem(entry.index) },
                        width = 104.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun TvProgress(positionMs: Int, durationMs: Int) {
    val fraction = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f)),
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(Color.White))
        }
        Row(Modifier.fillMaxWidth()) {
            Text(tvDuration(positionMs) ?: "0:00", style = TvType.Caption, color = TvGlass.TextSecondary)
            Spacer(Modifier.weight(1f))
            Text(tvDuration(durationMs) ?: "", style = TvType.Caption, color = TvGlass.TextSecondary)
        }
    }
}
