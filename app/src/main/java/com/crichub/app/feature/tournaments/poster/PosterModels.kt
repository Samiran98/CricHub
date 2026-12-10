package com.crichub.app.feature.tournaments.poster

import android.graphics.Bitmap
import android.net.Uri
import kotlinx.serialization.Serializable

enum class PosterLanguage(
    val code: String,
    val label: String,
    val nativeSubtitle: String,
) {
    MIXED_BN_EN(
        code = "bn_en",
        label = "Bengali + English",
        nativeSubtitle = "বাংলা ও ইংরেজি মিশ্র",
    ),
    BENGALI(
        code = "bn",
        label = "Bengali",
        nativeSubtitle = "বাংলা পোস্টার",
    ),
    ENGLISH(
        code = "en",
        label = "English",
        nativeSubtitle = "English Only",
    ),
    HINDI(
        code = "hi",
        label = "Hindi",
        nativeSubtitle = "हिन्दी पोस्टर",
    );

    companion object {
        fun fromCode(code: String?): PosterLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: MIXED_BN_EN
    }
}

enum class PosterDesignStyle(
    val label: String,
    val shortHint: String,
) {
    SURPRISE_ME(
        label = "Surprise Me",
        shortHint = "AI chooses fresh cricket art & color direction",
    ),
    CLASSIC_CHAMPIONSHIP(
        label = "Classic Championship",
        shortHint = "Vibrant blue, red & gold tournament styling",
    ),
    ROYAL_PREMIUM(
        label = "Royal Premium",
        shortHint = "Black & metallic gold luxury trophy look",
    ),
    POWER_CRICKET(
        label = "Power Cricket",
        shortHint = "Energetic stadium floodlights & sports action",
    ),
    TRADITIONAL_BENGALI(
        label = "Traditional Bengali",
        shortHint = "West Bengal local mela & night cup heritage",
    ),
    CUSTOM(
        label = "Custom Design",
        shortHint = "Guided by your own creative notes",
    );

    companion object {
        fun fromName(raw: String?): PosterDesignStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SURPRISE_ME
    }
}

enum class PosterSizeOption(
    val firestoreKey: String,
    val label: String,
    val ratioLabel: String,
    val aspectFloat: Float,
) {
    PORTRAIT_3_4(
        firestoreKey = "PORTRAIT_3_4",
        label = "Social Post",
        ratioLabel = "3:4 Portrait",
        aspectFloat = 3f / 4f,
    ),
    WHATSAPP_STATUS_9_16(
        firestoreKey = "WHATSAPP_STATUS_9_16",
        label = "WhatsApp Status",
        ratioLabel = "9:16 Full Screen",
        aspectFloat = 9f / 16f,
    ),
    SQUARE_1_1(
        firestoreKey = "SQUARE_1_1",
        label = "Square Feed",
        ratioLabel = "1:1 Square",
        aspectFloat = 1f,
    );

    companion object {
        fun fromKey(raw: String?): PosterSizeOption =
            entries.firstOrNull { it.firestoreKey.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: PORTRAIT_3_4
    }
}

enum class PosterAiProviderType(val displayName: String) {
    FIREBASE_AI_LOGIC("Firebase AI Logic"),
    CLOUDINARY_BACKEND_PROXY("Cloudinary Image Gen"),
    USER_UPLOAD("Uploaded Poster");

    companion object {
        fun fromName(raw: String?): PosterAiProviderType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FIREBASE_AI_LOGIC
    }
}

enum class PosterModelOption(
    val modelId: String,
    val displayName: String,
    val providerType: PosterAiProviderType,
    val isPaidTier: Boolean,
    val subtitle: String,
) {
    NANO_BANANA_2_1(
        modelId = "gemini-nano-banana-2.1",
        displayName = "Nano Banana 2.1",
        providerType = PosterAiProviderType.FIREBASE_AI_LOGIC,
        isPaidTier = false,
        subtitle = "Default bilingual Bengali/English poster model",
    ),
    NANO_BANANA_LITE(
        modelId = "gemini-3.1-flash-lite-image",
        displayName = "Nano Banana 2 Lite",
        providerType = PosterAiProviderType.FIREBASE_AI_LOGIC,
        isPaidTier = false,
        subtitle = "Faster lightweight generation",
    ),
    NANO_BANANA_PRO(
        modelId = "gemini-3-pro-image",
        displayName = "Nano Banana Pro",
        providerType = PosterAiProviderType.FIREBASE_AI_LOGIC,
        isPaidTier = true,
        subtitle = "High-detail studio rendering (Blaze plan)",
    ),
    CLOUDINARY_NANO_BANANA_2(
        modelId = "nano-banana-2",
        displayName = "Cloudinary Nano Banana 2",
        providerType = PosterAiProviderType.CLOUDINARY_BACKEND_PROXY,
        isPaidTier = false,
        subtitle = "Requires server-side Cloudinary AI endpoint",
    ),
    CLOUDINARY_GPT_IMAGE(
        modelId = "gpt-image-1",
        displayName = "Cloudinary GPT Image",
        providerType = PosterAiProviderType.CLOUDINARY_BACKEND_PROXY,
        isPaidTier = true,
        subtitle = "Requires server-side Cloudinary AI endpoint",
    ),
    CLOUDINARY_IDEOGRAM(
        modelId = "ideogram-v3",
        displayName = "Cloudinary Ideogram",
        providerType = PosterAiProviderType.CLOUDINARY_BACKEND_PROXY,
        isPaidTier = true,
        subtitle = "Requires server-side Cloudinary AI endpoint",
    ),
    CLOUDINARY_FLUX(
        modelId = "flux-pro",
        displayName = "Cloudinary Flux",
        providerType = PosterAiProviderType.CLOUDINARY_BACKEND_PROXY,
        isPaidTier = true,
        subtitle = "Requires server-side Cloudinary AI endpoint",
    );

    companion object {
        fun freeOptionsFor(providerType: PosterAiProviderType): List<PosterModelOption> =
            entries.filter { it.providerType == providerType && !it.isPaidTier }

        fun fromModelId(id: String?): PosterModelOption =
            entries.firstOrNull { it.modelId.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true) }
                ?: NANO_BANANA_2_1
    }
}

