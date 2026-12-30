/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.data.preferences.CarButton
import `in`.melo.data.preferences.CarTab
import `in`.melo.data.preferences.carButtonList
import `in`.melo.data.preferences.carTabAvailable
import `in`.melo.data.preferences.carTabList
import `in`.melo.data.preferences.withCarButton
import `in`.melo.data.preferences.withCarButtonMoved
import `in`.melo.data.preferences.withCarTab
import `in`.melo.data.preferences.withCarTabMoved
import `in`.melo.data.preferences.withScreenOnCar
import `in`.melo.playback.CarBluetooth
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.icons.meloPainter

/** Melo in the car: Android Auto's tabs and buttons, lyrics there, and the screen in a car with Bluetooth only. */
@Composable
internal fun CarSettings(model: MeloModel, navController: NavHostController) {
    val s by model.ui.settings.collectAsStateWithLifecycle()
    val update = model.ui::updateSettings
    SettingsScaffold(stringResource(R.string.settings_car_title), navController) {
        SettingsSection(title = stringResource(R.string.settings_car_tabs_section), footer = stringResource(R.string.settings_car_tabs_footer)) {
            val tabs = s.carTabList()
            // The chosen ones first, in the car's order; the rest wait below them.
            (tabs + CarTab.entries.filterNot { it in tabs }).forEach { tab ->
                val name = stringResource(tab.label)
                val index = tabs.indexOf(tab)
                val shown = index >= 0
                val available = s.carTabAvailable(tab)
                ReorderSwitchSettingItem(
                    title = name,
                    subtitle = stringResource(when {
                        !available -> R.string.settings_car_tab_unavailable
                        shown -> R.string.settings_car_tab_shown
                        tab == CarTab.Library -> R.string.settings_car_tab_library_hidden
                        CarTab.Library in tabs -> R.string.settings_car_tab_in_library
                        else -> R.string.settings_car_tab_hidden
                    }),
                    checked = shown,
                    onCheckedChange = { on -> update { it.withCarTab(tab, on) } },
                    canMoveUp = index > 0,
                    canMoveDown = shown && index < tabs.lastIndex,
                    onMove = { by -> update { it.withCarTabMoved(tab, by) } },
                    moveUpDescription = stringResource(R.string.settings_nav_move_up, name),
                    moveDownDescription = stringResource(R.string.settings_nav_move_down, name),
                    leadingIcon = { RowIcon(meloPainter(tab.icon)) },
                    enabled = available,
                    // A car draws four tabs and needs at least one.
                    switchEnabled = available && if (shown) tabs.size > 1 else tabs.size < CarTab.MOST,
                )
            }
        }
        SettingsSection(title = stringResource(R.string.settings_car_buttons_section), footer = stringResource(R.string.settings_car_buttons_footer)) {
            val buttons = s.carButtonList()
            (buttons + CarButton.entries.filterNot { it in buttons }).forEach { button ->
                val name = stringResource(button.label)
                val index = buttons.indexOf(button)
                val shown = index >= 0
                ReorderSwitchSettingItem(
                    title = name,
                    subtitle = stringResource(if (shown) R.string.settings_car_button_shown else R.string.settings_car_button_hidden),
                    checked = shown,
                    onCheckedChange = { on -> update { it.withCarButton(button, on) } },
                    canMoveUp = index > 0,
                    canMoveDown = shown && index < buttons.lastIndex,
                    onMove = { by -> update { it.withCarButtonMoved(button, by) } },
                    moveUpDescription = stringResource(R.string.settings_nav_move_up, name),
                    moveDownDescription = stringResource(R.string.settings_nav_move_down, name),
                    leadingIcon = { RowIcon(button.painter()) },
                )
            }
        }
        SettingsSection(title = stringResource(R.string.settings_car_driving_section)) {
            SwitchSettingItem(
                stringResource(R.string.settings_car_lyrics_title), stringResource(R.string.settings_car_lyrics_subtitle), s.carLyrics,
                { v -> update { it.copy(carLyrics = v) } }, leadingIcon = { RowIcon(meloPainter(R.drawable.rounded_lyrics_24)) },
            )
            SwitchSettingItem(
                stringResource(R.string.settings_car_hold_title), stringResource(R.string.settings_car_hold_subtitle), s.carHoldToSeek,
                { v -> update { it.copy(carHoldToSeek = v) } }, leadingIcon = { RowIcon(rememberVectorPainter(MeloIcons.FastForward)) },
            )
        }
        SettingsSection(title = stringResource(R.string.settings_car_screen_section), footer = stringResource(R.string.settings_car_screen_footer)) {
            val context = LocalContext.current
            val connected by remember(context) { CarBluetooth.connected(context) }.collectAsStateWithLifecycle(emptySet())
            val names = (connected + s.screenOnCars).distinct()
            names.forEach { name ->
                SwitchSettingItem(
                    name, stringResource(if (name in connected) R.string.settings_car_screen_connected else R.string.settings_car_screen_away),
                    name in s.screenOnCars, { on -> update { it.withScreenOnCar(name, on) } },
                    leadingIcon = { RowIcon(rememberVectorPainter(MeloIcons.Bluetooth)) },
                )
            }
            if (names.isEmpty()) SwitchSettingItem(
                stringResource(R.string.settings_car_screen_none_title), stringResource(R.string.settings_car_screen_none_subtitle),
                checked = false, onCheckedChange = {}, enabled = false,
                leadingIcon = { RowIcon(rememberVectorPainter(MeloIcons.Bluetooth)) },
            )
        }
    }
}

