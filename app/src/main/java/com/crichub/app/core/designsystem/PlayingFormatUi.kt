package com.crichub.app.core.designsystem

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.R
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.DarkSemanticColors
import com.crichub.app.ui.theme.LocalCricHubColors

fun playingFormatDisplayName(
    context: Context,
    format: PlayingFormat,
    customFormatName: String = "",
): String = when (format) {
    PlayingFormat.SHORT_TO_LONG -> context.getString(R.string.playing_format_short_to_long)
    PlayingFormat.FULL_FAIR_ACTION -> context.getString(R.string.playing_format_full_fair_action)
    PlayingFormat.BOX_CRICKET -> context.getString(R.string.playing_format_box_cricket)
    PlayingFormat.CUSTOM -> customFormatName.trim().ifBlank { context.getString(R.string.playing_format_custom) }
    PlayingFormat.NOT_SPECIFIED -> context.getString(R.string.playing_format_not_specified)
}

fun playingFormatDisplayName(
    context: Context,
    conditions: PlayingConditions,
): String = playingFormatDisplayName(context, conditions.format, conditions.customFormatName)

fun playingFormatSubtitle(
    context: Context,
    format: PlayingFormat,
    customDescription: String = "",
): String = when (format) {
    PlayingFormat.SHORT_TO_LONG -> context.getString(R.string.playing_format_short_to_long_desc)
    PlayingFormat.FULL_FAIR_ACTION -> context.getString(R.string.playing_format_full_fair_action_desc)
    PlayingFormat.BOX_CRICKET -> context.getString(R.string.playing_format_box_cricket_desc)
    PlayingFormat.CUSTOM -> customDescription.trim().ifBlank { context.getString(R.string.playing_format_custom_desc) }
    PlayingFormat.NOT_SPECIFIED -> context.getString(R.string.playing_format_not_specified)
}

fun playingFormatConditionsSummary(
    context: Context,
    conditions: PlayingConditions,
): String = buildList {
    conditions.pitchLengthYards?.takeIf { it > 0 }?.let { yards ->
        add(context.getString(R.string.playing_conditions_yards_format, yards))
    }
    conditions.bowlingDeliveryStyle.trim().takeIf { it.isNotBlank() }?.let { add(it) }
    conditions.runUpRestrictions.trim().takeIf { it.isNotBlank() }?.let { add(it) }
}.joinToString(" · ")

fun playingFormatIcon(format: PlayingFormat): ImageVector = when (format) {
    PlayingFormat.SHORT_TO_LONG -> CricHubIcons.Bolt
    PlayingFormat.FULL_FAIR_ACTION -> CricHubIcons.Matches
    PlayingFormat.BOX_CRICKET -> CricHubIcons.Dashboard
    PlayingFormat.CUSTOM -> CricHubIcons.Sliders
    PlayingFormat.NOT_SPECIFIED -> CricHubIcons.Info
}

