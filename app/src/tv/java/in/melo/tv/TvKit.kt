package `in`.melo.tv

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import `in`.melo.data.Music
import kotlin.math.floor
import kotlinx.coroutines.delay

// Focus

private val LiftSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 420f)
private val LiftDpSpring = spring<Dp>(dampingRatio = 1f, stiffness = 420f)

/**
 * The focused element lifts towards the viewer: it grows and casts a soft shadow, and is never
 * outlined. Scale and shadow live on one render layer, read in the draw phase, so moving focus
 * recomposes nothing beneath this modifier.
 */
@Composable
fun Modifier.tvLift(
    interactionSource: MutableInteractionSource,
    shape: Shape,
    focusedScale: Float = 1.08f,
    elevation: Dp = 14.dp,
): Modifier {
    val focused by interactionSource.collectIsFocusedAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val chrome = LocalTvChrome.current
    val requester = remember { FocusRequester() }
    LaunchedEffect(focused) { if (focused) chrome.lastFocused = requester }
    val scale = animateFloatAsState(
        targetValue = when {
            pressed -> 1f + (focusedScale - 1f) * 0.35f
            focused -> focusedScale
            else -> 1f
        },
        animationSpec = LiftSpring,
        label = "tvLiftScale",
    )
    val shadow = animateDpAsState(if (focused && !pressed) elevation else 0.dp, LiftDpSpring, label = "tvLiftShadow")
    return this
        .focusRequester(requester)
        .zIndex(if (focused) 1f else 0f)
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
            shadowElevation = shadow.value.toPx()
            this.shape = shape
            clip = true
            ambientShadowColor = Color.Black
            spotShadowColor = Color.Black
        }
}

/** Click (and optional long press) with no ripple; on TV this is also the focus target. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.tvClick(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = combinedClickable(
    interactionSource = interactionSource,
    indication = null,
    enabled = enabled,
    onLongClick = onLongClick,
    onClick = onClick,
)

/** The resting colour behind the content, or the white platter while focused. */
@Composable
fun Modifier.tvPlatter(
    interactionSource: MutableInteractionSource,
    resting: Color,
    focused: Color = TvGlass.Platter,
): Modifier {
    val isFocused by interactionSource.collectIsFocusedAsState()
    val color = animateColorAsState(if (isFocused) focused else resting, tween(140), label = "tvPlatter")
    return drawBehind { drawRect(color.value) }
}

/** Puts focus here once, when this first enters composition. */
@Composable
fun Modifier.tvInitialFocus(enabled: Boolean = true): Modifier {
    if (!enabled) return this
    val requester = remember { FocusRequester() }
    val taken = remember { booleanArrayOf(false) }
    // A screen that is still being laid out turns the first request down, so keep asking until it lands.
    LaunchedEffect(requester) {
        repeat(30) {
            if (taken[0]) return@LaunchedEffect
            runCatching { requester.requestFocus() }
            delay(100)
        }
    }
    return onFocusChanged { if (it.hasFocus) taken[0] = true }.focusRequester(requester)
}

// Chrome: the floating tab bar steps aside once content scrolls under it

@Stable
class TvChrome {
    /** The visible page has scrolled away from its top. */
    var contentScrolled by mutableStateOf(false)

    /** Bumped by Back from inside content: the page scrolls home before the bar takes focus. */
    var scrollToTopRequests by mutableIntStateOf(0)

    /** Bumped when a page comes back into view, so live pages report their scroll again. */
    var epoch by mutableIntStateOf(0)

    /** Whatever lifted element last had focus, so Back can return to it. */
    var lastFocused: FocusRequester? = null
}

val LocalTvChrome = staticCompositionLocalOf { TvChrome() }

