package `in`.melo.auto.car

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.JamController
import `in`.melo.ui.glass.meloGlass
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.controlFill
import `in`.melo.ui.theme.secondaryLabel

/**
 * The player over the whole car screen: the cover large, the controls large, and the Jam beside
 * them (start it, its QR code to scan, who joined, end it).
 */
@Composable
internal fun CarNowPlayingFull(model: MeloModel, headerStart: Dp = 0.dp, headerHeight: Dp = 72.dp, headerEnd: Dp = 0.dp, onQueue: () -> Unit = {}, onClose: () -> Unit) {
    val ui = model.ui
    val state by ui.stablePlayerState.collectAsStateWithLifecycle()
    val position by ui.currentPlaybackPosition.collectAsStateWithLifecycle()
    val jam by JamController.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val song = state.currentSong
    val duration = state.totalDuration.takeIf { it > 0 } ?: song?.duration ?: 0L
    var members by remember { mutableStateOf(false) }
    val liveNow = jam is JamController.State.Live
    androidx.compose.runtime.LaunchedEffect(liveNow) { members = liveNow }

    BoxWithConstraints(Modifier.fillMaxSize()) {
    val screenHeight = maxHeight
    // A header, the title large on the left, the cover on the right, a thin progress line and the
    // controls along the bottom, in Melo's colours and controls. The Jam's panel takes the
    // cover's place while it is open.
    Column(Modifier.fillMaxSize().padding(start = MeloLayout.Space5, end = MeloLayout.Space5, bottom = MeloLayout.Space5)) {
        Row(Modifier.fillMaxWidth().height(headerHeight).padding(start = headerStart, end = headerEnd).zIndex(1f), verticalAlignment = Alignment.CenterVertically) {
            Plain(Icons.Rounded.KeyboardArrowDown, 48.dp, onClick = onClose)
            Text("Melo", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface,
                modifier = Modifier.padding(start = MeloLayout.Space2).weight(1f))
            Plain(Icons.AutoMirrored.Rounded.QueueMusic, 48.dp, onClick = onQueue)
            Spacer(Modifier.width(MeloLayout.Space2))
            JamButton(jam) { if (jam is JamController.State.Live) members = !members else JamController.start(context) }
        }
        Row(Modifier.weight(1f).fillMaxWidth().padding(vertical = MeloLayout.Space3), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = MeloLayout.Space6)) {
                Text(song?.title ?: "Melo", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = colors.onSurface,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 38.sp)
                Spacer(Modifier.height(MeloLayout.Space1))
                Text(song?.artist.orEmpty(), fontSize = 20.sp, color = colors.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true).clip(RoundedCornerShape(MeloLayout.CornerCard))
                .background(colors.controlFill)) {
                if (song?.albumArtUriString != null) AsyncImage(song.albumArtUriString, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // A thin line on a tall touch area: a tap moves the song to that point.
            Box(
                Modifier.weight(1f).height(40.dp).pointerInput(duration) {
                    detectTapGestures { offset ->
                        if (duration > 0) ui.seekTo((offset.x / size.width * duration).toLong())
                    }
                },
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(colors.controlFill)) {
                    val fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
                    Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(colors.primary))
                }
            }
            Text("${clock(position)} / ${clock(duration)}", fontSize = 15.sp, color = colors.onSurface,
                modifier = Modifier.padding(start = MeloLayout.Space4))
        }
        Spacer(Modifier.height(MeloLayout.Space4))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // Play as a wide pill, as Android Auto's players have it.
            // Melo's round play button.
            Box(Modifier.size(64.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color.White).clickable { ui.playPause() },
                contentAlignment = Alignment.Center) {
                Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, Modifier.size(34.dp), tint = androidx.compose.ui.graphics.Color.Black)
            }
            Spacer(Modifier.width(MeloLayout.Space4))
            Plain(Icons.Rounded.SkipPrevious, 56.dp) { ui.previousSong() }
            Plain(Icons.Rounded.SkipNext, 56.dp) { ui.nextSong() }
            Spacer(Modifier.weight(1f))
            // Liked songs: a plus to add the song, a tick once it is in (a tap takes it out again).
            val liked by ui.isCurrentSongFavorite.collectAsStateWithLifecycle()
            Toggle(if (liked) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline, liked) { ui.toggleFavorite() }
            Toggle(Icons.Rounded.Shuffle, state.isShuffleEnabled) { ui.toggleShuffle() }
            Toggle(if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                state.repeatMode != Player.REPEAT_MODE_OFF) { ui.cycleRepeatMode() }
        }
    }
    // The Jam's dropdown, under its button and over the player: its QR code, who is in, the way to end it.
    val live = jam as? JamController.State.Live
    if (members && live != null) {
        val wide = maxWidth > 700.dp
        val qr = minOf(if (wide) 180.dp else 200.dp, screenHeight - headerHeight - 150.dp).coerceAtLeast(120.dp)
        Row(
            Modifier.align(Alignment.TopEnd).padding(top = headerHeight, end = headerEnd + MeloLayout.Space5)
                .meloGlass(RoundedCornerShape(MeloLayout.CornerPanel), carriesText = true).padding(MeloLayout.Space3),
            verticalAlignment = Alignment.Top,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.jam_scan), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                Spacer(Modifier.height(MeloLayout.Space2))
                QrCode(live.session.joinUrl, Modifier.size(qr))
            }
            Spacer(Modifier.width(MeloLayout.Space3))
            Column(Modifier.width(180.dp)) {
                live.session.members.take(5).forEach { member ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(28.dp).clip(CircleShape).background(colors.controlFill), contentAlignment = Alignment.Center) {
                            if (member.imageUrl != null) AsyncImage(member.imageUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else Text(member.name.take(1), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                        }
                        Text(member.name, fontSize = 14.sp, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = MeloLayout.Space2).weight(1f))
                    }
                }
                if (live.session.members.size > 5) Text("+${live.session.members.size - 5}", fontSize = 13.sp, color = colors.secondaryLabel)
                Row(
                    Modifier.padding(top = MeloLayout.Space2).fillMaxWidth().height(40.dp).clip(CircleShape).background(colors.primary)
                        .clickable { members = false; JamController.end(context) },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Close, null, Modifier.size(18.dp), tint = colors.onPrimary)
                    Spacer(Modifier.width(MeloLayout.Space2))
                    Text(stringResource(R.string.jam_end), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onPrimary)
                }
            }
        }
    }
    }
}

