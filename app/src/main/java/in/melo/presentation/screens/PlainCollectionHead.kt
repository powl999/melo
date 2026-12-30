/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import `in`.melo.R
import `in`.melo.presentation.components.MeloSearchField
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.utils.LocalPerformancePauses
import `in`.melo.presentation.utils.PerformancePause
import `in`.melo.sharedui.adaptive.currentWindowLayout
import `in`.melo.sharedui.adaptive.readableWidth
import `in`.melo.ui.theme.LocalMeloDarkTheme
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.isAppleDesign
import `in`.melo.utils.hoursAndMinutes

/**
 * The head of a list with no picture of its own, such as Liked songs: the page keeps the theme's
 * background and its songs start near the top. With no [icon] the name stands alone. [covers] are the newest pictures in the list, whose
 * colours the Melo look lets glow softly behind the name.
 */
@Immutable
internal class PlainHead(val icon: ImageVector?, val covers: List<String> = emptyList(), /** The Brutalist look gives it a coloured band. */ val banded: Boolean = false)

/** How far the page scrolls before its name has gone under the bar. */
internal val PlainHeadFold = 84.dp
private val GlowHeight = 300.dp
private const val GLOW_DARK = 0.5f
private const val GLOW_LIGHT = 0.34f
private const val COVER_GLOW_DARK = 0.7f
private const val COVER_GLOW_LIGHT = 0.45f

/** The colours of the newest covers, blurred beyond recognition and gone before the first song. */
@Composable
internal fun PlainHeadGlow(covers: List<String>, blurAllowed: Boolean, scrolled: () -> Float, stop: Float, strong: Boolean = false, seed: Color? = null) {
    if (covers.isEmpty() || isAppleDesign()) return
    val dark = LocalMeloDarkTheme.current
    val strength = if (strong) { if (dark) COVER_GLOW_DARK else COVER_GLOW_LIGHT } else if (dark) GLOW_DARK else GLOW_LIGHT
    if (!blurAllowed || Build.VERSION.SDK_INT < Build.VERSION_CODES.S || PerformancePause.BLUR in LocalPerformancePauses.current) {
        // Without blur the cover's own colour stands in for it.
        if (seed != null) Box(
            Modifier.fillMaxWidth().height(GlowHeight).graphicsLayer { alpha = strength * 0.7f * (1f - (scrolled() / stop).coerceIn(0f, 1f)) }
                .background(Brush.verticalGradient(listOf(seed, Color.Transparent))),
        )
        return
    }
    val context = LocalContext.current
    Box(
        Modifier.fillMaxWidth().height(GlowHeight).clipToBounds()
            .graphicsLayer {
                alpha = strength * (1f - (scrolled() / stop).coerceIn(0f, 1f))
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                drawRect(GlowMask, blendMode = BlendMode.DstIn)
            },
    ) {
        Row(Modifier.fillMaxSize().blur(72.dp, BlurredEdgeTreatment.Rectangle)) {
            covers.forEach { cover ->
                // A few pixels are enough for a colour.
                val request = remember(cover) { ImageRequest.Builder(context).data(cover).size(48).crossfade(true).build() }
                AsyncImage(request, contentDescription = null, Modifier.weight(1f).fillMaxHeight(), contentScale = ContentScale.Crop)
            }
        }
    }
}

private val GlowMask = Brush.verticalGradient(0f to Color.Black, 0.45f to Color.Black.copy(alpha = 0.75f), 1f to Color.Transparent)

/** The name of a list with no picture: beside its tile in the Melo look, large and alone in the Apple one. */
@Composable
internal fun PlainCollectionHead(head: PlainHead, title: String, subtitle: String, meta: String, top: Dp) {
    val colors = MaterialTheme.colorScheme
    val alone = isAppleDesign() || head.icon == null
    val words: @Composable () -> Unit = {
        Text(
            title, Modifier.semantics { heading() },
            style = if (alone) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) Text(
            subtitle, style = MaterialTheme.typography.titleMedium, color = colors.primary, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(meta, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1)
    }
    if (alone) Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = top + 4.dp, bottom = 8.dp)) { words() }
    else Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = top + 8.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(72.dp).clip(MeloLayout.PanelShape).background(colors.primary), contentAlignment = Alignment.Center) {
            head.icon?.let { Icon(it, contentDescription = null, Modifier.size(32.dp), tint = colors.onPrimary) }
        }
        Column(Modifier.weight(1f)) { words() }
    }
}

