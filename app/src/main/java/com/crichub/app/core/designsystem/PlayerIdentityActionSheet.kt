package com.crichub.app.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.crichub.app.core.database.MatchPlayerEntity
import com.crichub.app.domain.scoring.PlayerOriginType
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.ui.theme.CricHubThemeTokens
import kotlinx.coroutines.launch

enum class PlayerIdentitySheetTab {
    EDIT_NAME,
    REPLACE_PLAYER,
    LINK_PROFILE,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerIdentityActionSheet(
    player: MatchPlayerEntity,
    eligibleReplacementCandidates: List<MatchPlayerEntity> = emptyList(),
    initialTab: PlayerIdentitySheetTab = PlayerIdentitySheetTab.EDIT_NAME,
    onDismiss: () -> Unit,
    onEditName: suspend (newName: String) -> Result<String?>,
    onReplacePlayer: (suspend (replacementName: String, teamPlayerId: String?, permanentPlayerId: String?) -> Result<Unit>)? = null,
    onLinkProfile: (suspend (permanentPlayerId: String) -> Result<Unit>)? = null,
    onPromoteToPermanent: (suspend () -> Result<Unit>)? = null,
    onSearchProfiles: (suspend (String) -> List<PlayerProfile>)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()

    val isLinkedPermanent = !player.permanentPlayerId.isNullOrBlank()
    val isLinkedTeam = !player.teamPlayerId.isNullOrBlank()

    val availableTabs = remember(onReplacePlayer, isLinkedPermanent, onLinkProfile, onPromoteToPermanent) {
        buildList {
            add(PlayerIdentitySheetTab.EDIT_NAME)
            if (onReplacePlayer != null) add(PlayerIdentitySheetTab.REPLACE_PLAYER)
            if (!isLinkedPermanent && (onLinkProfile != null || onPromoteToPermanent != null)) {
                add(PlayerIdentitySheetTab.LINK_PROFILE)
            }
        }
    }

    var activeTab by remember(player.id, initialTab) {
        mutableStateOf(if (initialTab in availableTabs) initialTab else PlayerIdentitySheetTab.EDIT_NAME)
    }

    var editedName by remember(player.id, player.displayName) { mutableStateOf(player.displayName) }
    var replaceNameInput by remember(player.id) { mutableStateOf("") }
    var selectedReplacementCandidate by remember(player.id) { mutableStateOf<MatchPlayerEntity?>(null) }
    var selectedDirectoryProfile by remember(player.id) { mutableStateOf<PlayerProfile?>(null) }
    var showReplaceDirectoryDialog by remember { mutableStateOf(false) }
    var showLinkDirectoryDialog by remember { mutableStateOf(false) }

    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember(player.id, activeTab) { mutableStateOf<String?>(null) }

    val scopeBadgeText = when {
        isLinkedPermanent && isLinkedTeam -> "Linked to CricHub ID & ${player.teamName}"
        isLinkedPermanent -> "Linked to CricHub ID"
        isLinkedTeam -> "Linked to ${player.teamName}"
        player.originType == PlayerOriginType.DEFAULT.name -> "Default match slot (match-only)"
        else -> "Match-only / Temporary participant"
    }

    val editImpactSummary = when {
        isLinkedPermanent -> "Updates the central CricHub profile and syncs across linked teams, matches, and tournaments."
        isLinkedTeam -> "Updates this player in ${player.teamName} and synchronizes across linked matches and tournament records."
        else -> "Updates this participant everywhere in this match without creating a public profile or altering saved team rosters."
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        DismissFocusContainer {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CricHubBottomSheetHeader(
                    title = player.displayName,
                    onDismiss = onDismiss,
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isLinkedPermanent || isLinkedTeam) semantic.mintTint else semantic.subtleSurface,
                    border = BorderStroke(
                        1.dp,
                        if (isLinkedPermanent || isLinkedTeam) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else semantic.cardBorder,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = scopeBadgeText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isLinkedPermanent || isLinkedTeam) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("identity_scope_badge"),
                    )
                }

                if (availableTabs.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        availableTabs.forEach { tab ->
                            val label = when (tab) {
                                PlayerIdentitySheetTab.EDIT_NAME -> "Edit Name"
                                PlayerIdentitySheetTab.REPLACE_PLAYER -> "Replace"
                                PlayerIdentitySheetTab.LINK_PROFILE -> "Link ID"
                            }
                            CricHubChipTab(
                                label = label,
                                selected = activeTab == tab,
                                onClick = {
                                    errorMessage = null
                                    activeTab = tab
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("identity_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.wicketBg,
                        border = BorderStroke(1.dp, semantic.wicketBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = CricHubIcons.Warning,
                                contentDescription = "Error",
                                tint = semantic.wicket,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = semantic.wicket,
                                modifier = Modifier.testTag("identity_sheet_error"),
                            )
                        }
                    }
                }

                when (activeTab) {
                    PlayerIdentitySheetTab.EDIT_NAME -> {
                        Text(
                            text = editImpactSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        CricHubOutlinedTextField(
                            value = editedName,
                            onValueChange = {
                                editedName = it
                                errorMessage = null
                            },
                            label = { Text("Corrected player name") },
                            placeholder = { Text("Enter full name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("identity_edit_name_input"),
                        )

                        Button(
                            onClick = {
                                val clean = editedName.trim()
                                if (clean.isBlank() || isSubmitting) return@Button
                                isSubmitting = true
                                errorMessage = null
                                scope.launch {
                                    val result = onEditName(clean)
                                    isSubmitting = false
                                    if (result.isSuccess) {
                                        onDismiss()
                                    } else {
                                        errorMessage = result.exceptionOrNull()?.message
                                            ?: "Could not update player name."
                                    }
                                }
                            },
                            enabled = editedName.trim().isNotBlank() && !isSubmitting,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("identity_confirm_rename_button"),
                        ) {
                            Text(
                                text = if (isSubmitting) "Saving..." else "Save corrected name",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }

                    PlayerIdentitySheetTab.REPLACE_PLAYER -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = semantic.subtleSurface,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Replacing ${player.displayName} selects a different person from this point on. Previously recorded runs, balls, wickets, and overs stay with ${player.displayName}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp),
                            )
                        }

                        if (eligibleReplacementCandidates.isNotEmpty()) {
                            val dropdownOptions = eligibleReplacementCandidates.map { cand ->
                                val badge = when {
                                    !cand.permanentPlayerId.isNullOrBlank() -> "Linked ID"
                                    !cand.teamPlayerId.isNullOrBlank() -> "Squad"
                                    else -> "Slot #${cand.squadIndex + 1}"
                                }
                                CricHubPlayerOption(
                                    name = cand.displayName,
                                    badgeText = badge,
                                    id = cand.id,
                                )
                            }
                            CricHubPlayerDropdownSelectorWithStatus(
                                label = "Choose another squad player",
                                selectedPlayer = selectedReplacementCandidate?.displayName.orEmpty(),
                                selectedPlayerId = selectedReplacementCandidate?.id,
                                options = dropdownOptions,
                                onPlayerSelected = {},
                                onOptionSelected = { opt ->
                                    val chosen = eligibleReplacementCandidates.firstOrNull { it.id == opt.id }
                                    selectedReplacementCandidate = chosen
                                    selectedDirectoryProfile = null
                                    if (chosen != null) {
                                        replaceNameInput = chosen.displayName
                                    }
                                    errorMessage = null
                                },
                                placeholder = "Select squad replacement",
                                testTag = "identity_replace_dropdown",
                                compact = true,
                            )
                        }

                        if (onSearchProfiles != null) {
                            OutlinedButton(
                                onClick = { showReplaceDirectoryDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("identity_replace_search_profile_btn"),
                            ) {
                                Icon(CricHubIcons.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = selectedDirectoryProfile?.let { "Selected: ${it.fullName} (${it.publicPlayerId})" }
                                        ?: "Pick from CricHub Player Directory",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        CricHubOutlinedTextField(
                            value = replaceNameInput,
                            onValueChange = {
                                replaceNameInput = it
                                if (selectedReplacementCandidate?.displayName != it) {
                                    selectedReplacementCandidate = null
                                }
                                if (selectedDirectoryProfile?.fullName != it) {
                                    selectedDirectoryProfile = null
                                }
                                errorMessage = null
                            },
                            label = { Text("Or enter replacement player name") },
                            placeholder = { Text("Replacement player name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("identity_replace_name_input"),
                        )

                        Button(
                            onClick = {
                                val cb = onReplacePlayer ?: return@Button
                                val clean = replaceNameInput.trim()
                                if (clean.isBlank() || isSubmitting) return@Button
                                isSubmitting = true
                                errorMessage = null
                                scope.launch {
                                    val teamPlayerId = selectedReplacementCandidate?.teamPlayerId
                                    val permId = selectedDirectoryProfile?.id ?: selectedReplacementCandidate?.permanentPlayerId
                                    val result = cb(clean, teamPlayerId, permId)
                                    isSubmitting = false
                                    if (result.isSuccess) {
                                        onDismiss()
                                    } else {
                                        errorMessage = result.exceptionOrNull()?.message
                                            ?: "Could not replace player."
                                    }
                                }
                            },
                            enabled = replaceNameInput.trim().isNotBlank() && !isSubmitting,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("identity_confirm_replace_button"),
                        ) {
                            Text(
                                text = if (isSubmitting) "Replacing..." else "Confirm player replacement",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }

                    PlayerIdentitySheetTab.LINK_PROFILE -> {
                        Text(
                            text = "Connect this match participant to a permanent CricHub Player ID so their match stats stay linked without duplicating records.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (onLinkProfile != null && onSearchProfiles != null) {
                            Button(
                                onClick = { showLinkDirectoryDialog = true },
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("identity_link_search_button"),
                            ) {
                                Icon(CricHubIcons.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Link Existing CricHub ID",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }

                        if (onPromoteToPermanent != null) {
                            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.6f))
                            OutlinedButton(
                                onClick = {
                                    if (isSubmitting) return@OutlinedButton
                                    isSubmitting = true
                                    errorMessage = null
                                    scope.launch {
                                        val res = onPromoteToPermanent()
                                        isSubmitting = false
                                        if (res.isSuccess) {
                                            onDismiss()
                                        } else {
                                            errorMessage = res.exceptionOrNull()?.message
                                                ?: "Could not create permanent player ID."
                                        }
                                    }
                                },
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("identity_promote_profile_button"),
                            ) {
                                Icon(CricHubIcons.UserPlus, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Create New Permanent Player ID",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReplaceDirectoryDialog && onSearchProfiles != null) {
        PlayerSearchDialog(
            onDismiss = { showReplaceDirectoryDialog = false },
            onSearchQuery = onSearchProfiles,
            onSelectPlayer = { profile ->
                selectedDirectoryProfile = profile
                selectedReplacementCandidate = null
                replaceNameInput = profile.fullName
                errorMessage = null
                showReplaceDirectoryDialog = false
            },
        )
    }

    if (showLinkDirectoryDialog && onSearchProfiles != null && onLinkProfile != null) {
        PlayerSearchDialog(
            onDismiss = { showLinkDirectoryDialog = false },
            onSearchQuery = onSearchProfiles,
            onSelectPlayer = { profile ->
                showLinkDirectoryDialog = false
                if (isSubmitting) return@PlayerSearchDialog
                isSubmitting = true
                errorMessage = null
                scope.launch {
                    val res = onLinkProfile(profile.id)
                    isSubmitting = false
                    if (res.isSuccess) {
                        onDismiss()
                    } else {
                        errorMessage = res.exceptionOrNull()?.message
                            ?: "Could not link player profile."
                    }
                }
            },
        )
    }
}
