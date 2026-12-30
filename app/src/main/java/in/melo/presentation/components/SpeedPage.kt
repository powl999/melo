/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.melo.R
import `in`.melo.data.librivox.LibriVox
import `in`.melo.data.model.Song
import `in`.melo.data.preferences.SPEED_MIN
import `in`.melo.data.preferences.SPEED_NORMAL
import `in`.melo.data.preferences.SPEED_STEP
import `in`.melo.data.preferences.SettingsStore
import `in`.melo.data.preferences.SpeedHold
import `in`.melo.data.preferences.maxSpeed
import `in`.melo.data.preferences.showIdOf
import `in`.melo.data.preferences.speedNumber
import `in`.melo.data.preferences.speedOf
import `in`.melo.data.preferences.speedPresets
import `in`.melo.data.preferences.speedStep
import `in`.melo.data.preferences.withPodcastSpeed
import `in`.melo.data.preferences.withSpeed
import `in`.melo.playback.PlaybackSpeed
import `in`.melo.presentation.brutal.Brutal
import `in`.melo.presentation.brutal.BrutalCell
import `in`.melo.presentation.brutal.BrutalFill
import `in`.melo.presentation.brutal.BrutalRow
import `in`.melo.presentation.brutal.BrutalSwitch
import `in`.melo.presentation.brutal.NarrowingText
import `in`.melo.presentation.brutal.RuledBlock
import `in`.melo.presentation.brutal.RuledRow
import `in`.melo.presentation.brutal.StretchText
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.material.GoogleRow
import `in`.melo.presentation.material.GoogleRowCluster
import `in`.melo.presentation.material.GoogleToggleGroup
import `in`.melo.presentation.material.googleRowShape
import `in`.melo.ui.glass.MeloSlider
import `in`.melo.ui.glass.MeloSwitch
import `in`.melo.ui.glass.meloMenuColors
import `in`.melo.ui.theme.BrutalNames
import `in`.melo.ui.theme.MeloAlpha
import `in`.melo.ui.theme.MeloTextSize
import `in`.melo.ui.theme.controlFill
import `in`.melo.ui.theme.isBrutalDesign
import `in`.melo.ui.theme.isMaterialDesign
import kotlinx.coroutines.delay

/** "1.25×", with the comma where the language writes one. */
@Composable
fun speedLabel(value: Int): String = speedNumber(value, LocalConfiguration.current.locales[0]) + "×"

/** "1.25 times", for a screen reader. */
@Composable
fun speedSpoken(value: Int): String =
    stringResource(R.string.speed_spoken, speedNumber(value, LocalConfiguration.current.locales[0]))

@Composable
fun speedHoldReason(hold: SpeedHold?): String? = when (hold) {
    null -> null
    SpeedHold.CASTING -> stringResource(R.string.speed_off_casting)
    SpeedHold.ROOM -> stringResource(R.string.speed_off_room)
    SpeedHold.BIT_PERFECT -> stringResource(R.string.speed_off_bit_perfect)
}

/** Why the speed can't be changed now, or null when it can. */
@Composable
fun rememberSpeedHold(): SpeedHold? =
    PlaybackSpeed.hold.collectAsStateWithLifecycle(remember { PlaybackSpeed.holdNow() }).value

/** The speed [song] plays at, in hundredths. */
@Composable
fun rememberSpeedOf(song: Song?): Int {
    val settings by SettingsStore.get(LocalContext.current).settings.collectAsStateWithLifecycle()
    if (song == null || rememberSpeedHold() != null) return SPEED_NORMAL
    return settings.speedOf(showIdOf(song.id, song.showId))
}