@Composable
fun TvChromeScrollEffect(state: LazyListState) {
    val chrome = LocalTvChrome.current
    val scrolled by remember(state) {
        derivedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 32 }
    }
    LaunchedEffect(scrolled, chrome.epoch) { chrome.contentScrolled = scrolled }
    val seen = remember { chrome.scrollToTopRequests }
    val requests = chrome.scrollToTopRequests
    LaunchedEffect(requests) { if (requests != seen) state.animateScrollToItem(0) }
}

@Composable
fun TvChromeScrollEffect(state: LazyGridState) {
    val chrome = LocalTvChrome.current
    val scrolled by remember(state) {
        derivedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 32 }
    }
    LaunchedEffect(scrolled, chrome.epoch) { chrome.contentScrolled = scrolled }
    val seen = remember { chrome.scrollToTopRequests }
    val requests = chrome.scrollToTopRequests
    LaunchedEffect(requests) { if (requests != seen) state.animateScrollToItem(0) }
}

/** For pages that never scroll under the bar. */
@Composable
fun TvChromePinned() {
    val chrome = LocalTvChrome.current
    LaunchedEffect(chrome.epoch) { chrome.contentScrolled = false }
}

// Scrolling: where a focused card is brought to

/** Rows scroll themselves ([TvRow]); this keeps focus-driven scrolling out of their axis. */
@OptIn(ExperimentalFoundationApi::class)
private object TvRowNoScrollSpec : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}

/** A feed's vertical scroll: the focused shelf always comes to the same line. */
@OptIn(ExperimentalFoundationApi::class)
private class TvFeedScrollSpec(private val anchor: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = offset - anchor
}

