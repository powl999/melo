/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
/*
 * Melo's menus and alerts: an iOS-style panel over a blurred, dimmed app.
 *
 * Menus and alerts are windows of their own, so the frost comes from the
 * system's cross-window blur (Android 12+) under a translucent slab instead.
 * Solid style, older Android, or blur turned off by the system (battery saver)
 * get the opaque slab.
 */
package `in`.melo.ui.glass

import `in`.melo.presentation.brutal.brutalPanel
import `in`.melo.ui.theme.brutalSurface
import `in`.melo.ui.theme.MeloMotion
import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import `in`.melo.ui.theme.MeloLayout
import `in`.melo.ui.theme.MeloTextSize

/**
 * A menu panel's colours: a charcoal or frost slab with its own label greys,
 * rather than the theme's surface roles, which were tuned for pages, not for a
 * panel floating over them.
 */
@Immutable
data class MeloMenuColors(
    val dark: Boolean,
    val fill: Color,
    val rim: Color,
    val label: Color,
    val secondaryLabel: Color,
    val separator: Color,
    /** The rounded wash under the row a finger is on. */
    val pressed: Color,
)

private val DarkMenu = MeloMenuColors(
    dark = true,
    fill = Color(0xFF1C1C1E),
    rim = Color.White.copy(alpha = 0.10f),
    label = Color.White,
    secondaryLabel = Color.White.copy(alpha = 0.70f),
    separator = Color.White.copy(alpha = 0.10f),
    pressed = Color.White.copy(alpha = 0.10f),
)

private val LightMenu = MeloMenuColors(
    dark = false,
    fill = Color(0xFFF6F6F7),
    rim = Color.Black.copy(alpha = 0.06f),
    label = Color(0xFF1A1A1A),
    secondaryLabel = Color(0xFF1A1A1A).copy(alpha = 0.55f),
    separator = Color.Black.copy(alpha = 0.09f),
    pressed = Color.Black.copy(alpha = 0.07f),
)

/** The panel colours for the theme in force. */
@Composable
@ReadOnlyComposable
fun meloMenuColors(): MeloMenuColors {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    // Material: the menu and dialog container roles of the scheme in force.
    if (`in`.melo.ui.theme.LocalMeloDesign.current == `in`.melo.ui.theme.MeloDesign.MATERIAL) {
        return MeloMenuColors(
            dark = dark,
            fill = scheme.surfaceContainer,
            rim = Color.Transparent,
            label = scheme.onSurface,
            secondaryLabel = scheme.onSurfaceVariant,
            separator = scheme.outlineVariant,
            pressed = scheme.onSurface.copy(alpha = 0.10f),
        )
    }
    // Neo-Brutalism: the raised paper, outlined in ink.
    if (`in`.melo.ui.theme.LocalMeloDesign.current == `in`.melo.ui.theme.MeloDesign.BRUTAL) {
        return MeloMenuColors(
            dark = dark,
            fill = scheme.surfaceContainer,
            rim = scheme.outline,
            label = scheme.onSurface,
            secondaryLabel = scheme.onSurfaceVariant,
            separator = scheme.outlineVariant,
            pressed = scheme.onSurface.copy(alpha = 0.10f),
        )
    }
    return if (dark) DarkMenu else LightMenu
}

/** How hard the app behind is blurred while a menu, or an alert, is up. */
internal val MenuBlur = 14.dp
private val AlertBlur = 18.dp

/** A menu's silhouette, and an alert's. */
val MeloMenuShape get() = RoundedCornerShape(MeloLayout.CornerMenu)
val MeloAlertShape get() = RoundedCornerShape(MeloLayout.CornerSheet)

private val MenuMinWidth = 220.dp
private val MenuMaxWidth = 280.dp
private val AlertMaxWidth = 320.dp

/**
 * True when a popup window can be frosted: the style isn't Solid, the device
 * has cross-window blur (Android 12), and the system hasn't switched it off.
 */
