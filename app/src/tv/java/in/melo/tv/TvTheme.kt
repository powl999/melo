package `in`.melo.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.melo.ui.theme.MeloSans

/** Ten-foot layout: the overscan-safe margins and the spacing every TV screen shares. */
object TvDimensions {
    val SafeMarginHorizontal = 38.dp
    val SafeMarginVertical = 22.dp
    val CardSpacing = 16.dp
    val ShelfSpacing = 24.dp
    val TopNavBarHeight = 51.dp
    /** Where a page's content starts, below the floating tab bar. */
    val ContentTop = 69.dp
}

/** Melo's accent on TV: the playing song's colour, or the app icon's while nothing plays. */
val LocalTvAccent = compositionLocalOf { `in`.melo.data.AppIcon.Default.markDark.second }

/** The TV palette: translucent white over Melo's colour background, and a white platter under focus. */
object TvGlass {
    val Fill = Color.White.copy(alpha = 0.10f)
    val FillStrong = Color.White.copy(alpha = 0.18f)
    val FillSelected = Color.White.copy(alpha = 0.28f)
    val Bar = Color.White.copy(alpha = 0.08f)
    val Placeholder = Color(0xFF2E2F33)
    val Platter = Color.White
    val OnPlatter = Color(0xFF0C0C0E)
    val OnPlatterSecondary = Color(0xFF0C0C0E).copy(alpha = 0.60f)
    val TextPrimary = Color.White
    val TextSecondary = Color.White.copy(alpha = 0.60f)
    val TextTertiary = Color.White.copy(alpha = 0.38f)
    val Accent: Color
        @Composable @ReadOnlyComposable get() = LocalTvAccent.current
    val Destructive = Color(0xFFFF453A)
    /** The base under the colour blobs, as dark as the phone's dark theme. */
    val Canvas = Color(0xFF0B0B0D)
}

object TvType {
    private fun style(size: TextUnit, weight: FontWeight) = TextStyle(
        fontFamily = MeloSans, fontSize = size, fontWeight = weight, color = TvGlass.TextPrimary,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val LargeTitle = style(29.sp, FontWeight.Bold)
    val Title = style(22.sp, FontWeight.Bold)
    val Headline = style(16.sp, FontWeight.SemiBold)
    val Body = style(14.sp, FontWeight.Medium)
    val Callout = style(13.sp, FontWeight.Normal)
    val CardTitle = style(12.sp, FontWeight.Medium)
    val Caption = style(11.sp, FontWeight.Normal)
    val Tab = style(13.sp, FontWeight.SemiBold)
}
