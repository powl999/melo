/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.model

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import `in`.melo.R

@Immutable
enum class LibraryTabId(val storageKey: String, @StringRes val titleRes: Int) {
    PLAYLISTS("PLAYLISTS", R.string.library_tab_playlists),
    LIKED("LIKED", R.string.library_tab_liked),
    ALBUMS("ALBUMS", R.string.library_tab_albums),
    ARTISTS("ARTIST", R.string.library_tab_artists),
    LOCAL("LOCAL", R.string.library_tab_local),
    DOWNLOADS("DOWNLOADS", R.string.library_tab_downloads),
}
