/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import `in`.melo.ui.theme.generateColorSchemeFromSeed
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The role pairs the Google player, mini player and cover-coloured pages write on, over covers of every kind. */
class GoogleSchemeContrastTest {
    private val seeds = listOf(
        0xFFE8733A, 0xFF1D4F8B, 0xFF00B4CC, 0xFFFFE600, 0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFF00FF,
        0xFFF7F3E9, 0xFF101010, 0xFF808080, 0xFF6B4E2E, 0xFFFFB0C8, 0xFF2B0A3D, 0xFFFFFFFF, 0xFF000000,
    ).map { Color(it) }

    private fun contrast(a: Color, b: Color): Float {
        val high = maxOf(a.luminance(), b.luminance())
        val low = minOf(a.luminance(), b.luminance())
        return (high + 0.05f) / (low + 0.05f)
    }

    @Test
    fun wordsReadOnTheirContainersForEverySeed() {
        val short = mutableListOf<String>()
        for (seed in seeds) {
            val pair = generateColorSchemeFromSeed(seed)
            for ((name, s) in listOf("light" to pair.light, "dark" to pair.dark)) {
                fun check(what: String, ink: Color, ground: Color, least: Float) {
                    val got = contrast(ink, ground)
                    if (got < least) short += "$what on ${Integer.toHexString(seed.toArgb())} $name: $got of $least"
                }
                check("player words", s.onPrimaryContainer, s.primaryContainer, 4.5f)
                check("unplayed progress", s.onPrimaryContainer.copy(alpha = GoogleTokens.UnplayedAlpha).compositeOver(s.primaryContainer), s.primaryContainer, 3f)
                check("play button", s.onPrimary, s.primary, 4.5f)
                check("page words", s.onSurface, s.surface, 4.5f)
                check("row words", s.onSurface, s.surfaceContainer, 4.5f)
                check("second lines", s.onSurfaceVariant, s.surfaceContainer, 4.5f)
                check("playing row", s.onSecondaryContainer, s.secondaryContainer, 4.5f)
                check("tertiary card", s.onTertiaryContainer, s.tertiaryContainer, 4.5f)
                check("artist name", s.primary, s.surface, 4.5f)
            }
        }
        assertTrue(short.joinToString("\n"), short.isEmpty())
    }

    @Test
    fun aSchemeComesFromItsSeed() {
        val red = generateColorSchemeFromSeed(Color(0xFFFF0000)).dark
        val blue = generateColorSchemeFromSeed(Color(0xFF0000FF)).dark
        assertNotEquals(red.primaryContainer, blue.primaryContainer)
    }
}
