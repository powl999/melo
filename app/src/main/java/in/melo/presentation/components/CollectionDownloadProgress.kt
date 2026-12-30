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
import `in`.melo.ui.theme.MeloLayout
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.melo.R
import `in`.melo.data.Music
import `in`.melo.presentation.viewmodel.PlayerViewModel
import `in`.melo.playback.downloadProgressText

@Composable
fun CollectionDownloadButton(ui: PlayerViewModel, item: Music) {
    val collections by ui.downloadCollections.collectAsStateWithLifecycle()
    val preparations by ui.downloadPreparations.collectAsStateWithLifecycle()
    val progress = collections[item.id]
    val complete = progress?.isComplete == true
    val requested = progress != null || item.id in preparations
    MeloTonalIconButton(
        onClick = { ui.toggleDownloadItem(item) },
        colors = if (complete) IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
        ) else IconButtonDefaults.filledTonalIconButtonColors(),
    ) {
        Icon(if (complete) MeloIcons.Downloaded else MeloIcons.DownloadForOffline,
            stringResource(if (complete) R.string.download_remove else if (requested) R.string.download_cancel else R.string.download_action))
    }
}

@Composable
fun CollectionDownloadProgress(ui: PlayerViewModel, item: Music) {
    val collections by ui.downloadCollections.collectAsStateWithLifecycle()
    val preparations by ui.downloadPreparations.collectAsStateWithLifecycle()
    // Google's page has no margin of its own around its header.
    val edge = if (`in`.melo.ui.theme.isMaterialDesign() || `in`.melo.ui.theme.isBrutalDesign()) MeloLayout.PageGutter else 0.dp
    if (item.id in preparations) {
        Column(Modifier.fillMaxWidth().padding(horizontal = edge, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
            Text(stringResource(R.string.download_preparing), style = MaterialTheme.typography.labelMedium)
            MeloProgressBar(modifier = Modifier.fillMaxWidth())
        }
        return
    }
    val progress = collections[item.id] ?: return
    if (progress.isComplete) return
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(horizontal = edge, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(MeloLayout.Space2)) {
        Text(downloadProgressText(context, progress.percent, progress.completed, progress.total, progress.remainingSeconds),
            style = MaterialTheme.typography.labelMedium)
        MeloProgressBar(progress = { progress.percent / 100f }, modifier = Modifier.fillMaxWidth())
        if (progress.paused) Text(stringResource(R.string.download_waiting_network), style = MaterialTheme.typography.bodySmall)
        if (progress.failed) MeloButton(
            text = stringResource(R.string.download_retry_needed),
            onClick = { ui.downloadItem(item) },
            size = MeloButtonSize.Medium,
            style = MeloButtonStyle.Text,
        )
    }
}
