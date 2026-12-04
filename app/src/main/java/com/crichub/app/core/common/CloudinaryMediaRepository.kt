package com.crichub.app.core.common

import android.content.Context
import android.net.Uri
import android.util.Log
import com.crichub.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface MediaUploadResult {
    data class CloudUploaded(val secureUrl: String) : MediaUploadResult
    data class LocalFallback(val localUriString: String, val reason: String) : MediaUploadResult
}

/**
 * Supports optional Cloudinary unsigned uploads using CLOUDINARY_CLOUD_NAME and
 * CLOUDINARY_UPLOAD_PRESET configured in AI Studio Secrets (.env).
 * Falls back cleanly to local URI when offline or unconfigured.
 */
class CloudinaryMediaRepository(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
) {
    val isCloudinaryConfigured: Boolean
        get() = cloudName.isNotBlank() && uploadPreset.isNotBlank()

    private val cloudName: String
        get() = BuildConfig.CLOUDINARY_CLOUD_NAME.trim().trim('"')
            .takeUnless { it == "MY_CLOUDINARY_CLOUD_NAME" }.orEmpty()

    private val uploadPreset: String
        get() = BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim().trim('"')
            .takeUnless { it == "MY_CLOUDINARY_UPLOAD_PRESET" }.orEmpty()

    suspend fun uploadImageOrFallback(
        uri: Uri,
        folder: String = "crichub",
    ): MediaUploadResult = withContext(Dispatchers.IO) {
        val localStr = uri.toString()
        if (!isCloudinaryConfigured) {
            return@withContext MediaUploadResult.LocalFallback(
                localUriString = localStr,
                reason = "Cloudinary not configured; saved locally on device.",
            )
        }

        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext MediaUploadResult.LocalFallback(localStr, "Unable to read image bytes")

            val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("upload_preset", uploadPreset)
                .addFormDataPart("folder", folder)
                .addFormDataPart(
                    "file",
                    "crichub_${System.currentTimeMillis()}.jpg",
                    bytes.toRequestBody(mimeType.toMediaType()),
                )
                .build()

            val request = Request.Builder()
                .url("https://api.cloudinary.com/v1_1/$cloudName/image/upload")
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    Log.w("Cloudinary", "Upload failed HTTP ${response.code}: $raw")
                    return@withContext MediaUploadResult.LocalFallback(localStr, "Cloudinary HTTP ${response.code}")
                }
                val json = JSONObject(raw)
                val secureUrl = json.optString("secure_url")
                if (secureUrl.isNotBlank()) {
                    MediaUploadResult.CloudUploaded(secureUrl)
                } else {
                    MediaUploadResult.LocalFallback(localStr, "Missing secure_url in response")
                }
            }
        } catch (e: Exception) {
            Log.w("Cloudinary", "Upload exception, keeping local image: ${e.message}")
            MediaUploadResult.LocalFallback(localStr, e.message ?: "Offline upload fallback")
        }
    }
}

