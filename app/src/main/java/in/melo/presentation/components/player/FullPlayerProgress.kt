/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components.player

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.graphicsLayer
import `in`.melo.R
import `in`.melo.data.preferences.AppSettings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
// import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults // Removed
// import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState // Removed
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.runtime.derivedStateOf
import `in`.melo.data.model.Song
import `in`.melo.data.preferences.FullPlayerLoadingTweaks
import `in`.melo.presentation.components.LocalMaterialTheme
import `in`.melo.presentation.components.scoped.rememberSmoothProgress
import `in`.melo.presentation.viewmodel.PlayerSheetState
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.utils.formatDuration
import kotlin.math.roundToLong
import `in`.melo.presentation.components.MeloScrubber
import kotlinx.coroutines.flow.collect

// The position bar under the title: the scrubber, its time labels and the seek handling.
// Split out of FullPlayerContent.kt; behaviour unchanged.

@Composable
internal fun FullPlayerProgressSection(
    song: Song,
    audioMetaText: String?,
    qualityUpgrading: Boolean,
    currentPositionProvider: () -> Long,
    totalDurationValue: Long,
    onSeek: (Long) -> Unit,
    expansionFractionProvider: () -> Float,
    isPlayingProvider: () -> Boolean,
    currentSheetState: PlayerSheetState,
    progressActiveColor: Color,
    playerOnBaseColor: Color,
    progressStyle: String,
    allowRealtimeUpdates: Boolean,
    isSheetDragGestureActive: Boolean,
    loadingTweaks: FullPlayerLoadingTweaks,
    onAudioMetaClick: (() -> Unit)? = null,
    /** Whose room this phone listens in, shown between the times in the Neo-Brutalism theme; [onRoomClick] opens it. */
    roomHost: String? = null,
    onRoomClick: () -> Unit = {},
) {
    val google = `in`.melo.ui.theme.isMaterialDesign()
    // The cover is only read for the bar's colours when a style uses them.
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    // The Apple look's bar wears the player's white ink in either style.
    val accents = if (progressStyle == AppSettings.PROGRESS_PLAIN || google || brutal || `in`.melo.ui.theme.isAppleDesign()) null
        else rememberProgressAccents(song.albumArtUriString)
    PlayerProgressBarSection(
        songId = song.id,
        currentPositionProvider = currentPositionProvider,
        totalDurationValue = totalDurationValue,
        songDurationHintMs = song.duration,
        audioMetaText = audioMetaText,
        showAudioFileInfo = !audioMetaText.isNullOrBlank() || qualityUpgrading,
        qualityUpgrading = qualityUpgrading,
        onSeek = onSeek,
        expansionFractionProvider = expansionFractionProvider,
        isPlayingProvider = isPlayingProvider,
        currentSheetState = currentSheetState,
        // The bar wears the player's ink, at the weights the times and controls around it use.
        activeTrackColor = if (google) progressActiveColor else progressActiveColor.copy(alpha = 0.92f),
        inactiveTrackColor = playerOnBaseColor.copy(alpha = if (google) `in`.melo.presentation.material.GoogleTokens.UnplayedAlpha else 0.26f),
        thumbColor = progressActiveColor,
        timeTextColor = playerOnBaseColor,
        allowRealtimeUpdates = allowRealtimeUpdates,
        isSheetDragGestureActive = isSheetDragGestureActive,
        loadingTweaks = loadingTweaks,
        progressStyle = progressStyle,
        progressAccents = accents,
        onAudioMetaClick = onAudioMetaClick,
        roomHost = roomHost,
        onRoomClick = onRoomClick,
        modifier = if (brutal) Modifier.padding(horizontal = `in`.melo.presentation.brutal.Brutal.Edge) else Modifier,
    )
}

