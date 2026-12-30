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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.appletv.clone.ui.components.AppleTVBottomBar
import com.appletv.clone.ui.components.CastToBottomSheet
import com.appletv.clone.ui.components.CinematicArtworkCanvas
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
    val canGoBack = appState.showCastSheet ||
        appState.showPasscodeDialog ||
        appState.activeOverlay != AppOverlay.None ||
        appState.routeStack.isNotEmpty()

    BackHandler(enabled = canGoBack) {
        when {
            appState.showCastSheet -> appState.showCastSheet = false
            appState.activeOverlay == AppOverlay.Settings -> appState.closeSettingsOrPop()
            appState.activeOverlay != AppOverlay.None -> appState.activeOverlay = AppOverlay.None
            appState.routeStack.isNotEmpty() -> appState.popRoute()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        AnimatedContent(
            targetState = appState.activeOverlay,
            transitionSpec = {
                when {
                    targetState is AppOverlay.Settings && initialState == AppOverlay.None -> ContentTransform(
                        targetContentEnter = slideInHorizontally(AppleTVMotion.parallaxPushTween()) { it },
                        initialContentExit = slideOutHorizontally(AppleTVMotion.parallaxPushTween()) { -it / 3 } + fadeOut(tween(220)),
                        targetContentZIndex = 1f
                    )
                    targetState == AppOverlay.None && initialState is AppOverlay.Settings -> ContentTransform(
                        targetContentEnter = slideInHorizontally(AppleTVMotion.parallaxPushTween()) { -it / 3 } + fadeIn(tween(220)),
                        initialContentExit = slideOutHorizontally(AppleTVMotion.parallaxPushTween()) { it },
                        targetContentZIndex = 0f
                    )
                    targetState is AppOverlay.Player -> ContentTransform(
                        targetContentEnter = scaleIn(AppleTVMotion.zoomEnterTween(), initialScale = 0.92f) + fadeIn(AppleTVMotion.zoomPageFadeIn()),
                        initialContentExit = scaleOut(AppleTVMotion.zoomExitTween(), targetScale = 0.96f) + fadeOut(tween(180)),
                        targetContentZIndex = 2f
                    )
                    initialState is AppOverlay.Player -> ContentTransform(
                        targetContentEnter = scaleIn(AppleTVMotion.zoomExitTween(), initialScale = 0.96f) + fadeIn(tween(200)),
                        initialContentExit = scaleOut(AppleTVMotion.zoomExitTween(), targetScale = 0.92f) + fadeOut(tween(220)),
                        targetContentZIndex = 0f
                    )
                    else -> fadeIn(AppleTVMotion.tabCrossfadeTween()).togetherWith(fadeOut(AppleTVMotion.tabCrossfadeTween()))
                }
            },
            label = "overlay_transition"
        ) { overlay ->
            when (overlay) {
                is AppOverlay.Settings -> {
                    SettingsScreen(
                        appState = appState,
                        onBack = { appState.closeSettingsOrPop() }
                    )
                }
                is AppOverlay.Player -> {
                    PlayerHudScreen(
                        title = overlay.title,
                        episode = overlay.episode,
                        appState = appState,
                        onExit = { appState.activeOverlay = AppOverlay.None },
                        onSwitchTitle = { newTitle ->
                            appState.activeOverlay = AppOverlay.Player(newTitle, newTitle.episodes.firstOrNull())
                        }
                    )
                }
                AppOverlay.None -> {
                    Column(modifier = Modifier.fillMaxSize()) {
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
                            // Layer 0: Underlying Tab or Non-Zoomable Stack Screen (recedes subtly during ZoomCard)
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

                            // Layer 1: True Source-Card Rect ZoomCard + Interactive Predictive Back Drag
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
                }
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

    PredictiveBackHandler(
        enabled = !appState.showCastSheet && appState.activeOverlay == AppOverlay.None && !isClosing
    ) { backEvents ->
        try {
            backEvents.collect { event ->
                zoomRegistry.transitionState = ZoomTransitionState.Dragging
                dragEdge = event.swipeEdge
                dragProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            // User committed the back gesture
            isClosing = true
            zoomRegistry.transitionState = ZoomTransitionState.Closing
            coroutineScope {
                launch { dragProgress.animateTo(0f, tween(180)) }
                launch { zoomProgress.animateTo(0f, AppleTVMotion.zoomExitTween()) }
            }
            zoomRegistry.transitionState = ZoomTransitionState.Closed
            zoomRegistry.activeZoomKey = null
            appState.popRoute()
        } catch (_: CancellationException) {
            // User cancelled the back gesture: spring back to Open
            zoomRegistry.transitionState = ZoomTransitionState.Returning
            dragProgress.animateTo(0f, AppleTVMotion.zoomSpring())
            if (!isClosing) {
                zoomRegistry.transitionState = ZoomTransitionState.Open
            }
        }
    }

    val edgeZonePx = with(density) { 28.dp.toPx() }
    val dragShiftMaxPx = with(density) { 42.dp.toPx() }
    val dragDropMaxPx = with(density) { 12.dp.toPx() }
    val dragCornerMaxPx = with(density) { 28.dp.toPx() }
    val fallbackShiftYPx = with(density) { 24.dp.toPx() }
    val fallbackCornerPx = with(density) { 16.dp.toPx() }
    val originCornerPx = with(density) { (origin?.cornerRadius ?: 12.dp).toPx() }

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
                val p = zoomProgress.value.coerceIn(0f, 1f)
                val d = dragProgress.value.coerceIn(0f, 1f)
                val cw = size.width.coerceAtLeast(1f)
                val ch = size.height.coerceAtLeast(1f)

                val baseScaleX: Float
                val baseScaleY: Float
                val baseTx: Float
                val baseTy: Float
                val baseCorner: Float

                if (origin != null && origin.boundsInRoot.width > 10f && origin.boundsInRoot.height > 10f) {
                    val rel = origin.boundsInRoot.translate(-containerRootOffset)
                    val sx0 = (rel.width / cw).coerceIn(0.18f, 1f)
                    val sy0 = (rel.height / ch).coerceIn(0.12f, 1f)
                    baseScaleX = lerp(sx0, 1f, p)
                    baseScaleY = lerp(sy0, 1f, p)
                    val srcCx = rel.left + rel.width * 0.5f
                    val srcCy = rel.top + rel.height * 0.5f
                    baseTx = lerp(srcCx - cw * 0.5f, 0f, p)
                    baseTy = lerp(srcCy - ch * 0.5f, 0f, p)
                    baseCorner = lerp(originCornerPx, 0f, p)
                } else {
                    baseScaleX = lerp(0.88f, 1f, p)
                    baseScaleY = lerp(0.88f, 1f, p)
                    baseTx = 0f
                    baseTy = lerp(fallbackShiftYPx, 0f, p)
                    baseCorner = lerp(fallbackCornerPx, 0f, p)
                }

                val dragScale = lerp(1f, 0.84f, d)
                val edgeSign = if (dragEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                scaleX = baseScaleX * dragScale
                scaleY = baseScaleY * dragScale
                translationX = baseTx + edgeSign * d * dragShiftMaxPx
                translationY = baseTy + d * dragDropMaxPx

                val cornerPx = maxOf(baseCorner, lerp(0f, dragCornerMaxPx, d))
                shape = if (cornerPx > 0.5f) RoundedCornerShape(cornerPx) else RectangleShape
                clip = cornerPx > 0.5f
            }
    ) {
        // Staged lockup bridge (Lmeb; lockupAlpha 0.07 -> 0.25)
        if (origin != null) {
            CinematicArtworkCanvas(
                primary = origin.artPrimary,
                secondary = origin.artSecondary,
                highlight = origin.artHighlight,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = zoomProgress.value.coerceIn(0f, 1f)
                        alpha = (1f - ((p - 0.07f) / 0.18f)).coerceIn(0f, 1f)
                    }
            )
        }

        // Destination page (Lmeb; pageAlpha 0.15 -> 0.33)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = zoomProgress.value.coerceIn(0f, 1f)
                    alpha = ((p - 0.15f) / 0.18f).coerceIn(0f, 1f)
                }
        ) {
            RenderRouteOrTab(
                route = route,
                tab = appState.activeTab,
                appState = appState,
                onBack = { triggerAnimatedClose() }
            )
        }
    }
}

@Composable
private fun RenderRouteOrTab(
    route: AppRoute?,
    tab: NavTab,
    appState: AppleTVAppState,
    onBack: () -> Unit
) {
    when (route) {
        is AppRoute.ShowDetail -> DetailScreen(
            title = route.title,
            appState = appState,
            onBack = onBack,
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