/** Scrolls a focused element only far enough to sit inside [top] and [bottom] margins. */
@OptIn(ExperimentalFoundationApi::class)
private class TvComfortScrollSpec(private val top: Float, private val bottom: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val end = containerSize - bottom
        return when {
            offset < top -> offset - top
            offset + size > end -> (offset + size - end).coerceAtMost(offset - top)
            else -> 0f
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProvideTvComfortScrolling(top: Dp, bottom: Dp, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val spec = remember(density, top, bottom) { with(density) { TvComfortScrollSpec(top.toPx(), bottom.toPx()) } }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec, content = content)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProvideTvFeedScrolling(anchor: Dp, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val spec = remember(density, anchor) { TvFeedScrollSpec(with(density) { anchor.toPx() }) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec, content = content)
}

/**
 * A row of cards that scrolls by whole cards: it keeps the index of the first card in view and
 * moves it only when focus passes an edge, so the first card always rests on the margin and a
 * quick run of presses retargets one animation instead of stranding several.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun <T> TvRow(
    items: List<T>,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    leading: Dp = TvDimensions.SafeMarginHorizontal,
    trailing: Dp = TvDimensions.SafeMarginHorizontal,
    spacing: Dp = TvDimensions.CardSpacing,
    top: Dp = 11.dp,
    bottom: Dp = 14.dp,
    itemContent: @Composable (index: Int, item: T) -> Unit,
) {
    val state = rememberLazyListState()
    var first by remember { mutableIntStateOf(state.firstVisibleItemIndex) }
    var focused by remember { mutableIntStateOf(-1) }
    // Entering the row from above or below lands on its first card in view, never the nearest one.
    val entry = remember { FocusRequester() }
    val density = LocalDensity.current

    LaunchedEffect(focused) {
        if (focused < 0) return@LaunchedEffect
        val info = state.layoutInfo
        val itemSize = info.visibleItemsInfo.firstOrNull()?.size ?: return@LaunchedEffect
        val (lead, trail, gap) = with(density) { Triple(leading.toPx(), trailing.toPx(), spacing.toPx()) }
        val slots = ((info.viewportSize.width - lead - trail + gap) / (itemSize + gap)).toInt().coerceAtLeast(1)
        val next = when {
            focused < first -> focused
            focused > first + slots - 1 -> focused - slots + 1
            else -> first
        }
        if (next != first || state.firstVisibleItemIndex != next || state.firstVisibleItemScrollOffset != 0) {
            first = next
            state.animateScrollToItem(next)
        }
    }

    CompositionLocalProvider(LocalBringIntoViewSpec provides TvRowNoScrollSpec) {
        LazyRow(
            state = state,
            contentPadding = PaddingValues(start = leading, end = trailing, top = top, bottom = bottom),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            modifier = modifier
                .fillMaxWidth()
                // Only a move from another row is redirected: Back asks for the very card it left.
                .focusProperties {
                    onEnter = {
                        if (requestedFocusDirection == FocusDirection.Up || requestedFocusDirection == FocusDirection.Down) {
                            runCatching { entry.requestFocus() }
                        }
                    }
                }
                .focusGroup(),
        ) {
            itemsIndexed(items = items, key = { _, item -> key(item) }) { index, item ->
                Box(
                    modifier = Modifier
                        .then(if (index == first) Modifier.focusRequester(entry) else Modifier)
                        .onFocusChanged { if (it.hasFocus) focused = index },
                ) { itemContent(index, item) }
            }
        }
    }
}

// Artwork and lockups

/** YouTube art at a size worth showing on a ten-foot screen; Spotify art at its largest. */
fun tvArtwork(url: String?, px: Int = 544): String? {
    val art = `in`.melo.data.largestSpotifyImage(url) ?: return null
    if (!art.contains("googleusercontent.com") && !art.contains("ggpht.com")) return art
    return art.replace(Regex("w\\d+-h\\d+"), "w$px-h$px").replace(Regex("=s\\d+"), "=s$px")
}

/** Artwork with a quiet glyph until it loads. */
@Composable
fun TvArtwork(
    url: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
    px: Int = 544,
    glyph: ImageVector = Icons.Rounded.MusicNote,
) {
    val model = remember(url, px) { tvArtwork(url, px) }
    Box(
        modifier = modifier.clip(shape).background(TvGlass.Placeholder),
        contentAlignment = Alignment.Center,
    ) {
        Icon(glyph, contentDescription = null, tint = Color.White.copy(alpha = 0.22f), modifier = Modifier.fillMaxSize(0.34f))
        if (!model.isNullOrBlank()) {
            AsyncImage(model = model, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/** Artwork that lifts on focus with its caption below, which brightens and steps out of the way. */
@Composable
fun TvLockup(
    title: String,
    subtitle: String?,
    artworkUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 128.dp,
    circle: Boolean = false,
    aspectRatio: Float = 1f,
    onLongClick: (() -> Unit)? = null,
    overlay: (@Composable BoxScope.() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = if (circle) CircleShape else RoundedCornerShape(10.dp)
    val captionDrop = animateDpAsState(if (focused) 7.dp else 0.dp, LiftDpSpring, label = "captionDrop")
    val align = if (circle) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (circle) TextAlign.Center else TextAlign.Start
    Column(
        // Dp.Unspecified fills the cell it is given: a grid column rather than a shelf slot.
        modifier = modifier.then(if (width != Dp.Unspecified) Modifier.width(width) else Modifier.fillMaxWidth()),
        horizontalAlignment = align,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .tvLift(interaction, shape)
                .tvClick(interaction, onLongClick = onLongClick, onClick = onClick),
        ) {
            TvArtwork(url = artworkUrl, shape = shape, modifier = Modifier.fillMaxSize())
            overlay?.invoke(this)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationY = captionDrop.value.toPx() }
                .padding(top = 8.dp),
            horizontalAlignment = align,
        ) {
            Text(
                text = title, style = TvType.CardTitle,
                color = if (focused) TvGlass.TextPrimary else TvGlass.TextPrimary.copy(alpha = 0.86f),
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = textAlign,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle, style = TvType.Caption, color = TvGlass.TextSecondary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = textAlign,
                )
            }
        }
    }
}

/** A lockup for any [Music]: artists are round, everything else square. */
@Composable
fun TvMusicLockup(item: Music, onClick: () -> Unit, modifier: Modifier = Modifier, width: Dp = 128.dp) {
    TvLockup(
        title = item.title,
        subtitle = item.subtitle,
        artworkUrl = item.imageUrl,
        onClick = onClick,
        modifier = modifier,
        width = width,
        circle = item.kind == `in`.melo.data.MusicKind.Artist,
    )
}

/** A shelf heading, aligned to the safe margin. */
@Composable
fun TvShelfTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = TvDimensions.SafeMarginHorizontal),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = TvType.Headline, color = TvGlass.TextPrimary.copy(alpha = 0.88f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = TvType.Caption, color = TvGlass.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.invoke(this)
    }
}

/** A titled row of cards running edge to edge, with room for a lifted card's growth and shadow. */
@Composable
fun <T> TvShelf(
    title: String,
    items: List<T>,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    itemContent: @Composable (T) -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        TvShelfTitle(title = title, subtitle = subtitle)
        TvRow(items = items, key = key) { _, item -> itemContent(item) }
    }
}

// Controls

/** One segment of the tab bar: focus inverts it to the white platter; the selected one keeps a lighter capsule. */
@Composable
fun TvTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    leading: (@Composable () -> Unit)? = null,
) {
    val focused by interactionSource.collectIsFocusedAsState()
    Row(
        modifier = modifier
            .height(29.dp)
            .tvLift(interactionSource, CircleShape, focusedScale = 1f, elevation = 0.dp)
            .tvPlatter(interactionSource, resting = if (selected) TvGlass.FillSelected else Color.Transparent)
            .tvClick(interactionSource, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        leading?.invoke()
        Text(
            text = label, style = TvType.Tab, maxLines = 1,
            color = when {
                focused -> TvGlass.OnPlatter
                selected -> TvGlass.TextPrimary
                else -> TvGlass.TextPrimary.copy(alpha = 0.66f)
            },
        )
    }
}

/** A round icon segment, for Search and Settings at the end of the tab bar. */
@Composable
fun TvTabIcon(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val focused by interactionSource.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .size(29.dp)
            .tvLift(interactionSource, CircleShape, focusedScale = 1f, elevation = 0.dp)
            .tvPlatter(interactionSource, resting = if (selected) TvGlass.FillSelected else Color.Transparent)
            .tvClick(interactionSource, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon, contentDescription = contentDescription, modifier = Modifier.size(15.dp),
            tint = when {
                focused -> TvGlass.OnPlatter
                selected -> TvGlass.TextPrimary
                else -> TvGlass.TextPrimary.copy(alpha = 0.66f)
            },
        )
    }
}

