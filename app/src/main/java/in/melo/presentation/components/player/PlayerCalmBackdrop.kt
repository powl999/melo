/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import `in`.melo.data.preferences.PlayerBackdrop
import `in`.melo.presentation.utils.LocalReducedMotion
import kotlin.math.cos
import kotlin.math.sin

/** The backdrop [kind] asks for, behind the player, its lyrics, its queue and the Settings preview alike. */
@Composable
internal fun PlayerBackdropLayer(kind: PlayerBackdrop, artworkUrl: String?, modifier: Modifier = Modifier) {
    when (kind) {
        PlayerBackdrop.NONE -> Unit
        PlayerBackdrop.BLEND -> PlayerArtworkBackdrop(artworkUrl, modifier)
        PlayerBackdrop.MESH -> PlayerMeshBackdrop(artworkUrl, modifier)
        PlayerBackdrop.CALM -> PlayerCalmBackdrop(artworkUrl, modifier)
    }
}

/** The shade with no cover to read. */
internal val CalmFallback = Color(0xFF2C2C2E)

/** Under this saturation the cover is a grey one, and its shade stays that grey. */
private const val CalmGreySaturation = 0.06f
private const val CalmMinSaturation = 0.12f
internal const val CalmMaxSaturation = 0.30f
private const val CalmMinLightness = 0.17f
internal const val CalmMaxLightness = 0.30f

/** How bright the shade may look to the eye, whatever its hue. */
private const val CalmMaxLuminance = 0.08f

/**
 * One quiet, dark shade for a whole cover, from its swatches with how much of the cover each takes
 * up: their mean, leaning towards the colourful ones so a white border does not wash it out, then
 * held muted and dark enough that white text reads on it whatever the cover.
 */
internal fun calmShadeOf(swatches: List<Pair<Color, Int>>): Color {
    var red = 0f
    var green = 0f
    var blue = 0f
    var total = 0f
    for ((color, population) in swatches) {
        val chroma = maxOf(color.red, color.green, color.blue) - minOf(color.red, color.green, color.blue)
        val weight = population * (0.25f + chroma)
        red += color.red * weight
        green += color.green * weight
        blue += color.blue * weight
        total += weight
    }
    if (total <= 0f) return CalmFallback
    val (hue, saturation, lightness) = Color(red / total, green / total, blue / total).toHsl()
    val muted = if (saturation < CalmGreySaturation) saturation else (saturation * 0.75f).coerceIn(CalmMinSaturation, CalmMaxSaturation)
    var level = (lightness * 0.6f).coerceIn(CalmMinLightness, CalmMaxLightness)
    // Yellows and greens look brighter than a blue of the same lightness, so they go darker.
    while (level > CalmMinLightness && Color.hsl(hue, muted, level).luminance() > CalmMaxLuminance) level -= 0.005f
    return Color.hsl(hue, muted, level)
}

/** The lighter side of the backdrop drawn from [shade], and its darker side. */
internal fun calmLight(shade: Color): Color = shade.nudged(hueBy = 10f, lightnessBy = 0.045f)
private fun calmDeep(shade: Color): Color = shade.nudged(hueBy = -10f, lightnessBy = -0.035f)

/** [this] a touch lighter or darker and a few degrees along the wheel: still the same shade to the eye. */
private fun Color.nudged(hueBy: Float, lightnessBy: Float): Color {
    val (hue, saturation, lightness) = toHsl()
    return Color.hsl((hue + hueBy).mod(360f), saturation, (lightness + lightnessBy).coerceIn(0f, 1f))
}

/**
 * Where the drift stands, shared by every place the backdrop is drawn: the queue lies over the
 * player and ends at the scrubber, so the two have to show the same picture.
 */
private object CalmDrift {
    val phase = Animatable(0f)
    var artwork: String? = null
}

/**
 * One muted shade of the cover, barely lighter towards one side and darker towards the other. The
 * two soft lights ease to a new place when the song changes and then rest, so a player left open
 * redraws nothing. No blur is involved: the lights are plain radial falloffs.
 */
@Composable
internal fun PlayerCalmBackdrop(artworkUrl: String?, modifier: Modifier = Modifier) {
    val reducedMotion = LocalReducedMotion.current
    // With no cover there is nothing to read, and the last song's shade must not stay behind.
    val shade = if (artworkUrl.isNullOrBlank()) CalmFallback else rememberMeshPalette(artworkUrl).calm
    val fade: AnimationSpec<Color> = if (reducedMotion) snap() else tween(CalmFadeMillis)
    val base by animateColorAsState(shade, fade, label = "calmShade")
    LaunchedEffect(artworkUrl, reducedMotion) {
        if (CalmDrift.artwork == artworkUrl) return@LaunchedEffect
        CalmDrift.artwork = artworkUrl
        if (!reducedMotion) {
            CalmDrift.phase.animateTo(CalmDrift.phase.value + CalmDriftRadians, tween(CalmDriftMillis, easing = FastOutSlowInEasing))
        }
    }
    Canvas(modifier) {
        val light = calmLight(base)
        val deep = calmDeep(base)
        // Read while drawing only, so the drift redraws the canvas without recomposing.
        val phase = CalmDrift.phase.value
        val radius = size.maxDimension * 0.75f
        fun glow(color: Color, x: Float, y: Float) {
            val center = Offset(x * size.width, y * size.height)
            drawRect(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center, radius))
        }
        drawRect(base)
        glow(light, 0.85f + 0.15f * cos(phase), 0.20f + 0.12f * sin(phase))
        glow(deep, 0.12f + 0.15f * sin(phase), 0.85f + 0.10f * cos(phase))
        drawRect(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.18f)))
    }
}

private const val CalmFadeMillis = 1_200
private const val CalmDriftMillis = 14_000
private const val CalmDriftRadians = 1.6f