@Composable
fun PlayingFormatBadge(
    conditions: PlayingConditions,
    modifier: Modifier = Modifier,
    uppercase: Boolean = true,
    onDarkSurface: Boolean = false,
    showIfUnspecified: Boolean = false,
    compact: Boolean = false,
) {
    if (conditions.format == PlayingFormat.NOT_SPECIFIED && !showIfUnspecified) return
    val context = LocalContext.current
    val semantic = CricHubThemeTokens.colors
    val isDark = onDarkSurface || LocalCricHubColors.current == com.crichub.app.ui.theme.DarkSemanticColors
    val label = playingFormatDisplayName(context, conditions).let { if (uppercase) it.uppercase() else it }

    val (containerColor, contentColor, borderColor) = when {
        isDark -> when (conditions.format) {
            PlayingFormat.SHORT_TO_LONG -> Triple(
                Color(0xFF10281E),
                Color(0xFF34D399),
                Color(0xFF1E4633),
            )
            PlayingFormat.FULL_FAIR_ACTION -> Triple(
                Color(0xFF132338),
                Color(0xFF60A5FA),
                Color(0xFF1E3A5F),
            )
            PlayingFormat.BOX_CRICKET -> Triple(
                Color(0xFF2C2010),
                Color(0xFFFBBF24),
                Color(0xFF4D3818),
            )
            PlayingFormat.CUSTOM -> Triple(
                semantic.subtleSurface,
                MaterialTheme.colorScheme.onSurface,
                semantic.cardBorder,
            )
            else -> Triple(
                semantic.subtleSurface,
                MaterialTheme.colorScheme.onSurfaceVariant,
                semantic.cardBorder,
            )
        }
        else -> when (conditions.format) {
            PlayingFormat.SHORT_TO_LONG -> Triple(
                semantic.mintTint,
                MaterialTheme.colorScheme.primary,
                Color(0xFFB7E2CD),
            )
            PlayingFormat.FULL_FAIR_ACTION -> Triple(
                Color(0xFFEEF4FF),
                Color(0xFF2563EB),
                Color(0xFFBFDBFE),
            )
            PlayingFormat.BOX_CRICKET -> Triple(
                Color(0xFFFEF3C7),
                Color(0xFFB45309),
                Color(0xFFFDE68A),
            )
            PlayingFormat.CUSTOM -> Triple(
                semantic.subtleSurface,
                MaterialTheme.colorScheme.onSurface,
                semantic.cardBorder,
            )
            else -> Triple(
                semantic.subtleSurface,
                MaterialTheme.colorScheme.onSurfaceVariant,
                semantic.cardBorder,
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.testTag("playing_format_badge_${conditions.format.name.lowercase()}"),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 9.dp,
                vertical = if (compact) 3.dp else 4.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = playingFormatIcon(conditions.format),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(if (compact) 12.dp else 13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = if (uppercase) 0.5.sp else 0.sp,
                    fontSize = if (compact) 11.sp else 12.sp,
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

val SelectablePlayingFormats: List<PlayingFormat> = listOf(
    PlayingFormat.SHORT_TO_LONG,
    PlayingFormat.FULL_FAIR_ACTION,
    PlayingFormat.BOX_CRICKET,
    PlayingFormat.CUSTOM,
)

@Composable
fun PlayingFormatSelectorCards(
    selectedFormat: PlayingFormat,
    onSelectFormat: (PlayingFormat) -> Unit,
    pitchLengthText: String,
    onPitchLengthChange: (String) -> Unit,
    bowlingDeliveryStyle: String,
    onBowlingDeliveryStyleChange: (String) -> Unit,
    runUpRestrictions: String,
    onRunUpRestrictionsChange: (String) -> Unit,
    customFormatName: String = "",
    onCustomFormatNameChange: (String) -> Unit = {},
    customFormatDescription: String = "",
    onCustomFormatDescriptionChange: (String) -> Unit = {},
    enabled: Boolean = true,
    showOptionalFields: Boolean = true,
    headerText: String? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val semantic = CricHubThemeTokens.colors

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!headerText.isNullOrBlank()) {
            Text(
                text = headerText,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectablePlayingFormats.forEach { format ->
                val isSelected = selectedFormat == format
                val title = playingFormatDisplayName(context, format)
                val subtitle = playingFormatSubtitle(context, format)

                Surface(
                    onClick = { if (enabled) onSelectFormat(format) },
                    enabled = enabled,
                    shape = RoundedCornerShape(14.dp),
                    color = when {
                        isSelected && enabled -> semantic.mintTint
                        isSelected && !enabled -> semantic.subtleSurface
                        else -> MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = when {
                            isSelected && enabled -> MaterialTheme.colorScheme.primary
                            isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            else -> semantic.cardBorder
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("playing_format_card_${format.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 0.14f else 0.08f)
                                    } else {
                                        semantic.subtleSurface
                                    }
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = playingFormatIcon(format),
                                contentDescription = title,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = CricHubIcons.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp),
                                )
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    border = BorderStroke(1.5.dp, semantic.cardBorder),
                                    modifier = Modifier.size(18.dp),
                                ) {}
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = showOptionalFields && selectedFormat != PlayingFormat.NOT_SPECIFIED) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = semantic.subtleSurface,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "${stringResource(R.string.playing_conditions_title)} (Optional)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )

                    if (selectedFormat == PlayingFormat.CUSTOM) {
                        CricHubOutlinedTextField(
                            value = customFormatName,
                            onValueChange = onCustomFormatNameChange,
                            enabled = enabled,
                            label = { Text(stringResource(R.string.playing_conditions_custom_name)) },
                            placeholder = { Text("e.g. Underarm Terrace Cricket") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("playing_format_custom_name_input"),
                        )
                        CricHubOutlinedTextField(
                            value = customFormatDescription,
                            onValueChange = onCustomFormatDescriptionChange,
                            enabled = enabled,
                            label = { Text(stringResource(R.string.playing_conditions_custom_desc)) },
                            placeholder = { Text("Brief summary of format rules") },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("playing_format_custom_desc_input"),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CricHubOutlinedTextField(
                            value = pitchLengthText,
                            onValueChange = { raw -> onPitchLengthChange(raw.filter { it.isDigit() }.take(3)) },
                            enabled = enabled,
                            label = { Text(stringResource(R.string.playing_conditions_pitch_length)) },
                            placeholder = {
                                Text(selectedFormat.defaultPitchLengthYards?.toString() ?: "e.g. 18")
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("playing_format_pitch_length_input"),
                        )
                        CricHubOutlinedTextField(
                            value = bowlingDeliveryStyle,
                            onValueChange = onBowlingDeliveryStyleChange,
                            enabled = enabled,
                            label = { Text(stringResource(R.string.playing_conditions_delivery_style)) },
                            placeholder = {
                                Text(selectedFormat.defaultBowlingStyle ?: "e.g. Standing / Overarm")
                            },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("playing_format_delivery_style_input"),
                        )
                    }

                    CricHubOutlinedTextField(
                        value = runUpRestrictions,
                        onValueChange = onRunUpRestrictionsChange,
                        enabled = enabled,
                        label = { Text(stringResource(R.string.playing_conditions_run_up)) },
                        placeholder = {
                            Text(selectedFormat.defaultRunUp ?: "e.g. No run-up / 3-step run-up")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("playing_format_run_up_input"),
                    )
                }
            }
        }
    }
}

@Composable
fun PlayingConditionsDetailsCard(
    conditions: PlayingConditions,
    ballType: BallType,
    oversPerMatch: Int,
    playersPerTeam: Int? = null,
    customRules: List<String> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val semantic = CricHubThemeTokens.colors
    val formatLabel = playingFormatDisplayName(context, conditions)

    CricHubCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.playing_conditions_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                PlayingFormatBadge(
                    conditions = conditions,
                    uppercase = false,
                    showIfUnspecified = true,
                    compact = true,
                )
            }

            if (conditions.format == PlayingFormat.CUSTOM && conditions.customFormatDescription.isNotBlank()) {
                Text(
                    text = conditions.customFormatDescription.trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (conditions.format != PlayingFormat.NOT_SPECIFIED) {
                Text(
                    text = playingFormatSubtitle(context, conditions.format),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(color = semantic.cardBorder)

            ConditionKeyValueRow(label = stringResource(R.string.playing_format_label), value = formatLabel)
            ConditionKeyValueRow(label = "Ball type", value = ballType.displayName)
            ConditionKeyValueRow(
                label = "Overs per innings",
                value = if (playersPerTeam != null) "$oversPerMatch overs · $playersPerTeam players/side" else "$oversPerMatch overs",
            )
            conditions.pitchLengthYards?.takeIf { it > 0 }?.let { yards ->
                ConditionKeyValueRow(
                    label = stringResource(R.string.playing_conditions_pitch_length),
                    value = stringResource(R.string.playing_conditions_yards_format, yards),
                )
            }
            if (conditions.bowlingDeliveryStyle.isNotBlank()) {
                ConditionKeyValueRow(
                    label = stringResource(R.string.playing_conditions_delivery_style),
                    value = conditions.bowlingDeliveryStyle.trim(),
                )
            }
            if (conditions.runUpRestrictions.isNotBlank()) {
                ConditionKeyValueRow(
                    label = stringResource(R.string.playing_conditions_run_up),
                    value = conditions.runUpRestrictions.trim(),
                )
            }

            val allRules = (conditions.customRules + customRules)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
            if (allRules.isNotEmpty()) {
                HorizontalDivider(color = semantic.cardBorder)
                Text(
                    text = "Local & tournament rules",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
                allRules.forEach { rule ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = rule,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConditionKeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