/** [SpeedPanel] on a sheet of its own, as the queue opens it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedSheet(song: Song, onDismiss: () -> Unit) {
    MeloBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().belowStatusBar().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            val title = stringResource(R.string.speed_title)
            if (isBrutalDesign()) `in`.melo.presentation.brutal.BrutalSheetTitle(title)
            else Text(
                title, Modifier.padding(horizontal = 24.dp, vertical = 4.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface,
            )
            SpeedPanel(song)
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** How fast [song] plays, and whether silences are left out. */
@Composable
fun SpeedPanel(song: Song) {
    val store = SettingsStore.get(LocalContext.current)
    val settings by store.settings.collectAsStateWithLifecycle()
    val hold = rememberSpeedHold()
    val float by PlaybackSpeed.floatOutput.collectAsStateWithLifecycle(false)
    val show = showIdOf(song.id, song.showId)
    var everyShow by rememberSaveable(show) { mutableStateOf(false) }
    val chosen = if (show != null && everyShow) settings.podcastSpeed else settings.speedOf(show)
    SpeedControls(
        value = if (hold != null) SPEED_NORMAL else chosen,
        onValue = { value -> store.update { if (everyShow) it.withPodcastSpeed(show, value) else it.withSpeed(show, value) } },
        show = show != null,
        scopes = when {
            show == null -> emptyList()
            show.startsWith(LibriVox.ID) -> listOf(stringResource(R.string.speed_this_book), stringResource(R.string.speed_all_podcasts_books))
            else -> listOf(stringResource(R.string.speed_this_show), stringResource(R.string.speed_all_podcasts))
        },
        scope = if (everyShow) 1 else 0,
        onScope = { everyShow = it == 1 },
        heldBecause = speedHoldReason(hold),
        skipSilence = settings.skipSilence,
        onSkipSilence = { on -> store.update { it.copy(skipSilence = on) } },
        skipBlocked = float,
    )
}

/** What the page is set to and does, the same in every look. */
private class SpeedState(
    val value: Int,
    val show: Boolean,
    val enabled: Boolean,
    /** Moves the number alone, while a finger is still choosing. */
    val preview: (Int) -> Unit,
    /** Plays at what was last shown. */
    val settle: () -> Unit,
    val choose: (Int) -> Unit,
    val scopes: List<String>,
    val scope: Int,
    val onScope: (Int) -> Unit,
    val skipSilence: Boolean,
    val onSkipSilence: (Boolean) -> Unit,
    val skipEnabled: Boolean,
    val skipNote: String,
) {
    val presets = speedPresets(show)
    val range = SPEED_MIN.toFloat()..maxSpeed(show).toFloat()
    val canReset get() = enabled && value != SPEED_NORMAL
}

@Composable
private fun SpeedControls(
    value: Int,
    onValue: (Int) -> Unit,
    show: Boolean,
    scopes: List<String>,
    scope: Int,
    onScope: (Int) -> Unit,
    heldBecause: String?,
    skipSilence: Boolean,
    onSkipSilence: (Boolean) -> Unit,
    skipBlocked: Boolean,
) {
    // A dragged slider or a held key only moves the number; the player follows when it is let go.
    var draft by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(value, scope, heldBecause) { draft = null }
    val state = SpeedState(
        value = if (heldBecause != null) value else draft ?: value,
        show = show,
        enabled = heldBecause == null,
        preview = { draft = it.coerceIn(SPEED_MIN, maxSpeed(show)) },
        settle = { draft?.let { if (it != value) onValue(it) } },
        choose = { draft = it; onValue(it) },
        scopes = scopes, scope = scope, onScope = onScope,
        skipSilence = skipSilence, onSkipSilence = onSkipSilence,
        skipEnabled = heldBecause == null && !skipBlocked,
        skipNote = heldBecause ?: stringResource(if (skipBlocked) R.string.speed_skip_silence_unavailable else R.string.speed_skip_silence_note),
    )
    // Large text gets two buttons to a row, so that none is cut.
    val large = LocalDensity.current.fontScale > 1.3f
    when {
        isMaterialDesign() -> GoogleSpeed(state, if (large) 2 else if (show) 4 else 3, large)
        isBrutalDesign() -> BrutalSpeed(state, if (large) 2 else if (show) 4 else 3, large)
        else -> MeloSpeed(state, if (large) 2 else 3)
    }
}

/**
 * A key's touches: a tap is one step, and holding it goes on stepping. Returns what to call for a
 * tap; [source] has to be the key's own.
 */
@Composable
private fun rememberStepping(state: SpeedState, by: Int, source: MutableInteractionSource): () -> Unit {
    val current by rememberUpdatedState(state)
    val pressed by source.collectIsPressedAsState()
    val stepped = remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (pressed) {
            delay(HOLD_BEFORE_STEPPING_MS)
            while (true) {
                stepped.value = true
                current.preview(current.value + by)
                delay(HOLD_STEP_MS)
            }
        } else if (stepped.value) {
            stepped.value = false
            current.settle()
        }
    }
    return { if (!stepped.value) current.choose((current.value + by).coerceIn(SPEED_MIN, maxSpeed(current.show))) }
}

