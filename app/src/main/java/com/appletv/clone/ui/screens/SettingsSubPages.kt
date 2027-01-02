package com.appletv.clone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.appletv.clone.R
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import com.appletv.clone.data.TraktDeviceCode
import com.appletv.clone.data.TraktRepository
import kotlinx.coroutines.Job
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.appletv.clone.data.BackendPreferences
import com.appletv.clone.data.MediaServerConfig
import com.appletv.clone.data.MediaServerType
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.launch
import com.appletv.clone.data.AppleTVAppState
import com.appletv.clone.data.AppleTVCatalog
import com.appletv.clone.ui.components.SubPageTopBar
import com.appletv.clone.ui.theme.AppearanceMode
import com.appletv.clone.ui.theme.AppleTVDimensions
import com.appletv.clone.ui.theme.AppleTVRadii
import com.appletv.clone.ui.theme.LocalAppleTVColors

@Composable
fun AccountSettingsSubPage(
    appState: AppleTVAppState,
    onBack: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SubPageTopBar(title = "Account Settings", scrollFraction = 1f, showCast = false, showShare = false, onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "acct_actions") {
                Column(modifier = Modifier.fillMaxWidth().clip(AppleTVRadii.GroupedCard).background(colors.groupedCardBg)) {
                    SettingsNavRow("Manage Apple Account") {}
                    SettingsInsetDivider()
                    SettingsNavRow("Manage Subscriptions") {}
                    SettingsInsetDivider()
                    SettingsNavRow("Redeem Offer") {}
                }
            }
            item(key = "acct_sharing") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsSectionHeader("SHARING WITH NON-APPLE DEVICES")
                    Column(modifier = Modifier.fillMaxWidth().clip(AppleTVRadii.GroupedCard).background(colors.groupedCardBg)) {
                        SettingsSwitchRow(
                            title = "Share Viewing History",
                            checked = appState.shareViewingHistory,
                            onCheckedChange = { appState.shareViewingHistory = it }
                        )
                    }
                    Text(
                        text = "Sharing what you watch on the Apple TV app lets you continue watching across devices, syncs your Watchlist, and improves personalized recommendations on non-Apple devices signed in to your Apple Account.",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            item(key = "acct_history_signout") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().clip(AppleTVRadii.GroupedCard).background(colors.groupedCardBg)) {
                        SettingsNavRow("Clear Play History", titleColor = colors.accentBlue) {}
                    }
                    Text(
                        text = "Clear what you've watched from your devices.",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                    Spacer(Modifier.height(26.dp))
                    Column(modifier = Modifier.fillMaxWidth().clip(AppleTVRadii.GroupedCard).background(colors.groupedCardBg)) {
                        SettingsNavRow(
                            title = "Sign Out",
                            subtitle = "Apple TV+ Member",
                            titleColor = Color(0xFFFF3B30),
                            onClick = {}
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppearanceSubPage(
    appState: AppleTVAppState,
    onBack: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SubPageTopBar(title = "Appearance", scrollFraction = 1f, showCast = false, showShare = false, onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "appearance_modes") {
                Column(modifier = Modifier.fillMaxWidth().clip(AppleTVRadii.GroupedCard).background(colors.groupedCardBg)) {
                    AppearanceMode.entries.forEachIndexed { idx, mode ->
                        RadioOptionRow(
                            title = mode.label,
                            selected = appState.appearanceMode == mode,
                            onClick = { appState.appearanceMode = mode }
                        )
                        if (idx < AppearanceMode.entries.lastIndex) SettingsInsetDivider()
                    }
                }
            }
            item(key = "appearance_footer") {
                Text(
                    text = "Choose Light or Dark, or follow the System Appearance setting on your device.",
                    color = colors.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    }
}

@Composable
fun AudioLanguageSubPage(
    appState: AppleTVAppState,
    onBack: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    val context = LocalContext.current
    var preferredAudio by remember {
        mutableStateOf(
            BackendPreferences.loadPreferredAudioLang(context).ifBlank { appState.audioLanguage }
        )
    }
    var preferredSub by remember {
        mutableStateOf(BackendPreferences.loadPreferredSubLang(context))
    }
    val subLanguageOptions = remember {
        listOf("Off", "English", "Hindi", "Japanese", "Korean", "Spanish")
    }
    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SubPageTopBar(title = "Audio & Subtitles", scrollFraction = 1f, showCast = false, showShare = false, onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "audio_lang_desc") {
                Text(
                    text = "Preferred Audio Language — if you choose Auto, videos play in the original language. Per-title switches are remembered automatically.",
                    color = colors.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
            item(key = "audio_lang_list") {
                Column(modifier = Modifier.fillMaxWidth().clip(AppleTVRadii.GroupedCard).background(colors.groupedCardBg)) {
                    AppleTVCatalog.audioLanguageOptions.forEachIndexed { idx, lang ->
                        RadioOptionRow(
                            title = lang,
                            selected = preferredAudio == lang,
                            onClick = {
                                preferredAudio = lang
                                appState.audioLanguage = lang
                                BackendPreferences.savePreferredAudioLang(context, lang)
                            }
                        )
                        if (idx < AppleTVCatalog.audioLanguageOptions.lastIndex) SettingsInsetDivider()
                    }
                }
            }
            item(key = "sub_lang_desc") {
                Text(
                    text = "Preferred Subtitle Language — automatically selects matching embedded subtitles when available.",
                    color = colors.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp)
                )
            }
            item(key = "sub_lang_list") {
                Column(modifier = Modifier.fillMaxWidth().clip(AppleTVRadii.GroupedCard).background(colors.groupedCardBg)) {
                    subLanguageOptions.forEachIndexed { idx, lang ->
                        RadioOptionRow(
                            title = lang,
                            selected = preferredSub == lang,
                            onClick = {
                                preferredSub = lang
                                BackendPreferences.savePreferredSubLang(context, lang)
                            }
                        )
                        if (idx < subLanguageOptions.lastIndex) SettingsInsetDivider()
                    }
                }
            }
        }
    }
}

@Composable
fun SignLanguageSubPage(
    appState: AppleTVAppState,
    onBack: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    val options = listOf("Off", "American (ASL)", "British (BSL)")
    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SubPageTopBar(title = "Sign Language", scrollFraction = 1f, showCast = false, showShare = false, onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "sl_desc") {
                Text(
                    text = "Allows access to sign language options in player controls when available.",
                    color = colors.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
            item(key = "sl_list") {
                Column(modifier = Modifier.fillMaxWidth().clip(AppleTVRadii.GroupedCard).background(colors.groupedCardBg)) {
                    options.forEachIndexed { idx, opt ->
                        RadioOptionRow(
                            title = opt,
                            selected = appState.signLanguage == opt,
                            onClick = { appState.signLanguage = opt }
                        )
                        if (idx < options.lastIndex) SettingsInsetDivider()
                    }
                }
            }
        }
    }
}

@Composable
fun QualityPickerSubPage(
    title: String,
    selected: String,
    options: List<Pair<String, String>>,
    footer: String,
    onSelect: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SubPageTopBar(title = title, scrollFraction = 1f, showCast = false, showShare = false, onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "qual_list") {
                Column(modifier = Modifier.fillMaxWidth().clip(AppleTVRadii.GroupedCard).background(colors.groupedCardBg)) {
                    options.forEachIndexed { idx, (label, sub) ->
                        RadioOptionRow(
                            title = label,
                            subtitle = sub,
                            selected = selected == label,
                            onClick = { onSelect(label) }
                        )
                        if (idx < options.lastIndex) SettingsInsetDivider()
                    }
                }
            }
            item(key = "qual_footer") {
                Text(
                    text = footer,
                    color = colors.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    }
}

@Composable
fun DownloadLanguagesSubPage(
    appState: AppleTVAppState,
    onBack: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    var editing by remember { mutableStateOf(false) }
    val signOptions = listOf("Off", "American (ASL)", "British (BSL)")

    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SubPageTopBar(
            title = "Languages",
            scrollFraction = 1f,
            showCast = false,
            showShare = false,
            trailingActionLabel = if (editing) "Done" else "Edit",
            onBack = onBack,
            onTrailingAction = { editing = !editing }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "dl_audio_langs") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("AUDIO LANGUAGES")
                    Column(modifier = Modifier.fillMaxWidth().clip(AppleTVRadii.GroupedCard).background(colors.groupedCardBg)) {
                        appState.downloadAudioLanguages.forEachIndexed { idx, lang ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(lang, color = colors.primaryText, style = MaterialTheme.typography.titleMedium)
                                if (editing && idx > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable(role = Role.Button) { appState.downloadAudioLanguages.removeAt(idx) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_sf_trash),
                                            contentDescription = "Remove $lang",
                                            tint = Color(0xFFFF3B30),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            SettingsInsetDivider()
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = listOf("Hindi", "French", "Spanish", "Japanese").firstOrNull { !appState.downloadAudioLanguages.contains(it) }
                                    if (next != null) appState.downloadAudioLanguages.add(next)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Add Language", color = colors.accentBlue, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Text(
                        text = "Each added audio language will increase the download size of your videos.",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
            item(key = "dl_sub_langs") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("SUBTITLE LANGUAGES")
                    Column(modifier = Modifier.fillMaxWidth().clip(AppleTVRadii.GroupedCard).background(colors.groupedCardBg)) {
                        SettingsSwitchRow(
                            title = "Default Languages",
                            checked = appState.downloadDefaultSubtitles,
                            onCheckedChange = { appState.downloadDefaultSubtitles = it }
                        )
                    }
                    Text(
                        text = "Your downloads will include subtitles for each selected audio language.",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
            item(key = "dl_sign_lang") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("SIGN LANGUAGE")
                    Column(modifier = Modifier.fillMaxWidth().clip(AppleTVRadii.GroupedCard).background(colors.groupedCardBg)) {
                        signOptions.forEachIndexed { idx, opt ->
                            RadioOptionRow(
                                title = opt,
                                selected = appState.downloadSignLanguage == opt,
                                onClick = { appState.downloadSignLanguage = opt }
                            )
                            if (idx < signOptions.lastIndex) SettingsInsetDivider()
                        }
                    }
                    Text(
                        text = "Choose whether to include sign language interpretation in downloads when available.",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun InfoTextSubPage(
    title: String,
    body: String,
    onBack: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        SubPageTopBar(title = title, scrollFraction = 1f, showCast = false, showShare = false, onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = AppleTVDimensions.ScreenHorizontalPadding, vertical = 18.dp)
        ) {
            item {
                Text(
                    text = body,
                    color = colors.primaryText,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
fun ContentRestrictionsPasscodeDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
        shape = RoundedCornerShape(18.dp),
        title = {
            Text("Set a Passcode", color = colors.primaryText, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "To set up content restrictions, enter a new four-digit passcode.",
                    color = colors.secondaryText,
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                    singleLine = true,
                    placeholder = { Text("4-digit passcode") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (pin.length == 4) onConfirm() },
                enabled = pin.length == 4
            ) {
                Text("Set", color = if (pin.length == 4) colors.accentBlue else colors.tertiaryText, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.accentBlue)
            }
        }
    )
}

@Composable
private fun RadioOptionRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = colors.primaryText, style = MaterialTheme.typography.titleMedium)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (selected) {
            Icon(
                painter = painterResource(R.drawable.ic_sf_checkmark),
                contentDescription = "Selected",
                tint = colors.accentBlue,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}


@Composable
fun DataSourcesSubPage(
    appState: AppleTVAppState,
    onBack: () -> Unit
) {
    val colors = LocalAppleTVColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var tmdbInput by remember { mutableStateOf(appState.tmdbApiKeyOverride) }
    var omdbInput by remember { mutableStateOf(BackendPreferences.loadOmdbKey(context)) }
    var mdblistInput by remember { mutableStateOf(BackendPreferences.loadMdblistKey(context)) }
    var lbInput by remember { mutableStateOf(appState.letterboxdUsername) }
    var driveTokenInput by remember { mutableStateOf(BackendPreferences.loadDriveAccessToken(context)) }
    var driveClientIdInput by remember { mutableStateOf(BackendPreferences.loadDriveClientId(context)) }
    var driveClientSecretInput by remember { mutableStateOf(BackendPreferences.loadDriveClientSecret(context)) }
    var driveRefreshInput by remember { mutableStateOf(BackendPreferences.loadDriveRefreshToken(context)) }
    var driveFolderInput by remember { mutableStateOf(BackendPreferences.loadDriveFolderId(context)) }
    var traktClientIdInput by remember { mutableStateOf(BackendPreferences.loadTraktClientId(context)) }
    var traktClientSecretInput by remember { mutableStateOf(BackendPreferences.loadTraktClientSecret(context)) }
    var traktTokenInput by remember { mutableStateOf(BackendPreferences.loadTraktAccessToken(context)) }
    var activeTraktCode by remember { mutableStateOf<TraktDeviceCode?>(null) }
    var traktPollJob by remember { mutableStateOf<Job?>(null) }
    var revealSecrets by remember { mutableStateOf(false) }
    var stremioUrlInput by remember { mutableStateOf("") }
    var serverTypeInput by remember { mutableStateOf(MediaServerType.JELLYFIN) }
    var serverNameInput by remember { mutableStateOf("") }
    var serverUrlInput by remember { mutableStateOf("") }
    var serverShareInput by remember { mutableStateOf("") }
    var serverUserInput by remember { mutableStateOf("") }
    var serverPassOrTokenInput by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose {
            traktPollJob?.cancel()
            traktPollJob = null
        }
    }

    val lbImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch { appState.importLetterboxdUri(context, uri) }
        }
    }

    val drivePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch { appState.importDriveDocumentUris(context, uris) }
        }
    }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            runCatching {
                val authRes = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(res.data)
                val tok = authRes.accessToken.orEmpty()
                if (tok.isNotBlank()) {
                    driveTokenInput = tok
                    BackendPreferences.saveDriveAccessToken(context, tok, System.currentTimeMillis() + 3300_000L)
                    appState.loadBackendPrefs(context)
                    scope.launch { appState.scanDriveLibrary(context) }
                }
            }.onFailure { err ->
                appState.driveScanStatus = "Sign-in error: ${err.message}"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        SubPageTopBar(
            title = "Plugin Hub",
            scrollFraction = 1f,
            showCast = false,
            showShare = false,
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = AppleTVDimensions.ScreenHorizontalPadding,
                end = AppleTVDimensions.ScreenHorizontalPadding,
                top = 16.dp,
                bottom = 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "secrets_reveal_toggle") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (revealSecrets) "Credentials visible" else "Credentials masked",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Box(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .minimumInteractiveComponentSize()
                            .clip(AppleTVRadii.Pill)
                            .background(if (revealSecrets) colors.accentBlue else colors.groupedCardBg)
                            .clickable(role = Role.Button) { revealSecrets = !revealSecrets }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (revealSecrets) "Hide Keys" else "Show Keys",
                            color = if (revealSecrets) Color.White else colors.primaryText,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
            item(key = "tmdb_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("TMDB API v3 / READ ACCESS TOKEN")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (appState.hasBuildConfigTmdbKey)
                                "CI secret key is bundled. Enter a key below only to override it on this device."
                            else
                                "Paste your TMDB v3 API Key or v4 Read Access Token for live Apple TV+ catalog, search, cast, episodes, and artwork.",
                            color = colors.secondaryText,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background)
                                .padding(horizontal = 12.dp, vertical = 14.dp)
                        ) {
                            if (tmdbInput.isEmpty()) {
                                Text(
                                    text = if (appState.hasBuildConfigTmdbKey) "Using GitHub Actions secret..." else "TMDB API Key or Bearer Token",
                                    color = colors.tertiaryText,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            BasicTextField(
                                value = tmdbInput,
                            visualTransformation = if (revealSecrets) VisualTransformation.None else PasswordVisualTransformation(),
                                onValueChange = { tmdbInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                                cursorBrush = SolidColor(colors.accentBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text(
                            text = "Status: ${appState.tmdbStatusMessage}",
                            color = colors.accentBlue,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item(key = "ratings_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("RATINGS & CRITICS (OMDB / MDBLIST)")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "IMDb scores, Metacritic Metascore, and critic quotes work automatically with zero setup. Add a free OMDb or MDBList key below to also show Rotten Tomatoes scores & awards.",
                            color = colors.secondaryText,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            if (omdbInput.isEmpty()) {
                                Text("OMDb API Key (optional — omdbapi.com)", color = colors.tertiaryText, style = MaterialTheme.typography.bodySmall)
                            }
                            BasicTextField(
                                value = omdbInput,
                            visualTransformation = if (revealSecrets) VisualTransformation.None else PasswordVisualTransformation(),
                                onValueChange = { omdbInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                                cursorBrush = SolidColor(colors.accentBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            if (mdblistInput.isEmpty()) {
                                Text("MDBList API Key (optional — mdblist.com)", color = colors.tertiaryText, style = MaterialTheme.typography.bodySmall)
                            }
                            BasicTextField(
                                value = mdblistInput,
                            visualTransformation = if (revealSecrets) VisualTransformation.None else PasswordVisualTransformation(),
                                onValueChange = { mdblistInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                                cursorBrush = SolidColor(colors.accentBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text(
                            text = when {
                                omdbInput.isNotBlank() && mdblistInput.isNotBlank() -> "Status: Zero-Key + OMDb + MDBList active"
                                omdbInput.isNotBlank() -> "Status: Zero-Key + OMDb active"
                                mdblistInput.isNotBlank() -> "Status: Zero-Key + MDBList active"
                                else -> "Status: Zero-Key (IMDb + Metacritic)"
                            },
                            color = Color(0xFFF5C518),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item(key = "lb_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("LETTERBOXD PUBLIC RSS")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Enter your public Letterboxd username (no API key needed) to show your recent diary and star ratings on Home.",
                            color = colors.secondaryText,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background)
                                .padding(horizontal = 12.dp, vertical = 14.dp)
                        ) {
                            if (lbInput.isEmpty()) {
                                Text(
                                    text = "e.g. username",
                                    color = colors.tertiaryText,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            BasicTextField(
                                value = lbInput,
                                onValueChange = { lbInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                                cursorBrush = SolidColor(colors.accentBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text(
                            text = "Status: ${appState.letterboxdStatusMessage}",
                            color = Color(0xFF00E054),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item(key = "drive_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("GOOGLE DRIVE VIDEO LIBRARY")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Pick videos directly from your phone's signed-in Google Drive app (zero OAuth setup needed), or paste an OAuth/rclone token below for full folder scanning.",
                            color = colors.secondaryText,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF1A73E8))
                                .clickable(enabled = !appState.isScanningDrive) {
                                    drivePickerLauncher.launch(arrayOf("video/*"))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (appState.isScanningDrive) "Importing Drive Videos..." else "Pick Videos from Google Drive",
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background)
                                .clickable(role = Role.Button) {
                                    runCatching {
                                        val intent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://developers.google.com/oauthplayground/?scope=https://www.googleapis.com/auth/drive.readonly")
                                        )
                                        context.startActivity(intent)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Get OAuth Token in Browser (Optional API Scan)",
                                color = colors.accentBlue,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            if (driveTokenInput.isEmpty()) {
                                Text("Bearer Access Token (optional if Refresh Token set)", color = colors.tertiaryText, style = MaterialTheme.typography.bodySmall)
                            }
                            BasicTextField(
                                value = driveTokenInput,
                            visualTransformation = if (revealSecrets) VisualTransformation.None else PasswordVisualTransformation(),
                                onValueChange = { driveTokenInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                                cursorBrush = SolidColor(colors.accentBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            if (driveRefreshInput.isEmpty()) {
                                Text("OAuth Refresh Token (optional, auto-refreshes)", color = colors.tertiaryText, style = MaterialTheme.typography.bodySmall)
                            }
                            BasicTextField(
                                value = driveRefreshInput,
                            visualTransformation = if (revealSecrets) VisualTransformation.None else PasswordVisualTransformation(),
                                onValueChange = { driveRefreshInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                                cursorBrush = SolidColor(colors.accentBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            if (driveClientIdInput.isEmpty()) {
                                Text("OAuth Client ID (only needed for Refresh Token)", color = colors.tertiaryText, style = MaterialTheme.typography.bodySmall)
                            }
                            BasicTextField(
                                value = driveClientIdInput,
                                onValueChange = { driveClientIdInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                                cursorBrush = SolidColor(colors.accentBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            if (driveClientSecretInput.isEmpty()) {
                                Text("OAuth Client Secret (optional)", color = colors.tertiaryText, style = MaterialTheme.typography.bodySmall)
                            }
                            BasicTextField(
                                value = driveClientSecretInput,
                            visualTransformation = if (revealSecrets) VisualTransformation.None else PasswordVisualTransformation(),
                                onValueChange = { driveClientSecretInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                                cursorBrush = SolidColor(colors.accentBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            if (driveFolderInput.isEmpty()) {
                                Text("Drive Folder ID (optional — blank scans all videos)", color = colors.tertiaryText, style = MaterialTheme.typography.bodySmall)
                            }
                            BasicTextField(
                                value = driveFolderInput,
                                onValueChange = { driveFolderInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                                cursorBrush = SolidColor(colors.accentBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text(
                            text = "Drive Status: ${appState.driveScanStatus}",
                            color = Color(0xFF4285F4),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item(key = "lb_import_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("LETTERBOXD WATCHLIST IMPORT (ZIP / CSV)")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Pick your exported Letterboxd .zip archive or watchlist.csv / diary.csv to import films directly into Watchlist with TMDB posters.",
                            color = colors.secondaryText,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF00A846))
                                .clickable(enabled = !appState.isImportingLetterboxd) {
                                    lbImportLauncher.launch(
                                        arrayOf(
                                            "application/zip",
                                            "application/x-zip-compressed",
                                            "text/csv",
                                            "text/comma-separated-values",
                                            "text/plain",
                                            "application/octet-stream"
                                        )
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (appState.isImportingLetterboxd) "Importing..." else "Import Letterboxd ZIP / CSV",
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        Text(
                            text = "Import Status: ${appState.letterboxdImportStatus}",
                            color = Color(0xFF00E054),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item(key = "trakt_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("TRAKT.TV WATCHLIST SYNC")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Connect Trakt.tv via Device Code (trakt.tv/activate) or paste your Trakt API Client ID & Access Token to sync Watchlist movies and shows.",
                            color = colors.secondaryText,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            if (traktClientIdInput.isEmpty()) {
                                Text("Trakt Client ID", color = colors.tertiaryText, style = MaterialTheme.typography.bodySmall)
                            }
                            BasicTextField(
                                value = traktClientIdInput,
                                onValueChange = { traktClientIdInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                                cursorBrush = SolidColor(colors.accentBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            if (traktClientSecretInput.isEmpty()) {
                                Text("Trakt Client Secret (for Device Code)", color = colors.tertiaryText, style = MaterialTheme.typography.bodySmall)
                            }
                            BasicTextField(
                                value = traktClientSecretInput,
                            visualTransformation = if (revealSecrets) VisualTransformation.None else PasswordVisualTransformation(),
                                onValueChange = { traktClientSecretInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                                cursorBrush = SolidColor(colors.accentBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            if (traktTokenInput.isEmpty()) {
                                Text("Trakt Access Token (auto-filled on pair)", color = colors.tertiaryText, style = MaterialTheme.typography.bodySmall)
                            }
                            BasicTextField(
                                value = traktTokenInput,
                            visualTransformation = if (revealSecrets) VisualTransformation.None else PasswordVisualTransformation(),
                                onValueChange = { traktTokenInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                                cursorBrush = SolidColor(colors.accentBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        activeTraktCode?.let { code ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF2B1218))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Visit ${code.verificationUrl} and enter:",
                                    color = Color.White.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = code.userCode,
                                    color = Color.White,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 46.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFED1C24))
                                    .clickable(role = Role.Button) {
                                        BackendPreferences.saveTraktConfig(context, traktClientIdInput, traktClientSecretInput, traktTokenInput)
                                        traktPollJob?.cancel()
                                        traktPollJob = scope.launch {
                                            appState.traktStatusMessage = "Requesting device code..."
                                            TraktRepository.requestDeviceCode(traktClientIdInput).fold(
                                                onSuccess = { dev ->
                                                    activeTraktCode = dev
                                                    appState.traktStatusMessage = "Enter ${dev.userCode} at ${dev.verificationUrl}"
                                                    TraktRepository.pollDeviceToken(
                                                        context = context,
                                                        clientId = traktClientIdInput,
                                                        clientSecret = traktClientSecretInput,
                                                        device = dev,
                                                        onStatus = { msg -> appState.traktStatusMessage = msg }
                                                    ).fold(
                                                        onSuccess = { tok ->
                                                            traktTokenInput = tok
                                                            activeTraktCode = null
                                                            appState.loadBackendPrefs(context)
                                                            appState.syncTraktWatchlist(context)
                                                        },
                                                        onFailure = { err ->
                                                            activeTraktCode = null
                                                            appState.traktStatusMessage = err.message ?: "Pairing failed"
                                                        }
                                                    )
                                                },
                                                onFailure = { err ->
                                                    appState.traktStatusMessage = err.message ?: "Check Client ID"
                                                }
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Pair Device Code", color = Color.White, style = MaterialTheme.typography.labelLarge)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 46.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.background)
                                    .clickable(enabled = !appState.isSyncingTrakt, role = Role.Button) {
                                        BackendPreferences.saveTraktConfig(context, traktClientIdInput, traktClientSecretInput, traktTokenInput)
                                        appState.loadBackendPrefs(context)
                                        scope.launch { appState.syncTraktWatchlist(context) }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (appState.isSyncingTrakt) "Syncing..." else "Sync Watchlist",
                                    color = colors.primaryText,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                        Text(
                            text = "Trakt Status: ${appState.traktStatusMessage}",
                            color = Color(0xFFFF5A5F),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item(key = "stremio_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsSectionHeader("STREMIO ADDONS (MANIFEST.JSON)")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Install any Stremio v3 plugin by pasting its manifest.json URL (or stremio:// link). Catalogs appear on Home and direct HTTP streams appear on Show/Movie Detail.",
                            color = colors.secondaryText,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background)
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            if (stremioUrlInput.isEmpty()) {
                                Text("https://.../manifest.json", color = colors.tertiaryText, style = MaterialTheme.typography.bodySmall)
                            }
                            BasicTextField(
                                value = stremioUrlInput,
                                onValueChange = { stremioUrlInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                                cursorBrush = SolidColor(colors.accentBlue),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF7B5BF5))
                                .clickable(enabled = !appState.isSyncingStremio && stremioUrlInput.isNotBlank()) {
                                    val urlToInstall = stremioUrlInput
                                    scope.launch {
                                        appState.installStremioAddon(context, urlToInstall)
                                        stremioUrlInput = ""
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (appState.isSyncingStremio) "Installing..." else "Install Stremio Plugin",
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        appState.stremioAddons.forEach { addon ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.background)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(
                                        text = addon.name,
                                        color = colors.primaryText,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "${addon.catalogs.size} catalogs · ${addon.resources.joinToString(", ")}",
                                        color = colors.secondaryText,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Text(
                                    text = "Remove",
                                    color = Color(0xFFFF453A),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.clickable {
                                        appState.removeStremioAddon(context, addon.id)
                                    }
                                )
                            }
                        }
                        Text(
                            text = "Plugins: ${appState.stremioStatusMessage}",
                            color = Color(0xFF9F85FF),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item(key = "media_servers_card") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "SELF-HOSTED MEDIA SERVERS",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppleTVRadii.GroupedCard)
                            .background(colors.groupedCardBg)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Connect Jellyfin, Plex, WebDAV, or SMBv2/v3 shares to stream directly in ExoPlayer and cache episodes offline.",
                            color = colors.secondaryText,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MediaServerType.entries.forEach { t ->
                                val selected = t == serverTypeInput
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (selected) colors.accentBlue else colors.background)
                                        .clickable { serverTypeInput = t },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = t.label,
                                        color = if (selected) Color.White else colors.primaryText,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = serverNameInput,
                            onValueChange = { serverNameInput = it },
                            placeholder = { Text("Server Name (e.g. Home NAS)", color = colors.tertiaryText) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = colors.primaryText,
                                unfocusedTextColor = colors.primaryText,
                                focusedBorderColor = colors.accentBlue,
                                unfocusedBorderColor = colors.divider
                            )
                        )
                        OutlinedTextField(
                            value = serverUrlInput,
                            onValueChange = { serverUrlInput = it },
                            placeholder = {
                                Text(
                                    when (serverTypeInput) {
                                        MediaServerType.JELLYFIN -> "http://192.168.1.10:8096"
                                        MediaServerType.PLEX -> "http://192.168.1.10:32400"
                                        MediaServerType.WEBDAV -> "https://nas.local/webdav/Movies/"
                                        MediaServerType.SMB -> "smb://192.168.1.10/Movies"
                                    },
                                    color = colors.tertiaryText
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = colors.primaryText,
                                unfocusedTextColor = colors.primaryText,
                                focusedBorderColor = colors.accentBlue,
                                unfocusedBorderColor = colors.divider
                            )
                        )
                        if (serverTypeInput == MediaServerType.SMB) {
                            OutlinedTextField(
                                value = serverShareInput,
                                onValueChange = { serverShareInput = it },
                                placeholder = { Text("Share Name (optional if in URL)", color = colors.tertiaryText) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = colors.primaryText,
                                    unfocusedTextColor = colors.primaryText,
                                    focusedBorderColor = colors.accentBlue,
                                    unfocusedBorderColor = colors.divider
                                )
                            )
                        }
                        if (serverTypeInput != MediaServerType.PLEX) {
                            OutlinedTextField(
                                value = serverUserInput,
                                onValueChange = { serverUserInput = it },
                                placeholder = {
                                    Text(
                                        if (serverTypeInput == MediaServerType.JELLYFIN) "Username (optional if using API Key)" else "Username (optional for guest)",
                                        color = colors.tertiaryText
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = colors.primaryText,
                                    unfocusedTextColor = colors.primaryText,
                                    focusedBorderColor = colors.accentBlue,
                                    unfocusedBorderColor = colors.divider
                                )
                            )
                        }
                        OutlinedTextField(
                            value = serverPassOrTokenInput,
                            visualTransformation = if (revealSecrets) VisualTransformation.None else PasswordVisualTransformation(),
                            onValueChange = { serverPassOrTokenInput = it },
                            placeholder = {
                                Text(
                                    when (serverTypeInput) {
                                        MediaServerType.JELLYFIN -> "API Key (or Password if Username set)"
                                        MediaServerType.PLEX -> "X-Plex-Token"
                                        MediaServerType.WEBDAV -> "Password (optional)"
                                        MediaServerType.SMB -> "Password (optional for guest)"
                                    },
                                    color = colors.tertiaryText
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = colors.primaryText,
                                unfocusedTextColor = colors.primaryText,
                                focusedBorderColor = colors.accentBlue,
                                unfocusedBorderColor = colors.divider
                            )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0A84FF))
                                .clickable(enabled = !appState.isSyncingMediaServers && serverUrlInput.isNotBlank()) {
                                    val cfg = MediaServerConfig(
                                        name = serverNameInput.trim().ifBlank { serverTypeInput.label },
                                        type = serverTypeInput,
                                        url = serverUrlInput.trim(),
                                        username = serverUserInput.trim(),
                                        password = if (serverTypeInput == MediaServerType.JELLYFIN && serverUserInput.isBlank()) "" else serverPassOrTokenInput.trim(),
                                        token = if (serverTypeInput == MediaServerType.PLEX || (serverTypeInput == MediaServerType.JELLYFIN && serverUserInput.isBlank())) serverPassOrTokenInput.trim() else "",
                                        shareName = serverShareInput.trim()
                                    )
                                    scope.launch {
                                        appState.addAndSyncMediaServer(context, cfg)
                                        serverNameInput = ""
                                        serverUrlInput = ""
                                        serverShareInput = ""
                                        serverUserInput = ""
                                        serverPassOrTokenInput = ""
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (appState.isSyncingMediaServers) "Syncing Server..." else "Add & Sync ${serverTypeInput.label} Server",
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        appState.mediaServers.forEach { srv ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.background)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(
                                        text = "${srv.name} · ${srv.type.label}",
                                        color = colors.primaryText,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = srv.url,
                                        color = colors.secondaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        text = "Sync",
                                        color = colors.accentBlue,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.clickable {
                                            scope.launch { appState.syncAllMediaServers(context) }
                                        }
                                    )
                                    Text(
                                        text = "Remove",
                                        color = Color(0xFFFF453A),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.clickable {
                                            appState.removeMediaServer(context, srv.id)
                                        }
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Servers: ${appState.mediaServerStatusMessage}",
                            color = Color(0xFF64D2FF),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item(key = "save_sync_btn") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(AppleTVRadii.GroupedCard)
                        .background(colors.accentBlue)
                        .clickable(enabled = !appState.isSyncingBackend && !appState.isScanningDrive) {
                            BackendPreferences.saveTmdbKey(context, tmdbInput)
                            BackendPreferences.saveOmdbKey(context, omdbInput)
                            BackendPreferences.saveMdblistKey(context, mdblistInput)
                            appState.titleRatingsCache.clear()
                            com.appletv.clone.data.RatingsRepository.clearCache()
                            BackendPreferences.saveLetterboxdUsername(context, lbInput)
                            BackendPreferences.saveDriveConfig(
                                context = context,
                                accessToken = driveTokenInput,
                                clientId = driveClientIdInput,
                                clientSecret = driveClientSecretInput,
                                refreshToken = driveRefreshInput,
                                folderId = driveFolderInput
                            )
                            BackendPreferences.saveTraktConfig(context, traktClientIdInput, traktClientSecretInput, traktTokenInput)
                            appState.loadBackendPrefs(context)
                            scope.launch {
                                appState.syncBackend(context)
                                if (appState.hasDriveCredentials) {
                                    appState.scanDriveLibrary(context)
                                }
                                if (appState.hasTraktCredentials) {
                                    appState.syncTraktWatchlist(context)
                                }
                                appState.refreshStremioCatalogs()
                                appState.syncAllMediaServers(context)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (appState.isSyncingBackend || appState.isScanningDrive) "Syncing..." else "Save & Sync All Sources",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }
}
