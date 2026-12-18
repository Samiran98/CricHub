package com.crichub.app.domain.scoring

import com.crichub.app.core.database.TournamentEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object TournamentSchedulePlanner {

    private const val ONE_DAY_MILLIS = 86_400_000L
    private val utcZone: TimeZone = TimeZone.getTimeZone("UTC")

    val standardTimeSlots: List<String> = listOf(
        "08:00 AM",
        "10:30 AM",
        "01:30 PM",
        "04:00 PM",
        "06:30 PM",
    )

    private val datePatternsWithYear = listOf(
        "dd MMM yyyy",
        "d MMM yyyy",
        "yyyy-MM-dd",
        "dd/MM/yyyy",
        "d/M/yyyy",
        "dd-MM-yyyy",
        "MMM d, yyyy",
        "MMMM d, yyyy",
    )

    private val datePatternsWithoutYear = listOf(
        "dd MMM",
        "d MMM",
        "MMM d",
    )

    fun parseTournamentDateMillis(raw: String, referenceYear: Int? = null): Long? {
        val clean = raw.trim()
        if (clean.isBlank() ||
            clean.equals("TBD", ignoreCase = true) ||
            clean.equals("Upcoming", ignoreCase = true) ||
            clean.startsWith("Day ", ignoreCase = true)
        ) {
            return null
        }

        for (pattern in datePatternsWithYear) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    isLenient = false
                    timeZone = utcZone
                }
                val parsed = fmt.parse(clean)
                if (parsed != null) {
                    return normalizeUtcMidnight(parsed.time)
                }
            } catch (_: Exception) {
            }
        }

        for (pattern in datePatternsWithoutYear) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    isLenient = false
                    timeZone = utcZone
                }
                val parsed = fmt.parse(clean)
                if (parsed != null) {
                    val cal = Calendar.getInstance(utcZone).apply {
                        time = parsed
                        set(
                            Calendar.YEAR,
                            referenceYear ?: Calendar.getInstance(utcZone).get(Calendar.YEAR),
                        )
                    }
                    return normalizeUtcMidnight(cal.timeInMillis)
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun formatTournamentDate(millis: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).apply {
            timeZone = utcZone
        }
        return fmt.format(Date(normalizeUtcMidnight(millis)))
    }

    private fun normalizeUtcMidnight(millis: Long): Long {
        val cal = Calendar.getInstance(utcZone).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun validateTournamentDateRange(
        startDateLabel: String,
        endDateLabel: String,
    ): String? {
        val start = parseTournamentDateMillis(startDateLabel) ?: return null
        val cleanEnd = endDateLabel.trim()
        if (cleanEnd.isBlank() || cleanEnd.equals("TBD", ignoreCase = true)) return null
        val end = parseTournamentDateMillis(cleanEnd) ?: return null
        return if (end < start) {
            "End date must be on or after start date."
        } else {
            null
        }
    }

    /**
     * Computes inclusive calendar days between [startDateLabel] and [endDateLabel].
     * Same start & end date = 1 day. Consecutive dates (e.g. 20 & 21 Dec) = 2 days.
     */
    fun calculateInclusiveTournamentDays(
        startDateLabel: String,
        endDateLabel: String,
        fallbackDaysCount: Int = 1,
    ): Int {
        val start = parseTournamentDateMillis(startDateLabel)
        val end = parseTournamentDateMillis(endDateLabel)
        if (start != null && end != null && end >= start) {
            val diffDays = ((end - start) / ONE_DAY_MILLIS).toInt() + 1
            return diffDays.coerceIn(1, 30)
        }
        return fallbackDaysCount.coerceIn(1, 30)
    }

    fun buildCalendarDayConfigs(
        startDateLabel: String,
        endDateLabel: String,
        expectedTeamCount: Int,
        explicitDaysCount: Int? = null,
        qualifiersPerDay: Int = 1,
    ): List<TournamentDayConfig> {
        val calculatedDays = calculateInclusiveTournamentDays(
            startDateLabel = startDateLabel,
            endDateLabel = endDateLabel,
            fallbackDaysCount = explicitDaysCount ?: 1,
        )
        val safeDays = (explicitDaysCount ?: calculatedDays).coerceIn(1, 30)
        val startMillis = parseTournamentDateMillis(startDateLabel)
        val cleanStart = startDateLabel.trim().takeIf {
            it.isNotBlank() && !it.equals("TBD", ignoreCase = true) && !it.equals("Upcoming", ignoreCase = true)
        }
        val basePerDay = expectedTeamCount.coerceAtLeast(2) / safeDays
        val remainder = expectedTeamCount.coerceAtLeast(2) % safeDays

        return (1..safeDays).map { day ->
            val dateLabel = when {
                startMillis != null -> formatTournamentDate(startMillis + (day - 1) * ONE_DAY_MILLIS)
                day == 1 && cleanStart != null -> cleanStart
                else -> "Day $day"
            }
            val quota = basePerDay + if (day <= remainder) 1 else 0
            TournamentDayConfig(
                dayNumber = day,
                dateLabel = dateLabel,
                targetTeamCount = quota,
                qualifierCount = qualifiersPerDay.coerceAtLeast(1),
                label = "Day $day",
            )
        }
    }

    fun deriveDefaultFixtureConfig(
        entity: TournamentEntity,
        format: TournamentFormat,
        config: TournamentExtendedConfig,
        confirmedTeamsCount: Int,
        existingTeamsCount: Int,
    ): TournamentFixtureConfig {
        val existing = config.fixtureConfig
        val existingCount = maxOf(
            existing.expectedTeamCount,
            config.maxTeams,
            confirmedTeamsCount,
            existingTeamsCount,
        ).coerceIn(2, 64)

        val dateRangeDays = calculateInclusiveTournamentDays(
            startDateLabel = entity.startDateLabel,
            endDateLabel = config.endDateLabel.ifBlank { entity.endDateLabel },
            fallbackDaysCount = existing.daysCount.takeIf { it > 0 }
                ?: config.scheduleConfig.days.size.takeIf { it > 0 }
                ?: 1,
        )

        val endStr = config.endDateLabel.ifBlank { entity.endDateLabel }
        val hasConcreteDates = parseTournamentDateMillis(entity.startDateLabel) != null &&
            parseTournamentDateMillis(endStr) != null
        val targetDaysCount = if (hasConcreteDates) dateRangeDays else existing.daysCount.coerceIn(1, 30)

        val derivedDays = buildCalendarDayConfigs(
            startDateLabel = entity.startDateLabel,
            endDateLabel = endStr,
            expectedTeamCount = existingCount,
            explicitDaysCount = targetDaysCount,
            qualifiersPerDay = existing.qualifiersPerDay,
        )

        val mappedTemplate = when (format) {
            TournamentFormat.LEAGUE -> FixtureTemplate.LEAGUE
            TournamentFormat.GROUP_KNOCKOUT -> FixtureTemplate.LEAGUE_KNOCKOUT
            TournamentFormat.CUSTOM -> FixtureTemplate.CUSTOM
            TournamentFormat.KNOCKOUT -> if (existing.template == FixtureTemplate.DAY_WISE_KNOCKOUT) {
                FixtureTemplate.DAY_WISE_KNOCKOUT
            } else {
                FixtureTemplate.CLASSIC_KNOCKOUT
            }
        }

        return existing.copy(
            template = mappedTemplate,
            expectedTeamCount = existingCount,
            daysCount = targetDaysCount,
            dayConfigs = derivedDays,
            finalMatchDay = existing.finalMatchDay.coerceIn(1, targetDaysCount).let {
                if (!hasConcreteDates) it else targetDaysCount
            },
            defaultOversPerMatch = entity.oversPerMatch.coerceIn(1, 50),
            firstTimeSlot = existing.firstTimeSlot.ifBlank { "08:00 AM" },
        )
    }

    fun availableScheduleDays(
        entity: TournamentEntity,
        config: TournamentExtendedConfig,
    ): List<TournamentDayConfig> {
        val endStr = config.endDateLabel.ifBlank { entity.endDateLabel }
        val concreteDays = calculateInclusiveTournamentDays(
            startDateLabel = entity.startDateLabel,
            endDateLabel = endStr,
            fallbackDaysCount = config.fixtureConfig.daysCount
                .coerceAtLeast(config.scheduleConfig.days.size)
                .coerceAtLeast(1),
        )
        val hasDateRange = parseTournamentDateMillis(entity.startDateLabel) != null
        if (hasDateRange) {
            return buildCalendarDayConfigs(
                startDateLabel = entity.startDateLabel,
                endDateLabel = endStr,
                expectedTeamCount = config.maxTeams.coerceAtLeast(2),
                explicitDaysCount = concreteDays,
                qualifiersPerDay = config.fixtureConfig.qualifiersPerDay,
            )
        }
        return config.fixtureConfig.dayConfigs.ifEmpty {
            config.scheduleConfig.days
        }.ifEmpty {
            buildCalendarDayConfigs(
                startDateLabel = entity.startDateLabel,
                endDateLabel = endStr,
                expectedTeamCount = config.maxTeams.coerceAtLeast(2),
                explicitDaysCount = concreteDays,
            )
        }.sortedBy { it.dayNumber }
    }

    /**
     * Evaluates whether a match can start right now, supporting out-of-order execution
     * while strictly enforcing resolved participants, feeder completion, and no active simultaneous match.
     */
    fun evaluateMatchStartEligibility(
        fixture: TournamentFixture,
        allFixtures: List<TournamentFixture>,
        linkedMatchStatusById: Map<String, MatchStatus> = emptyMap(),
    ): MatchStartEligibility {
        if (fixture.isTerminalStatus) {
            return MatchStartEligibility(
                canStart = false,
                blockingReason = "This match is already ${fixture.effectiveStatus.label.lowercase()}.",
            )
        }

        // Check prerequisite matches (if feeder fixture is still incomplete and slot hasn't been manually resolved)
        val byId = allFixtures.associateBy { it.id }
        val incompletePrereqs = mutableListOf<String>()
        listOfNotNull(
            fixture.teamASourceFixtureId?.takeIf { it.isNotBlank() }?.let { it to fixture.teamAName },
            fixture.teamBSourceFixtureId?.takeIf { it.isNotBlank() }?.let { it to fixture.teamBName },
        ).forEach { (feederId, slotName) ->
            val feeder = byId[feederId]
            val slotStillPlaceholder = TournamentFixture.isSlotPlaceholderName(slotName)
            if (feeder != null && !feeder.isTerminalStatus && slotStillPlaceholder) {
                incompletePrereqs += "M${feeder.matchNumber} (${feeder.roundName})"
            }
        }
        if (incompletePrereqs.isNotEmpty()) {
            return MatchStartEligibility(
                canStart = false,
                blockingReason = "Waiting for ${incompletePrereqs.joinToString(" & ")} result.",
                incompletePrerequisites = incompletePrereqs,
            )
        }

        if (!fixture.isTeamsResolved) {
            return MatchStartEligibility(
                canStart = false,
                blockingReason = "Assign both teams before starting this match.",
            )
        }

        // Guard against a team playing two active/setup matches simultaneously
        val busyTeams = mutableListOf<String>()
        val busyMatchRefs = mutableListOf<String>()
        allFixtures.forEach { other ->
            if (other.id == fixture.id || other.isTerminalStatus) return@forEach
            val linkedStatus = other.linkedMatchId?.let { linkedMatchStatusById[it] }
            val isOtherLiveOrSetup = when {
                linkedStatus == MatchStatus.LIVE -> true
                other.effectiveStatus == FixtureStatus.LIVE -> linkedStatus != MatchStatus.COMPLETED && linkedStatus != MatchStatus.ABANDONED
                other.effectiveStatus == FixtureStatus.SETUP_IN_PROGRESS -> linkedStatus != MatchStatus.COMPLETED && linkedStatus != MatchStatus.ABANDONED
                !other.linkedMatchId.isNullOrBlank() -> linkedStatus != MatchStatus.COMPLETED && linkedStatus != MatchStatus.ABANDONED
                else -> false
            }
            if (!isOtherLiveOrSetup) return@forEach

            if (matchesTeam(fixture.teamAName, fixture.teamARegId, other)) {
                busyTeams += fixture.teamAName
                busyMatchRefs += "M${other.matchNumber}"
            }
            if (matchesTeam(fixture.teamBName, fixture.teamBRegId, other)) {
                busyTeams += fixture.teamBName
                busyMatchRefs += "M${other.matchNumber}"
            }
        }

        val distinctBusyTeams = busyTeams.distinct()
        if (distinctBusyTeams.isNotEmpty()) {
            return MatchStartEligibility(
                canStart = false,
                blockingReason = "${distinctBusyTeams.joinToString(" & ")} already active in ${busyMatchRefs.distinct().joinToString(", ")}. Finish that match first.",
                busyTeams = distinctBusyTeams,
            )
        }

        val earliestIncompleteDay = allFixtures
            .filter { !it.isTerminalStatus && it.effectiveStatus != FixtureStatus.POSTPONED }
            .minOfOrNull { it.dayNumber.coerceAtLeast(1) }
            ?: fixture.dayNumber.coerceAtLeast(1)
        val isPostponed = fixture.effectiveStatus == FixtureStatus.POSTPONED
        val isFutureDay = fixture.dayNumber.coerceAtLeast(1) > earliestIncompleteDay

        val outsideNote = when {
            isPostponed -> "This match was marked Postponed. Start it now?"
            isFutureDay -> "Scheduled for Day ${fixture.dayNumber} (${fixture.dateLabel}). Start it ahead of schedule?"
            else -> null
        }

        return MatchStartEligibility(
            canStart = true,
            isOutsideScheduledWindow = isPostponed || isFutureDay,
            outsideScheduleNote = outsideNote,
        )
    }

    private fun matchesTeam(teamName: String, teamRegId: String?, fixture: TournamentFixture): Boolean {
        val clean = teamName.trim()
        if (clean.isBlank() || TournamentFixture.isSlotPlaceholderName(clean)) return false
        val matchesA = (teamRegId != null && fixture.teamARegId == teamRegId) ||
            fixture.teamAName.equals(clean, ignoreCase = true)
        val matchesB = (teamRegId != null && fixture.teamBRegId == teamRegId) ||
            fixture.teamBName.equals(clean, ignoreCase = true)
        return matchesA || matchesB
    }

    fun validateScheduleChange(
        target: TournamentFixture,
        candidateDayNumber: Int,
        candidateDateLabel: String,
        candidateTimeSlot: String,
        candidateVenue: String,
        allFixtures: List<TournamentFixture>,
        availableDays: List<TournamentDayConfig>,
        tournamentStartDate: String,
        tournamentEndDate: String,
    ): FixtureScheduleValidation {
        val cleanDate = candidateDateLabel.trim()
        val cleanTime = candidateTimeSlot.trim()
        val cleanVenue = candidateVenue.trim()

        var outOfRangeMessage: String? = null
        val tStart = parseTournamentDateMillis(tournamentStartDate)
        val tEnd = parseTournamentDateMillis(tournamentEndDate)
        val cDateMillis = parseTournamentDateMillis(cleanDate)
        if (tStart != null && cDateMillis != null) {
            val effectiveEnd = tEnd ?: tStart
            if (cDateMillis < tStart || cDateMillis > effectiveEnd) {
                outOfRangeMessage = "Selected date ($cleanDate) is outside the tournament schedule."
            }
        }

        val candidateOrderKey = scheduleOrderKey(candidateDayNumber, cleanDate, cleanTime)
        val byId = allFixtures.associateBy { it.id }

        // Check upstream feeders: target must not be scheduled before its prerequisite match finishes
        val dependencyWarnings = mutableListOf<String>()
        listOfNotNull(target.teamASourceFixtureId, target.teamBSourceFixtureId)
            .distinct()
            .forEach { feederId ->
                val feeder = byId[feederId] ?: return@forEach
                val feederKey = scheduleOrderKey(feeder.dayNumber, feeder.dateLabel, feeder.timeSlotLabel)
                if (candidateOrderKey <= feederKey) {
                    dependencyWarnings += "Scheduled before prerequisite M${feeder.matchNumber} (${feeder.roundName} · ${feeder.dateLabel} ${feeder.timeSlotLabel})."
                }
            }

        // Check ground & team conflicts on same date and time slot
        val groundConflicts = mutableListOf<String>()
        val teamConflicts = mutableListOf<String>()
        val targetTeams = setOf(target.teamAName.trim().lowercase(), target.teamBName.trim().lowercase())
            .filterNot { TournamentFixture.isSlotPlaceholderName(it) }
            .toSet()

        if (cleanTime.isNotBlank() && cleanDate.isNotBlank() && !cleanDate.equals("TBD", ignoreCase = true)) {
            allFixtures.forEach { other ->
                if (other.id == target.id || other.isTerminalStatus || other.effectiveStatus == FixtureStatus.POSTPONED) {
                    return@forEach
                }
                val sameDateOrDay = if (cDateMillis != null && parseTournamentDateMillis(other.dateLabel) != null) {
                    cDateMillis == parseTournamentDateMillis(other.dateLabel)
                } else {
                    other.dayNumber == candidateDayNumber && other.dateLabel.equals(cleanDate, ignoreCase = true)
                }
                val sameTime = other.timeSlotLabel.isNotBlank() &&
                    other.timeSlotLabel.equals(cleanTime, ignoreCase = true)
                if (!sameDateOrDay || !sameTime) return@forEach

                if (cleanVenue.isNotBlank() && other.venue.equals(cleanVenue, ignoreCase = true)) {
                    groundConflicts += "Ground overlap with M${other.matchNumber} (${other.roundName}) on $cleanVenue."
                }
                val otherTeams = setOf(other.teamAName.trim().lowercase(), other.teamBName.trim().lowercase())
                    .filterNot { TournamentFixture.isSlotPlaceholderName(it) }
                    .toSet()
                val shared = targetTeams.intersect(otherTeams)
                if (shared.isNotEmpty()) {
                    teamConflicts += "Team conflict with M${other.matchNumber} at $cleanTime."
                }
            }
        }

        // Check downstream dependents and build cascade shift proposals if target moves at/after them
        val cascadeShifts = computeDownstreamCascadeShifts(
            updatedRoot = target.copy(
                dayNumber = candidateDayNumber.coerceAtLeast(1),
                dateLabel = cleanDate.ifBlank { target.dateLabel },
                timeSlotLabel = cleanTime,
                venue = cleanVenue.ifBlank { target.venue },
            ),
            allFixtures = allFixtures,
            availableDays = availableDays,
        )
        cascadeShifts.forEach { shift ->
            dependencyWarnings += "Dependent M${shift.matchNumber} (${shift.roundName}) shifts to Day ${shift.newDayNumber} · ${shift.newTimeSlotLabel}."
        }

        return FixtureScheduleValidation(
            isValid = outOfRangeMessage == null && groundConflicts.isEmpty() && teamConflicts.isEmpty(),
            outOfRangeMessage = outOfRangeMessage,
            dependencyWarnings = dependencyWarnings.distinct(),
            groundConflicts = groundConflicts.distinct(),
            teamConflicts = teamConflicts.distinct(),
            recommendedCascadeShifts = cascadeShifts,
        )
    }

    private fun computeDownstreamCascadeShifts(
        updatedRoot: TournamentFixture,
        allFixtures: List<TournamentFixture>,
        availableDays: List<TournamentDayConfig>,
    ): List<CascadeScheduleShift> {
        val workingMap = allFixtures.associateBy { it.id }.toMutableMap()
        workingMap[updatedRoot.id] = updatedRoot

        val shifts = mutableListOf<CascadeScheduleShift>()
        val queue = ArrayDeque<String>()
        queue.addLast(updatedRoot.id)

        val dayByNo = availableDays.associateBy { it.dayNumber }
        val maxDay = (availableDays.maxOfOrNull { it.dayNumber } ?: updatedRoot.dayNumber).coerceAtLeast(1)

        while (queue.isNotEmpty()) {
            val feederId = queue.removeFirst()
            val feeder = workingMap[feederId] ?: continue
            val feederSlotIdx = slotIndexForTime(feeder.timeSlotLabel)

            workingMap.values
                .filter { dep ->
                    !dep.isTerminalStatus &&
                        dep.linkedMatchId.isNullOrBlank() &&
                        (dep.teamASourceFixtureId == feederId || dep.teamBSourceFixtureId == feederId)
                }
                .sortedBy { it.matchNumber }
                .forEach { dep ->
                    val feederKey = scheduleOrderKey(feeder.dayNumber, feeder.dateLabel, feeder.timeSlotLabel)
                    val depKey = scheduleOrderKey(dep.dayNumber, dep.dateLabel, dep.timeSlotLabel)
                    if (depKey <= feederKey) {
                        var nextDay = feeder.dayNumber.coerceAtLeast(1)
                        var nextSlotIdx = (feederSlotIdx + 1)
                        if (nextSlotIdx >= standardTimeSlots.size) {
                            if (nextDay < maxDay) {
                                nextDay += 1
                                nextSlotIdx = 0
                            } else {
                                nextSlotIdx = standardTimeSlots.lastIndex
                            }
                        }
                        val nextTime = standardTimeSlots[nextSlotIdx]
                        val nextDate = dayByNo[nextDay]?.dateLabel?.takeIf { it.isNotBlank() } ?: dep.dateLabel
                        val shifted = dep.copy(
                            dayNumber = nextDay,
                            dateLabel = nextDate,
                            timeSlotLabel = nextTime,
                        )
                        workingMap[dep.id] = shifted
                        shifts.removeAll { it.fixtureId == dep.id }
                        shifts += CascadeScheduleShift(
                            fixtureId = dep.id,
                            matchNumber = dep.matchNumber,
                            roundName = dep.roundName,
                            oldDayNumber = dep.dayNumber,
                            oldDateLabel = dep.dateLabel,
                            oldTimeSlotLabel = dep.timeSlotLabel,
                            newDayNumber = nextDay,
                            newDateLabel = nextDate,
                            newTimeSlotLabel = nextTime,
                        )
                        queue.addLast(dep.id)
                    }
                }
        }
        return shifts
    }

    private fun scheduleOrderKey(dayNumber: Int, dateLabel: String, timeSlotLabel: String): Long {
        val dayKey = (parseTournamentDateMillis(dateLabel)?.div(ONE_DAY_MILLIS) ?: dayNumber.toLong())
        val minutes = TournamentEngine.parseTimeSlotMinutes(timeSlotLabel) ?: 480
        return dayKey * 2000L + minutes
    }

    private fun slotIndexForTime(timeSlotLabel: String): Int {
        val exact = standardTimeSlots.indexOfFirst { it.equals(timeSlotLabel.trim(), ignoreCase = true) }
        if (exact >= 0) return exact
        val mins = TournamentEngine.parseTimeSlotMinutes(timeSlotLabel) ?: return 0
        return standardTimeSlots.indices.minByOrNull { idx ->
            val slotMins = TournamentEngine.parseTimeSlotMinutes(standardTimeSlots[idx]) ?: 0
            abs(slotMins - mins)
        } ?: 0
    }

    fun syncFixturesWithTournamentDetails(
        existingFixtures: List<TournamentFixture>,
        startDateLabel: String,
        endDateLabel: String,
        defaultVenue: String,
        extraGrounds: List<String>,
        oversPerMatch: Int,
        existingScheduleConfig: TournamentScheduleConfig,
        existingFixtureConfig: TournamentFixtureConfig,
        previousDefaultVenue: String = "",
        previousOversPerMatch: Int = oversPerMatch,
    ): Triple<List<TournamentFixture>, TournamentScheduleConfig, TournamentFixtureConfig> {
        val inclusiveDays = calculateInclusiveTournamentDays(
            startDateLabel = startDateLabel,
            endDateLabel = endDateLabel,
            fallbackDaysCount = existingFixtureConfig.daysCount.coerceAtLeast(1),
        )
        val hasConcreteDates = parseTournamentDateMillis(startDateLabel) != null &&
            parseTournamentDateMillis(endDateLabel) != null
        val targetDaysCount = if (hasConcreteDates) {
            inclusiveDays
        } else {
            existingFixtureConfig.daysCount.coerceIn(1, 30)
        }
        val expectedTeams = existingFixtureConfig.expectedTeamCount.coerceIn(2, 64)
        val newDays = buildCalendarDayConfigs(
            startDateLabel = startDateLabel,
            endDateLabel = endDateLabel,
            expectedTeamCount = expectedTeams,
            explicitDaysCount = targetDaysCount,
            qualifiersPerDay = existingFixtureConfig.qualifiersPerDay,
        )
        val dayMap = newDays.associateBy { it.dayNumber }
        val validGrounds = (listOf(defaultVenue) + extraGrounds)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        val updatedFixtures = existingFixtures.map { fx ->
            if (fx.isTerminalStatus || !fx.linkedMatchId.isNullOrBlank()) {
                fx
            } else {
                val clampedDay = fx.dayNumber.coerceIn(1, targetDaysCount)
                val dayCfg = dayMap[clampedDay]
                val nextDate = dayCfg?.dateLabel?.takeIf { it.isNotBlank() } ?: fx.dateLabel
                val nextVenue = when {
                    fx.venue.isBlank() -> defaultVenue.trim()
                    previousDefaultVenue.isNotBlank() &&
                        fx.venue.equals(previousDefaultVenue.trim(), ignoreCase = true) &&
                        defaultVenue.isNotBlank() -> defaultVenue.trim()
                    validGrounds.isNotEmpty() && validGrounds.none { it.equals(fx.venue.trim(), ignoreCase = true) } ->
                        validGrounds.first()
                    else -> fx.venue
                }
                val nextOvers = if (fx.oversQuota == previousOversPerMatch) {
                    oversPerMatch.coerceIn(1, 50)
                } else {
                    fx.oversQuota
                }
                fx.copy(
                    dayNumber = clampedDay,
                    dateLabel = nextDate,
                    venue = nextVenue,
                    oversQuota = nextOvers,
                )
            }
        }

        val updatedScheduleConfig = existingScheduleConfig.copy(
            mode = when (targetDaysCount) {
                1 -> TournamentScheduleMode.SINGLE_DAY
                2 -> TournamentScheduleMode.TWO_DAY
                3 -> TournamentScheduleMode.THREE_DAY
                else -> TournamentScheduleMode.CUSTOM_MULTI_DAY
            },
            days = newDays,
        )
        val updatedFixtureConfig = existingFixtureConfig.copy(
            daysCount = targetDaysCount,
            dayConfigs = newDays,
            finalMatchDay = if (hasConcreteDates) targetDaysCount else existingFixtureConfig.finalMatchDay.coerceIn(1, targetDaysCount),
            defaultOversPerMatch = oversPerMatch.coerceIn(1, 50),
        )
        return Triple(updatedFixtures, updatedScheduleConfig, updatedFixtureConfig)
    }
}
