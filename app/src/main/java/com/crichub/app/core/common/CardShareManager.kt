package com.crichub.app.core.common

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.crichub.app.domain.scoring.MatchScoreState
import com.crichub.app.domain.scoring.PlayerCareerStats
import com.crichub.app.domain.scoring.PlayerProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class ScorecardAspect {
    SQUARE,
    PORTRAIT,
}

object CardShareManager {

    suspend fun renderAndShareMatchScorecard(
        context: Context,
        matchState: MatchScoreState,
        aspect: ScorecardAspect,
    ): Uri = withContext(Dispatchers.IO) {
        val bitmap = renderMatchScorecardBitmap(matchState, aspect)
        val file = saveBitmapToCache(context, bitmap, "crichub_scorecard_${aspect.name.lowercase()}.png")
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun renderAndSharePlayerCard(
        context: Context,
        profile: PlayerProfile,
        stats: PlayerCareerStats,
    ): Uri = withContext(Dispatchers.IO) {
        val bitmap = renderPlayerIdentityCardBitmap(profile, stats)
        val safeCode = profile.publicPlayerId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = saveBitmapToCache(context, bitmap, "crichub_player_$safeCode.png")
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun launchImageShare(context: Context, uri: Uri, captionText: String, preferWhatsApp: Boolean = false) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, captionText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        if (preferWhatsApp) {
            val waIntent = Intent(sendIntent).apply {
                setPackage("com.whatsapp")
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            val canResolve = runCatching { waIntent.resolveActivity(context.packageManager) != null }.getOrDefault(false)
            if (canResolve) {
                val started = runCatching {
                    context.startActivity(waIntent)
                    true
                }.getOrDefault(false)
                if (started) return
            }
        }

        // Fall back to system share sheet
        runCatching {
            val chooser = Intent.createChooser(sendIntent, "Share via").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun launchTextShare(context: Context, text: String, preferWhatsApp: Boolean = false, phoneForWhatsApp: String? = null) {
        if (preferWhatsApp && !phoneForWhatsApp.isNullOrBlank()) {
            val digits = phoneForWhatsApp.filter { it.isDigit() }
            val normalizedPhone = if (digits.length == 10) "91$digits" else digits
            if (normalizedPhone.length >= 10) {
                val waUri = Uri.parse("https://wa.me/$normalizedPhone?text=${Uri.encode(text)}")
                val waIntent = Intent(Intent.ACTION_VIEW, waUri).apply {
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                val started = runCatching {
                    context.startActivity(waIntent)
                    true
                }.getOrDefault(false)
                if (started) return
            }
        }

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }

        if (preferWhatsApp) {
            val waIntent = Intent(sendIntent).apply {
                setPackage("com.whatsapp")
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            val canResolve = runCatching { waIntent.resolveActivity(context.packageManager) != null }.getOrDefault(false)
            if (canResolve) {
                val started = runCatching {
                    context.startActivity(waIntent)
                    true
                }.getOrDefault(false)
                if (started) return
            }
        }

        // Fall back to system share sheet
        runCatching {
            val chooser = Intent.createChooser(sendIntent, "Share via").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    private fun saveBitmapToCache(context: Context, bitmap: Bitmap, fileName: String): File {
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return file
    }

    fun renderMatchScorecardBitmap(state: MatchScoreState, aspect: ScorecardAspect): Bitmap {
        val width = 1080
        val height = if (aspect == ScorecardAspect.SQUARE) 1080 else 1600
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Emerald gradient backdrop
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(Color.parseColor("#072F1F"), Color.parseColor("#0D5C3B"), Color.parseColor("#083322")),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B8E3CC")
            textSize = 28f
        }
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Brand bar
        canvas.drawText("CRICHUB MATCH SCORECARD", 64f, 84f, goldPaint)
        canvas.drawText(state.setup.title.take(36), 64f, 142f, titlePaint)
        val meta = buildString {
            append("${state.setup.overs} Overs • ${state.setup.ballType.displayName}")
            if (state.setup.venue.isNotBlank()) append(" • ${state.setup.venue.take(28)}")
        }
        canvas.drawText(meta, 64f, 186f, subtitlePaint)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFFFF")
        }
        val darkText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#101815")
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val scoreBigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D5C3B")
            textSize = 54f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3B4B43")
            textSize = 26f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 24f
        }

        var y = 230f

        // Innings 1 Card
        val inn1 = state.innings1
        val innCardHeight = if (aspect == ScorecardAspect.SQUARE) 265f else 390f
        canvas.drawRoundRect(RectF(56f, y, width - 56f, y + innCardHeight), 28f, 28f, cardPaint)
        canvas.drawText(inn1.battingTeamName.take(22), 90f, y + 60f, darkText)
        canvas.drawText("${inn1.totalRuns}/${inn1.wickets}", 90f, y + 124f, scoreBigPaint)
        canvas.drawText("(${inn1.oversFormatted} / ${state.setup.overs} ov • CRR ${"%.2f".format(inn1.currentRunRate)})", 310f, y + 118f, mutedPaint)

        val topBat1 = inn1.batters.sortedByDescending { it.runs }.take(if (aspect == ScorecardAspect.SQUARE) 2 else 4)
        var rowY = y + 174f
        topBat1.forEach { b ->
            canvas.drawText("${b.name.take(20)}: ${b.runs} (${b.ballsFaced})", 90f, rowY, bodyPaint)
            rowY += 40f
        }
        val topBowl1 = inn1.bowlers.sortedWith(compareByDescending<com.crichub.app.domain.scoring.BowlerStat> { it.wickets }.thenBy { it.runsConceded })
            .take(if (aspect == ScorecardAspect.SQUARE) 2 else 4)
        var bRowY = y + 174f
        topBowl1.forEach { bw ->
            canvas.drawText("${bw.name.take(18)}: ${bw.wickets}/${bw.runsConceded} (${bw.oversFormatted})", 560f, bRowY, bodyPaint)
            bRowY += 40f
        }

        y += innCardHeight + 28f

        // Innings 2 Card (if started)
        val inn2 = state.innings2
        if (inn2 != null) {
            canvas.drawRoundRect(RectF(56f, y, width - 56f, y + innCardHeight), 28f, 28f, cardPaint)
            canvas.drawText(inn2.battingTeamName.take(22), 90f, y + 60f, darkText)
            canvas.drawText("${inn2.totalRuns}/${inn2.wickets}", 90f, y + 124f, scoreBigPaint)
            canvas.drawText("(${inn2.oversFormatted} / ${state.setup.overs} ov • CRR ${"%.2f".format(inn2.currentRunRate)})", 310f, y + 118f, mutedPaint)

            val topBat2 = inn2.batters.sortedByDescending { it.runs }.take(if (aspect == ScorecardAspect.SQUARE) 2 else 4)
            var row2Y = y + 174f
            topBat2.forEach { b ->
                canvas.drawText("${b.name.take(20)}: ${b.runs} (${b.ballsFaced})", 90f, row2Y, bodyPaint)
                row2Y += 40f
            }
            val topBowl2 = inn2.bowlers.sortedWith(compareByDescending<com.crichub.app.domain.scoring.BowlerStat> { it.wickets }.thenBy { it.runsConceded })
                .take(if (aspect == ScorecardAspect.SQUARE) 2 else 4)
            var bRow2Y = y + 174f
            topBowl2.forEach { bw ->
                canvas.drawText("${bw.name.take(18)}: ${bw.wickets}/${bw.runsConceded} (${bw.oversFormatted})", 560f, bRow2Y, bodyPaint)
                bRow2Y += 40f
            }
            y += innCardHeight + 28f
        }

        // Result Banner
        val resultText = state.resultSummary?.resultText
            ?: if (state.targetRuns > 0 && state.runsNeeded > 0) "${state.activeInnings.battingTeamName} need ${state.runsNeeded} runs in ${state.ballsRemaining} balls"
            else "Match ${state.status.name.lowercase().replaceFirstChar { it.uppercase() }}"

        val resultBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B")
        }
        canvas.drawRoundRect(RectF(56f, y, width - 56f, y + 110f), 22f, 22f, resultBg)
        val resultPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#101815")
            textSize = 33f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(resultText.take(44), 86f, y + 66f, resultPaint)

        val pom = state.activePlayerOfMatch
        if (!pom.isNullOrBlank()) {
            canvas.drawText("Player of the Match: $pom", 64f, height - 92f, goldPaint)
        }
        canvas.drawText("CricHub • Every ground. Every game.", 64f, height - 42f, subtitlePaint)
        return bitmap
    }

    fun renderPlayerIdentityCardBitmap(
        profile: PlayerProfile,
        stats: PlayerCareerStats,
    ): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(Color.parseColor("#08261B"), Color.parseColor("#103325"), Color.parseColor("#0D5C3B")),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4B86A")
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        canvas.drawRoundRect(RectF(36f, 36f, width - 36f, height - 36f), 36f, 36f, borderPaint)

        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4B86A")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 58f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B8E3CC")
            textSize = 30f
        }
        val monoGoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FBBF24")
            textSize = 38f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        canvas.drawText("CRICHUB PLAYER IDENTITY CARD", 80f, 120f, goldPaint)
        canvas.drawText(profile.fullName.take(24), 80f, 196f, namePaint)
        val nickLoc = buildString {
            profile.nickname?.takeIf { it.isNotBlank() }?.let { append("\"$it\" • ") }
            append(profile.playingRole.label)
            profile.city?.takeIf { it.isNotBlank() }?.let { append(" • $it") }
        }
        canvas.drawText(nickLoc.take(44), 80f, 248f, subPaint)
        canvas.drawText(profile.publicPlayerId, 80f, 312f, monoGoldPaint)

        // White stats + QR card container
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        }
        canvas.drawRoundRect(RectF(72f, 368f, width - 72f, 1200f), 32f, 32f, cardPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5B6B65")
            textSize = 26f
        }
        val statValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#103325")
            textSize = 52f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val sectionTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0D7A4D")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        canvas.drawText("CAREER HIGHLIGHTS", 120f, 438f, sectionTitle)
        val colX = listOf(120f, 420f, 720f)
        val row1Stats = listOf(
            "MATCHES" to "${stats.completedMatchesPlayed}",
            "RUNS" to "${stats.totalRuns}",
            "WICKETS" to "${stats.wicketsTaken}",
        )
        row1Stats.forEachIndexed { idx, (label, value) ->
            canvas.drawText(label, colX[idx], 500f, labelPaint)
            canvas.drawText(value, colX[idx], 562f, statValPaint)
        }

        val row2Stats = listOf(
            "HIGHEST" to "${stats.highestScore}",
            "STRIKE RATE" to "%.1f".format(stats.strikeRate),
            "BEST BOWL" to stats.bestBowlingFormatted,
        )
        row2Stats.forEachIndexed { idx, (label, value) ->
            canvas.drawText(label, colX[idx], 648f, labelPaint)
            canvas.drawText(value, colX[idx], 710f, statValPaint)
        }

        // QR Code section
        val qrSize = 360
        val qrBitmap = QrCodeGenerator.toBitmap(
            text = "crichub://player/${profile.publicPlayerId}",
            pixelSize = qrSize,
            quietZoneModules = 3,
            darkColor = Color.parseColor("#103325"),
            lightColor = Color.parseColor("#F7F9F8"),
        )
        val qrLeft = (width - qrSize) / 2f
        val qrTop = 768f
        canvas.drawBitmap(qrBitmap, qrLeft, qrTop, null)

        val scanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5B6B65")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("crichub://player/${profile.publicPlayerId}", width / 2f, qrTop + qrSize + 36f, scanPaint)
        canvas.drawText("CricHub • Every ground. Every game.", 80f, 1272f, subPaint)
        return bitmap
    }
}

