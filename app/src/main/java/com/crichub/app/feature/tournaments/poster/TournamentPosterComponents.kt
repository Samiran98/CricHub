package com.crichub.app.feature.tournaments.poster

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.crichub.app.ui.theme.ScoreMonoFontFamily

@Composable
fun PosterHeaderCard(
    overview: TournamentOverview?,
    quotaSnapshot: PosterQuotaSnapshot,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val tName = overview?.entity?.name ?: "Loading Tournament..."
    val cat = overview?.category?.label ?: "Cricket Tournament"
    val format = overview?.format?.label ?: "Knockout"
    val ball = overview?.ballType?.displayName ?: "Tennis Ball"

    CricHubCard(modifier = modifier.fillMaxWidth().testTag("poster_header_card")) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = semantic.mintTint,
                ) {
                    Text(
                        text = "AI POSTER STUDIO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuotaBadge(
                        label = "Free",
                        used = quotaSnapshot.generationsUsed,
                        max = quotaSnapshot.policy.freeGenerationLimit,
                    )
                    QuotaBadge(
                        label = "Regen",
                        used = quotaSnapshot.regenerationsUsed,
                        max = quotaSnapshot.policy.freeRegenerationLimit,
                    )
                    QuotaBadge(
                        label = "Today",
                        used = quotaSnapshot.dailyGenerationsUsed,
                        max = quotaSnapshot.policy.dailyGlobalCap,
                    )
                }
            }

            Text(
                text = tName,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = "$cat · $format · $ball",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun QuotaBadge(label: String, used: Int, max: Int) {
    val semantic = CricHubThemeTokens.colors
    val isAvailable = (max - used) > 0
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (isAvailable) semantic.subtleSurface else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, if (isAvailable) semantic.cardBorder else MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
    ) {
        Text(
            text = "$label: ${used}/$max",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = ScoreMonoFontFamily),
            color = if (isAvailable) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun PosterBasicControlsCard(
    selectedLanguage: PosterLanguage,
    onLanguageSelect: (PosterLanguage) -> Unit,
    selectedStyle: PosterDesignStyle,
    onStyleSelect: (PosterDesignStyle) -> Unit,
    selectedSize: PosterSizeOption,
    onSizeSelect: (PosterSizeOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    CricHubCard(modifier = modifier.fillMaxWidth().testTag("poster_controls_card")) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Language selector
            Text(
                text = "POSTER LANGUAGE",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PosterLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = selectedLanguage == lang,
                        onClick = { onLanguageSelect(lang) },
                        label = { Text(lang.label) },
                        leadingIcon = if (selectedLanguage == lang) {
                            { Icon(CricHubIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag("lang_chip_${lang.code}"),
                    )
                }
            }

            // Design Style selector
            Text(
                text = "DESIGN STYLE (PROMPT PRESET)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PosterDesignStyle.entries.forEach { style ->
                    FilterChip(
                        selected = selectedStyle == style,
                        onClick = { onStyleSelect(style) },
                        label = { Text(style.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag("style_chip_${style.name.lowercase()}"),
                    )
                }
            }
            Text(
                text = selectedStyle.shortHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Size / Aspect ratio selector
            Text(
                text = "POSTER SIZE & FORMAT",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PosterSizeOption.entries.forEach { size ->
                    FilterChip(
                        selected = selectedSize == size,
                        onClick = { onSizeSelect(size) },
                        label = { Text(size.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.weight(1f).testTag("size_chip_${size.name.lowercase()}"),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosterAdvancedSettingsCard(
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    selectedModel: PosterModelOption,
    onModelSelect: (PosterModelOption) -> Unit,
    customDesignNote: String,
    onCustomNoteChange: (String) -> Unit,
    extraDetails: PosterExtraDetails,
    onUpdateExtra: ((PosterExtraDetails) -> PosterExtraDetails) -> Unit,
    hasReferenceImage: Boolean,
    hasClubLogo: Boolean,
    onPickReferencePoster: () -> Unit,
    onClearReferencePoster: () -> Unit,
    onPickClubLogo: () -> Unit,
    onClearClubLogo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    var modelDropdownExpanded by remember { mutableStateOf(false) }

    CricHubCard(modifier = modifier.fillMaxWidth().testTag("poster_advanced_card")) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .minimumInteractiveComponentSize(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(CricHubIcons.Sliders, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Advanced & Customization",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
                Icon(
                    imageVector = if (isExpanded) CricHubIcons.ChevronDown else CricHubIcons.ChevronRight,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(color = semantic.cardBorder)

                    // Image Uploads Row (Reference Poster + Club Logo)
                    Text(
                        text = "VISUAL REFERENCES (OPTIONAL)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = if (hasReferenceImage) onClearReferencePoster else onPickReferencePoster,
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("pick_reference_poster_btn"),
                        ) {
                            Icon(
                                imageVector = if (hasReferenceImage) CricHubIcons.Close else CricHubIcons.Image,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (hasReferenceImage) "Remove Ref" else "Ref Poster", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = if (hasClubLogo) onClearClubLogo else onPickClubLogo,
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("pick_club_logo_btn"),
                        ) {
                            Icon(
                                imageVector = if (hasClubLogo) CricHubIcons.Close else CricHubIcons.Shield,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (hasClubLogo) "Remove Logo" else "Club Logo", maxLines = 1)
                        }
                    }

                    // Custom instructions input
                    CricHubOutlinedTextField(
                        value = customDesignNote,
                        onValueChange = onCustomNoteChange,
                        label = { Text("Custom Design Notes (Optional)") },
                        placeholder = { Text("e.g. emphasize golden floodlights and twin trophy ribbons") },
                        modifier = Modifier.fillMaxWidth().testTag("custom_design_note_input"),
                    )

                    // AI Model selector
                    Text(
                        text = "AI GENERATION MODEL",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ExposedDropdownMenuBox(
                        expanded = modelDropdownExpanded,
                        onExpandedChange = { modelDropdownExpanded = it },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CricHubOutlinedTextField(
                            value = selectedModel.displayName,
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelDropdownExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = modelDropdownExpanded,
                            onDismissRequest = { modelDropdownExpanded = false },
                        ) {
                            PosterModelOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(option.displayName, fontWeight = FontWeight.Bold)
                                            Text(option.subtitle, style = MaterialTheme.typography.bodySmall)
                                        }
                                    },
                                    onClick = {
                                        onModelSelect(option)
                                        modelDropdownExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    // Extra tournament details (never confuse security money with entry fee!)
                    CricHubOutlinedTextField(
                        value = extraDetails.seasonEdition,
                        onValueChange = { value -> onUpdateExtra { it.copy(seasonEdition = value) } },
                        label = { Text("Season / Edition (e.g. Season 4)") },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    CricHubOutlinedTextField(
                        value = extraDetails.semifinalistPrize,
                        onValueChange = { value -> onUpdateExtra { it.copy(semifinalistPrize = value) } },
                        label = { Text("Semifinalist Prize (Optional)") },
                        placeholder = { Text("e.g. ₹2,000 + Tracksuits") },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    CricHubOutlinedTextField(
                        value = if (extraDetails.refundableSecurityDepositInr > 0) extraDetails.refundableSecurityDepositInr.toString() else "",
                        onValueChange = { raw ->
                            val n = raw.filter { it.isDigit() }.toIntOrNull() ?: 0
                            onUpdateExtra { it.copy(refundableSecurityDepositInr = n) }
                        },
                        label = { Text("Refundable Security Deposit (₹)") },
                        placeholder = { Text("Distinct from entry fee") },
                        modifier = Modifier.fillMaxWidth().testTag("security_deposit_input"),
                    )

                    CricHubOutlinedTextField(
                        value = extraDetails.sponsorNames,
                        onValueChange = { value -> onUpdateExtra { it.copy(sponsorNames = value) } },
                        label = { Text("Sponsors (Comma separated)") },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    CricHubOutlinedTextField(
                        value = extraDetails.customPublicUrl,
                        onValueChange = { value -> onUpdateExtra { it.copy(customPublicUrl = value) } },
                        label = { Text("Tournament Public Link (for real QR code)") },
                        placeholder = { Text("https://... or crichub://...") },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    HorizontalDivider(color = semantic.cardBorder)

                    // Programmatic Overlays
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Exact Info Fallback Overlay", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text("Stamps verified facts in a crisp bottom banner", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = extraDetails.useProgrammaticInfoStrip,
                            onCheckedChange = { chk -> onUpdateExtra { it.copy(useProgrammaticInfoStrip = chk) } },
                            modifier = Modifier.testTag("toggle_info_overlay"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Add CricHub Corner Badge", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text("Subtle translucent watermark", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = extraDetails.addCricHubBadge,
                            onCheckedChange = { chk -> onUpdateExtra { it.copy(addCricHubBadge = chk) } },
                            modifier = Modifier.testTag("toggle_crichub_badge"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Add Scannable QR Code", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text("Programmatic real QR for tournament deep link", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = extraDetails.addQrCode,
                            onCheckedChange = { chk -> onUpdateExtra { it.copy(addQrCode = chk) } },
                            modifier = Modifier.testTag("toggle_qr_code"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PosterVerificationApprovalCard(
    previewState: PosterGenerationUiState.PreviewReady,
    onToggleApproval: (Boolean) -> Unit,
    onOpenFixDialog: () -> Unit,
    onToggleExactOverlay: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    val report = previewState.verificationReport
    val isApproved = previewState.approved

    CricHubCard(modifier = modifier.fillMaxWidth().testTag("poster_verification_card")) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = if (isApproved) CricHubIcons.Check else CricHubIcons.Info,
                        contentDescription = null,
                        tint = if (isApproved) semantic.live else semantic.gold,
                    )
                    Text(
                        text = if (isApproved) "APPROVED BY ORGANIZER" else "ADVISORY VERIFICATION",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                        color = if (isApproved) semantic.live else semantic.gold,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isApproved) semantic.mintTint else semantic.subtleSurface,
                ) {
                    Text(
                        text = previewState.verificationStatus.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            if (report != null && report.fieldChecks.isNotEmpty()) {
                Text(
                    text = report.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    report.fieldChecks.forEach { check ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = check.fieldName,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.weight(1f),
                            )
                            val statusColor = when (check.status) {
                                VerificationMatchStatus.MATCHED -> semantic.live
                                VerificationMatchStatus.DISCREPANCY -> MaterialTheme.colorScheme.error
                                VerificationMatchStatus.NOT_VISIBLE -> semantic.gold
                            }
                            Text(
                                text = check.status.name,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = statusColor,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = semantic.cardBorder)

            // Approval Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Approve Poster for Sharing", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    Text("Required before sharing on WhatsApp or social media", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = isApproved,
                    onCheckedChange = onToggleApproval,
                    modifier = Modifier.testTag("poster_approval_switch"),
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenFixDialog,
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("fix_with_ai_btn"),
                ) {
                    Icon(CricHubIcons.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Fix with AI")
                }
                OutlinedButton(
                    onClick = { onToggleExactOverlay(true) },
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("add_exact_overlay_btn"),
                ) {
                    Text("Exact Overlay")
                }
            }
        }
    }
}

@Composable
fun PosterActionsBar(
    isApproved: Boolean,
    onShare: () -> Unit,
    onSaveToDevice: () -> Unit,
    onSavePoster: () -> Unit,
    onRegenerate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = CricHubThemeTokens.colors
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onShare,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isApproved) MaterialTheme.colorScheme.primary else semantic.subtleSurface,
                    contentColor = if (isApproved) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.weight(1f).height(48.dp).minimumInteractiveComponentSize().testTag("poster_share_button"),
            ) {
                Icon(CricHubIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share Poster", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onSaveToDevice,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp).minimumInteractiveComponentSize().testTag("poster_download_button"),
            ) {
                Icon(CricHubIcons.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Image")
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onRegenerate,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("poster_regenerate_button"),
            ) {
                Icon(CricHubIcons.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Regenerate")
            }

            OutlinedButton(
                onClick = onSavePoster,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("poster_save_gallery_button"),
            ) {
                Icon(CricHubIcons.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save to Gallery")
            }
        }
    }
}