private const val HOLD_BEFORE_STEPPING_MS = 450L
private const val HOLD_STEP_MS = 110L

private fun SpeedState.canStep(by: Int) = enabled && (if (by < 0) value > SPEED_MIN else value < maxSpeed(show))

@Composable
private fun stepIcon(by: Int): ImageVector = if (by < 0) MeloIcons.Minus else MeloIcons.Add

@Composable
private fun stepName(by: Int): String = stringResource(if (by < 0) R.string.speed_slower else R.string.speed_faster)

/** The number is read out whenever it changes, as "1.25 times". */
@Composable
private fun Modifier.spokenSpeed(value: Int): Modifier {
    val spoken = speedSpoken(value)
    return semantics { contentDescription = spoken; liveRegion = LiveRegionMode.Polite }
}

@Composable
private fun SpeedSlider(state: SpeedState, steps: Int, modifier: Modifier) {
    val name = stringResource(R.string.speed_title)
    val spoken = speedSpoken(state.value)
    MeloSlider(
        value = state.value.toFloat(),
        onValueChange = { state.preview(speedStep(it, state.show)) },
        onValueChangeFinished = state.settle,
        modifier = modifier.semantics { contentDescription = name; stateDescription = spoken },
        enabled = state.enabled,
        valueRange = state.range,
        steps = steps,
    )
}

/** A skip-silence row's touches, for the whole of it. Only Google's shows them on the row itself. */
@Composable
private fun Modifier.skipToggle(state: SpeedState): Modifier = toggleable(
    state.skipSilence, remember { MutableInteractionSource() }, if (isMaterialDesign()) ripple() else null,
    enabled = state.skipEnabled, role = Role.Switch, onValueChange = state.onSkipSilence,
)

// Melo and Apple: round keys, pills and the thin slider.

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MeloSpeed(state: SpeedState, columns: Int) = Column(Modifier.fillMaxWidth()) {
    val colors = meloMenuColors()
    val type = MaterialTheme.typography
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        MeloStepKey(state, -SPEED_STEP)
        Text(
            speedLabel(state.value), Modifier.weight(1f).spokenSpeed(state.value), color = colors.label, textAlign = TextAlign.Center, maxLines = 1,
            style = type.headlineLarge.copy(fontSize = MeloTextSize.Display, lineHeight = MeloTextSize.Display * 1.2f, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
        )
        MeloStepKey(state, SPEED_STEP)
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp).selectableGroup()) {
        state.presets.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { preset ->
                    MeloChip(speedLabel(preset), preset == state.value, { state.choose(preset) }, Modifier.weight(1f), state.enabled, fill = true)
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    SpeedSlider(state, steps = (maxSpeed(state.show) - SPEED_MIN) / SPEED_STEP - 1, Modifier.fillMaxWidth().padding(horizontal = 16.dp))
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(speedLabel(SPEED_MIN), style = type.bodySmall, color = colors.secondaryLabel)
        Text(speedLabel(maxSpeed(state.show)), style = type.bodySmall, color = colors.secondaryLabel)
    }
    if (state.scopes.isNotEmpty()) {
        Text(
            stringResource(R.string.speed_applies_to), Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp).semantics { heading() },
            style = type.bodySmall, color = colors.secondaryLabel,
        )
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 14.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.scopes.forEachIndexed { index, name -> MeloChip(name, index == state.scope, { state.onScope(index) }, enabled = state.enabled) }
        }
    }
    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp).height(1.dp).background(colors.separator))
    Row(
        Modifier.fillMaxWidth().skipToggle(state).padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.speed_skip_silence), style = type.titleMedium.copy(fontWeight = FontWeight.Normal), color = colors.label.copy(alpha = if (state.skipEnabled) 1f else 0.4f))
            Text(state.skipNote, style = type.bodySmall, color = colors.secondaryLabel)
        }
        MeloSwitch(state.skipSilence, null, enabled = state.skipEnabled)
    }
    val reset = remember { MutableInteractionSource() }
    val pressed by reset.collectIsPressedAsState()
    Box(
        Modifier.fillMaxWidth().background(if (pressed) colors.pressed else Color.Transparent).heightIn(min = 44.dp)
            .clickable(reset, indication = null, enabled = state.canReset, role = Role.Button) { state.choose(SPEED_NORMAL) }
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(stringResource(R.string.speed_reset), style = type.titleMedium.copy(fontWeight = FontWeight.Normal), color = colors.label.copy(alpha = if (state.canReset) 1f else 0.4f))
    }
}