/** The size of the cover at a page's head: beside the name in the Melo look, over it in the Apple one. */
@Composable
internal fun collectionCoverSize(): Dp {
    val window = currentWindowLayout
    return if (isAppleDesign()) minOf(window.width * 0.6f, window.height * 0.34f, 280.dp).coerceAtLeast(128.dp)
    else minOf(window.width * 0.4f, window.height * 0.36f, 220.dp).coerceAtLeast(112.dp)
}

/** The head of an album or a playlist, its cover shown whole and clear of the bar's buttons. */
@Composable
internal fun CoverCollectionHead(cover: String?, title: String, subtitle: String, meta: String, top: Dp, size: Dp) {
    val colors = MaterialTheme.colorScheme
    val apple = isAppleDesign()
    val align = if (apple) TextAlign.Center else TextAlign.Start
    val picture: @Composable () -> Unit = {
        val shape = if (apple) MeloLayout.CardShape else MeloLayout.PanelShape
        SmartImage(cover, contentDescription = null, shape = shape, modifier = Modifier.shadow(14.dp, shape).size(size))
    }
    val words: @Composable () -> Unit = {
        Text(
            title, Modifier.semantics { heading() },
            // A long name takes a smaller size rather than losing its end.
            style = if (title.length > 26) MaterialTheme.typography.titleLarge else if (apple) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold, color = colors.onSurface, textAlign = align, maxLines = if (apple) 2 else 4, overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) Text(
            subtitle, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleMedium,
            color = if (apple) colors.primary else colors.onSurface.copy(alpha = 0.88f), textAlign = align, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Text(
            meta, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium,
            color = if (apple) colors.onSurfaceVariant else colors.onSurface.copy(alpha = 0.7f), textAlign = align, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
    if (apple) Column(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = top + 4.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        picture()
        Column(Modifier.padding(top = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) { words() }
    } else Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = top + 8.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom,
    ) {
        picture()
        Column(Modifier.weight(1f)) { words() }
    }
}

/** How long a list plays, as words: "33 min", "2 h 41 min". */
@Composable
internal fun runtimeText(milliseconds: Long): String {
    val (hours, minutes) = hoursAndMinutes(milliseconds)
    return if (hours == 0) stringResource(R.string.sleep_timer_minutes_short, minutes) else stringResource(R.string.sleep_timer_hours_minutes_short, hours, minutes)
}

/** The Apple look's head controls: a field that is always there, then Play and Shuffle side by side. */
@Composable
internal fun PlainHeadControls(onPlay: () -> Unit, onShuffle: () -> Unit, enabled: Boolean, search: PlayRowSearch?) {
    val focus = LocalFocusManager.current
    BackHandler(search?.query?.isNotEmpty() == true) {
        search?.onQueryChange?.invoke("")
        focus.clearFocus()
    }
    Column(
        Modifier.readableWidth(MeloLayout.PlayRowMaxWidth).padding(horizontal = 16.dp).padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (search != null) MeloSearchField(
            search.query, search.onQueryChange, { focus.clearFocus() }, stringResource(R.string.playlist_filter_hint), Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HeadButton(MeloIcons.PlayArrow, stringResource(R.string.common_play), enabled, onPlay)
            HeadButton(MeloIcons.Shuffle, stringResource(R.string.common_shuffle), enabled, onShuffle)
        }
    }
}

@Composable
private fun RowScope.HeadButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.weight(1f).heightIn(min = 48.dp).graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .clip(MeloLayout.CardShape).background(colors.surfaceContainerHigh)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, Modifier.size(20.dp), tint = colors.primary)
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
