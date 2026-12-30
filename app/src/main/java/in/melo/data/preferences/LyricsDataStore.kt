/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

/** Display options of the lyrics screen. */
val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lyrics_display")

/** The blur of the lines not being sung was kept with the display options before it was a setting. */
internal object OldLyricsBlur {
    const val ENABLED = "animated_lyrics_blur_enabled"
    const val STRENGTH = "animated_lyrics_blur_strength"

    /** Whether [key] is one the settings hold now, which a backup no longer needs. */
    fun holds(key: String): Boolean = key == ENABLED || key == STRENGTH

    /** [settings] with the old values, where there are any. */
    fun into(settings: AppSettings, enabled: Boolean?, strength: Float?): AppSettings = settings.copy(
        lyricsBlur = enabled ?: settings.lyricsBlur,
        lyricsBlurStrength = strength?.takeIf(Float::isFinite)?.coerceIn(0f, 10f) ?: settings.lyricsBlurStrength,
    )

    /**
     * Moves the old values into the settings, once: they are taken away as they are read. With
     * [keep] false they are only taken away, the settings holding newer ones.
     */
    suspend fun move(context: Context, keep: Boolean = true) {
        val enabledKey = booleanPreferencesKey(ENABLED)
        val strengthKey = floatPreferencesKey(STRENGTH)
        val saved = context.dataStore.data.first()
        val enabled = saved[enabledKey]
        val strength = saved[strengthKey]
        if (enabled == null && strength == null) return
        if (keep) SettingsStore.get(context).update { into(it, enabled, strength) }
        context.dataStore.edit { it.remove(enabledKey); it.remove(strengthKey) }
    }
}