@Composable
private fun JamButton(jam: JamController.State, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val live = jam is JamController.State.Live
    Row(
        Modifier.height(48.dp).clip(CircleShape).background(if (live) colors.primary else Color.Transparent)
            .then(if (live) Modifier else Modifier.border(1.5.dp, colors.onSurface.copy(alpha = 0.6f), CircleShape)).clickable(onClick = onClick)
            .padding(horizontal = MeloLayout.Space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Groups, null, Modifier.size(24.dp), tint = if (live) colors.onPrimary else colors.onSurface)
        Spacer(Modifier.width(MeloLayout.Space2))
        Text(if (jam is JamController.State.Live) "Jam · ${jam.session.members.size}" else stringResource(R.string.jam_start), fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
            color = if (live) colors.onPrimary else colors.onSurface)
    }
}

/** The Jam's QR code and who is in it, on glass. */
@Composable
internal fun JamPanel(jam: JamController.State, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.meloGlass(RoundedCornerShape(MeloLayout.CornerPanel), carriesText = true).padding(MeloLayout.Space4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (jam) {
            JamController.State.Starting -> Text(stringResource(R.string.jam_starting), fontSize = 16.sp, color = colors.secondaryLabel)
            is JamController.State.Failed -> Text(jam.message, fontSize = 15.sp, color = colors.onSurface)
            is JamController.State.Live -> {
                Text(stringResource(R.string.jam_scan), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                Spacer(Modifier.height(MeloLayout.Space2))
                QrCode(jam.session.joinUrl, Modifier.fillMaxWidth().aspectRatio(1f))
                Spacer(Modifier.height(MeloLayout.Space3))
                Text(stringResource(R.string.jam_members, jam.session.members.size), fontSize = 14.sp, color = colors.secondaryLabel)
                Spacer(Modifier.height(MeloLayout.Space2))
                jam.session.members.forEach { member ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(32.dp).clip(CircleShape).background(colors.controlFill), contentAlignment = Alignment.Center) {
                            if (member.imageUrl != null) AsyncImage(member.imageUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else Text(member.name.take(1), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                        }
                        Text(member.name, fontSize = 15.sp, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = MeloLayout.Space2).weight(1f))
                    }
                }
            }
            JamController.State.Off -> Unit
        }
    }
}

/** A QR code drawn in black on white, with its quiet zone, for any phone camera. */
@Composable
internal fun QrCode(text: String, modifier: Modifier) {
    val bitmap = remember(text) {
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 512, 512, mapOf(EncodeHintType.MARGIN to 2))
        val pixels = IntArray(matrix.width * matrix.height) { index ->
            if (matrix.get(index % matrix.width, index / matrix.width)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        }
        Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    Image(bitmap, null, modifier.clip(RoundedCornerShape(MeloLayout.CornerCard)).background(Color.White))
}

/** An icon with no fill around it, the secondary controls' look. */
@Composable
private fun Plain(icon: ImageVector, size: Dp, onClick: () -> Unit) {
    Box(Modifier.size(size).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.55f), tint = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun Big(icon: ImageVector, size: Dp, filled: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(size).clip(CircleShape).background(if (filled) colors.primary else colors.controlFill).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.55f), tint = if (filled) colors.onPrimary else colors.onSurface)
    }
}

@Composable
private fun Toggle(icon: ImageVector, on: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(56.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(30.dp), tint = if (on) colors.primary else colors.secondaryLabel)
    }
}

private fun clock(ms: Long): String {
    val seconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
