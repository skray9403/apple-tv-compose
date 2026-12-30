package com.appletv.clone.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.data.EpisodeItem
import com.appletv.clone.data.MediaTitle
import com.appletv.clone.ui.components.CinematicArtworkCanvas
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
import com.appletv.clone.ui.theme.AppleTVDimensions
import com.appletv.clone.ui.theme.AppleTVRadii
import com.appletv.clone.ui.theme.LocalAppleTVColors
import com.appletv.clone.ui.theme.SFProRoundedFamily

@Composable
fun DownloadsScreen(
    appState: AppleTVAppState,
    onPlayDownload: (MediaTitle, EpisodeItem) -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Downloads",
                color = colors.primaryText,
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp)
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                    .clip(CircleShape)
                    .background(Color(0xFF8E8E93))
                    .clickable { onOpenSettings() },
                contentAlignment = Alignment.Center
            ) {
                Text("SK", color = Color.White, fontFamily = SFProRoundedFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        if (appState.downloadedItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 40.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "No Downloads",
                        color = colors.primaryText,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "TV Shows and Movies that you download will appear here.",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(appState.downloadedItems, key = { it.second.id }) { (title, ep) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.PrimaryCard)
                            .background(colors.groupedCardBg)
                            .clickable { onPlayDownload(title, ep) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(104.dp)
                                .height(60.dp)
                                .clip(AppleTVRadii.Small)
                        ) {
                            CinematicArtworkCanvas(
                                primary = ep.accentTop,
                                secondary = ep.accentBottom,
                                highlight = title.artHighlight,
                                modifier = Modifier.fillMaxSize()
                            )
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title.title, color = colors.primaryText, style = MaterialTheme.typography.titleMedium)
                            Text("S${ep.seasonNumber}, E${ep.episodeNumber} · ${ep.title}", color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
                            Text("${ep.durationMin} min · Downloaded", color = colors.tertiaryText, style = MaterialTheme.typography.labelSmall)
                        }
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove download",
                            tint = colors.secondaryText,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { appState.removeDownload(ep.id) }
                                .padding(6.dp)
                        )
                    }
                }
            }
        }
    }
}
