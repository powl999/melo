/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.lockscreen

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.pow

/** Keeps the lock screen's words readable over any cover. */
internal object LockInk {
    /** The brightest grey, 0 to 1, that white small text still reads on (4.5:1), with a little to spare. */
    private const val READABLE_GREY = 0.45f

    /** A picture that moves or is not known yet is taken for a white one. */
    const val UNKNOWN = 1f

    /** How much black goes over a picture as bright as [luminance] so that white text reads on it. */
    fun scrimOver(luminance: Float): Float {
        val grey = luminance.coerceIn(0f, 1f).toDouble().let { if (it <= 0.0031308) it * 12.92 else 1.055 * it.pow(1 / 2.4) - 0.055 }
        return if (grey <= READABLE_GREY) 0f else (1 - READABLE_GREY / grey).toFloat()
    }

    /** [accent] lifted towards white until it reads as a big clock on the darkest and the brightest dimmed cover. */
    fun songClock(accent: Color?): Color {
        var shade = accent ?: return Color.White
        var steps = 0
        while (shade.luminance() < CLOCK_LUMINANCE && steps++ < 40) shade = lerp(shade, Color.White, 0.08f)
        return shade
    }

    private const val CLOCK_LUMINANCE = 0.68f

    /** How bright the bright parts of the top of [cover] are: a white corner counts, one white pixel does not. */
    fun topBrightness(cover: Bitmap): Float {
        val rows = (cover.height * TOP_SHARE).toInt().coerceAtLeast(1)
        val pixels = IntArray(cover.width * rows)
        cover.getPixels(pixels, 0, cover.width, 0, 0, cover.width, rows)
        val levels = FloatArray(pixels.size) { Color(pixels[it]).luminance() }.apply { sort() }
        return levels[((levels.size - 1) * 0.92f).toInt()]
    }

    private const val TOP_SHARE = 0.45f
}

/** How bright the top of the cover at [url] is, where the clock stands. */
@Composable
internal fun rememberTopBrightness(url: String?): Float {
    val context = LocalContext.current
    var brightness by remember(url) { mutableFloatStateOf(LockInk.UNKNOWN) }
    LaunchedEffect(url) {
        if (url.isNullOrBlank()) return@LaunchedEffect
        val image = context.imageLoader.execute(ImageRequest.Builder(context).data(url).size(64).allowHardware(false).build())
        val cover = (image as? SuccessResult)?.drawable ?: return@LaunchedEffect
        brightness = withContext(Dispatchers.Default) { LockInk.topBrightness(cover.toBitmap(config = Bitmap.Config.ARGB_8888)) }
    }
    return brightness
}
