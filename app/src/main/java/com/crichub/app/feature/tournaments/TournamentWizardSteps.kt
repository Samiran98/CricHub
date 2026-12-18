package com.crichub.app.feature.tournaments

import android.Manifest
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.ui.draw.clip
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.crichub.app.R
import com.crichub.app.core.common.CloudinaryMediaRepository
import com.crichub.app.core.common.LocationHelper
import com.crichub.app.core.common.MediaUploadResult
import com.crichub.app.core.common.MediaUrlResolver
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DefaultBannerPresetPicker
import com.crichub.app.core.designsystem.PlayingFormatBadge
import com.crichub.app.core.designsystem.PlayingFormatSelectorCards
import com.crichub.app.core.designsystem.TeamComboBox
import com.crichub.app.core.designsystem.playingFormatDisplayName
import com.crichub.app.core.designsystem.toCandidate
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.SelectedTeamSlot
import com.crichub.app.domain.scoring.SquadPolicy
import com.crichub.app.domain.scoring.TeamSelectionEngine
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentDraft
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentSchedulePlanner
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.formatInr
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch

@Composable
internal fun WizardStep1Basic(
    draft: TournamentDraft,
    isEditingPublished: Boolean = false,
    isFormatLocked: Boolean = false,
    cloudinaryMedia: CloudinaryMediaRepository? = null,
    onOpenPosterStudio: (() -> Unit)? = null,
    onUpdate: (TournamentDraft) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()
    val currentDraft by rememberUpdatedState(draft)
    val currentOnUpdate by rememberUpdatedState(onUpdate)
    var isUploading by remember { mutableStateOf(false) }
    var uploadMessage by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null && !isUploading && cloudinaryMedia != null) {
            scope.launch {
                isUploading = true
                uploadMessage = "Uploading tournament cover image..."
                try {
                    when (val res = cloudinaryMedia.uploadImageOrFallback(uri, folder = "crichub/tournaments")) {
                        is MediaUploadResult.CloudUploaded -> {
                            currentOnUpdate(currentDraft.copy(bannerUrl = res.secureUrl))
                            uploadMessage = "Cover image uploaded."
                        }
                        is MediaUploadResult.LocalFallback -> {
                            currentOnUpdate(currentDraft.copy(bannerUrl = res.localUriString))
                            uploadMessage = res.reason
                        }
                    }
                } finally {
                    isUploading = false
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CricHubCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Basic details", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                CricHubOutlinedTextField(
                    value = draft.name,
                    onValueChange = { onUpdate(draft.copy(name = it)) },
                    label = { Text("Tournament name *") },
                    placeholder = { Text("e.g. Tamluk Premier League") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_name_input"),
                )

                Text("Category", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TournamentCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = draft.category == cat,
                            onClick = { onUpdate(draft.copy(category = cat)) },
                            label = { Text(cat.label) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                Text("Ball type", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BallType.entries.forEach { ball ->
                        FilterChip(
                            selected = draft.ballType == ball,
                            onClick = { onUpdate(draft.copy(ballType = ball)) },
                            label = { Text(ball.displayName) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TournamentDatePickerField(
                        value = draft.startDateLabel,
                        onValueChange = { onUpdate(draft.copy(startDateLabel = it)) },
                        label = "Start date *",
                        placeholder = "Select date",
                        modifier = Modifier.weight(1f),
                        testTag = "wizard_start_date_picker",
                    )
                    TournamentDatePickerField(
                        value = draft.endDateLabel,
                        onValueChange = { onUpdate(draft.copy(endDateLabel = it)) },
                        label = "End date",
                        placeholder = "Select date",
                        modifier = Modifier.weight(1f),
                        testTag = "wizard_end_date_picker",
                    )
                }

                val dateError = TournamentSchedulePlanner.validateTournamentDateRange(
                    draft.startDateLabel,
                    draft.endDateLabel,
                )
                if (dateError != null) {
                    Text(
                        text = dateError,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.wicket,
                    )
                } else if (draft.startDateLabel.isNotBlank()) {
                    val inclusiveDays = TournamentSchedulePlanner.calculateInclusiveTournamentDays(
                        startDateLabel = draft.startDateLabel,
                        endDateLabel = draft.endDateLabel,
                    )
                    Text(
                        text = if (inclusiveDays == 1) "Duration: 1 day" else "Duration: $inclusiveDays days (inclusive)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                CricHubOutlinedTextField(
                    value = draft.description,
                    onValueChange = { onUpdate(draft.copy(description = it)) },
                    label = { Text("Short description (optional)") },
                    placeholder = { Text("Highlight floodlights, pitch surface, or community cause") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        CricHubCard(modifier = Modifier.testTag("wizard_playing_format_section")) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.playing_format_required_prompt),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "Regional playing rules matter when local squads decide whether to join.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (isFormatLocked) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.wicketBg,
                        border = BorderStroke(1.dp, semantic.wicketBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.playing_format_locked_after_start),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = semantic.wicket,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                } else if (isEditingPublished) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.gold.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.playing_format_published_warning),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                PlayingFormatSelectorCards(
                    selectedFormat = draft.playingFormat,
                    onSelectFormat = { fmt -> onUpdate(draft.copy(playingFormat = fmt)) },
                    pitchLengthText = draft.pitchLengthYards?.toString().orEmpty(),
                    onPitchLengthChange = { raw ->
                        onUpdate(draft.copy(pitchLengthYards = raw.toIntOrNull()))
                    },
                    bowlingDeliveryStyle = draft.bowlingDeliveryStyle,
                    onBowlingDeliveryStyleChange = { onUpdate(draft.copy(bowlingDeliveryStyle = it)) },
                    runUpRestrictions = draft.runUpRestrictions,
                    onRunUpRestrictionsChange = { onUpdate(draft.copy(runUpRestrictions = it)) },
                    customFormatName = draft.customFormatName,
                    onCustomFormatNameChange = { onUpdate(draft.copy(customFormatName = it)) },
                    customFormatDescription = draft.customFormatDescription,
                    onCustomFormatDescriptionChange = { onUpdate(draft.copy(customFormatDescription = it)) },
                    enabled = !isFormatLocked,
                    showOptionalFields = false,
                )
            }
        }

        val draftPlayingConditions = PlayingConditions(
            format = draft.playingFormat,
            customFormatName = draft.customFormatName,
            customFormatDescription = draft.customFormatDescription,
            pitchLengthYards = draft.pitchLengthYards,
            bowlingDeliveryStyle = draft.bowlingDeliveryStyle,
            runUpRestrictions = draft.runUpRestrictions,
            customRules = draft.customRules,
        )
        CricHubCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Tournament cover image", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TournamentBannerCanvasHeader(
                        title = draft.name.ifBlank { "Your Cricket Cup" },
                        monogram = draft.posterConfig.monogram,
                        categoryLabel = draft.category.label,
                        metaLine = "${draft.ballType.displayName.uppercase()} · ${draft.oversPerMatch} OVERS · ${draft.maxTeams} TEAMS",
                        bannerUrl = draft.bannerUrl,
                        status = TournamentStatus.REGISTRATION_OPEN,
                        category = draft.category,
                        playingConditions = draftPlayingConditions,
                        ballType = draft.ballType,
                        posterConfig = draft.posterConfig,
                        height = 152.dp,
                    )
                }

                DefaultBannerPresetPicker(
                    selectedBannerUrl = draft.bannerUrl,
                    effectiveDefaultUri = MediaUrlResolver.defaultTournamentPresetUri(
                        category = draft.category,
                        playingFormat = draft.playingFormat,
                        ballType = draft.ballType,
                    ),
                    onSelectPreset = { presetUri ->
                        currentOnUpdate(currentDraft.copy(bannerUrl = presetUri))
                        uploadMessage = "Default banner selected."
                    },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (cloudinaryMedia != null) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            enabled = !isUploading,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("wizard_upload_banner_button"),
                        ) {
                            Icon(CricHubIcons.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                when {
                                    isUploading -> "Uploading..."
                                    draft.bannerUrl.isNullOrBlank() || MediaUrlResolver.isPresetBanner(draft.bannerUrl) -> "Upload image"
                                    else -> "Change image"
                                }
                            )
                        }
                    }
                    if (onOpenPosterStudio != null) {
                        Button(
                            onClick = onOpenPosterStudio,
                            enabled = !isUploading,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("wizard_open_poster_studio"),
                        ) {
                            Icon(CricHubIcons.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AI Poster")
                        }
                    }
                }

                if (!draft.bannerUrl.isNullOrBlank() && !MediaUrlResolver.isPresetBanner(draft.bannerUrl)) {
                    TextButton(
                        onClick = {
                            val defaultUri = MediaUrlResolver.defaultTournamentPresetUri(
                                category = draft.category,
                                playingFormat = draft.playingFormat,
                                ballType = draft.ballType,
                            )
                            currentOnUpdate(currentDraft.copy(bannerUrl = defaultUri))
                            uploadMessage = "Custom cover image removed. Using default tournament artwork."
                        },
                        enabled = !isUploading,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("wizard_remove_banner_button"),
                    ) {
                        Text("Remove custom cover image")
                    }
                }

                if (!uploadMessage.isNullOrBlank()) {
                    Text(uploadMessage!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
internal fun WizardStep2VenueFormat(
    draft: TournamentDraft,
    onUpdate: (TournamentDraft) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var extraGroundInput by remember { mutableStateOf("") }
    var isDetectingGps by remember { mutableStateOf(false) }

    val detectLocation: () -> Unit = {
        scope.launch {
            isDetectingGps = true
            val res = LocationHelper.fetchCurrentLocation(context)
            isDetectingGps = false
            res.fold(
                onSuccess = { info ->
                    val parts = info.regionName.split(",").map { it.trim() }
                    onUpdate(
                        draft.copy(
                            city = parts.firstOrNull().orEmpty().ifBlank { draft.city },
                            state = parts.getOrNull(1).orEmpty().ifBlank { draft.state },
                            latitude = info.latitude,
                            longitude = info.longitude,
                        )
                    )
                    Toast.makeText(context, "Detected ${info.regionName}", Toast.LENGTH_SHORT).show()
                },
                onFailure = { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Unable to detect GPS location", Toast.LENGTH_SHORT).show()
                },
            )
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) detectLocation()
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CricHubCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Venue & location", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    TextButton(
                        onClick = {
                            if (LocationHelper.hasLocationPermission(context)) {
                                detectLocation()
                            } else {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                )
                            }
                        },
                        enabled = !isDetectingGps,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(CricHubIcons.Pin, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isDetectingGps) "Detecting..." else "Use GPS")
                    }
                }

                CricHubOutlinedTextField(
                    value = draft.venueName,
                    onValueChange = { onUpdate(draft.copy(venueName = it)) },
                    label = { Text("Main ground / venue *") },
                    placeholder = { Text("e.g. Tamluk Sporting Ground") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_venue_input"),
                )

                CricHubOutlinedTextField(
                    value = draft.city,
                    onValueChange = { onUpdate(draft.copy(city = it)) },
                    label = { Text("Location / Address *") },
                    placeholder = { Text("Enter town, area or address (or fetch from GPS)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_location_input"),
                )
            }
        }

        CricHubCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Format & match length", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TournamentFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = draft.format == fmt,
                            onClick = { onUpdate(draft.copy(format = fmt)) },
                            label = { Text(fmt.label) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }
                Text("Overs per match: ${draft.oversPerMatch}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(5, 6, 8, 10, 12, 15, 20).forEach { ov ->
                        FilterChip(
                            selected = draft.oversPerMatch == ov,
                            onClick = { onUpdate(draft.copy(oversPerMatch = ov)) },
                            label = { Text("$ov ov") },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }
                Text("Players per playing XI", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(11, 9, 8, 7, 6).forEach { p ->
                        FilterChip(
                            selected = draft.playersPerTeam == p,
                            onClick = { onUpdate(draft.copy(playersPerTeam = p)) },
                            label = { Text("$p players") },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun WizardStep3Registration(
    draft: TournamentDraft,
    savedTeams: List<TeamEntity>,
    recentTeamIds: List<String>,
    selectedInitialTeams: List<SelectedTeamSlot>,
    isEditMode: Boolean,
    onAddInitialTeam: (SelectedTeamSlot) -> Unit,
    onRemoveInitialTeam: (String) -> Unit,
    onUpdate: (TournamentDraft) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val candidates = remember(savedTeams) { savedTeams.map { it.toCandidate() } }
    var activePickerSlot by remember { mutableStateOf<SelectedTeamSlot?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CricHubCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Team slots & fees", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text("Maximum teams (${draft.maxTeams})", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(4, 6, 8, 12, 16, 24, 32).forEach { count ->
                        FilterChip(
                            selected = draft.maxTeams == count,
                            onClick = { onUpdate(draft.copy(maxTeams = count)) },
                            label = { Text("$count teams") },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }

                CricHubOutlinedTextField(
                    value = if (draft.entryFeeInr == 0) "" else draft.entryFeeInr.toString(),
                    onValueChange = { raw ->
                        val v = raw.filter { it.isDigit() }.toIntOrNull() ?: 0
                        onUpdate(draft.copy(entryFeeInr = v))
                    },
                    label = { Text("Entry fee per team (₹)") },
                    placeholder = { Text("0 for free entry") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Require advance deposit", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text("Warn before confirming teams that haven't paid advance", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = draft.advanceRequired,
                        onCheckedChange = { onUpdate(draft.copy(advanceRequired = it)) },
                    )
                }

                if (draft.advanceRequired) {
                    CricHubOutlinedTextField(
                        value = if (draft.requiredAdvanceInr == 0) "" else draft.requiredAdvanceInr.toString(),
                        onValueChange = { raw ->
                            val v = raw.filter { it.isDigit() }.toIntOrNull() ?: 0
                            onUpdate(draft.copy(requiredAdvanceInr = v))
                        },
                        label = { Text("Required advance amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                TournamentDatePickerField(
                    value = draft.registrationDeadlineLabel,
                    onValueChange = { onUpdate(draft.copy(registrationDeadlineLabel = it)) },
                    label = "Registration deadline",
                    placeholder = "Select deadline date",
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "wizard_registration_deadline_picker",
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enable waitlist", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text("Place extra requests on waitlist when slots fill", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = draft.waitlistEnabled,
                        onCheckedChange = { onUpdate(draft.copy(waitlistEnabled = it)) },
                    )
                }
            }
        }

        CricHubCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Player squad rules", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = "Choose how teams select players for each match.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SquadPolicy.entries.forEach { policy ->
                    Surface(
                        onClick = { onUpdate(draft.copy(squadPolicy = policy)) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (draft.squadPolicy == policy) semantic.mintTint else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (draft.squadPolicy == policy) MaterialTheme.colorScheme.primary else semantic.cardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = draft.squadPolicy == policy,
                                onClick = { onUpdate(draft.copy(squadPolicy = policy)) },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(policy.label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                Text(policy.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        if (!isEditMode) {
            CricHubCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Initial confirmed teams (optional)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text(
                        text = "Add known teams now or confirm incoming team requests later inside Organizer Workspace.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TeamComboBox(
                        label = "Add team",
                        selectedTeam = activePickerSlot,
                        opposingTeam = null,
                        availableTeams = candidates.filter { c -> selectedInitialTeams.none { it.teamId == c.id } },
                        recentTeamIds = recentTeamIds,
                        isTeamA = true,
                        defaultSquadSize = draft.playersPerTeam,
                        showSaveToMyTeamsAction = false,
                        onSelectExisting = { candidate ->
                            val slot = SelectedTeamSlot(
                                teamId = candidate.id,
                                name = candidate.name,
                                shortName = candidate.shortName,
                                city = candidate.city,
                                logoUrl = candidate.logoUrl,
                                isExisting = true,
                                players = candidate.players,
                            )
                            onAddInitialTeam(slot)
                            activePickerSlot = null
                        },
                        onCreateInlineNewTeam = { normalizedName ->
                            val newSlot = TeamSelectionEngine.createInlineNewTeam(
                                rawName = normalizedName,
                                opposingSlot = null,
                                isTeamA = true,
                                squadSize = draft.playersPerTeam,
                            ).getOrNull()
                            if (newSlot != null) {
                                onAddInitialTeam(newSlot)
                                activePickerSlot = null
                            }
                        },
                        onClearSelection = { activePickerSlot = null },
                        testTag = "wizard_team_combo",
                    )

                    selectedInitialTeams.forEachIndexed { idx, slot ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${idx + 1}. ${slot.name}${if (slot.isExisting) " (Saved)" else " (New)"}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { onRemoveInitialTeam(slot.teamId) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(CricHubIcons.Close, contentDescription = "Remove ${slot.name}", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun WizardStep4PrizesRules(
    draft: TournamentDraft,
    onUpdate: (TournamentDraft) -> Unit,
) {
    var customAwardInput by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CricHubCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Prizes & awards", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CricHubOutlinedTextField(
                        value = if (draft.winnerCashInr == 0) "" else draft.winnerCashInr.toString(),
                        onValueChange = { raw -> onUpdate(draft.copy(winnerCashInr = raw.filter { it.isDigit() }.toIntOrNull() ?: 0)) },
                        label = { Text("Winner cash (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    CricHubOutlinedTextField(
                        value = if (draft.runnerUpCashInr == 0) "" else draft.runnerUpCashInr.toString(),
                        onValueChange = { raw -> onUpdate(draft.copy(runnerUpCashInr = raw.filter { it.isDigit() }.toIntOrNull() ?: 0)) },
                        label = { Text("Runner-up (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Winner trophy included", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = draft.winnerTrophy, onCheckedChange = { onUpdate(draft.copy(winnerTrophy = it)) })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Runner-up trophy included", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = draft.runnerUpTrophy, onCheckedChange = { onUpdate(draft.copy(runnerUpTrophy = it)) })
                }

                HorizontalDivider()
                Text("Player awards", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Player of the Tournament (MVP)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = draft.enableMvpAward, onCheckedChange = { onUpdate(draft.copy(enableMvpAward = it)) })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Best Batter", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = draft.enableBestBatterAward, onCheckedChange = { onUpdate(draft.copy(enableBestBatterAward = it)) })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Best Bowler", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = draft.enableBestBowlerAward, onCheckedChange = { onUpdate(draft.copy(enableBestBowlerAward = it)) })
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CricHubOutlinedTextField(
                        value = customAwardInput,
                        onValueChange = { customAwardInput = it },
                        label = { Text("Custom award (e.g. Best Catch)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = {
                            val clean = customAwardInput.trim()
                            if (clean.isNotBlank() && clean !in draft.customAwardLabels) {
                                onUpdate(draft.copy(customAwardLabels = draft.customAwardLabels + clean))
                                customAwardInput = ""
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) { Text("Add") }
                }
                if (draft.customAwardLabels.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        draft.customAwardLabels.forEach { a ->
                            FilterChip(
                                selected = true,
                                onClick = { onUpdate(draft.copy(customAwardLabels = draft.customAwardLabels - a)) },
                                label = { Text("$a ×") },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun WizardStep5Organizer(
    draft: TournamentDraft,
    onUpdate: (TournamentDraft) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CricHubCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Organizer contact", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                CricHubOutlinedTextField(
                    value = draft.contactName,
                    onValueChange = { onUpdate(draft.copy(contactName = it)) },
                    label = { Text("Organizer / secretary name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                CricHubOutlinedTextField(
                    value = draft.primaryMobile,
                    onValueChange = { onUpdate(draft.copy(primaryMobile = it)) },
                    label = { Text("Primary mobile number *") },
                    placeholder = { Text("+91 9876543210") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                CricHubOutlinedTextField(
                    value = draft.whatsappNumber,
                    onValueChange = { onUpdate(draft.copy(whatsappNumber = it)) },
                    label = { Text("WhatsApp number (optional)") },
                    placeholder = { Text("Defaults to primary mobile") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                CricHubOutlinedTextField(
                    value = draft.organizationName,
                    onValueChange = { onUpdate(draft.copy(organizationName = it)) },
                    label = { Text("Club / association name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        CricHubCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Public privacy settings", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Display organizer name on public page", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = draft.publicShowName, onCheckedChange = { onUpdate(draft.copy(publicShowName = it)) })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Allow public 'Call organizer' button", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = draft.publicShowPhone, onCheckedChange = { onUpdate(draft.copy(publicShowPhone = it)) })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Allow public WhatsApp inquiry button", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = draft.publicShowWhatsapp, onCheckedChange = { onUpdate(draft.copy(publicShowWhatsapp = it)) })
                }
            }
        }
    }
}

@Composable
internal fun WizardStep6Review(
    draft: TournamentDraft,
    initialTeamCount: Int,
    missingFields: List<Pair<String, Int>>,
    onEditStep: (Int) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val draftPlayingConditions = PlayingConditions(
        format = draft.playingFormat,
        customFormatName = draft.customFormatName,
        customFormatDescription = draft.customFormatDescription,
        pitchLengthYards = draft.pitchLengthYards,
        bowlingDeliveryStyle = draft.bowlingDeliveryStyle,
        runUpRestrictions = draft.runUpRestrictions,
        customRules = draft.customRules,
    )

    Column(
        modifier = Modifier.testTag("wizard_review_container"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (missingFields.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = semantic.wicketBg,
                border = BorderStroke(1.dp, semantic.wicketBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wizard_review_missing_alert"),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Missing mandatory fields",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = semantic.wicket,
                    )
                    missingFields.forEach { (label, step) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEditStep(step) }
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "• $label",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Edit (Step $step)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        // 1. Tournament details
        val groundLocation = listOf(
            draft.venueName.trim(),
            draft.areaVillage.trim(),
            draft.city.trim(),
            draft.state.trim(),
        ).filter { it.isNotBlank() }.distinct().joinToString(", ")
        val dateRange = buildString {
            append(draft.startDateLabel.ifBlank { "" })
            if (draft.endDateLabel.isNotBlank()) {
                if (isNotEmpty()) append(" – ")
                append(draft.endDateLabel)
            }
        }
        WizardReviewSectionCard(
            title = "Tournament details",
            editTestTag = "wizard_review_edit_1",
            onEdit = { onEditStep(1) },
        ) {
            WizardReviewRow(
                label = "Tournament name",
                value = draft.name.trim(),
                isMissing = draft.name.trim().length < 2,
                onFixClick = { onEditStep(1) },
            )
            WizardReviewRow(
                label = "Organizer",
                value = draft.contactName.trim().ifBlank { draft.organizationName.trim() },
                isMissing = draft.contactName.trim().isBlank(),
                onFixClick = { onEditStep(5) },
            )
            WizardReviewRow(
                label = "Ground & location",
                value = groundLocation,
                isMissing = draft.venueName.trim().isBlank() || draft.city.trim().isBlank(),
                onFixClick = { onEditStep(2) },
            )
            WizardReviewRow(
                label = "Dates & duration",
                value = dateRange,
                isMissing = draft.startDateLabel.isBlank(),
                onFixClick = { onEditStep(1) },
            )
        }

        // 2. Cricket configuration
        val playingFormatName = if (draft.playingFormat == com.crichub.app.domain.scoring.PlayingFormat.NOT_SPECIFIED) {
            ""
        } else {
            playingFormatDisplayName(context, draftPlayingConditions)
        }
        val customRulesText = buildList {
            if (draft.matchRules.lastManBatting) add("Last man batting")
            if (draft.matchRules.freeHitOnNoBall) add("Free hit")
            if (!draft.matchRules.rebowlWide) add("No rebowl wide")
            addAll(draft.customRules.take(3))
        }.joinToString(", ").ifBlank { "Standard local rules" }

        WizardReviewSectionCard(
            title = "Cricket configuration",
            editTestTag = "wizard_review_edit_2",
            onEdit = { onEditStep(2) },
        ) {
            WizardReviewRow(
                label = "Cricket format",
                value = playingFormatName,
                isMissing = draft.playingFormat == com.crichub.app.domain.scoring.PlayingFormat.NOT_SPECIFIED,
                onFixClick = { onEditStep(1) },
            )
            WizardReviewRow(
                label = "Ball type",
                value = draft.ballType.displayName,
            )
            WizardReviewRow(
                label = "Overs",
                value = "${draft.oversPerMatch} overs / match · ${draft.playersPerTeam} players",
            )
            WizardReviewRow(
                label = "Structure",
                value = draft.format.label,
            )
            WizardReviewRow(
                label = "Expected teams",
                value = if (initialTeamCount > 0) "${draft.maxTeams} max ($initialTeamCount added)" else "${draft.maxTeams} teams",
            )
            WizardReviewRow(
                label = "Custom rules",
                value = customRulesText,
            )
        }

        // 3. Fees and prizes
        val prizeWinnerText = buildList {
            if (draft.winnerCashInr > 0) add("₹${formatInr(draft.winnerCashInr)}")
            if (draft.winnerTrophy) add("Trophy")
            if (draft.winnerExtraLabel.isNotBlank()) add(draft.winnerExtraLabel.trim())
        }.joinToString(" + ").ifBlank { "None" }
        val prizeRunnerText = buildList {
            if (draft.runnerUpCashInr > 0) add("₹${formatInr(draft.runnerUpCashInr)}")
            if (draft.runnerUpTrophy) add("Trophy")
            if (draft.runnerUpExtraLabel.isNotBlank()) add(draft.runnerUpExtraLabel.trim())
        }.joinToString(" + ").ifBlank { "None" }
        val awardsList = buildList {
            if (draft.enableMvpAward) add("MVP")
            if (draft.enableBestBatterAward) add("Best Batter")
            if (draft.enableBestBowlerAward) add("Best Bowler")
            addAll(draft.customAwardLabels)
        }.joinToString(", ").ifBlank { "None" }

        WizardReviewSectionCard(
            title = "Fees and prizes",
            editTestTag = "wizard_review_edit_4",
            onEdit = { onEditStep(4) },
        ) {
            WizardReviewRow(
                label = "Entry fee",
                value = if (draft.entryFeeInr > 0) "₹${formatInr(draft.entryFeeInr)} / team" else "Free entry",
            )
            WizardReviewRow(
                label = "Advance payment",
                value = if (draft.advanceRequired && draft.requiredAdvanceInr > 0) {
                    "₹${formatInr(draft.requiredAdvanceInr)} required"
                } else {
                    "Not required"
                },
            )
            WizardReviewRow(
                label = "Winner prize",
                value = prizeWinnerText,
            )
            WizardReviewRow(
                label = "Runner-up prize",
                value = prizeRunnerText,
            )
            WizardReviewRow(
                label = "Additional awards",
                value = awardsList,
            )
        }

        // 4. Registration and contact
        val regSummary = buildList {
            add(draft.squadPolicy.label)
            add(if (draft.waitlistEnabled) "Waitlist on" else "No waitlist")
            if (draft.registrationDeadlineLabel.isNotBlank()) add("Closes ${draft.registrationDeadlineLabel}")
        }.joinToString(" · ")
        val contactSummary = buildList {
            if (draft.primaryMobile.isNotBlank()) add(draft.primaryMobile)
            if (draft.whatsappNumber.isNotBlank()) add("WA: ${draft.whatsappNumber}")
            if (draft.publicShowPhone) add("Phone visible")
        }.joinToString(" · ")

        WizardReviewSectionCard(
            title = "Registration and contact",
            editTestTag = "wizard_review_edit_5",
            onEdit = { onEditStep(5) },
        ) {
            WizardReviewRow(
                label = "Registration",
                value = regSummary,
            )
            WizardReviewRow(
                label = "Public contact",
                value = contactSummary,
                isMissing = draft.primaryMobile.trim().length < 6,
                onFixClick = { onEditStep(5) },
            )
            WizardReviewRow(
                label = "Instructions & notes",
                value = draft.description.ifBlank { "None added" },
            )
        }
    }
}

@Composable
private fun WizardReviewSectionCard(
    title: String,
    editTestTag: String,
    onEdit: () -> Unit,
    content: @Composable () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(semantic.mintTint)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
                TextButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(editTestTag),
                ) {
                    Text("Edit", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
            HorizontalDivider(color = semantic.cardBorder, thickness = 0.8.dp)
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun WizardReviewRow(
    label: String,
    value: String,
    isMissing: Boolean = false,
    onFixClick: (() -> Unit)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (isMissing && onFixClick != null) it.clickable(onClick = onFixClick) else it },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.9f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (isMissing && value.isBlank()) "Required — tap to fill" else value.ifBlank { "—" },
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = if (isMissing) FontWeight.Bold else FontWeight.SemiBold,
            ),
            color = if (isMissing) semantic.wicket else MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.weight(1.3f),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TournamentDatePickerField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "Select date",
    modifier: Modifier = Modifier,
    testTag: String = "date_picker_field",
) {
    var showModal by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = System.currentTimeMillis()
    )

    Box(modifier = modifier) {
        CricHubOutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            placeholder = { Text(placeholder) },
            trailingIcon = {
                IconButton(onClick = { showModal = true }) {
                    Icon(CricHubIcons.Calendar, contentDescription = "Pick date")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .clickable { showModal = true },
        )
    }

    if (showModal) {
        DatePickerDialog(
            onDismissRequest = { showModal = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val formatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            onValueChange(formatter.format(Date(millis)))
                        }
                        showModal = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showModal = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
