package com.crichub.app.feature.profile

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.crichub.app.core.common.LocationHelper
import com.crichub.app.core.designsystem.LocationBottomSheet
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.crichub.app.R
import com.crichub.app.core.common.AppLanguage
import com.crichub.app.core.common.findActivity
import com.crichub.app.core.common.ThemeMode
import com.crichub.app.core.common.UserPreferences
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubChipTab
import com.crichub.app.core.designsystem.CricHubHomeTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.CricHubPeriodTitle
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.SyncStatusBadge
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.designsystem.TeamCrest
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.feature.authentication.GoogleAuthHelper
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun ProfileSettingsScreen(
    displayName: String,
    email: String?,
    photoUrl: String?,
    isGuest: Boolean,
    preferences: UserPreferences,
    syncVisualState: SyncVisualState,
    pendingSyncCount: Int,
    matches: List<MatchOverview>,
    tournamentsCount: Int,
    teamsCount: Int,
    onUpdateLanguage: suspend (AppLanguage) -> Unit,
    onUpdateRegion: suspend (String) -> Unit,
    onUpdateTheme: suspend (ThemeMode) -> Unit,
    onUpdateReducedMotion: suspend (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onOpenTeams: () -> Unit,
    onReplayWelcome: () -> Unit,
    onSignedIn: () -> Unit,
    onSignedOut: () -> Unit,
    onOpenPlayerProfile: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activityContext = remember(context) { context.findActivity() ?: context }
    val credentialManager = remember(activityContext) { CredentialManager.create(activityContext) }
    val semantic = CricHubThemeTokens.colors

    var showRegionDialog by remember { mutableStateOf(false) }
    var legalTitle by remember { mutableStateOf<String?>(null) }
    var legalBody by remember { mutableStateOf("") }
    var authError by remember { mutableStateOf<String?>(null) }

    val totalDeliveriesScored = remember(matches) {
        matches.sumOf { m ->
            m.scoreState.innings1.allBallHistory.size + (m.scoreState.innings2?.allBallHistory?.size ?: 0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        CricHubHomeTopBar(
            region = preferences.region,
            syncState = syncVisualState,
            pendingCount = pendingSyncCount,
            onRegionClick = { showRegionDialog = true },
            onSyncClick = onSyncNow,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CricHubPeriodTitle(
                        text = "Profile.",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "Account, cloud sync, teams, and local preferences.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Account Card
            item {
                CricHubCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TeamCrest(
                                name = displayName,
                                logoUrl = photoUrl,
                                size = 56.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(displayName, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    text = if (isGuest) "Guest Offline Mode (Device Only)" else email ?: "Signed in with Google",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (authError != null) {
                            Text(authError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }

                        if (isGuest) {
                            Button(
                                onClick = {
                                    authError = null
                                    GoogleAuthHelper.onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = onSignedIn,
                                        onAuthError = { authError = it },
                                        onAuthCancelled = {},
                                        scope = scope,
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("profile_google_signin_btn"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = CricHubIcons.GoogleG,
                                        contentDescription = null,
                                        tint = Color.Unspecified,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Continue with Google to sync", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    GoogleAuthHelper.signOut(credentialManager, scope, onSignOutComplete = onSignedOut)
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, semantic.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("profile_signout_btn"),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.auth_sign_out))
                            }
                        }
                    }
                }
            }

            // Permanent Cricket Identity Card
            item {
                CricHubCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Permanent Cricket Identity", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = "View your digital player identity card, CricHub Player ID, QR code, and career statistics.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { onOpenPlayerProfile("self") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .minimumInteractiveComponentSize(),
                        ) {
                            Text("View My Cricket Profile", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // My Cricket Activity Summary
            item {
                CricHubCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("My cricket activity", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            StatCounter("Matches", matches.size)
                            StatCounter("Balls", totalDeliveriesScored)
                            StatCounter("Cups", tournamentsCount)
                            StatCounter("Teams", teamsCount)
                        }
                    }
                }
            }

            // Quick Links: My Teams & Replay Welcome Journey (Figma 12-profile)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProfileActionRow(
                        title = "Manage my teams",
                        subtitle = "$teamsCount saved squad(s) ready for quick match",
                        icon = CricHubIcons.Teams,
                        onClick = onOpenTeams,
                        testTag = "profile_teams_btn",
                    )
                    ProfileActionRow(
                        title = "Replay welcome journey",
                        subtitle = "View the CricHub introduction slides again",
                        icon = CricHubIcons.Replay,
                        onClick = onReplayWelcome,
                        testTag = "profile_replay_welcome_btn",
                    )
                }
            }

            // Cloud Sync Status
            item {
                CricHubCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(CricHubIcons.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Offline-first sync", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            }
                            SyncStatusBadge(
                                syncState = syncVisualState,
                                label = if (pendingSyncCount > 0) "$pendingSyncCount queued" else "Up to date",
                            )
                        }
                        Text(
                            text = if (isGuest) "Your data is safely stored on this device. Sign in to enable background cloud synchronization."
                            else "Pending operations: $pendingSyncCount. Deliveries save locally first and sync automatically when online.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!isGuest) {
                            OutlinedButton(
                                onClick = onSyncNow,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, semantic.cardBorder),
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Text("Sync pending changes now")
                            }
                        }
                    }
                }
            }

            // Regional Language, Region, Theme & Accessibility
            item {
                CricHubCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(CricHubIcons.Globe, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(stringResource(R.string.auth_select_language), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppLanguage.entries.forEach { lang ->
                                CricHubChipTab(
                                    label = lang.nativeLabel,
                                    selected = preferences.language == lang,
                                    onClick = { scope.launch { onUpdateLanguage(lang) } },
                                    showCheckmark = false,
                                )
                            }
                        }

                        HorizontalDivider(color = semantic.cardBorder)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(CricHubIcons.Pin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("Cricket region", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Text(preferences.region, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            TextButton(onClick = { showRegionDialog = true }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Text("Change")
                            }
                        }

                        HorizontalDivider(color = semantic.cardBorder)

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Theme appearance", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                CricHubChipTab(
                                    label = mode.label,
                                    selected = preferences.themeMode == mode,
                                    onClick = { scope.launch { onUpdateTheme(mode) } },
                                    showCheckmark = false,
                                )
                            }
                        }

                        HorizontalDivider(color = semantic.cardBorder)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Reduced motion", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    "Minimize splash and transition animations",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = preferences.reducedMotion,
                                onCheckedChange = { enabled -> scope.launch { onUpdateReducedMotion(enabled) } },
                            )
                        }
                    }
                }
            }

            // Legal & About
            item {
                CricHubCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(CricHubIcons.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("About CricHub", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        }
                        Text(
                            "Ad-free grassroots cricket ecosystem · English, বাংলা & हिन्दी · Version 1.0",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            val privacyTitle = stringResource(R.string.auth_privacy_policy)
                            val termsTitle = stringResource(R.string.auth_terms_of_service)
                            TextButton(onClick = {
                                legalTitle = privacyTitle
                                legalBody = "CricHub saves your matches, squads, and ball-by-ball records locally using Room. Cloud sync via Firebase Firestore activates only when you sign in with Google."
                            }) { Text(privacyTitle) }
                            TextButton(onClick = {
                                legalTitle = termsTitle
                                legalBody = "CricHub is an ad-free, non-betting grassroots scoring and tournament platform built for local Indian cricket communities."
                            }) { Text(termsTitle) }
                        }
                    }
                }
            }
        }
    }

    if (showRegionDialog) {
        var isDetecting by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf<String?>(null) }
        val permissionLauncher = rememberLauncherForActivityResult(
            contract = androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
        ) { grants ->
            val granted = grants[android.Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                    grants[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
            if (granted) {
                scope.launch {
                    isDetecting = true
                    errorMessage = null
                    val res = LocationHelper.fetchCurrentLocation(context)
                    isDetecting = false
                    res.fold(
                        onSuccess = { info ->
                            showRegionDialog = false
                            onUpdateRegion(info.regionName)
                            Toast.makeText(context, "Location updated: ${info.localityName}", Toast.LENGTH_SHORT).show()
                        },
                        onFailure = { err ->
                            errorMessage = err.localizedMessage ?: "Failed to detect location"
                        }
                    )
                }
            }
        }

        LocationBottomSheet(
            localityName = preferences.localityName,
            districtAndState = preferences.districtState,
            isDetecting = isDetecting,
            errorMessage = errorMessage,
            onUpdateLocation = {
                scope.launch {
                    isDetecting = true
                    errorMessage = null
                    val res = LocationHelper.fetchCurrentLocation(context)
                    isDetecting = false
                    res.fold(
                        onSuccess = { info ->
                            showRegionDialog = false
                            onUpdateRegion(info.regionName)
                            Toast.makeText(context, "Location updated: ${info.localityName}", Toast.LENGTH_SHORT).show()
                        },
                        onFailure = { err ->
                            errorMessage = err.localizedMessage ?: "Failed to detect location"
                        }
                    )
                }
            },
            onRequestPermission = {
                permissionLauncher.launch(
                    arrayOf(
                        android.Manifest.permission.ACCESS_FINE_LOCATION,
                        android.Manifest.permission.ACCESS_COARSE_LOCATION,
                    )
                )
            },
            onDismiss = { showRegionDialog = false },
        )
    }

    if (legalTitle != null) {
        AlertDialog(
            onDismissRequest = { legalTitle = null },
            title = { Text(legalTitle!!) },
            text = { Text(legalBody) },
            confirmButton = {
                TextButton(onClick = { legalTitle = null }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun ProfileActionRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String,
) {
    CricHubCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                imageVector = CricHubIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatCounter(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "$value",
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = ScoreMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

