package com.crichub.app.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.common.QrCodeCanvas
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubChipTab
import com.crichub.app.core.designsystem.CricHubFlowTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.designsystem.PlayerSearchDialog
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.domain.scoring.PlayerCareerStats
import com.crichub.app.domain.scoring.PlayerMatchHistoryItem
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayerRole
import com.crichub.app.domain.scoring.ProfileOwnershipStatus
import com.crichub.app.domain.scoring.StatsFormatFilter
import com.crichub.app.ui.theme.CoinGold
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ForestHero
import com.crichub.app.ui.theme.PitchEmerald
import com.crichub.app.ui.theme.ScoreBigTextStyle
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun PlayerProfileScreen(
    profile: PlayerProfile?,
    careerStats: PlayerCareerStats?,
    defaultUserName: String = "",
    selectedFormat: StatsFormatFilter = StatsFormatFilter.ALL,
    selectedTeamFilter: String? = null,
    onFilterChange: (StatsFormatFilter, String?) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onSaveProfile: suspend (
        existingId: String?,
        fullName: String,
        nickname: String?,
        city: String?,
        role: PlayerRole,
        battingStyle: String,
        bowlingArm: String,
        bowlingStyle: String,
        preferredFormat: String,
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onSearchProfiles: suspend (String) -> List<PlayerProfile> = { emptyList() },
    onSelectExistingProfile: (PlayerProfile) -> Unit = {},
    onClaimProfile: suspend (targetPlayerId: String, contact: String) -> Result<PlayerProfile> = { _, _ -> Result.failure(IllegalStateException("Unavailable")) },
    onMergeProfile: suspend (duplicatePublicId: String) -> Result<String> = { Result.failure(IllegalStateException("Unavailable")) },
    onOpenMatch: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = CricHubThemeTokens.colors

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateOrEditDialog by remember { mutableStateOf(false) }
    var showFindToClaimDialog by remember { mutableStateOf(false) }
    var claimTargetProfile by remember { mutableStateOf<PlayerProfile?>(null) }
    var showMergeDialog by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }

    var claimContactInput by remember { mutableStateOf("") }
    var duplicateIdInput by remember { mutableStateOf("") }
    var feedbackMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) } // isError to text

    Scaffold(
        topBar = {
            CricHubFlowTopBar(
                onBack = onBack,
                onClose = onBack,
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.systemBarsPadding(),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (feedbackMessage != null) {
                val (isError, msg) = feedbackMessage!!
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isError) semantic.wicketBg else semantic.mintTint,
                    border = BorderStroke(1.dp, if (isError) semantic.wicketBorder else PitchEmerald.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isError) semantic.wicket else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { feedbackMessage = null }) {
                            Text("Dismiss")
                        }
                    }
                }
            }

            if (profile == null || careerStats == null) {
                // Onboarding empty state for users who haven't created or claimed a permanent player ID yet
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = semantic.scoreboardBg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "PERMANENT CRICKET IDENTITY",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                            color = CoinGold,
                        )
                        Text(
                            text = "Claim your CricHub Player ID",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = semantic.scoreboardText,
                        )
                        Text(
                            text = "Create your personal player card with a unique CH-XXXXXX code & QR badge, or search for an existing scorer-created profile to claim your stats.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = semantic.scoreboardMuted,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = { showCreateOrEditDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("create_player_profile_btn"),
                        ) {
                            Text("Create My Player Profile", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { showFindToClaimDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, semantic.scoreboardText.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("find_claim_profile_btn"),
                        ) {
                            Text("Find & Claim Existing Profile", color = semantic.scoreboardText, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                // Digital Player Identity Hero Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = semantic.scoreboardBg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(PitchEmerald),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = profile.fullName.take(2).uppercase(),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = semantic.scoreboardText,
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (!profile.nickname.isNullOrBlank()) "${profile.fullName} (${profile.nickname})" else profile.fullName,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = semantic.scoreboardText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = PitchEmerald.copy(alpha = 0.25f),
                                        ) {
                                            Text(
                                                text = profile.publicPlayerId,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFamily = ScoreMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = 0.8.sp,
                                                ),
                                                color = CoinGold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = semantic.scoreboardText.copy(alpha = 0.12f),
                                        ) {
                                            Text(
                                                text = profile.ownershipStatus.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantic.scoreboardText,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            Row {
                                IconButton(
                                    onClick = { showCreateOrEditDialog = true },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("edit_player_profile_btn"),
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit profile", tint = semantic.scoreboardText)
                                }
                                IconButton(
                                    onClick = { showQrDialog = true },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("player_qr_button"),
                                ) {
                                    Icon(CricHubIcons.QrCode, contentDescription = "QR Code", tint = semantic.scoreboardText)
                                }
                            }
                        }

                        HorizontalDivider(color = semantic.scoreboardText.copy(alpha = 0.14f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            ProfileMetaColumn("ROLE", profile.playingRole.label)
                            ProfileMetaColumn("BATTING", profile.battingStyle)
                            ProfileMetaColumn("LOCATION", profile.city ?: profile.country)
                        }
                    }
                }

                // Format & Team Filters
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatsFormatFilter.entries.forEach { filter ->
                            val chipLabel = when (filter) {
                                StatsFormatFilter.ALL -> stringResource(R.string.playing_format_all)
                                StatsFormatFilter.SHORT_TO_LONG -> stringResource(R.string.playing_format_short_to_long)
                                StatsFormatFilter.FULL_FAIR_ACTION -> stringResource(R.string.playing_format_full_fair_action)
                                StatsFormatFilter.BOX_CRICKET -> stringResource(R.string.playing_format_box_cricket)
                                StatsFormatFilter.CUSTOM -> stringResource(R.string.playing_format_custom)
                                StatsFormatFilter.TENNIS -> stringResource(R.string.stats_filter_tennis)
                                StatsFormatFilter.LEATHER -> stringResource(R.string.stats_filter_leather)
                                StatsFormatFilter.TOURNAMENT -> stringResource(R.string.stats_filter_tournament)
                            }
                            FilterChip(
                                selected = selectedFormat == filter,
                                onClick = { onFilterChange(filter, selectedTeamFilter) },
                                label = { Text(chipLabel) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("stats_format_filter_${filter.name.lowercase()}"),
                            )
                        }
                    }
                    if (careerStats.teamsRepresented.size > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = selectedTeamFilter == null,
                                onClick = { onFilterChange(selectedFormat, null) },
                                label = { Text("All Teams") },
                            )
                            careerStats.teamsRepresented.forEach { t ->
                                FilterChip(
                                    selected = selectedTeamFilter == t.teamName,
                                    onClick = { onFilterChange(selectedFormat, t.teamName) },
                                    label = { Text(t.teamName) },
                                )
                            }
                        }
                    }
                }

                // Stat Summary Cards Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatMetricBox(
                        label = if (careerStats.ongoingMatchesPlayed > 0) "Completed (+${careerStats.ongoingMatchesPlayed} live)" else "Matches",
                        value = "${careerStats.completedMatchesPlayed}",
                        modifier = Modifier.weight(1f),
                    )
                    StatMetricBox(
                        label = "Total Runs",
                        value = "${careerStats.totalRuns}",
                        modifier = Modifier.weight(1f),
                    )
                    StatMetricBox(
                        label = "Wickets",
                        value = "${careerStats.wicketsTaken}",
                        modifier = Modifier.weight(1f),
                    )
                }

                // Tab Navigation
                val tabs = listOf("Overview", "Batting", "Bowling", "Fielding", "Matches", "Teams", "Milestones")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tabs.forEachIndexed { idx, label ->
                        CricHubChipTab(
                            label = label,
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            showCheckmark = false,
                        )
                    }
                }

                when (selectedTab) {
                    0 -> OverviewTab(careerStats)
                    1 -> BattingTab(careerStats)
                    2 -> BowlingTab(careerStats)
                    3 -> FieldingTab(careerStats)
                    4 -> MatchesTab(careerStats.matchHistory, onOpenMatch = onOpenMatch)
                    5 -> TeamsTab(careerStats)
                    6 -> MilestonesTab(careerStats)
                }

                // Claim, Share Card & Merge Profile Options
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (profile.ownershipStatus != ProfileOwnershipStatus.CLAIMED) {
                        OutlinedButton(
                            onClick = { claimTargetProfile = profile },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Text("Claim Profile", fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val uri = CardShareManager.renderAndSharePlayerCard(context, profile, careerStats)
                                    CardShareManager.launchImageShare(
                                        context,
                                        uri,
                                        "${profile.fullName} (${profile.publicPlayerId}) • CricHub Player Card",
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share Card", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    OutlinedButton(
                        onClick = { showMergeDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text("Merge Duplicate", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showQrDialog && profile != null && careerStats != null) {
        val qrPayload = "crichub://player/${profile.publicPlayerId}"
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            title = { Text("Player Identity QR") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = semantic.scoreboardBg,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(profile.fullName, style = MaterialTheme.typography.titleLarge, color = semantic.scoreboardText)
                            Text(
                                profile.publicPlayerId,
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = ScoreMonoFontFamily),
                                color = CoinGold,
                            )
                            QrCodeCanvas(
                                data = qrPayload,
                                modifier = Modifier.size(180.dp),
                            )
                            Text(
                                text = qrPayload,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = ScoreMonoFontFamily),
                                color = semantic.scoreboardText.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val uri = CardShareManager.renderAndSharePlayerCard(context, profile, careerStats)
                            CardShareManager.launchImageShare(
                                context,
                                uri,
                                "${profile.fullName} (${profile.publicPlayerId}) • CricHub Player Card",
                            )
                        }
                    },
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Identity Card")
                }
            },
            dismissButton = {
                TextButton(onClick = { showQrDialog = false }) { Text("Close") }
            },
        )
    }

    if (showCreateOrEditDialog) {
        ProfileEditorDialog(
            existing = profile,
            defaultName = defaultUserName,
            onDismiss = { showCreateOrEditDialog = false },
            onSave = { name, nick, city, role, batStyle, bowlArm, bowlStyle, format ->
                showCreateOrEditDialog = false
                scope.launch {
                    onSaveProfile(profile?.id, name, nick, city, role, batStyle, bowlArm, bowlStyle, format)
                    feedbackMessage = false to if (profile == null) "Player profile created." else "Player profile updated."
                }
            },
        )
    }

    if (showFindToClaimDialog) {
        PlayerSearchDialog(
            onDismiss = { showFindToClaimDialog = false },
            onSearchQuery = onSearchProfiles,
            onSelectPlayer = { chosen ->
                showFindToClaimDialog = false
                if (chosen.ownershipStatus == ProfileOwnershipStatus.CLAIMED) {
                    onSelectExistingProfile(chosen)
                } else {
                    claimTargetProfile = chosen
                }
            },
        )
    }

    if (claimTargetProfile != null) {
        val target = claimTargetProfile!!
        AlertDialog(
            onDismissRequest = { claimTargetProfile = null },
            title = { Text("Claim Player Profile") },
            text = {
                DismissFocusContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Enter your mobile number or email to claim ${target.fullName} (${target.publicPlayerId}).")
                        CricHubOutlinedTextField(
                            value = claimContactInput,
                            onValueChange = { claimContactInput = it },
                            placeholder = { Text("Mobile number or Email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = claimContactInput.trim()
                        if (clean.isNotBlank()) {
                            claimTargetProfile = null
                            scope.launch {
                                val res = onClaimProfile(target.id, clean)
                                res.onSuccess { claimed ->
                                    onSelectExistingProfile(claimed)
                                    feedbackMessage = false to "Claim submitted for ${claimed.publicPlayerId}."
                                }.onFailure { err ->
                                    feedbackMessage = true to (err.message ?: "Could not claim profile.")
                                }
                            }
                        }
                    },
                    enabled = claimContactInput.trim().isNotBlank(),
                ) {
                    Text("Submit Claim")
                }
            },
            dismissButton = {
                TextButton(onClick = { claimTargetProfile = null }) { Text("Cancel") }
            },
        )
    }

    if (showMergeDialog) {
        AlertDialog(
            onDismissRequest = { showMergeDialog = false },
            title = { Text("Merge Duplicate Profile") },
            text = {
                DismissFocusContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Enter the duplicate CricHub Player ID (e.g. CH-9Y38X2) to merge its matches and memberships into this profile.")
                        CricHubOutlinedTextField(
                            value = duplicateIdInput,
                            onValueChange = { duplicateIdInput = it },
                            placeholder = { Text("e.g. CH-9Y38X2") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = duplicateIdInput.trim()
                        if (clean.isNotBlank()) {
                            showMergeDialog = false
                            scope.launch {
                                val res = onMergeProfile(clean)
                                res.onSuccess { msg ->
                                    duplicateIdInput = ""
                                    feedbackMessage = false to msg
                                }.onFailure { err ->
                                    feedbackMessage = true to (err.message ?: "Merge could not be completed.")
                                }
                            }
                        }
                    },
                    enabled = duplicateIdInput.trim().isNotBlank(),
                ) {
                    Text("Merge Profile")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMergeDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ProfileMetaColumn(label: String, value: String) {
    val semantic = CricHubThemeTokens.colors
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = semantic.scoreboardMuted)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = semantic.scoreboardText,
        )
    }
}

@Composable
private fun OverviewTab(careerStats: PlayerCareerStats) {
    val semantic = CricHubThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CricHubCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Career Performance Summary", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                HorizontalDivider(color = semantic.cardBorder)
                StatRow("Batting Average", String.format(Locale.US, "%.2f", careerStats.battingAverage))
                StatRow("Batting Strike Rate", String.format(Locale.US, "%.2f", careerStats.strikeRate))
                StatRow("Highest Score", "${careerStats.highestScore}")
                StatRow("Fours / Sixes", "${careerStats.fours} / ${careerStats.sixes}")
                StatRow("Best Bowling", careerStats.bestBowlingFormatted)
                StatRow("Economy Rate", if (careerStats.legalBallsBowled > 0) String.format(Locale.US, "%.2f", careerStats.economyRate) else "N/A")
                StatRow("Catches / Run Outs / Stumpings", "${careerStats.catches} / ${careerStats.runOuts} / ${careerStats.stumpings}")
                StatRow("Player of Match / Tournaments", "${careerStats.playerOfMatchCount} / ${careerStats.tournamentsPlayed}")
            }
        }
        if (careerStats.recentBattingForm.isNotEmpty() || careerStats.recentBowlingForm.isNotEmpty()) {
            CricHubCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Recent Form (Last 5)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    if (careerStats.recentBattingForm.isNotEmpty()) {
                        Text(
                            "Batting runs: ${careerStats.recentBattingForm.joinToString(" • ")}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScoreMonoFontFamily),
                        )
                    }
                    if (careerStats.recentBowlingForm.isNotEmpty()) {
                        Text(
                            "Bowling wickets: ${careerStats.recentBowlingForm.joinToString(" • ") { "${it}W" }}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScoreMonoFontFamily),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BattingTab(careerStats: PlayerCareerStats) {
    val semantic = CricHubThemeTokens.colors
    CricHubCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Batting Statistics", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            HorizontalDivider(color = semantic.cardBorder)
            StatRow("Innings Batted", "${careerStats.inningsBatated}")
            StatRow("Runs Scored", "${careerStats.totalRuns}")
            StatRow("Balls Faced", "${careerStats.ballsFaced}")
            StatRow("Not Outs", "${careerStats.notOuts}")
            StatRow("Highest Score", "${careerStats.highestScore}")
            StatRow("Batting Average", String.format(Locale.US, "%.2f", careerStats.battingAverage))
            StatRow("Batting Strike Rate", String.format(Locale.US, "%.2f", careerStats.strikeRate))
            StatRow("Fours / Sixes", "${careerStats.fours} / ${careerStats.sixes}")
            StatRow("50s / 100s / Ducks", "${careerStats.fifties} / ${careerStats.hundreds} / ${careerStats.ducks}")
        }
    }
}

@Composable
private fun BowlingTab(careerStats: PlayerCareerStats) {
    val semantic = CricHubThemeTokens.colors
    CricHubCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Bowling Statistics", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            HorizontalDivider(color = semantic.cardBorder)
            StatRow("Bowling Innings", "${careerStats.bowlingInnings}")
            StatRow("Overs Bowled", careerStats.oversBowledFormatted)
            StatRow("Wickets Taken", "${careerStats.wicketsTaken}")
            StatRow("Runs Conceded", "${careerStats.runsConceded}")
            StatRow("Maidens", "${careerStats.maidens}")
            StatRow("Best Bowling", careerStats.bestBowlingFormatted)
            StatRow("Economy Rate", if (careerStats.legalBallsBowled > 0) String.format(Locale.US, "%.2f", careerStats.economyRate) else "N/A")
            StatRow("Bowling Average", if (careerStats.wicketsTaken > 0) String.format(Locale.US, "%.2f", careerStats.bowlingAverage) else "N/A")
            StatRow("Bowling Strike Rate", if (careerStats.wicketsTaken > 0) String.format(Locale.US, "%.1f", careerStats.bowlingStrikeRate) else "N/A")
            StatRow("3W / 5W Hauls", "${careerStats.threeWicketHauls} / ${careerStats.fiveWicketHauls}")
        }
    }
}