@Composable
fun rememberPopupFrost(): Boolean {
    val solid = LocalMeloSurface.current.style == MeloSurfaceStyle.SOLID
    // Over the recorded pages the panel is the app's own glass, sampling them itself: the
    // window behind is left sharp under the scrim.
    if (LocalPopupBackdrop.current != null) return false
    val context = LocalContext.current
    val available = remember(context) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            context.getSystemService(WindowManager::class.java)?.isCrossWindowBlurEnabled == true
    }
    return !solid && available
}

/**
 * Called inside a full-screen [Dialog]: drops the system's dim (the popup draws
 * its own scrim) and, when [frost], blurs the app behind by [blurRadius], scaled
 * by [progress] so the blur comes and goes with the panel.
 */
@Composable
fun PopupWindowEffects(frost: Boolean, blurRadius: Dp, progress: () -> Float = { 1f }) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val radiusPx = with(LocalDensity.current) { blurRadius.toPx() }
    LaunchedEffect(window, frost) {
        window.setDimAmount(0f)
        if (!frost || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@LaunchedEffect
        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        snapshotFlow { (progress().coerceIn(0f, 1f) * radiusPx).roundToInt() }
            .distinctUntilChanged()
            .collect { radius -> window.attributes = window.attributes.also { it.blurBehindRadius = radius } }
    }
}

/**
 * The panel a menu, alert or popup card is drawn on. Over the recorded pages it is the
 * app's chosen material, so Liquid Glass bends and blurs the page under every menu and
 * Frost frosts it. Frosted without them: a
 * translucent slab over the blurred app, lit along its top. Otherwise the opaque slab,
 * with the shadow it casts (a shadow would show through the frosted one).
 */
@Composable
fun Modifier.meloPopupPanel(shape: Shape, frost: Boolean, colors: MeloMenuColors = meloMenuColors()): Modifier {
    // Material: a menu container, lifted by a soft shadow, with no glass, frost or rim.
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        return shadow(elevation = 3.dp, shape = shape, clip = false).clip(shape).background(colors.fill)
    }
    // Neo-Brutalism: an ink-outlined card on a hard offset shadow, no glass and no blur.
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        return brutalPanel(colors.fill)
    }
    val pages = LocalPopupBackdrop.current
    if (pages != null && LocalMeloSurface.current.style != MeloSurfaceStyle.SOLID && isGlassSupported()) {
        return clip(shape).meloGlass(shape, carriesText = true, dark = colors.dark, backdrop = pages, underlay = menuScrimColor(colors.dark))
    }
    val base = if (frost) this else shadow(
        elevation = 24.dp,
        shape = shape,
        ambientColor = Color.Black.copy(alpha = 0.30f),
        spotColor = Color.Black.copy(alpha = 0.30f),
        clip = false,
    )
    val fill = if (frost) colors.fill.copy(alpha = if (colors.dark) 0.72f else 0.78f) else colors.fill
    return base
        .clip(shape)
        .background(fill)
        .then(if (frost) Modifier.background(PanelSheen) else Modifier)
        .border(0.5.dp, colors.rim, shape)
}

private val PanelSheen = Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.07f),
    0.4f to Color.Transparent,
)

/**
 * A menu hung off the button it's composed next to (inside the button's Box,
 * as a DropdownMenu would be). Its trailing edge lines up with the button's.
 *
 * It opens by turning the button into itself: the card is laid out at its full
 * size and shown through a rounded window that starts as exactly the button's
 * bounds and springs out to the whole card, its corners kept to the card's
 * radius (and never more than half the window's height, so a round button's
 * ends turn into the card's corners). Closing plays it back into the button.
 * A predictive back swipe shrinks the card toward the button as the finger
 * goes, and lets it go, or grows it back if the swipe is undone.
 */
