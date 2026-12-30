/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.theme.MeloAlpha
import `in`.melo.ui.theme.MeloLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.ui.theme.GoogleSansRounded
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape

@Composable
fun DismissUndoBar(
    modifier: Modifier = Modifier,
    onUndo: () -> Unit,
    onClose: () -> Unit,
    durationMillis: Long
) {
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalUndoBar(stringResource(R.string.playlist_dismissed_message), onUndo, onClose, durationMillis, modifier)
        return
    }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(key1 = onUndo) {
        progress.snapTo(1f)
        progress.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = durationMillis.toInt(),
                easing = LinearEasing
            )
        )
    }

    // The same notice as every other passing message in the app.
    Box(modifier = modifier.meloNoticeSurface(CircleShape)) {
        Box(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    modifier = Modifier.padding(start = MeloLayout.Space3),
                    text = stringResource(R.string.playlist_dismissed_message),
                    style = MaterialTheme.typography.titleSmall
                        .copy(
                            fontFamily = GoogleSansRounded
                        ),
                    color = meloNoticeInk()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MeloButton(
                        text = stringResource(R.string.common_undo),
                        onClick = onUndo,
                        size = MeloButtonSize.Medium,
                        style = MeloButtonStyle.Tonal,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                    MeloIconButton(
                        icon = MeloIcons.Close,
                        contentDescription = stringResource(R.string.common_close),
                        onClick = onClose,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = MeloAlpha.Secondary),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(fraction = progress.value.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = MeloAlpha.Divider),
                        shape = (if (`in`.melo.ui.theme.MeloDesign.material) `in`.melo.ui.theme.materialCornerShape(12.dp) else `in`.melo.ui.theme.meloSquircle(
                            cornerRadiusTR = 12.dp,
                            smoothnessAsPercentTL = 60,
                            cornerRadiusTL = 12.dp,
                            smoothnessAsPercentTR = 60,
                            cornerRadiusBR = 12.dp,
                            smoothnessAsPercentBL = 60,
                            cornerRadiusBL = 12.dp,
                            smoothnessAsPercentBR = 60
                        ))
                    )
            )
        }
    }
}
