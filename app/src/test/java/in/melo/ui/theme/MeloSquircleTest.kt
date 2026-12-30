/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.ui.theme

import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape

/**
 * [meloSquircle], the shared stand-in for the smooth-corner shape: Melo, Apple and Material You
 * keep the smooth squircle exactly as before, Neo-Brutalism gets plain corners on its own steps,
 * and switching back restores the squircle.
 */
class MeloSquircleTest {
    @After fun backToMelo() {
        MeloDesign.active = MeloDesign.MELO
    }

    @Test fun theOtherDesignsKeepTheSmoothShape() {
        for (design in listOf(MeloDesign.MELO, MeloDesign.MATERIAL)) {
            MeloDesign.active = design
            assertTrue("$design", meloSquircle(cornerRadius = 24.dp) is AbsoluteSmoothCornerShape)
            assertTrue(
                "$design",
                meloSquircle(cornerRadiusTL = 26.dp, smoothnessAsPercentTL = 60, cornerRadiusTR = 26.dp,
                    smoothnessAsPercentTR = 60) is AbsoluteSmoothCornerShape,
            )
        }
    }

    @Test fun brutalSquaresEveryCorner() {
        MeloDesign.active = MeloDesign.BRUTAL
        val shape = meloSquircle(
            cornerRadiusTL = 26.dp, smoothnessAsPercentTL = 60,
            cornerRadiusTR = 12.dp, smoothnessAsPercentTR = 60,
            cornerRadiusBR = 4.dp, smoothnessAsPercentBR = 60,
            cornerRadiusBL = 60.dp, smoothnessAsPercentBL = 60,
        )
        assertEquals(AbsoluteRoundedCornerShape(CornerSize(0.dp)), shape)
        assertEquals(CornerSize(0.dp), brutalCornerSize(100.dp))
    }

    @Test fun switchingBackRestoresTheSquircle() {
        MeloDesign.active = MeloDesign.BRUTAL
        assertTrue(meloSquircle(cornerRadius = 24.dp) is AbsoluteRoundedCornerShape)
        MeloDesign.active = MeloDesign.MELO
        assertTrue(meloSquircle(cornerRadius = 24.dp) is AbsoluteSmoothCornerShape)
    }
}