@Composable
fun MeloMenuPopover(
    expanded: Boolean,
    onDismiss: () -> Unit,
    /**
     * A card of this fixed width instead of one sized to its rows. Use it (or [fillWidth]) for a
     * panel whose content can't be asked its own width, such as one with sliders or lists.
     */
    width: Dp? = null,
    /** A card as wide as the screen allows, less its margins. */
    fillWidth: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        // Material 3's own dropdown menu, anchored to the button's Box like any DropdownMenu.
        androidx.compose.material3.DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            shape = androidx.compose.material3.MenuDefaults.shape,
            containerColor = androidx.compose.material3.MenuDefaults.containerColor,
            content = content,
        )
        return
    }
    var anchor by remember { mutableStateOf<Rect?>(null) }
    // A node of no size in the button's Box: its parent's bounds are the button's.
    Layout(
        modifier = Modifier.onGloballyPositioned { anchor = it.parentLayoutCoordinates?.boundsInWindow() },
        content = {},
    ) { _, _ -> layout(0, 0) {} }

    val progress = remember { Animatable(0f) }
    val back = remember { Animatable(0f) }
    // Neo-Brutalism's opens at one speed, without a spring, and its rows reach its edges.
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    val reducedMotion = `in`.melo.presentation.utils.LocalReducedMotion.current
    var showing by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (expanded) {
            showing = true
            back.snapTo(0f)
            if (reducedMotion) progress.snapTo(1f)
            else if (brutal) progress.animateTo(1f, tween(BrutalOpenMillis, easing = androidx.compose.animation.core.LinearEasing))
            else progress.animateTo(1f, spring(dampingRatio = MORPH_DAMPING, stiffness = MORPH_STIFFNESS))
        } else if (showing) {
            if (reducedMotion) progress.snapTo(0f)
            else if (brutal) progress.animateTo(0f, tween(BrutalOpenMillis, easing = androidx.compose.animation.core.LinearEasing))
            else progress.animateTo(0f, tween(MeloMotion.Standard, easing = FastOutLinearInEasing))
            showing = false
        }
    }
    if (!expanded && !showing) return

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val frost = rememberPopupFrost()
        PopupWindowEffects(frost, MenuBlur) { progress.value }
        val colors = meloMenuColors()
        val scrim = menuScrimColor()
        val insets = WindowInsets.safeDrawing
        var overlayOffset by remember { mutableStateOf(Offset.Zero) }
        val radiusPx = with(LocalDensity.current) { MeloLayout.CornerMenu.toPx() }
        val backScope = androidx.compose.runtime.rememberCoroutineScope()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            androidx.activity.compose.PredictiveBackHandler(enabled = expanded) { events ->
                try {
                    events.collect { back.snapTo(it.progress) }
                    onDismiss()
                } catch (_: kotlin.coroutines.cancellation.CancellationException) {
                    backScope.launch { back.animateTo(0f, MeloMotion.moveSpec()) }
                }
            }
        }
        Layout(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { overlayOffset = it.positionInWindow() },
            content = {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                        .background(scrim)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = expanded,
                            onClick = onDismiss,
                        ),
                )
                CompositionLocalProvider(LocalContentColor provides colors.label) {
                    Column(
                        Modifier
                            // Taps between rows land on the panel, not the scrim under it.
                            .pointerInput(Unit) {}
                            .then(
                                when {
                                    fillWidth -> Modifier.fillMaxWidth()
                                    width != null -> Modifier.width(width)
                                    else -> Modifier.widthIn(min = MenuMinWidth, max = MenuMaxWidth).width(IntrinsicSize.Max)
                                },
                            )
                            .meloPopupPanel(MeloMenuShape, frost, colors)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = if (brutal) 0.dp else 6.dp),
                        content = { MenuContent(content) },
                    )
                }
            },
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val margin = 12.dp.roundToPx()
            val insetTop = insets.getTop(this)
            val top = insetTop + 8.dp.roundToPx()
            val bottom = height - insets.getBottom(this) - 12.dp.roundToPx()
            val scrimPlaceable = measurables[0].measure(Constraints.fixed(width, height))
            val panel = measurables[1].measure(
                Constraints(
                    maxWidth = (width - margin * 2).coerceAtLeast(0),
                    maxHeight = (bottom - top).coerceAtLeast(0),
                ),
            )
            val bounds = anchor?.translate(-overlayOffset)
            val right = bounds?.right?.roundToInt() ?: (width - margin)
            val panelX = (right - panel.width).coerceIn(margin, (width - margin - panel.width).coerceAtLeast(margin))
            val panelY = hungMenuTop(
                anchorTop = bounds?.top?.roundToInt(),
                anchorBottom = bounds?.bottom?.roundToInt(),
                panelHeight = panel.height,
                insetTop = insetTop,
                top = top,
                bottom = bottom,
                screenHeight = height,
            )
            // Grows out of the button (or a button-sized corner at the top right, with none).
            val originX = bounds?.let { ((it.center.x - panelX) / panel.width).coerceIn(0f, 1f) } ?: 1f
            val originY = bounds?.let { ((it.center.y - panelY) / panel.height).coerceIn(0f, 1f) } ?: 0f
            val corner = 48.dp.toPx().coerceAtMost(panel.height.toFloat())
            val source = bounds?.translate(-panelX.toFloat(), -panelY.toFloat())
                ?: Rect(panel.width - corner, 0f, panel.width.toFloat(), corner)
            layout(width, height) {
                scrimPlaceable.place(0, 0)
                panel.placeWithLayer(panelX, panelY) {
                    val p = progress.value
                    // Past the end of the spring the card swells a touch, then settles.
                    val swell = 1f + (p - 1f).coerceAtLeast(0f) * MORPH_SWELL
                    val shrink = 1f - back.value * MENU_BACK_SHRINK
                    scaleX = swell * shrink
                    scaleY = swell * shrink
                    alpha = (p / 0.2f).coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(originX, originY)
                    // A new shape for each step of the spring, so the layer redraws its outline.
                    shape = MenuMorphShape(source, radiusPx, p.coerceIn(0f, 1f))
                    // Unclipped once open, so the solid panel's shadow shows.
                    clip = p < 0.999f
                }
            }
        }
    }
}

