/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.data.lyrics.LyricsTranslation
import `in`.melo.data.lyrics.TRANSLATION_LANGUAGES
import `in`.melo.data.lyrics.translationLanguageName
import `in`.melo.presentation.components.MeloButton
import `in`.melo.presentation.components.MeloButtonSize
import `in`.melo.presentation.components.MeloButtonStyle
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.ui.glass.MeloAlertDialog
import java.util.Locale
import `in`.melo.presentation.components.MeloTextField

/** The label for the lyrics translation setting: the chosen language, or the app's. */
@Composable
internal fun translationSettingLabel(code: String): String {
    val locale = LocalConfiguration.current.locales[0]
    return if (code.isBlank()) {
        stringResource(R.string.settings_lyrics_translation_app_language_detail, translationLanguageName(LyricsTranslation.appTarget(locale), locale))
    } else {
        translationLanguageName(code, locale)
    }
}

/**
 * Which language the lyrics menu translates into. The first row is not a language: blank follows
 * the app, which keeps working when the app language changes. A pick applies at once.
 */
@Composable
internal fun TranslationLanguageDialog(selected: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    var filter by rememberSaveable { mutableStateOf("") }
    val named = remember(locale) {
        TRANSLATION_LANGUAGES.map { it.code to translationLanguageName(it.code, locale) }.sortedBy { it.second.lowercase(locale) }
    }
    val shown = remember(named, filter) {
        val query = filter.trim().lowercase(locale)
        if (query.isEmpty()) named
        else named.filter { (code, name) -> name.lowercase(locale).contains(query) || code.lowercase(Locale.ROOT).startsWith(query) }
    }
    val appLanguage = stringResource(R.string.settings_lyrics_translation_app_language)

    MeloAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_lyrics_translation_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MeloTextField(
                    value = filter, onValueChange = { filter = it },
                    label = { Text(stringResource(R.string.settings_lyrics_translation_filter)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
                    if (filter.isBlank()) item(key = "") { LanguageRow(appLanguage, selected.isBlank()) { onSelect("") } }
                    items(shown, key = { it.first }) { (code, name) ->
                        LanguageRow(name, selected.equals(code, ignoreCase = true)) { onSelect(code) }
                    }
                }
            }
        },
        confirmButton = {
            MeloButton(
                text = stringResource(R.string.common_cancel), onClick = onDismiss,
                size = MeloButtonSize.Medium, style = MeloButtonStyle.Text,
            )
        },
    )
}

@Composable
private fun LanguageRow(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            name, modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        if (selected) Icon(MeloIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}
