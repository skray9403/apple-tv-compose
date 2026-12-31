package com.appletv.clone.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.appletv.clone.R
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.data.MediaTitle
import com.appletv.clone.ui.components.PosterCarouselCard
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
import com.appletv.clone.ui.theme.AppleTVDimensions
import com.appletv.clone.ui.theme.AppleTVRadii
import com.appletv.clone.ui.theme.LocalAppleTVColors
import com.appletv.clone.ui.theme.SFProRoundedFamily
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    appState: AppleTVAppState,
    onSelectTitle: (MediaTitle) -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun hasVideoPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    var granted by remember { mutableStateOf(hasVideoPermission()) }

    val permissionsToRequest = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        granted = hasVideoPermission()
        if (granted) {
            scope.launch { appState.scanLocalLibrary(context) }
        }
    }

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
                text = "Library",
                color = colors.primaryText,
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                        .clip(AppleTVRadii.Pill)
                        .background(colors.accentBlue)
                        .clickable(enabled = !appState.isScanningLibrary) {
                            if (granted) {
                                scope.launch { appState.scanLocalLibrary(context) }
                            } else {
                                permLauncher.launch(permissionsToRequest)
                            }
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (appState.isScanningLibrary) "Scanning..." else "Scan Phone",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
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
        }

        if (appState.libraryScanStatus.isNotBlank()) {
            Text(
                text = appState.libraryScanStatus,
                color = colors.secondaryText,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 4.dp)
            )
        }

        if (appState.localLibraryTitles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_sf_downloads),
                        contentDescription = null,
                        tint = colors.tertiaryText,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = if (granted) "No Local Movies or Shows Scanned" else "Scan Your Phone Library",
                        color = colors.primaryText,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Scan local video files to auto-extract 4K, Dolby Vision, HDR, and Atmos metadata, group TV episodes by season, and pull posters and ClearLogos from TMDB.",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                            .clip(AppleTVRadii.Pill)
                            .background(colors.accentBlue)
                            .clickable(enabled = !appState.isScanningLibrary) {
                                if (granted) {
                                    scope.launch { appState.scanLocalLibrary(context) }
                                } else {
                                    permLauncher.launch(permissionsToRequest)
                                }
                            }
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (granted) "Scan Phone Videos" else "Allow Video Access & Scan",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        } else {
            val tvShows = remember(appState.localLibraryTitles) {
                appState.localLibraryTitles.filter { it.category.equals("TV Show", ignoreCase = true) }
            }
            val movies = remember(appState.localLibraryTitles) {
                appState.localLibraryTitles.filter { !it.category.equals("TV Show", ignoreCase = true) }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = AppleTVDimensions.ScreenHorizontalPadding,
                    end = AppleTVDimensions.ScreenHorizontalPadding,
                    top = 8.dp,
                    bottom = 28.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap),
                verticalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
            ) {
                if (tvShows.isNotEmpty()) {
                    item(span = { GridItemSpan(3) }, key = "hdr_tv") {
                        Text(
                            text = "TV Shows (${tvShows.size})",
                            color = colors.primaryText,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }
                    items(tvShows, key = { it.id }) { item ->
                        PosterCarouselCard(
                            item = item,
                            onClick = { onSelectTitle(item) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                        )
                    }
                }
                if (movies.isNotEmpty()) {
                    item(span = { GridItemSpan(3) }, key = "hdr_movies") {
                        Text(
                            text = "Movies (${movies.size})",
                            color = colors.primaryText,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)
                        )
                    }
                    items(movies, key = { it.id }) { item ->
                        PosterCarouselCard(
                            item = item,
                            onClick = { onSelectTitle(item) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                        )
                    }
                }
            }
        }
    }
}
