/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components.subcomps

import androidx.compose.foundation.border
import `in`.melo.ui.theme.controlFill
import `in`.melo.ui.glass.MeloAlertDialog
import `in`.melo.ui.glass.MeloSwitch
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.icons.meloPainter
import `in`.melo.ui.theme.MeloAlpha
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import `in`.melo.presentation.components.MeloBottomSheet as ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.setValue
import `in`.melo.R
import `in`.melo.data.lyrics.latin.JapaneseDictionary
import `in`.melo.data.lyrics.latin.LatinLyricsMode
import `in`.melo.data.model.Lyrics
import `in`.melo.presentation.components.MeloButton
import `in`.melo.presentation.components.MeloButtonSize
import `in`.melo.presentation.components.MeloButtonStyle
import `in`.melo.presentation.components.ToggleSegmentButton
import `in`.melo.presentation.components.player.BottomToggleRow
import androidx.compose.ui.text.style.TextOverflow
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.presentation.components.MeloListItem

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LyricsMoreBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    lyrics: Lyrics?,
    showSyncedLyrics: Boolean,
    isSyncControlsVisible: Boolean,
    onSaveLyricsAsLrc: () -> Unit,
    onResetImportedLyrics: () -> Unit,
    isTranslated: Boolean,
    isTranslating: Boolean,
    translationLanguageName: String,
    onTranslate: () -> Unit,
    onToggleSyncControls: () -> Unit,
    isImmersiveTemporarilyDisabled: Boolean,
    onSetImmersiveTemporarilyDisabled: (Boolean) -> Unit,
    keepScreenOn: Boolean,
    onKeepScreenOnChange: (Boolean) -> Unit,
    lyricsTextScale: Int,
    onLyricsTextScaleChange: (Int) -> Unit,
    lyricsAlignment: String,
    onLyricsAlignmentChange: (String) -> Unit,
    hasTranslatedLyrics: Boolean,
    /** How Latin letters show; null when these lyrics have none to show. */
    latinMode: LatinLyricsMode?,
    /** Whether some of these lyrics can only be read with the Japanese dictionary. */
    needsJapanese: Boolean,
    showTranslation: Boolean,
    onShowTranslationChange: (Boolean) -> Unit,
    onLatinModeChange: (LatinLyricsMode) -> Unit,
    immersiveLyricsEnabled: Boolean,
    // BottomToggleRow params
    isShuffleEnabled: Boolean,
    repeatMode: Int,
    isFavoriteProvider: () -> Boolean,
    onShuffleToggle: () -> Unit,
    onRepeatToggle: () -> Unit,
    onFavoriteToggle: () -> Unit,
    // Colors
    /** Null wears the app's sheet material. */
    containerColor: Color? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onAccentColor: Color = MaterialTheme.colorScheme.onPrimary,
    tertiaryColor: Color = MaterialTheme.colorScheme.tertiary,
    onTertiaryColor: Color = MaterialTheme.colorScheme.onTertiary
) {
    val navigationBarsPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var showResetDialog by remember { mutableStateOf(false) }

    `in`.melo.presentation.components.MeloBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = containerColor,
        contentColor = contentColor,
        shape = MeloLayout.SheetShape,
        contentWindowInsets = { WindowInsets(top = 0, bottom = 0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp + navigationBarsPadding)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(MeloLayout.Space3)
        ) {
            // No Title - "Expressive" relies on visual grouping

            val brutal = `in`.melo.ui.theme.isBrutalDesign()
            val itemBackgroundColor = if (brutal) `in`.melo.presentation.brutal.Brutal.cell else contentColor.copy(alpha = MeloAlpha.Divider)
            // Neo-Brutalism's rows are framed and share the line between them.
            val inkLine = `in`.melo.presentation.brutal.Brutal.ink
            val rowGap = if (brutal) -`in`.melo.ui.theme.BrutalTokens.Border else MeloLayout.Space1
            fun Modifier.row(shape: androidx.compose.ui.graphics.Shape) =
                if (brutal) background(itemBackgroundColor).border(`in`.melo.ui.theme.BrutalTokens.Border, inkLine) else clip(shape).background(itemBackgroundColor)

            // Lyrics Actions Group
            Column(
                verticalArrangement = Arrangement.spacedBy(rowGap),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    modifier = Modifier
                        .padding(start = MeloLayout.Space2, bottom = MeloLayout.Space2),
                    text = stringResource(R.string.lyrics_title),
                    color = accentColor,
                    style = MaterialTheme.typography.bodyLargeEmphasized
                )
                 // Save lyrics to .lrc
                if (lyrics != null) {
                    MeloListItem(
                        headlineContent = { Text(stringResource(R.string.lyrics_save_title)) },
                        leadingContent = {
                            Icon(
                                painter = meloPainter(R.drawable.outline_save_24),
                                contentDescription = null
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .row(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
                            .clickable {
                                onDismissRequest()
                                onSaveLyricsAsLrc()
                            })
                }

                // Translate, or go back to the original words
                if (lyrics != null) {
                    MeloListItem(
                        headlineContent = {
                            Text(stringResource(if (isTranslated) R.string.lyrics_show_original else R.string.lyrics_translate))
                        },
                        supportingContent = {
                            Text(
                                if (isTranslating) stringResource(R.string.lyrics_translating_to, translationLanguageName)
                                else stringResource(R.string.lyrics_translate_into, translationLanguageName)
                            )
                        },
                        leadingContent = { Icon(imageVector = MeloIcons.Translate, contentDescription = null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .row(RoundedCornerShape(MeloLayout.CornerArtwork))
                            .clickable(enabled = !isTranslating) {
                                onDismissRequest()
                                onTranslate()
                            })
                }

                // Reset imported lyrics
                val resetShape = if (lyrics != null) {
                    RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
                } else {
                    MeloLayout.PanelShape
                }

                MeloListItem(
                    headlineContent = { Text(stringResource(R.string.lyrics_reset_imported)) },
                    leadingContent = {
                        Icon(
                            painter = meloPainter(R.drawable.outline_restart_alt_24),
                            contentDescription = null
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .row(resetShape)
                        .clickable {
                            showResetDialog = true
                        })
            }

            if (showResetDialog) {
                MeloAlertDialog(
                    onDismissRequest = { showResetDialog = false },
                    title = { Text(stringResource(R.string.lyrics_reset_dialog_title)) },
                    text = { Text(stringResource(R.string.lyrics_reset_dialog_message)) },
                    confirmButton = {
                        MeloButton(
                            text = stringResource(R.string.common_reset),
                            onClick = {
                                showResetDialog = false
                                onDismissRequest()
                                onResetImportedLyrics()
                            },
                            size = MeloButtonSize.Medium,
                            style = MeloButtonStyle.Text,
                            contentColor = MaterialTheme.colorScheme.error,
                        )
                    },
                    dismissButton = {
                        MeloButton(
                            text = stringResource(R.string.common_cancel),
                            onClick = { showResetDialog = false },
                            size = MeloButtonSize.Medium,
                            style = MeloButtonStyle.Text,
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            }

            // Appearance Group
            Column(
                verticalArrangement = Arrangement.spacedBy(rowGap),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    modifier = Modifier
                        .padding(start = MeloLayout.Space2, bottom = MeloLayout.Space2),
                    text = stringResource(R.string.lyrics_appearance_section),
                    color = accentColor,
                    style = MaterialTheme.typography.bodyLargeEmphasized
                 )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .row(MeloLayout.PanelShape)
                        .padding(MeloLayout.Space4),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(MeloLayout.Space2)) {
                        Text(
                            text = stringResource(R.string.lyrics_text_size),
                            modifier = Modifier.weight(1f),
                            color = contentColor,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Text("$lyricsTextScale%", color = contentColor.copy(alpha = MeloAlpha.Secondary), style = MaterialTheme.typography.bodyMedium)
                    }
                    val sizeLabel = stringResource(R.string.lyrics_text_size)
                    `in`.melo.presentation.components.LyricsTextSlider(
                        lyricsTextScale, onLyricsTextScaleChange, activeColor = accentColor,
                        modifier = Modifier.semantics { contentDescription = sizeLabel; stateDescription = "$lyricsTextScale%" },
                    )
                    Text(
                        text = stringResource(R.string.lyrics_appearance_alignment),
                        color = contentColor,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ToggleSegmentButton(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            active = lyricsAlignment == "left",
                            activeColor = accentColor,
                            inactiveColor = containerColor ?: MaterialTheme.colorScheme.controlFill,
                            activeContentColor = onAccentColor,
                            inactiveContentColor = contentColor.copy(alpha = MeloAlpha.Secondary),
                            activeCornerRadius = 50.dp,
                            onClick = { onLyricsAlignmentChange("left") },
                            imageVector = MeloIcons.FormatAlignLeft,
                            contentDesc = stringResource(R.string.lyrics_appearance_align_left)
                        )

                        ToggleSegmentButton(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            active = lyricsAlignment == "center",
                            activeColor = accentColor,
                            inactiveColor = containerColor ?: MaterialTheme.colorScheme.controlFill,
                            activeContentColor = onAccentColor,
                            inactiveContentColor = contentColor.copy(alpha = MeloAlpha.Secondary),
                            activeCornerRadius = 50.dp,
                            onClick = { onLyricsAlignmentChange("center") },
                            imageVector = MeloIcons.FormatAlignCenter,
                            contentDesc = stringResource(R.string.lyrics_appearance_align_center)
                        )

                        ToggleSegmentButton(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            active = lyricsAlignment == "right",
                            activeColor = accentColor,
                            inactiveColor = containerColor ?: MaterialTheme.colorScheme.controlFill,
                            activeContentColor = onAccentColor,
                            inactiveContentColor = contentColor.copy(alpha = MeloAlpha.Secondary),
                            activeCornerRadius = 50.dp,
                            onClick = { onLyricsAlignmentChange("right") },
                            imageVector = MeloIcons.FormatAlignRight,
                            contentDesc = stringResource(R.string.lyrics_appearance_align_right)
                        )
                    }
                }
            }

            if (latinMode != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .row(MeloLayout.PanelShape)
                        .padding(MeloLayout.Space4),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.lyrics_latin_title),
                        color = contentColor,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    // The song's colours can leave the options not chosen too faint on the sheet.
                    MaterialTheme(
                        colorScheme = MaterialTheme.colorScheme.copy(onSurfaceVariant = contentColor.copy(alpha = MeloAlpha.Secondary)),
                    ) {
                        `in`.melo.ui.glass.MeloSegmentedControl(
                            options = LatinLyricsMode.entries.map { stringResource(it.label) },
                            selectedIndex = latinMode.ordinal,
                            onSelect = { onLatinModeChange(LatinLyricsMode.entries[it]) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (needsJapanese && latinMode != LatinLyricsMode.Off) JapaneseDictionaryOffer(contentColor, accentColor)
                }
            }

            // Control Settings Group
            val isSyncVisible = showSyncedLyrics
            val isTranslationVisible = hasTranslatedLyrics
            val isImmersiveVisible = showSyncedLyrics && immersiveLyricsEnabled
            val isKeepScreenOnVisible = true

            if (isSyncVisible || isTranslationVisible || isKeepScreenOnVisible) {
                // Determine first and last items for rounding
                val isTranslationFirst = isTranslationVisible && !isSyncVisible

                val isSyncLast = isSyncVisible && !isTranslationVisible && !isImmersiveVisible && !isKeepScreenOnVisible
                val isTranslationLast = isTranslationVisible && !isImmersiveVisible && !isKeepScreenOnVisible
                val isImmersiveLast = isImmersiveVisible && !isKeepScreenOnVisible

                Column(
                    verticalArrangement = Arrangement.spacedBy(rowGap),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        modifier = Modifier
                            .padding(start = MeloLayout.Space2, bottom = MeloLayout.Space2),
                        text = stringResource(R.string.lyrics_controls_section),
                        color = accentColor,
                        style = MaterialTheme.typography.bodyLargeEmphasized
                    )

                    if (isSyncVisible) {
                        MeloListItem(
                            headlineContent = {
                                Text(
                                    if (isSyncControlsVisible) {
                                        stringResource(R.string.lyrics_controls_hide_sync)
                                    } else {
                                        stringResource(R.string.lyrics_controls_adjust_sync)
                                    }
                                )
                            },
                            leadingContent = {
                                Icon(
                                    imageVector = MeloIcons.Tune,
                                    contentDescription = null
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .row(RoundedCornerShape(
                                        topStart = 18.dp,
                                        topEnd = 18.dp,
                                        bottomStart = if (isSyncLast) 24.dp else 8.dp,
                                        bottomEnd = if (isSyncLast) 24.dp else 8.dp
                                    ))
                                .clickable {
                                    onDismissRequest()
                                    onToggleSyncControls()
                                })
                    }

                    if (isTranslationVisible) {
                        MeloListItem(
                            headlineContent = { Text(stringResource(R.string.lyrics_controls_show_translations)) },
                            leadingContent = {
                                Icon(
                                    imageVector = MeloIcons.Translate,
                                    contentDescription = null
                                )
                            },
                            trailingContent = {
                                MeloSwitch(
                                    checked = showTranslation,
                                    onCheckedChange = onShowTranslationChange,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = onAccentColor,
                                        checkedTrackColor = accentColor,
                                        uncheckedThumbColor = contentColor,
                                        uncheckedTrackColor = contentColor.copy(alpha = MeloAlpha.Disabled)
                                    )
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .row(RoundedCornerShape(
                                        topStart = if (isTranslationFirst) 18.dp else 8.dp,
                                        topEnd = if (isTranslationFirst) 18.dp else 8.dp,
                                        bottomStart = if (isTranslationLast) 24.dp else 8.dp,
                                        bottomEnd = if (isTranslationLast) 24.dp else 8.dp
                                    ))
                                .clickable { onShowTranslationChange(!showTranslation) })
                    }

                    // Immersive Mode Toggle
                    if (isImmersiveVisible) {
                        MeloListItem(
                            headlineContent = { Text(stringResource(R.string.lyrics_controls_disable_immersive_once)) },
                            leadingContent = {
                                Icon(
                                    imageVector = MeloIcons.VisibilityOff,
                                    contentDescription = null
                                )
                            },
                            trailingContent = {
                                MeloSwitch(
                                    modifier = Modifier,
                                    checked = isImmersiveTemporarilyDisabled,
                                    onCheckedChange = {
                                        onSetImmersiveTemporarilyDisabled(it)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = onAccentColor,
                                        checkedTrackColor = accentColor,
                                        uncheckedThumbColor = contentColor,
                                        uncheckedTrackColor = contentColor.copy(alpha = MeloAlpha.Disabled)
                                    )
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .row(RoundedCornerShape(
                                        topStart = 8.dp,
                                        topEnd = 8.dp,
                                        bottomStart = if (isImmersiveLast) 24.dp else 8.dp,
                                        bottomEnd = if (isImmersiveLast) 24.dp else 8.dp
                                    )))
                    }

                    // Keep Screen On Toggle
                    if (isKeepScreenOnVisible) {
                        MeloListItem(
                            headlineContent = { Text(stringResource(R.string.lyrics_controls_keep_screen_on)) },
                            leadingContent = {
                                Icon(
                                    imageVector = MeloIcons.BrightnessHigh,
                                    contentDescription = null
                                )
                            },
                            trailingContent = {
                                MeloSwitch(
                                    checked = keepScreenOn,
                                    onCheckedChange = onKeepScreenOnChange,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = onAccentColor,
                                        checkedTrackColor = accentColor,
                                        uncheckedThumbColor = contentColor,
                                        uncheckedTrackColor = contentColor.copy(alpha = MeloAlpha.Disabled)
                                    )
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .row(RoundedCornerShape(
                                        topStart = 8.dp,
                                        topEnd = 8.dp,
                                        bottomStart = 24.dp,
                                        bottomEnd = 24.dp
                                    ))
                                .clickable { onKeepScreenOnChange(!keepScreenOn) })
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))

            // Playback Options
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MeloLayout.PanelShape)
                    //.background(contentColor.copy(alpha = 0.08f))
                    .padding(vertical = 0.dp, horizontal = 0.dp)
            ) {
                 BottomToggleRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .padding(horizontal = 20.dp),
                    isShuffleEnabled = isShuffleEnabled,
                    repeatMode = repeatMode,
                    isFavoriteProvider = isFavoriteProvider,
                    onShuffleToggle = onShuffleToggle,
                    onRepeatToggle = onRepeatToggle,
                    onFavoriteToggle = onFavoriteToggle
                )
            }
        }
    }
}

/** Offers the dictionary kanji are read with, and is gone once it is here. */
@Composable
private fun JapaneseDictionaryOffer(contentColor: Color, accentColor: Color) {
    val state by JapaneseDictionary.state.collectAsStateWithLifecycle()
    if (state == JapaneseDictionary.State.Ready) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            when (val now = state) {
                is JapaneseDictionary.State.Downloading -> stringResource(R.string.lyrics_japanese_downloading, (now.fraction * 100).toInt())
                JapaneseDictionary.State.Failed -> stringResource(R.string.lyrics_japanese_failed)
                else -> stringResource(R.string.lyrics_japanese_missing)
            },
            Modifier.weight(1f), color = contentColor.copy(alpha = MeloAlpha.Secondary), style = MaterialTheme.typography.bodyMedium,
        )
        if (state !is JapaneseDictionary.State.Downloading) TextButton(onClick = JapaneseDictionary::download) {
            Text(
                if (state == JapaneseDictionary.State.Failed) stringResource(R.string.settings_automix_model_retry)
                else stringResource(R.string.settings_automix_model_download, JapaneseDictionary.MEGABYTES),
                color = accentColor,
            )
        }
    }
}

/** What each place for Latin letters is called. */
internal val LatinLyricsMode.label: Int
    get() = when (this) {
        LatinLyricsMode.Off -> R.string.lyrics_latin_off
        LatinLyricsMode.Under -> R.string.lyrics_latin_under
        LatinLyricsMode.Instead -> R.string.lyrics_latin_instead
    }
