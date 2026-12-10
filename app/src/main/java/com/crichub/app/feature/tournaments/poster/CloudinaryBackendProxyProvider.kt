package com.crichub.app.feature.tournaments.poster

import android.graphics.BitmapFactory
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

/**
 * Configurable server-side proxy adapter for Cloudinary Image Generation Add-on models
 * (Nano Banana 2, Nano Banana 2 Lite, GPT Image, Ideogram, Flux).
 * Keeps all Cloudinary API keys/secrets strictly on the backend and never exposes them to the APK.
 */
class CloudinaryBackendProxyProvider(
    private val backendEndpointUrl: String = "",
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(65, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build(),
) : PosterAiProvider {

    override val providerType: PosterAiProviderType = PosterAiProviderType.CLOUDINARY_BACKEND_PROXY

    override fun isConfigured(): Boolean = backendEndpointUrl.trim().startsWith("https://")

    override fun unavailableReason(): String =
        "Cloudinary Image Generation requires a signed server-side backend proxy (free client mode uses Firebase AI Logic)."

    override suspend fun generatePoster(request: PosterGenerationRequest): PosterProviderResult =
        invokeBackendProxy(request, isEdit = false)

    override suspend fun editPoster(request: PosterGenerationRequest): PosterProviderResult =
        invokeBackendProxy(request, isEdit = true)

    private suspend fun invokeBackendProxy(
        request: PosterGenerationRequest,
        isEdit: Boolean,
    ): PosterProviderResult = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext PosterProviderResult.Failure(unavailableReason())
        }
        try {
            val payload = JSONObject().apply {
                put("mode", if (isEdit) "edit" else "generate")
                put("model", request.modelOption.modelId)
                put("prompt", request.prompt)
                put("aspectRatio", request.sizeOption.firestoreKey)
                request.basePosterBitmapForEdit?.let { bmp ->
                    val baos = ByteArrayOutputStream()
                    bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, baos)
                    put("baseImageBase64", Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP))
                }
            }
            val httpRequest = Request.Builder()
                .url(backendEndpointUrl.trim())
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(httpRequest).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext PosterProviderResult.Failure(
                        message = "Cloudinary proxy returned HTTP ${resp.code}",
                        isQuotaOrRateLimit = resp.code == 429 || resp.code == 402,
                    )
                }
                val json = JSONObject(raw)
                val secureUrl = json.optString("secure_url").takeIf { it.isNotBlank() }
                val publicId = json.optString("public_id").takeIf { it.isNotBlank() }
                val base64 = json.optString("image_base64").takeIf { it.isNotBlank() }

                val decodedBitmap = when {
                    base64 != null -> {
                        val bytes = Base64.decode(base64, Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }
                    secureUrl != null -> {
                        client.newCall(Request.Builder().url(secureUrl).get().build()).execute().use { imgResp ->
                            imgResp.body?.bytes()?.let { bytes ->
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            }
                        }
                    }
                    else -> null
                }

                if (decodedBitmap != null) {
                    PosterProviderResult.Success(
                        bitmap = decodedBitmap,
                        providerType = PosterAiProviderType.CLOUDINARY_BACKEND_PROXY,
                        modelId = request.modelOption.modelId,
                        remoteSecureUrl = secureUrl,
                        remotePublicId = publicId,
                    )
                } else {
                    PosterProviderResult.Failure("Cloudinary backend returned no poster image.")
                }
            }
        } catch (e: Exception) {
            PosterProviderResult.Failure(e.localizedMessage ?: "Cloudinary backend proxy request failed.")
        }
    }
}
