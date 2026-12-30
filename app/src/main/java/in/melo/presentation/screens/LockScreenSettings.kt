/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.lockscreen.LockArt
import `in`.melo.lockscreen.LockClock
import `in`.melo.lockscreen.LockClockColour
import `in`.melo.lockscreen.LockClockFont
import `in`.melo.lockscreen.LockFace
import `in`.melo.lockscreen.LockOption
import `in`.melo.lockscreen.LockScreenAccess
import `in`.melo.lockscreen.LockScreenLook
import `in`.melo.lockscreen.LockScreenPreview
import `in`.melo.lockscreen.LockScreenSession
import `in`.melo.lockscreen.LockShortcut
import `in`.melo.presentation.components.player.rememberPreviewSamples
import `in`.melo.presentation.icons.MeloIcons

/** The player over the phone's lock screen: how it looks, what is on it, and what the phone has to allow. */
@Composable
internal fun LockScreenSettings(model: MeloModel, navController: NavHostController) {
    val s by model.ui.settings.collectAsStateWithLifecycle()
    val update = model.ui::updateSettings
    val context = LocalContext.current
    val outcome by LockScreenSession.outcome.collectAsStateWithLifecycle()
    var allowed by remember { mutableStateOf(LockScreenAccess.granted(context)) }
    // The switches are the phone's own pages: read again on the way back from them.
    LifecycleResumeEffect(Unit) {
        allowed = LockScreenAccess.granted(context)
        onPauseOrDispose {}
    }
    val look = LockScreenLook.of(s)
    val options = LockScreenLook.optionsOf(look.face)
    val own = stringResource(R.string.settings_lock_screen_own)
    val note = stringResource(R.string.settings_lock_screen_choice_note)
    SettingsScaffold(
        stringResource(R.string.settings_lock_screen_title),
        navController,
        pinned = {
            SettingsPreviewPane(stringResource(R.string.settings_preview_caption)) { modifier ->
                val stable by model.ui.stablePlayerState.collectAsStateWithLifecycle()
                val song = stable.currentSong ?: rememberPreviewSamples()?.get(1)
                LockScreenPreview(s, song?.title.orEmpty(), song?.displayArtist.orEmpty(), song?.albumArtUriString, modifier)
            }
        },
    ) {
        SettingsSection(title = null, footer = stringResource(R.string.settings_lock_screen_footer)) {
            SwitchSettingItem(
                stringResource(R.string.settings_lock_screen_show_title),
                stringResource(when {
                    s.lockScreen && !allowed -> R.string.settings_lock_screen_needs_permission
                    s.lockScreen && outcome == LockScreenSession.Outcome.BLOCKED -> R.string.settings_lock_screen_blocked
                    else -> R.string.settings_lock_screen_show_subtitle
                }),
                s.lockScreen,
                { on -> update { it.copy(lockScreen = on) } },
                leadingIcon = { RowGlyph(MeloIcons.Lock) },
            )
        }
        // Still to be allowed: this comes before the choices, which do nothing until it is.
        if (!allowed) PhoneSwitches(allowed = false)
        SettingsSection(title = stringResource(R.string.settings_lock_screen_look_section)) {
            Choice(
                R.string.settings_lock_screen_face_title, stringResource(R.string.settings_lock_screen_face_note), MeloIcons.Palette, s.lockScreenFace,
                mapOf(LockScreenLook.AUTO to stringResource(R.string.settings_lock_screen_face_auto)) + LockFace.entries.associate { it.key to stringResource(it.label()) },
            ) { key -> update { it.copy(lockScreenFace = key) } }
        }
        SettingsSection(title = stringResource(R.string.settings_lock_screen_clock_section)) {
            Choice(
                R.string.settings_lock_screen_clock_title, note, MeloIcons.Schedule, s.lockScreenClock,
                mapOf(LockScreenLook.AUTO to own) + LockClock.entries.associate { it.key to stringResource(it.label()) },
            ) { key -> update { it.copy(lockScreenClock = key) } }
            if (look.clock != LockClock.OFF) Choice(
                R.string.settings_lock_screen_font_title, note, MeloIcons.Abc, s.lockScreenClockFont,
                mapOf(
                    LockClockFont.FACE.key to own,
                    LockClockFont.ROUND.key to stringResource(R.string.settings_lock_screen_font_round),
                    LockClockFont.WIDE.key to stringResource(R.string.settings_lock_screen_font_wide),
                    LockClockFont.DOTS.key to stringResource(R.string.settings_lock_screen_font_dots),
                ),
            ) { key -> update { it.copy(lockScreenClockFont = key) } }
            if (look.clock != LockClock.OFF && LockOption.CLOCK_COLOUR in options) Choice(
                R.string.settings_lock_screen_colour_title, note, MeloIcons.Palette, s.lockScreenClockColour,
                mapOf(
                    LockClockColour.PLAIN.key to stringResource(R.string.settings_lock_screen_colour_plain),
                    LockClockColour.SONG.key to stringResource(R.string.settings_lock_screen_colour_song),
                ),
            ) { key -> update { it.copy(lockScreenClockColour = key) } }
            SwitchSettingItem(
                stringResource(R.string.settings_lock_screen_date_title), stringResource(R.string.settings_lock_screen_date_subtitle),
                s.lockScreenDate, { on -> update { it.copy(lockScreenDate = on) } }, leadingIcon = { RowGlyph(MeloIcons.Schedule) },
            )
            if (LockOption.ART in options) Choice(
                R.string.settings_lock_screen_art_title, note, MeloIcons.Image, s.lockScreenArt,
                mapOf(
                    LockScreenLook.AUTO to own,
                    LockArt.FULL.key to stringResource(R.string.settings_lock_screen_art_full),
                    LockArt.SQUARE.key to stringResource(R.string.settings_lock_screen_art_square),
                ),
            ) { key -> update { it.copy(lockScreenArt = key) } }
            if (LockOption.ANIMATED in options) SwitchSettingItem(
                stringResource(R.string.settings_lock_screen_animated_title), orPaused(`in`.melo.presentation.utils.PerformancePause.COVERS, stringResource(R.string.settings_lock_screen_animated_subtitle)),
                s.lockScreenAnimated, { on -> update { it.copy(lockScreenAnimated = on) } }, leadingIcon = { RowGlyph(MeloIcons.PlayCircle) },
            )
        }
        SettingsSection(title = stringResource(R.string.settings_lock_screen_buttons_section)) {
            val names = LockShortcut.entries.associate { it.key to stringResource(it.label()) }
            Choice(R.string.settings_lock_screen_left_title, note, MeloIcons.ArrowBack, look.left.key, names) { key -> update { it.copy(lockScreenLeft = key) } }
            Choice(R.string.settings_lock_screen_right_title, note, MeloIcons.KeyboardArrowRight, look.right.key, names) { key -> update { it.copy(lockScreenRight = key) } }
        }
        SettingsSection(title = stringResource(R.string.settings_lock_screen_more_section)) {
            SwitchSettingItem(
                stringResource(R.string.settings_lock_screen_hide_title), stringResource(R.string.settings_lock_screen_hide_subtitle),
                s.lockScreenHideDetails, { on -> update { it.copy(lockScreenHideDetails = on) } }, leadingIcon = { RowGlyph(MeloIcons.VisibilityOff) },
            )
            SwitchSettingItem(
                stringResource(R.string.settings_lock_screen_paused_title), stringResource(R.string.settings_lock_screen_paused_subtitle),
                s.lockScreenWhenPaused, { on -> update { it.copy(lockScreenWhenPaused = on) } }, leadingIcon = { RowGlyph(MeloIcons.Pause) },
            )
            SwitchSettingItem(
                stringResource(R.string.settings_lock_screen_keep_on_title), stringResource(R.string.settings_lock_screen_keep_on_subtitle),
                s.lockScreenKeepOn, { on -> update { it.copy(lockScreenKeepOn = on) } }, leadingIcon = { RowGlyph(MeloIcons.Phone) },
            )
        }
        if (allowed) PhoneSwitches(allowed = true)
    }
}