/**
 * The rounded window a [MeloMenuPopover] is seen through as it opens: [source] (the button,
 * in the card's own coordinates) at [progress] 0, the whole card at 1.
 */
private data class MenuMorphShape(
    private val source: Rect,
    private val radius: Float,
    private val progress: Float,
) : Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density,
    ): androidx.compose.ui.graphics.Outline {
        val full = Rect(Offset.Zero, size)
        val p = progress.coerceIn(0f, 1f)
        val window = androidx.compose.ui.geometry.lerp(source.intersect(full).takeIf { !it.isEmpty } ?: source, full, p)
        val r = radius.coerceAtMost(window.minDimension / 2f)
        return androidx.compose.ui.graphics.Outline.Rounded(
            androidx.compose.ui.geometry.RoundRect(window, androidx.compose.ui.geometry.CornerRadius(r, r)),
        )
    }
}

/** What a menu carries: rows that draw no shadow of their own under Neo-Brutalism. */
@Composable
internal fun ColumnScope.MenuContent(content: @Composable ColumnScope.() -> Unit) {
    if (`in`.melo.ui.theme.isBrutalDesign()) CompositionLocalProvider(`in`.melo.presentation.brutal.LocalBrutalOnPage provides false) { content() }
    else content()
}

/** How long a Neo-Brutalism menu or dialog takes to open. */
internal const val BrutalOpenMillis = 110

/** The menu's spring: lively, with a little overshoot that [MORPH_SWELL] turns into a swell. */
private const val MORPH_DAMPING = 0.74f
private const val MORPH_STIFFNESS = 520f

/** How much the card grows per unit of overshoot past fully open. */
private const val MORPH_SWELL = 0.25f

/** How much smaller a menu gets at the end of a predictive back swipe. */
private const val MENU_BACK_SHRINK = 0.12f

/**
 * Where a menu hung off a button goes: for a button in the upper half it hangs
 * down from the button's top; lower down it settles over the button from below.
 * Never past [top] or [bottom].
 */
