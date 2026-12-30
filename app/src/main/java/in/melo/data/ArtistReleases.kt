/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import androidx.annotation.StringRes
import `in`.melo.R

/** A group of records or artists on an artist's page, with a page of its own behind "Show all". */
enum class ReleaseSection(@StringRes val title: Int, /** Its name among the choices at the page's top. */ @StringRes val chip: Int = title) {
    ALL(R.string.releases_all, R.string.common_all),
    POPULAR(R.string.artist_popular_releases, R.string.artist_popular),
    ALBUMS(R.string.albums),
    SINGLES(R.string.artist_singles),
    COMPILATIONS(R.string.artist_compilations),
    APPEARS_ON(R.string.artist_appears_on),
    SIMILAR(R.string.similar_artists),
}

/** The artist's records by section, as the official page shows them; a page stored before profiles were kept has one list. */
fun releaseSections(profile: ArtistProfile?, related: List<Music>): List<Pair<ReleaseSection, List<Music>>> {
    val albums = related.filter { it.kind == MusicKind.Album }
    if (profile == null) return listOf(ReleaseSection.ALBUMS to albums.distinctBy(Music::id)).filter { it.second.isNotEmpty() }
    val byId = albums.associateBy(Music::id)
    return listOf(
        ReleaseSection.POPULAR to profile.popularReleases,
        ReleaseSection.ALBUMS to profile.albums,
        ReleaseSection.SINGLES to profile.singles,
        ReleaseSection.COMPILATIONS to profile.compilations,
        ReleaseSection.APPEARS_ON to profile.appearsOn,
    ).map { (section, ids) -> section to ids.distinct().mapNotNull(byId::get) }.filter { it.second.isNotEmpty() }
}

/** [sections] with everything the artist released themself first, where that is more than one section holds. */
fun withAllReleases(sections: List<Pair<ReleaseSection, List<Music>>>): List<Pair<ReleaseSection, List<Music>>> {
    val own = sections.filter { it.first != ReleaseSection.APPEARS_ON }
    if (own.size < 2) return sections
    return listOf(ReleaseSection.ALL to own.flatMap { it.second }.distinctBy(Music::id)) + sections
}

enum class ReleaseSort(@StringRes val title: Int) {
    /** The order the artist's page gives. */
    POPULAR(R.string.artist_popular),
    NEWEST(R.string.releases_newest_first),
    OLDEST(R.string.releases_oldest_first),
    TITLE(R.string.sort_display_title_az),
}

private val Year = Regex("""\b(19|20)\d{2}\b""")

/** The year on a release's own line, or in what is known of it. */
fun releaseYear(item: Music): Int? = Year.find(item.subtitle)?.value?.toIntOrNull() ?: releaseYearOf(item)

/** Releases without a year come last either way; ties keep the page's order. */
fun List<Music>.sortedReleases(sort: ReleaseSort): List<Music> = when (sort) {
    ReleaseSort.POPULAR -> this
    ReleaseSort.NEWEST -> sortedByDescending { releaseYear(it) ?: 0 }
    ReleaseSort.OLDEST -> sortedBy { releaseYear(it) ?: Int.MAX_VALUE }
    ReleaseSort.TITLE -> sortedBy { it.title.lowercase() }
}
