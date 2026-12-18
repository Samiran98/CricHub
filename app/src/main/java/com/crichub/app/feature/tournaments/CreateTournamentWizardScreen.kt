package com.crichub.app.feature.tournaments

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.Context
import com.crichub.app.R
import com.crichub.app.core.common.CloudinaryMediaRepository
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubEyebrowHeader
import com.crichub.app.core.designsystem.CricHubFlowTopBar
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.SelectedTeamSlot
import com.crichub.app.domain.scoring.TournamentDraft
import com.crichub.app.domain.scoring.TournamentPosterConfig
import com.crichub.app.domain.scoring.TournamentSchedulePlanner
import com.crichub.app.ui.theme.CricHubThemeTokens
import kotlinx.coroutines.launch

@Composable
fun CreateTournamentWizardScreen(
    defaultRegion: String,
    defaultOrganizerName: String,
    savedTeams: List<TeamEntity>,
    recentTeamIds: List<String>,
    savedDraftJson: String?,
    existingTournament: TournamentOverview?,
    isInitialEditRoute: Boolean = existingTournament != null,
    cloudinaryMedia: CloudinaryMediaRepository,
    onSaveDraftJson: suspend (String?) -> Unit,
    onPersistTournament: suspend (
        existingTournamentId: String?,
        draft: TournamentDraft,
        publishImmediately: Boolean,
        initialTeams: List<SelectedTeamSlot>,
    ) -> String,
    onOpenPosterStudio: (tournamentId: String) -> Unit,
    onCompleted: (tournamentId: String, published: Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isEditingPublished = isInitialEditRoute && existingTournament != null && !existingTournament.entity.isDraft
    val hasStartedMatches = existingTournament?.fixtures?.any { !it.linkedMatchId.isNullOrBlank() } == true
    var activeTournamentId by rememberSaveable { mutableStateOf(existingTournament?.entity?.id) }
    var hasCompletedWizard by rememberSaveable { mutableStateOf(false) }

    val initialDraft = remember {
        if (existingTournament != null) {
            existingTournament.toWizardDraft()
        } else {
            val restored = savedDraftJson?.let { CricHubJson.decodeTournamentDraft(it) }
            restored ?: defaultTournamentDraft(defaultRegion, defaultOrganizerName)
        }
    }

    var draft by remember { mutableStateOf(initialDraft) }
    var lastSyncedPosterConfig by remember { mutableStateOf<TournamentPosterConfig?>(existingTournament?.config?.posterConfig) }
    var lastSyncedBannerUrl by remember { mutableStateOf(existingTournament?.entity?.bannerUrl) }
    val selectedInitialTeams = remember { mutableStateListOf<SelectedTeamSlot>() }
    var showRestoredBanner by remember {
        mutableStateOf(!isInitialEditRoute && !savedDraftJson.isNullOrBlank())
    }
    var validationError by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    // Keep poster config and banner synced only when the persisted tournament actually changes externally
    LaunchedEffect(existingTournament?.entity?.id, existingTournament?.config?.posterConfig, existingTournament?.entity?.bannerUrl) {
        val current = existingTournament ?: return@LaunchedEffect
        if (activeTournamentId == current.entity.id) {
            val posterChangedExternally = lastSyncedPosterConfig != current.config.posterConfig
            val bannerChangedExternally = lastSyncedBannerUrl != current.entity.bannerUrl
            if (posterChangedExternally || bannerChangedExternally) {
                lastSyncedPosterConfig = current.config.posterConfig
                lastSyncedBannerUrl = current.entity.bannerUrl
                draft = draft.copy(
                    posterConfig = if (posterChangedExternally) current.config.posterConfig else draft.posterConfig,
                    bannerUrl = if (bannerChangedExternally) current.entity.bannerUrl else draft.bannerUrl,
                )
            }
        }
    }

    // Auto-save wizard draft only in fresh create mode when the user has entered content and hasn't finished
    LaunchedEffect(draft, isEditingPublished, hasCompletedWizard, isSubmitting) {
        if (!isEditingPublished && !hasCompletedWizard && !isSubmitting) {
            if (draft.hasUserContent() || selectedInitialTeams.isNotEmpty()) {
                onSaveDraftJson(CricHubJson.encodeTournamentDraft(draft))
            }
        }
    }

    val handleStepBack = {
        validationError = null
        if (draft.currentStep > 1) {
            draft = draft.copy(currentStep = draft.currentStep - 1)
        } else {
            onBack()
        }
    }

    BackHandler { handleStepBack() }

    val stepTitles = listOf(
        "Tournament basics.",
        "Venue & format.",
        "Teams & registration.",
        "Prizes & awards.",
        "Organizer contacts.",
        "Review & create.",
    )

    val persistAndFinish: (Boolean) -> Unit = { publishNow ->
        if (!isSubmitting) {
            hasCompletedWizard = true
            isSubmitting = true
            scope.launch {
                val id = onPersistTournament(
                    activeTournamentId,
                    draft,
                    publishNow,
                    selectedInitialTeams.toList(),
                )
                activeTournamentId = id
                onSaveDraftJson(null)
                isSubmitting = false
                Toast.makeText(
                    context,
                    when {
                        !publishNow -> "Saved to Drafts"
                        isEditingPublished -> "Tournament updated!"
                        else -> "Tournament published! Registration is now open."
                    },
                    Toast.LENGTH_SHORT,
                ).show()
                onCompleted(id, publishNow)
            }
        }
    }

    DismissFocusContainer(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                CricHubFlowTopBar(
                    onBack = handleStepBack,
                    onClose = onBack,
                )
            },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        HorizontalDivider(color = semantic.cardBorder)
                        if (!validationError.isNullOrBlank()) {
                            Text(
                                text = validationError!!,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = semantic.wicket,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (draft.currentStep < 6) {
                                if (!isEditingPublished) {
                                    OutlinedButton(
                                        onClick = { persistAndFinish(false) },
                                        enabled = !isSubmitting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("wizard_save_draft_button"),
                                    ) {
                                        Text("Save draft")
                                    }
                                }

                                Button(
                                    onClick = {
                                        val err = validateWizardStep(draft.currentStep, draft, context)
                                        if (err != null) {
                                            validationError = err
                                        } else {
                                            validationError = null
                                            draft = draft.copy(currentStep = (draft.currentStep + 1).coerceAtMost(6))
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("wizard_continue_button"),
                                ) {
                                    Text(
                                        text = "Continue (${draft.currentStep}/6)",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                            } else {
                                Button(
                                    onClick = {
                                        if (!isSubmitting) {
                                            val err = validateWizardStep(1, draft, context)
                                                ?: validateWizardStep(2, draft, context)
                                                ?: validateWizardStep(5, draft, context)
                                            if (err != null) {
                                                validationError = err
                                            } else {
                                                persistAndFinish(true)
                                            }
                                        }
                                    },
                                    enabled = !isSubmitting,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("wizard_publish_button"),
                                ) {
                                    Text(
                                        text = when {
                                            isSubmitting -> "Creating..."
                                            isEditingPublished -> "Save changes"
                                            else -> "Create Tournament"
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CricHubEyebrowHeader(
                    eyebrow = when {
                        isEditingPublished -> "EDIT TOURNAMENT DETAILS"
                        existingTournament?.entity?.isDraft == true -> "CONTINUE TOURNAMENT DRAFT"
                        else -> "CREATE TOURNAMENT"
                    },
                    title = stepTitles[(draft.currentStep - 1).coerceIn(0, 5)],
                    stepLabel = "STEP ${draft.currentStep} OF 6",
                )

                LinearProgressIndicator(
                    progress = { draft.currentStep / 6f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = semantic.subtleSurface,
                )

                if (showRestoredBanner) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.mintTint,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Draft progress restored",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    showRestoredBanner = false
                                    selectedInitialTeams.clear()
                                    draft = defaultTournamentDraft(defaultRegion, defaultOrganizerName)
                                    scope.launch { onSaveDraftJson(null) }
                                },
                            ) {
                                Text("Start fresh")
                            }
                        }
                    }
                }

                when (draft.currentStep) {
                    1 -> WizardStep1Basic(
                        draft = draft,
                        isEditingPublished = isEditingPublished,
                        isFormatLocked = hasStartedMatches,
                        cloudinaryMedia = cloudinaryMedia,
                        onOpenPosterStudio = {
                            if (!isSubmitting) {
                                isSubmitting = true
                                scope.launch {
                                    val step1Draft = draft.copy(currentStep = 1)
                                    val savedId = onPersistTournament(
                                        activeTournamentId,
                                        step1Draft,
                                        isEditingPublished,
                                        selectedInitialTeams.toList(),
                                    )
                                    activeTournamentId = savedId
                                    onSaveDraftJson(CricHubJson.encodeTournamentDraft(step1Draft))
                                    isSubmitting = false
                                    onOpenPosterStudio(savedId)
                                }
                            }
                        },
                        onUpdate = { draft = it },
                    )
                    2 -> WizardStep2VenueFormat(draft = draft, onUpdate = { draft = it })
                    3 -> WizardStep3Registration(
                        draft = draft,
                        savedTeams = savedTeams,
                        recentTeamIds = recentTeamIds,
                        selectedInitialTeams = selectedInitialTeams,
                        isEditMode = isEditingPublished,
                        onAddInitialTeam = { slot ->
                            if (selectedInitialTeams.none { it.teamId == slot.teamId || it.name.equals(slot.name, ignoreCase = true) }) {
                                selectedInitialTeams.add(slot)
                            }
                        },
                        onRemoveInitialTeam = { tid -> selectedInitialTeams.removeAll { it.teamId == tid } },
                        onUpdate = { draft = it },
                    )
                    4 -> WizardStep4PrizesRules(draft = draft, onUpdate = { draft = it })
                    5 -> WizardStep5Organizer(draft = draft, onUpdate = { draft = it })
                    else -> WizardStep6Review(
                        draft = draft,
                        initialTeamCount = existingTournament?.teams?.size ?: selectedInitialTeams.size,
                        missingFields = computeMissingMandatoryFields(draft),
                        onEditStep = { step ->
                            validationError = null
                            draft = draft.copy(currentStep = step.coerceIn(1, 5))
                        },
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

private fun validateWizardStep(step: Int, draft: TournamentDraft, context: Context): String? = when (step) {
    1 -> when {
        draft.name.trim().length < 2 -> "Enter a tournament name to continue."
        draft.playingFormat == PlayingFormat.NOT_SPECIFIED -> context.getString(R.string.playing_format_required_error)
        draft.startDateLabel.isBlank() -> "Select a start date."
        else -> TournamentSchedulePlanner.validateTournamentDateRange(
            draft.startDateLabel,
            draft.endDateLabel,
        )
    }
    2 -> when {
        draft.venueName.trim().isBlank() -> "Enter the main ground or venue."
        draft.city.trim().isBlank() -> "Enter the location or address (or fetch from GPS)."
        else -> null
    }
    5 -> when {
        draft.contactName.trim().isBlank() -> "Enter organizer contact name."
        draft.primaryMobile.trim().length < 6 -> "Enter a valid organizer mobile number."
        else -> null
    }
    else -> null
}

private fun computeMissingMandatoryFields(draft: TournamentDraft): List<Pair<String, Int>> = buildList {
    if (draft.name.trim().length < 2) add("Tournament name" to 1)
    if (draft.playingFormat == PlayingFormat.NOT_SPECIFIED) add("Cricket format" to 1)
    if (draft.startDateLabel.isBlank()) add("Start date" to 1)
    if (TournamentSchedulePlanner.validateTournamentDateRange(draft.startDateLabel, draft.endDateLabel) != null) {
        add("Valid end date" to 1)
    }
    if (draft.venueName.trim().isBlank()) add("Ground / venue" to 2)
    if (draft.city.trim().isBlank()) add("Location / city" to 2)
    if (draft.contactName.trim().isBlank()) add("Organizer contact name" to 5)
    if (draft.primaryMobile.trim().length < 6) add("Organizer mobile number" to 5)
}

private fun defaultTournamentDraft(defaultRegion: String, defaultOrganizerName: String): TournamentDraft {
    val parts = defaultRegion.split(",").map { it.trim() }.filter { it.isNotBlank() }
    val todayFormatted = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date())
    return TournamentDraft(
        startDateLabel = todayFormatted,
        city = parts.firstOrNull().orEmpty(),
        state = parts.getOrNull(1).orEmpty(),
        contactName = defaultOrganizerName.takeIf { !it.equals("Guest Scorer", ignoreCase = true) }.orEmpty(),
    )
}

fun TournamentOverview.toWizardDraft(): TournamentDraft = TournamentDraft(
    currentStep = if (entity.isDraft) config.draftStep.coerceIn(1, 6) else 1,
    name = entity.name,
    category = category,
    playingFormat = playingFormat,
    pitchLengthYards = config.playingConditions.pitchLengthYards,
    bowlingDeliveryStyle = config.playingConditions.bowlingDeliveryStyle,
    runUpRestrictions = config.playingConditions.runUpRestrictions,
    customFormatName = config.playingConditions.customFormatName,
    customFormatDescription = config.playingConditions.customFormatDescription,
    ballType = ballType,
    description = config.description,
    startDateLabel = entity.startDateLabel,
    endDateLabel = config.endDateLabel.ifBlank { entity.endDateLabel },
    venueName = config.location.venueName.ifBlank { entity.venue },
    areaVillage = config.location.areaVillage,
    city = config.location.city.ifBlank { entity.cityRegion.substringBefore(',').trim() },
    district = config.location.district,
    state = config.location.state,
    latitude = config.location.latitude,
    longitude = config.location.longitude,
    extraGrounds = config.location.extraGrounds,
    format = format,
    oversPerMatch = entity.oversPerMatch,
    playersPerTeam = config.playersPerTeam,
    maxTeams = config.maxTeams,
    entryFeeInr = entity.entryFeeInr,
    advanceRequired = config.advanceRequired,
    requiredAdvanceInr = config.requiredAdvanceInr,
    registrationDeadlineLabel = config.registrationDeadlineLabel,
    waitlistEnabled = config.waitlistEnabled,
    squadPolicy = config.squadPolicy,
    winnerCashInr = config.prizes.winnerCashInr,
    winnerTrophy = config.prizes.winnerTrophy,
    winnerExtraLabel = config.prizes.winnerExtraLabel,
    runnerUpCashInr = config.prizes.runnerUpCashInr,
    runnerUpTrophy = config.prizes.runnerUpTrophy,
    runnerUpExtraLabel = config.prizes.runnerUpExtraLabel,
    enableMvpAward = config.prizes.enableMvpAward,
    enableBestBatterAward = config.prizes.enableBestBatterAward,
    enableBestBowlerAward = config.prizes.enableBestBowlerAward,
    customAwardLabels = config.prizes.customAwardLabels,
    matchRules = config.matchRules,
    customRules = config.customRules,
    contactName = config.organizer.contactName,
    primaryMobile = config.organizer.primaryMobile,
    secondaryMobile = config.organizer.secondaryMobile,
    whatsappNumber = config.organizer.whatsappNumber,
    organizationName = config.organizer.organizationName,
    email = config.organizer.email,
    publicShowPhone = config.organizer.publicShowPhone,
    publicShowWhatsapp = config.organizer.publicShowWhatsapp,
    publicShowName = config.organizer.publicShowName,
    bannerUrl = entity.bannerUrl,
    posterConfig = config.posterConfig,
)
