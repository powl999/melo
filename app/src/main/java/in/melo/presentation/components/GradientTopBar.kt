/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.presentation.components

import `in`.melo.presentation.brutal.BrutalRowText
import `in`.melo.ui.theme.MeloMotion
import `in`.melo.data.TourTarget
import `in`.melo.presentation.components.onboarding.tourAnchor
import `in`.melo.ui.glass.meloMenuColors
import `in`.melo.ui.glass.meloPopupPanel
import `in`.melo.ui.glass.PopupWindowEffects
import `in`.melo.ui.glass.rememberPopupFrost
import `in`.melo.presentation.icons.MeloIcons
import `in`.melo.presentation.icons.meloPainter
import `in`.melo.ui.theme.MeloAlpha
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.tween

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults.topAppBarColors
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import coil.compose.AsyncImage
import `in`.melo.R
import `in`.melo.data.SpotifyUserProfile
import `in`.melo.ui.theme.GoogleSansRounded
import `in`.melo.ui.theme.MeloStatusBarStyle
import androidx.compose.ui.res.stringResource
import `in`.melo.ui.theme.MeloLayout

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenreGradientTopBar(
    title: String,
    startColor: Color,
    endColor: Color,
    contentColor: Color,
    scrollBehavior: TopAppBarScrollBehavior,
    onNavigationIconClick: () -> Unit,
) {
    val gradientBrush = remember(startColor, endColor) {
        Brush.verticalGradient(colors = listOf(startColor, endColor))
    }

    MeloStatusBarStyle(color = startColor)

    LargeTopAppBar(
        scrollBehavior = scrollBehavior,
        title = {
            Text(
                modifier = Modifier.padding(start = MeloLayout.Space2),
                text = title,
                color = contentColor,
                fontFamily = GoogleSansRounded
            )
        },
        expandedHeight = 160.dp,
        modifier = Modifier.background(brush = gradientBrush),
        navigationIcon = {
            IconButton(
                modifier = Modifier.padding(start = MeloLayout.Space3),
                onClick = onNavigationIconClick,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = contentColor
                )
            ) {
                Icon(
                    imageVector = MeloIcons.ArrowBack,
                    contentDescription = stringResource(R.string.common_back),
                    tint = startColor
                )
            }
        },
        colors = topAppBarColors(
            containerColor = Color.Transparent, // Background is handled by the gradient brush
            scrolledContainerColor = Color.Transparent,
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer, // Or a color that contrasts well with your typical gradient
            navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer // Same as title
        )
    )
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeGradientTopBar(
    onSettingsClick: () -> Unit,
    /** Home's own menu behind the more button; it is given what closes it. */
    menu: (@Composable (close: () -> Unit) -> Unit)? = null,
    onHistoryClick: () -> Unit,
    profileImageUrl: String? = null,
    profileName: String? = null,
    profileHandle: String? = null,
    spotifyConnected: Boolean = false,
    spotifyProfile: SpotifyUserProfile? = null,
    onProfileClick: (() -> Unit)? = null,
    /** 0 to 1 as the page scrolls: the large title shrinks into the bar. */
    titleFold: () -> Float = { 0f },
    transparentContainer: Boolean = false,
    refreshing: Boolean = false,
    pullFraction: () -> Float = { 0f },
    animateLogo: Boolean = true,
    settingsButtonDirect: Boolean = false,
    title: String? = null,
    /** Shows Melo's M as the page title instead of [title], which is then read out by screen readers. */
    markAsTitle: Boolean = false,
    /** Keeps Melo's M beside a written [title] (Home's own pages); other pages show it only while refreshing. */
    markBesideTitle: Boolean = false,
    /** Drawn in the room between the title and the actions capsule (Home's mood chips in landscape). */
    centerContent: (@Composable () -> Unit)? = null,
    /** Neo-Brutalism: the tab this is the band of, whose colour it takes. */
    tab: String? = null,
    /** Neo-Brutalism: what stands under the title inside the band, such as a strip or a search field. */
    below: (@Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    var menuExpanded by remember { mutableStateOf(false) }
    var dialSettingsExpanded by remember { mutableStateOf(false) }
    val statusBarInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    MeloStatusBarStyle(color = colors.background)
    if (`in`.melo.ui.theme.isMaterialDesign()) {
        `in`.melo.presentation.material.GoogleTabBar(
            title = title.orEmpty(),
            // The M stays beside Home's name; on other tabs it only appears to show a refresh.
            mark = if (markAsTitle || markBesideTitle || refreshing || pullFraction() > 0f) ({
                MeloMark(refreshing, pullFraction, animateLogo, height = 24.dp)
            }) else null,
            center = centerContent,
        ) {
            if (!`in`.melo.BuildConfig.IS_TV) TogetherTopButton()
            HistoryOrUpdateButton(onHistoryClick)
            Box(Modifier.tourAnchor(TourTarget.HOME_MENU)) {
                BarButton(onClick = {
                    if (settingsButtonDirect || menu == null) onSettingsClick() else dialSettingsExpanded = true
                }) {
                    if (settingsButtonDirect || menu == null) {
                        Icon(meloPainter(R.drawable.rounded_settings_24), stringResource(R.string.common_settings))
                    } else Icon(MeloIcons.MoreVert, stringResource(R.string.player_cd_more_options))
                }
            }
            if (onProfileClick != null) Box(Modifier.tourAnchor(TourTarget.PROFILE)) {
                MeloProfileAccountButton(
                    profileImageUrl = profileImageUrl, profileName = profileName, profileHandle = profileHandle,
                    spotifyConnected = spotifyConnected, spotifyProfile = spotifyProfile,
                    onProfileClick = onProfileClick, onSettingsClick = onSettingsClick,
                )
            }
        }
        if (dialSettingsExpanded && menu != null) HomeMenuOverlay(onDismiss = { dialSettingsExpanded = false }) { menu { dialSettingsExpanded = false } }
        return
    }
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalTabBand(
            title = title.orEmpty(), accent = `in`.melo.presentation.brutal.brutalTabColor(tab), showTitle = !markAsTitle,
            mark = { MeloMark(refreshing, pullFraction, animateLogo, height = 38.dp) }, center = centerContent, below = below,
            actions = {
                if (!`in`.melo.BuildConfig.IS_TV) TogetherTopButton()
                HistoryOrUpdateButton(onHistoryClick)
                val direct = settingsButtonDirect || menu == null
                Box(Modifier.tourAnchor(TourTarget.HOME_MENU)) {
                    BarButton(onClick = { if (direct) onSettingsClick() else dialSettingsExpanded = true }) {
                        if (direct) Icon(meloPainter(R.drawable.rounded_settings_24), stringResource(R.string.common_settings))
                        else Icon(MeloIcons.MoreVert, stringResource(R.string.player_cd_more_options))
                    }
                    if (!direct && menu != null) `in`.melo.ui.glass.MeloMenuPopover(
                        expanded = dialSettingsExpanded, onDismiss = { dialSettingsExpanded = false }, width = HomePanelWidth,
                    ) {
                        menu { dialSettingsExpanded = false }
                    }
                }
                if (onProfileClick != null) Box(Modifier.tourAnchor(TourTarget.PROFILE)) {
                    MeloProfileAccountButton(
                        profileImageUrl = profileImageUrl, profileName = profileName, profileHandle = profileHandle,
                        spotifyConnected = spotifyConnected, spotifyProfile = spotifyProfile,
                        onProfileClick = onProfileClick, onSettingsClick = onSettingsClick,
                    )
                }
            },
        )
        return
    }
    // Where the title ends and how wide the capsule is, so [centerContent] fills the room between.
    var barStartPx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var titleEndPx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var capsuleWidthPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    Box(
        Modifier.fillMaxWidth().then(
            if (centerContent != null) Modifier.onGloballyPositioned { barStartPx = it.positionInRoot().x }
            else Modifier
        )
    ) {
        val topBarContainerColor = if (transparentContainer) Color.Transparent else colors.background
        TopAppBar(
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    // The title and its mark shrink into the bar together as the page scrolls.
                    modifier = Modifier.widthIn(
                        max = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp - 222)
                            .coerceAtLeast(120).dp,
                    ).graphicsLayer {
                        val s = 1f - 0.22f * titleFold().coerceIn(0f, 1f)
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }.then(
                        if (centerContent != null) Modifier.onGloballyPositioned { titleEndPx = it.boundsInRoot().right }
                        else Modifier
                    ),
                ) {
                    if (title != null) {
                        // A large page title, as every tab has; the logo only appears to show a refresh.
                        // A new page's name rises in as the old one lifts away.
                        androidx.compose.animation.AnimatedContent(
                            targetState = title.takeUnless { markAsTitle },
                            transitionSpec = {
                                (fadeIn(tween(MeloMotion.Standard, delayMillis = 60)) +
                                    androidx.compose.animation.slideInVertically(tween(MeloMotion.Emphasised)) { it / 3 }) togetherWith
                                    (androidx.compose.animation.fadeOut(tween(MeloMotion.Fast)) +
                                        androidx.compose.animation.slideOutVertically(tween(MeloMotion.Standard)) { -it / 3 }) using
                                    androidx.compose.animation.SizeTransform(clip = false) { _, _ -> tween(MeloMotion.Emphasised) }
                            },
                            label = "homePageTitle",
                            modifier = Modifier.weight(1f, fill = false),
                        ) { shown ->
                            if (shown == null) {
                                MeloMark(refreshing, pullFraction, animateLogo, height = 38.dp, contentDescription = title)
                            } else {
                                // A long name ("Downloaded") shrinks to fit beside the actions capsule
                                // instead of running underneath it.
                                var fit by remember(shown) { androidx.compose.runtime.mutableFloatStateOf(1f) }
                                val base = MaterialTheme.typography.headlineLarge
                                Text(
                                    text = shown,
                                    style = base.copy(
                                        fontSize = base.fontSize * fit,
                                        lineHeight = base.lineHeight * fit,
                                    ),
                                    fontWeight = if (`in`.melo.ui.theme.isMaterialDesign()) FontWeight.Normal else FontWeight.Bold,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    onTextLayout = { if (it.hasVisualOverflow && fit > 0.55f) fit *= 0.93f },
                                    modifier = Modifier.semantics { heading() },
                                )
                            }
                        }
                        // Beside a written title the M stays on Home's pages; elsewhere it only appears while refreshing.
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !markAsTitle && (markBesideTitle || refreshing || pullFraction() > 0f),
                            enter = fadeIn(tween(MeloMotion.Standard, delayMillis = 60)) + androidx.compose.animation.expandHorizontally(tween(MeloMotion.Emphasised)),
                            exit = androidx.compose.animation.fadeOut(tween(MeloMotion.Fast)) + androidx.compose.animation.shrinkHorizontally(tween(MeloMotion.Emphasised)),
                        ) {
                            MeloMark(refreshing, pullFraction, animateLogo, height = 30.dp)
                        }
                    } else {
                        MeloMark(refreshing, pullFraction, animateLogo, height = 34.dp)
                        MeloWordmark()
                    }
                }
            },
            // The actions are drawn in the Box overlay below so their bounds don't participate in
            // the title's layout and opening a panel can never change the app-bar measurement.
            actions = { Spacer(Modifier.width(0.dp)) },
            colors = topAppBarColors(
                containerColor = topBarContainerColor,
                scrolledContainerColor = topBarContainerColor,
            ),
        )
        if (centerContent != null && titleEndPx > 0f && capsuleWidthPx > 0) {
            val density = androidx.compose.ui.platform.LocalDensity.current
            val start by androidx.compose.animation.core.animateDpAsState(
                with(density) { (titleEndPx - barStartPx).coerceAtLeast(0f).toDp() } + 8.dp,
                label = "centerContentStart",
            )
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(y = statusBarInset / 2)
                    .fillMaxWidth()
                    .padding(start = start, end = with(density) { capsuleWidthPx.toDp() } + 8.dp),
            ) { centerContent() }
        }
        MeloTopActionsCapsule(
            plainUnderMaterial = true,
            modifier = Modifier.align(Alignment.CenterEnd).offset(y = statusBarInset / 2).zIndex(1f)
                .then(if (centerContent != null) Modifier.onSizeChanged { capsuleWidthPx = it.width } else Modifier)
                .padding(end = 16.dp),
        ) {
            // While a newer Melo is waiting, its arrow takes the history button's place and brings
            // the update back up; history is still a tap away on the speed dial.
            if (!`in`.melo.BuildConfig.IS_TV) TogetherTopButton()
            HistoryOrUpdateButton(onHistoryClick)
            Box(Modifier.tourAnchor(TourTarget.HOME_MENU)) {
                `in`.melo.presentation.components.MeloRowIconButton(
                    onClick = {
                        if (settingsButtonDirect) onSettingsClick()
                        else if (menu != null) dialSettingsExpanded = true
                        else menuExpanded = true
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    if (settingsButtonDirect) {
                        Icon(meloPainter(R.drawable.rounded_settings_24), stringResource(R.string.common_settings))
                    } else {
                        Icon(MeloIcons.MoreVert, stringResource(R.string.player_cd_more_options))
                    }
                }
                if (menu != null && !settingsButtonDirect && !`in`.melo.ui.theme.isMaterialDesign()) {
                    // The home settings grow out of this button, like every other Melo menu, and
                    // shrink back into it on close or a back swipe.
                    `in`.melo.ui.glass.MeloMenuPopover(
                        expanded = dialSettingsExpanded,
                        onDismiss = { dialSettingsExpanded = false },
                        width = HomePanelWidth,
                    ) {
                        menu { dialSettingsExpanded = false }
                    }
                }
                if (menu == null && !settingsButtonDirect) {
                    MeloMenu(expanded = menuExpanded, onDismiss = { menuExpanded = false }) {
                        MeloMenuItem(
                            label = stringResource(R.string.common_settings),
                            icon = { Icon(meloPainter(R.drawable.rounded_settings_24), contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onSettingsClick()
                            },
                        )
                    }
                }
            }
            if (onProfileClick != null) Box(Modifier.tourAnchor(TourTarget.PROFILE)) {
                MeloProfileAccountButton(
                    profileImageUrl = profileImageUrl,
                    profileName = profileName,
                    profileHandle = profileHandle,
                    spotifyConnected = spotifyConnected,
                    spotifyProfile = spotifyProfile,
                    onProfileClick = onProfileClick,
                    onSettingsClick = onSettingsClick,
                )
            }
        }
    }
}