internal fun hungMenuTop(
    anchorTop: Int?,
    anchorBottom: Int?,
    panelHeight: Int,
    insetTop: Int,
    top: Int,
    bottom: Int,
    screenHeight: Int,
): Int {
    if (anchorTop == null || anchorBottom == null) return (bottom - panelHeight).coerceAtLeast(top)
    val ceiling = anchorTop.coerceIn(minOf(insetTop, top), top)
    val lowest = (bottom - panelHeight).coerceAtLeast(ceiling)
    val hangsDown = (anchorTop + anchorBottom) / 2f < screenHeight / 2f
    val preferred = if (hangsDown) anchorTop else lowest
    val coverLow = anchorBottom - panelHeight
    return preferred.coerceIn(minOf(coverLow, anchorTop), anchorTop).coerceIn(ceiling, lowest)
}

/**
 * The frame every Melo alert sits in: the scrim, the blurred app behind, and the popup panel
 * springing in at the centre, at most [maxWidth] wide. [content] fills the panel.
 */
@Composable
fun MeloDialogFrame(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    maxWidth: Dp = AlertMaxWidth,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(colors: MeloMenuColors) -> Unit,
) {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        // Material: the basic dialog on Material's dialog container, shape and elevation.
        val colors = meloMenuColors()
        androidx.compose.material3.BasicAlertDialog(
            onDismissRequest = onDismissRequest,
            properties = properties,
            modifier = modifier.widthIn(max = maxWidth),
        ) {
            androidx.compose.material3.Surface(
                shape = androidx.compose.material3.AlertDialogDefaults.shape,
                color = androidx.compose.material3.AlertDialogDefaults.containerColor,
                tonalElevation = androidx.compose.material3.AlertDialogDefaults.TonalElevation,
            ) {
                Column { content(colors) }
            }
        }
        return
    }
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = properties.dismissOnBackPress,
            dismissOnClickOutside = properties.dismissOnClickOutside,
            securePolicy = properties.securePolicy,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val frost = rememberPopupFrost()
        val progress = remember { Animatable(0f) }
        val brutal = `in`.melo.ui.theme.isBrutalDesign()
        val reducedMotion = `in`.melo.presentation.utils.LocalReducedMotion.current
        LaunchedEffect(Unit) {
            if (brutal && reducedMotion) progress.snapTo(1f)
            else progress.animateTo(1f, if (brutal) tween(BrutalOpenMillis) else spring(dampingRatio = 0.8f, stiffness = 600f))
        }
        PopupWindowEffects(frost, AlertBlur) { progress.value }
        val colors = meloMenuColors()
        val scrim = menuScrimColor()
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                    .background(scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = properties.dismissOnClickOutside,
                        onClick = onDismissRequest,
                    ),
            )
            Box(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier
                        .pointerInput(Unit) {}
                        .widthIn(max = maxWidth)
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = progress.value
                            val scale = if (brutal) 1f else lerp(1.12f, 1f, p)
                            scaleX = scale
                            scaleY = scale
                            alpha = p.coerceIn(0f, 1f)
                        }
                        .then(
                            if (brutal) Modifier.brutalPanel(colors.fill, `in`.melo.ui.theme.BrutalTokens.ShadowLarge)
                            else Modifier.meloPopupPanel(MeloAlertShape, frost, colors)
                        ),
                ) {
                    MenuContent { content(colors) }
                }
            }
        }
    }
}

/**
 * An alert in Melo's material, taking the same arguments as Material's
 * AlertDialog so it drops in where one was: centred title, the message, and the
 * buttons side by side under a hairline, each in its own half.
 *
 * [shape], [containerColor] and [tonalElevation] are accepted and ignored: the
 * card is always the popup panel.
 */