/** A capsule of [TvTabPill]s, for filters and two- or three-way choices. */
@Composable
fun TvSegmented(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.clip(CircleShape).background(TvGlass.Bar).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, label ->
            TvTabPill(label = label, selected = index == selectedIndex, onClick = { onSelect(index) })
        }
    }
}

/** A settings or menu row: title on the left, the value or a glyph on the right, a white platter on focus. */
@Composable
fun TvListRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    destructive: Boolean = false,
    enabled: Boolean = true,
    resting: Color = Color.White.copy(alpha = 0.06f),
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val titleColor = when {
        !enabled -> TvGlass.TextTertiary
        destructive -> TvGlass.Destructive
        focused -> TvGlass.OnPlatter
        else -> TvGlass.TextPrimary
    }
    val secondaryColor = if (focused) TvGlass.OnPlatterSecondary else TvGlass.TextSecondary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp)
            .tvLift(interaction, RoundedCornerShape(11.dp), focusedScale = 1.03f, elevation = 11.dp)
            .tvPlatter(interaction, resting = resting)
            .tvClick(interaction, enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = if (focused && !destructive) TvGlass.OnPlatter else titleColor, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = TvType.Body, color = titleColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = TvType.Caption, color = secondaryColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (!value.isNullOrBlank()) {
            Text(value, style = TvType.Callout, color = secondaryColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailingIcon != null) {
            Icon(trailingIcon, contentDescription = null, tint = secondaryColor, modifier = Modifier.size(16.dp))
        }
    }
}