data class PosterExtraDetails(
    val seasonEdition: String = "",
    val semifinalistPrize: String = "",
    val refundableSecurityDepositInr: Int = 0,
    val sponsorNames: String = "",
    val customPublicUrl: String = "",
    val referencePosterUri: Uri? = null,
    val clubLogoUri: Uri? = null,
    val useProgrammaticInfoStrip: Boolean = false,
    val addCricHubBadge: Boolean = true,
    val addQrCode: Boolean = true,
)

@Serializable
data class PosterQuotaPolicy(
    val freeGenerationLimit: Int = 1,
    val freeRegenerationLimit: Int = 1,
    val dailyGlobalCap: Int = 5,
    val allowPaidSwitchAutomatically: Boolean = false,
)

data class PosterQuotaSnapshot(
    val generationsUsed: Int,
    val regenerationsUsed: Int,
    val dailyGenerationsUsed: Int,
    val policy: PosterQuotaPolicy = PosterQuotaPolicy(),
) {
    val freeGenerationsRemaining: Int
        get() = (policy.freeGenerationLimit - generationsUsed).coerceAtLeast(0)

    val freeRegenerationsRemaining: Int
        get() = (policy.freeRegenerationLimit - regenerationsUsed).coerceAtLeast(0)

    val dailyRemaining: Int
        get() = (policy.dailyGlobalCap - dailyGenerationsUsed).coerceAtLeast(0)

    fun canGenerate(isRegeneration: Boolean): Boolean {
        if (dailyRemaining <= 0) return false
        return if (isRegeneration) {
            freeRegenerationsRemaining > 0
        } else {
            freeGenerationsRemaining > 0
        }
    }

    fun exhaustedReason(isRegeneration: Boolean): String? = when {
        dailyRemaining <= 0 ->
            "Daily free poster limit reached (${policy.dailyGlobalCap}/day). You can still share saved posters or upload your own."
        isRegeneration && freeRegenerationsRemaining <= 0 ->
            "Free regeneration quota used for this tournament (${policy.freeRegenerationLimit}). Try Fix with AI or share saved posters."
        !isRegeneration && freeGenerationsRemaining <= 0 ->
            "Free generation quota used for this tournament (${policy.freeGenerationLimit}). Use Regenerate, Fix with AI, or upload your own poster."
        else -> null
    }
}

enum class PosterVerificationStatus(val label: String) {
    PENDING("Pending review"),
    VERIFIED_MATCH("Details matched"),
    NEEDS_REVIEW("Needs review"),
    APPROVED_BY_ORGANIZER("Approved by organizer"),
    UNAVAILABLE("Manual check required");

    companion object {
        fun fromName(raw: String?): PosterVerificationStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

@Serializable
enum class VerificationMatchStatus {
    MATCHED,
    DISCREPANCY,
    NOT_VISIBLE,
}

@Serializable
data class PosterVerificationFieldCheck(
    val fieldName: String,
    val expectedValue: String,
    val detectedValue: String,
    val status: VerificationMatchStatus,
    val note: String = "",
)

@Serializable
data class PosterVerificationReport(
    val overallStatus: String = PosterVerificationStatus.NEEDS_REVIEW.name,
    val summary: String = "",
    val fieldChecks: List<PosterVerificationFieldCheck> = emptyList(),
    val verifiedAtMillis: Long = System.currentTimeMillis(),
) {
    val discrepancyCount: Int
        get() = fieldChecks.count { it.status == VerificationMatchStatus.DISCREPANCY }
}

data class TournamentPosterRecord(
    val id: String,
    val tournamentId: String,
    val imageUrl: String,
    val localFilePath: String?,
    val cloudinaryPublicId: String?,
    val aiProvider: PosterAiProviderType,
    val aiModel: String,
    val designStyle: PosterDesignStyle,
    val language: PosterLanguage,
    val aspectRatio: PosterSizeOption,
    val tournamentDataRevision: String,
    val verificationStatus: PosterVerificationStatus,
    val verificationReport: PosterVerificationReport?,
    val approved: Boolean,
    val customPromptNote: String,
    val createdBy: String,
    val createdAtMillis: Long,
)

sealed interface PosterGenerationUiState {
    data object Idle : PosterGenerationUiState
    data class Generating(val stageLabel: String, val isEdit: Boolean = false) : PosterGenerationUiState
    data class PreviewReady(
        val posterId: String,
        val rawAiBitmap: Bitmap,
        val displayBitmap: Bitmap,
        val providerType: PosterAiProviderType,
        val modelId: String,
        val designStyle: PosterDesignStyle,
        val language: PosterLanguage,
        val sizeOption: PosterSizeOption,
        val tournamentDataRevision: String,
        val customNote: String,
        val verificationStatus: PosterVerificationStatus,
        val verificationReport: PosterVerificationReport?,
        val approved: Boolean,
        val savedPosterRecord: TournamentPosterRecord?,
    ) : PosterGenerationUiState

    data class Error(
        val message: String,
        val isQuotaOrRateLimit: Boolean = false,
    ) : PosterGenerationUiState
}
