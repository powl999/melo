/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import android.app.ActivityManager
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.Onboarding
import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.preferences.DesignOnlySetting
import `in`.melo.data.preferences.DesignSettings
import `in`.melo.presentation.components.MeloBottomSheet
import `in`.melo.presentation.components.MeloButton
import `in`.melo.presentation.components.MeloButtonSize
import `in`.melo.presentation.components.MeloButtonStyle
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.utils.PerformanceMode
import `in`.melo.presentation.utils.PerformancePause
import `in`.melo.presentation.utils.PerformanceReason
import `in`.melo.ui.glass.MeloAlertDialog
import `in`.melo.ui.theme.MeloLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Performance mode and what it pauses, among the rows of Motion and speed. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun PerformanceRows(s: AppSettings, model: MeloModel) {
    val mode = PerformanceMode.get(LocalContext.current)
    val reason by mode.reason.collectAsStateWithLifecycle()
    var choosing by remember { mutableStateOf(false) }
    ThemeSelectorItem(
        label = stringResource(R.string.performance_title),
        description = stringResource(R.string.performance_subtitle),
        options = mapOf(
            AppSettings.PERFORMANCE_OFF to stringResource(R.string.performance_off),
            AppSettings.PERFORMANCE_AUTO to stringResource(R.string.performance_auto),
            AppSettings.PERFORMANCE_ON to stringResource(R.string.performance_on),
        ),
        details = mapOf(
            AppSettings.PERFORMANCE_OFF to stringResource(R.string.performance_off_detail),
            AppSettings.PERFORMANCE_AUTO to stringResource(R.string.performance_auto_detail),
            AppSettings.PERFORMANCE_ON to stringResource(R.string.performance_on_detail),
        ),
        selectedKey = s.performanceMode,
        onSelectionChanged = { key -> model.ui.updateSettings { it.copy(performanceMode = key) } },
        leadingIcon = { Icon(MeloIcons.Speed, null, tint = MaterialTheme.colorScheme.secondary) },
    )
    if (s.performanceMode != AppSettings.PERFORMANCE_OFF) SettingsItem(
        title = stringResource(R.string.performance_what),
        subtitle = stringResource(
            when (reason) {
                PerformanceReason.CHOSEN -> R.string.performance_now
                PerformanceReason.BATTERY_SAVER -> R.string.performance_now_battery
                PerformanceReason.HEAT -> R.string.performance_now_hot
                null -> R.string.performance_idle
            }
        ),
        leadingIcon = { Icon(MeloIcons.Pause, null, tint = MaterialTheme.colorScheme.secondary) },
        trailingIcon = { SettingsChevron() },
        onClick = { choosing = true },
    )
    if (choosing) MeloBottomSheet(onDismissRequest = { choosing = false }) {
        // The settings search stays outside: every switch shows here.
        CompositionLocalProvider(LocalSettingsFilter provides null) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = MeloLayout.Space4).padding(bottom = MeloLayout.Space6),
            ) {
                SettingsSection(title = stringResource(R.string.performance_what), footer = stringResource(R.string.performance_footer)) {
                    PerformancePause.entries.filter { it.concerns(s.designSystem) }.forEach { pause ->
                        SwitchSettingItem(
                            stringResource(pause.title), stringResource(pause.detail), pause.key !in s.performanceKeeps,
                            { on -> model.ui.updateSettings { it.copy(performanceKeeps = if (on) it.performanceKeeps - pause.key else it.performanceKeeps + pause.key) } },
                            leadingIcon = { Icon(pause.icon, null, tint = MaterialTheme.colorScheme.secondary) },
                        )
                    }
                }
            }
        }
    }
}