@Composable
private fun MeloStepKey(state: SpeedState, by: Int) {
    val source = remember { MutableInteractionSource() }
    val step = rememberStepping(state, by, source)
    val on = state.canStep(by)
    Box(
        Modifier.size(44.dp).meloPress(source, on).clip(CircleShape).background(MaterialTheme.colorScheme.controlFill)
            .clickable(source, indication = null, enabled = on, role = Role.Button, onClick = step)
            .alpha(if (on) 1f else MeloAlpha.Disabled),
        contentAlignment = Alignment.Center,
    ) { Icon(stepIcon(by), stepName(by), Modifier.size(20.dp), meloMenuColors().label) }
}

// Google: tonal buttons, connected button groups and Material's slider.

@Composable
private fun GoogleSpeed(state: SpeedState, columns: Int, stacked: Boolean) = Column(Modifier.fillMaxWidth()) {
    val scheme = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        GoogleStepKey(state, -SPEED_STEP)
        Text(
            speedLabel(state.value), Modifier.weight(1f).spokenSpeed(state.value), color = scheme.onSurface, textAlign = TextAlign.Center, maxLines = 1,
            style = type.displaySmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
        )
        GoogleStepKey(state, SPEED_STEP)
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        state.presets.chunked(columns).forEach { row ->
            GoogleToggleGroup(row.map { speedLabel(it) }, row.indexOf(state.value), { state.choose(row[it]) }, Modifier.fillMaxWidth(), enabled = state.enabled)
        }
    }
    // No steps: Material would draw a dot for each of them.
    SpeedSlider(state, steps = 0, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp))
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(speedLabel(SPEED_MIN), style = type.bodySmall, color = scheme.onSurfaceVariant)
        Text(speedLabel(maxSpeed(state.show)), style = type.bodySmall, color = scheme.onSurfaceVariant)
    }
    if (state.scopes.isNotEmpty()) {
        Text(
            stringResource(R.string.speed_applies_to), Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
            style = type.titleSmall, color = scheme.primary,
        )
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (stacked) state.scopes.forEachIndexed { index, name ->
                GoogleToggleGroup(listOf(name), if (index == state.scope) 0 else -1, { state.onScope(index) }, Modifier.fillMaxWidth(), enabled = state.enabled)
            } else GoogleToggleGroup(state.scopes, state.scope, state.onScope, Modifier.fillMaxWidth(), enabled = state.enabled)
        }
        Spacer(Modifier.height(16.dp))
    }
    GoogleRowCluster {
        GoogleRow(Modifier.clip(googleRowShape()).skipToggle(state), endPadding = 16.dp) {
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(stringResource(R.string.speed_skip_silence), style = type.bodyLarge, fontWeight = FontWeight.Medium, color = scheme.onSurface.copy(alpha = if (state.skipEnabled) 1f else MeloAlpha.Disabled))
                Text(state.skipNote, style = type.bodyMedium, color = scheme.onSurfaceVariant)
            }
            MeloSwitch(state.skipSilence, null, enabled = state.skipEnabled)
        }
        GoogleRow(onClick = { state.choose(SPEED_NORMAL) }, enabled = state.canReset, minHeight = 52.dp, endPadding = 16.dp) {
            Text(stringResource(R.string.speed_reset), Modifier.weight(1f).padding(start = 4.dp), style = type.bodyLarge, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun GoogleStepKey(state: SpeedState, by: Int) {
    val source = remember { MutableInteractionSource() }
    FilledTonalIconButton(rememberStepping(state, by, source), Modifier.size(48.dp), enabled = state.canStep(by), interactionSource = source) {
        Icon(stepIcon(by), stepName(by), Modifier.size(24.dp))
    }
}

// Neo-Brutalism: everything in ruled blocks, and no slider.

@Composable
private fun BrutalSpeed(state: SpeedState, columns: Int, stacked: Boolean) = Column(Modifier.fillMaxWidth().padding(horizontal = Brutal.Edge)) {
    val type = MaterialTheme.typography
    RuledBlock(Modifier.fillMaxWidth().padding(top = 12.dp), shadow = 0.dp) {
        RuledRow(Modifier.fillMaxWidth()) {
            BrutalStepKey(state, -SPEED_STEP, Modifier.width(56.dp))
            BrutalCell(Modifier.weight(1f).height(StepKeyHeight)) {
                StretchText(speedLabel(state.value), BrutalNames.Song, Modifier.padding(horizontal = 4.dp).spokenSpeed(state.value))
            }
            BrutalStepKey(state, SPEED_STEP, Modifier.width(56.dp))
        }
        state.presets.chunked(columns).forEach { row ->
            RuledRow(Modifier.fillMaxWidth().selectableGroup()) {
                row.forEach { preset -> BrutalChoice(speedLabel(preset), preset == state.value, state.enabled, stacked, Modifier.weight(1f)) { state.choose(preset) } }
            }
        }
    }
    if (state.scopes.isNotEmpty()) {
        Text(
            stringResource(R.string.speed_applies_to), Modifier.padding(top = 16.dp, bottom = 6.dp).semantics { heading() },
            style = type.titleSmall, color = Brutal.ink,
        )
        RuledBlock(Modifier.fillMaxWidth(), shadow = 0.dp) {
            state.scopes.withIndex().chunked(if (stacked) 1 else 2).forEach { row ->
                RuledRow(Modifier.fillMaxWidth().selectableGroup()) {
                    row.forEach { (index, name) -> BrutalChoice(name, index == state.scope, state.enabled, stacked, Modifier.weight(1f)) { state.onScope(index) } }
                }
            }
        }
    }
    RuledBlock(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), shadow = 0.dp) {
        BrutalRow(Modifier.skipToggle(state), startPadding = 14.dp, endPadding = 12.dp, ruleOver = false, ruleUnder = false) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.speed_skip_silence), style = type.titleMedium, color = Brutal.ink.copy(alpha = if (state.skipEnabled) 1f else MeloAlpha.Disabled))
                Text(state.skipNote, style = type.bodySmall, color = Brutal.second)
            }
            BrutalSwitch(state.skipSilence, null, enabled = state.skipEnabled)
        }
        BrutalRow(
            onClick = { state.choose(SPEED_NORMAL) }, enabled = state.canReset, minHeight = 52.dp,
            startPadding = 14.dp, endPadding = 14.dp, ruleOver = false, ruleUnder = false,
        ) { Text(stringResource(R.string.speed_reset), Modifier.weight(1f), style = type.titleMedium) }
    }
}

