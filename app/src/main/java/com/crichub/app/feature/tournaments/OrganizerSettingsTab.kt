package com.crichub.app.feature.tournaments

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.PlayingFormatBadge
import com.crichub.app.core.designsystem.PlayingFormatSelectorCards
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.SquadPolicy
import com.crichub.app.domain.scoring.StatusTransitionValidation
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentRole
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.formatInr
import com.crichub.app.ui.theme.CricHubThemeTokens
import kotlinx.coroutines.launch

private enum class SettingsCategoryFilter(val label: String) {
    ALL("All"),
    GENERAL("General & Status"),
    REGISTRATION("Registration & Squads"),
    MATCHES("Fixtures & Rules"),
    VISIBILITY("Public Visibility"),
    DANGER("Danger Zone"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrganizerSettingsTab(
    overview: TournamentOverview,
    userRole: TournamentRole = TournamentRole.OWNER,
    onSaveSettings: suspend (
        name: String,
        status: TournamentStatus,
        organizerContactName: String,
        organizerMobile: String,
        squadPolicy: SquadPolicy,
        registrationOpen: Boolean,
        fixturesPublished: Boolean,
        publicShowPhone: Boolean,
        publicShowWhatsapp: Boolean,
        publicShowName: Boolean,
        coOrganizerUids: List<String>,
        playingFormat: PlayingFormat?,
        playingConditions: PlayingConditions?,
        formatChangeReason: String?,
        allowAdminOverrideAfterStart: Boolean,
    ) -> Unit,
    onEditDetails: () -> Unit,
    onOpenPosterStudio: () -> Unit,
    onToggleArchive: suspend (Boolean) -> Unit,
    onDeleteTournament: suspend () -> Unit,
    onDeletedBack: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeCategory by remember { mutableStateOf(SettingsCategoryFilter.ALL) }
    var name by remember(overview.entity.id) { mutableStateOf(overview.entity.name) }
    var status by remember(overview.entity.id) { mutableStateOf(overview.status) }
    var contactName by remember(overview.entity.id) { mutableStateOf(overview.config.organizer.contactName) }
    var mobile by remember(overview.entity.id) { mutableStateOf(overview.config.organizer.primaryMobile) }
    var squadPolicy by remember(overview.entity.id) { mutableStateOf(overview.config.squadPolicy) }
    var registrationOpen by remember(overview.entity.id) { mutableStateOf(overview.config.registrationOpen) }
    var fixturesPublished by remember(overview.entity.id) { mutableStateOf(overview.config.fixturesPublished) }
    var showName by remember(overview.entity.id) { mutableStateOf(overview.config.organizer.publicShowName) }
    var showPhone by remember(overview.entity.id) { mutableStateOf(overview.config.organizer.publicShowPhone) }
    var showWhatsapp by remember(overview.entity.id) { mutableStateOf(overview.config.organizer.publicShowWhatsapp) }
    val coOrganizerUids = remember(overview.entity.id, overview.config.organizer.coOrganizerUids) {
        mutableStateListOf<String>().apply { addAll(overview.config.organizer.coOrganizerUids) }
    }

    var playingFormat by remember(overview.entity.id) { mutableStateOf(overview.playingFormat) }
    var pitchLengthText by remember(overview.entity.id) {
        mutableStateOf(overview.playingConditions.pitchLengthYards?.toString().orEmpty())
    }
    var bowlingDeliveryStyle by remember(overview.entity.id) {
        mutableStateOf(overview.playingConditions.bowlingDeliveryStyle)
    }
    var runUpRestrictions by remember(overview.entity.id) {
        mutableStateOf(overview.playingConditions.runUpRestrictions)
    }
    var customFormatName by remember(overview.entity.id) {
        mutableStateOf(overview.playingConditions.customFormatName)
    }
    var customFormatDescription by remember(overview.entity.id) {
        mutableStateOf(overview.playingConditions.customFormatDescription)
    }
    val hasStartedMatches = remember(overview.fixtures) {
        overview.fixtures.any { !it.linkedMatchId.isNullOrBlank() }
    }
    val isPublished = status != TournamentStatus.DRAFT && !overview.entity.isDraft
    var adminOverrideUnlocked by remember(overview.entity.id) { mutableStateOf(false) }
    var adminOverrideReason by remember(overview.entity.id) { mutableStateOf("") }
    var showAdminOverrideDialog by remember { mutableStateOf(false) }
    var pendingOverrideReason by remember { mutableStateOf("") }
    var adminReasonError by remember { mutableStateOf<String?>(null) }

    var transitionErrorMsg by remember { mutableStateOf<String?>(null) }
    var pendingTransition by remember { mutableStateOf<Pair<TournamentStatus, StatusTransitionValidation>?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val confirmedCount = remember(overview.registrations, overview.teams) {
        val regCount = overview.registrations.count { it.status == RegistrationStatus.CONFIRMED }
        if (regCount > 0) regCount else overview.teams.size
    }
    val hasActiveFinancials = remember(overview.transactions) {
        val reversedIds = overview.transactions.mapNotNull { it.reversesTxId }.toSet()
        overview.transactions.any { it.id !in reversedIds && it.reversesTxId == null }
    }

    fun applyValidatedStatus(nextStatus: TournamentStatus) {
        status = nextStatus
        transitionErrorMsg = null
        when (nextStatus) {
            TournamentStatus.DRAFT -> registrationOpen = false
            TournamentStatus.REGISTRATION_OPEN -> registrationOpen = true
            TournamentStatus.COMPLETED -> registrationOpen = false
            TournamentStatus.ONGOING -> Unit
        }
    }

    fun attemptStatusSelect(target: TournamentStatus) {
        val validation = TournamentEngine.validateStatusTransition(
            currentStatus = status,
            targetStatus = target,
            confirmedTeamCount = confirmedCount,
            fixtures = overview.fixtures,
            hasFinancialTransactions = hasActiveFinancials,
            outstandingEntryFeesInr = overview.financialSummary.outstandingEntryFeesInr,
            outstandingPrizeObligationsInr = overview.financialSummary.outstandingPrizeObligationsInr,
        )
        if (!validation.allowed) {
            transitionErrorMsg = validation.message
            return
        }
        if (validation.requiresConfirmation) {
            transitionErrorMsg = null
            pendingTransition = target to validation
            return
        }
        applyValidatedStatus(target)
    }

    val nameBlank = name.trim().isBlank()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Tournament settings",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = "Manage lifecycle, registration rules, public visibility, and archival controls.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SettingsCategoryFilter.entries.forEach { cat ->
                FilterChip(
                    selected = activeCategory == cat,
                    onClick = { activeCategory = cat },
                    label = { Text(cat.label) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_cat_${cat.name.lowercase()}"),
                )
            }
        }

        // 1. General & Lifecycle
        if (activeCategory == SettingsCategoryFilter.ALL || activeCategory == SettingsCategoryFilter.GENERAL) {
            CricHubCard(modifier = Modifier.testTag("settings_general_card")) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "GENERAL & LIFECYCLE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        TournamentStatusPill(status = status, compact = true)
                    }

                    CricHubOutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Tournament name") },
                        isError = nameBlank,
                        supportingText = if (nameBlank) {
                            { Text("Tournament name cannot be blank") }
                        } else null,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_name_input"),
                    )

                    Text("Lifecycle stage", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TournamentStatus.entries.forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { attemptStatusSelect(st) },
                                label = { Text(st.label) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_status_${st.name.lowercase()}"),
                            )
                        }
                    }

                    if (!transitionErrorMsg.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.wicketBg,
                            border = BorderStroke(1.dp, semantic.wicketBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_transition_error"),
                        ) {
                            Text(
                                text = transitionErrorMsg.orEmpty(),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = semantic.wicket,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }

                    HorizontalDivider(color = semantic.cardBorder)

                    CricHubOutlinedTextField(
                        value = contactName,
                        onValueChange = { contactName = it },
                        label = { Text("Organizer contact name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_contact_input"),
                    )
                    CricHubOutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it },
                        label = { Text("Organizer primary mobile") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_mobile_input"),
                    )
                }
            }
        }

