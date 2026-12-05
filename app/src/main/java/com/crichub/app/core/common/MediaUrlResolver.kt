package com.crichub.app.core.common

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * Resolves, normalizes, and optimizes image URLs for banners, posters, and team logos
 * without ever mutating stored source URLs on read or transient load failures.
 */
object MediaUrlResolver {

    fun normalizeUrl(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return when {
            trimmed.startsWith("http://res.cloudinary.com/", ignoreCase = true) ->
                "https://" + trimmed.removePrefix("http://")
            trimmed.startsWith("http://", ignoreCase = true) && trimmed.contains("cloudinary.com", ignoreCase = true) ->
                "https://" + trimmed.removePrefix("http://")
            else -> trimmed
        }
    }

    fun isLocalUri(raw: String?): Boolean {
        val norm = normalizeUrl(raw) ?: return false
        return norm.startsWith("file://", ignoreCase = true) ||
            norm.startsWith("content://", ignoreCase = true) ||
            norm.startsWith("/")
    }

    fun isCloudinaryUrl(raw: String?): Boolean {
        val norm = normalizeUrl(raw) ?: return false
        return norm.contains("res.cloudinary.com/", ignoreCase = true) &&
            norm.contains("/image/upload/", ignoreCase = true)
    }

    fun resolveBannerDisplayUrl(
        raw: String?,
        widthPx: Int = 900,
        context: Context? = null,
    ): String? {
        val norm = normalizeUrl(raw) ?: return null
        if (!isRenderableLocalOrRemote(norm, context)) return null
        return applyCloudinaryTransform(
            normalizedUrl = norm,
            transform = "w_${widthPx.coerceIn(120, 1600)},c_fill,q_auto,f_auto",
        )
    }

    fun resolveLogoDisplayUrl(
        raw: String?,
        sizePx: Int = 200,
        context: Context? = null,
    ): String? {
        val norm = normalizeUrl(raw) ?: return null
        if (!isRenderableLocalOrRemote(norm, context)) return null
        return applyCloudinaryTransform(
            normalizedUrl = norm,
            transform = "w_${sizePx.coerceIn(64, 512)},h_${sizePx.coerceIn(64, 512)},c_fill,q_auto,f_auto",
        )
    }

    fun resolveFullPreviewUrl(
        raw: String?,
        context: Context? = null,
    ): String? {
        val norm = normalizeUrl(raw) ?: return null
        if (!isRenderableLocalOrRemote(norm, context)) return null
        return applyCloudinaryTransform(
            normalizedUrl = norm,
            transform = "c_limit,w_1440,q_auto,f_auto",
        )
    }

    fun isRenderableLocalOrRemote(
        normalizedOrRaw: String?,
        context: Context? = null,
    ): Boolean {
        val norm = normalizeUrl(normalizedOrRaw) ?: return false
        return when {
            norm.startsWith("https://", ignoreCase = true) ||
                norm.startsWith("http://", ignoreCase = true) -> true
            norm.startsWith("file://", ignoreCase = true) -> {
                val path = runCatching { Uri.parse(norm).path }.getOrNull() ?: norm.removePrefix("file://")
                val file = File(path)
                file.exists() && file.length() > 0L
            }
            norm.startsWith("/") -> {
                val file = File(norm)
                file.exists() && file.length() > 0L
            }
            norm.startsWith("content://", ignoreCase = true) -> {
                if (context == null) return true
                runCatching {
                    context.contentResolver.openFileDescriptor(Uri.parse(norm), "r")?.use { true } ?: false
                }.getOrDefault(false)
            }
            else -> false
        }
    }

    private fun applyCloudinaryTransform(
        normalizedUrl: String,
        transform: String,
    ): String {
        val marker = "/image/upload/"
        val idx = normalizedUrl.indexOf(marker, ignoreCase = true)
        if (idx < 0) return normalizedUrl
        val prefix = normalizedUrl.substring(0, idx + marker.length)
        val suffix = normalizedUrl.substring(idx + marker.length).trimStart('/')
        if (suffix.isBlank()) return normalizedUrl

        val firstSeg = suffix.substringBefore('/')
        val alreadyHasTransform = firstSeg.contains(",") ||
            firstSeg.startsWith("w_") ||
            firstSeg.startsWith("h_") ||
            firstSeg.startsWith("c_") ||
            firstSeg.startsWith("q_") ||
            firstSeg.startsWith("f_")
        if (alreadyHasTransform) return normalizedUrl

        return "$prefix$transform/$suffix"
    }
}
