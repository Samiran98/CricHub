package com.crichub.app.feature.tournaments.poster

import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFinancialSummary
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentLocationConfig
import com.crichub.app.domain.scoring.TournamentOrganizerConfig
import com.crichub.app.domain.scoring.TournamentPrizeConfig
import com.crichub.app.domain.scoring.TournamentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TournamentPosterPromptBuilderTest {

    private fun sampleOverview(
        entryFeeInr: Int = 3000,
        winnerCashInr: Int = 20000,
        runnerUpCashInr: Int = 10000,
        publicShowPhone: Boolean = true,
        publicShowWhatsapp: Boolean = true,
        visibility: String = "PUBLIC",
        isDraft: Boolean = false,
    ): TournamentOverview {
        val entity = TournamentEntity(
            id = "tourn_kolkata_cup_2026",
            name = "Kolkata Premier Night Cup 2026",
            format = "KNOCKOUT",
            ballType = "TENNIS_HARD",
            oversPerMatch = 8,
            cityRegion = "Kolkata",
            venue = "Salt Lake Stadium Ground",
            startDateLabel = "15 Jan 2026",
            endDateLabel = "18 Jan 2026",
            entryFeeInr = entryFeeInr,
            prizePoolInr = winnerCashInr + runnerUpCashInr,
            bannerUrl = null,
            status = "REGISTRATION_OPEN",
            visibility = visibility,
            rulesSummary = "Strict 8 overs per match. 2 powerplay overs.",
            teamsJson = "[\"Salt Lake Warriors\", \"Dum Dum Strikers\"]",
            fixturesJson = "[]",
            expensesJson = "[]",
            category = "CLUB",
            isDraft = isDraft,
            playingFormat = "SHORT_TO_LONG",
            creatorName = "Bengal Cricket Club",
        )
        val config = TournamentExtendedConfig(
            category = TournamentCategory.CLUB,
            maxTeams = 16,
            playersPerTeam = 11,
            advanceRequired = true,
            requiredAdvanceInr = 1000,
            registrationDeadlineLabel = "12 Jan 2026",
            location = TournamentLocationConfig(
                venueName = "Salt Lake Stadium Ground",
                city = "Kolkata",
                district = "North 24 Parganas",
                state = "West Bengal",
            ),
            prizes = TournamentPrizeConfig(
                winnerCashInr = winnerCashInr,
                winnerTrophy = true,
                winnerExtraLabel = "Champions Jersey Set",
                runnerUpCashInr = runnerUpCashInr,
                runnerUpTrophy = true,
                runnerUpExtraLabel = "Silver Shields",
            ),
            organizer = TournamentOrganizerConfig(
                contactName = "Sourav Sen",
                organizationName = "Bengal Cricket Club",
                primaryMobile = "9876543210",
                secondaryMobile = "9123456780",
                whatsappNumber = "9876543210",
                publicShowName = true,
                publicShowPhone = publicShowPhone,
                publicShowWhatsapp = publicShowWhatsapp,
            ),
            playingFormat = PlayingFormat.SHORT_TO_LONG,
            playingConditions = PlayingConditions(
                format = PlayingFormat.SHORT_TO_LONG,
                pitchLengthYards = 16,
                bowlingDeliveryStyle = "Standing delivery",
            ),
        )
        return TournamentOverview(
            entity = entity,
            format = TournamentFormat.KNOCKOUT,
            ballType = BallType.TENNIS_HARD,
            status = TournamentStatus.REGISTRATION_OPEN,
            category = TournamentCategory.CLUB,
            teams = listOf("Salt Lake Warriors", "Dum Dum Strikers"),
            fixtures = emptyList(),
            expenses = emptyList(),
            config = config,
            registrations = emptyList(),
            transactions = emptyList(),
            financialSummary = TournamentFinancialSummary(
                expectedEntryFeesInr = 48000,
                totalCollectedInr = 10000,
                advancePortionInr = 10000,
                totalWaivedInr = 0,
                totalRefundedInr = 0,
                outstandingEntryFeesInr = 38000,
                sponsorshipAndIncomeInr = 15000,
                totalExpensesInr = 5000,
                plannedExpensesInr = 10000,
                prizePayoutsInr = 0,
                availableCashBalanceInr = 20000,
                projectedSurplusDeficitInr = 10000,
                teamBreakdowns = emptyList(),
            ),
            playingFormat = PlayingFormat.SHORT_TO_LONG,
            playingConditions = config.playingConditions,
        )
    }

    @Test
    fun `snapshot separates entry fee from refundable security deposit clearly`() {
        val overview = sampleOverview(entryFeeInr = 3500)
        val extra = PosterExtraDetails(
            refundableSecurityDepositInr = 1000,
            seasonEdition = "Season 3",
            semifinalistPrize = "₹2,000 + Tracksuits",
        )
        val snapshot = TournamentPosterPromptBuilder.extractPosterDataSnapshot(overview, extra)

        assertEquals("₹3,500", snapshot.entryFeeLabel)
        assertEquals("₹1,000 (Refundable Security Deposit)", snapshot.refundableDepositLabel)
        assertEquals("₹1,000", snapshot.advanceBookingLabel)
        assertEquals("Season 3", snapshot.seasonEdition)
        assertEquals("₹2,000 + Tracksuits", snapshot.semifinalistPrizeLabel)
    }

    @Test
    fun `snapshot respects public contact visibility settings strictly`() {
        val hiddenContactsOverview = sampleOverview(publicShowPhone = false, publicShowWhatsapp = false)
        val snapshotHidden = TournamentPosterPromptBuilder.extractPosterDataSnapshot(hiddenContactsOverview)
        assertTrue(snapshotHidden.approvedContacts.isEmpty())

        val visibleContactsOverview = sampleOverview(publicShowPhone = true, publicShowWhatsapp = true)
        val snapshotVisible = TournamentPosterPromptBuilder.extractPosterDataSnapshot(visibleContactsOverview)
        assertFalse(snapshotVisible.approvedContacts.isEmpty())
        assertTrue(snapshotVisible.approvedContacts.any { it.contains("9876543210") })
    }

    @Test
    fun `prompt builder includes anti-copying directive when reference image is present`() {
        val snapshot = TournamentPosterPromptBuilder.extractPosterDataSnapshot(sampleOverview())
        val promptWithRef = TournamentPosterPromptBuilder.buildGenerationPrompt(
            snapshot = snapshot,
            language = PosterLanguage.MIXED_BN_EN,
            designStyle = PosterDesignStyle.SURPRISE_ME,
            sizeOption = PosterSizeOption.PORTRAIT_3_4,
            customDesignNote = "",
            hasReferencePoster = true,
            hasClubLogo = false,
        )
        assertTrue(promptWithRef.contains("REFERENCE POSTER INSTRUCTION (STYLE ONLY)"))
        assertTrue(promptWithRef.contains("STRICTLY DO NOT copy any tournament name"))

        val promptWithoutRef = TournamentPosterPromptBuilder.buildGenerationPrompt(
            snapshot = snapshot,
            language = PosterLanguage.MIXED_BN_EN,
            designStyle = PosterDesignStyle.SURPRISE_ME,
            sizeOption = PosterSizeOption.PORTRAIT_3_4,
            customDesignNote = "",
            hasReferencePoster = false,
            hasClubLogo = false,
        )
        assertFalse(promptWithoutRef.contains("REFERENCE POSTER INSTRUCTION (STYLE ONLY)"))
    }

    @Test
    fun `prompt builder supports all languages and forbids drawing QR codes`() {
        val snapshot = TournamentPosterPromptBuilder.extractPosterDataSnapshot(sampleOverview())

        for (lang in PosterLanguage.entries) {
            val prompt = TournamentPosterPromptBuilder.buildGenerationPrompt(
                snapshot = snapshot,
                language = lang,
                designStyle = PosterDesignStyle.CLASSIC_CHAMPIONSHIP,
                sizeOption = PosterSizeOption.WHATSAPP_STATUS_9_16,
                customDesignNote = "",
                hasReferencePoster = false,
                hasClubLogo = true,
            )
            assertTrue(prompt.contains("Do NOT draw any QR code"))
            assertTrue(prompt.contains(snapshot.tournamentName))
            when (lang) {
                PosterLanguage.BENGALI -> assertTrue(prompt.contains("বাংলা"))
                PosterLanguage.ENGLISH -> assertTrue(prompt.contains("English"))
                PosterLanguage.HINDI -> assertTrue(prompt.contains("हिन्दी"))
                PosterLanguage.MIXED_BN_EN -> assertTrue(prompt.contains("বাংলা") && prompt.contains("English"))
            }
        }
    }

    @Test
    fun `fix with ai prompt preserves verified facts and applies organizer instructions`() {
        val snapshot = TournamentPosterPromptBuilder.extractPosterDataSnapshot(sampleOverview())
        val fixPrompt = TournamentPosterPromptBuilder.buildFixWithAiPrompt(
            snapshot = snapshot,
            language = PosterLanguage.BENGALI,
            correctionInstructions = "Correct spelling of Kolkata Premier Night Cup in Bengali script",
        )
        assertTrue(fixPrompt.contains("Correct spelling of Kolkata Premier Night Cup in Bengali script"))
        assertTrue(fixPrompt.contains(snapshot.tournamentName))
        assertTrue(fixPrompt.contains("Winner Prize: ₹20,000 + Trophy + Champions Jersey Set"))
    }

    @Test
    fun `revision hash is deterministic and changes upon tournament updates`() {
        val overview1 = sampleOverview(entryFeeInr = 2000)
        val snapshot1 = TournamentPosterPromptBuilder.extractPosterDataSnapshot(overview1)
        val rev1 = TournamentPosterPromptBuilder.computeTournamentDataRevision(snapshot1)

        val snapshot1Repeat = TournamentPosterPromptBuilder.extractPosterDataSnapshot(overview1)
        val rev1Repeat = TournamentPosterPromptBuilder.computeTournamentDataRevision(snapshot1Repeat)
        assertEquals(rev1, rev1Repeat)

        val overview2 = sampleOverview(entryFeeInr = 4500)
        val snapshot2 = TournamentPosterPromptBuilder.extractPosterDataSnapshot(overview2)
        val rev2 = TournamentPosterPromptBuilder.computeTournamentDataRevision(snapshot2)
        assertNotEquals(rev1, rev2)
    }

    @Test
    fun `quota snapshot enforces limits strictly`() {
        val quotaFresh = PosterQuotaSnapshot(
            generationsUsed = 0,
            regenerationsUsed = 0,
            dailyGenerationsUsed = 0,
        )
        assertTrue(quotaFresh.canGenerate(isRegeneration = false))
        assertTrue(quotaFresh.canGenerate(isRegeneration = true))
        assertEquals(1, quotaFresh.freeGenerationsRemaining)
        assertEquals(1, quotaFresh.freeRegenerationsRemaining)
        assertEquals(5, quotaFresh.dailyRemaining)

        val quotaGenUsed = quotaFresh.copy(generationsUsed = 1)
        assertFalse(quotaGenUsed.canGenerate(isRegeneration = false))
        assertTrue(quotaGenUsed.canGenerate(isRegeneration = true))

        val quotaDailyExhausted = quotaFresh.copy(dailyGenerationsUsed = 5)
        assertFalse(quotaDailyExhausted.canGenerate(isRegeneration = false))
        assertFalse(quotaDailyExhausted.canGenerate(isRegeneration = true))
        assertNotNull(quotaDailyExhausted.exhaustedReason(isRegeneration = false))
    }

    @Test
    fun `working public URL resolution allows scannable QR only for real URLs`() {
        val publicOverview = sampleOverview(visibility = "PUBLIC", isDraft = false)
        val resolvedDefault = PosterCompositor.resolveWorkingPublicUrl(publicOverview, "")
        assertEquals("crichub://tournament/tourn_kolkata_cup_2026", resolvedDefault)

        val resolvedCustom = PosterCompositor.resolveWorkingPublicUrl(publicOverview, "https://crichub.app/t/kolkata26")
        assertEquals("https://crichub.app/t/kolkata26", resolvedCustom)

        val draftOverview = sampleOverview(visibility = "PUBLIC", isDraft = true)
        val resolvedDraft = PosterCompositor.resolveWorkingPublicUrl(draftOverview, "")
        assertNull(resolvedDraft)

        val privateOverview = sampleOverview(visibility = "PRIVATE", isDraft = false)
        val resolvedPrivate = PosterCompositor.resolveWorkingPublicUrl(privateOverview, "")
        assertNull(resolvedPrivate)
    }
}
