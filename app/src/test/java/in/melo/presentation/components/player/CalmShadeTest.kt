/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Apple look's one shade of the cover, for every kind of cover. */
class CalmShadeTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    /** Every hue at several strengths and lightnesses, each alone and with a white or black border. */
    private val covers = (0 until 360 step 15).flatMap { hue ->
        listOf(0.1f, 0.5f, 1f).flatMap { s ->
            listOf(0.05f, 0.3f, 0.5f, 0.7f, 0.95f).flatMap { l ->
                val color = Color.hsl(hue.toFloat(), s, l)
                listOf(listOf(color to 100), listOf(color to 40, Color.White to 60), listOf(color to 40, Color.Black to 60))
            }
        }
    }

    @Test fun whiteTextReadsOnEveryCover() {
        for (cover in covers) {
            val shade = calmShadeOf(cover)
            assertTrue("$cover", contrast(Color.White, shade) >= 7f)
            // The lighter side of the backdrop too, and the quieter lines, which are drawn see-through.
            val light = calmLight(shade)
            assertTrue("$cover", contrast(Color.White, light) >= 5.5f)
            assertTrue("$cover", contrast(Color.White.copy(alpha = 0.6f).compositeOver(light), light) >= 3f)
        }
    }

    @Test fun everyShadeIsMuted() {
        for (cover in covers) {
            val (_, saturation, lightness) = calmShadeOf(cover).toHsl()
            assertTrue("$cover", saturation <= CalmMaxSaturation + 0.02f)
            assertTrue("$cover", lightness in 0.15f..CalmMaxLightness + 0.01f)
        }
    }

    @Test fun aGreyCoverStaysGrey() {
        for (grey in listOf(Color.Black, Color.Gray, Color.White)) {
            assertEquals(0f, calmShadeOf(listOf(grey to 100)).toHsl().second, 0.02f)
        }
    }

    @Test fun aWhiteBorderDoesNotHideTheCoversColour() {
        val (hue, saturation, _) = calmShadeOf(listOf(Color.White to 60, Color(0xFF1E5FBF) to 40)).toHsl()
        assertEquals(216f, hue, 12f)
        assertTrue(saturation >= 0.12f)
    }

    @Test fun noCoverGivesThePlainShade() = assertEquals(CalmFallback, calmShadeOf(emptyList()))
}
