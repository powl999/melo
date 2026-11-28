package `in`.melo.auto.car

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil.compose.AsyncImage
import `in`.melo.MeloModel

/**
 * The car's now-playing panel: the cover, the title and large controls, sized to be hit at a
 * glance while driving. It sits beside Melo's own interface on a wide car screen.
 */
@Composable
internal fun CarNowPlaying(model: MeloModel, modifier: Modifier = Modifier) {
    val ui = model.ui
    val state by ui.stablePlayerState.collectAsStateWithLifecycle()
    val position by ui.currentPlaybackPosition.collectAsStateWithLifecycle()
    val favorite by ui.isCurrentSongFavorite.collectAsStateWithLifecycle()
    val song = state.currentSong
    val colors = MaterialTheme.colorScheme

    Column(
        modifier.fillMaxHeight().background(colors.surfaceContainer).padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.weight(1f, fill = false).aspectRatio(1f).clip(RoundedCornerShape(20.dp)).background(colors.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            if (song?.albumArtUriString != null) {
                AsyncImage(song.albumArtUriString, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Rounded.MusicNote, null, Modifier.size(72.dp), tint = colors.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            song?.title ?: "Melo", style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
            color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(
            song?.artist.orEmpty(), style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
            color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
        val duration = state.totalDuration.takeIf { it > 0 } ?: song?.duration ?: 0L
        LinearProgressIndicator(
            progress = { if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Control(Icons.Rounded.SkipPrevious, "Previous", 36.dp) { ui.previousSong() }
            FilledIconButton(
                onClick = { ui.playPause() }, modifier = Modifier.size(84.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
            ) {
                Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    if (state.isPlaying) "Pause" else "Play", Modifier.size(48.dp))
            }
            Control(Icons.Rounded.SkipNext, "Next", 36.dp) { ui.nextSong() }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Control(Icons.Rounded.Shuffle, "Shuffle", 28.dp, active = state.isShuffleEnabled) { ui.toggleShuffle() }
            Control(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Like", 28.dp, active = favorite) { ui.toggleFavorite() }
            Control(
                if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat", 28.dp,
                active = state.repeatMode != Player.REPEAT_MODE_OFF,
            ) { ui.cycleRepeatMode() }
        }
    }
}

@Composable
private fun Control(icon: ImageVector, label: String, size: Dp, active: Boolean? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    IconButton(onClick = onClick, modifier = Modifier.size(size + 32.dp)) {
        Icon(icon, label, Modifier.size(size), tint = when (active) {
            true -> colors.primary
            false -> colors.onSurfaceVariant
            null -> colors.onSurface
        })
    }
}
