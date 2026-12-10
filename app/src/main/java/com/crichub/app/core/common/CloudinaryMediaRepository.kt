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
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

sealed interface MediaUploadResult {
    data class CloudUploaded(val secureUrl: String) : MediaUploadResult
    data class LocalFallback(val localUriString: String, val reason: String) : MediaUploadResult
}

data class PosterMediaUploadResult(
    val imageUrl: String,
    val localFilePath: String,
    val cloudinaryPublicId: String?,
    val uploadedToCloud: Boolean,
)

/**
 * Supports optional Cloudinary unsigned uploads using CLOUDINARY_CLOUD_NAME and
 * CLOUDINARY_UPLOAD_PRESET configured in AI Studio Secrets (.env).
 * Always persists a durable app-private copy under filesDir/crichub_media so offline
 * banners, team logos, and match posters survive app restarts.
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
        val persistedLocal = persistUriLocally(uri, folder)
        val durableFallbackUri = persistedLocal?.let { Uri.fromFile(it).toString() } ?: uri.toString()

        if (!isCloudinaryConfigured) {
            return@withContext MediaUploadResult.LocalFallback(
                localUriString = durableFallbackUri,
                reason = "Cloudinary not configured; saved on device.",
            )
        }

        uploadFileOrUriToCloudinary(
            persistedFile = persistedLocal,
            sourceUri = uri,
            folder = folder,
            durableFallbackUri = durableFallbackUri,
        )
    }

    suspend fun uploadPosterBitmapOrFallback(
        bitmap: android.graphics.Bitmap,
        tournamentId: String,
        posterId: String,
    ): PosterMediaUploadResult = withContext(Dispatchers.IO) {
        val safeTid = tournamentId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(36).ifBlank { "tournament" }
        val safePid = posterId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(36).ifBlank { "poster" }
        val dir = File(context.filesDir, "crichub_media/crichub_tournament_posters/$safeTid").apply { mkdirs() }
        val localFile = File(dir, "poster_$safePid.png")
        FileOutputStream(localFile).use { out ->
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
        }
        val localUriString = Uri.fromFile(localFile).toString()
        if (!isCloudinaryConfigured) {
            return@withContext PosterMediaUploadResult(
                imageUrl = localUriString,
                localFilePath = localFile.absolutePath,
                cloudinaryPublicId = null,
                uploadedToCloud = false,
            )
        }
        val uploaded = uploadBytesToCloudinaryDetailed(
            bytes = localFile.readBytes(),
            mimeType = "image/png",
            fileName = "poster_${safeTid}_$safePid.png",
            folder = "crichub/tournament_posters",
        )
        if (uploaded != null) {
            PosterMediaUploadResult(
                imageUrl = uploaded.first,
                localFilePath = localFile.absolutePath,
                cloudinaryPublicId = uploaded.second,
                uploadedToCloud = true,
            )
        } else {
            PosterMediaUploadResult(
                imageUrl = localUriString,
                localFilePath = localFile.absolutePath,
                cloudinaryPublicId = null,
                uploadedToCloud = false,
            )
        }
    }

    suspend fun promotePosterLocalFileToCloudIfPossible(
        rawUrl: String?,
        localFilePath: String?,
    ): Pair<String, String?>? = withContext(Dispatchers.IO) {
        if (!isCloudinaryConfigured) return@withContext null
        val norm = MediaUrlResolver.normalizeUrl(rawUrl)
        if (norm != null && !MediaUrlResolver.isLocalUri(norm)) return@withContext null
        val file = localFilePath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
            ?: norm?.takeIf { it.startsWith("file://", ignoreCase = true) }
                ?.let { runCatching { Uri.parse(it).path?.let(::File) }.getOrNull() }
                ?.takeIf { it.exists() && it.length() > 0L }
            ?: return@withContext null
        uploadBytesToCloudinaryDetailed(
            bytes = file.readBytes(),
            mimeType = guessMimeType(file.name),
            fileName = file.name,
            folder = "crichub/tournament_posters",
        )
    }

    /**
     * Used by SyncWorker to upgrade an offline local file:// or content:// URI into a
     * cloud Cloudinary HTTPS URL once connectivity and configuration are available.
     */
    suspend fun promoteLocalUriToCloudIfPossible(
        rawUrl: String?,
        folder: String = "crichub",
    ): String? = withContext(Dispatchers.IO) {
        val norm = MediaUrlResolver.normalizeUrl(rawUrl) ?: return@withContext null
        if (!MediaUrlResolver.isLocalUri(norm)) return@withContext null
        if (!isCloudinaryConfigured) return@withContext null

        val parsed = runCatching { Uri.parse(norm) }.getOrNull() ?: return@withContext null
        val localFile = when {
            norm.startsWith("file://", ignoreCase = true) -> parsed.path?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
            norm.startsWith("/") -> File(norm).takeIf { it.exists() && it.length() > 0L }
            else -> persistUriLocally(parsed, folder)
        }
        val result = uploadFileOrUriToCloudinary(
            persistedFile = localFile,
            sourceUri = parsed,
            folder = folder,
            durableFallbackUri = norm,
        )
        (result as? MediaUploadResult.CloudUploaded)?.secureUrl
    }

    private fun uploadBytesToCloudinaryDetailed(
        bytes: ByteArray,
        mimeType: String,
        fileName: String,
        folder: String,
    ): Pair<String, String?>? {
        return try {
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("upload_preset", uploadPreset)
                .addFormDataPart("folder", folder)
                .addFormDataPart(
                    "file",
                    fileName,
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
                    Log.w("Cloudinary", "Poster upload failed HTTP ${response.code}: $raw")
                    return null
                }
                val json = JSONObject(raw)
                val secureUrl = MediaUrlResolver.normalizeUrl(json.optString("secure_url"))
                val publicId = json.optString("public_id").takeIf { it.isNotBlank() }
                if (!secureUrl.isNullOrBlank()) secureUrl to publicId else null
            }
        } catch (e: Exception) {
            Log.w("Cloudinary", "Poster upload exception: ${e.message}")
            null
        }
    }

    private fun uploadFileOrUriToCloudinary(
        persistedFile: File?,
        sourceUri: Uri,
        folder: String,
        durableFallbackUri: String,
    ): MediaUploadResult {
        return try {
            val bytes = when {
                persistedFile != null && persistedFile.exists() -> persistedFile.readBytes()
                else -> context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
            } ?: return MediaUploadResult.LocalFallback(durableFallbackUri, "Unable to read image bytes")

            val mimeType = context.contentResolver.getType(sourceUri) ?: guessMimeType(persistedFile?.name)
            val ext = extensionForMime(mimeType)
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("upload_preset", uploadPreset)
                .addFormDataPart("folder", folder)
                .addFormDataPart(
                    "file",
                    "crichub_${System.currentTimeMillis()}.$ext",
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
                    return MediaUploadResult.LocalFallback(durableFallbackUri, "Saved locally (cloud sync pending)")
                }
                val json = JSONObject(raw)
                val secureUrl = MediaUrlResolver.normalizeUrl(json.optString("secure_url"))
                if (!secureUrl.isNullOrBlank()) {
                    MediaUploadResult.CloudUploaded(secureUrl)
                } else {
                    MediaUploadResult.LocalFallback(durableFallbackUri, "Saved locally (missing cloud URL)")
                }
            }
        } catch (e: Exception) {
            Log.w("Cloudinary", "Upload exception, keeping local image: ${e.message}")
            MediaUploadResult.LocalFallback(durableFallbackUri, "Saved on device for offline use")
        }
    }

    private fun persistUriLocally(uri: Uri, folder: String): File? {
        return runCatching {
            val existingPath = when (uri.scheme) {
                "file" -> uri.path?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
                else -> null
            }
            if (existingPath != null) return existingPath

            val safeFolder = folder.replace(Regex("[^a-zA-Z0-9/_-]"), "_").trim('/').ifBlank { "general" }
            val dir = File(context.filesDir, "crichub_media/$safeFolder").apply { mkdirs() }
            val mime = context.contentResolver.getType(uri)
            val ext = extensionForMime(mime)
            val dest = File(dir, "media_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            if (dest.exists() && dest.length() > 0L) dest else null
        }.onFailure {
            Log.w("Cloudinary", "Could not persist local media copy: ${it.message}")
        }.getOrNull()
    }

    private fun extensionForMime(mimeType: String?): String = when {
        mimeType?.contains("png", ignoreCase = true) == true -> "png"
        mimeType?.contains("webp", ignoreCase = true) == true -> "webp"
        else -> "jpg"
    }

    private fun guessMimeType(fileName: String?): String = when {
        fileName?.endsWith(".png", ignoreCase = true) == true -> "image/png"
        fileName?.endsWith(".webp", ignoreCase = true) == true -> "image/webp"
        else -> "image/jpeg"
    }
}
