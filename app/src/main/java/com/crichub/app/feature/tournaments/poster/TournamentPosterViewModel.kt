package com.crichub.app.feature.tournaments.poster

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.crichub.app.core.common.CardShareManager
import com.crichub.app.core.common.CloudinaryMediaRepository
import com.crichub.app.core.sync.CricHubRepository
import com.crichub.app.core.sync.TournamentOverview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class TournamentPosterViewModel(
    val tournamentId: String,
    private val repository: CricHubRepository,
    private val providerRouter: PosterProviderRouter,
    private val verificationService: PosterVerificationService,
    private val cloudinaryRepo: CloudinaryMediaRepository,
) : ViewModel() {

    val tournamentOverview: StateFlow<TournamentOverview?> =
        repository.observeTournament(tournamentId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val savedPosters: StateFlow<List<TournamentPosterRecord>> =
        repository.observeTournamentPosters(tournamentId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _quotaSnapshot = MutableStateFlow(PosterQuotaSnapshot(0, 0, 0))
    val quotaSnapshot: StateFlow<PosterQuotaSnapshot> = _quotaSnapshot.asStateFlow()

    private val _selectedLanguage = MutableStateFlow(PosterLanguage.MIXED_BN_EN)
    val selectedLanguage: StateFlow<PosterLanguage> = _selectedLanguage.asStateFlow()

    private val _selectedStyle = MutableStateFlow(PosterDesignStyle.SURPRISE_ME)
    val selectedStyle: StateFlow<PosterDesignStyle> = _selectedStyle.asStateFlow()

    private val _selectedSize = MutableStateFlow(PosterSizeOption.PORTRAIT_3_4)
    val selectedSize: StateFlow<PosterSizeOption> = _selectedSize.asStateFlow()

    private val _selectedModel = MutableStateFlow(PosterModelOption.NANO_BANANA_2_1)
    val selectedModel: StateFlow<PosterModelOption> = _selectedModel.asStateFlow()

    private val _customDesignNote = MutableStateFlow("")
    val customDesignNote: StateFlow<String> = _customDesignNote.asStateFlow()

    private val _extraDetails = MutableStateFlow(PosterExtraDetails())
    val extraDetails: StateFlow<PosterExtraDetails> = _extraDetails.asStateFlow()

    private val _referencePosterBitmap = MutableStateFlow<Bitmap?>(null)
    val referencePosterBitmap: StateFlow<Bitmap?> = _referencePosterBitmap.asStateFlow()

    private val _clubLogoBitmap = MutableStateFlow<Bitmap?>(null)
    val clubLogoBitmap: StateFlow<Bitmap?> = _clubLogoBitmap.asStateFlow()

    private val _generationUiState = MutableStateFlow<PosterGenerationUiState>(PosterGenerationUiState.Idle)
    val generationUiState: StateFlow<PosterGenerationUiState> = _generationUiState.asStateFlow()

    private val _isAdvancedExpanded = MutableStateFlow(false)
    val isAdvancedExpanded: StateFlow<Boolean> = _isAdvancedExpanded.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _showFixDialog = MutableStateFlow(false)
    val showFixDialog: StateFlow<Boolean> = _showFixDialog.asStateFlow()

    private val _showUploadOwnDialog = MutableStateFlow(false)
    val showUploadOwnDialog: StateFlow<Boolean> = _showUploadOwnDialog.asStateFlow()

    init {
        refreshQuota()
        viewModelScope.launch {
            repository.refreshTournamentPostersFromCloud(tournamentId)
        }
    }

    fun refreshQuota() {
        viewModelScope.launch {
            _quotaSnapshot.value = repository.loadPosterQuotaSnapshot(tournamentId)
        }
    }

    fun setLanguage(lang: PosterLanguage) { _selectedLanguage.value = lang }
    fun setDesignStyle(style: PosterDesignStyle) { _selectedStyle.value = style }
    fun setSizeOption(size: PosterSizeOption) { _selectedSize.value = size }
    fun setModelOption(model: PosterModelOption) { _selectedModel.value = model }
    fun setCustomDesignNote(note: String) { _customDesignNote.value = note }
    fun toggleAdvancedExpanded() { _isAdvancedExpanded.value = !_isAdvancedExpanded.value }
    fun clearSnackbar() { _snackbarMessage.value = null }
    fun setShowFixDialog(show: Boolean) { _showFixDialog.value = show }

    fun updateExtraDetails(transform: (PosterExtraDetails) -> PosterExtraDetails) {
        _extraDetails.value = transform(_extraDetails.value)
        val current = _generationUiState.value
        val overview = tournamentOverview.value
        if (current is PosterGenerationUiState.PreviewReady && overview != null) {
            val snapshot = TournamentPosterPromptBuilder.extractPosterDataSnapshot(overview, _extraDetails.value)
            val workingUrl = PosterCompositor.resolveWorkingPublicUrl(overview, _extraDetails.value.customPublicUrl)
            val recomposed = PosterCompositor.composePoster(
                sourceBitmap = current.rawAiBitmap,
                snapshot = snapshot,
                extra = _extraDetails.value,
                workingPublicUrl = workingUrl,
            )
            _generationUiState.value = current.copy(displayBitmap = recomposed)
        }
    }

    fun setReferencePosterUri(context: Context, uri: Uri?) {
        viewModelScope.launch {
            val bitmap = uri?.let { decodeUriToBitmap(context, it) }
            _referencePosterBitmap.value = bitmap
            updateExtraDetails { it.copy(referencePosterUri = uri) }
        }
    }

    fun setClubLogoUri(context: Context, uri: Uri?) {
        viewModelScope.launch {
            val bitmap = uri?.let { decodeUriToBitmap(context, it) }
            _clubLogoBitmap.value = bitmap
            updateExtraDetails { it.copy(clubLogoUri = uri) }
        }
    }

    fun generatePoster(isRegeneration: Boolean = false) {
        val overview = tournamentOverview.value ?: run {
            _snackbarMessage.value = "Tournament data not loaded yet."
            return
        }
        if (_generationUiState.value is PosterGenerationUiState.Generating) return

        val quota = _quotaSnapshot.value
        if (!quota.canGenerate(isRegeneration)) {
            val reason = quota.exhaustedReason(isRegeneration)
                ?: "Generation limit reached. You can still share saved posters or upload your own."
            _generationUiState.value = PosterGenerationUiState.Error(reason, isQuotaOrRateLimit = true)
            return
        }

        viewModelScope.launch {
            val snapshot = TournamentPosterPromptBuilder.extractPosterDataSnapshot(overview, _extraDetails.value)
            val revision = TournamentPosterPromptBuilder.computeTournamentDataRevision(snapshot)
            val prompt = TournamentPosterPromptBuilder.buildGenerationPrompt(
                snapshot = snapshot,
                language = _selectedLanguage.value,
                designStyle = _selectedStyle.value,
                sizeOption = _selectedSize.value,
                customDesignNote = _customDesignNote.value,
                hasReferencePoster = _referencePosterBitmap.value != null,
                hasClubLogo = _clubLogoBitmap.value != null,
            )

            _generationUiState.value = PosterGenerationUiState.Generating(
                stageLabel = if (isRegeneration) "Regenerating new creative composition..." else "Generating sports poster with ${_selectedModel.value.displayName}...",
                isEdit = false,
            )

            val request = PosterGenerationRequest(
                prompt = prompt,
                modelOption = _selectedModel.value,
                sizeOption = _selectedSize.value,
                referencePosterBitmap = _referencePosterBitmap.value,
                clubLogoBitmap = _clubLogoBitmap.value,
            )

            val result = providerRouter.execute(request, isEdit = false)
            when (result) {
                is PosterProviderResult.Success -> {
                    val rawBitmap = result.bitmap
                    val workingUrl = PosterCompositor.resolveWorkingPublicUrl(overview, _extraDetails.value.customPublicUrl)
                    val displayBitmap = PosterCompositor.composePoster(
                        sourceBitmap = rawBitmap,
                        snapshot = snapshot,
                        extra = _extraDetails.value,
                        workingPublicUrl = workingUrl,
                    )
                    val posterId = UUID.randomUUID().toString()

                    _quotaSnapshot.value = repository.consumePosterGenerationQuota(tournamentId, isRegeneration)

                    val preview = PosterGenerationUiState.PreviewReady(
                        posterId = posterId,
                        rawAiBitmap = rawBitmap,
                        displayBitmap = displayBitmap,
                        providerType = result.providerType,
                        modelId = result.modelId,
                        designStyle = _selectedStyle.value,
                        language = _selectedLanguage.value,
                        sizeOption = _selectedSize.value,
                        tournamentDataRevision = revision,
                        customNote = _customDesignNote.value,
                        verificationStatus = PosterVerificationStatus.PENDING,
                        verificationReport = null,
                        approved = false,
                        savedPosterRecord = null,
                    )
                    _generationUiState.value = preview
                    _snackbarMessage.value = "Poster generated! Please review accuracy before sharing."

                    // Run advisory verification in background
                    runAdvisoryVerification(displayBitmap, snapshot, preview)
                }
                is PosterProviderResult.Failure -> {
                    _generationUiState.value = PosterGenerationUiState.Error(
                        message = result.message,
                        isQuotaOrRateLimit = result.isQuotaOrRateLimit,
                    )
                }
            }
        }
    }

    fun fixWithAi(correctionInstructions: String) {
        val current = _generationUiState.value as? PosterGenerationUiState.PreviewReady ?: return
        val overview = tournamentOverview.value ?: return
        if (correctionInstructions.isBlank()) {
            _snackbarMessage.value = "Please enter specific correction notes."
            return
        }
        setShowFixDialog(false)

        viewModelScope.launch {
            _generationUiState.value = PosterGenerationUiState.Generating(
                stageLabel = "Applying AI edits & corrections...",
                isEdit = true,
            )
            val snapshot = TournamentPosterPromptBuilder.extractPosterDataSnapshot(overview, _extraDetails.value)
            val revision = TournamentPosterPromptBuilder.computeTournamentDataRevision(snapshot)
            val fixPrompt = TournamentPosterPromptBuilder.buildFixWithAiPrompt(
                snapshot = snapshot,
                language = current.language,
                correctionInstructions = correctionInstructions,
            )

            val request = PosterGenerationRequest(
                prompt = fixPrompt,
                modelOption = _selectedModel.value,
                sizeOption = current.sizeOption,
                clubLogoBitmap = _clubLogoBitmap.value,
                basePosterBitmapForEdit = current.rawAiBitmap,
            )

            val result = providerRouter.execute(request, isEdit = true)
            when (result) {
                is PosterProviderResult.Success -> {
                    val rawBitmap = result.bitmap
                    val workingUrl = PosterCompositor.resolveWorkingPublicUrl(overview, _extraDetails.value.customPublicUrl)
                    val displayBitmap = PosterCompositor.composePoster(
                        sourceBitmap = rawBitmap,
                        snapshot = snapshot,
                        extra = _extraDetails.value,
                        workingPublicUrl = workingUrl,
                    )
                    val updated = current.copy(
                        rawAiBitmap = rawBitmap,
                        displayBitmap = displayBitmap,
                        tournamentDataRevision = revision,
                        customNote = correctionInstructions,
                        verificationStatus = PosterVerificationStatus.PENDING,
                        verificationReport = null,
                        approved = false,
                    )
                    _generationUiState.value = updated
                    _snackbarMessage.value = "Fix applied! Please review accuracy."
                    runAdvisoryVerification(displayBitmap, snapshot, updated)
                }
                is PosterProviderResult.Failure -> {
                    _generationUiState.value = current
                    _snackbarMessage.value = "Fix failed: ${result.message}"
                }
            }
        }
    }

    private fun runAdvisoryVerification(
        displayBitmap: Bitmap,
        snapshot: TournamentPosterDataSnapshot,
        previewState: PosterGenerationUiState.PreviewReady,
    ) {
        viewModelScope.launch {
            val report = verificationService.verifyPoster(displayBitmap, snapshot)
            val status = PosterVerificationStatus.fromName(report.overallStatus)
            val current = _generationUiState.value
            if (current is PosterGenerationUiState.PreviewReady && current.posterId == previewState.posterId) {
                _generationUiState.value = current.copy(
                    verificationStatus = status,
                    verificationReport = report,
                )
            }
        }
    }

    fun toggleApproval(approved: Boolean) {
        val current = _generationUiState.value as? PosterGenerationUiState.PreviewReady ?: return
        val newStatus = if (approved) PosterVerificationStatus.APPROVED_BY_ORGANIZER
        else (current.verificationReport?.let { PosterVerificationStatus.fromName(it.overallStatus) } ?: PosterVerificationStatus.NEEDS_REVIEW)
        val updated = current.copy(approved = approved, verificationStatus = newStatus)
        _generationUiState.value = updated
        _snackbarMessage.value = if (approved) "Poster approved by organizer. Ready to share!" else "Poster unapproved."
        if (updated.savedPosterRecord != null) {
            viewModelScope.launch {
                repository.updatePosterApproval(
                    tournamentId = tournamentId,
                    posterId = current.posterId,
                    approved = approved,
                    verificationStatus = newStatus,
                    verificationReport = current.verificationReport,
                )
            }
        }
    }

    fun savePoster() {
        val current = _generationUiState.value as? PosterGenerationUiState.PreviewReady ?: return
        viewModelScope.launch {
            _snackbarMessage.value = "Saving poster..."
            val uploadRes = cloudinaryRepo.uploadPosterBitmapOrFallback(
                bitmap = current.displayBitmap,
                tournamentId = tournamentId,
                posterId = current.posterId,
            )
            val record = TournamentPosterRecord(
                id = current.posterId,
                tournamentId = tournamentId,
                imageUrl = uploadRes.imageUrl,
                localFilePath = uploadRes.localFilePath,
                cloudinaryPublicId = uploadRes.cloudinaryPublicId,
                aiProvider = current.providerType,
                aiModel = current.modelId,
                designStyle = current.designStyle,
                language = current.language,
                aspectRatio = current.sizeOption,
                tournamentDataRevision = current.tournamentDataRevision,
                verificationStatus = current.verificationStatus,
                verificationReport = current.verificationReport,
                approved = current.approved,
                customPromptNote = current.customNote,
                createdBy = "",
                createdAtMillis = System.currentTimeMillis(),
            )
            val saved = repository.saveTournamentPoster(record).getOrNull()
            _generationUiState.value = current.copy(savedPosterRecord = saved ?: record)
            _snackbarMessage.value = "Poster saved to tournament gallery!"
        }
    }

    fun sharePoster(context: Context, preferWhatsApp: Boolean) {
        val current = _generationUiState.value as? PosterGenerationUiState.PreviewReady ?: return
        if (!current.approved) {
            _snackbarMessage.value = "Please review and approve the poster before sharing."
            return
        }
        viewModelScope.launch {
            try {
                val uri = PosterCompositor.writeSharePngToCache(context, current.displayBitmap, current.posterId)
                val overview = tournamentOverview.value
                val tName = overview?.entity?.name ?: "Cricket Tournament"
                val caption = "$tName • Official Tournament Poster\nJoin & follow on CricHub!"
                CardShareManager.launchImageShare(context, uri, caption, preferWhatsApp)
            } catch (e: Exception) {
                Log.e("PosterVM", "Failed to share poster", e)
                _snackbarMessage.value = "Unable to prepare share image."
            }
        }
    }

    fun saveToDevice(context: Context) {
        val current = _generationUiState.value as? PosterGenerationUiState.PreviewReady ?: return
        viewModelScope.launch {
            val overview = tournamentOverview.value
            val tName = overview?.entity?.name ?: "Tournament"
            val res = PosterCompositor.savePosterToDeviceGallery(context, current.displayBitmap, tName, current.posterId)
            _snackbarMessage.value = res.getOrElse { "Failed to save: ${it.localizedMessage}" }
        }
    }

    fun loadSavedPosterIntoPreview(record: TournamentPosterRecord, context: Context) {
        viewModelScope.launch {
            val bmp = decodeFileOrUrl(context, record.localFilePath, record.imageUrl)
            if (bmp != null) {
                _generationUiState.value = PosterGenerationUiState.PreviewReady(
                    posterId = record.id,
                    rawAiBitmap = bmp,
                    displayBitmap = bmp,
                    providerType = record.aiProvider,
                    modelId = record.aiModel,
                    designStyle = record.designStyle,
                    language = record.language,
                    sizeOption = record.aspectRatio,
                    tournamentDataRevision = record.tournamentDataRevision,
                    customNote = record.customPromptNote,
                    verificationStatus = record.verificationStatus,
                    verificationReport = record.verificationReport,
                    approved = record.approved,
                    savedPosterRecord = record,
                )
                _selectedLanguage.value = record.language
                _selectedStyle.value = record.designStyle
                _selectedSize.value = record.aspectRatio
                _snackbarMessage.value = "Loaded saved poster (${record.designStyle.label})."
            } else {
                _snackbarMessage.value = "Unable to open saved poster image."
            }
        }
    }

    fun deleteSavedPoster(posterId: String) {
        viewModelScope.launch {
            repository.deleteTournamentPoster(tournamentId, posterId)
            val current = _generationUiState.value
            if (current is PosterGenerationUiState.PreviewReady && current.posterId == posterId) {
                _generationUiState.value = PosterGenerationUiState.Idle
            }
            _snackbarMessage.value = "Poster deleted."
        }
    }

    fun generateLocalPoster() {
        val overview = tournamentOverview.value ?: run {
            _snackbarMessage.value = "Tournament data not loaded yet."
            return
        }
        viewModelScope.launch {
            val snapshot = TournamentPosterPromptBuilder.extractPosterDataSnapshot(overview, _extraDetails.value)
            val revision = TournamentPosterPromptBuilder.computeTournamentDataRevision(snapshot)
            val localBaseBmp = PosterCompositor.createLocalTemplateBitmap(snapshot, _selectedSize.value)
            val workingUrl = PosterCompositor.resolveWorkingPublicUrl(overview, _extraDetails.value.customPublicUrl)

            val updatedExtra = _extraDetails.value.copy(useProgrammaticInfoStrip = true)
            _extraDetails.value = updatedExtra

            val displayBitmap = PosterCompositor.composePoster(
                sourceBitmap = localBaseBmp,
                snapshot = snapshot,
                extra = updatedExtra,
                workingPublicUrl = workingUrl,
            )
            val posterId = UUID.randomUUID().toString()
            val preview = PosterGenerationUiState.PreviewReady(
                posterId = posterId,
                rawAiBitmap = localBaseBmp,
                displayBitmap = displayBitmap,
                providerType = PosterAiProviderType.USER_UPLOAD,
                modelId = "Local Template",
                designStyle = _selectedStyle.value,
                language = _selectedLanguage.value,
                sizeOption = _selectedSize.value,
                tournamentDataRevision = revision,
                customNote = "Built-in local poster design template.",
                verificationStatus = PosterVerificationStatus.APPROVED_BY_ORGANIZER,
                verificationReport = null,
                approved = true,
                savedPosterRecord = null,
            )
            _generationUiState.value = preview
            _snackbarMessage.value = "Local poster template generated!"
        }
    }

    fun uploadOwnPoster(context: Context, uri: Uri) {
        viewModelScope.launch {
            val bmp = decodeUriToBitmap(context, uri)
            if (bmp == null) {
                _snackbarMessage.value = "Unable to load selected image."
                return@launch
            }
            val posterId = UUID.randomUUID().toString()
            val overview = tournamentOverview.value
            val snapshot = overview?.let { TournamentPosterPromptBuilder.extractPosterDataSnapshot(it, _extraDetails.value) }
            val revision = snapshot?.let { TournamentPosterPromptBuilder.computeTournamentDataRevision(it) }.orEmpty()

            val uploadRes = cloudinaryRepo.uploadPosterBitmapOrFallback(bmp, tournamentId, posterId)
            val record = TournamentPosterRecord(
                id = posterId,
                tournamentId = tournamentId,
                imageUrl = uploadRes.imageUrl,
                localFilePath = uploadRes.localFilePath,
                cloudinaryPublicId = uploadRes.cloudinaryPublicId,
                aiProvider = PosterAiProviderType.USER_UPLOAD,
                aiModel = "User Uploaded",
                designStyle = PosterDesignStyle.CUSTOM,
                language = _selectedLanguage.value,
                aspectRatio = _selectedSize.value,
                tournamentDataRevision = revision,
                verificationStatus = PosterVerificationStatus.APPROVED_BY_ORGANIZER,
                verificationReport = null,
                approved = true,
                customPromptNote = "Organizer uploaded custom poster artwork.",
                createdBy = "",
                createdAtMillis = System.currentTimeMillis(),
            )
            repository.saveTournamentPoster(record)
            _generationUiState.value = PosterGenerationUiState.PreviewReady(
                posterId = posterId,
                rawAiBitmap = bmp,
                displayBitmap = bmp,
                providerType = PosterAiProviderType.USER_UPLOAD,
                modelId = "Uploaded",
                designStyle = PosterDesignStyle.CUSTOM,
                language = _selectedLanguage.value,
                sizeOption = _selectedSize.value,
                tournamentDataRevision = revision,
                customNote = "",
                verificationStatus = PosterVerificationStatus.APPROVED_BY_ORGANIZER,
                verificationReport = null,
                approved = true,
                savedPosterRecord = record,
            )
            _snackbarMessage.value = "Custom poster uploaded and saved!"
        }
    }

    private suspend fun decodeUriToBitmap(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
    }

    private suspend fun decodeFileOrUrl(context: Context, localPath: String?, url: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            localPath?.takeIf { it.isNotBlank() }?.let { path ->
                val f = java.io.File(path)
                if (f.exists() && f.length() > 0) BitmapFactory.decodeFile(f.absolutePath) else null
            } ?: run {
                val parsed = Uri.parse(url)
                if (parsed.scheme == "file") {
                    parsed.path?.let { BitmapFactory.decodeFile(it) }
                } else {
                    java.net.URL(url).openStream().use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
            }
        }.getOrNull()
    }

    companion object {
        fun provideFactory(
            tournamentId: String,
            repository: CricHubRepository,
            providerRouter: PosterProviderRouter,
            verificationService: PosterVerificationService,
            cloudinaryRepo: CloudinaryMediaRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                TournamentPosterViewModel(
                    tournamentId = tournamentId,
                    repository = repository,
                    providerRouter = providerRouter,
                    verificationService = verificationService,
                    cloudinaryRepo = cloudinaryRepo,
                )
            }
        }
    }
}
