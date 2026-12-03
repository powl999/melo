/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.preferences

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * The For You page's sections: the order the listener chose and the ones they hid.
 *
 * Sections are known by key: [PICKS], [RECENT] and [MOODS] for Melo's own cards,
 * [youTubeKey] for a YouTube Music shelf (known by its title, as YouTube gives no
 * lasting id) and [libraryKey] for a library shelf. Library shelves and Recently
 * played keep their visibility in [HomeLayout], so Settings → Home and this page
 * always agree; [hidden] holds only the other sections.
 */
data class ForYouLayout(val order: List<String> = emptyList(), val hidden: Set<String> = emptySet()) {

    /**
     * [available] in the saved order. A section never placed before (a shelf YouTube
     * Music has just started showing) joins after the section it follows by default.
     */
    fun arrange(available: List<String>): List<String> {
        val present = available.toSet()
        val result = order.filter { it in present }.distinct().toMutableList()
        available.forEachIndexed { index, key ->
            if (key in result) return@forEachIndexed
            val before = available.subList(0, index).lastOrNull { it in result }
            result.add(if (before == null) 0 else result.indexOf(before) + 1, key)
        }
        return result
    }

    fun encode(): String = JSONObject()
        .put("order", JSONArray(order))
        .put("hidden", JSONArray(hidden.toList()))
        .toString()

    companion object {
        /** The library shelf a key stands for, Recently played included. */
        internal fun homeShelfOf(key: String): HomeShelf? = if (key == RECENT) HomeShelf.RECENT else libraryShelf(key)

        const val PICKS = "picks"
        const val RECENT = "recent"
        const val MOODS = "moods"
        private const val YOUTUBE_PREFIX = "yt:"
        private const val LIBRARY_PREFIX = "lib:"

        fun youTubeKey(title: String): String = YOUTUBE_PREFIX + title.trim().lowercase()
        fun libraryKey(shelf: HomeShelf): String = LIBRARY_PREFIX + shelf.key
        fun libraryShelf(key: String): HomeShelf? =
            if (key.startsWith(LIBRARY_PREFIX)) HomeShelf.entries.firstOrNull { LIBRARY_PREFIX + it.key == key } else null
        fun isYouTube(key: String): Boolean = key.startsWith(YOUTUBE_PREFIX)

        fun decode(encoded: String): ForYouLayout {
            if (encoded.isBlank()) return ForYouLayout()
            return try {
                val json = JSONObject(encoded)
                fun strings(name: String) = json.optJSONArray(name)?.let { array ->
                    (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }
                }.orEmpty()
                ForYouLayout(strings("order"), strings("hidden").toSet())
            } catch (_: JSONException) {
                ForYouLayout()
            }
        }
    }
}

/**
 * These settings with the For You sections the listener arranged: [shown] in order, then
 * [hidden]. Library shelves take their order and visibility into [AppSettings.homeShelves];
 * sections absent from the page just now (a YouTube Music shelf not offered today) keep
 * their saved place after the ones listed.
 */
fun AppSettings.withForYouSections(shown: List<String>, hidden: List<String>): AppSettings {
    val listed = shown + hidden
    val old = ForYouLayout.decode(forYouSections)
    val layout = ForYouLayout(
        order = listed + old.order.filter { it !in listed },
        hidden = old.hidden.filter { it !in listed }.toSet() +
            hidden.filter { ForYouLayout.homeShelfOf(it) == null },
    )
    val shelves = homeLayout
    val rank = listed.mapNotNull(ForYouLayout::libraryShelf)
    val recent = shelves.indexOfFirst { it.shelf == HomeShelf.RECENT }
    val ordered = shelves.filter { it.shelf != HomeShelf.RECENT }
        .sortedBy { config -> rank.indexOf(config.shelf).takeIf { it >= 0 } ?: Int.MAX_VALUE }
        .toMutableList()
    if (recent >= 0) ordered.add(recent.coerceAtMost(ordered.size), shelves[recent])
    val updated = ordered.map { config ->
        val key = if (config.shelf == HomeShelf.RECENT) ForYouLayout.RECENT else ForYouLayout.libraryKey(config.shelf)
        if (key in listed) config.copy(visible = key in shown) else config
    }
    return copy(forYouSections = layout.encode(), homeShelves = HomeLayout.encode(updated))
}

/** Default For You sections; library shelves get their default place and visibility, keeping their layout. */
fun AppSettings.withForYouSectionsReset(): AppSettings {
    val current = homeLayout
    val shelves = HomeLayout.DEFAULT.map { default ->
        current.firstOrNull { it.shelf == default.shelf }?.copy(visible = default.visible) ?: default
    }
    return copy(forYouSections = "", homeShelves = HomeLayout.encode(shelves))
}
