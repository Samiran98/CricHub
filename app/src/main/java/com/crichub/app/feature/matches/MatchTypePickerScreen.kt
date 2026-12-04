package com.crichub.app.feature.matches

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubEyebrowHeader
import com.crichub.app.core.designsystem.CricHubFlowTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.ui.theme.CricHubThemeTokens

@Composable
fun MatchTypePickerScreen(
    onBack: () -> Unit,
    onQuickMatch: () -> Unit,
    onStandardMatch: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors

    Scaffold(
        topBar = {
            CricHubFlowTopBar(onBack = onBack, onClose = onBack)
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.systemBarsPadding(),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CricHubEyebrowHeader(
                eyebrow = "LET'S GET PLAYING",
                title = "Let's play cricket",
                subtitle = "Choose how you want to play.",
            )

            Spacer(modifier = Modifier.height(4.dp))

            MatchModeCard(
                title = "Quick Match",
                subtitle = "Two teams. A few details. Start scoring.",
                badge = "RECOMMENDED · NO SQUAD SETUP",
                icon = CricHubIcons.Bolt,
                highlighted = true,
                onClick = onQuickMatch,
                modifier = Modifier.testTag("mode_quick_match_card"),
            )

            MatchModeCard(
                title = "Standard Match",
                subtitle = "Squads, scheduling and custom rules.",
                badge = null,
                icon = CricHubIcons.Sliders,
                highlighted = false,
                onClick = onStandardMatch,
                modifier = Modifier.testTag("mode_standard_match_card"),
            )

            Text(
                text = "New to scoring? Pick Quick Match. Add players as the game unfolds.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "Every ground. Every game.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

@Composable
private fun MatchModeCard(
    title: String,
    subtitle: String,
    badge: String?,
    icon: ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    CricHubCard(
        onClick = onClick,
        borderColor = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else semantic.cardBorder,
        borderWidth = if (highlighted) 1.3.dp else 1.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(semantic.mintTint),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!badge.isNullOrBlank()) {
                    Surface(
                        color = semantic.mintTint,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Icon(
                imageVector = CricHubIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