@Composable
fun MeloAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") shape: Shape? = null,
    @Suppress("UNUSED_PARAMETER") containerColor: Color = Color.Unspecified,
    iconContentColor: Color = Color.Unspecified,
    titleContentColor: Color = Color.Unspecified,
    textContentColor: Color = Color.Unspecified,
    @Suppress("UNUSED_PARAMETER") tonalElevation: Dp = 0.dp,
    properties: DialogProperties = DialogProperties(),
) {
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        // Material 3's own alert dialog; buttons inside it draw as Material text buttons.
        val material = androidx.compose.material3.AlertDialogDefaults
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = { CompositionLocalProvider(LocalMeloAlertAction provides MeloAlertAction.Confirm) { confirmButton() } },
            modifier = modifier,
            dismissButton = dismissButton?.let { button ->
                { CompositionLocalProvider(LocalMeloAlertAction provides MeloAlertAction.Dismiss) { button() } }
            },
            icon = icon,
            title = title,
            text = text,
            shape = shape ?: material.shape,
            containerColor = if (containerColor == Color.Unspecified) material.containerColor else containerColor,
            iconContentColor = if (iconContentColor == Color.Unspecified) material.iconContentColor else iconContentColor,
            titleContentColor = if (titleContentColor == Color.Unspecified) material.titleContentColor else titleContentColor,
            textContentColor = if (textContentColor == Color.Unspecified) material.textContentColor else textContentColor,
            tonalElevation = if (tonalElevation == 0.dp) material.TonalElevation else tonalElevation,
            properties = properties,
        )
        return
    }
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    MeloDialogFrame(onDismissRequest, properties, if (brutal) 360.dp else AlertMaxWidth, modifier) { colors ->
        Column(
            Modifier
                .weight(1f, fill = false)
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 18.dp),
            horizontalAlignment = if (brutal) Alignment.Start else Alignment.CenterHorizontally,
        ) {
            if (icon != null) {
                CompositionLocalProvider(LocalContentColor provides iconContentColor.orElse(colors.label)) {
                    Box(Modifier.padding(bottom = 12.dp)) { icon() }
                }
            }
            if (title != null) {
                CompositionLocalProvider(
                    LocalContentColor provides titleContentColor.orElse(colors.label),
                    LocalTextStyle provides MaterialTheme.typography.bodyLarge.copy(
                        fontSize = MeloTextSize.Title,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    ).let { if (brutal) MaterialTheme.typography.headlineSmall else it },
                ) {
                    Box(
                        Modifier.fillMaxWidth().padding(bottom = if (text != null) 8.dp else 0.dp),
                        contentAlignment = if (brutal) Alignment.CenterStart else Alignment.Center,
                    ) { title() }
                }
            }
            if (text != null) {
                CompositionLocalProvider(
                    LocalContentColor provides textContentColor.orElse(colors.secondaryLabel),
                    LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(fontSize = MeloTextSize.Emphasis, lineHeight = 20.sp),
                ) {
                    Box(Modifier.weight(1f, fill = false).fillMaxWidth()) { text() }
                }
            }
        }
        if (brutal) {
            // The way out first, joined to the other under the text.
            `in`.melo.presentation.brutal.BrutalAnswers(
                dismiss = dismissButton?.let { button -> { CompositionLocalProvider(LocalMeloAlertAction provides MeloAlertAction.Dismiss) { button() } } },
                confirm = { CompositionLocalProvider(LocalMeloAlertAction provides MeloAlertAction.Confirm) { confirmButton() } },
            )
            return@MeloDialogFrame
        }
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.separator))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (dismissButton != null) {
                Box(
                    Modifier.weight(1f).heightIn(min = 52.dp).padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) { CompositionLocalProvider(LocalMeloAlertAction provides MeloAlertAction.Dismiss) { dismissButton() } }
            }
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .then(
                        if (dismissButton != null) Modifier.drawBehind {
                            drawLine(colors.separator, Offset(0f, 0f), Offset(0f, size.height), 0.5.dp.toPx())
                        } else Modifier,
                    )
                    .padding(4.dp),
                contentAlignment = Alignment.Center,
            ) { CompositionLocalProvider(LocalMeloAlertAction provides MeloAlertAction.Confirm) { confirmButton() } }
        }
    }
}

/**
 * The half of an alert's button row a button sits in, or null outside an alert. A button
 * there is a plain word as on iOS, with no pill: the confirm word in semibold.
 */
enum class MeloAlertAction { Dismiss, Confirm }

val LocalMeloAlertAction = androidx.compose.runtime.staticCompositionLocalOf<MeloAlertAction?> { null }

private fun Color.orElse(fallback: Color): Color = if (this == Color.Unspecified) fallback else this
