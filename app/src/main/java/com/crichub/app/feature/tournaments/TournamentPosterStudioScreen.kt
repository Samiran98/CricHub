package com.crichub.app.feature.tournaments

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.crichub.app.core.designsystem.CricHubCard
import com.crichub.app.core.designsystem.CricHubFlowTopBar
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.feature.tournaments.poster.PosterActionsBar
import com.crichub.app.feature.tournaments.poster.PosterAdvancedSettingsCard
import com.crichub.app.feature.tournaments.poster.PosterBasicControlsCard
import com.crichub.app.feature.tournaments.poster.PosterGenerationUiState
import com.crichub.app.feature.tournaments.poster.PosterHeaderCard
import com.crichub.app.feature.tournaments.poster.PosterVerificationApprovalCard
import com.crichub.app.feature.tournaments.poster.TournamentPosterRecord
import com.crichub.app.feature.tournaments.poster.TournamentPosterViewModel
import com.crichub.app.ui.theme.CricHubThemeTokens

@Composable
fun TournamentPosterStudioScreen(
    viewModel: TournamentPosterViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val semantic = CricHubThemeTokens.colors
    val snackbarHostState = remember { SnackbarHostState() }

    val overview by viewModel.tournamentOverview.collectAsStateWithLifecycle()
    val savedPosters by viewModel.savedPosters.collectAsStateWithLifecycle()
    val quota by viewModel.quotaSnapshot.collectAsStateWithLifecycle()
    val selectedLang by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val selectedStyle by viewModel.selectedStyle.collectAsStateWithLifecycle()
    val selectedSize by viewModel.selectedSize.collectAsStateWithLifecycle()
    val selectedModel by viewModel.selectedModel.collectAsStateWithLifecycle()
    val customNote by viewModel.customDesignNote.collectAsStateWithLifecycle()
    val extraDetails by viewModel.extraDetails.collectAsStateWithLifecycle()
    val isAdvancedExpanded by viewModel.isAdvancedExpanded.collectAsStateWithLifecycle()
    val genState by viewModel.generationUiState.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val showFixDialog by viewModel.showFixDialog.collectAsStateWithLifecycle()
    val refPosterBitmap by viewModel.referencePosterBitmap.collectAsStateWithLifecycle()
    val clubLogoBitmap by viewModel.clubLogoBitmap.collectAsStateWithLifecycle()

    var fixText by remember { mutableStateOf("") }

    val refPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        viewModel.setReferencePosterUri(context, uri)
    }
    val logoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        viewModel.setClubLogoUri(context, uri)
    }
    val ownPosterLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.uploadOwnPoster(context, uri)
    }

    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    Scaffold(
        topBar = {
            CricHubFlowTopBar(
                onBack = onBack,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = Modifier.fillMaxSize().systemBarsPadding(),
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "header") {
                Box(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                    PosterHeaderCard(overview = overview, quotaSnapshot = quota)
                }
            }

            // Preview or Loading State Section
            item(key = "preview_section") {
                Box(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when (val state = genState) {
                        is PosterGenerationUiState.Generating -> {
                            PosterGeneratingBox(stageLabel = state.stageLabel)
                        }
                        is PosterGenerationUiState.PreviewReady -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(2.dp, if (state.approved) semantic.live else semantic.gold),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .testTag("poster_preview_container"),
                                ) {
                                    Image(
                                        bitmap = state.displayBitmap.asImageBitmap(),
                                        contentDescription = "Generated tournament poster preview",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(state.sizeOption.aspectFloat),
                                        contentScale = ContentScale.Fit,
                                    )
                                }

                                PosterVerificationApprovalCard(
                                    previewState = state,
                                    onToggleApproval = { approved -> viewModel.toggleApproval(approved) },
                                    onOpenFixDialog = {
                                        fixText = ""
                                        viewModel.setShowFixDialog(true)
                                    },
                                    onToggleExactOverlay = {
                                        viewModel.updateExtraDetails { it.copy(useProgrammaticInfoStrip = !it.useProgrammaticInfoStrip) }
                                    },
                                )

                                PosterActionsBar(
                                    isApproved = state.approved,
                                    onShare = { viewModel.sharePoster(context, preferWhatsApp = false) },
                                    onSaveToDevice = { viewModel.saveToDevice(context) },
                                    onSavePoster = { viewModel.savePoster() },
                                    onRegenerate = { viewModel.generatePoster(isRegeneration = true) },
                                )
                            }
                        }
                        is PosterGenerationUiState.Error -> {
                            PosterErrorBox(
                                message = state.message,
                                isQuota = state.isQuotaOrRateLimit,
                                onRetry = { viewModel.generatePoster(isRegeneration = false) },
                                onUploadOwn = {
                                    ownPosterLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onUseLocalTemplate = { viewModel.generateLocalPoster() },
                            )
                        }
                        is PosterGenerationUiState.Idle -> {
                            PosterIdlePlaceholder()
                        }
                    }
                }
            }

            // Controls Card
            item(key = "basic_controls") {
                Box(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                    PosterBasicControlsCard(
                        selectedLanguage = selectedLang,
                        onLanguageSelect = { viewModel.setLanguage(it) },
                        selectedStyle = selectedStyle,
                        onStyleSelect = { viewModel.setDesignStyle(it) },
                        selectedSize = selectedSize,
                        onSizeSelect = { viewModel.setSizeOption(it) },
                    )
                }
            }

            // Advanced Settings
            item(key = "advanced_settings") {
                Box(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                    PosterAdvancedSettingsCard(
                        isExpanded = isAdvancedExpanded,
                        onToggleExpand = { viewModel.toggleAdvancedExpanded() },
                        selectedModel = selectedModel,
                        onModelSelect = { viewModel.setModelOption(it) },
                        customDesignNote = customNote,
                        onCustomNoteChange = { viewModel.setCustomDesignNote(it) },
                        extraDetails = extraDetails,
                        onUpdateExtra = { viewModel.updateExtraDetails(it) },
                        hasReferenceImage = refPosterBitmap != null,
                        hasClubLogo = clubLogoBitmap != null,
                        onPickReferencePoster = {
                            refPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onClearReferencePoster = { viewModel.setReferencePosterUri(context, null) },
                        onPickClubLogo = {
                            logoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onClearClubLogo = { viewModel.setClubLogoUri(context, null) },
                    )
                }
            }

            // Primary Generate CTA button
            item(key = "generate_cta") {
                Box(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                    val isGenerating = genState is PosterGenerationUiState.Generating
                    Button(
                        onClick = { viewModel.generatePoster(isRegeneration = false) },
                        enabled = !isGenerating && (overview != null),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("generate_poster_primary_button"),
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Generating poster...")
                        } else {
                            Icon(CricHubIcons.Bolt, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (genState is PosterGenerationUiState.PreviewReady) "Regenerate AI Poster" else "Generate AI Poster",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }

            // Saved Posters Gallery & Upload fallback
            item(key = "saved_gallery_section") {
                Box(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)) {
                    PosterGallerySection(
                        savedPosters = savedPosters,
                        onSelectPoster = { viewModel.loadSavedPosterIntoPreview(it, context) },
                        onDeletePoster = { viewModel.deleteSavedPoster(it.id) },
                        onUploadOwn = {
                            ownPosterLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showFixDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.setShowFixDialog(false) },
            title = { Text("Fix with AI", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Specify exact corrections (e.g., 'Correct spelling of tournament name', 'Fix winner cash prize to ₹25,000'):",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    CricHubOutlinedTextField(
                        value = fixText,
                        onValueChange = { fixText = it },
                        placeholder = { Text("Enter correction notes...") },
                        modifier = Modifier.fillMaxWidth().testTag("fix_with_ai_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.fixWithAi(fixText) },
                    enabled = fixText.isNotBlank(),
                    modifier = Modifier.testTag("submit_fix_ai_btn"),
                ) {
                    Text("Apply Fix")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setShowFixDialog(false) }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun PosterGeneratingBox(stageLabel: String) {
    val semantic = CricHubThemeTokens.colors
    CricHubCard(modifier = Modifier.fillMaxWidth().testTag("poster_generating_card")) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(semantic.mintTint),
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(36.dp),
                )
            }
            Text(
                text = "Creating Custom AI Poster",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
            )
            Text(
                text = stageLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Gemini image synthesis typically takes 30–50 seconds. Please do not close.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PosterErrorBox(
    message: String,
    isQuota: Boolean,
    onRetry: () -> Unit,
    onUploadOwn: () -> Unit,
    onUseLocalTemplate: () -> Unit,
) {
    CricHubCard(
        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth().testTag("poster_error_card"),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(CricHubIcons.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(
                    text = if (isQuota) "Generation Quota Limit" else "Generation Failed",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(text = message, style = MaterialTheme.typography.bodyMedium)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                if (!isQuota) {
                    Button(onClick = onRetry, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Text("Retry Generation")
                    }
                }
                OutlinedButton(
                    onClick = onUseLocalTemplate,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("use_local_template_btn"),
                ) {
                    Text("Use Local Template")
                }
                OutlinedButton(onClick = onUploadOwn, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Text("Upload Own Poster")
                }
            }
        }
    }
}

@Composable
private fun PosterIdlePlaceholder() {
    val semantic = CricHubThemeTokens.colors
    CricHubCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(semantic.mintTint),
            ) {
                Icon(CricHubIcons.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            }
            Text("No poster generated yet", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            Text(
                text = "Select your design style and language above, then tap 'Generate AI Poster' to produce an authentic local cricket poster.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PosterGallerySection(
    savedPosters: List<TournamentPosterRecord>,
    onSelectPoster: (TournamentPosterRecord) -> Unit,
    onDeletePoster: (TournamentPosterRecord) -> Unit,
    onUploadOwn: () -> Unit,
) {
    CricHubCard(modifier = Modifier.fillMaxWidth().testTag("saved_posters_gallery_card")) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "SAVED POSTERS & UPLOADS (${savedPosters.size})",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onUploadOwn, modifier = Modifier.minimumInteractiveComponentSize().testTag("upload_own_poster_btn")) {
                    Icon(CricHubIcons.Plus, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Upload poster")
                }
            }

            if (savedPosters.isEmpty()) {
                Text(
                    text = "Previously generated posters for this tournament will appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(savedPosters, key = { it.id }) { record ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .width(120.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectPoster(record) }
                                .testTag("saved_poster_thumb_${record.id.take(6)}"),
                        ) {
                            Column {
                                AsyncImage(
                                    model = record.localFilePath?.takeIf { java.io.File(it).exists() } ?: record.imageUrl,
                                    contentDescription = "Saved poster thumbnail",
                                    modifier = Modifier.fillMaxWidth().height(150.dp),
                                    contentScale = ContentScale.Crop,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = record.designStyle.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = { onDeletePoster(record) },
                                        modifier = Modifier.size(24.dp).minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(CricHubIcons.Trash, contentDescription = "Delete poster", modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