@Composable
private fun FieldingTab(careerStats: PlayerCareerStats) {
    val semantic = CricHubThemeTokens.colors
    CricHubCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Fielding & Impact", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            HorizontalDivider(color = semantic.cardBorder)
            StatRow("Catches", "${careerStats.catches}")
            StatRow("Run Outs", "${careerStats.runOuts}")
            StatRow("Stumpings", "${careerStats.stumpings}")
            StatRow("Total Fielding Dismissals", "${careerStats.catches + careerStats.runOuts + careerStats.stumpings}")
            StatRow("Player of the Match Awards", "${careerStats.playerOfMatchCount}")
        }
    }
}

@Composable
private fun MatchesTab(
    history: List<PlayerMatchHistoryItem>,
    onOpenMatch: ((String) -> Unit)?,
) {
    if (history.isEmpty()) {
        CricHubCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("No linked matches yet", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text(
                    "Link your CricHub Player ID inside a Team Roster or live match's Manage Squad sheet to record official match history.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        history.forEach { item ->
            val formatText = playingFormatDisplayName(context, item.playingFormat)
            CricHubCard(onClick = if (onOpenMatch != null) ({ onOpenMatch(item.matchId) }) else null) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                        Text(
                            text = if (item.isCompleted) item.dateLabel else "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else PitchEmerald,
                        )
                    }
                    Text(
                        "${item.teamRepresented} vs ${item.opponentTeam} • $formatText • ${item.ballType.displayName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val perfParts = buildList {
                        if (item.battingRuns != null && item.battingBalls != null) {
                            val star = if (item.wasOut) "" else "*"
                            add("Bat: ${item.battingRuns}$star (${item.battingBalls})")
                        }
                        if (item.bowlingWickets != null && item.bowlingRuns != null) {
                            add("Bowl: ${item.bowlingWickets}/${item.bowlingRuns} (${item.bowlingOvers ?: "0.0"})")
                        }
                        if (item.isPlayerOfMatch) add("PoM")
                    }
                    if (perfParts.isNotEmpty()) {
                        Text(
                            perfParts.joinToString("  •  "),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(item.resultText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun TeamsTab(careerStats: PlayerCareerStats) {
    if (careerStats.teamsRepresented.isEmpty()) {
        CricHubCard {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("No team history yet", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text(
                    "Join a saved team roster or play a linked match to see teams represented here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        careerStats.teamsRepresented.forEach { team ->
            CricHubCard {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(team.teamName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            buildString {
                                append(team.teamRole ?: "PLAYER")
                                if (team.isActiveMembership) append(" • Active Roster")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (team.isActiveMembership) PitchEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "${team.matches}M • ${team.runs}R • ${team.wickets}W",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = ScoreMonoFontFamily),
                    )
                }
            }
        }
    }
}

@Composable
private fun MilestonesTab(careerStats: PlayerCareerStats) {
    val badges = buildList {
        if (careerStats.completedMatchesPlayed >= 1) add("Match Debut" to "Completed at least 1 linked official match")
        if (careerStats.totalRuns >= 100) add("100 Career Runs" to "Scored ${careerStats.totalRuns} career runs")
        if (careerStats.fifties >= 1) add("Half-Centurion" to "${careerStats.fifties} fifty+ knock(s)")
        if (careerStats.hundreds >= 1) add("Centurion" to "${careerStats.hundreds} century knock(s)")
        if (careerStats.threeWicketHauls >= 1) add("Strike Bowler" to "${careerStats.threeWicketHauls} 3-wicket haul(s)")
        if (careerStats.fiveWicketHauls >= 1) add("Five-For Club" to "${careerStats.fiveWicketHauls} 5-wicket haul(s)")
        if (careerStats.playerOfMatchCount >= 1) add("Match Winner" to "${careerStats.playerOfMatchCount} Player of the Match award(s)")
        if (careerStats.teamsRepresented.any { it.isActiveMembership }) add("Squad Regular" to "Active member in a saved team")
    }
    CricHubCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Achievements & Milestones", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            if (badges.isEmpty()) {
                Text(
                    "Complete linked matches to unlock batting, bowling, and match-winner milestones.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                badges.forEach { (title, desc) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CricHubThemeTokens.colors.mintTint,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = PitchEmerald)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileEditorDialog(
    existing: PlayerProfile?,
    defaultName: String,
    onDismiss: () -> Unit,
    onSave: (
        fullName: String,
        nickname: String?,
        city: String?,
        role: PlayerRole,
        battingStyle: String,
        bowlingArm: String,
        bowlingStyle: String,
        preferredFormat: String,
    ) -> Unit,
) {
    var fullName by remember { mutableStateOf(existing?.fullName ?: defaultName) }
    var nickname by remember { mutableStateOf(existing?.nickname.orEmpty()) }
    var city by remember { mutableStateOf(existing?.city.orEmpty()) }
    var role by remember { mutableStateOf(existing?.playingRole ?: PlayerRole.ALL_ROUNDER) }
    var battingStyle by remember { mutableStateOf(existing?.battingStyle ?: "Right-handed") }
    var bowlingArm by remember { mutableStateOf(existing?.bowlingArm ?: "Right-arm") }
    var bowlingStyle by remember { mutableStateOf(existing?.bowlingStyle ?: "Medium") }
    var preferredFormat by remember { mutableStateOf(existing?.preferredFormat ?: "Tennis Ball") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Create Player Profile" else "Edit Player Profile") },
        text = {
            DismissFocusContainer {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CricHubOutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CricHubOutlinedTextField(
                        value = nickname,
                        onValueChange = { nickname = it },
                        label = { Text("Nickname (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CricHubOutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("City / Ground") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                Text("Playing Role", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PlayerRole.entries.forEach { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.label) })
                    }
                }
                Text("Batting Hand", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Right-handed", "Left-handed").forEach { style ->
                        FilterChip(selected = battingStyle == style, onClick = { battingStyle = style }, label = { Text(style) })
                    }
                }
                Text("Bowling", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("Right-arm", "Left-arm").forEach { arm ->
                        FilterChip(selected = bowlingArm == arm, onClick = { bowlingArm = arm }, label = { Text(arm) })
                    }
                    listOf("Fast", "Medium", "Spin").forEach { st ->
                        FilterChip(selected = bowlingStyle == st, onClick = { bowlingStyle = st }, label = { Text(st) })
                    }
                }
                Text("Preferred Ball", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Tennis Ball", "Leather Ball").forEach { fmt ->
                            FilterChip(selected = preferredFormat == fmt, onClick = { preferredFormat = fmt }, label = { Text(fmt) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = fullName.trim()
                    if (clean.isNotBlank()) {
                        onSave(
                            clean,
                            nickname.trim().takeIf { it.isNotBlank() },
                            city.trim().takeIf { it.isNotBlank() },
                            role,
                            battingStyle,
                            bowlingArm,
                            bowlingStyle,
                            preferredFormat,
                        )
                    }
                },
                enabled = fullName.trim().isNotBlank(),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun StatMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                style = ScoreBigTextStyle.copy(fontSize = 24.sp),
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = ScoreMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
