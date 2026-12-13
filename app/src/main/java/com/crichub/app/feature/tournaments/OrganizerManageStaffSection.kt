package com.crichub.app.feature.tournaments

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.crichub.app.R
import com.crichub.app.core.database.OrganizerInvitationEntity
import com.crichub.app.core.designsystem.CricHubBottomSheetHeader
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.OrganizerMemberRecord
import com.crichub.app.domain.scoring.TournamentRole
import com.crichub.app.domain.scoring.UserSearchResult
import com.crichub.app.ui.theme.CricHubThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Role-based Manage Organizers experience.
 * Completely replaces legacy UUID copy/paste with debounced registered-user search
 * showing ONLY public name, avatar/initials, and public locality.
 */
@Composable
fun OrganizerManageStaffSection(
    overview: TournamentOverview,
    userRole: TournamentRole,
    invitations: List<OrganizerInvitationEntity>,
    onSearchUsers: suspend (String) -> List<UserSearchResult>,
    onInviteStaff: suspend (UserSearchResult, TournamentRole) -> Result<Unit>,
    onChangeStaffRole: suspend (targetUid: String, newRole: TournamentRole) -> Result<Unit>,
    onRevokeStaff: suspend (targetUid: String) -> Result<Unit>,
    onCancelInvitation: suspend (inviteeUid: String) -> Result<Unit>,
) {
    val context = LocalContext.current
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()
    val isOwner = userRole == TournamentRole.OWNER

    var showInviteSheet by remember { mutableStateOf(false) }
    var revokingMember by remember { mutableStateOf<OrganizerMemberRecord?>(null) }

    val members = remember(overview.config.organizerMembers, overview.config.organizer) {
        val explicit = overview.config.organizerMembers
        if (explicit.isNotEmpty()) {
            explicit
        } else {
            val coOrgs = overview.config.organizer.coOrganizerUids.map { uid ->
                OrganizerMemberRecord(
                    userUid = uid,
                    displayName = "Co-organizer",
                    role = TournamentRole.CO_ORGANIZER,
                )
            }
            val scorers = overview.config.organizer.scorerUids.map { uid ->
                OrganizerMemberRecord(
                    userUid = uid,
                    displayName = "Scorer",
                    role = TournamentRole.SCORER,
                )
            }
            coOrgs + scorers
        }
    }
    val coOrganizers = members.filter { it.role == TournamentRole.CO_ORGANIZER }
    val scorers = members.filter { it.role == TournamentRole.SCORER }
    val pendingInvites = invitations.filter { it.status == "PENDING" }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (isOwner) {
            Button(
                onClick = { showInviteSheet = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("staff_open_invite_sheet_btn"),
            ) {
                Icon(CricHubIcons.UserPlus, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Invite Co-organizer or Scorer", fontWeight = FontWeight.Bold)
            }
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = semantic.subtleSurface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Only the Tournament Owner can invite, change roles, or revoke organizer access.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        // Tournament Owner
        Text(
            text = stringResource(R.string.staff_owner_label),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        )
        CricHubCard(modifier = Modifier.fillMaxWidth()) {
            StaffMemberRow(
                name = overview.entity.creatorName.ifBlank {
                    overview.config.organizer.contactName.ifBlank { "Tournament Owner" }
                },
                city = overview.config.location.city,
                photoUrl = null,
                role = TournamentRole.OWNER,
                canManage = false,
                onChangeRole = {},
                onRevoke = {},
            )
        }

        // Active Co-organizers
        Text(
            text = "${stringResource(R.string.staff_coorganizers_label)} (${coOrganizers.size})",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        )
        CricHubCard(modifier = Modifier.fillMaxWidth()) {
            if (coOrganizers.isEmpty()) {
                Text(
                    text = "No co-organizers assigned yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            } else {
                Column {
                    coOrganizers.forEachIndexed { idx, member ->
                        if (idx > 0) HorizontalDivider(color = semantic.cardBorder)
                        StaffMemberRow(
                            name = member.displayName,
                            city = member.city,
                            photoUrl = member.photoUrl,
                            role = member.role,
                            canManage = isOwner,
                            onChangeRole = { newRole ->
                                scope.launch {
                                    onChangeStaffRole(member.userUid, newRole).onFailure { err ->
                                        Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onRevoke = { revokingMember = member },
                        )
                    }
                }
            }
        }

        // Active Scorers
        Text(
            text = "${stringResource(R.string.staff_scorers_label)} (${scorers.size})",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        )
        CricHubCard(modifier = Modifier.fillMaxWidth()) {
            if (scorers.isEmpty()) {
                Text(
                    text = "No scorers assigned yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            } else {
                Column {
                    scorers.forEachIndexed { idx, member ->
                        if (idx > 0) HorizontalDivider(color = semantic.cardBorder)
                        StaffMemberRow(
                            name = member.displayName,
                            city = member.city,
                            photoUrl = member.photoUrl,
                            role = member.role,
                            canManage = isOwner,
                            onChangeRole = { newRole ->
                                scope.launch {
                                    onChangeStaffRole(member.userUid, newRole).onFailure { err ->
                                        Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onRevoke = { revokingMember = member },
                        )
                    }
                }
            }
        }

        // Pending Invitations
        if (pendingInvites.isNotEmpty() || isOwner) {
            Text(
                text = "${stringResource(R.string.staff_pending_invites_label)} (${pendingInvites.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
            CricHubCard(modifier = Modifier.fillMaxWidth()) {
                if (pendingInvites.isEmpty()) {
                    Text(
                        text = "No pending invitations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                } else {
                    Column {
                        pendingInvites.forEachIndexed { idx, inv ->
                            if (idx > 0) HorizontalDivider(color = semantic.cardBorder)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StaffAvatarCircle(name = inv.inviteeName, photoUrl = null)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = inv.inviteeName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                    val roleEnum = TournamentRole.entries.firstOrNull { it.name == inv.role } ?: TournamentRole.SCORER
                                    Text(
                                        text = listOfNotNull(
                                            roleEnum.label,
                                            inv.inviteeCity.takeIf { it.isNotBlank() },
                                            "Pending",
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.gold,
                                    )
                                }
                                if (isOwner) {
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                onCancelInvitation(inv.inviteeUid).onFailure { err ->
                                                    Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("cancel_invite_${inv.inviteeUid}"),
                                    ) {
                                        Text(stringResource(R.string.staff_cancel_invite), color = semantic.wicket)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInviteSheet && isOwner) {
        InviteRegisteredUserSheet(
            ownerUid = overview.entity.ownerUid.orEmpty(),
            existingMemberUids = members.map { it.userUid }.toSet(),
            pendingInviteUids = pendingInvites.map { it.inviteeUid }.toSet(),
            onDismiss = { showInviteSheet = false },
            onSearchUsers = onSearchUsers,
            onInvite = onInviteStaff,
        )
    }

    revokingMember?.let { target ->
        AlertDialog(
            onDismissRequest = { revokingMember = null },
            title = { Text("Revoke access?") },
            text = { Text("Remove ${target.displayName}'s ${target.role.label} access from ${overview.entity.name}?") },
            confirmButton = {
                Button(
                    onClick = {
                        val uid = target.userUid
                        revokingMember = null
                        scope.launch {
                            onRevokeStaff(uid).onFailure { err ->
                                Toast.makeText(context, err.message ?: "Failed to revoke access.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                ) { Text(stringResource(R.string.staff_revoke)) }
            },
            dismissButton = {
                TextButton(onClick = { revokingMember = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun StaffMemberRow(
    name: String,
    city: String,
    photoUrl: String?,
    role: TournamentRole,
    canManage: Boolean,
    onChangeRole: (TournamentRole) -> Unit,
    onRevoke: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StaffAvatarCircle(name = name, photoUrl = photoUrl)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOfNotNull(
                    role.label,
                    city.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (canManage) {
            Box {
                OutlinedButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(role.label)
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    val alternate = if (role == TournamentRole.CO_ORGANIZER) {
                        TournamentRole.SCORER
                    } else {
                        TournamentRole.CO_ORGANIZER
                    }
                    DropdownMenuItem(
                        text = { Text("Switch to ${alternate.label}") },
                        onClick = {
                            showMenu = false
                            onChangeRole(alternate)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.staff_revoke), color = CricHubThemeTokens.colors.wicket) },
                        onClick = {
                            showMenu = false
                            onRevoke()
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun StaffAvatarCircle(
    name: String,
    photoUrl: String?,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val initials = remember(name) {
        name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "U" }
    }
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(semantic.mintTint),
        contentAlignment = Alignment.Center,
    ) {
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape),
            )
        } else {
            Text(
                text = initials,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InviteRegisteredUserSheet(
    ownerUid: String,
    existingMemberUids: Set<String>,
    pendingInviteUids: Set<String>,
    onDismiss: () -> Unit,
    onSearchUsers: suspend (String) -> List<UserSearchResult>,
    onInvite: suspend (UserSearchResult, TournamentRole) -> Result<Unit>,
) {
    val semantic = CricHubThemeTokens.colors
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<UserSearchResult>>(emptyList()) }
    var selectedUser by remember { mutableStateOf<UserSearchResult?>(null) }
    var selectedRole by remember { mutableStateOf(TournamentRole.CO_ORGANIZER) }
    var isInviting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(query) {
        val clean = query.trim()
        if (clean.length < 2) {
            results = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(320)
        results = onSearchUsers(clean)
        isSearching = false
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
                    title = "Invite Organizer or Scorer",
                    onDismiss = onDismiss,
                )

                val searchHint = stringResource(R.string.staff_search_hint)
                CricHubOutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        errorMsg = null
                    },
                    label = { Text("Search registered CricHub user") },
                    placeholder = { Text(searchHint) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_user_search_input"),
                )

                Text(
                    text = "Assign role",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(TournamentRole.CO_ORGANIZER, TournamentRole.SCORER).forEach { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            label = { Text(role.label) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("invite_role_${role.name.lowercase()}"),
                        )
                    }
                }
                Text(
                    text = selectedRole.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = semantic.wicket)
                }

                val cleanQuery = query.trim()
                val directCandidate = remember(cleanQuery) {
                    if (cleanQuery.length >= 2) {
                        val safeKey = "user_" + cleanQuery.lowercase().replace(Regex("[^a-z0-9_]"), "_")
                        UserSearchResult(
                            userUid = safeKey,
                            fullName = cleanQuery,
                            profileImageUrl = null,
                            city = "Invite by Name",
                        )
                    } else null
                }

                val displayList = remember(results, directCandidate) {
                    val list = mutableListOf<UserSearchResult>()
                    if (directCandidate != null) {
                        list.add(directCandidate)
                    }
                    results.forEach { r ->
                        if (directCandidate == null || !r.fullName.equals(directCandidate.fullName, ignoreCase = true)) {
                            list.add(r)
                        }
                    }
                    list
                }

                if (isSearching) {
                    Text(
                        text = "Searching registered accounts…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (cleanQuery.length >= 2) {
                    displayList.forEach { user ->
                        val isOwner = user.userUid == ownerUid
                        val alreadyMember = user.userUid in existingMemberUids
                        val alreadyPending = user.userUid in pendingInviteUids
                        val eligible = !isOwner && !alreadyMember && !alreadyPending
                        val isSelected = selectedUser?.userUid == user.userUid

                        Surface(
                            onClick = { if (eligible) selectedUser = user },
                            enabled = eligible,
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) semantic.mintTint else semantic.subtleSurface,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else semantic.cardBorder,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("invite_user_result_${user.userUid}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StaffAvatarCircle(name = user.fullName, photoUrl = user.profileImageUrl)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user.fullName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val sub = when {
                                        isOwner -> "Tournament Owner"
                                        alreadyMember -> "Already assigned"
                                        alreadyPending -> "Invitation pending"
                                        user.city == "Invite by Name" -> "Invite by Name (Direct Invite)"
                                        user.city.isNotBlank() -> user.city
                                        else -> "Registered account"
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = CricHubIcons.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        val picked = selectedUser ?: return@Button
                        isInviting = true
                        errorMsg = null
                        scope.launch {
                            onInvite(picked, selectedRole).fold(
                                onSuccess = {
                                    isInviting = false
                                    onDismiss()
                                },
                                onFailure = { err ->
                                    isInviting = false
                                    errorMsg = err.message ?: "Failed to send invitation."
                                },
                            )
                        }
                    },
                    enabled = selectedUser != null && !isInviting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("send_staff_invitation_btn"),
                ) {
                    Text(if (isInviting) "Sending…" else stringResource(R.string.staff_invite_cta))
                }
            }
        }
    }
}
