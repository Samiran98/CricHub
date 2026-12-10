package com.crichub.app.feature.tournaments.poster

import android.graphics.Bitmap

data class PosterGenerationRequest(
    val prompt: String,
    val modelOption: PosterModelOption,
    val sizeOption: PosterSizeOption,
    val referencePosterBitmap: Bitmap? = null,
    val clubLogoBitmap: Bitmap? = null,
    val basePosterBitmapForEdit: Bitmap? = null,
)

sealed interface PosterProviderResult {
    data class Success(
        val bitmap: Bitmap,
        val providerType: PosterAiProviderType,
        val modelId: String,
        val remoteSecureUrl: String? = null,
        val remotePublicId: String? = null,
    ) : PosterProviderResult

    data class Failure(
        val message: String,
        val isQuotaOrRateLimit: Boolean = false,
        val isTimeout: Boolean = false,
    ) : PosterProviderResult
}

interface PosterAiProvider {
    val providerType: PosterAiProviderType
    fun isConfigured(): Boolean
    fun unavailableReason(): String?
    suspend fun generatePoster(request: PosterGenerationRequest): PosterProviderResult
    suspend fun editPoster(request: PosterGenerationRequest): PosterProviderResult
}

class PosterProviderRouter(
    private val firebaseAiLogicProvider: FirebaseAiLogicPosterProvider,
    private val cloudinaryBackendProxyProvider: CloudinaryBackendProxyProvider,
) {
    fun providerFor(type: PosterAiProviderType): PosterAiProvider = when (type) {
        PosterAiProviderType.FIREBASE_AI_LOGIC -> firebaseAiLogicProvider
        PosterAiProviderType.CLOUDINARY_BACKEND_PROXY -> cloudinaryBackendProxyProvider
        PosterAiProviderType.USER_UPLOAD -> firebaseAiLogicProvider
    }

    suspend fun execute(
        request: PosterGenerationRequest,
        isEdit: Boolean,
    ): PosterProviderResult {
        val provider = providerFor(request.modelOption.providerType)
        if (!provider.isConfigured()) {
            return PosterProviderResult.Failure(
                message = provider.unavailableReason()
                    ?: "${provider.providerType.displayName} is not configured.",
            )
        }
        return if (isEdit) {
            provider.editPoster(request)
        } else {
            provider.generatePoster(request)
        }
    }
}
