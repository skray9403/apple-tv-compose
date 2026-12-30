package com.appletv.clone

import android.os.Bundle
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.appletv.clone.data.AppOverlay
import com.appletv.clone.data.AppRoute
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.data.AppleTVCatalog
import com.appletv.clone.data.NavTab
import com.appletv.clone.data.SettingsRoute
import com.appletv.clone.ui.components.AppleTVBottomBar
import com.appletv.clone.ui.components.CastToBottomSheet
import com.appletv.clone.ui.components.CinematicArtworkCanvas
import com.appletv.clone.ui.components.SubPageTopBar
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.LocalZoomBoundsRegistry
import com.appletv.clone.ui.motion.ZoomBoundsRegistry
import com.appletv.clone.ui.motion.ZoomTransitionState
import com.appletv.clone.ui.motion.isZoomRoute
import com.appletv.clone.ui.motion.zoomKey
import com.appletv.clone.ui.screens.CastCrewListScreen
import com.appletv.clone.ui.screens.DetailScreen
import com.appletv.clone.ui.screens.DownloadsScreen
import com.appletv.clone.ui.screens.EpisodeDetailScreen
import com.appletv.clone.ui.screens.HomeScreen
import com.appletv.clone.ui.screens.MlsMatchDetailScreen
import com.appletv.clone.ui.screens.MlsScheduleScreen
import com.appletv.clone.ui.screens.MlsScreen
import com.appletv.clone.ui.screens.PersonDetailScreen
import com.appletv.clone.ui.screens.PlayerHudScreen
import com.appletv.clone.ui.screens.SearchCategoryScreen
import com.appletv.clone.ui.screens.SearchScreen
import com.appletv.clone.ui.screens.SeeAllShelfScreen
import com.appletv.clone.ui.screens.SettingsScreen
import com.appletv.clone.ui.screens.TrailersListScreen
import com.appletv.clone.ui.theme.AppleTVDimensions
import com.appletv.clone.ui.theme.AppleTVTheme
import com.appletv.clone.ui.theme.LocalAppleTVColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appState = remember { AppleTVAppState() }
            val zoomRegistry = remember { ZoomBoundsRegistry() }
            CompositionLocalProvider(LocalZoomBoundsRegistry provides zoomRegistry) {
                AppleTVTheme(appearanceMode = appState.appearanceMode) {
                    AppleTVRoot(appState)
                }
            }
        }
    }
}

