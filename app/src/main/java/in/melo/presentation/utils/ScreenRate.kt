/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.utils

import android.os.Build
import `in`.melo.data.preferences.AppSettings
import kotlin.math.abs
import kotlin.math.roundToInt

/** One way a screen can run: its size and how often it redraws in a second. */
data class ScreenMode(val width: Int, val height: Int, val rate: Float)

/** What a phone's screen can do. [adaptive] ones already speed up for a touch and slow down after it. */
data class ScreenAbility(
    val modes: List<ScreenMode>,
    val current: ScreenMode,
    val adaptive: Boolean = false,
    val sdk: Int = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
) {
    /** The rates to choose from without changing the resolution, slowest first. */
    val rates: List<Float> = (modes + current)
        .filter { it.width == current.width && it.height == current.height }
        .map { it.rate }.distinct().sorted()

    /**
     * Before Android 14 the system looks a request up among the modes of the screen's default
     * resolution, and does not say which that is. With several to choose from nothing is asked.
     */
    val canAsk: Boolean = sdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
        modes.all { it.width == current.width && it.height == current.height }

    val fastest: Float get() = rates.last()
    val isFast: Boolean get() = fastest >= FAST_RATE
    val isCalmOnly: Boolean get() = fastest < CALM_RATE + RATE_SLACK

    fun near(rate: Float): Float? = rates.minByOrNull { abs(it - rate) }?.takeIf { abs(it - rate) <= RATE_SLACK }

    /** The [AppSettings.screenSpeed] choices this screen has, Automatic always among them. */
    fun choices(): List<String> = buildList {
        add(AppSettings.SCREEN_SPEED_AUTO)
        if (isFast) add(AppSettings.SCREEN_SPEED_HIGHEST)
        if (near(FAST_RATE) != null && fastest > FAST_RATE + RATE_SLACK) add(AppSettings.SCREEN_SPEED_90)
        if (near(CALM_RATE) != null && !isCalmOnly) add(AppSettings.SCREEN_SPEED_60)
    }

    /** [speed] as this screen can have it: a choice brought from another phone may not exist here. */
    fun chosen(speed: String): String = speed.takeIf { it in choices() } ?: AppSettings.SCREEN_SPEED_AUTO
}

/** What stands in the way of a fast screen right now. */
data class ScreenLimits(
    val batterySaver: Boolean = false,
    val warm: Boolean = false,
    /** The phone went on at its own speed through several scrolls; see [RateRefusal]. */
    val refused: Boolean = false,
    /** Performance mode rests the fast screen. */
    val performance: Boolean = false,
    /** The phone runs faster than the calm speed asked for; see [RateOverrun]. */
    val faster: Boolean = false,
)

/** No rate is asked for: the phone decides. */
const val NO_RATE = 0f

/**
 * Whether Automatic asks for the fastest rate while Melo is in use. Off until a phone trial shows
 * that asking changes anything: Automatic then leaves the speed to the phone, and only a choice made
 * by hand asks. Switching it on also needs the line under Automatic (settings_screen_speed_auto_detail)
 * to say so.
 */
const val AUTOMATIC_ASKS_FOR_FAST_SCREEN = false

/** The rate [speed] stands for on this screen, before anything stands in its way; [NO_RATE] for none. */
fun wantedRate(screen: ScreenAbility, speed: String, automaticAsks: Boolean = AUTOMATIC_ASKS_FOR_FAST_SCREEN): Float {
    if (!screen.canAsk || screen.isCalmOnly) return NO_RATE
    return when (screen.chosen(speed)) {
        AppSettings.SCREEN_SPEED_HIGHEST -> screen.fastest
        AppSettings.SCREEN_SPEED_90 -> screen.near(FAST_RATE) ?: NO_RATE
        AppSettings.SCREEN_SPEED_60 -> screen.near(CALM_RATE) ?: NO_RATE
        else -> if (automaticAsks && screen.isFast && !screen.adaptive) screen.fastest else NO_RATE
    }
}

/**
 * The rate to ask the screen for. [inUse] is whether the app was touched or moved in the last while:
 * Automatic lets go of a page nobody is using, and a choice made by hand holds.
 */
fun askedRate(
    screen: ScreenAbility, speed: String, limits: ScreenLimits, inUse: Boolean,
    automaticAsks: Boolean = AUTOMATIC_ASKS_FOR_FAST_SCREEN,
): Float {
    val wanted = wantedRate(screen, speed, automaticAsks)
    if (wanted == NO_RATE || limits.refused) return NO_RATE
    // Sixty is the calm choice: it helps a low battery or a warm phone.
    if (wanted > CALM_RATE + RATE_SLACK && (limits.batterySaver || limits.warm || limits.performance)) return NO_RATE
    if (!inUse && screen.chosen(speed) == AppSettings.SCREEN_SPEED_AUTO) return NO_RATE
    return wanted
}

