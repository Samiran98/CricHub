package com.crichub.app

import com.crichub.app.domain.scoring.PaymentMethod
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TeamPaymentStatus
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentPrizeConfig
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentTransaction
import com.crichub.app.domain.scoring.TransactionKind
import com.crichub.app.domain.scoring.formatInr
import org.junit.Assert.assertEquals
import org.junit.Test

class TournamentFinanceTest {

    @Test
    fun `formatInr formats Indian numbering system accurately`() {
        assertEquals("0", formatInr(0))
        assertEquals("500", formatInr(500))
        assertEquals("2,500", formatInr(2500))
        assertEquals("50,000", formatInr(50000))
        assertEquals("1,25,000", formatInr(125000))
        assertEquals("-12,500", formatInr(-12500))
    }

    @Test
    fun `computeFinancialSummary tracks advances, waivers, refunds, expenses, and cash balance`() {
        val regPaid = TournamentRegistration(
            id = "r1",
            teamName = "Belur Warriors",
            status = RegistrationStatus.CONFIRMED,
            agreedFeeInr = 2500,
        )
        val regAdvance = TournamentRegistration(
            id = "r2",
            teamName = "Royal Strikers",
            status = RegistrationStatus.CONFIRMED,
            agreedFeeInr = 2500,
        )
        val regWaived = TournamentRegistration(
            id = "r3",
            teamName = "Local Host XI",
            status = RegistrationStatus.CONFIRMED,
            agreedFeeInr = 2500,
        )
        val regWithdrawn = TournamentRegistration(
            id = "r4",
            teamName = "Shibpur XI",
            status = RegistrationStatus.WITHDRAWN,
            agreedFeeInr = 2500,
        )

        val transactions = listOf(
            TournamentTransaction(
                id = "tx1",
                kind = TransactionKind.ENTRY_PAYMENT,
                amountInr = 2500,
                teamRegId = "r1",
                teamName = "Belur Warriors",
                method = PaymentMethod.UPI,
            ),
            TournamentTransaction(
                id = "tx2",
                kind = TransactionKind.ADVANCE_PAYMENT,
                amountInr = 1000,
                teamRegId = "r2",
                teamName = "Royal Strikers",
                method = PaymentMethod.CASH,
            ),
            TournamentTransaction(
                id = "tx3",
                kind = TransactionKind.WAIVER,
                amountInr = 2500,
                teamRegId = "r3",
                teamName = "Local Host XI",
            ),
            TournamentTransaction(
                id = "tx4",
                kind = TransactionKind.ADVANCE_PAYMENT,
                amountInr = 1000,
                teamRegId = "r4",
                teamName = "Shibpur XI",
            ),
            TournamentTransaction(
                id = "tx5",
                kind = TransactionKind.REFUND,
                amountInr = 1000,
                teamRegId = "r4",
                teamName = "Shibpur XI",
            ),
            TournamentTransaction(
                id = "tx6",
                kind = TransactionKind.SPONSORSHIP,
                amountInr = 10000,
                category = "Title sponsor",
                isPlanned = false,
            ),
            TournamentTransaction(
                id = "tx7",
                kind = TransactionKind.EXPENSE,
                amountInr = 4000,
                category = "Ground rent",
                isPlanned = false,
            ),
            TournamentTransaction(
                id = "tx8",
                kind = TransactionKind.EXPENSE,
                amountInr = 3000,
                category = "Trophies (planned)",
                isPlanned = true,
            ),
        )

        val summary = TournamentEngine.computeFinancialSummary(
            entryFeeInr = 2500,
            registrations = listOf(regPaid, regAdvance, regWaived, regWithdrawn),
            transactions = transactions,
        )

        // 3 confirmed teams * 2500 = 7500 expected
        assertEquals(7500, summary.expectedEntryFeesInr)
        // Gross collected = 2500 + 1000 + 1000 = 4500; minus refund 1000 = 3500 net collected
        assertEquals(3500, summary.totalCollectedInr)
        assertEquals(1000, summary.totalRefundedInr)
        assertEquals(2500, summary.totalWaivedInr)
        // Outstanding on confirmed teams: r1=0, r2=1500, r3=0 -> 1500
        assertEquals(1500, summary.outstandingEntryFeesInr)
        assertEquals(10000, summary.sponsorshipAndIncomeInr)
        assertEquals(13500, summary.actualIncomeReceivedInr)
        assertEquals(4000, summary.totalExpensesInr)
        assertEquals(3000, summary.plannedExpensesInr)
        // Cash balance = 3500 + 10000 - 4000 = 9500
        assertEquals(9500, summary.availableCashBalanceInr)
        // Projected surplus = (7500 - 2500) + 10000 - (4000 + 3000) = 8000
        assertEquals(8000, summary.projectedSurplusDeficitInr)

        val statusByTeam = summary.teamBreakdowns.associate { it.registration.id to it.paymentStatus }
        assertEquals(TeamPaymentStatus.PAID, statusByTeam["r1"])
        assertEquals(TeamPaymentStatus.ADVANCE_PAID, statusByTeam["r2"])
        assertEquals(TeamPaymentStatus.WAIVED, statusByTeam["r3"])
        assertEquals(TeamPaymentStatus.REFUNDED, statusByTeam["r4"])
    }