/** A button of a tab's top bar: on a tonal disc under Google, bare in the capsule elsewhere. */
@Composable
private fun BarButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    if (`in`.melo.ui.theme.isMaterialDesign()) `in`.melo.presentation.material.GoogleIconButton(onClick, content = content)
    else `in`.melo.presentation.components.MeloRowIconButton(onClick = onClick, modifier = Modifier.size(48.dp), content = content)
}

/** History, or the waiting update's arrow while there is one. */
@Composable
private fun HistoryOrUpdateButton(onHistoryClick: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val updater = remember(context) { `in`.melo.update.AppUpdater.get(context) }
    val pendingUpdate by updater.pendingRelease.collectAsState()
    androidx.compose.animation.Crossfade(pendingUpdate != null, Modifier.tourAnchor(TourTarget.HISTORY), label = "historyOrUpdate") { update ->
        if (update) BarButton(onClick = { updater.reopen() }) {
            Icon(MeloIcons.Downloaded, stringResource(R.string.update_available), tint = MaterialTheme.colorScheme.primary)
        } else BarButton(onClick = onHistoryClick) {
            Icon(MeloIcons.History, stringResource(R.string.history_title))
        }
    }
}

@Composable
fun MeloTopActionsCapsule(
    modifier: Modifier = Modifier,
    /** A top app bar's actions: under Google they are plain icon buttons, with no capsule behind. */
    plainUnderMaterial: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    `in`.melo.sharedui.theme.PageChromeTheme {
        Row(
            modifier = if (plainUnderMaterial && (`in`.melo.ui.theme.isMaterialDesign() || `in`.melo.ui.theme.isBrutalDesign())) modifier else modifier.meloPageGlass(CircleShape),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
fun MeloProfileAccountButton(
    profileImageUrl: String?,
    profileName: String? = null,
    profileHandle: String? = null,
    spotifyConnected: Boolean = false,
    spotifyProfile: SpotifyUserProfile? = null,
    onProfileClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    var accountMenuExpanded by remember { mutableStateOf(false) }
    val accountAvatarUrl = profileImageUrl?.takeIf(String::isNotBlank) ?: spotifyProfile?.imageUrl
    val material = `in`.melo.ui.theme.isMaterialDesign()
    Box {
    if (material) `in`.melo.presentation.material.GoogleIconButton(
        onClick = { accountMenuExpanded = true },
        colors = `in`.melo.presentation.material.googlePageControls().copy(
            container = MaterialTheme.colorScheme.primaryContainer, content = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        if (!accountAvatarUrl.isNullOrBlank()) AsyncImage(
            model = accountAvatarUrl,
            contentDescription = stringResource(R.string.settings_accounts_title),
            modifier = Modifier.size(`in`.melo.presentation.material.GoogleTokens.BarButton).clip(CircleShape),
            contentScale = ContentScale.Crop,
        ) else Icon(MeloIcons.Person, stringResource(R.string.settings_accounts_title))
    } else `in`.melo.presentation.components.MeloRowIconButton(onClick = { accountMenuExpanded = true }, modifier = Modifier.size(48.dp)) {
        if (!accountAvatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = accountAvatarUrl,
                contentDescription = stringResource(R.string.settings_accounts_title),
                modifier = Modifier.size(34.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                MeloIcons.AccountCircle,
                contentDescription = stringResource(R.string.settings_accounts_title),
                modifier = Modifier.size(26.dp),
            )
        }
    }
    if (!material) {
        // The accounts card grows out of the avatar and shrinks back into it.
        `in`.melo.ui.glass.MeloMenuPopover(
            expanded = accountMenuExpanded,
            onDismiss = { accountMenuExpanded = false },
            fillWidth = true,
        ) {
            HomeAccountPanel(
                profileName = profileName,
                profileHandle = profileHandle,
                profileImageUrl = profileImageUrl,
                spotifyConnected = spotifyConnected,
                spotifyProfile = spotifyProfile,
                onManageAccountsClick = {
                    accountMenuExpanded = false
                    onProfileClick()
                },
                onSettingsClick = {
                    accountMenuExpanded = false
                    onSettingsClick()
                },
            )
        }
    }
    if (material) {
        MaterialAccountMenu(
            expanded = accountMenuExpanded,
            profileName = profileName,
            profileHandle = profileHandle,
            profileImageUrl = profileImageUrl,
            spotifyConnected = spotifyConnected,
            spotifyProfile = spotifyProfile,
            onDismiss = { accountMenuExpanded = false },
            onManageAccountsClick = {
                accountMenuExpanded = false
                onProfileClick()
            },
            onSettingsClick = {
                accountMenuExpanded = false
                onSettingsClick()
            },
        )
    }
    }
}

@Composable
private fun HomeMenuOverlay(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val frost = rememberPopupFrost()
        PopupWindowEffects(frost, 14.dp)
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val navigationInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val panelTop = statusInset + 8.dp
            val availableHeight = maxHeight - panelTop - navigationInset - 16.dp
            // Let the home-dial controls use the screen below the system bars so the whole menu
            // fits without scrolling on normal phone layouts. Keep the scroll fallback for short windows.
            val panelMaxHeight = availableHeight.coerceAtLeast(220.dp)
            val panelWidth = minOf(maxWidth * 0.72f, maxWidth - 32.dp, 288.dp)
            val material = `in`.melo.ui.theme.isMaterialDesign()
            val shape = if (material) MaterialTheme.shapes.large else MeloLayout.PanelShape
            val noRipple = remember { MutableInteractionSource() }
            Box(
                Modifier.matchParentSize()
                    .background(if (material) Color.Transparent else `in`.melo.ui.glass.menuScrimColor())
                    .clickable(interactionSource = noRipple, indication = null, onClick = onDismiss),
            )
            AnimatedVisibility(
                visible = true,
                enter = fadeIn(tween(MeloMotion.Fast)) + scaleIn(
                    animationSpec = tween(MeloMotion.Fast),
                    initialScale = 0.96f,
                    transformOrigin = TransformOrigin(1f, 0f),
                ),
                modifier = Modifier.align(Alignment.TopEnd).zIndex(2f),
            ) {
                Surface(
                    modifier = Modifier.padding(top = panelTop, end = 16.dp)
                        .width(panelWidth)
                        .heightIn(max = panelMaxHeight)
                        .then(
                            if (material) Modifier
                                .shadow(3.dp, shape, clip = false)
                                .clip(shape)
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                            else Modifier.meloPopupPanel(shape, frost)
                        ),
                    shape = shape,
                    color = Color.Transparent,
                    contentColor = meloMenuColors().label,
                ) {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(
                                colors.onSurface.copy(alpha = if (LocalSurfaceGradients.current) 0.025f else 0f),
                                Color.Transparent,
                            )))
                            .verticalScroll(rememberScrollState())
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                    ) {
                        content()
                    }
                }
            }
        }
    }
}

