package com.appletv.clone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.appletv.clone.data.AppOverlay
import com.appletv.clone.data.AppRoute
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.data.AppleTVCatalog
import com.appletv.clone.data.NavTab
import com.appletv.clone.ui.components.AppleTVBottomBar
import com.appletv.clone.ui.components.CastToBottomSheet
import com.appletv.clone.ui.motion.AppleTVMotion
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appState = remember { AppleTVAppState() }
            AppleTVTheme(appearanceMode = appState.appearanceMode) {
                AppleTVRoot(appState)
            }
        }
    }
}

@Composable
private fun AppleTVRoot(appState: AppleTVAppState) {
    val colors = LocalAppleTVColors.current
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
                    Box(modifier = Modifier.weight(1f)) {
                        AnimatedContent(
                            targetState = Triple(appState.routeStack.size, appState.currentRoute, appState.activeTab),
                            transitionSpec = {
                                val isZoomPush = targetState.second is AppRoute.ShowDetail ||
                                    targetState.second is AppRoute.EpisodeDetail ||
                                    targetState.second is AppRoute.MlsMatchDetail ||
                                    targetState.second is AppRoute.SearchCategory
                                val isZoomPop = initialState.second is AppRoute.ShowDetail ||
                                    initialState.second is AppRoute.EpisodeDetail ||
                                    initialState.second is AppRoute.MlsMatchDetail ||
                                    initialState.second is AppRoute.SearchCategory
                                when {
                                    targetState.first > initialState.first && isZoomPush -> ContentTransform(
                                        targetContentEnter = scaleIn(AppleTVMotion.zoomEnterTween(), initialScale = 0.88f) + fadeIn(AppleTVMotion.zoomPageFadeIn()),
                                        initialContentExit = scaleOut(AppleTVMotion.zoomEnterTween(), targetScale = 0.96f) + fadeOut(tween(180)),
                                        targetContentZIndex = 1f
                                    )
                                    targetState.first < initialState.first && isZoomPop -> ContentTransform(
                                        targetContentEnter = scaleIn(AppleTVMotion.zoomExitTween(), initialScale = 0.96f) + fadeIn(tween(200)),
                                        initialContentExit = scaleOut(AppleTVMotion.zoomExitTween(), targetScale = 0.88f) + fadeOut(tween(220)),
                                        targetContentZIndex = 0f
                                    )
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
                            label = "main_nav_transition"
                        ) { (_, route, tab) ->
                            when (route) {
                                is AppRoute.ShowDetail -> DetailScreen(
                                    title = route.title,
                                    appState = appState,
                                    onBack = { appState.popRoute() },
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
                                    onBack = { appState.popRoute() },
                                    onPlay = { appState.activeOverlay = AppOverlay.Player(route.title, route.episode) }
                                )
                                is AppRoute.SeeAllShelf -> SeeAllShelfScreen(
                                    heading = route.heading,
                                    titles = route.titles,
                                    isContinueWatching = route.isContinueWatching,
                                    onBack = { appState.popRoute() },
                                    onSelectTitle = { appState.pushRoute(AppRoute.ShowDetail(it)) }
                                )
                                is AppRoute.TrailersList -> TrailersListScreen(
                                    heading = route.heading,
                                    title = route.title,
                                    clips = route.clips,
                                    onBack = { appState.popRoute() },
                                    onPlayClip = { appState.activeOverlay = AppOverlay.Player(route.title, null) }
                                )
                                is AppRoute.CastCrewList -> CastCrewListScreen(
                                    title = route.title,
                                    onBack = { appState.popRoute() },
                                    onSelectPerson = { appState.pushRoute(AppRoute.PersonDetail(it)) }
                                )
                                is AppRoute.PersonDetail -> PersonDetailScreen(
                                    person = route.person,
                                    onBack = { appState.popRoute() },
                                    onSelectTitle = { appState.pushRoute(AppRoute.ShowDetail(it)) }
                                )
                                is AppRoute.SearchCategory -> SearchCategoryScreen(
                                    categoryTitle = route.categoryTitle,
                                    hero = route.hero,
                                    items = route.items,
                                    appState = appState,
                                    onBack = { appState.popRoute() },
                                    onSelectTitle = { appState.pushRoute(AppRoute.ShowDetail(it)) },
                                    onPlayTitle = { t -> appState.activeOverlay = AppOverlay.Player(t, t.episodes.firstOrNull()) }
                                )
                                AppRoute.MlsSchedule -> MlsScheduleScreen(
                                    appState = appState,
                                    onBack = { appState.popRoute() },
                                    onSelectMatch = { appState.pushRoute(AppRoute.MlsMatchDetail(it)) }
                                )
                                is AppRoute.MlsMatchDetail -> MlsMatchDetailScreen(
                                    match = route.match,
                                    appState = appState,
                                    onBack = { appState.popRoute() },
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
