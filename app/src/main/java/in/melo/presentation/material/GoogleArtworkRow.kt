/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.size.Size
import `in`.melo.R
import `in`.melo.presentation.components.LocalCompactLists
import `in`.melo.presentation.components.SmartImage
import `in`.melo.presentation.icons.MeloIcons

/** An album, artist, playlist or show in a list: its cover, its name, and what it is. */
@Composable
internal fun GoogleArtworkRow(
    title: String,
    subtitle: String,
    image: Any?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    /** An artist's picture. */
    round: Boolean = false,
    loading: Boolean = false,
    selected: Boolean = false,
    selectionIndex: Int? = null,
    /** Beside the name: a folder, or where the item comes from. */
    badge: (@Composable () -> Unit)? = null,
    subtitleLines: Int = 1,
    /** Before the second line, such as a tick. */
    mark: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val compact = LocalCompactLists.current
    val cover = if (compact) GoogleTokens.RowCoverCompact else GoogleTokens.RowCover
    val shape = if (round) GoogleTokens.Round else GoogleTokens.Cover
    if (loading) {
        GoogleSkeleton(modifier.fillMaxWidth().height(if (compact) GoogleTokens.RowCompactHeight else GoogleTokens.RowMinHeight), googleRowShape())
        return
    }
    GoogleRow(
        modifier = modifier,
        active = selected,
        chosen = true.takeIf { selected },
        onClick = onClick,
        onLongClick = onLongClick,
        minHeight = if (compact) GoogleTokens.RowCompactHeight else GoogleTokens.RowMinHeight,
        endPadding = if (trailing != null) 4.dp else 16.dp,
    ) {
        if (selected) Box(
            Modifier.size(cover).clip(GoogleTokens.Round).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            if (selectionIndex != null) Text(selectionIndex.toString(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimary)
            else Icon(MeloIcons.Check, stringResource(R.string.common_selected), tint = MaterialTheme.colorScheme.onPrimary)
        } else Box(Modifier.size(cover)) {
            val px = with(LocalDensity.current) { cover.roundToPx() }
            SmartImage(model = image, contentDescription = null, shape = shape, targetSize = Size(px, px), modifier = Modifier.fillMaxSize())
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    title, Modifier.weight(1f, fill = false),
                    style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                badge?.invoke()
            }
            if (subtitle.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                mark?.invoke()
                Text(
                    subtitle, style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    color = googleSupportingColor(selected), maxLines = subtitleLines, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}