    @Test
    fun `budget planner auto-includes cash prizes without double counting and computes capacity gap`() {
        val prizes = TournamentPrizeConfig(
            winnerCashInr = 30000,
            runnerUpCashInr = 20000,
        )
        val confirmedTwoTeams = listOf(
            TournamentRegistration(id = "r1", teamName = "Team 1", status = RegistrationStatus.CONFIRMED, agreedFeeInr = 5000),
            TournamentRegistration(id = "r2", teamName = "Team 2", status = RegistrationStatus.CONFIRMED, agreedFeeInr = 5000),
        )

        // 1) Before any prize transactions: 8-team @ ₹5,000 = ₹40,000 max revenue vs ₹50,000 prizes -> -10,000 gap
        val baseline = TournamentEngine.computeFinancialSummary(
            entryFeeInr = 5000,
            registrations = confirmedTwoTeams,
            transactions = emptyList(),
            prizes = prizes,
            maxTeams = 8,
        )
        assertEquals(50000, baseline.configuredPrizePoolInr)
        assertEquals(50000, baseline.outstandingPrizeObligationsInr)
        assertEquals(50000, baseline.plannedExpensesInr)
        assertEquals(10000, baseline.expectedEntryFeesInr)
        assertEquals(40000, baseline.fullCapacityEntryFeesInr)
        assertEquals(-40000, baseline.projectedSurplusDeficitInr)
        assertEquals(-10000, baseline.fullCapacityProjectedSurplusDeficitInr)

        // 2) Creating a planned prize obligation for Winner ₹30,000 must NOT double-count against ₹50,000 configured prizes
        val withPlannedPrizeTx = TournamentEngine.computeFinancialSummary(
            entryFeeInr = 5000,
            registrations = confirmedTwoTeams,
            transactions = listOf(
                TournamentTransaction(
                    id = "p1",
                    kind = TransactionKind.PRIZE_PAYOUT,
                    amountInr = 30000,
                    category = "Winner Cash Prize",
                    isPlanned = true,
                ),
            ),
            prizes = prizes,
            maxTeams = 8,
        )
        assertEquals(50000, withPlannedPrizeTx.plannedExpensesInr)
        assertEquals(50000, withPlannedPrizeTx.outstandingPrizeObligationsInr)
        assertEquals(-10000, withPlannedPrizeTx.fullCapacityProjectedSurplusDeficitInr)

        // 3) Paying Winner ₹30,000 actual leaves ₹20,000 outstanding obligation & planned expenditure
        val withActualWinnerPaid = TournamentEngine.computeFinancialSummary(
            entryFeeInr = 5000,
            registrations = confirmedTwoTeams,
            transactions = listOf(
                TournamentTransaction(
                    id = "p2",
                    kind = TransactionKind.PRIZE_PAYOUT,
                    amountInr = 30000,
                    category = "Winner Cash Prize",
                    isPlanned = false,
                ),
            ),
            prizes = prizes,
            maxTeams = 8,
        )
        assertEquals(30000, withActualWinnerPaid.totalExpensesInr)
        assertEquals(30000, withActualWinnerPaid.prizePayoutsInr)
        assertEquals(20000, withActualWinnerPaid.outstandingPrizeObligationsInr)
        assertEquals(20000, withActualWinnerPaid.plannedExpensesInr)
        assertEquals(-10000, withActualWinnerPaid.fullCapacityProjectedSurplusDeficitInr)
    }

    @Test
    fun `reversed transactions cancel out financial impact while staying in ledger`() {
        val regs = listOf(
            TournamentRegistration(id = "r1", teamName = "Haldia XI", status = RegistrationStatus.CONFIRMED, agreedFeeInr = 5000),
        )
        val txs = listOf(
            TournamentTransaction(
                id = "tx1",
                kind = TransactionKind.ENTRY_PAYMENT,
                amountInr = 5000,
                teamRegId = "r1",
                teamName = "Haldia XI",
            ),
            TournamentTransaction(
                id = "tx2",
                kind = TransactionKind.ENTRY_PAYMENT,
                amountInr = 5000,
                teamRegId = "r1",
                teamName = "Haldia XI",
                reversesTxId = "tx1",
            ),
        )
        val summary = TournamentEngine.computeFinancialSummary(
            entryFeeInr = 5000,
            registrations = regs,
            transactions = txs,
            maxTeams = 8,
        )
        assertEquals(0, summary.totalCollectedInr)
        assertEquals(5000, summary.outstandingEntryFeesInr)
        assertEquals(0, summary.availableCashBalanceInr)
    }
}