        // 2. Registration & Squads
        if (activeCategory == SettingsCategoryFilter.ALL || activeCategory == SettingsCategoryFilter.REGISTRATION) {
            CricHubCard(modifier = Modifier.testTag("settings_registration_card")) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "REGISTRATION & SQUAD POLICY",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "$confirmedCount / ${overview.config.maxTeams} confirmed · Entry ₹${formatInr(overview.entity.entryFeeInr)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onEditDetails,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("edit_full_details_button"),
                        ) {
                            Text("Edit fees & slots ›", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                    SettingSwitchRow(
                        label = "Accept team registrations",
                        checked = registrationOpen,
                        onCheckedChange = { registrationOpen = it },
                        switchTestTag = "settings_switch_registration_open",
                    )
                    HorizontalDivider(color = semantic.cardBorder)
                    SquadPolicy.entries.forEach { pol ->
                        val selected = squadPolicy == pol
                        Surface(
                            onClick = { squadPolicy = pol },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) semantic.mintTint else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else semantic.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("settings_squad_policy_${pol.name.lowercase()}"),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(pol.label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(pol.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // 3. Fixtures, Playing Format & Conditions
        if (activeCategory == SettingsCategoryFilter.ALL || activeCategory == SettingsCategoryFilter.MATCHES) {
            val formatEditingEnabled = !hasStartedMatches || adminOverrideUnlocked
            val previewConditions = overview.playingConditions.copy(
                format = playingFormat,
                pitchLengthYards = pitchLengthText.toIntOrNull()?.takeIf { it > 0 },
                bowlingDeliveryStyle = bowlingDeliveryStyle.trim(),
                runUpRestrictions = runUpRestrictions.trim(),
                customFormatName = if (playingFormat == PlayingFormat.CUSTOM) customFormatName.trim() else "",
                customFormatDescription = if (playingFormat == PlayingFormat.CUSTOM) customFormatDescription.trim() else "",
            )

            CricHubCard(modifier = Modifier.testTag("settings_fixtures_card")) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "FIXTURES & PLAYING FORMAT",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        PlayingFormatBadge(
                            conditions = previewConditions,
                            showIfUnspecified = true,
                            compact = true,
                        )
                    }
                    Text(
                        text = "${overview.format.label} · ${overview.entity.oversPerMatch} overs · ${overview.ballType.displayName} · ${overview.config.playersPerTeam} players/side",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (hasStartedMatches && !adminOverrideUnlocked) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.gold.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_playing_format_locked_banner"),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.playing_format_locked_after_start),
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                OutlinedButton(
                                    onClick = {
                                        pendingOverrideReason = ""
                                        adminReasonError = null
                                        showAdminOverrideDialog = true
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("settings_playing_format_admin_override_button"),
                                ) {
                                    Text(stringResource(R.string.playing_format_admin_override))
                                }
                            }
                        }
                    } else if (isPublished) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.gold.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_playing_format_published_warning"),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.playing_format_published_warning),
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (adminOverrideUnlocked && adminOverrideReason.isNotBlank()) {
                                    Text(
                                        text = "Audit reason: $adminOverrideReason",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    PlayingFormatSelectorCards(
                        selectedFormat = playingFormat,
                        onSelectFormat = { playingFormat = it },
                        pitchLengthText = pitchLengthText,
                        onPitchLengthChange = { pitchLengthText = it },
                        bowlingDeliveryStyle = bowlingDeliveryStyle,
                        onBowlingDeliveryStyleChange = { bowlingDeliveryStyle = it },
                        runUpRestrictions = runUpRestrictions,
                        onRunUpRestrictionsChange = { runUpRestrictions = it },
                        customFormatName = customFormatName,
                        onCustomFormatNameChange = { customFormatName = it },
                        customFormatDescription = customFormatDescription,
                        onCustomFormatDescriptionChange = { customFormatDescription = it },
                        enabled = formatEditingEnabled,
                        headerText = stringResource(R.string.playing_format_label),
                    )

                    if (overview.config.formatAuditLog.isNotEmpty()) {
                        HorizontalDivider(color = semantic.cardBorder)
                        Text(
                            text = "Format change audit history",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        overview.config.formatAuditLog.takeLast(3).reversed().forEach { entry ->
                            val prevLabel = playingFormatDisplayName(context, PlayingFormat.fromCode(entry.previousFormat))
                            val nextLabel = playingFormatDisplayName(context, PlayingFormat.fromCode(entry.newFormat))
                            Text(
                                text = "$prevLabel → $nextLabel · ${entry.reason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    HorizontalDivider(color = semantic.cardBorder)
                    SettingSwitchRow(
                        label = "Publish fixtures publicly",
                        checked = fixturesPublished,
                        onCheckedChange = { fixturesPublished = it },
                        switchTestTag = "settings_switch_fixtures_published",
                    )
                    OutlinedButton(
                        onClick = onEditDetails,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("settings_edit_rules_button"),
                    ) {
                        Text("Edit format, overs & venue details", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // 4. Public Visibility & Outreach
        if (activeCategory == SettingsCategoryFilter.ALL || activeCategory == SettingsCategoryFilter.VISIBILITY) {
            CricHubCard(modifier = Modifier.testTag("settings_visibility_card")) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PUBLIC VISIBILITY & SHARING",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    SettingSwitchRow(
                        label = "Show organizer name on public page",
                        checked = showName,
                        onCheckedChange = { showName = it },
                        switchTestTag = "settings_switch_show_name",
                    )
                    SettingSwitchRow(
                        label = "Show Call organizer button",
                        checked = showPhone,
                        onCheckedChange = { showPhone = it },
                        switchTestTag = "settings_switch_show_phone",
                    )
                    SettingSwitchRow(
                        label = "Show WhatsApp button",
                        checked = showWhatsapp,
                        onCheckedChange = { showWhatsapp = it },
                        switchTestTag = "settings_switch_show_whatsapp",
                    )
                    OutlinedButton(
                        onClick = onOpenPosterStudio,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("settings_poster_studio_button"),
                    ) {
                        Text("Open Poster Studio", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        if (activeCategory != SettingsCategoryFilter.DANGER) {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    if (cleanName.isBlank()) {
                        Toast.makeText(context, "Enter a tournament name before saving.", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    scope.launch {
                        val updatedConditions = overview.playingConditions.copy(
                            format = playingFormat,
                            pitchLengthYards = pitchLengthText.toIntOrNull()?.takeIf { it > 0 },
                            bowlingDeliveryStyle = bowlingDeliveryStyle.trim(),
                            runUpRestrictions = runUpRestrictions.trim(),
                            customFormatName = if (playingFormat == PlayingFormat.CUSTOM) customFormatName.trim() else "",
                            customFormatDescription = if (playingFormat == PlayingFormat.CUSTOM) customFormatDescription.trim() else "",
                        )
                        onSaveSettings(
                            cleanName,
                            status,
                            contactName,
                            mobile,
                            squadPolicy,
                            registrationOpen,
                            fixturesPublished,
                            showPhone,
                            showWhatsapp,
                            showName,
                            coOrganizerUids.toList(),
                            playingFormat,
                            updatedConditions,
                            adminOverrideReason.trim().takeIf { it.isNotBlank() },
                            adminOverrideUnlocked && hasStartedMatches,
                        )
                        Toast.makeText(context, "Settings saved", Toast.LENGTH_SHORT).show()
                    }
                },
                enabled = !nameBlank,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("save_tournament_settings_button"),
            ) {
                Text("Save settings")
            }
        }

        // 5. Danger Zone
        if (activeCategory == SettingsCategoryFilter.ALL || activeCategory == SettingsCategoryFilter.DANGER) {
            CricHubCard(
                borderColor = semantic.wicketBorder,
                modifier = Modifier.testTag("settings_danger_card"),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "DANGER ZONE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                        color = semantic.wicket,
                    )
                    Text(
                        text = "Archiving hides the tournament from your active feed while keeping stats and finances safe. Deletion removes it permanently from this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    onToggleArchive(!overview.config.archived)
                                    Toast.makeText(
                                        context,
                                        if (overview.config.archived) "Tournament restored" else "Tournament archived",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("archive_tournament_button"),
                        ) {
                            Text(if (overview.config.archived) "Unarchive" else "Archive")
                        }
                        if (userRole == TournamentRole.OWNER) {
                            OutlinedButton(
                                onClick = { showDeleteConfirm = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.wicket),
                                border = BorderStroke(1.dp, semantic.wicketBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("delete_tournament_button"),
                            ) {
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        }
    }

    pendingTransition?.let { (target, validation) ->
        AlertDialog(
            onDismissRequest = { pendingTransition = null },
            title = { Text("Switch to ${target.label}?") },
            text = { Text(validation.message.orEmpty()) },
            confirmButton = {
                TextButton(
                    onClick = {
                        applyValidatedStatus(target)
                        pendingTransition = null
                    },
                    modifier = Modifier.testTag("settings_transition_confirm"),
                ) {
                    Text("Switch status", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingTransition = null },
                    modifier = Modifier.testTag("settings_transition_cancel"),
                ) { Text("Cancel") }
            },
        )
    }

    if (showDeleteConfirm) {
        val scoredCount = overview.fixtures.count { it.isCompleted || !it.linkedMatchId.isNullOrBlank() }
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete tournament?") },
            text = {
                val warn = if (scoredCount > 0) {
                    " ($scoredCount match${if (scoredCount == 1) "" else "es"} already started/completed)"
                } else ""
                Text("This permanently removes ${overview.entity.name}$warn and its organizer workspace from this device.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            try {
                                onDeleteTournament()
                                Toast.makeText(context, "Tournament deleted", Toast.LENGTH_SHORT).show()
                                onDeletedBack()
                            } catch (e: Exception) {
                                Toast.makeText(context, e.message ?: "Failed to delete tournament", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                ) {
                    Text("Delete", color = semantic.wicket, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }

    if (showAdminOverrideDialog) {
        AlertDialog(
            onDismissRequest = { showAdminOverrideDialog = false },
            title = { Text(stringResource(R.string.playing_format_admin_override)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.playing_format_locked_after_start),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    CricHubOutlinedTextField(
                        value = pendingOverrideReason,
                        onValueChange = {
                            pendingOverrideReason = it
                            adminReasonError = null
                        },
                        label = { Text("Reason for correction *") },
                        placeholder = { Text("e.g. Typo in pitch length before next round") },
                        isError = adminReasonError != null,
                        supportingText = adminReasonError?.let { err -> { Text(err) } },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("playing_format_admin_reason_input"),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val reason = pendingOverrideReason.trim()
                        if (reason.length < 4) {
                            adminReasonError = "Enter a brief audit reason (4+ chars)."
                            return@TextButton
                        }
                        adminOverrideReason = reason
                        adminOverrideUnlocked = true
                        showAdminOverrideDialog = false
                    },
                    modifier = Modifier.testTag("playing_format_admin_confirm"),
                ) {
                    Text("Unlock editing", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdminOverrideDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}