/** The group header above a run of [TvListRow]s. */
@Composable
fun TvListHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = TvType.Caption.copy(fontSize = 12.sp),
        color = TvGlass.TextSecondary,
        modifier = modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp),
    )
}

/** m:ss, or h:mm:ss for anything an hour or longer. */
fun tvDuration(ms: Int): String? {
    if (ms <= 0) return null
    val total = ms / 1000
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}

/** A track in a list: number or artwork, title and artist, duration. */
@Composable
fun TvSongRow(
    song: Music,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    number: Int? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    showArtwork: Boolean = number == null,
    onLongClick: (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val primary = if (focused) TvGlass.OnPlatter else TvGlass.TextPrimary
    val secondary = if (focused) TvGlass.OnPlatterSecondary else TvGlass.TextSecondary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(if (showArtwork) 48.dp else 42.dp)
            .tvLift(interaction, RoundedCornerShape(10.dp), focusedScale = 1.025f, elevation = 10.dp)
            .tvPlatter(interaction, resting = Color.Transparent)
            .tvClick(interaction, onLongClick = onLongClick, onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        if (showArtwork) {
            Box(contentAlignment = Alignment.Center) {
                TvArtwork(url = song.imageUrl, px = 160, shape = RoundedCornerShape(5.dp), modifier = Modifier.size(34.dp))
                if (isCurrent) {
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(5.dp)).background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                        TvMiniEqualizer(isPlaying = isPlaying, barColor = Color.White)
                    }
                }
            }
        } else {
            Box(modifier = Modifier.width(21.dp), contentAlignment = Alignment.CenterStart) {
                if (isCurrent) {
                    TvMiniEqualizer(isPlaying = isPlaying, barColor = if (focused) TvGlass.OnPlatter else TvGlass.Accent)
                } else if (number != null) {
                    Text(number.toString(), style = TvType.Callout, color = secondary)
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                song.title, style = TvType.Body.copy(fontSize = 13.sp),
                color = if (isCurrent && !focused) TvGlass.Accent else primary,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (song.subtitle.isNotBlank()) {
                Text(song.subtitle, style = TvType.Caption, color = secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        tvDuration(song.durationMs)?.let { Text(it, style = TvType.Caption, color = secondary) }
    }
}

/** Three bars that dance while the current song plays and rest when it is paused. */
@Composable
fun TvMiniEqualizer(isPlaying: Boolean, barColor: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "tvEqualizer")
    val phases = listOf(420, 560, 360).mapIndexed { index, duration ->
        transition.animateFloat(
            initialValue = 0.25f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(duration + index * 40, easing = LinearEasing), RepeatMode.Reverse),
            label = "bar$index",
        )
    }
    val resting = listOf(0.45f, 0.8f, 0.6f)
    Row(modifier = modifier.size(width = 14.dp, height = 12.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        phases.forEachIndexed { index, phase ->
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(if (isPlaying) phase.value else resting[index])
                    .clip(RoundedCornerShape(1.dp))
                    .background(barColor),
            )
        }
    }
}

// Status

/** An activity indicator: eight spokes with a travelling bright head. */
@Composable
fun TvActivityIndicator(modifier: Modifier = Modifier, size: Dp = 24.dp, color: Color = Color.White) {
    val transition = rememberInfiniteTransition(label = "tvSpinner")
    val step = transition.animateFloat(0f, 8f, infiniteRepeatable(tween(840, easing = LinearEasing)), label = "tvSpinnerStep")
    Canvas(modifier = modifier.size(size)) {
        val head = floor(step.value).toInt() % 8
        val radius = this.size.minDimension / 2f
        val stroke = radius * 0.2f
        for (i in 0 until 8) {
            val distance = (head - i + 8) % 8
            rotate(degrees = i * 45f) {
                drawLine(
                    color = color.copy(alpha = 1f - distance * 0.1f),
                    start = Offset(center.x, center.y - radius * 0.46f),
                    end = Offset(center.x, center.y - radius * 0.94f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/** Resting placeholders for a shelf that hasn't loaded. Static, so they cost nothing to draw. */
@Composable
fun TvShelfPlaceholder(modifier: Modifier = Modifier, count: Int = 6, width: Dp = 128.dp) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            Modifier
                .padding(horizontal = TvDimensions.SafeMarginHorizontal)
                .size(width = 144.dp, height = 14.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color.White.copy(alpha = 0.06f)),
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.padding(horizontal = TvDimensions.SafeMarginHorizontal),
            horizontalArrangement = Arrangement.spacedBy(TvDimensions.CardSpacing),
        ) {
            repeat(count) {
                Box(Modifier.width(width).aspectRatio(1f).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.06f)))
            }
        }
    }
}

/** A message in the middle of an empty page. */
@Composable
fun TvEmptyState(title: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = TvType.Headline, color = TvGlass.TextPrimary, textAlign = TextAlign.Center)
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(subtitle, style = TvType.Callout, color = TvGlass.TextSecondary, textAlign = TextAlign.Center)
        }
    }
}

