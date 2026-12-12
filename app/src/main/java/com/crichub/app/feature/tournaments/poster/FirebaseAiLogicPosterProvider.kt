package com.crichub.app.feature.tournaments.poster

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

class FirebaseAiLogicPosterProvider : PosterAiProvider {

    override val providerType: PosterAiProviderType = PosterAiProviderType.FIREBASE_AI_LOGIC

    override fun isConfigured(): Boolean = true

    override fun unavailableReason(): String? = null

    override suspend fun generatePoster(request: PosterGenerationRequest): PosterProviderResult {
        return runGeneration(
            modelId = request.modelOption.modelId,
            sizeOption = request.sizeOption,
            timeoutMs = 60_000L,
        ) { model ->
            val ref = request.referencePosterBitmap
            val logo = request.clubLogoBitmap
            val response = if (ref == null && logo == null) {
                model.generateContent(request.prompt)
            } else {
                model.generateContent(
                    content {
                        if (ref != null) {
                            text("Style reference poster (visual inspiration ONLY — do not copy any text, numbers, names, or prizes from it):")
                            image(scaleForPrompt(ref))
                        }
                        if (logo != null) {
                            text("Official tournament/club logo to place neatly in the header crest:")
                            image(scaleForPrompt(logo))
                        }
                        text(request.prompt)
                    },
                )
            }
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
        }
    }

    override suspend fun editPoster(request: PosterGenerationRequest): PosterProviderResult {
        val baseBitmap = request.basePosterBitmapForEdit
            ?: return PosterProviderResult.Failure("No existing poster image available to fix.")

        return runGeneration(
            modelId = request.modelOption.modelId,
            sizeOption = request.sizeOption,
            timeoutMs = 60_000L,
        ) { model ->
            val response = model.generateContent(
                content {
                    image(scaleForPrompt(baseBitmap))
                    request.clubLogoBitmap?.let { logo ->
                        text("Optional club logo reference:")
                        image(scaleForPrompt(logo))
                    }
                    text(request.prompt)
                },
            )
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
        }
    }

    private suspend fun runGeneration(
        modelId: String,
        sizeOption: PosterSizeOption,
        timeoutMs: Long,
        block: suspend (com.google.firebase.ai.GenerativeModel) -> Bitmap?,
    ): PosterProviderResult {
        return try {
            val config = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(mapAspectRatio(sizeOption))
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
            // Note: Do NOT set ThinkingLevel.LOW on gemini-nano-banana-2.1 (throws HTTP 400).
            val model = Firebase.ai.generativeModel(
                modelName = modelId,
                generationConfig = config,
            )
            val bitmap = withTimeout(timeoutMs) {
                block(model)
            }
            if (bitmap != null) {
                PosterProviderResult.Success(
                    bitmap = bitmap,
                    providerType = PosterAiProviderType.FIREBASE_AI_LOGIC,
                    modelId = modelId,
                )
            } else {
                PosterProviderResult.Failure(
                    message = "The AI model completed without returning an image. Please adjust your instructions or try again.",
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Poster generation timed out for $modelId", e)
            PosterProviderResult.Failure(
                message = "Poster generation timed out after ${timeoutMs / 1000}s. Check network connectivity and try again.",
                isTimeout = true,
            )
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Poster generation quota exceeded", e)
            PosterProviderResult.Failure(
                message = "AI service quota or rate limit exceeded. You can access saved posters or upload your own.",
                isQuotaOrRateLimit = true,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Poster generation failed for $modelId", e)
            val raw = e.localizedMessage ?: "Poster generation failed."
            val isQuota = raw.contains("quota", ignoreCase = true) ||
                raw.contains("429", ignoreCase = true) ||
                raw.contains("billing", ignoreCase = true)
            val isAppCheck = raw.contains("app check", ignoreCase = true) ||
                raw.contains("appcheck", ignoreCase = true) ||
                raw.contains("AppCheck", ignoreCase = true) ||
                (raw.contains("token", ignoreCase = true) && raw.contains("failed", ignoreCase = true))

            val message = if (isAppCheck) {
                "Firebase App Check token verification failed. In Firebase Console, register your debug token (from Logcat 'AppCheckDebug'), or tap 'Use Local Template' below."
            } else {
                raw
            }

            PosterProviderResult.Failure(
                message = message,
                isQuotaOrRateLimit = isQuota,
            )
        }
    }

    private fun mapAspectRatio(option: PosterSizeOption): AspectRatio = when (option) {
        PosterSizeOption.PORTRAIT_3_4 -> AspectRatio.PORTRAIT_3x4
        PosterSizeOption.WHATSAPP_STATUS_9_16 -> AspectRatio.PORTRAIT_9x16
        PosterSizeOption.SQUARE_1_1 -> AspectRatio.SQUARE_1x1
    }

    private fun scaleForPrompt(bitmap: Bitmap, maxDim: Int = 1024): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, nw, nh, true)
    }

    companion object {
        private const val TAG = "FirebasePosterProvider"
    }
}
