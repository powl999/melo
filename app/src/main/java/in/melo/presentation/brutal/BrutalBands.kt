/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.brutal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import `in`.melo.presentation.navigation.Screen
import `in`.melo.ui.theme.BrutalNames
import `in`.melo.ui.theme.BrutalPalette
import `in`.melo.ui.theme.BrutalTokens
import `in`.melo.ui.theme.brutalReadablePage

/** The colour a tab owns, wherever it stands in the bar; null for a page that is not a tab. */
fun brutalTabColor(route: String?): Color? = when (route) {
    Screen.Home.route -> BrutalPalette.Coral
    Screen.Search.route -> BrutalPalette.Sky
    Screen.Library.route -> BrutalPalette.Lime
    Screen.Podcasts.route -> BrutalPalette.Lilac
    else -> null
}

/**
 * A title band's ground and what stands on it. By day a tab's band is filled with its colour; at
 * night the band is the page and the words take the colour. With no [accent] the band is plain.
 */
@Composable
@ReadOnlyComposable
fun brutalBand(accent: Color?): BrutalPair = when {
    Brutal.night -> BrutalPair(Brutal.page, accent ?: Brutal.ink)
    else -> BrutalPair(accent ?: Brutal.sunk, Brutal.ink)
}

/** The band of a page about something with a cover: the [cover]'s colour, softened or deepened until ink reads on it. */
@Composable
@ReadOnlyComposable
fun brutalCoverBand(cover: Color?): BrutalPair {
    if (cover == null || isGreyCover(cover)) return brutalBand(null)
    return BrutalPair(brutalReadablePage(cover, Brutal.night), Brutal.ink)
}

/** A colour too grey to paint a page with. */
fun isGreyCover(color: Color): Boolean {
    val high = maxOf(color.red, color.green, color.blue)
    val low = minOf(color.red, color.green, color.blue)
    return high - low < 0.09f
}

/** True inside a band, whose icon buttons are keys of one joined row. */
val LocalInBrutalKeys = staticCompositionLocalOf { false }

/** The room a band leaves at its top and sides, so its colour runs under the status bar and a cutout. */
@Composable
fun Modifier.bandInsets(): Modifier = windowInsetsPadding(
    WindowInsets.statusBars.union(WindowInsets.displayCutout).union(WindowInsets.navigationBars)
        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
)

/** The coloured band every page begins with, down to the thick line under it. */
@Composable
fun BrutalBand(
    pair: BrutalPair,
    modifier: Modifier = Modifier,
    insets: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().background(pair.ground).ruleBelow(BrutalTokens.Heavy)
            .then(if (insets) Modifier.bandInsets() else Modifier)
            .padding(bottom = BrutalTokens.Heavy),
    ) { CompositionLocalProvider(LocalContentColor provides pair.content) { content() } }
}

/** The keys at an end of a band, joined. */
@Composable
fun BandKeys(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    CompositionLocalProvider(LocalInBrutalKeys provides true) { BrutalKeys(modifier, content) }
}

/**
 * A tab's band: melo's mark and the keys, the tab's [title] across the whole line under them, and
 * then [below]: a strip of choices or the search field. Home has no written title ([showTitle]
 * false): its mark and its tab say it, and a screen reader hears it.
 */
@Composable
fun BrutalTabBand(
    title: String,
    accent: Color?,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true,
    mark: (@Composable () -> Unit)? = null,
    /** Takes what is left between the mark and the keys, on a phone on its side. */
    center: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit,
    below: (@Composable ColumnScope.() -> Unit)? = null,
) {
    BrutalBand(brutalBand(accent), modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Brutal.Edge),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(if (showTitle) Modifier else Modifier.semantics(mergeDescendants = true) { heading(); contentDescription = title }) { mark?.invoke() }
            Box(Modifier.weight(1f)) { center?.invoke() }
            BandKeys(content = actions)
        }
        if (showTitle) StretchText(
            title, BrutalNames.Page, Modifier.padding(horizontal = Brutal.Edge).padding(top = 2.dp, bottom = 8.dp), heading = true,
        )
        below?.invoke(this)
    }
}

/**
 * The band of a pushed page: back, its title, and its keys. A [title] given as text is stretched
 * between the keys.
 */
@Composable
fun BrutalPageBand(
    title: String,
    modifier: Modifier = Modifier,
    pair: BrutalPair = brutalBand(null),
    navigation: (@Composable RowScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    below: (@Composable ColumnScope.() -> Unit)? = null,
) = BrutalPageBand(
    { StretchText(title, BrutalNames.Large, Modifier.fillMaxWidth(), heading = true) },
    modifier, pair, navigation, actions, below,
)

/** [BrutalPageBand] for a title that is more than a line of text. */
@Composable
fun BrutalPageBand(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    pair: BrutalPair = brutalBand(null),
    navigation: (@Composable RowScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    below: (@Composable ColumnScope.() -> Unit)? = null,
) {
    BrutalBand(pair, modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = Brutal.Edge),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (navigation != null) BandKeys(content = navigation)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.headlineMedium) { title() }
            }
            BandKeys(content = actions)
        }
        below?.invoke(this)
    }
}