/** The width of the home settings card grown out of the more button. */
private val HomePanelWidth = 288.dp

/** The accounts card: the two services, then Manage accounts and Settings, as one iOS menu. */
@Composable
private fun HomeAccountPanel(
    profileName: String?,
    profileHandle: String?,
    profileImageUrl: String?,
    spotifyConnected: Boolean,
    spotifyProfile: SpotifyUserProfile?,
    onManageAccountsClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val brutal = `in`.melo.ui.theme.isBrutalDesign()
    Column(Modifier.fillMaxWidth()) {
        if (brutal) `in`.melo.presentation.brutal.BrutalGroupStrip(stringResource(R.string.settings_accounts_title))
        else Text(
            text = stringResource(R.string.settings_accounts_title),
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp)
                .semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        // One row shape for the accounts and the actions alike, as an iOS menu:
        // the same height, the same leading slot and the same text inset.
        AccountMenuRow(
            title = stringResource(R.string.search_source_youtube),
            detail = profileName?.let { name ->
                val handle = profileHandle?.takeIf(String::isNotBlank)
                if (handle == null) name else "$name · $handle"
            } ?: stringResource(if (profileName != null) R.string.home_account_connected else R.string.home_account_not_connected),
            leading = { AccountServiceMark(profileImageUrl.takeIf { profileName != null }, R.drawable.ic_source_youtube_music) },
            onClick = onManageAccountsClick,
        )
        AccountMenuRow(
            title = stringResource(R.string.search_source_spotify),
            detail = spotifyProfile?.displayName?.takeIf(String::isNotBlank)
                ?: stringResource(if (spotifyConnected) R.string.home_account_connected else R.string.home_account_not_connected),
            leading = { AccountServiceMark(spotifyProfile?.imageUrl.takeIf { spotifyConnected }, R.drawable.ic_source_spotify) },
            onClick = onManageAccountsClick,
        )
        if (brutal) MeloMenuDivider()
        else HorizontalDivider(
            Modifier.padding(start = 20.dp, end = 20.dp, top = MeloLayout.Space1, bottom = MeloLayout.Space1),
            color = colors.onSurface.copy(alpha = MeloAlpha.Divider),
        )
        AccountMenuRow(
            title = stringResource(R.string.home_account_manage),
            leading = { Icon(MeloIcons.AccountCircle, contentDescription = null, modifier = Modifier.size(24.dp)) },
            onClick = onManageAccountsClick,
        )
        AccountMenuRow(
            title = stringResource(R.string.common_settings),
            leading = { Icon(meloPainter(R.drawable.rounded_settings_24), contentDescription = null, modifier = Modifier.size(24.dp)) },
            onClick = onSettingsClick,
        )
    }
}

