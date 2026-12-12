package com.crichub.app.feature.tournaments.poster

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.crichub.app.core.common.QrCodeGenerator
import com.crichub.app.core.sync.TournamentOverview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object PosterCompositor {

    fun resolveWorkingPublicUrl(
        overview: TournamentOverview,
        customPublicUrl: String,
    ): String? {
        val custom = customPublicUrl.trim()
        if (custom.startsWith("https://", ignoreCase = true) ||
            custom.startsWith("http://", ignoreCase = true) ||
            custom.startsWith("crichub://", ignoreCase = true)
        ) {
            return custom
        }
        val entity = overview.entity
        if (entity.visibility.equals("PUBLIC", ignoreCase = true) &&
            !entity.isDraft &&
            !overview.config.archived &&
            !overview.config.cancelled
        ) {
            return "crichub://tournament/${entity.id}"
        }
        return null
    }

    /**
     * Applies non-destructive programmatic elements onto a copy of the AI-generated artwork:
     * - Optional exact verified text footer strip (if AI text had inaccuracies)
     * - Subtle CricHub brand pill
     * - Real scannable QR code ONLY when a working tournament URL exists
     */
    fun composePoster(
        sourceBitmap: Bitmap,
        snapshot: TournamentPosterDataSnapshot,
        extra: PosterExtraDetails,
        workingPublicUrl: String?,
    ): Bitmap {
        val out = sourceBitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val w = out.width.toFloat()
        val h = out.height.toFloat()
        val pad = (w * 0.032f).coerceAtLeast(18f)

        val includeQr = extra.addQrCode && !workingPublicUrl.isNullOrBlank()
        val qrSize = if (includeQr) (w * 0.145f).toInt().coerceIn(96, 170) else 0

        if (extra.useProgrammaticInfoStrip) {
            val stripTop = (h * 0.72f).coerceAtMost(h - (qrSize + pad * 2.4f).coerceAtLeast(h * 0.22f))
            val stripRect = RectF(pad * 0.6f, stripTop, w - pad * 0.6f, h - pad * 0.6f)
            val stripBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(232, 11, 24, 18)
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 245, 158, 11)
                style = Paint.Style.STROKE
                strokeWidth = (w * 0.004f).coerceAtLeast(2f)
            }
            canvas.drawRoundRect(stripRect, pad * 0.75f, pad * 0.75f, stripBg)
            canvas.drawRoundRect(stripRect, pad * 0.75f, pad * 0.75f, borderPaint)

            val availableTextWidth = ((stripRect.width() - pad * 1.4f) - if (includeQr) qrSize + pad else 0f)
                .toInt().coerceAtLeast(120)
            val titleSize = (w * 0.036f).coerceIn(22f, 44f)
            val detailSize = (w * 0.024f).coerceIn(15f, 30f)

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FBBF24")
                textSize = titleSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = detailSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val titleLayout = StaticLayout.Builder
                .obtain(snapshot.tournamentName, 0, snapshot.tournamentName.length, titlePaint, availableTextWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(2)
                .build()

            val factLines = buildList {
                val formatParts = listOf(snapshot.oversLabel, snapshot.ballTypeLabel, snapshot.tournamentStructure)
                    .filter { it.isNotBlank() }
                if (formatParts.isNotEmpty()) add(formatParts.joinToString(" • "))
                if (snapshot.datesAndScheduleLabel.isNotBlank()) add("Date: ${snapshot.datesAndScheduleLabel}")
                if (snapshot.venueAndLocationLabel.isNotBlank()) add("Ground: ${snapshot.venueAndLocationLabel}")
                val prizeParts = buildList {
                    if (snapshot.winnerPrizeLabel.isNotBlank()) add("1st: ${snapshot.winnerPrizeLabel}")
                    if (snapshot.runnerUpPrizeLabel.isNotBlank()) add("2nd: ${snapshot.runnerUpPrizeLabel}")
                }
                if (prizeParts.isNotEmpty()) add(prizeParts.joinToString(" | "))
                val feeParts = buildList {
                    if (snapshot.entryFeeLabel.isNotBlank()) add("Entry: ${snapshot.entryFeeLabel}")
                    if (snapshot.advanceBookingLabel.isNotBlank()) add("Adv: ${snapshot.advanceBookingLabel}")
                    if (snapshot.refundableDepositLabel.isNotBlank()) add("Refundable Deposit: ${snapshot.refundableDepositLabel}")
                }
                if (feeParts.isNotEmpty()) add(feeParts.joinToString(" | "))
                if (snapshot.approvedContacts.isNotEmpty()) add(snapshot.approvedContacts.joinToString(" • "))
            }.joinToString("\n")

            val bodyLayout = StaticLayout.Builder
                .obtain(factLines, 0, factLines.length, bodyPaint, availableTextWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.08f)
                .setMaxLines(6)
                .build()

            canvas.save()
            canvas.translate(stripRect.left + pad * 0.7f, stripRect.top + pad * 0.55f)
            titleLayout.draw(canvas)
            canvas.translate(0f, titleLayout.height + pad * 0.25f)
            bodyLayout.draw(canvas)
            canvas.restore()

            if (includeQr && workingPublicUrl != null) {
                drawQrBadge(
                    canvas = canvas,
                    url = workingPublicUrl,
                    qrSize = qrSize,
                    left = stripRect.right - qrSize - pad * 0.65f,
                    top = stripRect.centerY() - qrSize / 2f,
                    pad = pad * 0.25f,
                )
            }
        } else if (includeQr && workingPublicUrl != null) {
            drawQrBadge(
                canvas = canvas,
                url = workingPublicUrl,
                qrSize = qrSize,
                left = w - qrSize - pad,
                top = h - qrSize - pad,
                pad = pad * 0.25f,
            )
        }

        if (extra.addCricHubBadge) {
            drawCricHubBadge(canvas, w, h, pad, extra.useProgrammaticInfoStrip, includeQr)
        }

        return out
    }

    private fun drawQrBadge(
        canvas: Canvas,
        url: String,
        qrSize: Int,
        left: Float,
        top: Float,
        pad: Float,
    ) {
        val box = RectF(left - pad, top - pad, left + qrSize + pad, top + qrSize + pad * 1.9f)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(245, 255, 255, 255) }
        canvas.drawRoundRect(box, 14f, 14f, bg)
        val qrBitmap = QrCodeGenerator.toBitmap(
            text = url,
            pixelSize = qrSize,
            quietZoneModules = 2,
            darkColor = Color.parseColor("#0D3B26"),
            lightColor = Color.WHITE,
        )
        canvas.drawBitmap(qrBitmap, left, top, null)
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D3B26")
            textSize = (qrSize * 0.13f).coerceIn(12f, 20f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("SCAN IN CRICHUB", box.centerX(), box.bottom - pad * 0.45f, labelPaint)
    }

    private fun drawCricHubBadge(
        canvas: Canvas,
        width: Float,
        height: Float,
        pad: Float,
        hasBottomStrip: Boolean,
        hasBottomQr: Boolean,
    ) {
        val text = "CricHub"
        val textSize = (width * 0.026f).coerceIn(16f, 28f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.textSize = textSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textW = paint.measureText(text)
        val pillW = textW + pad * 1.1f
        val pillH = textSize * 1.75f
        val left = pad * 0.75f
        val top = if (hasBottomStrip) {
            pad * 0.75f
        } else if (hasBottomQr) {
            height - pillH - pad * 0.9f
        } else {
            height - pillH - pad * 0.9f
        }
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(175, 13, 92, 59) }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(160, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val rect = RectF(left, top, left + pillW, top + pillH)
        canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, bg)
        canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, stroke)
        val baseline = rect.centerY() - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(text, rect.left + (pillW - textW) / 2f, baseline, paint)
    }

    suspend fun writeSharePngToCache(
        context: Context,
        bitmap: Bitmap,
        posterId: String,
    ): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val safe = posterId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40)
        val file = File(dir, "crichub_poster_$safe.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun savePosterToDeviceGallery(
        context: Context,
        bitmap: Bitmap,
        tournamentName: String,
        posterId: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = tournamentName.replace(Regex("[^A-Za-z0-9_-]+"), "_")
                .trim('_').ifBlank { "CricHub_Tournament" }.take(32)
            val fileName = "${safeName}_poster_${posterId.take(8)}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/CricHub")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Unable to create gallery entry")
            resolver.openOutputStream(itemUri)?.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IllegalStateException("Unable to encode poster PNG")
                }
            } ?: throw IllegalStateException("Unable to write to gallery")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
            }
            "Saved to Pictures/CricHub/$fileName"
        }
    }

    fun createLocalTemplateBitmap(
        snapshot: TournamentPosterDataSnapshot,
        sizeOption: PosterSizeOption,
    ): Bitmap {
        val (w, h) = when (sizeOption) {
            PosterSizeOption.PORTRAIT_3_4 -> 1080 to 1440
            PosterSizeOption.WHATSAPP_STATUS_9_16 -> 1080 to 1920
            PosterSizeOption.SQUARE_1_1 -> 1080 to 1080
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(Color.parseColor("#0C2419"), Color.parseColor("#06150E"), Color.parseColor("#0F3826")),
                floatArrayOf(0f, 0.6f, 1f),
                android.graphics.Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1DF598")
            alpha = 25
            style = Paint.Style.STROKE
            strokeWidth = (w * 0.008f).coerceAtLeast(4f)
        }
        canvas.drawCircle(w * 0.5f, h * 0.32f, w * 0.38f, accentPaint)

        val goldRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B")
            alpha = 30
            style = Paint.Style.STROKE
            strokeWidth = (w * 0.005f).coerceAtLeast(3f)
        }
        canvas.drawCircle(w * 0.5f, h * 0.32f, w * 0.44f, goldRingPaint)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (w * 0.055f).coerceIn(36f, 68f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val titleY = (h * 0.14f).coerceAtLeast(90f)
        canvas.drawText(snapshot.tournamentName.take(36), w * 0.5f, titleY, titlePaint)

        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FBBF24")
            textSize = (w * 0.034f).coerceIn(22f, 40f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val catText = listOf(snapshot.oversLabel, snapshot.ballTypeLabel, snapshot.tournamentStructure)
            .filter { it.isNotBlank() }.joinToString(" • ")
        if (catText.isNotBlank()) {
            canvas.drawText(catText, w * 0.5f, titleY + (w * 0.06f), subPaint)
        }

        return bmp
    }
}
