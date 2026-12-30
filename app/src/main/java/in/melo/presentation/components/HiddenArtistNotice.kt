/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.melo.R
import `in`.melo.presentation.brutal.BrutalUndoBar
import `in`.melo.presentation.viewmodel.PlayerViewModel
import `in`.melo.ui.theme.isBrutalDesign

/** How long a snackbar of [SnackbarDuration.Long] stays, for the line that runs out along the bar. */
private const val NoticeMillis = 10_000L

/** Says that an artist was just hidden, with Undo, in each design's own notice. Drawn over the open player too. */
@Composable
internal fun HiddenArtistNotice(playerViewModel: PlayerViewModel, modifier: Modifier = Modifier) {
    val notice by playerViewModel.hiddenNotice.collectAsStateWithLifecycle()
    val message = notice?.let { stringResource(R.string.artist_hidden_message, it.artist.name) }
    UndoNotice(notice, message.orEmpty(), playerViewModel::undoHideArtist, playerViewModel::endHiddenNotice, modifier)
}

/** Says that the old searches were cleared, with Undo. */
@Composable
internal fun ClearedSearchesNotice(playerViewModel: PlayerViewModel, modifier: Modifier = Modifier) {
    val cleared by playerViewModel.clearedSearches.collectAsStateWithLifecycle()
    UndoNotice(cleared, stringResource(R.string.search_cleared), playerViewModel::undoClearSearches, playerViewModel::endClearedSearches, modifier)
}

/** One line with Undo while [notice] is there; [onEnd] when it leaves without it. */
@Composable
private fun <T : Any> UndoNotice(notice: T?, message: String, onUndo: (T) -> Unit, onEnd: (T) -> Unit, modifier: Modifier) {
    val host = remember { SnackbarHostState() }
    val undo = stringResource(R.string.common_undo)
    LaunchedEffect(notice) {
        val shown = notice ?: return@LaunchedEffect
        val result = host.showSnackbar(message, undo, duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) onUndo(shown) else onEnd(shown)
    }
    SnackbarHost(host, modifier) { data ->
        if (isBrutalDesign()) BrutalUndoBar(data.visuals.message, data::performAction, data::dismiss, NoticeMillis, wraps = true)
        else MeloSnackbar(data, maxLines = Int.MAX_VALUE)
    }
}
