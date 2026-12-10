package com.crichub.app.feature.tournaments.poster

import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.TransactionKind
import com.crichub.app.domain.scoring.formatInr
import java.security.MessageDigest

data class TournamentPosterDataSnapshot(
    val tournamentId: String,
    val tournamentName: String,
    val organizerOrClubName: String,
    val seasonEdition: String,
    val categoryLabel: String,
    val tournamentStructure: String,
    val playingActionFormat: String,
    val ballTypeLabel: String,
    val oversLabel: String,
    val teamsLabel: String,
    val datesAndScheduleLabel: String,
    val venueAndLocationLabel: String,
    val entryFeeLabel: String,
    val advanceBookingLabel: String,
    val refundableDepositLabel: String,
    val winnerPrizeLabel: String,
    val runnerUpPrizeLabel: String,
    val semifinalistPrizeLabel: String,
    val individualAwardsLabel: String,
    val approvedContacts: List<String>,
    val importantRules: List<String>,
    val sponsorInfo: String,
    val verificationExpectedMap: Map<String, String>,
)

object TournamentPosterPromptBuilder {

    fun extractPosterDataSnapshot(
        overview: TournamentOverview,
        extra: PosterExtraDetails = PosterExtraDetails(),
    ): TournamentPosterDataSnapshot {
        val entity = overview.entity
        val cfg = overview.config
        val org = cfg.organizer
        val prizes = cfg.prizes
        val loc = cfg.location

        val clubOrOrg = org.organizationName.trim()
            .ifBlank { entity.creatorName.trim() }
            .ifBlank { if (org.publicShowName) org.contactName.trim() else "" }

        val playingAction = when (overview.playingFormat) {
            PlayingFormat.NOT_SPECIFIED -> ""
            PlayingFormat.CUSTOM -> overview.playingConditions.displayFormatLabel
            else -> overview.playingConditions.displaySummary
        }

        val grounds = loc.allGrounds.ifEmpty {
            listOf(entity.venue.trim()).filter { it.isNotBlank() }
        }
        val locationParts = buildList {
            if (grounds.isNotEmpty()) add(grounds.joinToString(" & "))
            val region = loc.shortPlaceLabel.ifBlank { entity.cityRegion.trim() }
            if (region.isNotBlank() && grounds.none { it.contains(region, ignoreCase = true) }) {
                add(region)
            }
        }

        val datesParts = buildList {
            if (entity.startDateLabel.isNotBlank()) {
                val range = if (entity.endDateLabel.isNotBlank() && entity.endDateLabel != entity.startDateLabel) {
                    "${entity.startDateLabel.trim()} to ${entity.endDateLabel.trim()}"
                } else {
                    entity.startDateLabel.trim()
                }
                add(range)
            }
            if (cfg.registrationDeadlineLabel.isNotBlank()) {
                add("Last registration date: ${cfg.registrationDeadlineLabel.trim()}")
            }
        }

        val entryFeeText = if (entity.entryFeeInr > 0) "₹${formatInr(entity.entryFeeInr)}" else ""
        val advanceText = if (cfg.advanceRequired && cfg.requiredAdvanceInr > 0) {
            "₹${formatInr(cfg.requiredAdvanceInr)}"
        } else ""
        val depositText = if (extra.refundableSecurityDepositInr > 0) {
            "₹${formatInr(extra.refundableSecurityDepositInr)} (Refundable Security Deposit)"
        } else ""

        val winnerText = if (prizes.winnerCashInr > 0 || prizes.winnerExtraLabel.isNotBlank() || prizes.winnerTrophy) {
            prizes.winnerDisplayText
        } else ""
        val runnerText = if (prizes.runnerUpCashInr > 0 || prizes.runnerUpExtraLabel.isNotBlank() || prizes.runnerUpTrophy) {
            prizes.runnerUpDisplayText
        } else ""

        val awards = prizes.activeAwardLabels
        val awardsText = if (awards.isNotEmpty()) awards.joinToString(", ") else ""

        val approvedContacts = buildList {
            val primary = org.primaryMobile.trim()
            val secondary = org.secondaryMobile.trim()
            val whatsapp = org.whatsappNumber.trim()
            if (org.publicShowPhone) {
                if (primary.isNotBlank()) add("Phone: $primary")
                if (secondary.isNotBlank() && secondary != primary) add("Alt: $secondary")
            }
            if (org.publicShowWhatsapp && whatsapp.isNotBlank()) {
                add("WhatsApp: $whatsapp")
            }
            if (isNotEmpty() && org.publicShowName && org.contactName.isNotBlank()) {
                add(0, "Contact: ${org.contactName.trim()}")
            }
        }

        val rulesList = buildList {
            if (entity.rulesSummary.isNotBlank()) add(entity.rulesSummary.trim())
            cfg.customRules.map { it.trim() }.filter { it.isNotBlank() }.forEach { add(it) }
            val r = cfg.matchRules
            if (!r.rebowlWide || !r.rebowlNoBall) add("No re-bowl for wides/no-balls")
            if (r.lastManBatting) add("Last man batting allowed")
            if (r.powerplayOvers > 0) add("${r.powerplayOvers} Powerplay overs")
        }.distinct().take(6)

        val ledgerSponsors = overview.transactions
            .filter { it.kind == TransactionKind.SPONSORSHIP }
            .mapNotNull { tx ->
                tx.referenceNote.trim().ifBlank { tx.category.trim() }.takeIf { it.isNotBlank() }
            }
            .distinct()
        val combinedSponsors = buildList {
            if (extra.sponsorNames.isNotBlank()) {
                extra.sponsorNames.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { add(it) }
            }
            ledgerSponsors.forEach { add(it) }
        }.distinct().joinToString(", ")

        val teamCountVal = maxOf(cfg.maxTeams, overview.teams.size).takeIf { it > 0 }
        val teamsText = if (teamCountVal != null) "$teamCountVal Teams (${cfg.playersPerTeam} players/side)" else ""

        val expectedMap = linkedMapOf<String, String>().apply {
            put("tournamentName", entity.name.trim())
            if (datesParts.isNotEmpty()) put("dates", datesParts.joinToString(" | "))
            val prizeJoined = listOfNotNull(
                winnerText.takeIf { it.isNotBlank() }?.let { "1st: $it" },
                runnerText.takeIf { it.isNotBlank() }?.let { "2nd: $it" },
            ).joinToString(" | ")
            if (prizeJoined.isNotBlank()) put("prizes", prizeJoined)
            if (entryFeeText.isNotBlank()) put("entryFee", entryFeeText)
            if (approvedContacts.isNotEmpty()) put("contactNumbers", approvedContacts.joinToString(", "))
            val formatSummary = listOfNotNull(
                overview.format.label,
                "${entity.oversPerMatch} Overs",
                overview.ballType.displayName,
                playingAction.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            put("cricketFormat", formatSummary)
        }

        return TournamentPosterDataSnapshot(
            tournamentId = entity.id,
            tournamentName = entity.name.trim(),
            organizerOrClubName = clubOrOrg,
            seasonEdition = extra.seasonEdition.trim(),
            categoryLabel = overview.category.label,
            tournamentStructure = overview.format.label,
            playingActionFormat = playingAction,
            ballTypeLabel = overview.ballType.displayName,
            oversLabel = if (entity.oversPerMatch > 0) "${entity.oversPerMatch} Overs" else "",
            teamsLabel = teamsText,
            datesAndScheduleLabel = datesParts.joinToString(" | "),
            venueAndLocationLabel = locationParts.joinToString(", "),
            entryFeeLabel = entryFeeText,
            advanceBookingLabel = advanceText,
            refundableDepositLabel = depositText,
            winnerPrizeLabel = winnerText,
            runnerUpPrizeLabel = runnerText,
            semifinalistPrizeLabel = extra.semifinalistPrize.trim(),
            individualAwardsLabel = awardsText,
            approvedContacts = approvedContacts,
            importantRules = rulesList,
            sponsorInfo = combinedSponsors,
            verificationExpectedMap = expectedMap,
        )
    }

    fun buildGenerationPrompt(
        snapshot: TournamentPosterDataSnapshot,
        language: PosterLanguage,
        designStyle: PosterDesignStyle,
        sizeOption: PosterSizeOption,
        customDesignNote: String,
        hasReferencePoster: Boolean,
        hasClubLogo: Boolean,
    ): String = buildString {
        appendLine("Create a visually stunning, print-grade promotional poster for a local Indian cricket tournament.")
        appendLine("Use a professional, energetic sports-poster aesthetic inspired by real West Bengal & Indian local cricket tournament posters, with a unique bespoke layout.")
        appendLine("Include dramatic stadium floodlights, illustrated cricket batsman/bowler/equipment motifs, glowing golden trophies, prize badges/ribbons, and clear information hierarchy.")
        appendLine()
        appendLine("### DESIGN DIRECTION & STYLE")
        appendLine(styleDirective(designStyle, customDesignNote))
        appendLine("Target aspect ratio: ${sizeOption.ratioLabel} (${sizeOption.label}), complete full-bleed portrait/feed poster ready for WhatsApp & social media.")
        appendLine("Make the Tournament Name the single largest, boldest focal headline at the top-center.")
        appendLine()
        appendLine("### LANGUAGE & TYPOGRAPHY RULES")
        appendLine(languageDirective(language))
        appendLine("Preserve exact tournament proper names, dates, phone numbers, and monetary amounts (₹) verbatim—never translate numbers or alter amounts.")
        appendLine("Ensure every word is crisp, legible, properly spelled, high-contrast against dark or ribbon-backed badges, and never overlapping awkwardly.")
        appendLine()
        if (hasReferencePoster) {
            appendLine("### REFERENCE POSTER INSTRUCTION (STYLE ONLY)")
            appendLine("An example reference poster image is attached ONLY for inspiration on visual style, colors, energy, and layout feel.")
            appendLine("STRICTLY DO NOT copy any tournament name, club name, dates, ground name, phone numbers, sponsor names, or prize figures from the reference image.")
            appendLine()
        }
        if (hasClubLogo) {
            appendLine("### CLUB LOGO INSTRUCTION")
            appendLine("An official organizer/club logo image is attached. Integrate it cleanly in a top crest or organizer emblem area without distorting it.")
            appendLine()
        }
        appendLine("### STRICT FACTUAL ACCURACY & OMISSION RULES")
        appendLine("1. Use ONLY the verified tournament details listed below.")
        appendLine("2. Do NOT invent, guess, or embellish missing fields (no fake phone numbers, dates, prizes, sponsors, or rules).")
        appendLine("3. Keep Entry Fee, Advance Booking, and Refundable Security Deposit clearly distinct—never mix or merge refundable security money into Entry Fee.")
        appendLine("4. Do NOT draw any QR code, barcode, or fake CricHub watermark inside the image—branding and QR codes will be added programmatically if needed.")
        appendLine()
        appendLine("### VERIFIED TOURNAMENT DATA (ONLY INCLUDE NON-EMPTY FIELDS BELOW)")
        appendLine("- Tournament Name: ${snapshot.tournamentName}")
        if (snapshot.organizerOrClubName.isNotBlank()) appendLine("- Organized By / Club: ${snapshot.organizerOrClubName}")
        if (snapshot.seasonEdition.isNotBlank()) appendLine("- Edition / Season: ${snapshot.seasonEdition}")
        appendLine("- Category & Structure: ${snapshot.categoryLabel} · ${snapshot.tournamentStructure}")
        if (snapshot.playingActionFormat.isNotBlank()) appendLine("- Playing Format: ${snapshot.playingActionFormat}")
        appendLine("- Match Specs: ${listOf(snapshot.oversLabel, snapshot.ballTypeLabel).filter { it.isNotBlank() }.joinToString(" · ")}")
        if (snapshot.teamsLabel.isNotBlank()) appendLine("- Teams: ${snapshot.teamsLabel}")
        if (snapshot.datesAndScheduleLabel.isNotBlank()) appendLine("- Dates / Schedule: ${snapshot.datesAndScheduleLabel}")
        if (snapshot.venueAndLocationLabel.isNotBlank()) appendLine("- Ground / Location: ${snapshot.venueAndLocationLabel}")
        if (snapshot.winnerPrizeLabel.isNotBlank()) appendLine("- 1st Prize (Winner): ${snapshot.winnerPrizeLabel}")
        if (snapshot.runnerUpPrizeLabel.isNotBlank()) appendLine("- 2nd Prize (Runner-Up): ${snapshot.runnerUpPrizeLabel}")
        if (snapshot.semifinalistPrizeLabel.isNotBlank()) appendLine("- Semifinalist Prize: ${snapshot.semifinalistPrizeLabel}")
        if (snapshot.individualAwardsLabel.isNotBlank()) appendLine("- Player Awards: ${snapshot.individualAwardsLabel}")
        if (snapshot.entryFeeLabel.isNotBlank()) appendLine("- Entry Fee: ${snapshot.entryFeeLabel}")
        if (snapshot.advanceBookingLabel.isNotBlank()) appendLine("- Advance Booking Amount: ${snapshot.advanceBookingLabel}")
        if (snapshot.refundableDepositLabel.isNotBlank()) appendLine("- Refundable Security Deposit (separate from entry fee): ${snapshot.refundableDepositLabel}")
        if (snapshot.approvedContacts.isNotEmpty()) appendLine("- Official Contact: ${snapshot.approvedContacts.joinToString(" | ")}")
        if (snapshot.importantRules.isNotEmpty()) appendLine("- Key Rules: ${snapshot.importantRules.joinToString(" • ")}")
        if (snapshot.sponsorInfo.isNotBlank()) appendLine("- Sponsors: ${snapshot.sponsorInfo}")
    }.trim()

    fun buildFixWithAiPrompt(
        snapshot: TournamentPosterDataSnapshot,
        language: PosterLanguage,
        correctionInstructions: String,
    ): String = buildString {
        appendLine("Edit and fix this cricket tournament poster while keeping its rich sports illustration, colors, and overall composition intact.")
        appendLine("Apply the organizer's requested fix carefully:")
        appendLine(correctionInstructions.trim())
        appendLine()
        appendLine("Language requirement: ${languageDirective(language)}")
        appendLine("Ensure all critical facts match the exact verified tournament values below, with crisp spelling and zero invented numbers:")
        appendLine("- Tournament Name: ${snapshot.tournamentName}")
        if (snapshot.datesAndScheduleLabel.isNotBlank()) appendLine("- Dates: ${snapshot.datesAndScheduleLabel}")
        if (snapshot.venueAndLocationLabel.isNotBlank()) appendLine("- Ground: ${snapshot.venueAndLocationLabel}")
        if (snapshot.winnerPrizeLabel.isNotBlank()) appendLine("- Winner Prize: ${snapshot.winnerPrizeLabel}")
        if (snapshot.runnerUpPrizeLabel.isNotBlank()) appendLine("- Runner-Up Prize: ${snapshot.runnerUpPrizeLabel}")
        if (snapshot.entryFeeLabel.isNotBlank()) appendLine("- Entry Fee: ${snapshot.entryFeeLabel}")
        if (snapshot.refundableDepositLabel.isNotBlank()) appendLine("- Security Deposit: ${snapshot.refundableDepositLabel}")
        if (snapshot.approvedContacts.isNotEmpty()) appendLine("- Contacts: ${snapshot.approvedContacts.joinToString(" | ")}")
        appendLine("Do NOT draw any QR codes or synthetic watermarks.")
    }.trim()

    fun computeTournamentDataRevision(snapshot: TournamentPosterDataSnapshot): String {
        val canonical = listOf(
            snapshot.tournamentId,
            snapshot.tournamentName,
            snapshot.organizerOrClubName,
            snapshot.seasonEdition,
            snapshot.tournamentStructure,
            snapshot.playingActionFormat,
            snapshot.ballTypeLabel,
            snapshot.oversLabel,
            snapshot.teamsLabel,
            snapshot.datesAndScheduleLabel,
            snapshot.venueAndLocationLabel,
            snapshot.entryFeeLabel,
            snapshot.advanceBookingLabel,
            snapshot.refundableDepositLabel,
            snapshot.winnerPrizeLabel,
            snapshot.runnerUpPrizeLabel,
            snapshot.semifinalistPrizeLabel,
            snapshot.individualAwardsLabel,
            snapshot.approvedContacts.joinToString("|"),
            snapshot.importantRules.joinToString("|"),
            snapshot.sponsorInfo,
        ).joinToString("##")
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun styleDirective(style: PosterDesignStyle, customNote: String): String = when (style) {
        PosterDesignStyle.SURPRISE_ME ->
            "Choose a vibrant, bold cricket tournament art direction with stadium floodlights, dynamic crimson/cobalt/emerald/gold accents, glossy trophy renders, and clean ribbon banners."
        PosterDesignStyle.CLASSIC_CHAMPIONSHIP ->
            "Classic Championship look: deep royal blue & cobalt stadium sky, energetic red headline ribbons, shimmering championship gold accents, crisp shield badges, and twin silver/gold trophies."
        PosterDesignStyle.ROYAL_PREMIUM ->
            "Royal Premium look: rich obsidian black and brushed metallic gold backdrop, golden light flares, ornate gold crest borders, luxury serif/display lettering, and polished gold trophy centerpiece."
        PosterDesignStyle.POWER_CRICKET ->
            "Power Cricket look: high-voltage electric cyan, fiery orange, and neon lime diagonal lightning streaks, explosive batsman mid-loft shot and fiery cricket ball motion trails."
        PosterDesignStyle.TRADITIONAL_BENGALI ->
            "Traditional West Bengal local cricket tournament poster aesthetic: festive emerald/maroon/saffron ribbons, dramatic floodlit village ground atmosphere, ornate Bengali decorative arches, and bold prize callout banners."
        PosterDesignStyle.CUSTOM ->
            customNote.trim().ifBlank { "Create a bespoke, colorful local cricket championship poster with strong readability and trophy graphics." }
    }.let { base ->
        if (style != PosterDesignStyle.CUSTOM && customNote.isNotBlank()) {
            "$base Additional creative note: ${customNote.trim()}"
        } else {
            base
        }
    }

    private fun languageDirective(language: PosterLanguage): String = when (language) {
        PosterLanguage.BENGALI ->
            "Write headings, labels, prize callouts, and key details in natural, grammatically accurate Bengali script (বাংলা). Keep exact proper tournament names and numeric phone/prize/date values exact."
        PosterLanguage.ENGLISH ->
            "Write all poster text in clear, bold Indian sports-poster English."
        PosterLanguage.HINDI ->
            "Write headings, labels, prize callouts, and key details in crisp, natural Devanagari Hindi script (हिन्दी), preserving exact proper names, ₹ prize values, dates, and phone numbers."
        PosterLanguage.MIXED_BN_EN ->
            "Use an authentic West Bengal bilingual poster mix of Bengali (বাংলা) and English—for example bold tournament title, club banner, prize callouts & local details in crisp Bengali/English as appropriate for readability, while keeping exact proper names, ₹ amounts, dates, and phone numbers exact."
    }
}
