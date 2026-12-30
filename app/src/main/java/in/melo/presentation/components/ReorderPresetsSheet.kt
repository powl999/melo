/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.ui.graphics.graphicsLayer
import `in`.melo.ui.theme.MeloMotion
import `in`.melo.ui.glass.MeloAlertDialog
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.icons.meloPainter
import `in`.melo.ui.theme.MeloAlpha
import `in`.melo.ui.theme.MeloLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumExtendedFloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import `in`.melo.R
import `in`.melo.data.equalizer.EqualizerPreset
import `in`.melo.ui.theme.GoogleSansRounded
import kotlinx.coroutines.launch
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ReorderPresetsSheet(
    visible: Boolean,
    allAvailablePresets: List<EqualizerPreset>,
    pinnedPresetsNames: List<String>,
    onSave: (List<String>) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    var showResetDialog by remember { mutableStateOf(false) }

    if (showResetDialog) {
        MeloAlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.equalizer_reset_presets_title)) },
            text = { Text(stringResource(R.string.equalizer_reset_presets_message)) },
            confirmButton = {
                MeloButton(
                    text = stringResource(R.string.common_reset),
                    onClick = {
                        onReset()
                        showResetDialog = false
                        onDismiss()
                    },
                    size = MeloButtonSize.Medium,
                )
            },
            dismissButton = {
                MeloButton(
                    text = stringResource(R.string.common_cancel),
                    onClick = { showResetDialog = false },
                    size = MeloButtonSize.Medium,
                    style = MeloButtonStyle.Text,
                )
            }
        )
    }
    
    // Data class for preset items
    data class PresetItem(val preset: EqualizerPreset, val isPinned: Boolean)

    // Initial state: Pinned presets (in order) + Unpinned presets (rest)
    val initialList = remember(allAvailablePresets, pinnedPresetsNames) {
        val pinned = pinnedPresetsNames.mapNotNull { name -> 
            allAvailablePresets.find { it.name == name }?.let { PresetItem(it, true) }
        }
        val unpinned = allAvailablePresets.filter { !pinnedPresetsNames.contains(it.name) }
            .map { PresetItem(it, false) }
        pinned + unpinned
    }

    var localItems by remember { mutableStateOf(initialList) }
    
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(
        onMove = { from, to ->
            localItems = localItems.toMutableList().apply {
                add(to.index, removeAt(from.index))
            }
        },
        lazyListState = listState
    )
    
    // Helper to toggle pin
    fun togglePin(item: PresetItem) {
        val newItem = item.copy(isPinned = !item.isPinned)
        val index = localItems.indexOf(item)
        if (index != -1) {
            val newList = localItems.toMutableList()
            newList[index] = newItem
            localItems = newList
        }
    }

    // Fullscreen dialog with animation
    val transitionState = remember { MutableTransitionState(false) }
    transitionState.targetState = visible

    if (transitionState.currentState || transitionState.targetState) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
        AnimatedVisibility(
            visibleState = transitionState,
            enter = slideInVertically(initialOffsetY = { it / 6 }) + fadeIn(animationSpec = tween(MeloMotion.Standard)),
            exit = slideOutVertically(targetOffsetY = { it / 6 }) + fadeOut(animationSpec = tween(MeloMotion.Standard)),
            label = "manage_presets_dialog"
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = sheetColor()
            ) {
                Scaffold(
                    topBar = {
                        MeloTopBar(
                            containerColor = sheetColor(),
                            title = {
                                if (`in`.melo.ui.theme.isMaterialDesign()) Text(stringResource(R.string.equalizer_manage_presets_title), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                else Text(
                                    text = stringResource(R.string.equalizer_manage_presets_title),
                                    fontFamily = GoogleSansRounded,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        textGeometricTransform = TextGeometricTransform(scaleX = 1.2f),
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            navigationIcon = {
                                MeloFilledIconButton(
                                    modifier = Modifier.padding(start = MeloLayout.Space2),
                                    onClick = onDismiss,
                                    colors = `in`.melo.presentation.components.meloTonalIconColors()
                                ) {
                                    Icon(
                                        imageVector = MeloIcons.Close,
                                        contentDescription = stringResource(R.string.common_close)
                                    )
                                }
                            },
                            actions = {
                                MeloFilledIconButton(
                                    modifier = Modifier.padding(end = MeloLayout.Space2),
                                    onClick = { showResetDialog = true },
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = MeloAlpha.Scrim),
                                        contentColor = MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Icon(
                                        painter = meloPainter(R.drawable.outline_restart_alt_24),
                                        contentDescription = stringResource(R.string.equalizer_cd_reset_presets_default)
                                    )
                                }
                            },
                        )
                    },
                    contentWindowInsets = WindowInsets.systemBars,
                    floatingActionButton = {
                        if (`in`.melo.ui.theme.isBrutalDesign()) {
                            // Neo-Brutalism has no floating soft-shadow button: the done action is
                            // its own accent block with the ink border and the hard shadow.
                            MeloButton(
                                text = stringResource(R.string.common_done),
                                onClick = {
                                    scope.launch {
                                        val newPinnedNames = localItems.filter { it.isPinned }.map { it.preset.name }
                                        onSave(newPinnedNames)
                                        onDismiss()
                                    }
                                },
                                modifier = Modifier.padding(end = 12.dp),
                                icon = MeloIcons.Check,
                                style = MeloButtonStyle.Primary,
                            )
                        } else MediumExtendedFloatingActionButton(
                            modifier = Modifier.padding(end = 12.dp),
                            onClick = {
                                scope.launch {
                                    val newPinnedNames = localItems.filter { it.isPinned }.map { it.preset.name }
                                    onSave(newPinnedNames)
                                    onDismiss()
                                }
                            },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = CircleShape,
                        ) {
                            Icon(
                                imageVector = MeloIcons.Check,
                                contentDescription = stringResource(R.string.common_done),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.width(MeloLayout.Space3))
                            Text(text = stringResource(R.string.common_done))
                        }
                    },
                    containerColor = sheetColor()
                ) { innerPadding ->
                    Box() {
                        Column(
                            modifier = Modifier
                                .padding(innerPadding)
                                .fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Description
                            Text(
                                text = stringResource(R.string.equalizer_presets_drag_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = MeloLayout.Space4)
                            )

                            // Preset list
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                contentPadding = PaddingValues(
                                    top = 8.dp,
                                    bottom = 100.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(if (`in`.melo.ui.theme.isBrutalDesign()) 0.dp else MeloLayout.Space2)
                            ) {
                                items(localItems, key = { it.preset.name }) { item ->
                                    ReorderableItem(reorderableState, key = item.preset.name) { isDragging ->
                                        if (`in`.melo.ui.theme.isBrutalDesign()) {
                                            `in`.melo.presentation.brutal.BrutalRow(
                                                fill = if (isDragging) `in`.melo.presentation.brutal.BrutalFill.CHOSEN else `in`.melo.presentation.brutal.BrutalFill.CELL,
                                                onClick = { togglePin(item) }, minHeight = 56.dp, startPadding = 12.dp, endPadding = 14.dp,
                                                ruleOver = item === localItems.first() || isDragging,
                                            ) {
                                                Icon(
                                                    MeloIcons.DragIndicator, stringResource(R.string.equalizer_cd_reorder),
                                                    (if (item.isPinned) Modifier.draggableHandle() else Modifier.graphicsLayer { alpha = MeloAlpha.Disabled }).size(28.dp),
                                                )
                                                Text(item.preset.displayName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                                Icon(
                                                    if (item.isPinned) MeloIcons.Visibility else MeloIcons.VisibilityOff,
                                                    stringResource(if (item.isPinned) R.string.equalizer_cd_visible else R.string.equalizer_cd_hidden),
                                                )
                                            }
                                            return@ReorderableItem
                                        }
                                        val elevation = if (isDragging) 8.dp else 0.dp
                                        val itemShape = (if (`in`.melo.ui.theme.MeloDesign.material) `in`.melo.ui.theme.materialCornerShape(20.dp) else `in`.melo.ui.theme.meloSquircle(
                                            cornerRadiusTR = 20.dp,
                                            smoothnessAsPercentTL = 60,
                                            cornerRadiusTL = 20.dp,
                                            smoothnessAsPercentTR = 60,
                                            cornerRadiusBR = 20.dp,
                                            smoothnessAsPercentBL = 60,
                                            cornerRadiusBL = 20.dp,
                                            smoothnessAsPercentBR = 60
                                        ))

                                        val bgColor by animateColorAsState(
                                            targetValue = when {
                                                isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
                                                item.isPinned -> MaterialTheme.colorScheme.surfaceContainer
                                                else -> MaterialTheme.colorScheme.surfaceContainerLowest
                                            },
                                            label = "bgColor"
                                        )

                                        val contentColor by animateColorAsState(
                                            targetValue = if (item.isPinned)
                                                MaterialTheme.colorScheme.onSurface
                                            else
                                                MaterialTheme.colorScheme.onSurfaceVariant,
                                            label = "contentColor"
                                        )

                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(itemShape)
                                                .clickable { togglePin(item) },
                                            shadowElevation = elevation,
                                            color = bgColor,
                                            shape = itemShape
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = MeloLayout.Space4, bottom = MeloLayout.Space4),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                // Drag Handle
                                                Box(
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(MeloLayout.PillShape)
                                                        .background(
                                                            if (item.isPinned)
                                                                MaterialTheme.colorScheme.surfaceContainerHighest
                                                            else
                                                                MaterialTheme.colorScheme.surfaceContainerLow
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = MeloIcons.DragIndicator,
                                                        contentDescription = stringResource(R.string.equalizer_cd_reorder),
                                                        modifier = if (item.isPinned) Modifier.draggableHandle() else Modifier,
                                                        tint = if (item.isPinned)
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        else
                                                            MaterialTheme.colorScheme.outline.copy(alpha = MeloAlpha.Tertiary)
                                                    )
                                                }

                                                Spacer(modifier = Modifier.width(MeloLayout.Space4))

                                                Text(
                                                    text = item.preset.displayName,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = if (item.isPinned) FontWeight.Medium else FontWeight.Normal,
                                                    modifier = Modifier.weight(1f),
                                                    color = contentColor
                                                )

                                                // Visibility Toggle
                                                `in`.melo.presentation.components.MeloRowIconButton(
                                                    onClick = { togglePin(item) },
                                                ) {
                                                    Icon(
                                                        imageVector = if (item.isPinned)
                                                            MeloIcons.Visibility
                                                        else
                                                            MeloIcons.VisibilityOff,
                                                        contentDescription = if (item.isPinned) {
                                                            stringResource(R.string.equalizer_cd_visible)
                                                        } else {
                                                            stringResource(R.string.equalizer_cd_hidden)
                                                        },
                                                        tint = if (item.isPinned)
                                                            MaterialTheme.colorScheme.primary
                                                        else
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
                                .height(90.dp)
                                .background(
                                    brush = Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        )
                                    )
                                )
                        )
                    }
                }
            }
        }

        }
    }
}
