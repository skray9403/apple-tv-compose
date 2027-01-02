package com.appletv.clone.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as rowItems
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import com.appletv.clone.data.CollectionGrouper
import com.appletv.clone.data.MediaCollection
import com.appletv.clone.data.MediaTitle
import com.appletv.clone.data.SettingsRoute
import com.appletv.clone.ui.components.PosterCarouselCard
import com.appletv.clone.ui.motion.AppleTVMotion
import com.appletv.clone.ui.motion.applePressScale
import com.appletv.clone.ui.theme.AppleTVDimensions
import com.appletv.clone.ui.theme.AppleTVRadii
import com.appletv.clone.ui.theme.LocalAppleTVColors
import com.appletv.clone.ui.theme.SFProRoundedFamily
import kotlinx.coroutines.launch

private enum class LibraryFilter(val label: String) { ALL("All"), PHONE("On Phone"), DRIVE("Google Drive"), SERVERS("Servers"), DOWNLOADS("Downloads") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    appState: AppleTVAppState,
    onSelectTitle: (MediaTitle) -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeFilter by remember { mutableStateOf(LibraryFilter.ALL) }
    var activeCollection by remember { mutableStateOf<MediaCollection?>(null) }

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

    val serverTitles = remember(appState.mediaServerShelves) {
        appState.mediaServerShelves.flatMap { it.second }.distinctBy { it.id }
    }
    val downloadedTitles = remember(appState.offlineDownloads.size, appState.offlineDownloads.values.toList()) {
        appState.downloadedCatalogTitles()
    }
    val visibleTitles = remember(activeFilter, appState.localLibraryTitles, appState.driveLibraryTitles, serverTitles, downloadedTitles) {
        when (activeFilter) {
            LibraryFilter.ALL -> (appState.localLibraryTitles + appState.driveLibraryTitles + serverTitles + downloadedTitles).distinctBy { it.id }
            LibraryFilter.PHONE -> appState.localLibraryTitles
            LibraryFilter.DRIVE -> appState.driveLibraryTitles
            LibraryFilter.SERVERS -> serverTitles
            LibraryFilter.DOWNLOADS -> downloadedTitles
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .minimumInteractiveComponentSize()
                        .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                        .clip(AppleTVRadii.Pill)
                        .background(colors.accentBlue)
                        .clickable(enabled = !appState.isScanningLibrary) {
                            if (granted) scope.launch { appState.scanLocalLibrary(context) }
                            else permLauncher.launch(permissionsToRequest)
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (appState.isScanningLibrary) "Scanning..." else "Phone",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                Box(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .minimumInteractiveComponentSize()
                        .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                        .clip(AppleTVRadii.Pill)
                        .background(if (appState.hasDriveCredentials) Color(0xFF1A73E8) else colors.groupedCardBg)
                        .clickable(enabled = !appState.isScanningDrive) {
                            if (appState.hasDriveCredentials) {
                                scope.launch { appState.scanDriveLibrary(context) }
                            } else {
                                appState.openSettings()
                                appState.settingsRoute = SettingsRoute.DATA_SOURCES
                            }
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (appState.isScanningDrive) "Syncing..." else "Drive",
                        color = if (appState.hasDriveCredentials) Color.White else colors.primaryText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(
                            role = Role.Button,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onOpenSettings() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .applePressScale(AppleTVMotion.PILL_PRESS_SCALE)
                            .clip(CircleShape)
                            .background(Color(0xFF8E8E93)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("SK", color = Color.White, fontFamily = SFProRoundedFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        // Source Filter Pills
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            rowItems(LibraryFilter.entries, key = { it.name }) { f ->
                val isSelected = f == activeFilter
                Box(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .minimumInteractiveComponentSize()
                        .clip(AppleTVRadii.Pill)
                        .background(if (isSelected) colors.primaryText else colors.groupedCardBg)
                        .semantics { selected = isSelected }.clickable(role = Role.Tab) { activeFilter = f }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = f.label,
                        color = if (isSelected) colors.background else colors.secondaryText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }

        val statusLine = when (activeFilter) {
            LibraryFilter.DRIVE -> appState.driveScanStatus
            LibraryFilter.PHONE -> appState.libraryScanStatus
            LibraryFilter.SERVERS -> appState.mediaServerStatusMessage
            LibraryFilter.DOWNLOADS -> "${downloadedTitles.size} title(s) saved offline"
            LibraryFilter.ALL -> listOf(appState.libraryScanStatus, appState.driveScanStatus, appState.mediaServerStatusMessage)
                .filter { it.isNotBlank() && it != "Not connected" && it != "No servers connected" }
                .joinToString(" · ")
        }
        if (statusLine.isNotBlank()) {
            Text(
                text = statusLine,
                color = colors.secondaryText,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 4.dp)
            )
        }

        if (visibleTitles.isEmpty()) {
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
                        text = when (activeFilter) {
                            LibraryFilter.DRIVE -> "Connect Google Drive"
                            LibraryFilter.SERVERS -> "Connect Jellyfin, Plex, WebDAV, or SMB"
                            LibraryFilter.DOWNLOADS -> "No Offline Downloads Yet"
                            else -> "Scan Phone or Connect Sources"
                        },
                        color = colors.primaryText,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (activeFilter == LibraryFilter.DRIVE)
                            "Sign in or paste a Google Drive token in Settings → TMDB & Letterboxd to scan and stream your Drive movies & shows directly."
                        else
                            "Scan local phone videos or connect Google Drive to extract 4K/DV/Atmos metadata, group episodes, and fetch TMDB posters & ClearLogos.",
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
                            .clickable {
                                if (activeFilter == LibraryFilter.DRIVE) {
                                    if (appState.hasDriveCredentials) scope.launch { appState.scanDriveLibrary(context) }
                                    else {
                                        appState.openSettings()
                                        appState.settingsRoute = SettingsRoute.DATA_SOURCES
                                    }
                                } else {
                                    if (granted) scope.launch { appState.scanLocalLibrary(context) }
                                    else permLauncher.launch(permissionsToRequest)
                                }
                            }
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (activeFilter == LibraryFilter.DRIVE)
                                (if (appState.hasDriveCredentials) "Scan Google Drive" else "Configure Google Drive")
                            else
                                (if (granted) "Scan Phone Videos" else "Allow Video Access & Scan"),
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        } else {
            val collections = remember(visibleTitles) {
                CollectionGrouper.groupCollections(visibleTitles)
            }
            val tvShows = remember(visibleTitles) {
                visibleTitles.filter { it.category.equals("TV Show", ignoreCase = true) }
            }
            val movies = remember(visibleTitles) {
                visibleTitles.filter { !it.category.equals("TV Show", ignoreCase = true) }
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
                if (collections.isNotEmpty()) {
                    item(span = { GridItemSpan(3) }, key = "hdr_collections") {
                        Column(
                            modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Collections (${collections.size})",
                                color = colors.primaryText,
                                style = MaterialTheme.typography.titleMedium
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                            ) {
                                rowItems(collections, key = { it.id }) { col ->
                                    CollectionShelfCard(
                                        collection = col,
                                        onClick = { activeCollection = col }
                                    )
                                }
                            }
                        }
                    }
                }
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
                            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f)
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
                            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                        )
                    }
                }
            }
        }
    }

    activeCollection?.let { col ->
        ModalBottomSheet(
            onDismissRequest = { activeCollection = null },
            containerColor = colors.surfaceElevated,
            shape = AppleTVRadii.SheetTop
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppleTVDimensions.ScreenHorizontalPadding)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = col.name,
                    color = colors.primaryText,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(AppleTVDimensions.CardGap)
                ) {
                    rowItems(col.items, key = { "col_sheet_${it.id}" }) { item ->
                        PosterCarouselCard(
                            item = item,
                            onClick = {
                                activeCollection = null
                                onSelectTitle(item)
                            }
                        )
                    }
                }
            }
        }
    }
}