@Composable
internal fun PlayerProgressBarSection(
    songId: String,
    currentPositionProvider: () -> Long,
    totalDurationValue: Long,
    songDurationHintMs: Long,
    audioMetaText: String?,
    showAudioFileInfo: Boolean,
    qualityUpgrading: Boolean = false,
    onSeek: (Long) -> Unit,
    expansionFractionProvider: () -> Float,
    isPlayingProvider: () -> Boolean,
    currentSheetState: PlayerSheetState,
    activeTrackColor: Color,
    inactiveTrackColor: Color,
    thumbColor: Color,
    timeTextColor: Color,
    allowRealtimeUpdates: Boolean = true,
    isSheetDragGestureActive: Boolean = false,
    loadingTweaks: FullPlayerLoadingTweaks? = null,
    modifier: Modifier = Modifier,
    progressStyle: String = AppSettings.PROGRESS_PLAIN,
    progressAccents: ProgressAccents? = null,
    onAudioMetaClick: (() -> Unit)? = null,
    roomHost: String? = null,
    onRoomClick: () -> Unit = {},
) {
    val progressSectionHorizontalInset = 0.dp
    val isVisible by remember(expansionFractionProvider) {
        derivedStateOf { expansionFractionProvider() > 0.01f }
    }
    val isExpanded by remember(currentSheetState, expansionFractionProvider) {
        derivedStateOf {
            currentSheetState == PlayerSheetState.EXPANDED && expansionFractionProvider() >= 0.995f
        }
    }
    val shouldRunRealtimeUpdates = allowRealtimeUpdates && isVisible
    val shouldSampleProgress = isVisible

    val reportedDuration = totalDurationValue.coerceAtLeast(0L)
    val hintDuration = songDurationHintMs.coerceAtLeast(0L)
    val displayDurationValue = when {
        reportedDuration <= 0L && hintDuration <= 0L -> 0L
        reportedDuration <= 0L -> hintDuration
        hintDuration <= 0L -> reportedDuration
        kotlin.math.abs(reportedDuration - hintDuration) <= 1500L -> reportedDuration
        else -> minOf(reportedDuration, hintDuration)
    }
    val audioMetaLabel = audioMetaText.takeIf { showAudioFileInfo }
    var displayAudioMetaLabel by remember(songId) { mutableStateOf<String?>(null) }
    LaunchedEffect(songId, audioMetaLabel, showAudioFileInfo) {
        if (!showAudioFileInfo) {
            displayAudioMetaLabel = null
        } else if (!audioMetaLabel.isNullOrBlank()) {
            displayAudioMetaLabel = audioMetaLabel
        } else {
            kotlinx.coroutines.delay(500)
            displayAudioMetaLabel = null
        }
    }
    val durationForCalc = displayDurationValue.coerceAtLeast(1L)
    
    // Pass isVisible to rememberSmoothProgress
    val (smoothProgressState, _) = rememberSmoothProgress(
        isPlayingProvider = isPlayingProvider,
        currentPositionProvider = currentPositionProvider,
        totalDuration = displayDurationValue,
        sampleWhilePlayingMs = if (shouldRunRealtimeUpdates && isExpanded) 180L else 500L,
        sampleWhilePausedMs = 800L,
        isVisible = shouldSampleProgress
    )

    var sliderDragValue by remember { mutableStateOf<Float?>(null) }
    // Held seek target (fraction) — mirrors PlayerSeekBar so the slider stays where the user
    // dropped it until real playback catches up. Fraction-based so it survives duration drift.
    var targetSeekFraction by remember { mutableFloatStateOf(-1f) }
    var lastSeekFinishedTime by remember { mutableLongStateOf(0L) }

    // Reset seek state on song change to avoid stale position from previous song.
    LaunchedEffect(songId) {
        sliderDragValue = null
        targetSeekFraction = -1f
        lastSeekFinishedTime = 0L
    }

    // Release the held target once smooth progress catches up (within 4%) or after a 5 s
    // safety net — same thresholds as the LyricsSheet PlayerSeekBar. Re-keying on songId
    // restarts the snapshotFlow so the new song's progress drives the catch-up cleanly.
    LaunchedEffect(songId) {
        snapshotFlow { smoothProgressState.value }.collect { progress ->
            if (sliderDragValue != null) return@collect
            val target = targetSeekFraction
            if (target < 0f) return@collect
            val timeSinceSeek = System.currentTimeMillis() - lastSeekFinishedTime
            val diff = kotlin.math.abs(progress - target)
            if (timeSinceSeek > 5000L || diff < 0.04f) {
                targetSeekFraction = -1f
            }
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    // Held as a State and read only in draw: the blend republishes every fade tick, and
    // collecting it by value here would recompose the bar and its labels for a change only the
    // canvas needs. One clock for the bar and the "Mixing" label, so they breathe on one beat.
    val mixBlend = `in`.melo.data.settings.MixSettings.smartMixBlend.collectAsStateWithLifecycle()
    val mixPulse = `in`.melo.presentation.components.rememberMixPulse(
        { mixBlend.value },
        enabled = !`in`.melo.presentation.utils.LocalReducedMotion.current,
    )
    val transitionWindow by `in`.melo.data.settings.MixSettings.smartTransitionWindow.collectAsStateWithLifecycle()
    val shouldAnimateWavyProgress by remember(shouldRunRealtimeUpdates, isPlayingProvider) {
        derivedStateOf { shouldRunRealtimeUpdates && isPlayingProvider() }
    }

    // Always drive the thumb from smoothed progress to avoid visual jumps from 500ms raw ticks.
    val animatedProgressState = remember(smoothProgressState) {
        derivedStateOf {
            when {
                sliderDragValue != null -> sliderDragValue!!
                targetSeekFraction >= 0f -> targetSeekFraction
                else -> smoothProgressState.value
            }
        }
    }

    // No LaunchedEffect/snapshotFlow needed anymore. 
    // smoothProgressState is already 60fps animated.

    val effectivePositionState = remember(durationForCalc, animatedProgressState, isVisible, displayDurationValue) {
        derivedStateOf {
             val progress = animatedProgressState.value
             (progress * durationForCalc).roundToLong().coerceIn(0L, displayDurationValue)
        }
    }

    val shouldDelay = loadingTweaks?.let { it.delayAll || it.delayProgressBar } ?: false

    val placeholderColor = LocalMaterialTheme.current.onPrimaryContainer.copy(alpha = 0.25f)
    val placeholderOnColor = LocalMaterialTheme.current.onPrimaryContainer.copy(alpha = 0.2f)

    DelayedContent(
        shouldDelay = shouldDelay,
        showPlaceholders = loadingTweaks?.showPlaceholders ?: false,
        applyPlaceholderDelayOnClose = loadingTweaks?.applyPlaceholdersOnClose ?: true,
        switchOnDragRelease = loadingTweaks?.switchOnDragRelease ?: false,
        isSheetDragGestureActive = isSheetDragGestureActive,
        sharedBoundsModifier = Modifier.fillMaxWidth().heightIn(min = 70.dp),
        expansionFractionProvider = expansionFractionProvider,
        isExpandedOverride = currentSheetState == PlayerSheetState.EXPANDED,
        normalStartThreshold = 0.08f,
        delayAppearThreshold = (loadingTweaks?.contentAppearThresholdPercent ?: 0) / 100f,
        delayCloseThreshold = 1f - ((loadingTweaks?.contentCloseThresholdPercent ?: 0) / 100f),
        placeholder = {
             if (loadingTweaks?.transparentPlaceholders == true) {
                 Box(Modifier.fillMaxWidth().heightIn(min = 70.dp))
             } else {
                 ProgressPlaceholder(
                     color = placeholderColor,
                     onColor = placeholderOnColor,
                     showAudioMetaChip = false
                 )
             }
        }
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 70.dp)
        ) {
            // Isolated Slider Component
            // Wrapped in a Box with detectVerticalDragGestures to prevent the outer
            // playerSheetVerticalDragGesture from intercepting slider touches. If the
            // user's drag has a vertical component, the inner handler absorbs it (consuming
            // the events) so the sheet-collapse gesture never activates in this area.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(onVerticalDrag = { _, _ -> })
                    }
            ) {
                EfficientSlider(
                    valueState = animatedProgressState,
                    onValueChange = { sliderDragValue = it },
                    onValueCommit = { finalValue ->
                        val targetMs = (finalValue * durationForCalc).roundToLong()
                        targetSeekFraction = finalValue
                        lastSeekFinishedTime = System.currentTimeMillis()
                        onSeek(targetMs)
                        sliderDragValue = null
                    },
                    thumbColor = thumbColor,
                    activeTrackColor = activeTrackColor,
                    inactiveTrackColor = inactiveTrackColor,
                    interactionSource = interactionSource,
                    isPlaying = shouldAnimateWavyProgress,
                    isVisible = isVisible,
                    trackEdgePadding = progressSectionHorizontalInset,
                    style = progressStyle,
                    accents = progressAccents,
                    transitionWindow = transitionWindow,
                    mixPulse = mixPulse,
                )
            }

            // Isolated Time Labels
            EfficientTimeLabels(
                positionState = effectivePositionState,
                duration = displayDurationValue,
                isVisible = isVisible,
                textColor = timeTextColor,
                audioMetaLabel = displayAudioMetaLabel,
                qualityUpgrading = qualityUpgrading,
                horizontalTrackInset = progressSectionHorizontalInset,
                onAudioMetaClick = onAudioMetaClick,
                mixPulse = mixPulse,
                roomHost = roomHost,
                onRoomClick = onRoomClick,
                shineFor = songId to isVisible,
            )
        }
    }
}