/** Whether a look has the thing [this] rests at all. */
internal fun PerformancePause.concerns(designSystem: String): Boolean = when (this) {
    PerformancePause.GLASS -> DesignSettings.shows(DesignOnlySetting.APP_STYLE, designSystem)
    PerformancePause.BACKGROUND -> DesignSettings.shows(DesignOnlySetting.AMBIENT_BACKGROUND, designSystem)
    PerformancePause.BARS -> `in`.melo.ui.theme.MeloDesign.of(designSystem) == `in`.melo.ui.theme.MeloDesign.MATERIAL ||
        DesignSettings.progressStyles(designSystem).size > 1
    else -> true
}

private val PerformancePause.title: Int get() = when (this) {
    PerformancePause.GLASS -> R.string.performance_glass
    PerformancePause.BLUR -> R.string.performance_blur
    PerformancePause.BACKGROUND -> R.string.performance_background
    PerformancePause.COVERS -> R.string.performance_covers
    PerformancePause.BARS -> R.string.performance_bars
    PerformancePause.SCREEN -> R.string.performance_screen
}

private val PerformancePause.detail: Int get() = when (this) {
    PerformancePause.GLASS -> R.string.performance_glass_detail
    PerformancePause.BLUR -> R.string.performance_blur_detail
    PerformancePause.BACKGROUND -> R.string.performance_background_detail
    PerformancePause.COVERS -> R.string.performance_covers_detail
    PerformancePause.BARS -> R.string.performance_bars_detail
    PerformancePause.SCREEN -> R.string.performance_screen_detail
}

private val PerformancePause.icon get() = when (this) {
    PerformancePause.GLASS -> MeloIcons.Tab
    PerformancePause.BLUR -> MeloIcons.BlurOff
    PerformancePause.BACKGROUND -> MeloIcons.Gradient
    PerformancePause.COVERS -> MeloIcons.Image
    PerformancePause.BARS -> MeloIcons.PlayCircle
    PerformancePause.SCREEN -> MeloIcons.FastForward
}

/** [text], or that Performance mode rests what the row sets. The row can still be changed: it counts afterwards. */
@Composable
internal fun orPaused(pause: PerformancePause, text: String): String {
    val resting by PerformanceMode.get(LocalContext.current).now.collectAsStateWithLifecycle()
    return if (pause in resting) stringResource(R.string.performance_paused) else text
}

/** Offers Performance mode, once, on a phone that Android itself counts as low on memory. */
@Composable
internal fun LighterMeloOffer(onHome: Boolean, s: AppSettings, onAccept: () -> Unit) {
    val context = LocalContext.current
    var offered by remember { mutableStateOf(false) }
    LaunchedEffect(onHome, s.performanceMode) {
        if (!onHome || s.performanceMode != AppSettings.PERFORMANCE_AUTO) return@LaunchedEffect
        val due = withContext(Dispatchers.IO) {
            context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true &&
                !context.getSharedPreferences(ASKED_STORE, Context.MODE_PRIVATE).getBoolean(ASKED, false) &&
                !Onboarding.shouldShow(context)
        }
        if (!due) return@LaunchedEffect
        delay(OFFER_DELAY_MS)
        offered = true
    }
    if (!offered) return
    val answer: (Boolean) -> Unit = { yes ->
        context.getSharedPreferences(ASKED_STORE, Context.MODE_PRIVATE).edit().putBoolean(ASKED, true).apply()
        if (yes) onAccept()
        offered = false
    }
    MeloAlertDialog(
        onDismissRequest = { answer(false) },
        title = { Text(stringResource(R.string.performance_offer_title)) },
        text = { Text(stringResource(R.string.performance_offer_text)) },
        confirmButton = { MeloButton(stringResource(R.string.performance_offer_yes), onClick = { answer(true) }, size = MeloButtonSize.Medium) },
        dismissButton = {
            MeloButton(stringResource(R.string.performance_offer_no), onClick = { answer(false) }, size = MeloButtonSize.Medium, style = MeloButtonStyle.Text)
        },
    )
}

private const val ASKED_STORE = "melo_performance"
private const val ASKED = "lighter_offered"
private const val OFFER_DELAY_MS = 2_000L