/**
 * Google's account menu: Material 3's dropdown hung off the avatar, with the same rows as Melo's
 * panel (the two services, then Manage accounts and Settings).
 */
@Composable
private fun MaterialAccountMenu(
    expanded: Boolean,
    profileName: String?,
    profileHandle: String?,
    profileImageUrl: String?,
    spotifyConnected: Boolean,
    spotifyProfile: SpotifyUserProfile?,
    onDismiss: () -> Unit,
    onManageAccountsClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    androidx.compose.material3.DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = androidx.compose.material3.MenuDefaults.shape,
        containerColor = androidx.compose.material3.MenuDefaults.containerColor,
        modifier = Modifier.widthIn(min = 260.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_accounts_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
        )
        val youTubeDetail = profileName?.let { name ->
            val handle = profileHandle?.takeIf(String::isNotBlank)
            if (handle == null) name else "$name · $handle"
        } ?: stringResource(if (profileName != null) R.string.home_account_connected else R.string.home_account_not_connected)
        MaterialAccountMenuItem(
            title = stringResource(R.string.search_source_youtube),
            detail = youTubeDetail,
            leading = { AccountServiceMark(profileImageUrl.takeIf { profileName != null }, R.drawable.ic_source_youtube_music) },
            onClick = onManageAccountsClick,
        )
        MaterialAccountMenuItem(
            title = stringResource(R.string.search_source_spotify),
            detail = spotifyProfile?.displayName?.takeIf(String::isNotBlank)
                ?: stringResource(if (spotifyConnected) R.string.home_account_connected else R.string.home_account_not_connected),
            leading = { AccountServiceMark(spotifyProfile?.imageUrl.takeIf { spotifyConnected }, R.drawable.ic_source_spotify) },
            onClick = onManageAccountsClick,
        )
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        MaterialAccountMenuItem(
            title = stringResource(R.string.home_account_manage),
            leading = { Icon(MeloIcons.AccountCircle, contentDescription = null) },
            onClick = onManageAccountsClick,
        )
        MaterialAccountMenuItem(
            title = stringResource(R.string.common_settings),
            leading = { Icon(meloPainter(R.drawable.rounded_settings_24), contentDescription = null) },
            onClick = onSettingsClick,
        )
    }
}

