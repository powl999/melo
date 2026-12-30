/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.preferences

/** A list Melo can open from the top of a car's screen. */
enum class CarTab(val key: String) {
    Home("home"),
    Liked("liked"),
    Playlists("playlists"),
    Library("library"),
    Queue("queue"),
    Recent("recent"),
    Podcasts("podcasts"),
    Audiobooks("audiobooks"),
    Downloads("downloads"),
    Albums("albums"),
    Artists("artists");

    companion object {
        /** Android Auto draws four tabs at most and drops the rest. */
        const val MOST = 4
        val DEFAULT = listOf(Home, Liked, Playlists, Library).joinToString(",") { it.key }
    }
}

/** A button Melo can put beside the playback controls in a car. */
enum class CarButton(val key: String) {
    Like("like"),
    Shuffle("shuffle"),
    Repeat("repeat"),
    Radio("radio"),
    SkipBack("back"),
    SkipAhead("ahead"),
    Lyrics("lyrics");

    companion object {
        val DEFAULT = listOf(Like, Shuffle, Repeat, Radio).joinToString(",") { it.key }
    }
}

/** Whether there is anything behind [tab]: podcasts and audiobooks can be switched off in Melo. */
fun AppSettings.carTabAvailable(tab: CarTab): Boolean = when (tab) {
    CarTab.Podcasts -> podcastsEnabled
    CarTab.Audiobooks -> audiobooksEnabled
    else -> true
}

/** The tabs along the top of the car's screen, in order; never none, and never more than a car shows. */
fun AppSettings.carTabList(): List<CarTab> =
    carTabs.chosen(CarTab.entries, CarTab::key).filter(::carTabAvailable).take(CarTab.MOST)
        .ifEmpty { CarTab.DEFAULT.chosen(CarTab.entries, CarTab::key) }

/** What the car's Library lists: everything that has no tab of its own, so nothing is out of reach. */
fun AppSettings.carLibraryList(): List<CarTab> {
    val tabs = carTabList()
    return CarTab.entries.filter { it != CarTab.Library && it !in tabs && carTabAvailable(it) }
}

/** [tab] put last on the car's screen, or taken off it. A full screen takes no more, and the last tab stays. */
fun AppSettings.withCarTab(tab: CarTab, on: Boolean): AppSettings {
    val tabs = carTabList()
    val next = if (on) (if (tab in tabs || tabs.size >= CarTab.MOST) tabs else tabs + tab) else tabs - tab
    return if (next.isEmpty()) this else copy(carTabs = next.joinToString(",") { it.key })
}

/** [tab] moved one place towards the start ([by] -1) or the end ([by] 1). */
fun AppSettings.withCarTabMoved(tab: CarTab, by: Int): AppSettings =
    copy(carTabs = carTabList().moved(tab, by).joinToString(",") { it.key })

/** The buttons beside the playback controls, in order. All of them can be off. */
fun AppSettings.carButtonList(): List<CarButton> = carButtons.chosen(CarButton.entries, CarButton::key)

fun AppSettings.withCarButton(button: CarButton, on: Boolean): AppSettings {
    val buttons = carButtonList()
    val next = if (on) (buttons + button).distinct() else buttons - button
    return copy(carButtons = next.joinToString(",") { it.key })
}

fun AppSettings.withCarButtonMoved(button: CarButton, by: Int): AppSettings =
    copy(carButtons = carButtonList().moved(button, by).joinToString(",") { it.key })

/** [name] marked, or no longer marked, as a car the screen stays on in. */
fun AppSettings.withScreenOnCar(name: String, on: Boolean): AppSettings =
    copy(screenOnCars = if (on) (screenOnCars + name).distinct() else screenOnCars - name)

private fun <T> String.chosen(all: List<T>, key: (T) -> String): List<T> =
    split(',').map(String::trim).mapNotNull { name -> all.firstOrNull { key(it) == name } }.distinct()

private fun <T> List<T>.moved(item: T, by: Int): List<T> {
    val from = indexOf(item)
    val to = from + by
    if (from < 0 || to !in indices) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}
