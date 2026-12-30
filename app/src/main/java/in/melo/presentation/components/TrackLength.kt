/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import `in`.melo.data.model.Song
import `in`.melo.utils.trackLength

/** A song's length at the end of its row; nothing where it is not known. */
@Composable
internal fun TrackLength(song: Song, color: Color) {
    val text = trackLength(song.duration)
    if (text.isNotEmpty()) Text(text, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodySmall, color = color, maxLines = 1, softWrap = false)
}