@Composable
internal fun EfficientSlider(
    valueState: androidx.compose.runtime.State<Float>,
    onValueChange: (Float) -> Unit,
    onValueCommit: (Float) -> Unit,
    thumbColor: Color,
    activeTrackColor: Color,
    inactiveTrackColor: Color,
    interactionSource: MutableInteractionSource,
    isPlaying: Boolean,
    isVisible: Boolean,
    trackEdgePadding: Dp,
    style: String = AppSettings.PROGRESS_PLAIN,
    accents: ProgressAccents? = null,
    transitionWindow: `in`.melo.data.settings.TransitionWindow? = null,
    mixPulse: `in`.melo.presentation.components.MixPulse? = null,
) {
    val haptics = LocalHapticFeedback.current
    val currentOnValueChange = rememberUpdatedState(onValueChange)
    val currentHaptics = rememberUpdatedState(haptics)
    val lastHapticStep = remember { intArrayOf(-1) }
    val onValueChangeWithHaptics = remember {
        { newValue: Float ->
            val quantized = (newValue.coerceIn(0f, 1f) * 20f).toInt()
            if (quantized != lastHapticStep[0]) {
                lastHapticStep[0] = quantized
                currentHaptics.value.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            currentOnValueChange.value(newValue)
        }
    }

    if (`in`.melo.ui.theme.isMaterialDesign()) {
        MaterialSeekBar(
            valueState = valueState,
            onValueChange = onValueChangeWithHaptics,
            onValueCommit = onValueCommit,
            activeTrackColor = activeTrackColor,
            inactiveTrackColor = inactiveTrackColor,
            interactionSource = interactionSource,
            isPlaying = isPlaying && isVisible,
            wavy = style == AppSettings.PROGRESS_WAVE,
            trackEdgePadding = trackEdgePadding,
        )
        return
    }
    // A thin bar with no thumb that swells under the finger (thumbColor and isPlaying are
    // kept in the signature for callers but the bar has no thumb and no wave to drive). Under
    // Neo-Brutalism the scrubber draws the theme's chunky outlined bar and knob itself, keeping
    // the AutoMix window and blend pulse.
    MeloScrubber(
        value = { valueState.value },
        onValueChange = onValueChangeWithHaptics,
        onValueCommit = onValueCommit,
        interactionSource = interactionSource,
        activeTrackColor = activeTrackColor,
        inactiveTrackColor = inactiveTrackColor,
        isVisible = isVisible,
        trackEdgePadding = trackEdgePadding,
        semanticsLabel = "Playback position",
        style = style,
        isPlaying = isPlaying,
        accents = accents,
        transitionWindow = transitionWindow,
        mixPulse = mixPulse,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (`in`.melo.ui.theme.isBrutalDesign()) 0.dp else 4.dp)
    )
}