@Composable
private fun MaterialAccountMenuItem(title: String, leading: @Composable () -> Unit, onClick: () -> Unit, detail: String? = null) {
    androidx.compose.material3.DropdownMenuItem(
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                if (detail != null) Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        },
        leadingIcon = { Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { leading() } },
        onClick = onClick,
        modifier = Modifier.heightIn(min = if (detail != null) 56.dp else 48.dp),
    )
}

/**
 * A row of the account menu: a [leading] mark in a 32dp slot, the title, and a quieter
 * [detail] under it when there is one. Every row is the same height whatever it holds.
 */
@Composable
private fun AccountMenuRow(title: String, leading: @Composable () -> Unit, onClick: () -> Unit, detail: String? = null) {
    if (`in`.melo.ui.theme.isBrutalDesign()) {
        `in`.melo.presentation.brutal.BrutalRow(onClick = onClick, minHeight = 54.dp, startPadding = 14.dp, endPadding = 14.dp, ruleOver = false) {
            Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { leading() }
            BrutalRowText(title, detail)
        }
        return
    }
    Row(
        Modifier.fillMaxWidth().height(56.dp).clickable(onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { leading() }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            if (detail != null) Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** The account's picture when it has one, else the service's own mark, both 32dp round. */
@Composable
private fun AccountServiceMark(imageUrl: String?, serviceIcon: Int) {
    if (!imageUrl.isNullOrBlank()) {
        AsyncImage(
            model = imageUrl,
            contentDescription = null,
            modifier = Modifier.size(32.dp).clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
    } else {
        Icon(meloPainter(serviceIcon), null, modifier = Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Melo Together's door in the top bar: two people, with a green dot while this phone is in a room.
 */
@Composable
private fun TogetherTopButton() {
    val room by `in`.melo.together.Together.state.collectAsState()
    BarButton(onClick = `in`.melo.presentation.screens.TogetherUi::show) {
        Box {
            Icon(meloPainter(R.drawable.rounded_group_24), stringResource(R.string.together_title))
            if (room.inRoom) Box(
                Modifier.align(Alignment.TopEnd).size(9.dp)
                    .background(`in`.melo.ui.theme.meloPositiveColor, androidx.compose.foundation.shape.CircleShape),
            )
        }
    }
}
