package com.appletv.clone.ui.screens

import com.appletv.clone.R
import androidx.compose.ui.res.painterResource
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.ui.components.SubPageTopBar
import com.appletv.clone.ui.theme.AppearanceMode
import com.appletv.clone.ui.theme.AppleTVDimensions
import com.appletv.clone.ui.theme.AppleTVRadii
import com.appletv.clone.ui.theme.LocalAppleTVColors
import com.appletv.clone.ui.theme.SFProRoundedFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    appState: AppleTVAppState,
    onBack: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    var showAppearanceSheet by remember { mutableStateOf(false) }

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
            contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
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
                    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(colors.divider))
                    Text("Account Settings", color = colors.accentBlue, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                }
            }

            item(key = "device_prefs") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "DEVICE PREFERENCES",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(start = 12.dp)
                    )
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
                        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(0.5.dp).background(colors.divider))
                        SettingsSwitchRow(
                            title = "Use Play History",
                            checked = appState.usePlayHistory,
                            onCheckedChange = { appState.usePlayHistory = it }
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
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }

            item(key = "appearance_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppleTVRadii.GroupedCard)
                        .background(colors.groupedCardBg)
                        .clickable { showAppearanceSheet = true }
                        .padding(16.dp)
                ) {
                    Text("Appearance", color = colors.accentBlue, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(2.dp))
                    Text(appState.appearanceMode.label, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
                }
            }

            item(key = "auto_play") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "AUTO-PLAY",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(start = 12.dp)
                    )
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
                        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(0.5.dp).background(colors.divider))
                        SettingsSwitchRow(
                            title = "Play a Recommendation",
                            subtitle = "After a series, movie or sporting event, automatically play content recommended for you.",
                            checked = appState.playRecommendation,
                            onCheckedChange = { appState.playRecommendation = it }
                        )
                    }
                }
            }
        }
    }

    if (showAppearanceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAppearanceSheet = false },
            containerColor = colors.surfaceElevated,
            shape = AppleTVRadii.SheetTop
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
            ) {
                Text("Appearance", color = colors.primaryText, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                AppearanceMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.Small)
                            .clickable {
                                appState.appearanceMode = mode
                                showAppearanceSheet = false
                            }
                            .padding(vertical = 14.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(mode.label, color = colors.primaryText, style = MaterialTheme.typography.bodyMedium)
                        if (appState.appearanceMode == mode) {
                            Icon(painterResource(R.drawable.ic_sf_checkmark), contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalAppleTVColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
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
