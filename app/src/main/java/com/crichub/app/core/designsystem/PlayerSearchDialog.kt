package com.crichub.app.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun PlayerSearchDialog(
    onDismiss: () -> Unit,
    onSearchQuery: suspend (String) -> List<PlayerProfile>,
    onSelectPlayer: (PlayerProfile) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val semantic = CricHubThemeTokens.colors
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<PlayerProfile>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Search CricHub Player Directory") },
        text = {
            DismissFocusContainer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CricHubOutlinedTextField(
                        value = query,
                    onValueChange = { q ->
                        query = q
                        val normalized = q.trim()
                            .removePrefix("crichub://player/")
                            .removePrefix("CRICHUB://PLAYER/")
                            .trim()
                        if (normalized.isNotBlank()) {
                            scope.launch {
                                results = onSearchQuery(normalized)
                            }
                        } else {
                            results = emptyList()
                        }
                    },
                    placeholder = { Text("Name, ID (CH-XXXXXX), City, or QR link") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(results) { p ->
                        Surface(
                            onClick = { onSelectPlayer(p) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = if (!p.nickname.isNullOrBlank()) "${p.fullName} (${p.nickname})" else p.fullName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = "${p.playingRole.label} • ${p.city ?: p.country} • ${p.ownershipStatus.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(p.publicPlayerId, style = MaterialTheme.typography.labelSmall.copy(fontFamily = ScoreMonoFontFamily, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