/**
 * Whether the phone may speed the screen up while it is touched. That lift outweighs the rate a window
 * asks for, so it is off while Melo asks for less than the screen's fastest, and on otherwise.
 */
fun touchMaySpeedUp(screen: ScreenAbility, asked: Float): Boolean =
    asked == NO_RATE || asked > screen.fastest - RATE_SLACK

/** What the line under the setting says. [rate] is what it speaks of, 0 where it names none. */
data class ScreenSpeedStatus(val kind: Kind, val rate: Int = 0) {
    enum class Kind { CALM_ONLY, PERFORMANCE, BATTERY_SAVER, WARM, REFUSED, MEASURED, NOT_MEASURED }
}

fun screenSpeedStatus(
    screen: ScreenAbility, speed: String, limits: ScreenLimits, measured: Float?,
    automaticAsks: Boolean = AUTOMATIC_ASKS_FOR_FAST_SCREEN,
): ScreenSpeedStatus {
    val fast = wantedRate(screen, speed, automaticAsks) > CALM_RATE + RATE_SLACK
    return when {
        screen.isCalmOnly -> ScreenSpeedStatus(ScreenSpeedStatus.Kind.CALM_ONLY, screen.fastest.roundToInt())
        fast && limits.batterySaver -> ScreenSpeedStatus(ScreenSpeedStatus.Kind.BATTERY_SAVER)
        fast && limits.warm -> ScreenSpeedStatus(ScreenSpeedStatus.Kind.WARM)
        fast && limits.performance -> ScreenSpeedStatus(ScreenSpeedStatus.Kind.PERFORMANCE)
        measured == null -> ScreenSpeedStatus(ScreenSpeedStatus.Kind.NOT_MEASURED)
        limits.refused || limits.faster -> ScreenSpeedStatus(ScreenSpeedStatus.Kind.REFUSED, screen.named(measured))
        else -> ScreenSpeedStatus(ScreenSpeedStatus.Kind.MEASURED, screen.named(measured))
    }
}

/** A measured rate by the name of the screen's own rate it is nearest to, or rounded where none is near. */
private fun ScreenAbility.named(measured: Float): Int =
    (rates.minByOrNull { abs(it - measured) }?.takeIf { abs(it - measured) <= it * 0.06f } ?: measured).roundToInt()

/**
 * The rate of one scroll, from the times of its frames: its shortest gap that came up again and
 * again, not the average, so frames that were late do not pass for a slower screen. A scroll of
 * fewer than [ENOUGH] gaps has no rate.
 */
class ScrollRateMeter {
    private var gaps = LongArray(KEPT)
    private var count = 0
    private var last = 0L

    fun begin() {
        count = 0
        last = 0L
    }

    fun frame(nanos: Long) {
        if (last != 0L && nanos > last) {
            gaps[count % KEPT] = nanos - last
            count++
        }
        last = nanos
    }

    fun rate(): Float? {
        if (count < ENOUGH) return null
        val sorted = gaps.copyOf(minOf(count, KEPT)).apply { sort() }
        for (i in 0..sorted.size - REPEATS) {
            val run = sorted[i + REPEATS - 1]
            if (run - sorted[i] <= sorted[i] / 12) return 1_000_000_000f / sorted[i + REPEATS / 2]
        }
        return null
    }

    companion object {
        const val ENOUGH = 30
        private const val KEPT = 240
        private const val REPEATS = 4
    }
}

/** Notices a phone that keeps its own speed: [SCROLLS] scrolls in a row well under what was asked for. */
class RateRefusal {
    private var slow = 0

    /** One more scroll, at [measured]. [screenRate] is what the screen itself reports; at the asked rate it did not refuse. */
    fun scrolled(asked: Float, measured: Float, screenRate: Float): Boolean {
        slow = if (asked != NO_RATE && measured < asked * WELL_UNDER && screenRate < asked * WELL_UNDER) slow + 1 else 0
        return slow >= SCROLLS
    }

    fun reset() { slow = 0 }

    private companion object {
        const val SCROLLS = 3
        const val WELL_UNDER = 0.85f
    }
}

/**
 * Notices a phone that runs well above what was asked for, [SCROLLS] scrolls in a row. Melo goes on
 * asking, since letting go would not slow it down, so one scroll at the asked rate ends it.
 */
class RateOverrun {
    private var fast = 0

    fun scrolled(asked: Float, measured: Float): Boolean {
        fast = if (asked != NO_RATE && measured > asked * WELL_OVER) fast + 1 else 0
        return fast >= SCROLLS
    }

    fun reset() { fast = 0 }

    private companion object {
        const val SCROLLS = 3
        const val WELL_OVER = 1.15f
    }
}

private const val FAST_RATE = 90f
private const val CALM_RATE = 60f
private const val RATE_SLACK = 1.5f