/**
 * The Google theme's seek bar: Material 3's slider, with its tall bar thumb, over Material's wavy
 * progress track while a song plays (the wave flattens when paused or with reduced motion, and
 * gives way to the plain track under a finger).
 */
@OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
private fun MaterialSeekBar(
    valueState: androidx.compose.runtime.State<Float>,
    onValueChange: (Float) -> Unit,
    onValueCommit: (Float) -> Unit,
    activeTrackColor: Color,
    inactiveTrackColor: Color,
    interactionSource: MutableInteractionSource,
    isPlaying: Boolean,
    wavy: Boolean,
    trackEdgePadding: Dp,
) {
    val reduceMotion = `in`.melo.presentation.utils.LocalReducedMotion.current ||
        `in`.melo.presentation.utils.PerformancePause.BARS in `in`.melo.presentation.utils.LocalPerformancePauses.current
    val colors = androidx.compose.material3.SliderDefaults.colors(
        thumbColor = activeTrackColor,
        activeTrackColor = activeTrackColor,
        inactiveTrackColor = inactiveTrackColor,
    )
    val label = androidx.compose.ui.res.stringResource(`in`.melo.R.string.lyrics_playback_position)
    val latestChange by androidx.compose.runtime.rememberUpdatedState(onValueChange)
    val latestCommit by androidx.compose.runtime.rememberUpdatedState(onValueCommit)
    val state = remember { androidx.compose.material3.SliderState(value = valueState.value.coerceIn(0f, 1f)) }
    // Playback moves the bar; a finger on it holds it where the finger is.
    androidx.compose.runtime.LaunchedEffect(state) {
        androidx.compose.runtime.snapshotFlow { valueState.value }.collect {
            if (!state.isDragging) state.value = it.coerceIn(0f, 1f)
        }
    }
    androidx.compose.material3.Slider(
        state = state,
        onValueChange = { state.value = it; latestChange(it) },
        onValueChangeFinished = { latestCommit(state.value) },
        colors = colors,
        interactionSource = interactionSource,
        thumb = {
            androidx.compose.material3.SliderDefaults.Thumb(
                interactionSource = interactionSource,
                colors = colors,
            )
        },
        track = { sliderState ->
            // The wave stays the same track while a finger is on it and only flattens, so the
            // bar never jumps between a thin wave and a thick plain track mid drag.
            if (wavy) {
                androidx.compose.material3.LinearWavyProgressIndicator(
                    progress = { sliderState.value },
                    color = activeTrackColor,
                    trackColor = inactiveTrackColor,
                    amplitude = { if (isPlaying && !reduceMotion && !sliderState.isDragging) 1f else 0f },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                androidx.compose.material3.SliderDefaults.Track(sliderState = sliderState, colors = colors)
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = trackEdgePadding)
            .semantics { contentDescription = label },
    )
}

@Composable
internal fun EfficientTimeLabels(
    positionState: androidx.compose.runtime.State<Long>,
    duration: Long,
    isVisible: Boolean,
    textColor: Color,
    audioMetaLabel: String?,
    horizontalTrackInset: Dp,
    qualityUpgrading: Boolean = false,
    onAudioMetaClick: (() -> Unit)? = null,
    mixPulse: `in`.melo.presentation.components.MixPulse? = null,
    roomHost: String? = null,
    onRoomClick: () -> Unit = {},
    shineFor: Any? = null,
) {
    val coarsePositionMs by remember(isVisible, positionState) {
        derivedStateOf {
            if (!isVisible) 0L
            else (positionState.value.coerceAtLeast(0L) / 1000L) * 1000L
        }
    }
    val posStr by remember(isVisible, coarsePositionMs) {
        derivedStateOf { if (isVisible) formatDuration(coarsePositionMs) else "--:--" }
    }
    val durStr = remember(isVisible, duration) {
        if (isVisible) formatDuration(duration.coerceAtLeast(0L)) else "--:--"
    }

    if (`in`.melo.ui.theme.isBrutalDesign()) {
        val mixing by remember(mixPulse) { derivedStateOf { (mixPulse?.cover ?: 0f) > 0.5f } }
        `in`.melo.presentation.brutal.BrutalTimes(posStr, durStr) {
            when {
                roomHost != null -> `in`.melo.presentation.brutal.BrutalLabel(roomHost, onClick = onRoomClick)
                mixing -> `in`.melo.presentation.brutal.BrutalLabel(stringResource(R.string.mixing), onClick = { MixViewRequest.open = true })
                else -> PlaybackQualityBadge(audioMetaLabel, qualityUpgrading, textColor, onAudioMetaClick, shineFor = shineFor)
            }
            if (!audioMetaLabel.isNullOrBlank()) Text(
                audioMetaLabel,
                Modifier
                    .then(if (onAudioMetaClick == null) Modifier else Modifier.clickable(onClick = onAudioMetaClick))
                    .padding(top = 2.dp),
                color = textColor, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalTrackInset)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                posStr,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = textColor
            )
            Text(
                durStr,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = textColor
            )
        }

        // Cross-faded with "Mixing" for as long as a blend holds the bar.
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 58.dp)
                .graphicsLayer { alpha = 1f - (mixPulse?.cover ?: 0f) },
        ) {
            PlaybackQualityBadge(
                format = audioMetaLabel,
                upgrading = qualityUpgrading,
                ink = textColor,
                onClick = onAudioMetaClick,
                shineFor = shineFor,
            )
        }
        val mixingShown by remember(mixPulse) { derivedStateOf { (mixPulse?.cover ?: 0f) > 0f } }
        if (mixingShown && mixPulse != null) {
            MixingLabel(textColor, mixPulse, Modifier.align(Alignment.Center))
        }
    }
}

/** Opacity of "Mixing" between beats, as a share of its own: it reads as a label throughout. */
private const val MIXING_LABEL_REST = 0.5f

/**
 * "Mixing", in the quality badge's place while an AutoMix blend runs, breathing on the same beat
 * as the bar above it. Its opacity is read in a graphics layer, so the pulse redraws the label
 * every frame without recomposing it. Plain text that takes taps: it opens the overview.
 */
@Composable
private fun MixingLabel(ink: Color, pulse: `in`.melo.presentation.components.MixPulse, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.mixing),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        color = ink,
        modifier = modifier
            .clickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            ) { MixViewRequest.open = true }
            .graphicsLayer {
                alpha = pulse.cover * pulse.alpha(1f, restShare = MIXING_LABEL_REST)
                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
            },
    )
}
