package com.crichub.app.feature.tournaments

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.EmptyStateCard
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.TournamentAnnouncement
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class OrganizerMoreDestination(
    val label: String,
    val subtitle: String,
    val icon: ImageVector,
) {
    STANDINGS(
        label = "Standings",
        subtitle = "Points table, NRR & knockout bracket",
        icon = CricHubIcons.Trophy,
    ),
    STATISTICS(
        label = "Statistics",
        subtitle = "Most runs, wickets, economy & MVP",
        icon = CricHubIcons.BarChart,
    ),
    AWARDS(
        label = "Awards",
        subtitle = "Champion, runner-up & individual honours",
        icon = CricHubIcons.Award,
    ),
    POSTER_STUDIO(
        label = "Poster Studio",
        subtitle = "AI-powered promotional posters",
        icon = CricHubIcons.Image,
    ),
    ANNOUNCEMENTS(
        label = "Announcements",
        subtitle = "Post updates & share to WhatsApp",
        icon = CricHubIcons.Megaphone,
    ),
    PERMISSIONS(
        label = "Organizer Permissions",
        subtitle = "Manage co-organizers & match scorers",
        icon = CricHubIcons.Shield,
    ),
    SETTINGS(
        label = "Settings",
        subtitle = "Rules, visibility, registration & archive",
        icon = CricHubIcons.Settings,
    ),
}

@Composable
fun OrganizerMoreHub(
    overview: TournamentOverview,
    onSelectDestination: (OrganizerMoreDestination) -> Unit,
    onOpenPosterStudio: () -> Unit,
    onDeleteTournament: suspend () -> Unit = {},
    onDeletedBack: () -> Unit = {},
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val announcementCount = overview.config.announcements.size
    val staffCount = 1 + overview.config.organizer.coOrganizerUids.size + overview.config.organizer.scorerUids.size
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        MoreMenuGroup(
            groupTitle = "COMPETITION & RECORDS",
            items = listOf(
                MoreMenuRowModel(
                    destination = OrganizerMoreDestination.STANDINGS,
                    badge = overview.format.label,
                ),
                MoreMenuRowModel(
                    destination = OrganizerMoreDestination.STATISTICS,
                    badge = "${overview.fixtures.count { it.isCompleted }} scored",
                ),
                MoreMenuRowModel(
                    destination = OrganizerMoreDestination.AWARDS,
                    badge = if (overview.config.awards.awardsFinalized) "Published" else null,
                ),
            ),
            onClick = { dest -> onSelectDestination(dest) },
        )

        MoreMenuGroup(
            groupTitle = "MEDIA & OUTREACH",
            items = listOf(
                MoreMenuRowModel(
                    destination = OrganizerMoreDestination.POSTER_STUDIO,
                    badge = "AI Studio",
                ),
                MoreMenuRowModel(
                    destination = OrganizerMoreDestination.ANNOUNCEMENTS,
                    badge = if (announcementCount > 0) "$announcementCount posted" else null,
                ),
            ),
            onClick = { dest ->
                if (dest == OrganizerMoreDestination.POSTER_STUDIO) {
                    onOpenPosterStudio()
                } else {
                    onSelectDestination(dest)
                }
            },
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "ADMINISTRATION",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                ),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            CricHubCard {
                Column {
                    MoreMenuRowItem(
                        title = OrganizerMoreDestination.PERMISSIONS.label,
                        subtitle = OrganizerMoreDestination.PERMISSIONS.subtitle,
                        icon = OrganizerMoreDestination.PERMISSIONS.icon,
                        badge = "$staffCount active",
                        onClick = { onSelectDestination(OrganizerMoreDestination.PERMISSIONS) },
                        modifier = Modifier.testTag("more_item_permissions"),
                    )
                    HorizontalDivider(color = semantic.cardBorder)
                    MoreMenuRowItem(
                        title = "Delete tournament",
                        subtitle = "Permanently remove this tournament and cloud records",
                        icon = CricHubIcons.Trash,
                        badge = null,
                        destructive = true,
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.testTag("more_item_delete_tournament"),
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = semantic.subtleSurface,
            border = BorderStroke(1.dp, semantic.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = CricHubIcons.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Organizer controls stay private. Only published fixtures, standings, and public info appear to teams and fans.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!isDeleting) showDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = "Delete tournament?",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            },
            text = {
                Text(
                    text = "This permanently deletes ${overview.entity.name}, including registrations, fixtures, finance entries, and synced cloud data.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!isDeleting) {
                            isDeleting = true
                            showDeleteDialog = false
                            Toast.makeText(context, "Tournament deleted", Toast.LENGTH_SHORT).show()
                            onDeletedBack()
                            scope.launch {
                                try {
                                    onDeleteTournament()
                                } catch (_: Exception) {
                                    // Deletion handled gracefully locally and via sync queue
                                }
                            }
                        }
                    },
                    enabled = !isDeleting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("confirm_delete_tournament_button"),
                ) {
                    Text(if (isDeleting) "Deleting..." else "Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteDialog = false },
                    enabled = !isDeleting,
                ) {
                    Text("Cancel")
                }
            },
            modifier = Modifier.testTag("delete_tournament_confirm_dialog"),
        )
    }
}