// Text entry

/** A translucent field that turns into the white platter while focused; typing uses the TV keyboard. */
@Composable
fun TvTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    imeAction: ImeAction = ImeAction.Search,
    onImeAction: () -> Unit = {},
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val textColor = if (focused) TvGlass.OnPlatter else TvGlass.TextPrimary
    val focusManager = LocalFocusManager.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        interactionSource = interaction,
        textStyle = TvType.Body.copy(fontSize = 14.sp, color = textColor),
        cursorBrush = SolidColor(textColor),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = imeAction),
        keyboardActions = KeyboardActions(onAny = { onImeAction() }),
        modifier = modifier
            // One line, so Up and Down always move focus, from a remote or a keyboard's arrows alike.
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.nativeKeyEvent.keyCode) {
                    android.view.KeyEvent.KEYCODE_DPAD_UP -> { focusManager.moveFocus(FocusDirection.Up); true }
                    android.view.KeyEvent.KEYCODE_DPAD_DOWN -> { focusManager.moveFocus(FocusDirection.Down); true }
                    else -> false
                }
            }
            .fillMaxWidth()
            .height(43.dp)
            .tvLift(interaction, RoundedCornerShape(10.dp), focusedScale = 1.03f, elevation = 11.dp)
            .tvPlatter(interaction, resting = TvGlass.Fill),
        decorationBox = { inner ->
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (leadingIcon != null) {
                    Icon(leadingIcon, contentDescription = null, tint = if (focused) TvGlass.OnPlatterSecondary else TvGlass.TextSecondary, modifier = Modifier.size(18.dp))
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(placeholder, style = TvType.Body.copy(fontSize = 14.sp), color = if (focused) TvGlass.OnPlatterSecondary else TvGlass.TextTertiary, maxLines = 1)
                    }
                    inner()
                }
            }
        },
    )
}

/** A round transport button for Now Playing: lifts and turns white on focus. */
@Composable
fun TvRoundButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    active: Boolean = false,
    resting: Color = TvGlass.Fill,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .size(size)
            .tvLift(interaction, CircleShape, focusedScale = 1.12f, elevation = 12.dp)
            .tvPlatter(interaction, resting = resting)
            .tvClick(interaction, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon, contentDescription = contentDescription, modifier = Modifier.size(size * 0.46f),
            tint = when {
                focused -> TvGlass.OnPlatter
                active -> TvGlass.Accent
                else -> TvGlass.TextPrimary
            },
        )
    }
}