@Composable
private fun PhoneSwitches(allowed: Boolean) {
    val context = LocalContext.current
    SettingsSection(title = stringResource(R.string.settings_lock_screen_permissions_section)) {
        SettingsItem(
            stringResource(R.string.settings_lock_screen_draw_over_title),
            stringResource(if (allowed) R.string.settings_lock_screen_allowed else R.string.settings_lock_screen_draw_over_subtitle),
            leadingIcon = { RowGlyph(MeloIcons.Phone) },
            trailingIcon = { SettingsChevron() },
            onClick = { LockScreenAccess.openDrawOver(context) },
        )
        if (LockScreenAccess.maker != LockScreenAccess.Maker.OTHER) SettingsItem(
            stringResource(R.string.settings_lock_screen_maker_title),
            stringResource(R.string.settings_lock_screen_maker_subtitle),
            leadingIcon = { RowGlyph(MeloIcons.Settings) },
            trailingIcon = { SettingsChevron() },
            onClick = { LockScreenAccess.openMakerPage(context) },
        )
    }
}

@Composable
private fun RowGlyph(icon: ImageVector) = Icon(icon, null, tint = MaterialTheme.colorScheme.secondary)

@Composable
private fun Choice(title: Int, note: String, icon: ImageVector, chosen: String, options: Map<String, String>, choose: (String) -> Unit) =
    ThemeSelectorItem(stringResource(title), note, options, chosen, choose) { RowGlyph(icon) }

private fun LockFace.label(): Int = when (this) {
    LockFace.COVER -> R.string.settings_lock_screen_face_cover
    LockFace.QUIET -> R.string.settings_lock_screen_face_quiet
    LockFace.MATERIAL -> R.string.settings_lock_screen_face_material
    LockFace.POSTER -> R.string.settings_lock_screen_face_poster
    LockFace.LYRICS -> R.string.settings_lock_screen_face_lyrics
    LockFace.NIGHT -> R.string.settings_lock_screen_face_night
}

private fun LockClock.label(): Int = when (this) {
    LockClock.LARGE -> R.string.settings_lock_screen_clock_large
    LockClock.STACKED -> R.string.settings_lock_screen_clock_stacked
    LockClock.COMPACT -> R.string.settings_lock_screen_clock_compact
    LockClock.OFF -> R.string.settings_lock_screen_clock_off
}

private fun LockShortcut.label(): Int = when (this) {
    LockShortcut.NONE -> R.string.swipe_action_none
    LockShortcut.TORCH -> R.string.settings_lock_screen_shortcut_torch
    LockShortcut.CAMERA -> R.string.lock_screen_camera
    LockShortcut.OPEN -> R.string.lock_screen_open_melo
    LockShortcut.LIKE -> R.string.car_button_like
    LockShortcut.LYRICS -> R.string.car_button_lyrics
    LockShortcut.SHUFFLE -> R.string.car_button_shuffle
    LockShortcut.REPEAT -> R.string.car_button_repeat
}
