/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.ui.glass

import androidx.compose.foundation.shape.RoundedCornerShape
import `in`.melo.ui.theme.MeloMotion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import `in`.melo.ui.theme.MeloLayout
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import `in`.melo.sharedui.components.HeldItem
import `in`.melo.sharedui.theme.LocalReducedMotion
import kotlin.math.roundToInt

/**
 * The menu a held tile lifts into: the tile itself pops out of its page onto a plate,
 * the app behind blurs, and the actions hang off it.
 *
 * What lifts is the tile exactly as it was drawn (see [HeldItem]). The menu goes under the
 * tile by preference, over it when the tile is low on screen, and the tile climbs only when
 * neither fits. It hangs off the tile's nearer edge, so a right-hand column keeps its menu
 * under itself. Reduced motion turns the lift into a short fade with nothing moving.
 *
 * [onPreviewClick] is what a tap on the lifted tile does; null leaves it inert.
 * [content] gets the close action, which plays the lift back before [onDismiss] runs.
 */
@Composable
fun MeloHeldMenu(
    held: HeldItem,
    onDismiss: () -> Unit,
    onPreviewClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var open by remember { mutableStateOf(true) }
    val reduceMotion = LocalReducedMotion.current
    // Google: an Android menu by the tile, which stays where it is on an undimmed page.
    val material = `in`.melo.ui.theme.isMaterialDesign()
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    val progress = remember { Animatable(0f) }
    val close: () -> Unit = { open = false }
    LaunchedEffect(open) {
        if (open) {
            // Under-damped on purpose: the small overshoot is the tile coming off the page.
            progress.animateTo(1f, when {
                reduceMotion -> tween(MeloMotion.Fast, easing = LinearEasing)
                material -> tween(MeloMotion.Standard, easing = FastOutSlowInEasing)
                brutal -> tween(BrutalOpenMillis, easing = LinearEasing)
                else -> spring(dampingRatio = 0.72f, stiffness = 420f)
            })
        } else {
            progress.animateTo(0f, tween(if (reduceMotion || brutal) 110 else 230, easing = FastOutSlowInEasing))
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val frost = rememberPopupFrost()
        // The page behind is always pushed back by a blur where the device has one, glass
        // style included: the held tile is what stays in focus.
        val context = androidx.compose.ui.platform.LocalContext.current
        val canBlur = remember(context) {
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                context.getSystemService(android.view.WindowManager::class.java)?.isCrossWindowBlurEnabled == true
        }
        val solid = LocalMeloSurface.current.style == MeloSurfaceStyle.SOLID
        PopupWindowEffects(canBlur && !solid && !material && !brutal, HeldBlur) { progress.value }
        val colors = meloMenuColors()
        val scrim = if (material) androidx.compose.ui.graphics.Color.Transparent else menuScrimColor()
        val insets = WindowInsets.safeDrawing
        var overlayOffset by remember { mutableStateOf(Offset.Zero) }
        val plateShape = if (brutal) RoundedCornerShape(`in`.melo.ui.theme.BrutalTokens.Corner) else RoundedCornerShape(20.dp)
        val platePadding = if (material) 0.dp else if (brutal) `in`.melo.ui.theme.BrutalTokens.Border else 8.dp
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
                            enabled = open,
                            onClick = close,
                        ),
                )
                // The held tile, on its plate. Under Google nothing lifts: this is an unseen
                // target over the tile itself, so a tap on the tile still opens it.
                Box(
                    if (material) Modifier
                        .pointerInput(Unit) {}
                        .then(if (onPreviewClick != null) Modifier.clickable(enabled = open) { close(); onPreviewClick() } else Modifier)
                    else Modifier
                        // Neo-Brutalism's panel casts its own hard shadow; a soft one under it would blur it.
                        .then(if (reduceMotion || frost || brutal) Modifier else Modifier.shadow(20.dp, plateShape, clip = false))
                        .pointerInput(Unit) {}
                        .meloPopupPanel(plateShape, frost, colors)
                        .then(if (onPreviewClick != null) Modifier.clickable(enabled = open) { close(); onPreviewClick() } else Modifier)
                        .padding(platePadding),
                ) {
                    if (!material) held.image?.let { image ->
                        Image(image, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                    }
                }
                CompositionLocalProvider(LocalContentColor provides colors.label) {
                    Column(
                        Modifier
                            // Taps between rows land on the panel, not the scrim under it.
                            .pointerInput(Unit) {}
                            .meloPopupPanel(if (material) androidx.compose.material3.MenuDefaults.shape else MeloMenuShape, frost, colors)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = if (brutal) 0.dp else if (material) 8.dp else 6.dp),
                        content = { MenuContent(content) },
                    )
                }
            },
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val margin = 12.dp.roundToPx()
            val gap = 10.dp.roundToPx()
            val pad = platePadding.roundToPx()
            val top = insets.getTop(this) + 8.dp.roundToPx()
            val bottom = height - insets.getBottom(this) - 8.dp.roundToPx()

            val backdrop = measurables[0].measure(Constraints.fixed(width, height))
            val itemBounds = held.bounds.translate(-overlayOffset)
            // The plate at the tile's own size, so at rest the picture is pixel for pixel what
            // was held; anything wider is scaled down just enough to clear the screen edges.
            val plateW = (itemBounds.width.roundToInt() + pad * 2).coerceAtLeast(1)
            val plateH = (itemBounds.height.roundToInt() + pad * 2).coerceAtLeast(1)
            val card = measurables[1].measure(Constraints.fixed(plateW, plateH))
            val liftScale = if (material) 1f else ((width - margin * 2f) / plateW).coerceAtMost(1f)
            val visualW = plateW * liftScale
            val visualH = plateH * liftScale

            val menuWidth = (width - margin * 2).coerceAtMost(HeldMenuWidth.roundToPx()).coerceAtLeast(0)
            // Under Google the tile never climbs, so the menu may cover it when neither side has room.
            val menuMaxHeight = (if (material) bottom - top else bottom - top - visualH.roundToInt() - gap).coerceAtLeast(0)
            val menu = measurables[2].measure(Constraints(minWidth = menuWidth, maxWidth = menuWidth, maxHeight = menuMaxHeight))

            val visualLeft = if (material) itemBounds.center.x - visualW / 2f
                else (itemBounds.center.x - visualW / 2f)
                    .coerceIn(margin.toFloat(), (width - margin - visualW).coerceAtLeast(margin.toFloat()))
            var visualTop = if (material) itemBounds.center.y - visualH / 2f
                else (itemBounds.center.y - visualH / 2f)
                    .coerceIn(top.toFloat(), (bottom - visualH).coerceAtLeast(top.toFloat()))
            val menuBelow: Boolean
            var menuOverTile = false
            when {
                visualTop + visualH + gap + menu.height <= bottom -> menuBelow = true
                visualTop - gap - menu.height >= top -> menuBelow = false
                material -> {
                    menuBelow = true
                    menuOverTile = true
                }
                else -> {
                    menuBelow = true
                    visualTop = (bottom - menu.height - gap - visualH).coerceAtLeast(top.toFloat())
                }
            }
            val visualCenterX = visualLeft + visualW / 2f
            val visualCenterY = visualTop + visualH / 2f
            val alignEnd = visualCenterX > width / 2f
            val menuX = (if (alignEnd) visualLeft + visualW - menuWidth else visualLeft).roundToInt()
                .coerceIn(margin, (width - margin - menuWidth).coerceAtLeast(margin))
            val menuY = when {
                menuOverTile -> (bottom - menu.height).coerceAtLeast(top)
                menuBelow -> (visualTop + visualH + gap).roundToInt()
                else -> (visualTop - gap - menu.height).roundToInt()
            }
            val cardX = (visualCenterX - plateW / 2f).roundToInt()
            val cardY = (visualCenterY - plateH / 2f).roundToInt()
            // How far the plate travels back to sit over what was held.
            val fromDx = itemBounds.center.x - visualCenterX
            val fromDy = itemBounds.center.y - visualCenterY

            layout(width, height) {
                backdrop.place(0, 0)
                card.placeWithLayer(cardX, cardY) {
                    val p = progress.value
                    if (material) {
                        // Unseen: the page's own tile shows through.
                    } else if (reduceMotion) {
                        scaleX = liftScale
                        scaleY = liftScale
                        alpha = p.coerceIn(0f, 1f)
                    } else {
                        val scale = lerp(1f, liftScale, p)
                        scaleX = scale
                        scaleY = scale
                        translationX = lerp(fromDx, 0f, p)
                        translationY = lerp(fromDy, 0f, p)
                        alpha = (p * 3f).coerceIn(0f, 1f)
                    }
                }
                menu.placeWithLayer(menuX, menuY) {
                    val p = progress.value
                    alpha = ((p - 0.1f) / 0.9f).coerceIn(0f, 1f)
                    if (!reduceMotion) {
                        // Grows out of the corner nearest the tile, and travels with it.
                        transformOrigin = TransformOrigin(if (alignEnd) 1f else 0f, if (menuBelow) 0f else 1f)
                        val scale = lerp(if (material) 0.8f else 0.55f, 1f, p)
                        scaleX = scale
                        scaleY = scale
                        translationX = lerp(fromDx, 0f, p)
                        translationY = lerp(fromDy, 0f, p)
                    }
                }
            }
        }
    }
}

/** The held menu's width: wide enough for its longest rows on one line. */
private val HeldMenuWidth = 256.dp

/** How far the page behind a held tile is blurred: further than a button's popover, so the tile stands out. */
private val HeldBlur = 24.dp
