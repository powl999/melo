/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.melo.R
import `in`.melo.data.youtube.AutoplayStyles
import `in`.melo.presentation.icons.MeloIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Where autoplay's songs begin in the queue: the styles YouTube offers for its radio ("Popular",
 * "Deep cuts" ...) when the playing song has some, and otherwise the "Autoplay" heading. The two
 * cross-fade into each other. Autoplay itself is switched from the toggle row under the queue.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QueueAutoplaySection(
    enabled: Boolean,
    seedVideoId: String?,
    onStyle: (String?) -> Unit,
    onSwitch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val offer by AutoplayStyles.offer.collectAsStateWithLifecycle()
    val chosen by AutoplayStyles.chosen.collectAsStateWithLifecycle()
    LaunchedEffect(seedVideoId, enabled) {
        if (enabled && seedVideoId != null) withContext(Dispatchers.IO) { AutoplayStyles.show(seedVideoId) }
    }
    val styles = offer?.takeIf { it.songId == seedVideoId }?.styles.orEmpty()
    val showChips = enabled && styles.size > 1
    val reduced = `in`.melo.presentation.utils.LocalReducedMotion.current
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        val shown = AutoplayStyles.shownId(styles) ?: styles.firstOrNull { it.isDefault }?.id
        `in`.melo.presentation.brutal.BrutalQueueAutoplay(
            on = enabled,
            onSwitch = onSwitch,
            styles = if (!showChips) emptyList() else styles.map { style ->
                `in`.melo.presentation.brutal.BrutalChoice(style.label, style.id == shown) { onStyle(style.id) }
            },
            modifier = modifier,
        )
        return
    }
    val google = `in`.melo.ui.theme.isMaterialDesign()
    Column(modifier.fillMaxWidth()) {
    // Google names the group whether or not it has styles to choose from.
    if (google) `in`.melo.presentation.material.GoogleGroupLabel(
        stringResource(R.string.queue_autoplay_title), Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
    )
    AnimatedContent(
        targetState = showChips,
        transitionSpec = {
            if (reduced) EnterTransition.None togetherWith ExitTransition.None
            else fadeIn(tween(220)) togetherWith fadeOut(tween(220))
        },
        modifier = Modifier.fillMaxWidth(),
        label = "queueAutoplayHeading",
    ) { chips ->
        if (chips) {
            val shown = AutoplayStyles.shownId(styles).takeIf { chosen != null } ?: styles.firstOrNull { it.isDefault }?.id
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(top = if (google) 0.dp else 16.dp, bottom = 8.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(styles, key = { it.id }) { style ->
                    val selected = style.id == (AutoplayStyles.shownId(styles) ?: shown)
                    // The theme's own chip, as on Search and Library: Material's filter chip under
                    // Google, glass under Melo and Apple, an outlined sticker under Neo-Brutalism.
                    MeloChip(label = style.label, selected = selected, onClick = { onStyle(style.id) })
                }
            }
        } else if (google) {
            Text(
                stringResource(R.string.queue_autoplay_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
            )
        } else {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(MeloIcons.Infinity, null, tint = queueInk(0.75f), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.queue_autoplay_title), style = MaterialTheme.typography.titleMedium, color = queueInk())
                    Text(
                        stringResource(R.string.queue_autoplay_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = queueInk(0.55f),
                    )
                }
            }
        }
    }
    }
}