@Composable
private fun RowIcon(painter: Painter) = Icon(painter, null, tint = MaterialTheme.colorScheme.secondary)

@get:StringRes
private val CarTab.label: Int get() = when (this) {
    CarTab.Home -> R.string.nav_bar_home
    CarTab.Liked -> R.string.liked_title
    CarTab.Playlists -> R.string.library_tab_playlists
    CarTab.Library -> R.string.nav_bar_library
    CarTab.Queue -> R.string.queue_title
    CarTab.Recent -> R.string.home_recent
    CarTab.Podcasts -> R.string.nav_bar_podcasts
    CarTab.Audiobooks -> R.string.audiobooks_title
    CarTab.Downloads -> R.string.library_tab_downloads
    CarTab.Albums -> R.string.library_tab_albums
    CarTab.Artists -> R.string.library_tab_artists
}

/** The icon the car draws for the tab, so the two are recognised as the same. */
@get:DrawableRes
private val CarTab.icon: Int get() = when (this) {
    CarTab.Home -> R.drawable.ic_car_home
    CarTab.Liked -> R.drawable.ic_car_liked
    CarTab.Playlists -> R.drawable.ic_car_playlists
    CarTab.Library -> R.drawable.ic_car_library
    CarTab.Queue -> R.drawable.ic_car_queue
    CarTab.Recent -> R.drawable.ic_car_recent
    CarTab.Podcasts -> R.drawable.ic_car_podcasts
    CarTab.Audiobooks -> R.drawable.ic_car_audiobooks
    CarTab.Downloads -> R.drawable.ic_car_downloads
    CarTab.Albums -> R.drawable.ic_car_albums
    CarTab.Artists -> R.drawable.ic_car_artists
}

@get:StringRes
private val CarButton.label: Int get() = when (this) {
    CarButton.Like -> R.string.car_button_like
    CarButton.Shuffle -> R.string.car_button_shuffle
    CarButton.Repeat -> R.string.car_button_repeat
    CarButton.Radio -> R.string.car_start_radio
    CarButton.SkipBack -> R.string.car_skip_back
    CarButton.SkipAhead -> R.string.car_skip_ahead
    CarButton.Lyrics -> R.string.car_button_lyrics
}

@Composable
private fun CarButton.painter(): Painter = when (this) {
    CarButton.Like -> meloPainter(R.drawable.ic_car_like)
    CarButton.Shuffle -> meloPainter(R.drawable.ic_car_shuffle)
    CarButton.Repeat -> meloPainter(R.drawable.ic_car_repeat)
    CarButton.Radio -> meloPainter(R.drawable.ic_car_radio)
    CarButton.SkipBack -> rememberVectorPainter(MeloIcons.Rewind)
    CarButton.SkipAhead -> rememberVectorPainter(MeloIcons.FastForward)
    CarButton.Lyrics -> meloPainter(R.drawable.rounded_lyrics_24)
}