private data class MoreMenuRowModel(
    val destination: OrganizerMoreDestination,
    val badge: String?,
)

@Composable
private fun MoreMenuGroup(
    groupTitle: String,
    items: List<MoreMenuRowModel>,
    onClick: (OrganizerMoreDestination) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = groupTitle,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            ),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        CricHubCard {
            Column {
                items.forEachIndexed { index, item ->
                    MoreMenuRowItem(
                        title = item.destination.label,
                        subtitle = item.destination.subtitle,
                        icon = item.destination.icon,
                        badge = item.badge,
                        onClick = { onClick(item.destination) },
                        modifier = Modifier.testTag("more_item_${item.destination.name.lowercase()}"),
                    )
                    if (index < items.lastIndex) {
                        HorizontalDivider(color = semantic.cardBorder)
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreMenuRowItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badge: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
) {
    val semantic = CricHubThemeTokens.colors
    val iconBg = if (destructive) semantic.wicketBg else semantic.mintTint
    val iconTint = if (destructive) semantic.wicket else MaterialTheme.colorScheme.primary
    val titleColor = if (destructive) semantic.wicket else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!badge.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = semantic.subtleSurface,
                border = BorderStroke(1.dp, semantic.cardBorder),
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    maxLines = 1,
                )
            }
        }
        Icon(
            imageVector = CricHubIcons.ChevronRight,
            contentDescription = null,
            tint = if (destructive) semantic.wicket else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
fun OrganizerAnnouncementsSection(
    overview: TournamentOverview,
    currentAuthUid: String?,
    onSaveAnnouncements: suspend (List<TournamentAnnouncement>) -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val announcements = overview.config.announcements

    var showComposer by remember { mutableStateOf(false) }
    var draftTitle by remember { mutableStateOf("") }
    var draftMessage by remember { mutableStateOf("") }
    var draftPinned by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("dd MMM · h:mm a", Locale.getDefault()) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Announcements",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "Keep captains and spectators informed on schedule or ground updates.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (announcements.isNotEmpty() && !showComposer) {
                Button(
                    onClick = { showComposer = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("announcements_new_button"),
                ) {
                    Icon(CricHubIcons.Plus, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Post update")
                }
            }
        }

        if (showComposer) {
            CricHubCard(
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "NEW ANNOUNCEMENT",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    CricHubOutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it },
                        label = { Text("Headline (e.g. Ground inspection at 8 AM)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("announcement_title_input"),
                    )
                    CricHubOutlinedTextField(
                        value = draftMessage,
                        onValueChange = { draftMessage = it },
                        label = { Text("Details for captains & teams") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("announcement_message_input"),
                    )
                    SettingSwitchRow(
                        label = "Pin to top",
                        checked = draftPinned,
                        onCheckedChange = { draftPinned = it },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                showComposer = false
                                draftTitle = ""
                                draftMessage = ""
                                draftPinned = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                val title = draftTitle.trim()
                                val msg = draftMessage.trim()
                                if (title.isBlank() || msg.isBlank()) {
                                    Toast.makeText(context, "Enter both headline and details.", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                if (!isSaving) {
                                    isSaving = true
                                    scope.launch {
                                        val entry = TournamentAnnouncement(
                                            title = title,
                                            message = msg,
                                            pinned = draftPinned,
                                            createdByUid = currentAuthUid,
                                        )
                                        onSaveAnnouncements(listOf(entry) + announcements)
                                        draftTitle = ""
                                        draftMessage = ""
                                        draftPinned = false
                                        showComposer = false
                                        isSaving = false
                                        Toast.makeText(context, "Announcement published", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("announcement_publish_button"),
                        ) {
                            Text(if (isSaving) "Saving..." else "Publish")
                        }
                    }
                }
            }
        }

        if (announcements.isEmpty() && !showComposer) {
            EmptyStateCard(
                title = "No announcements yet",
                description = "Post weather alerts, reporting times, rule clarifications, or draw updates for teams.",
                icon = CricHubIcons.Megaphone,
                actionLabel = "Post first announcement",
                onAction = { showComposer = true },
                modifier = Modifier.testTag("announcements_empty_card"),
            )
        } else {
            announcements.forEach { item ->
                CricHubCard(modifier = Modifier.testTag("announcement_card_${item.id}")) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                if (item.pinned) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = semantic.mintTint,
                                    ) {
                                        Text(
                                            text = "PINNED",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = dateFormat.format(Date(item.createdAtMillis)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val updated = announcements.map { existing ->
                                                if (existing.id == item.id) existing.copy(pinned = !existing.pinned) else existing
                                            }.sortedWith(
                                                compareByDescending<TournamentAnnouncement> { it.pinned }
                                                    .thenByDescending { it.createdAtMillis },
                                            )
                                            onSaveAnnouncements(updated)
                                            Toast.makeText(
                                                context,
                                                if (item.pinned) "Announcement unpinned" else "Announcement pinned",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("announcement_pin_toggle_${item.id}"),
                                ) {
                                    Icon(
                                        imageVector = if (item.pinned) CricHubIcons.BookmarkFilled else CricHubIcons.Bookmark,
                                        contentDescription = if (item.pinned) "Unpin announcement" else "Pin announcement",
                                        tint = if (item.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val shareBody = buildString {
                                            appendLine("*${overview.entity.name}*")
                                            appendLine("*${item.title}*")
                                            appendLine()
                                            appendLine(item.message)
                                        }
                                        CardShareManager.launchTextShare(context, shareBody)
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = CricHubIcons.Share,
                                        contentDescription = "Share announcement",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            onSaveAnnouncements(announcements.filterNot { it.id == item.id })
                                            Toast.makeText(context, "Announcement removed", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = CricHubIcons.Trash,
                                        contentDescription = "Delete announcement",
                                        tint = semantic.wicket,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = item.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrganizerPermissionsSection(
    overview: TournamentOverview,
    currentAuthUid: String?,
    onSavePermissions: suspend (coOrganizerUids: List<String>, scorerUids: List<String>) -> Unit,
    onSearchUsers: (suspend (String) -> List<com.crichub.app.domain.scoring.UserSearchResult>)? = null,
) {
    val semantic = CricHubThemeTokens.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val coOrganizers = remember(overview.entity.id, overview.config.organizer.coOrganizerUids) {
        mutableStateListOf<String>().apply { addAll(overview.config.organizer.coOrganizerUids) }
    }
    val scorers = remember(overview.entity.id, overview.config.organizer.scorerUids) {
        mutableStateListOf<String>().apply { addAll(overview.config.organizer.scorerUids) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Organizer permissions",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        )

        CricHubCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "PRIMARY OWNER",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = overview.config.organizer.contactName.ifBlank { "Tournament Creator" },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = overview.entity.ownerUid ?: currentAuthUid ?: "Local organizer device",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = ScoreMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = semantic.mintTint,
                    ) {
                        Text(
                            text = "Owner",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                if (!currentAuthUid.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(currentAuthUid))
                            Toast.makeText(context, "Your UID copied", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text("Copy my UID")
                    }
                }
            }
        }

        CricHubCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "CO-ORGANIZERS",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Co-organizers can manage teams, fixtures, finances, awards, and settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (coOrganizers.isEmpty()) {
                    Text(
                        text = "No co-organizers added yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        coOrganizers.forEach { uid ->
                            FilterChip(
                                selected = true,
                                onClick = { coOrganizers.remove(uid) },
                                label = { Text("$uid ×") },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }
                }

                UserSearchDropdownField(
                    label = "Search co-organizer by name or UID",
                    onSearchUsers = onSearchUsers,
                    onUserSelected = { user ->
                        if (user.userUid !in coOrganizers) {
                            coOrganizers.add(user.userUid)
                        }
                    },
                    onAddRawUid = { uid ->
                        if (uid !in coOrganizers) {
                            coOrganizers.add(uid)
                        }
                    },
                    testTag = "permissions_coorg_input",
                )
            }
        }

        CricHubCard {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "AUTHORIZED SCORERS",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Authorized scorers can score live matches without accessing tournament finances or deletion controls.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (scorers.isEmpty()) {
                    Text(
                        text = "No dedicated scorers added yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        scorers.forEach { uid ->
                            FilterChip(
                                selected = true,
                                onClick = { scorers.remove(uid) },
                                label = { Text("$uid ×") },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            )
                        }
                    }
                }

                UserSearchDropdownField(
                    label = "Search scorer by name or UID",
                    onSearchUsers = onSearchUsers,
                    onUserSelected = { user ->
                        if (user.userUid !in scorers) {
                            scorers.add(user.userUid)
                        }
                    },
                    onAddRawUid = { uid ->
                        if (uid !in scorers) {
                            scorers.add(uid)
                        }
                    },
                    testTag = "permissions_scorer_input",
                )
            }
        }

        Button(
            onClick = {
                scope.launch {
                    onSavePermissions(coOrganizers.toList(), scorers.toList())
                    Toast.makeText(context, "Permissions saved", Toast.LENGTH_SHORT).show()
                }
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("save_organizer_permissions_button"),
        ) {
            Text("Save permissions", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun UserSearchDropdownField(
    label: String,
    onSearchUsers: (suspend (String) -> List<com.crichub.app.domain.scoring.UserSearchResult>)?,
    onUserSelected: (com.crichub.app.domain.scoring.UserSearchResult) -> Unit,
    onAddRawUid: (String) -> Unit,
    testTag: String,
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<com.crichub.app.domain.scoring.UserSearchResult>>(emptyList()) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CricHubOutlinedTextField(
                value = query,
                onValueChange = { q ->
                    query = q
                    if (q.trim().length >= 2 && onSearchUsers != null) {
                        scope.launch {
                            results = runCatching { onSearchUsers(q.trim()) }.getOrDefault(emptyList())
                        }
                    } else {
                        results = emptyList()
                    }
                },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag(testTag),
            )
            OutlinedButton(
                onClick = {
                    val clean = query.trim()
                    if (clean.isNotBlank()) {
                        onAddRawUid(clean)
                        query = ""
                        results = emptyList()
                    }
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) { Text("Add") }
        }

        if (query.isNotBlank() && results.isNotEmpty()) {
            CricHubCard(
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(6.dp)) {
                    results.forEach { res ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUserSelected(res)
                                    query = ""
                                    results = emptyList()
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = res.fullName.take(1).uppercase(),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = res.fullName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (res.city.isNotBlank()) "${res.city} • UID: ${res.userUid}" else "UID: ${res.userUid}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "+ Select",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier,
        )
    }
}
