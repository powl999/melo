/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import `in`.melo.presentation.screens.episodeLine
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.size.Size
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.sharedui.components.longPressMenuClickable

/** A show as a square cover, or an episode as a wide one that plays, with its words under it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GooglePodcastCard(item: Music, episode: Boolean, onClick: () -> Unit, onLongPress: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.width(if (episode) 216.dp else 132.dp)
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress, interactionSource = source),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(if (episode) 16f / 9f else 1f).clip(GoogleTokens.Group)
                .background(colors.surfaceContainerHigh).indication(source, ripple()),
        ) {
            SmartImage(item.imageUrl, contentDescription = null, targetSize = EpisodeArt, modifier = Modifier.fillMaxSize())
            if (episode) FilledIconButton(
                onClick, modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(GoogleTokens.Target),
                shapes = IconButtonShapes(GoogleTokens.Tile, GoogleTokens.Cover),
            ) { Icon(MeloIcons.PlayArrow, stringResource(R.string.podcasts_play_episode)) }
        }
        Column {
            Text(item.title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val line = if (episode) episodeLine(item) else item.subtitle
            if (line.isNotBlank()) Text(line, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A row on its own that opens another page. */
@Composable
internal fun GoogleEntryRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit, tone: GoogleTone = GoogleTone.SECONDARY) {
    GoogleRow(onClick = onClick) {
        GoogleIconDisc(icon, tone)
        GoogleRowText(title, subtitle)
        Icon(MeloIcons.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val EpisodeArt = Size(640, 640)
