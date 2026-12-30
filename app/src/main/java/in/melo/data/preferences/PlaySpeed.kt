/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.preferences

import `in`.melo.data.Music
import `in`.melo.data.librivox.LibriVox
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

/** Speeds are kept in hundredths, so that 1.25 is 125 and none is ever nearly 1. */
const val SPEED_NORMAL = 100
const val SPEED_MIN = 50
const val SPEED_MAX_MUSIC = 200
const val SPEED_MAX_SHOW = 300
const val SPEED_STEP = 5

/** How many shows keep a speed of their own; the ones changed longest ago are let go of. */
internal const val SHOW_SPEEDS_KEPT = 300

/** The speeds offered as buttons and as defaults: a show has two more than music. */
fun speedPresets(show: Boolean): List<Int> = listOf(75, 100, 125, 150, 175, 200) + if (show) listOf(250, 300) else emptyList()

fun maxSpeed(show: Boolean): Int = if (show) SPEED_MAX_SHOW else SPEED_MAX_MUSIC

/** [value] at the nearest speed there is. */
fun speedStep(value: Float, show: Boolean): Int =
    if (value.isNaN()) SPEED_NORMAL
    else (value.coerceIn(SPEED_MIN.toFloat(), maxSpeed(show).toFloat()) / SPEED_STEP).roundToInt() * SPEED_STEP

/** Why everything plays at 1x and whole, whatever was chosen. What was chosen is kept for afterwards. */
enum class SpeedHold { CASTING, ROOM, BIT_PERFECT }

/** The show [id] belongs to: the podcast it was opened from, or its audiobook. Null for music. */
fun showIdOf(id: String, showId: String?): String? =
    showId?.takeIf(String::isNotBlank) ?: LibriVox.chapterOf(id)?.let { (book, _) -> LibriVox.ID + ":" + book }

val Music.show: String? get() = showIdOf(id, showId)

/** The speed chosen for [show], or for music when there is none. */
fun AppSettings.speedOf(show: String?): Int = if (show == null) musicSpeed else showSpeeds[show] ?: podcastSpeed

/** Sets the speed of all music, or of one [show]. */
fun AppSettings.withSpeed(show: String?, value: Int): AppSettings {
    val speed = speedStep(value.toFloat(), show != null)
    if (show == null) return copy(musicSpeed = speed)
    val others = showSpeeds.filterKeys { it != show }.entries.toList().takeLast(SHOW_SPEEDS_KEPT - 1)
    return copy(showSpeeds = others.associate { it.toPair() } + (show to speed))
}

/** Sets the speed of every podcast and book but those with their own; [show] goes along with the rest. */
fun AppSettings.withPodcastSpeed(show: String?, value: Int): AppSettings =
    copy(podcastSpeed = speedStep(value.toFloat(), true), showSpeeds = if (show == null) showSpeeds else showSpeeds - show)

/** The speed [show] plays at now, as the player takes it. */
fun speedFor(show: String?, settings: AppSettings, hold: SpeedHold?): Float =
    if (hold != null) 1f else settings.speedOf(show) / 100f

fun holdOf(casting: Boolean, room: Boolean, bitPerfect: Boolean): SpeedHold? = when {
    casting -> SpeedHold.CASTING
    room -> SpeedHold.ROOM
    bitPerfect -> SpeedHold.BIT_PERFECT
    else -> null
}

/** 125 as "1.25", or "1,25" where [locale] writes a comma. */
fun speedNumber(value: Int, locale: Locale): String =
    NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 2 }.format(value / 100.0)
