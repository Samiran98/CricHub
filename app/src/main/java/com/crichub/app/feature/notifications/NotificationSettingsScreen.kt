package com.crichub.app.feature.notifications

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import com.crichub.app.R
import com.crichub.app.core.common.findActivity
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubChipTab
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubPeriodTitle
import com.crichub.app.core.designsystem.SelectablePlayingFormats
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.core.notifications.CricHubNotificationNotifier
import com.crichub.app.domain.notifications.NotificationPreferences
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.ui.theme.CricHubThemeTokens

@Composable
fun NotificationSettingsScreen(
    preferences: NotificationPreferences,
    locationLabel: String,
    userLatitude: Double?,
    userLongitude: Double?,
    onUpdatePreferences: ((NotificationPreferences) -> NotificationPreferences) -> Unit,
    onOpenLocationPicker: () -> Unit,
    onBack: () -> Unit,
    hasNotificationPermissionOverride: Boolean? = null,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val semantic = CricHubThemeTokens.colors

    var hasSystemPermission by remember(hasNotificationPermissionOverride) {
        mutableStateOf(
            hasNotificationPermissionOverride ?: CricHubNotificationNotifier.hasPostNotificationPermission(context)
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasSystemPermission = granted
    }

    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val shouldRationale = activity != null && ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.POST_NOTIFICATIONS,
            )
            if (!hasSystemPermission && !shouldRationale) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val hasValidLocation = userLatitude != null && userLongitude != null

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("notification_settings_back_btn"),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.ChevronLeft,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        CricHubPeriodTitle(
                            text = stringResource(R.string.notification_settings_title),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 21.sp,
                            ),
                        )
                    }
                    HorizontalDivider(color = semantic.cardBorder)
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .testTag("notification_settings_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Text(
                        text = stringResource(R.string.notification_settings_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Contextual push permission notice when disabled on Android 13+
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasSystemPermission) {
                    item(key = "push_permission_banner") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = semantic.mintTint,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("notif_settings_permission_banner"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = CricHubIcons.Bell,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.notification_settings_permission_banner_title),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = stringResource(R.string.notification_settings_permission_banner_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Button(
                                    onClick = requestNotificationPermission,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("notif_settings_allow_push_btn"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.notification_settings_permission_allow),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                        }
                    }
                }

                // 1. Nearby tournaments matching configuration
                item(key = "nearby_tournaments_card") {
                    CricHubCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.notification_settings_nearby_section),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.notification_settings_nearby_toggle),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                    Text(
                                        text = stringResource(R.string.notification_settings_nearby_toggle_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = preferences.nearbyTournamentsEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdatePreferences { it.copy(nearbyTournamentsEnabled = enabled) }
                                    },
                                    modifier = Modifier.testTag("notif_settings_nearby_switch"),
                                )
                            }

                            if (preferences.nearbyTournamentsEnabled) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (hasValidLocation) semantic.mintTint else semantic.gold.copy(alpha = 0.14f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (hasValidLocation) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                        } else {
                                            semantic.gold.copy(alpha = 0.35f)
                                        },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag(
                                            if (hasValidLocation) {
                                                "notif_settings_location_active_banner"
                                            } else {
                                                "notif_settings_location_unavailable_banner"
                                            }
                                        ),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = CricHubIcons.Pin,
                                                contentDescription = null,
                                                tint = if (hasValidLocation) MaterialTheme.colorScheme.primary else semantic.gold,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = if (hasValidLocation) {
                                                    stringResource(
                                                        R.string.notification_settings_location_active,
                                                        locationLabel.ifBlank { "Selected area" },
                                                        preferences.nearbyDistanceKm,
                                                    )
                                                } else {
                                                    stringResource(R.string.notification_settings_location_unavailable)
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                        if (!hasValidLocation) {
                                            TextButton(
                                                onClick = onOpenLocationPicker,
                                                modifier = Modifier.minimumInteractiveComponentSize(),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.action_update),
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                )
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = stringResource(R.string.notification_settings_distance_label),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    NotificationPreferences.SUPPORTED_DISTANCES_KM.forEach { km ->
                                        CricHubChipTab(
                                            label = stringResource(R.string.notification_settings_distance_km, km),
                                            selected = preferences.nearbyDistanceKm == km,
                                            onClick = {
                                                onUpdatePreferences { it.copy(nearbyDistanceKm = km) }
                                            },
                                            showCheckmark = false,
                                            modifier = Modifier.testTag("notif_settings_distance_$km"),
                                        )
                                    }
                                }

                                Text(
                                    text = stringResource(R.string.notification_settings_format_label),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CricHubChipTab(
                                        label = stringResource(R.string.notification_settings_any_format),
                                        selected = preferences.preferredFormat == null,
                                        onClick = { onUpdatePreferences { it.copy(preferredFormat = null) } },
                                        showCheckmark = false,
                                        modifier = Modifier.testTag("notif_settings_format_any"),
                                    )
                                    SelectablePlayingFormats.forEach { format ->
                                        CricHubChipTab(
                                            label = playingFormatDisplayName(context, format),
                                            selected = preferences.preferredFormat == format,
                                            onClick = { onUpdatePreferences { it.copy(preferredFormat = format) } },
                                            showCheckmark = false,
                                            modifier = Modifier.testTag("notif_settings_format_${format.name.lowercase()}"),
                                        )
                                    }
                                }

                                Text(
                                    text = stringResource(R.string.notification_settings_ball_label),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CricHubChipTab(
                                        label = stringResource(R.string.notification_settings_any_ball),
                                        selected = preferences.preferredBallType == null,
                                        onClick = { onUpdatePreferences { it.copy(preferredBallType = null) } },
                                        showCheckmark = false,
                                        modifier = Modifier.testTag("notif_settings_ball_any"),
                                    )
                                    BallType.entries.forEach { ball ->
                                        CricHubChipTab(
                                            label = ball.displayName,
                                            selected = preferences.preferredBallType == ball,
                                            onClick = { onUpdatePreferences { it.copy(preferredBallType = ball) } },
                                            showCheckmark = false,
                                            modifier = Modifier.testTag("notif_settings_ball_${ball.name.lowercase()}"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Categories & Push controls
                item(key = "categories_card") {
                    CricHubCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.notification_settings_categories_section),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = stringResource(R.string.notification_settings_push_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            CategoryPreferenceRow(
                                title = stringResource(R.string.notification_settings_cat_nearby),
                                description = stringResource(R.string.notification_settings_nearby_toggle_desc),
                                inAppEnabled = preferences.nearbyTournamentsEnabled,
                                onToggleInApp = { enabled ->
                                    onUpdatePreferences { it.copy(nearbyTournamentsEnabled = enabled) }
                                },
                                pushEnabled = preferences.pushNearbyTournaments,
                                onTogglePush = { enabled ->
                                    onUpdatePreferences { it.copy(pushNearbyTournaments = enabled) }
                                },
                                testTagPrefix = "cat_nearby",
                            )
                            HorizontalDivider(color = semantic.cardBorder)

                            CategoryPreferenceRow(
                                title = stringResource(R.string.notification_settings_cat_match_reminders),
                                description = stringResource(R.string.notification_settings_cat_match_reminders_desc),
                                inAppEnabled = preferences.matchRemindersEnabled,
                                onToggleInApp = { enabled ->
                                    onUpdatePreferences { it.copy(matchRemindersEnabled = enabled) }
                                },
                                pushEnabled = preferences.pushMatchReminders,
                                onTogglePush = { enabled ->
                                    onUpdatePreferences { it.copy(pushMatchReminders = enabled) }
                                },
                                testTagPrefix = "cat_match_reminders",
                            )
                            HorizontalDivider(color = semantic.cardBorder)

                            CategoryPreferenceRow(
                                title = stringResource(R.string.notification_settings_cat_live_results),
                                description = stringResource(R.string.notification_settings_cat_live_results_desc),
                                inAppEnabled = preferences.liveMatchAndResultEnabled,
                                onToggleInApp = { enabled ->
                                    onUpdatePreferences { it.copy(liveMatchAndResultEnabled = enabled) }
                                },
                                pushEnabled = preferences.pushLiveMatchAndResults,
                                onTogglePush = { enabled ->
                                    onUpdatePreferences { it.copy(pushLiveMatchAndResults = enabled) }
                                },
                                testTagPrefix = "cat_live_results",
                            )
                            HorizontalDivider(color = semantic.cardBorder)

                            CategoryPreferenceRow(
                                title = stringResource(R.string.notification_settings_cat_team_activity),
                                description = stringResource(R.string.notification_settings_cat_team_activity_desc),
                                inAppEnabled = preferences.teamActivityEnabled,
                                onToggleInApp = { enabled ->
                                    onUpdatePreferences { it.copy(teamActivityEnabled = enabled) }
                                },
                                pushEnabled = preferences.pushTeamActivity,
                                onTogglePush = { enabled ->
                                    onUpdatePreferences { it.copy(pushTeamActivity = enabled) }
                                },
                                testTagPrefix = "cat_team_activity",
                            )
                            HorizontalDivider(color = semantic.cardBorder)

                            CategoryPreferenceRow(
                                title = stringResource(R.string.notification_settings_cat_tournament_mgmt),
                                description = stringResource(R.string.notification_settings_cat_tournament_mgmt_desc),
                                inAppEnabled = preferences.tournamentManagementEnabled,
                                onToggleInApp = { enabled ->
                                    onUpdatePreferences { it.copy(tournamentManagementEnabled = enabled) }
                                },
                                pushEnabled = preferences.pushTournamentManagement,
                                onTogglePush = { enabled ->
                                    onUpdatePreferences { it.copy(pushTournamentManagement = enabled) }
                                },
                                testTagPrefix = "cat_tournament_mgmt",
                            )
                            HorizontalDivider(color = semantic.cardBorder)

                            CategoryPreferenceRow(
                                title = stringResource(R.string.notification_settings_cat_achievements),
                                description = stringResource(R.string.notification_settings_cat_achievements_desc),
                                inAppEnabled = preferences.personalAchievementsEnabled,
                                onToggleInApp = { enabled ->
                                    onUpdatePreferences { it.copy(personalAchievementsEnabled = enabled) }
                                },
                                pushEnabled = preferences.pushPersonalAchievements,
                                onTogglePush = { enabled ->
                                    onUpdatePreferences { it.copy(pushPersonalAchievements = enabled) }
                                },
                                testTagPrefix = "cat_achievements",
                            )
                            HorizontalDivider(color = semantic.cardBorder)

                            CategoryPreferenceRow(
                                title = stringResource(R.string.notification_settings_cat_system),
                                description = stringResource(R.string.notification_settings_cat_system_desc),
                                inAppEnabled = preferences.systemUpdatesEnabled,
                                onToggleInApp = { enabled ->
                                    onUpdatePreferences { it.copy(systemUpdatesEnabled = enabled) }
                                },
                                pushEnabled = preferences.pushSystemUpdates,
                                onTogglePush = { enabled ->
                                    onUpdatePreferences { it.copy(pushSystemUpdates = enabled) }
                                },
                                testTagPrefix = "cat_system",
                            )

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !hasSystemPermission) {
                                Spacer(modifier = Modifier.height(2.dp))
                                TextButton(
                                    onClick = {
                                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        }
                                        runCatching { context.startActivity(intent) }
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Text(stringResource(R.string.notification_settings_push_section))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryPreferenceRow(
    title: String,
    description: String,
    inAppEnabled: Boolean,
    onToggleInApp: (Boolean) -> Unit,
    pushEnabled: Boolean,
    onTogglePush: (Boolean) -> Unit,
    testTagPrefix: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = inAppEnabled,
                onCheckedChange = onToggleInApp,
                modifier = Modifier.testTag("${testTagPrefix}_inapp_switch"),
            )
        }

        if (inAppEnabled) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = pushEnabled,
                    onClick = { onTogglePush(!pushEnabled) },
                    label = {
                        Text(
                            text = "${stringResource(R.string.notification_settings_push_toggle)}: ${if (pushEnabled) "On" else "Off"}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        )
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${testTagPrefix}_push_chip"),
                )
            }
        }
    }
}