@Composable
private fun AppleTVRoot(appState: AppleTVAppState) {
    val colors = LocalAppleTVColors.current
    val zoomRegistry = LocalZoomBoundsRegistry.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    // Enforce authentic Apple TV back hierarchy:
    // CastSheet -> Passcode -> Settings Sub-page -> Settings Root -> Player -> RouteStack -> Non-Home Tab -> Apple TV Tab -> Exit
    val canGoBack = appState.showCastSheet ||
        appState.showPasscodeDialog ||
        appState.activeOverlay != AppOverlay.None ||
        appState.routeStack.isNotEmpty() ||
        appState.activeTab != NavTab.APPLE_TV

    BackHandler(enabled = canGoBack) {
        when {
            appState.showCastSheet -> appState.showCastSheet = false
            appState.activeOverlay == AppOverlay.Settings -> appState.closeSettingsOrPop()
            appState.activeOverlay != AppOverlay.None -> appState.activeOverlay = AppOverlay.None
            appState.routeStack.isNotEmpty() -> appState.popRoute()
            appState.activeTab != NavTab.APPLE_TV -> appState.activeTab = NavTab.APPLE_TV
        }
    }

    // Shared overlay animation progress so underlying main app stays live & reveals cleanly during Predictive Back
    val settingsEnter = remember { Animatable(0f) }
    val settingsDrag = remember { Animatable(0f) }
    var settingsDragEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var isClosingSettings by remember { mutableStateOf(false) }

    val playerEnter = remember { Animatable(0f) }
    val playerDrag = remember { Animatable(0f) }
    var playerDragEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var isClosingPlayer by remember { mutableStateOf(false) }

    val isSettingsOpen = appState.activeOverlay == AppOverlay.Settings
    val activePlayer = appState.activeOverlay as? AppOverlay.Player

    fun dismissSettingsAnimated() {
        if (isClosingSettings) return
        isClosingSettings = true
        scope.launch {
            coroutineScope {
                launch { settingsDrag.animateTo(0f, tween(160)) }
                launch { settingsEnter.animateTo(0f, AppleTVMotion.parallaxPushTween()) }
            }
            appState.activeOverlay = AppOverlay.None
            appState.settingsRoute = SettingsRoute.ROOT
            isClosingSettings = false
        }
    }

    fun dismissPlayerAnimated() {
        if (isClosingPlayer) return
        isClosingPlayer = true
        scope.launch {
            coroutineScope {
                launch { playerDrag.animateTo(0f, tween(160)) }
                launch { playerEnter.animateTo(0f, AppleTVMotion.zoomExitTween()) }
            }
            appState.activeOverlay = AppOverlay.None
            isClosingPlayer = false
        }
    }

    LaunchedEffect(isSettingsOpen) {
        if (isSettingsOpen) {
            isClosingSettings = false
            settingsDrag.snapTo(0f)
            settingsEnter.snapTo(0f)
            settingsEnter.animateTo(1f, AppleTVMotion.parallaxPushTween())
        } else {
            settingsDrag.snapTo(0f)
            settingsEnter.snapTo(0f)
        }
    }

    LaunchedEffect(activePlayer != null) {
        if (activePlayer != null) {
            isClosingPlayer = false
            playerDrag.snapTo(0f)
            playerEnter.snapTo(0f)
            playerEnter.animateTo(1f, AppleTVMotion.zoomEnterTween())
        } else {
            playerDrag.snapTo(0f)
            playerEnter.snapTo(0f)
        }
    }

    val overlayCornerMaxPx = with(density) { 28.dp.toPx() }
    val overlayShiftMaxPx = with(density) { 24.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Layer 0: Main App (Tabs + Route Stack + ZoomRouteOverlay + BottomBar)
        // Always stays mounted underneath Settings/Player overlays so Predictive Back reveals it cleanly.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (isSettingsOpen) {
                        val eff = (settingsEnter.value * (1f - settingsDrag.value * 0.65f)).coerceIn(0f, 1f)
                        translationX = -size.width * 0.25f * eff
                    } else if (activePlayer != null) {
                        val eff = (playerEnter.value * (1f - playerDrag.value * 0.55f)).coerceIn(0f, 1f)
                        val s = lerp(1f, 0.96f, eff)
                        scaleX = s
                        scaleY = s
                    }
                }
        ) {
            var containerRootOffset by remember { mutableStateOf(Offset.Zero) }
            var containerSize by remember { mutableStateOf(IntSize.Zero) }

            val topRoute = appState.currentRoute
            val isTopZoomable = topRoute != null && topRoute.isZoomRoute()
            val baseStackSize = if (isTopZoomable) appState.routeStack.size - 1 else appState.routeStack.size
            val baseRoute = if (isTopZoomable) {
                appState.routeStack.getOrNull(appState.routeStack.lastIndex - 1)
            } else {
                topRoute
            }

            val activeZoomProgress = remember { Animatable(0f) }
            val activeDragProgress = remember { Animatable(0f) }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            containerRootOffset = coords.positionInRoot()
                            containerSize = coords.size
                        }
                    }
            ) {
                // Base Tab / Non-Zoomable Stack Screen
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (isTopZoomable) {
                                val eff = (activeZoomProgress.value * (1f - activeDragProgress.value * 0.45f)).coerceIn(0f, 1f)
                                val s = lerp(1f, 0.96f, eff)
                                scaleX = s
                                scaleY = s
                            }
                        }
                ) {
                    AnimatedContent(
                        targetState = Triple(baseStackSize, baseRoute, appState.activeTab),
                        transitionSpec = {
                            when {
                                targetState.first > initialState.first -> ContentTransform(
                                    targetContentEnter = slideInHorizontally(AppleTVMotion.parallaxPushTween()) { it },
                                    initialContentExit = slideOutHorizontally(AppleTVMotion.parallaxPushTween()) { -it / 3 } + fadeOut(tween(220)),
                                    targetContentZIndex = 1f
                                )
                                targetState.first < initialState.first -> ContentTransform(
                                    targetContentEnter = slideInHorizontally(AppleTVMotion.parallaxPushTween()) { -it / 3 } + fadeIn(tween(220)),
                                    initialContentExit = slideOutHorizontally(AppleTVMotion.parallaxPushTween()) { it },
                                    targetContentZIndex = 0f
                                )
                                else -> fadeIn(AppleTVMotion.tabCrossfadeTween()).togetherWith(fadeOut(AppleTVMotion.tabCrossfadeTween()))
                            }
                        },
                        label = "base_nav_transition"
                    ) { (_, route, tab) ->
                        RenderRouteOrTab(
                            route = route,
                            tab = tab,
                            appState = appState,
                            onBack = { appState.popRoute() }
                        )
                    }

                    if (isTopZoomable) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawBehind {
                                    val eff = (activeZoomProgress.value * (1f - activeDragProgress.value * 0.45f)).coerceIn(0f, 1f)
                                    if (eff > 0.005f) {
                                        drawRect(Color.Black.copy(alpha = 0.36f * eff))
                                    }
                                }
                        )
                    }
                }

                // True Source-Card Rect ZoomCard + Fixed Non-Freezing Predictive Back Drag
                if (isTopZoomable && topRoute != null) {
                    key(topRoute) {
                        ZoomRouteOverlay(
                            route = topRoute,
                            appState = appState,
                            zoomRegistry = zoomRegistry,
                            containerRootOffset = containerRootOffset,
                            containerSize = containerSize,
                            zoomProgress = activeZoomProgress,
                            dragProgress = activeDragProgress
                        )
                    }
                }
            }

            AppleTVBottomBar(
                activeTab = appState.activeTab,
                onSelectTab = { newTab ->
                    appState.activeTab = newTab
                    appState.clearRoutes()
                }
            )
        }

        // Scrim over Layer 0 when Settings/Player overlay is open
        if (isSettingsOpen || activePlayer != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val eff = if (isSettingsOpen) {
                            (settingsEnter.value * (1f - settingsDrag.value * 0.65f)).coerceIn(0f, 1f)
                        } else {
                            (playerEnter.value * (1f - playerDrag.value * 0.55f)).coerceIn(0f, 1f)
                        }
                        if (eff > 0.005f) {
                            drawRect(Color.Black.copy(alpha = 0.32f * eff))
                        }
                    }
            )
        }

        // Layer 1: Settings Overlay with live Predictive Back (Root -> dismiss to previous tab)
        if (isSettingsOpen) {
            PredictiveBackHandler(
                enabled = appState.settingsRoute == SettingsRoute.ROOT && !appState.showPasscodeDialog
            ) { backEvents ->
                try {
                    backEvents.collect { event ->
                        if (!isClosingSettings) {
                            settingsDragEdge = event.swipeEdge
                            settingsDrag.snapTo(event.progress.coerceIn(0f, 1f))
                        }
                    }
                    dismissSettingsAnimated()
                } catch (_: CancellationException) {
                    scope.launch {
                        settingsDrag.animateTo(0f, AppleTVMotion.zoomSpring())
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // Pure 1:1 iOS horizontal parallax slide (matching real Apple TV Settings)
                        val enter = settingsEnter.value.coerceIn(0f, 1f)
                        val d = settingsDrag.value.coerceIn(0f, 1f)
                        translationX = size.width * (1f - enter) + d * size.width * 0.65f
                    }
            ) {
                SettingsScreen(
                    appState = appState,
                    onBack = {
                        if (appState.settingsRoute != SettingsRoute.ROOT) {
                            appState.settingsRoute = SettingsRoute.ROOT
                        } else {
                            dismissSettingsAnimated()
                        }
                    }
                )
            }
        }

        // Layer 2: Player Overlay with live Predictive Back shrink/round
        if (activePlayer != null) {
            PredictiveBackHandler(enabled = !appState.showCastSheet) { backEvents ->
                try {
                    backEvents.collect { event ->
                        if (!isClosingPlayer) {
                            playerDragEdge = event.swipeEdge
                            playerDrag.snapTo(event.progress.coerceIn(0f, 1f))
                        }
                    }
                    dismissPlayerAnimated()
                } catch (_: CancellationException) {
                    scope.launch {
                        playerDrag.animateTo(0f, AppleTVMotion.zoomSpring())
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val enter = playerEnter.value.coerceIn(0f, 1f)
                        val d = playerDrag.value.coerceIn(0f, 1f)
                        val sign = if (playerDragEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                        val baseScale = lerp(0.92f, 1f, enter)
                        val dragScale = lerp(1f, 0.86f, d)
                        scaleX = baseScale * dragScale
                        scaleY = baseScale * dragScale
                        translationX = sign * d * overlayShiftMaxPx
                        alpha = enter.coerceIn(0f, 1f)
                        val corner = lerp(0f, overlayCornerMaxPx, d)
                        shape = if (corner > 0.5f) RoundedCornerShape(corner) else RectangleShape
                        clip = corner > 0.5f
                    }
            ) {
                PlayerHudScreen(
                    title = activePlayer.title,
                    episode = activePlayer.episode,
                    appState = appState,
                    onExit = { dismissPlayerAnimated() },
                    onSwitchTitle = { newTitle ->
                        appState.activeOverlay = AppOverlay.Player(newTitle, newTitle.episodes.firstOrNull())
                    }
                )
            }
        }

        if (appState.showCastSheet) {
            CastToBottomSheet(onDismiss = { appState.showCastSheet = false })
        }
    }
}

@Composable
private fun ZoomRouteOverlay(
    route: AppRoute,
    appState: AppleTVAppState,
    zoomRegistry: ZoomBoundsRegistry,
    containerRootOffset: Offset,
    containerSize: IntSize,
    zoomProgress: Animatable<Float, *>,
    dragProgress: Animatable<Float, *>
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val routeKey = route.zoomKey()
    val origin = remember(routeKey) { zoomRegistry.getOrigin(routeKey) }
    var dragEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var isClosing by remember { mutableStateOf(false) }

    fun triggerAnimatedClose() {
        if (isClosing) return
        isClosing = true
        zoomRegistry.transitionState = ZoomTransitionState.Closing
        scope.launch {
            coroutineScope {
                launch { dragProgress.animateTo(0f, tween(180)) }
                launch { zoomProgress.animateTo(0f, AppleTVMotion.zoomExitTween()) }
            }
            zoomRegistry.transitionState = ZoomTransitionState.Closed
            zoomRegistry.activeZoomKey = null
            appState.popRoute()
        }
    }

    LaunchedEffect(route) {
        isClosing = false
        zoomRegistry.activeZoomKey = routeKey
        zoomRegistry.transitionState = ZoomTransitionState.Opening
        dragProgress.snapTo(0f)
        zoomProgress.snapTo(0f)
        zoomProgress.animateTo(1f, AppleTVMotion.zoomSpring())
        if (!isClosing) {
            zoomRegistry.transitionState = ZoomTransitionState.Open
        }
    }

    DisposableEffect(route) {
        onDispose {
            if (zoomRegistry.activeZoomKey == routeKey) {
                zoomRegistry.activeZoomKey = null
                zoomRegistry.transitionState = ZoomTransitionState.Closed
            }
        }
    }

    // IMPORTANT: Keep `enabled` decoupled from `isClosing`, and launch both commit & cancel
    // animations on `scope` (rememberCoroutineScope) so AndroidX cancelling this handler's
    // ephemeral coroutine can NEVER freeze `dragProgress` mid-flight.
    PredictiveBackHandler(
        enabled = !appState.showCastSheet && appState.activeOverlay == AppOverlay.None
    ) { backEvents ->
        try {
            backEvents.collect { event ->
                if (!isClosing) {
                    zoomRegistry.transitionState = ZoomTransitionState.Dragging
                    dragEdge = event.swipeEdge
                    dragProgress.snapTo(event.progress.coerceIn(0f, 1f))
                }
            }
            triggerAnimatedClose()
        } catch (_: CancellationException) {
            scope.launch {
                if (!isClosing) {
                    zoomRegistry.transitionState = ZoomTransitionState.Returning
                    dragProgress.animateTo(0f, AppleTVMotion.zoomSpring())
                    if (!isClosing) {
                        zoomRegistry.transitionState = ZoomTransitionState.Open
                    }
                }
            }
        }
    }

    val edgeZonePx = with(density) { 28.dp.toPx() }
    val dragShiftMaxPx = with(density) { 18.dp.toPx() }
    val dragDropMaxPx = with(density) { 10.dp.toPx() }
    val dragCornerMaxPx = with(density) { AppleTVDimensions.ZoomDragCornerRadius.toPx() }
    val dragElevationMaxPx = with(density) { AppleTVDimensions.ZoomDragElevation.toPx() }
    val topSafeInsetPx = with(density) { AppleTVDimensions.ZoomTopSafeInset.toPx() }
    val bottomSafeInsetPx = with(density) { AppleTVDimensions.ZoomBottomSafeInset.toPx() }
    val fallbackShiftYPx = with(density) { 24.dp.toPx() }
    val fallbackCornerPx = with(density) { 16.dp.toPx() }
    val originCornerPx = with(density) { (origin?.cornerRadius ?: 12.dp).toPx() }
    var detailTopBarScroll by remember(route) { mutableFloatStateOf(0f) }

    Box(modifier = Modifier.fillMaxSize()) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(route) {
                var trackingEdge = false
                var accumDx = 0f
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        trackingEdge = !isClosing && startOffset.x <= edgeZonePx
                        accumDx = 0f
                        if (trackingEdge) {
                            dragEdge = BackEventCompat.EDGE_LEFT
                            zoomRegistry.transitionState = ZoomTransitionState.Dragging
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (trackingEdge) {
                            change.consume()
                            accumDx = (accumDx + dragAmount).coerceAtLeast(0f)
                            val w = containerSize.width.coerceAtLeast(1).toFloat()
                            val p = (accumDx / (w * 0.55f)).coerceIn(0f, 1f)
                            scope.launch { dragProgress.snapTo(p) }
                        }
                    },
                    onDragEnd = {
                        if (trackingEdge) {
                            trackingEdge = false
                            if (dragProgress.value >= 0.28f) {
                                triggerAnimatedClose()
                            } else {
                                zoomRegistry.transitionState = ZoomTransitionState.Returning
                                scope.launch {
                                    dragProgress.animateTo(0f, AppleTVMotion.zoomSpring())
                                    if (!isClosing) {
                                        zoomRegistry.transitionState = ZoomTransitionState.Open
                                    }
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        if (trackingEdge) {
                            trackingEdge = false
                            zoomRegistry.transitionState = ZoomTransitionState.Returning
                            scope.launch {
                                dragProgress.animateTo(0f, AppleTVMotion.zoomSpring())
                                if (!isClosing) {
                                    zoomRegistry.transitionState = ZoomTransitionState.Open
                                }
                            }
                        }
                    }
                )
            }
            .graphicsLayer {
                // Apple TV ZoomBackGesture (Lafb;): DEX EmphasizedDecel drag curve with
                // scale-compensated 28dp rounded corners, elevation shadow, and bottom-bar safe clamp.
                val rawP = zoomProgress.value.coerceIn(0f, 1f)
                val rawD = dragProgress.value.coerceIn(0f, 1f)
                val d = AppleTVMotion.zoomDragProgress(rawD)
                val p = (rawP * lerp(1f, 0.62f, d)).coerceIn(0f, 1f)
                val cw = size.width.coerceAtLeast(1f)
                val ch = size.height.coerceAtLeast(1f)

                val baseScaleX: Float
                val baseScaleY: Float
                val baseTx: Float
                val baseTy: Float
                val baseCorner: Float

                if (origin != null && origin.boundsInRoot.width > 10f && origin.boundsInRoot.height > 10f) {
                    val rel = origin.boundsInRoot.translate(-containerRootOffset)
                    val sx0 = (rel.width / cw).coerceIn(0.22f, 1f)
                    val sy0 = (rel.height / ch).coerceIn(0.16f, 1f)
                    baseScaleX = lerp(sx0, 1f, p)
                    baseScaleY = lerp(sy0, 1f, p)
                    val srcCx = rel.left + rel.width * 0.5f
                    val srcCy = rel.top + rel.height * 0.5f
                    baseTx = lerp(srcCx - cw * 0.5f, 0f, p)
                    baseTy = lerp(srcCy - ch * 0.5f, 0f, p)
                    baseCorner = lerp(originCornerPx, 0f, p)
                } else {
                    baseScaleX = lerp(0.76f, 1f, p)
                    baseScaleY = lerp(0.76f, 1f, p)
                    baseTx = 0f
                    baseTy = lerp(fallbackShiftYPx * 2.2f, 0f, p)
                    baseCorner = lerp(fallbackCornerPx, 0f, p)
                }

                val edgeSign = if (dragEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                scaleX = baseScaleX
                scaleY = baseScaleY
                translationX = baseTx + edgeSign * d * dragShiftMaxPx

                val rawTy = baseTy + d * dragDropMaxPx
                val halfScaledH = ch * baseScaleY * 0.5f
                val minTy = topSafeInsetPx + halfScaledH - ch * 0.5f
                val maxTy = (ch - bottomSafeInsetPx) - halfScaledH - ch * 0.5f
                translationY = if (rawD > 0.01f && !isClosing && minTy <= maxTy) {
                    rawTy.coerceIn(minTy, maxTy)
                } else {
                    rawTy
                }

                val visualScale = minOf(baseScaleX, baseScaleY).coerceAtLeast(0.45f)
                val targetCornerPx = maxOf(baseCorner, lerp(0f, dragCornerMaxPx, d))
                val compensatedCornerPx = targetCornerPx / visualScale
                shape = if (compensatedCornerPx > 0.5f) RoundedCornerShape(compensatedCornerPx) else RectangleShape
                clip = compensatedCornerPx > 0.5f
                shadowElevation = if (compensatedCornerPx > 0.5f) {
                    lerp(0f, dragElevationMaxPx, maxOf(d, (1f - rawP).coerceIn(0f, 1f)))
                } else {
                    0f
                }
            }
    ) {
        if (origin != null) {
            CinematicArtworkCanvas(
                primary = origin.artPrimary,
                secondary = origin.artSecondary,
                highlight = origin.artHighlight,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val effP = (zoomProgress.value.coerceIn(0f, 1f) * lerp(1f, 0.62f, dragProgress.value.coerceIn(0f, 1f))).coerceIn(0f, 1f)
                        alpha = (1f - ((effP - 0.08f) / 0.30f)).coerceIn(0f, 1f)
                    }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val effP = (zoomProgress.value.coerceIn(0f, 1f) * lerp(1f, 0.62f, dragProgress.value.coerceIn(0f, 1f))).coerceIn(0f, 1f)
                    alpha = ((effP - 0.14f) / 0.28f).coerceIn(0f, 1f)
                }
        ) {
            RenderRouteOrTab(
                route = route,
                tab = appState.activeTab,
                appState = appState,
                onBack = { triggerAnimatedClose() },
                hideDetailInlineTopBar = route is AppRoute.ShowDetail,
                onDetailTopBarScroll = { detailTopBarScroll = it }
            )
        }
    }

    // Pinned Detail Top Bar outside scaling card (matches real Apple TV header crossfade)
    if (route is AppRoute.ShowDetail) {
        SubPageTopBar(
            title = route.title.title,
            scrollFraction = detailTopBarScroll,
            showCast = true,
            showDownload = true,
            showShare = true,
            onBack = { triggerAnimatedClose() },
            onCast = { appState.showCastSheet = true },
            onDownload = {
                route.title.episodes.firstOrNull()?.let { appState.addDownload(route.title, it) }
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .graphicsLayer {
                    alpha = AppleTVMotion.zoomHeaderAlpha(zoomProgress.value, dragProgress.value)
                }
        )
    }
    }
}

@Composable
private fun RenderRouteOrTab(
    route: AppRoute?,
    tab: NavTab,
    appState: AppleTVAppState,
    onBack: () -> Unit,
    hideDetailInlineTopBar: Boolean = false,
    onDetailTopBarScroll: (Float) -> Unit = {}
) {
    when (route) {
        is AppRoute.ShowDetail -> DetailScreen(
            title = route.title,
            appState = appState,
            onBack = onBack,
            hideInlineTopBar = hideDetailInlineTopBar,
            onTopBarScrollFractionChanged = onDetailTopBarScroll,
            onSelectRelated = { appState.pushRoute(AppRoute.ShowDetail(it)) },
            onPlayEpisode = { t, ep ->
                appState.activeOverlay = AppOverlay.Player(t, ep ?: t.episodes.firstOrNull())
            },
            onOpenEpisodeDetail = { t, ep ->
                appState.pushRoute(AppRoute.EpisodeDetail(t, ep))
            },
            onOpenTrailers = { heading, t, clips ->
                appState.pushRoute(AppRoute.TrailersList(heading, t, clips))
            },
            onOpenCastCrew = { t ->
                appState.pushRoute(AppRoute.CastCrewList(t))
            },
            onOpenPerson = { member ->
                appState.pushRoute(AppRoute.PersonDetail(member))
            },
            onOpenRelatedAll = { related ->
                appState.pushRoute(AppRoute.SeeAllShelf("Related", related, false))
            }
        )
        is AppRoute.EpisodeDetail -> EpisodeDetailScreen(
            title = route.title,
            episode = route.episode,
            appState = appState,
            onBack = onBack,
            onPlay = { appState.activeOverlay = AppOverlay.Player(route.title, route.episode) }
        )
        is AppRoute.SeeAllShelf -> SeeAllShelfScreen(
            heading = route.heading,
            titles = route.titles,
            isContinueWatching = route.isContinueWatching,
            onBack = onBack,
            onSelectTitle = { appState.pushRoute(AppRoute.ShowDetail(it)) }
        )
        is AppRoute.TrailersList -> TrailersListScreen(
            heading = route.heading,
            title = route.title,
            clips = route.clips,
            onBack = onBack,
            onPlayClip = { appState.activeOverlay = AppOverlay.Player(route.title, null) }
        )
        is AppRoute.CastCrewList -> CastCrewListScreen(
            title = route.title,
            onBack = onBack,
            onSelectPerson = { appState.pushRoute(AppRoute.PersonDetail(it)) }
        )
        is AppRoute.PersonDetail -> PersonDetailScreen(
            person = route.person,
            onBack = onBack,
            onSelectTitle = { appState.pushRoute(AppRoute.ShowDetail(it)) }
        )
        is AppRoute.SearchCategory -> SearchCategoryScreen(
            categoryTitle = route.categoryTitle,
            hero = route.hero,
            items = route.items,
            appState = appState,
            onBack = onBack,
            onSelectTitle = { appState.pushRoute(AppRoute.ShowDetail(it)) },
            onPlayTitle = { t -> appState.activeOverlay = AppOverlay.Player(t, t.episodes.firstOrNull()) }
        )
        AppRoute.MlsSchedule -> MlsScheduleScreen(
            appState = appState,
            onBack = onBack,
            onSelectMatch = { appState.pushRoute(AppRoute.MlsMatchDetail(it)) }
        )
        is AppRoute.MlsMatchDetail -> MlsMatchDetailScreen(
            match = route.match,
            appState = appState,
            onBack = onBack,
            onWatch = {
                val sample = AppleTVCatalog.allTitles[1]
                appState.activeOverlay = AppOverlay.Player(sample, sample.episodes.firstOrNull())
            }
        )
        null -> when (tab) {
            NavTab.APPLE_TV -> HomeScreen(
                appState = appState,
                onSelectTitle = { appState.pushRoute(AppRoute.ShowDetail(it)) },
                onPlayTitle = { t ->
                    appState.activeOverlay = AppOverlay.Player(t, t.episodes.firstOrNull())
                },
                onOpenSeeAll = { heading, list, isCw ->
                    appState.pushRoute(AppRoute.SeeAllShelf(heading, list, isCw))
                },
                onOpenSettings = { appState.openSettings() }
            )
            NavTab.MLS -> MlsScreen(
                appState = appState,
                onWatchMatch = { t ->
                    appState.activeOverlay = AppOverlay.Player(t, t.episodes.firstOrNull())
                },
                onOpenSchedule = { appState.pushRoute(AppRoute.MlsSchedule) },
                onOpenMatchDetail = { match -> appState.pushRoute(AppRoute.MlsMatchDetail(match)) },
                onOpenSettings = { appState.openSettings() }
            )
            NavTab.DOWNLOADS -> DownloadsScreen(
                appState = appState,
                onPlayDownload = { t, ep ->
                    appState.activeOverlay = AppOverlay.Player(t, ep)
                },
                onOpenSettings = { appState.openSettings() }
            )
            NavTab.SEARCH -> SearchScreen(
                onSelectTitle = { appState.pushRoute(AppRoute.ShowDetail(it)) },
                onOpenCategory = { catTitle, hero, list ->
                    appState.pushRoute(AppRoute.SearchCategory(catTitle, hero, list))
                },
                onOpenSettings = { appState.openSettings() }
            )
        }
    }
}