private val StepKeyHeight = 64.dp

@Composable
private fun BrutalStepKey(state: SpeedState, by: Int, modifier: Modifier) {
    val source = remember { MutableInteractionSource() }
    BrutalCell(
        modifier.height(StepKeyHeight), onClick = rememberStepping(state, by, source), enabled = state.canStep(by),
        description = stepName(by), interactionSource = source,
    ) { Icon(stepIcon(by), contentDescription = null, Modifier.size(22.dp)) }
}

@Composable
private fun BrutalChoice(name: String, chosen: Boolean, enabled: Boolean, tall: Boolean, modifier: Modifier, onClick: () -> Unit) = BrutalCell(
    modifier.height(if (tall) 60.dp else Brutal.Target), if (chosen) BrutalFill.CHOSEN else BrutalFill.CELL, onClick,
    enabled = enabled, role = Role.RadioButton, chosen = chosen,
) { NarrowingText(name, MaterialTheme.typography.titleSmall, Modifier.padding(horizontal = 6.dp)) }

/** The queue's button in Melo, Apple and Google: how fast it plays, shown only while that is not 1x. */
@Composable
fun SpeedPill(value: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val google = isMaterialDesign()
    val scheme = MaterialTheme.colorScheme
    val name = stringResource(R.string.queue_cd_speed, speedNumber(value, LocalConfiguration.current.locales[0]))
    // The pill is lower than what takes the touch around it.
    Box(
        modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.heightIn(min = if (google) 40.dp else 34.dp).clip(CircleShape)
                .background(if (google) scheme.primary else Color.White.copy(alpha = 0.10f))
                .padding(horizontal = if (google) 14.dp else 13.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                speedLabel(value), color = if (google) scheme.onPrimary else scheme.primary, maxLines = 1,
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
