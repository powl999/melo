/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.material

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import `in`.melo.presentation.utils.LocalReducedMotion

/**
 * The Google theme's own measurements, on Material's shape scale and 4dp grid. Its layouts read
 * these and the colour roles only; none of melo's glass, blur or ambient helpers are used here.
 */
object GoogleTokens {
    val Edge = 16.dp
    val Gap = 8.dp
    val SectionTop = 24.dp

    val GroupCorner = 20.dp
    val TileCorner = 16.dp
    val LargeCorner = 28.dp
    val CoverCorner = 12.dp
    val PlayerCoverCorner = 32.dp

    val Tile = RoundedCornerShape(TileCorner)
    val Large = RoundedCornerShape(LargeCorner)
    val Cover = RoundedCornerShape(CoverCorner)
    val PlayerCover = RoundedCornerShape(PlayerCoverCorner)
    val Group = RoundedCornerShape(GroupCorner)
    val Round = CircleShape

    val RowMinHeight = 64.dp
    val RowCompactHeight = 52.dp
    val RowCover = 48.dp
    val RowCoverCompact = 36.dp
    val PillHeight = 56.dp
    val Target = 48.dp
    val BarButton = 40.dp
    val Icon = 24.dp
    val IconSmall = 20.dp

    /** The part of the player's progress not played yet: on the page's own container, still 3:1. */
    const val UnplayedAlpha = 0.65f
}

/** The theme's spring for things that move or change shape; none with animations turned off. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> googleSpatialSpec(): FiniteAnimationSpec<T> =
    if (LocalReducedMotion.current) snap() else MaterialTheme.motionScheme.fastSpatialSpec()

/** The theme's spring for colour and opacity. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> googleEffectsSpec(): FiniteAnimationSpec<T> =
    if (LocalReducedMotion.current) snap() else MaterialTheme.motionScheme.fastEffectsSpec()
