package com.crichub.app.feature.profile

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.crichub.app.R
import com.crichub.app.core.common.AppLanguage
import com.crichub.app.core.common.QrCodeCanvas
import com.crichub.app.core.common.ThemeMode
import com.crichub.app.core.common.UserPreferences
import com.crichub.app.core.common.findActivity
import com.crichub.app.core.database.PendingSyncOpEntity
import com.crichub.app.core.designsystem.CricHubGreenTopBar
import com.crichub.app.core.designsystem.CricHubHomeTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.ProfileAvatar
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.feature.authentication.GoogleAuthHelper
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.PitchEmerald
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsScreen(
    displayName: String,
    email: String?,
    photoUrl: String?,
    @Suppress("UNUSED_PARAMETER") userUid: String? = null,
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
    onOpenLocationSheet: () -> Unit = {},
    unreadNotificationsCount: Int = 0,
    onNotificationsClick: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onBeforeSignOut: suspend () -> Unit = {},
    onBack: (() -> Unit)? = null,
    selfPlayerProfile: PlayerProfile? = null,
    pendingSyncOps: List<PendingSyncOpEntity> = emptyList(),
    managedTeamsCount: Int? = null,
    savedTeamsCount: Int? = null,
    onUpdateProfile: (suspend (fullName: String, cricketCity: String) -> Unit)? = null,
    onOpenMatchHistory: () -> Unit = {},
    onOpenMyTournaments: () -> Unit = {},
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activityContext = remember(context) { context.findActivity() ?: context }
    val credentialManager = remember(activityContext) { CredentialManager.create(activityContext) }
    val semantic = CricHubThemeTokens.colors
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var showSignOutConfirm by remember { mutableStateOf(false) }
    var unsyncedSignOutAck by remember { mutableStateOf(false) }
    var isSigningOut by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    var showEditProfileSheet by remember { mutableStateOf(false) }
    var showQrSheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showSyncDetailsSheet by remember { mutableStateOf(false) }
    var showAccessibilitySheet by remember { mutableStateOf(false) }
    var showAccountSettingsSheet by remember { mutableStateOf(false) }
    var showHelpAboutSheet by remember { mutableStateOf(false) }
    var legalTitle by remember { mutableStateOf<String?>(null) }
    var legalBody by remember { mutableStateOf("") }

    val resolvedLocation = preferences.localityName.ifBlank { preferences.region }
    val resolvedManagedTeams = managedTeamsCount ?: teamsCount
    val resolvedSavedTeams = savedTeamsCount ?: 0
    val hasFailedSync = remember(pendingSyncOps, syncVisualState) {
        syncVisualState == SyncVisualState.FAILED || pendingSyncOps.any { !it.lastError.isNullOrBlank() }
    }
    val syncStatusSummary = when {
        hasFailedSync -> "Sync failed"
        syncVisualState == SyncVisualState.SYNCING -> "Syncing"
        pendingSyncCount > 0 && isGuest -> "Offline · $pendingSyncCount local"
        pendingSyncCount > 0 -> "$pendingSyncCount pending"
        isGuest -> "Offline"
        else -> "Up to date"
    }
    val syncRequiresAttention = hasFailedSync || pendingSyncCount > 0

    val sharePlayerCard: (PlayerProfile) -> Unit = { player ->
        val shareText = "${player.fullName} (${player.publicPlayerId}) • CricHub Player ID\ncrichub://player/${player.publicPlayerId}"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, "Share CricHub Player ID"))
        }
    }

    val googleSignIn: () -> Unit = {
        authError = null
        GoogleAuthHelper.onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onSignedIn,
            onAuthError = { authError = it },
            onAuthCancelled = {},
            scope = scope,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding(),
    ) {
        if (onBack != null) {
            CricHubGreenTopBar(
                title = "My profile",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { showAccountSettingsSheet = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("profile_topbar_settings_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Account settings",
                            tint = if (isDarkTheme) semantic.scoreboardText else Color.White,
                        )
                    }
                },
            )
        } else {
            CricHubHomeTopBar(
                region = resolvedLocation,
                syncState = syncVisualState,
                pendingCount = pendingSyncCount,
                onRegionClick = onOpenLocationSheet,
                onSyncClick = onSyncNow,
                unreadNotificationsCount = unreadNotificationsCount,
                onNotificationsClick = onNotificationsClick,
                displayName = displayName,
                photoUrl = photoUrl,
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            // Compact Identity Header
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("profile_header_card"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ProfileAvatar(
                            name = displayName,
                            photoUrl = photoUrl,
                            size = 56.dp,
                            contentDescription = displayName,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (isGuest) "Guest account" else "CricHub member",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onOpenLocationSheet)
                                    .minimumInteractiveComponentSize()
                                    .padding(vertical = 2.dp),
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.Pin,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = resolvedLocation.ifBlank { "Set cricket location" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(
                            onClick = { showEditProfileSheet = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("profile_edit_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit profile",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    if (authError != null) {
                        Text(
                            text = authError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    if (isGuest) {
                        OutlinedButton(
                            onClick = googleSignIn,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("profile_google_signin_btn"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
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
                            Text(
                                text = "Continue with Google to sync",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }
            }

            // Prominent My Cricket Profile Card
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.mintTint,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 14.dp)
                        .testTag("profile_cricket_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Badge,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "My cricket profile",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (selfPlayerProfile != null) {
                                IconButton(
                                    onClick = { showQrSheet = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("profile_qr_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.QrCode2,
                                        contentDescription = "QR code and share Player ID",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }

                        if (selfPlayerProfile != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = selfPlayerProfile.fullName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = buildString {
                                        append(selfPlayerProfile.publicPlayerId)
                                        append(" · ")
                                        append(selfPlayerProfile.playingRole.label)
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            Text(
                                text = "Player ID, career statistics and cricket identity",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Button(
                            onClick = {
                                val target = selfPlayerProfile?.id ?: "self"
                                onOpenPlayerProfile(target)
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PitchEmerald,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("profile_view_player_btn"),
                        ) {
                            Text(
                                text = if (selfPlayerProfile != null) {
                                    "View player profile"
                                } else {
                                    "Create or link player profile"
                                },
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // My Cricket Activity (Account-level activity counts)
            item {
                ProfileSectionBand(title = "My cricket activity")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("profile_activity_section"),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ProfileActivityMetric(
                        label = "Matches",
                        value = matches.size.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    ProfileActivityMetric(
                        label = "Tournaments",
                        value = tournamentsCount.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    val teamsMetricLabel = when {
                        resolvedManagedTeams > 0 && resolvedSavedTeams > 0 -> "Teams ($resolvedSavedTeams saved)"
                        resolvedManagedTeams > 0 -> "Managed teams"
                        else -> "Saved teams"
                    }
                    val teamsMetricValue = when {
                        resolvedManagedTeams > 0 -> resolvedManagedTeams
                        else -> resolvedSavedTeams
                    }
                    ProfileActivityMetric(
                        label = teamsMetricLabel,
                        value = teamsMetricValue.toString(),
                        modifier = Modifier.weight(1f),
                    )
                }
                HorizontalDivider(color = semantic.cardBorder)
            }

            // Frequently Used Actions
            item {
                ProfileFlatListRow(
                    icon = CricHubIcons.Teams,
                    title = "My teams",
                    subtitle = "Manage teams and squads",
                    onClick = onOpenTeams,
                    testTag = "profile_teams_btn",
                )
                HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(start = 52.dp))
                ProfileFlatListRow(
                    icon = Icons.Outlined.History,
                    title = "Match history",
                    subtitle = "View your cricket activity",
                    onClick = onOpenMatchHistory,
                    testTag = "profile_action_history",
                )
                HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(start = 52.dp))
                ProfileFlatListRow(
                    icon = CricHubIcons.Trophy,
                    title = "My tournaments",
                    subtitle = "Organizing and participating",
                    onClick = onOpenMyTournaments,
                    testTag = "profile_action_tournaments",
                )
            }

            // Preferences
            item {
                ProfileSectionBand(title = "Preferences")
                val np = preferences.notificationPreferences
                val anyAlertsEnabled = np.matchRemindersEnabled ||
                    np.liveMatchAndResultEnabled ||
                    np.tournamentManagementEnabled ||
                    np.nearbyTournamentsEnabled
                ProfilePreferenceRow(
                    icon = Icons.Outlined.Notifications,
                    title = "Notifications",
                    value = if (anyAlertsEnabled) null else "Muted",
                    onClick = onOpenNotificationSettings,
                    testTag = "profile_notification_settings_btn",
                )
                HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(start = 52.dp))
                ProfilePreferenceRow(
                    icon = CricHubIcons.Globe,
                    title = "Language",
                    value = preferences.language.nativeLabel,
                    onClick = { showLanguageSheet = true },
                    testTag = "profile_pref_language",
                )
                HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(start = 52.dp))
                ProfilePreferenceRow(
                    icon = Icons.Outlined.Palette,
                    title = "Appearance",
                    value = preferences.themeMode.label,
                    onClick = { showAppearanceSheet = true },
                    testTag = "profile_pref_appearance",
                )
                HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(start = 52.dp))
                ProfilePreferenceRow(
                    icon = CricHubIcons.Pin,
                    title = "Cricket location",
                    value = resolvedLocation.ifBlank { "Not set" },
                    onClick = onOpenLocationSheet,
                    testTag = "profile_pref_location",
                )
                HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(start = 52.dp))
                ProfilePreferenceRow(
                    icon = CricHubIcons.CloudSync,
                    title = "Data & sync",
                    value = syncStatusSummary,
                    valueColor = if (hasFailedSync) {
                        MaterialTheme.colorScheme.error
                    } else if (syncRequiresAttention) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    onClick = { showSyncDetailsSheet = true },
                    testTag = "profile_pref_sync",
                )
                HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(start = 52.dp))
                ProfilePreferenceRow(
                    icon = Icons.Outlined.AccessibilityNew,
                    title = "Accessibility & reduced motion",
                    value = if (preferences.reducedMotion) "On" else "Off",
                    onClick = { showAccessibilitySheet = true },
                    testTag = "profile_pref_reduced_motion",
                )
            }

            // Help and Account
            item {
                ProfileSectionBand(title = "Help & account")
                ProfilePreferenceRow(
                    icon = CricHubIcons.Info,
                    title = "Help & about",
                    value = "v1.0",
                    onClick = { showHelpAboutSheet = true },
                    testTag = "profile_help_about",
                )
                HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(start = 52.dp))
                ProfilePreferenceRow(
                    icon = CricHubIcons.Replay,
                    title = "Replay welcome journey",
                    value = null,
                    onClick = onReplayWelcome,
                    testTag = "profile_replay_welcome_btn",
                )
                HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(start = 52.dp))
                ProfilePreferenceRow(
                    icon = Icons.Outlined.ManageAccounts,
                    title = "Account settings",
                    value = if (isGuest) "Guest" else null,
                    onClick = { showAccountSettingsSheet = true },
                    testTag = "profile_account_settings",
                )
                HorizontalDivider(color = semantic.cardBorder)

                if (!isGuest) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                unsyncedSignOutAck = false
                                showSignOutConfirm = true
                            }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("profile_signout_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Sign out",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    HorizontalDivider(color = semantic.cardBorder)
                }

                val privacyTitle = stringResource(R.string.auth_privacy_policy)
                val termsTitle = stringResource(R.string.auth_terms_of_service)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = {
                                legalTitle = privacyTitle
                                legalBody = "CricHub saves your matches, squads, and ball-by-ball records locally using Room. Cloud sync via Firebase Firestore activates only when you sign in with Google."
                            },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) { Text(privacyTitle, style = MaterialTheme.typography.bodySmall) }
                        Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(
                            onClick = {
                                legalTitle = termsTitle
                                legalBody = "CricHub is an ad-free, non-betting grassroots scoring and tournament platform built for local Indian cricket communities."
                            },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) { Text(termsTitle, style = MaterialTheme.typography.bodySmall) }
                    }
                    Text(
                        text = "CricHub · Version 1.0",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Every ground. Every game.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    // Edit Profile Sheet
    if (showEditProfileSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var nameInput by remember { mutableStateOf(displayName) }
        var cityInput by remember { mutableStateOf(resolvedLocation) }
        var saving by remember { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { if (!saving) showEditProfileSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            DismissFocusContainer {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Edit profile",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    CricHubOutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Full name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_edit_name_input"),
                    )
                    CricHubOutlinedTextField(
                        value = cityInput,
                        onValueChange = { cityInput = it },
                        label = { Text("Cricket location") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_edit_location_input"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { showEditProfileSheet = false },
                            enabled = !saving,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                val cleanName = nameInput.trim()
                                val cleanCity = cityInput.trim()
                                if (cleanName.isBlank()) return@Button
                                saving = true
                                scope.launch {
                                    if (onUpdateProfile != null) {
                                        onUpdateProfile(cleanName, cleanCity)
                                    } else {
                                        onUpdateRegion(cleanCity)
                                    }
                                    saving = false
                                    showEditProfileSheet = false
                                }
                            },
                            enabled = nameInput.trim().isNotBlank() && !saving,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("profile_edit_save_btn"),
                        ) {
                            Text(if (saving) "Saving..." else "Save")
                        }
                    }
                }
            }
        }
    }

    // QR Code & Share Player ID Sheet
    if (showQrSheet && selfPlayerProfile != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQrSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = selfPlayerProfile.fullName,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = semantic.mintTint,
                ) {
                    Text(
                        text = selfPlayerProfile.publicPlayerId,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = ScoreMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.padding(vertical = 4.dp),
                ) {
                    QrCodeCanvas(
                        data = "crichub://player/${selfPlayerProfile.publicPlayerId}",
                        modifier = Modifier
                            .size(200.dp)
                            .padding(14.dp),
                    )
                }
                Text(
                    text = "Scan to view permanent player stats or add to a squad.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            showQrSheet = false
                            onOpenPlayerProfile(selfPlayerProfile.id)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text("Open card")
                    }
                    Button(
                        onClick = { sharePlayerCard(selfPlayerProfile) },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share ID")
                    }
                }
            }
        }
    }

    // Language Sheet
    if (showLanguageSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLanguageSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.auth_select_language),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
                AppLanguage.entries.forEach { lang ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                scope.launch {
                                    onUpdateLanguage(lang)
                                    showLanguageSheet = false
                                }
                            }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = preferences.language == lang,
                            onClick = null,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = lang.nativeLabel,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        )
                    }
                }
            }
        }
    }

    // Appearance Sheet
    if (showAppearanceSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAppearanceSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Appearance",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
                listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM).forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                scope.launch {
                                    onUpdateTheme(mode)
                                    showAppearanceSheet = false
                                }
                            }
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = preferences.themeMode == mode,
                            onClick = null,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        )
                    }
                }
            }
        }
    }

    // Data & Synchronization Details Sheet
    if (showSyncDetailsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSyncDetailsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .testTag("profile_sync_details_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Data & synchronization",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (hasFailedSync) MaterialTheme.colorScheme.errorContainer else semantic.mintTint,
                    ) {
                        Text(
                            text = syncStatusSummary,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (hasFailedSync) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Text(
                    text = if (isGuest) {
                        "Matches, teams, and tournaments are saved on this device. Sign in with Google to enable cloud backup and live spectator sync."
                    } else {
                        "Deliveries, fixtures, and team records save locally first and upload automatically when online."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Pending queue",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "$pendingSyncCount item(s)",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = ScoreMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (pendingSyncOps.isEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "No pending operations waiting to upload.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            pendingSyncOps.take(6).forEach { op ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${op.entityType} · ${op.entityId.take(8)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (!op.lastError.isNullOrBlank()) {
                                            "Retry #${op.retryCount}"
                                        } else {
                                            "Queued"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (!op.lastError.isNullOrBlank()) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                            if (pendingSyncOps.size > 6) {
                                Text(
                                    text = "+${pendingSyncOps.size - 6} more queued items",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (isGuest) {
                    Button(
                        onClick = {
                            showSyncDetailsSheet = false
                            googleSignIn()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text("Sign in with Google to sync", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = { onSyncNow() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("profile_sync_retry_btn"),
                    ) {
                        Text(
                            text = if (hasFailedSync) "Retry sync now" else "Sync pending changes now",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    // Accessibility & Reduced Motion Sheet
    if (showAccessibilitySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAccessibilitySheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Accessibility & reduced motion",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Reduced motion",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Minimize splash, slide, and celebration animations across CricHub.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = preferences.reducedMotion,
                        onCheckedChange = { enabled ->
                            scope.launch { onUpdateReducedMotion(enabled) }
                        },
                    )
                }
            }
        }
    }

    // Account Settings Sheet (keeps private email & auth state off main Profile surface)
    if (showAccountSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAccountSettingsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .testTag("profile_account_settings_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Account settings",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                AccountDetailRow(label = "Display name", value = displayName)
                AccountDetailRow(
                    label = "Account status",
                    value = if (isGuest) "Guest offline mode (device only)" else "Signed in with Google",
                )
                if (!isGuest && !email.isNullOrBlank()) {
                    AccountDetailRow(label = "Email", value = email)
                }
                AccountDetailRow(
                    label = "Cricket location",
                    value = resolvedLocation.ifBlank { "Not set" },
                )
                if (selfPlayerProfile != null) {
                    AccountDetailRow(label = "Linked Player ID", value = selfPlayerProfile.publicPlayerId)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            showAccountSettingsSheet = false
                            showEditProfileSheet = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text("Edit profile")
                    }
                    if (!isGuest) {
                        Button(
                            onClick = {
                                showAccountSettingsSheet = false
                                unsyncedSignOutAck = false
                                showSignOutConfirm = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                        ) {
                            Text("Sign out")
                        }
                    } else {
                        Button(
                            onClick = {
                                showAccountSettingsSheet = false
                                googleSignIn()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                        ) {
                            Text("Sign in")
                        }
                    }
                }
            }
        }
    }

    // Help & About Sheet
    if (showHelpAboutSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHelpAboutSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "About CricHub",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "Ad-free grassroots cricket scoring, tournaments, permanent player IDs, and NRR tables · English, বাংলা & हिन्दी · Version 1.0",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = {
                        showHelpAboutSheet = false
                        onReplayWelcome()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize(),
                ) {
                    Text("Replay welcome journey")
                }
            }
        }
    }

    // Sign Out Confirmation Dialog (with explicit unsynced data warning + confirmation checkbox)
    if (showSignOutConfirm) {
        val requiresUnsyncedAck = pendingSyncCount > 0
        AlertDialog(
            onDismissRequest = { if (!isSigningOut) showSignOutConfirm = false },
            modifier = Modifier.testTag("profile_signout_confirm_dialog"),
            title = {
                Text(
                    text = stringResource(R.string.auth_sign_out_warning_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.auth_sign_out_warning_body),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (requiresUnsyncedAck) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.auth_sign_out_pending_sync_note, pendingSyncCount),
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                TextButton(
                                    onClick = { onSyncNow() },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Text("Sync pending changes first")
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { unsyncedSignOutAck = !unsyncedSignOutAck }
                                .minimumInteractiveComponentSize()
                                .testTag("profile_signout_unsynced_ack"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = unsyncedSignOutAck,
                                onCheckedChange = { unsyncedSignOutAck = it },
                            )
                            Text(
                                text = "I understand $pendingSyncCount unsynchronized local change(s) may be cleared.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            },
            dismissButton = {
                if (!isSigningOut) {
                    TextButton(
                        onClick = { showSignOutConfirm = false },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isSigningOut = true
                        scope.launch {
                            GoogleAuthHelper.signOut(
                                credentialManager = credentialManager,
                                scope = scope,
                                onBeforeSignOut = onBeforeSignOut,
                                onSignOutComplete = {
                                    isSigningOut = false
                                    showSignOutConfirm = false
                                    onSignedOut()
                                },
                            )
                        }
                    },
                    enabled = !isSigningOut && (!requiresUnsyncedAck || unsyncedSignOutAck),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_signout_button"),
                ) {
                    if (isSigningOut) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onError,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (isSigningOut) {
                            stringResource(R.string.auth_sign_out_clearing_data)
                        } else {
                            stringResource(R.string.auth_sign_out_confirm)
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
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
private fun ProfileSectionBand(title: String) {
    val semantic = CricHubThemeTokens.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(semantic.mintTint)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProfileActivityMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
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
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProfileFlatListRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = CricHubIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun ProfilePreferenceRow(
    icon: ImageVector,
    title: String,
    value: String?,
    onClick: () -> Unit,
    testTag: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (!value.isNullOrBlank()) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = CricHubIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun AccountDetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
