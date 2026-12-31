package com.appletv.clone.ui.screens

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.appletv.clone.R
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.data.SettingsRoute
import com.appletv.clone.ui.components.SubPageTopBar
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.theme.AppleTVDimensions
import com.appletv.clone.ui.theme.AppleTVRadii
import com.appletv.clone.ui.theme.LocalAppleTVColors
import com.appletv.clone.ui.theme.SFProRoundedFamily
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    appState: AppleTVAppState,
    onBack: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val isSubPage = appState.settingsRoute != SettingsRoute.ROOT

    val subEnterProgress = remember { Animatable(0f) }
    val subDragProgress = remember { Animatable(0f) }
    var subDragEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var isClosingSub by remember { mutableStateOf(false) }

    fun closeSubPageAnimated() {
        if (isClosingSub) return
        isClosingSub = true
        scope.launch {
            subEnterProgress.animateTo(0f, AppleTVMotion.parallaxPushTween())
            subDragProgress.snapTo(0f)
            appState.settingsRoute = SettingsRoute.ROOT
            isClosingSub = false
        }
    }

    LaunchedEffect(appState.settingsRoute) {
        if (appState.settingsRoute != SettingsRoute.ROOT) {
            isClosingSub = false
            subDragProgress.snapTo(0f)
            subEnterProgress.snapTo(0f)
            subEnterProgress.animateTo(1f, AppleTVMotion.parallaxPushTween())
        } else {
            subDragProgress.snapTo(0f)
            subEnterProgress.snapTo(0f)
        }
    }

    PredictiveBackHandler(enabled = isSubPage && !appState.showPasscodeDialog) { backEvents ->
        try {
            backEvents.collect { event ->
                if (!isClosingSub) {
                    subDragEdge = event.swipeEdge
                    subDragProgress.snapTo(event.progress.coerceIn(0f, 1f))
                }
            }
            if (!isClosingSub) {
                isClosingSub = true
                scope.launch {
                    subEnterProgress.animateTo(0f, tween(220))
                    subDragProgress.snapTo(0f)
                    appState.settingsRoute = SettingsRoute.ROOT
                    isClosingSub = false
                }
            }
        } catch (_: CancellationException) {
            scope.launch {
                subDragProgress.animateTo(0f, AppleTVMotion.zoomSpring())
            }
        }
    }

    val cornerMaxPx = with(density) { 24.dp.toPx() }
    val subShiftMaxPx = with(density) { 28.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Layer 0: Settings Root (stays mounted underneath sub-pages with parallax recede)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (isSubPage) {
                        val eff = (subEnterProgress.value * (1f - subDragProgress.value * 0.65f)).coerceIn(0f, 1f)
                        translationX = -size.width * 0.25f * eff
                    }
                }
        ) {
            SettingsRootList(
                appState = appState,
                onBack = onBack,
                onNavigate = { appState.settingsRoute = it }
            )
            if (isSubPage) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            val eff = (subEnterProgress.value * (1f - subDragProgress.value * 0.65f)).coerceIn(0f, 1f)
                            if (eff > 0.005f) {
                                drawRect(Color.Black.copy(alpha = 0.20f * eff))
                            }
                        }
                )
            }
        }

        // Layer 1: Active Settings Sub-Page with live Predictive Back slide/scale
        if (isSubPage) {
            val route = appState.settingsRoute
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // Pure 1:1 horizontal parallax slide (matching real Apple TV Settings sub-pages: +156px@30%, +580px@70%)
                        val enter = subEnterProgress.value.coerceIn(0f, 1f)
                        val d = subDragProgress.value.coerceIn(0f, 1f)
                        translationX = size.width * (1f - enter) + d * size.width * 0.65f
                    }
                    .background(colors.background)
            ) {
                when (route) {
                    SettingsRoute.ROOT -> Unit
                    SettingsRoute.ACCOUNT -> AccountSettingsSubPage(appState) { closeSubPageAnimated() }
                    SettingsRoute.APPEARANCE -> AppearanceSubPage(appState) { closeSubPageAnimated() }
                    SettingsRoute.AUDIO_LANGUAGE -> AudioLanguageSubPage(appState) { closeSubPageAnimated() }
                    SettingsRoute.SIGN_LANGUAGE -> SignLanguageSubPage(appState) { closeSubPageAnimated() }
                    SettingsRoute.STREAM_MOBILE -> QualityPickerSubPage(
                        title = "Mobile Data Streaming",
                        selected = appState.streamMobileQuality,
                        options = listOf(
                            "High Quality" to "Stream uses more data",
                            "Automatic" to "Optimised based on your data plan"
                        ),
                        footer = "Automatic gives you the highest quality stream for your network connection while helping conserve your mobile data plan.",
                        onSelect = { appState.streamMobileQuality = it },
                        onBack = { closeSubPageAnimated() }
                    )
                    SettingsRoute.STREAM_WIFI -> QualityPickerSubPage(
                        title = "Wi-Fi Streaming",
                        selected = appState.streamWifiQuality,
                        options = listOf(
                            "High Quality" to "Stream uses more data",
                            "Data Saver" to "Stream up to 1GB/hour"
                        ),
                        footer = "High Dynamic Range (HDR) videos and Dolby Atmos audio are available only with High Quality.",
                        onSelect = { appState.streamWifiQuality = it },
                        onBack = { closeSubPageAnimated() }
                    )
                    SettingsRoute.DL_MOBILE -> QualityPickerSubPage(
                        title = "Mobile Data Downloads",
                        selected = appState.downloadMobileQuality,
                        options = listOf(
                            "High Quality" to "Slower download, uses more storage",
                            "Fast Downloads" to "Faster download, uses less storage"
                        ),
                        footer = "High Dynamic Range (HDR) videos and Dolby Atmos audio are available only with High Quality.",
                        onSelect = { appState.downloadMobileQuality = it },
                        onBack = { closeSubPageAnimated() }
                    )
                    SettingsRoute.DL_WIFI -> QualityPickerSubPage(
                        title = "Wi-Fi Downloads",
                        selected = appState.downloadWifiQuality,
                        options = listOf(
                            "High Quality" to "Slower download, uses more storage",
                            "Fast Downloads" to "Faster download, uses less storage"
                        ),
                        footer = "High Dynamic Range (HDR) videos and Dolby Atmos audio are available only with High Quality.",
                        onSelect = { appState.downloadWifiQuality = it },
                        onBack = { closeSubPageAnimated() }
                    )
                    SettingsRoute.DL_LANGUAGES -> DownloadLanguagesSubPage(appState) { closeSubPageAnimated() }
                    SettingsRoute.PRIVACY -> InfoTextSubPage(
                        title = "Apple TV App & Privacy",
                        body = "The Apple TV app is designed to protect your information and enable you to choose what you share. Play history, watchlist items, and preferences are synced across your devices using your Apple Account when enabled in Device Preferences.",
                        onBack = { closeSubPageAnimated() }
                    )
                    SettingsRoute.DIAGNOSTICS -> InfoTextSubPage(
                        title = "About Diagnostics & Privacy",
                        body = "Apple would like your help to improve the quality and performance of the Apple TV app. Analytics data may include hardware specifications, performance telemetry, and app usage statistics, none of which identifies you personally.",
                        onBack = { closeSubPageAnimated() }
                    )
                    SettingsRoute.DATA_SOURCES -> DataSourcesSubPage(appState) { closeSubPageAnimated() }
                }
            }
        }

        if (appState.showPasscodeDialog) {
            ContentRestrictionsPasscodeDialog(
                onDismiss = { appState.showPasscodeDialog = false },
                onConfirm = {
                    appState.contentRestrictionsEnabled = !appState.contentRestrictionsEnabled
                    appState.showPasscodeDialog = false
                }
            )
        }
    }
}

