package com.crichub.app.feature.tournaments.poster

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class PosterVerificationService {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val verificationSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "summary" to Schema.string("Short one-sentence summary of text accuracy on the poster."),
                "checks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "fieldName" to Schema.string("Field key: tournamentName, dates, prizes, entryFee, contactNumbers, or cricketFormat."),
                            "detectedValue" to Schema.string("Exact visible text or value read from the poster image, or NOT_VISIBLE."),
                            "status" to Schema.enumeration(
                                values = listOf("MATCHED", "DISCREPANCY", "NOT_VISIBLE"),
                                description = "Comparison result against the expected tournament value.",
                            ),
                            "note" to Schema.string("Brief explanation of any spelling, Bengali glyph, date, fee, or phone mismatch."),
                        ),
                    ),
                ),
            ),
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                responseMimeType = "application/json"
                responseSchema = verificationSchema
                maxOutputTokens = 4096
            },
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                responseMimeType = "application/json"
                responseSchema = verificationSchema
                maxOutputTokens = 4096
            },
        )
    }

    suspend fun verifyPoster(
        posterBitmap: Bitmap,
        snapshot: TournamentPosterDataSnapshot,
    ): PosterVerificationReport {
        val expectedFields = snapshot.verificationExpectedMap
        if (expectedFields.isEmpty()) {
            return PosterVerificationReport(
                overallStatus = PosterVerificationStatus.NEEDS_REVIEW.name,
                summary = "Please review the poster details visually before sharing.",
                fieldChecks = emptyList(),
            )
        }

        val prompt = buildString {
            appendLine("Carefully read ALL visible Bengali, English, Hindi, and numeric text inside this tournament poster image.")
            appendLine("Compare the visible text against each expected tournament value below.")
            appendLine("Be strict about prize amounts (₹), entry fee vs security deposit, dates, cricket format/overs/ball type, and phone numbers.")
            appendLine("Note: Advisory OCR check—do not fail simply for language translation if the facts match, except keep proper names, dates, phone numbers, and amounts exact.")
            appendLine()
            appendLine("Expected Tournament Values:")
            expectedFields.forEach { (key, value) ->
                appendLine("- $key: $value")
            }
        }

        val scaled = scaleForVision(posterBitmap)

        return try {
            val rawJson = try {
                withTimeout(25_000L) {
                    collectJson(primaryModel, scaled, prompt)
                }
            } catch (e: Exception) {
                if (e is CancellationException && e !is TimeoutCancellationException) throw e
                val shouldFailover = e is TimeoutCancellationException ||
                    e is QuotaExceededException ||
                    e.message?.contains("503") == true ||
                    e.message?.contains("429") == true
                if (!shouldFailover) throw e
                Log.w(TAG, "Primary verification failed, failing over to gemini-3.5-flash-lite", e)
                withTimeout(35_000L) {
                    collectJson(fallbackModel, scaled, prompt)
                }
            }

            parseReport(rawJson, expectedFields)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Advisory verification unavailable", e)
            PosterVerificationReport(
                overallStatus = PosterVerificationStatus.UNAVAILABLE.name,
                summary = "Automated text check was unavailable (${e.localizedMessage ?: "network error"}). Please visually inspect all text before approving.",
                fieldChecks = expectedFields.map { (k, v) ->
                    PosterVerificationFieldCheck(
                        fieldName = k,
                        expectedValue = v,
                        detectedValue = "Unchecked",
                        status = VerificationMatchStatus.NOT_VISIBLE,
                        note = "Verify manually before sharing.",
                    )
                },
            )
        }
    }

    private suspend fun collectJson(
        model: GenerativeModel,
        bitmap: Bitmap,
        prompt: String,
    ): String {
        val sb = StringBuilder()
        model.generateContentStream(
            content {
                image(bitmap)
                text(prompt)
            },
        ).collect { chunk ->
            chunk.text?.let { sb.append(it) }
        }
        return sb.toString().trim()
    }

    private fun parseReport(
        rawJson: String,
        expectedFields: Map<String, String>,
    ): PosterVerificationReport {
        val parsed = runCatching {
            json.decodeFromString<RawVerificationResponse>(rawJson)
        }.getOrElse { err ->
            Log.w(TAG, "Failed to parse verification JSON: $rawJson", err)
            return PosterVerificationReport(
                overallStatus = PosterVerificationStatus.NEEDS_REVIEW.name,
                summary = "Review tournament name, prizes, dates, fee, and contacts visually.",
                fieldChecks = expectedFields.map { (k, v) ->
                    PosterVerificationFieldCheck(
                        fieldName = k,
                        expectedValue = v,
                        detectedValue = "Unparsed",
                        status = VerificationMatchStatus.NOT_VISIBLE,
                    )
                },
            )
        }

        val byField = parsed.checks.associateBy { it.fieldName.trim() }
        val mergedChecks = expectedFields.map { (field, expected) ->
            val match = byField[field]
            val status = when (match?.status?.uppercase()) {
                "MATCHED" -> VerificationMatchStatus.MATCHED
                "DISCREPANCY" -> VerificationMatchStatus.DISCREPANCY
                else -> VerificationMatchStatus.NOT_VISIBLE
            }
            PosterVerificationFieldCheck(
                fieldName = field,
                expectedValue = expected,
                detectedValue = match?.detectedValue?.ifBlank { "Not detected" } ?: "Not detected",
                status = status,
                note = match?.note.orEmpty(),
            )
        }
        val anyMismatch = mergedChecks.any { it.status == VerificationMatchStatus.DISCREPANCY }
        val allMatched = mergedChecks.isNotEmpty() && mergedChecks.all { it.status == VerificationMatchStatus.MATCHED }
        val overall = when {
            anyMismatch -> PosterVerificationStatus.NEEDS_REVIEW
            allMatched -> PosterVerificationStatus.VERIFIED_MATCH
            else -> PosterVerificationStatus.NEEDS_REVIEW
        }
        val summary = parsed.summary.ifBlank {
            if (anyMismatch) "Some text on the poster may differ from tournament data. Review highlighted fields."
            else if (allMatched) "All checked details appear aligned. Organizer approval still required."
            else "Some fields were not clearly read. Verify manually before sharing."
        }
        return PosterVerificationReport(
            overallStatus = overall.name,
            summary = summary,
            fieldChecks = mergedChecks,
        )
    }

    private fun scaleForVision(bitmap: Bitmap, maxDim: Int = 1280): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    @Serializable
    private data class RawVerificationResponse(
        val summary: String = "",
        val checks: List<RawCheckItem> = emptyList(),
    )

    @Serializable
    private data class RawCheckItem(
        val fieldName: String = "",
        val detectedValue: String = "",
        val status: String = "NOT_VISIBLE",
        val note: String = "",
    )

    companion object {
        private const val TAG = "PosterVerificationSvc"
    }
}
