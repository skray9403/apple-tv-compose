package com.appletv.clone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.data.NavTab
import com.appletv.clone.ui.components.AppleTVBottomBar
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.screens.DetailScreen
import com.appletv.clone.ui.screens.DownloadsScreen
import com.appletv.clone.ui.screens.HomeScreen
import com.appletv.clone.ui.screens.MlsScreen
import com.appletv.clone.ui.screens.PlayerHudScreen
import com.appletv.clone.ui.screens.SearchScreen
import com.appletv.clone.ui.screens.SettingsScreen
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

    BackHandler(enabled = appState.activeOverlay != AppOverlay.None || appState.selectedDetail != null) {
        when {
            appState.activeOverlay != AppOverlay.None -> appState.activeOverlay = AppOverlay.None
            appState.selectedDetail != null -> appState.selectedDetail = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Full-screen Overlays (Settings & Player HUD hide Bottom Bar)
        when (val overlay = appState.activeOverlay) {
            is AppOverlay.Settings -> {
                SettingsScreen(
                    appState = appState,
                    onBack = { appState.activeOverlay = AppOverlay.None }
                )
            }
            is AppOverlay.Player -> {
                PlayerHudScreen(
                    title = overlay.title,
                    episode = overlay.episode,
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
                            targetState = appState.selectedDetail to appState.activeTab,
                            transitionSpec = {
                                if (targetState.first != null && initialState.first == null) {
                                    (slideInHorizontally(AppleTVMotion.mediumLowSpring()) { it / 5 } + fadeIn(AppleTVMotion.standardTween()))
                                        .togetherWith(fadeOut(AppleTVMotion.quickTween()))
                                } else if (targetState.first == null && initialState.first != null) {
                                    fadeIn(AppleTVMotion.quickTween())
                                        .togetherWith(slideOutHorizontally(AppleTVMotion.mediumLowSpring()) { it / 5 } + fadeOut(AppleTVMotion.quickTween()))
                                } else {
                                    fadeIn(AppleTVMotion.quickTween()).togetherWith(fadeOut(AppleTVMotion.quickTween()))
                                }
                            },
                            label = "main_nav_transition"
                        ) { (detail, tab) ->
                            if (detail != null) {
                                DetailScreen(
                                    title = detail,
                                    appState = appState,
                                    onBack = { appState.selectedDetail = null },
                                    onSelectRelated = { appState.selectedDetail = it },
                                    onPlayEpisode = { t, ep ->
                                        appState.activeOverlay = AppOverlay.Player(t, ep ?: t.episodes.firstOrNull())
                                    }
                                )
                            } else {
                                when (tab) {
                                    NavTab.APPLE_TV -> HomeScreen(
                                        appState = appState,
                                        onSelectTitle = { appState.selectedDetail = it },
                                        onPlayTitle = { t ->
                                            appState.activeOverlay = AppOverlay.Player(t, t.episodes.firstOrNull())
                                        },
                                        onOpenSettings = { appState.activeOverlay = AppOverlay.Settings }
                                    )
                                    NavTab.MLS -> MlsScreen(
                                        appState = appState,
                                        onWatchMatch = { t ->
                                            appState.activeOverlay = AppOverlay.Player(t, t.episodes.firstOrNull())
                                        },
                                        onOpenSettings = { appState.activeOverlay = AppOverlay.Settings }
                                    )
                                    NavTab.DOWNLOADS -> DownloadsScreen(
                                        appState = appState,
                                        onPlayDownload = { t, ep ->
                                            appState.activeOverlay = AppOverlay.Player(t, ep)
                                        },
                                        onOpenSettings = { appState.activeOverlay = AppOverlay.Settings }
                                    )
                                    NavTab.SEARCH -> SearchScreen(
                                        onSelectTitle = { appState.selectedDetail = it },
                                        onOpenSettings = { appState.activeOverlay = AppOverlay.Settings }
                                    )
                                }
                            }
                        }
                    }

                    // Persistent 4-tab Bottom Bar (stays visible on Show Detail, matches live Apple TV v3.2.0)
                    AppleTVBottomBar(
                        activeTab = appState.activeTab,
                        onSelectTab = { newTab ->
                            appState.activeTab = newTab
                            appState.selectedDetail = null
                        }
                    )
                }
            }
        }
    }
}