@Composable
private fun SettingsRootList(
    appState: AppleTVAppState,
    onBack: () -> Unit,
    onNavigate: (SettingsRoute) -> Unit
) {
    val colors = LocalAppleTVColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        SubPageTopBar(
            title = "Settings",
            scrollFraction = 1f,
            showCast = false,
            showShare = false,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppleTVDimensions.ScreenHorizontalPadding,
                end = AppleTVDimensions.ScreenHorizontalPadding,
                top = 14.dp,
                bottom = 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Account Header Card
            item(key = "profile_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppleTVRadii.GroupedCard)
                        .background(colors.groupedCardBg)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF8E8E93)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("SK", color = Color.White, fontFamily = SFProRoundedFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Sumit Kumar", color = colors.primaryText, style = MaterialTheme.typography.titleMedium)
                            Text("Apple TV+ Member", color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    SettingsDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigate(SettingsRoute.ACCOUNT) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Account Settings", color = colors.accentBlue, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                        Icon(painterResource(R.drawable.ic_sf_chevron_forward), contentDescription = null, tint = colors.tertiaryText, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // 2. DEVICE PREFERENCES
            item(key = "device_prefs") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("DEVICE PREFERENCES")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                    ) {
                        SettingsSwitchRow(
                            title = "Show Sport Scores",
                            checked = appState.showSportScores,
                            onCheckedChange = { appState.showSportScores = it }
                        )
                        SettingsInsetDivider()
                        SettingsSwitchRow(
                            title = "Use Play History",
                            checked = appState.usePlayHistory,
                            onCheckedChange = { appState.usePlayHistory = it }
                        )
                        SettingsInsetDivider()
                        SettingsNavRow(
                            title = "TMDB & Letterboxd",
                            subtitle = appState.backendSummaryLabel,
                            onClick = { onNavigate(SettingsRoute.DATA_SOURCES) }
                        )
                    }
                    Text(
                        text = buildAnnotatedString {
                            append("Allow TV shows and movies played on this device to influence your For You recommendations and update your Continue Watching across your devices. ")
                            withStyle(SpanStyle(color = colors.accentBlue, fontWeight = FontWeight.Medium)) {
                                append("See how your data is managed...")
                            }
                        },
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .clickable { onNavigate(SettingsRoute.PRIVACY) }
                            .padding(horizontal = 12.dp, vertical = 18.dp)
                    )
                }
            }

            // Appearance standalone card
            item(key = "appearance_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppleTVRadii.GroupedCard)
                        .background(colors.groupedCardBg)
                ) {
                    SettingsNavRow(
                        title = "Appearance",
                        subtitle = appState.appearanceMode.label,
                        onClick = { onNavigate(SettingsRoute.APPEARANCE) }
                    )
                }
            }

            // 3. AUTO-PLAY
            item(key = "auto_play") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("AUTO-PLAY")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                    ) {
                        SettingsSwitchRow(
                            title = "Play Next Episode",
                            subtitle = "Automatically start the next available episode on this device.",
                            checked = appState.playNextEpisode,
                            onCheckedChange = { appState.playNextEpisode = it }
                        )
                        SettingsInsetDivider()
                        SettingsSwitchRow(
                            title = "Play a Recommendation",
                            subtitle = "After a series, movie or sporting event, automatically play content recommended for you.",
                            checked = appState.playRecommendation,
                            onCheckedChange = { appState.playRecommendation = it }
                        )
                    }
                }
            }

            // 4. AUDIO
            item(key = "audio_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("AUDIO")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                    ) {
                        SettingsNavRow(
                            title = "Audio Language",
                            subtitle = appState.audioLanguage,
                            onClick = { onNavigate(SettingsRoute.AUDIO_LANGUAGE) }
                        )
                        SettingsInsetDivider()
                        SettingsNavRow(
                            title = "Sign Language",
                            subtitle = appState.signLanguage,
                            onClick = { onNavigate(SettingsRoute.SIGN_LANGUAGE) }
                        )
                    }
                    Text(
                        text = "Allows access to sign language options in player controls when available.",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }

            // 5. AUTOMATIC SUBTITLES
            item(key = "auto_subtitles") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("AUTOMATIC SUBTITLES")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                    ) {
                        SettingsSwitchRow(
                            title = "Show on Language Mismatch",
                            subtitle = "Automatically turn on subtitles when the audio language doesn't match your device language.",
                            checked = appState.subtitleOnLanguageMismatch,
                            onCheckedChange = { appState.subtitleOnLanguageMismatch = it }
                        )
                        SettingsInsetDivider()
                        SettingsSwitchRow(
                            title = "Show when Muted",
                            subtitle = "Automatically turn on subtitles when the volume is muted or turned all the way down.",
                            checked = appState.subtitleWhenMuted,
                            onCheckedChange = { appState.subtitleWhenMuted = it }
                        )
                        SettingsInsetDivider()
                        SettingsSwitchRow(
                            title = "Show on Skip Back",
                            subtitle = "Temporarily turn on subtitles when you skip back up to 30 seconds.",
                            checked = appState.subtitleOnSkipBack,
                            onCheckedChange = { appState.subtitleOnSkipBack = it }
                        )
                    }
                }
            }

            // 6. RESTRICTIONS
            item(key = "restrictions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("RESTRICTIONS")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                    ) {
                        SettingsNavRow(
                            title = "Content Restrictions",
                            subtitle = if (appState.contentRestrictionsEnabled) "On" else "Off",
                            onClick = { appState.showPasscodeDialog = true }
                        )
                    }
                }
            }

            // 7. STREAMING OPTIONS
            item(key = "streaming_options") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("STREAMING OPTIONS")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                    ) {
                        SettingsSwitchRow(
                            title = "Use Mobile Data",
                            checked = appState.streamUseMobileData,
                            onCheckedChange = { appState.streamUseMobileData = it }
                        )
                        SettingsInsetDivider()
                        SettingsNavRow(
                            title = "Mobile Data",
                            subtitle = appState.streamMobileQuality,
                            onClick = { onNavigate(SettingsRoute.STREAM_MOBILE) }
                        )
                        SettingsInsetDivider()
                        SettingsNavRow(
                            title = "Wi-Fi",
                            subtitle = appState.streamWifiQuality,
                            onClick = { onNavigate(SettingsRoute.STREAM_WIFI) }
                        )
                    }
                }
            }

            // 8. DOWNLOAD OPTIONS
            item(key = "download_options") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("DOWNLOAD OPTIONS")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                    ) {
                        SettingsSwitchRow(
                            title = "Use Mobile Data",
                            checked = appState.downloadUseMobileData,
                            onCheckedChange = { appState.downloadUseMobileData = it }
                        )
                        SettingsInsetDivider()
                        SettingsNavRow(
                            title = "Mobile Data",
                            subtitle = appState.downloadMobileQuality,
                            onClick = { onNavigate(SettingsRoute.DL_MOBILE) }
                        )
                        SettingsInsetDivider()
                        SettingsNavRow(
                            title = "Wi-Fi",
                            subtitle = appState.downloadWifiQuality,
                            onClick = { onNavigate(SettingsRoute.DL_WIFI) }
                        )
                        SettingsInsetDivider()
                        SettingsNavRow(
                            title = "Languages",
                            onClick = { onNavigate(SettingsRoute.DL_LANGUAGES) }
                        )
                    }
                }
            }

            // 9. ABOUT
            item(key = "about_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("ABOUT")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                    ) {
                        SettingsNavRow("Apple TV App & Privacy") { onNavigate(SettingsRoute.PRIVACY) }
                        SettingsInsetDivider()
                        SettingsNavRow("Terms & Conditions") { onNavigate(SettingsRoute.PRIVACY) }
                        SettingsInsetDivider()
                        SettingsNavRow("Acknowledgements") { onNavigate(SettingsRoute.PRIVACY) }
                        SettingsInsetDivider()
                        SettingsNavRow("Provide Feedback") {}
                        SettingsInsetDivider()
                        SettingsNavRow("Apple TV App User Guide") {}
                        SettingsInsetDivider()
                        SettingsNavRow("Get Support") {}
                    }
                }
            }

            // 10. PRIVACY + Version Footer
            item(key = "privacy_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("PRIVACY")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                    ) {
                        SettingsSwitchRow(
                            title = "Share Apple TV App Analytics",
                            checked = appState.shareAnalytics,
                            onCheckedChange = { appState.shareAnalytics = it }
                        )
                        SettingsInsetDivider()
                        SettingsNavRow(
                            title = "About Diagnostics & Privacy",
                            titleColor = colors.accentBlue,
                            onClick = { onNavigate(SettingsRoute.DIAGNOSTICS) }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Column(modifier = Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Version 3.2.0 (3020050) (22C50)", color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
                        Text("Copyright © 2026 Apple Inc. All rights reserved.", color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsSectionHeader(text: String) {
    val colors = LocalAppleTVColors.current
    Text(
        text = text,
        color = colors.secondaryText,
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier.padding(start = 12.dp)
    )
}

@Composable
internal fun SettingsDivider() {
    val colors = LocalAppleTVColors.current
    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(colors.divider))
}

@Composable
internal fun SettingsInsetDivider() {
    val colors = LocalAppleTVColors.current
    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(0.5.dp).background(colors.divider))
}

@Composable
internal fun SettingsNavRow(
    title: String,
    subtitle: String? = null,
    titleColor: Color? = null,
    onClick: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 21.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = titleColor ?: colors.primaryText, style = MaterialTheme.typography.titleMedium)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
            }
        }
        Icon(
            painter = painterResource(R.drawable.ic_sf_chevron_forward),
            contentDescription = null,
            tint = colors.tertiaryText,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
internal fun SettingsSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalAppleTVColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = colors.primaryText, style = MaterialTheme.typography.titleMedium)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.accentBlue,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = colors.switchOffTrack,
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}
