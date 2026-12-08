package de.lefitgenie.scoresheets.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameRulesTest {

    private fun cell(row: Int, field: Int, player: Int, value: Int) =
        Cell(row, field, player) to value

    @Test
    fun pirates_exactBidScoresTwentyPerTrick() {
        val piratesRules = PiratesRules()
        
        assertEquals(40, piratesRules.score(round = 3, bid = 2, tricks = 2, bonus = 0))
    }

    @Test
    fun pirates_bonusOnlyCountsWhenBidIsExact() {
        val piratesRules = PiratesRules()
        
        assertEquals(50, piratesRules.score(round = 2, bid = 1, tricks = 1, bonus = 30))
        assertEquals(-10, piratesRules.score(round = 2, bid = 1, tricks = 2, bonus = 30))
    }

    @Test
    fun pirates_zeroBidScalesWithRound() {
        val piratesRules = PiratesRules()
        
        assertEquals(40, piratesRules.score(round = 4, bid = 0, tricks = 0, bonus = 0))
        assertEquals(-40, piratesRules.score(round = 4, bid = 0, tricks = 1, bonus = 0))
    }

    @Test
    fun pirates_missedBidCostsTenPerDifference() {
        val piratesRules = PiratesRules()
        
        assertEquals(-20, piratesRules.score(round = 5, bid = 3, tricks = 1, bonus = 0))
    }

    @Test
    fun pirates_rowIsIncompleteWithoutBidAndTricks() {
        val piratesRules = PiratesRules()        
        val entries = entriesOf(cell(0, 0, 0, 1))
        
        assertNull(piratesRules.rowScore(0, 0, 2, entries))
    }

    @Test
    fun trickBidding_scores() {
        val trickBiddingRules = TrickBiddingRules()
        
        assertEquals(40, trickBiddingRules.score(bid = 2, tricks = 2))
        assertEquals(20, trickBiddingRules.score(bid = 0, tricks = 0))
        assertEquals(-20, trickBiddingRules.score(bid = 1, tricks = 3))
    }

    @Test
    fun trickBidding_roundCountDependsOnPlayers() {
        val trickBiddingRules = TrickBiddingRules()
        val empty = Entries()        
        
        assertEquals(20, trickBiddingRules.rowCount(3, empty))
        assertEquals(15, trickBiddingRules.rowCount(4, empty))
        assertEquals(12, trickBiddingRules.rowCount(5, empty))
        assertEquals(10, trickBiddingRules.rowCount(6, empty))
    }

    @Test
    fun pasch_upperBonusAtSixtyThree() {        
        val paschRules = PaschRules()
        val entries = entriesOf(
            cell(0, 0, 0, 3), cell(1, 0, 0, 6), cell(2, 0, 0, 9),
            cell(3, 0, 0, 12), cell(4, 0, 0, 15), cell(5, 0, 0, 18),
        )
        val bonusRow = PaschCategory.UPPER_BONUS.ordinal
        assertEquals(35, paschRules.rowScore(bonusRow, 0, 1, entries))
        assertEquals(63 + 35, paschRules.total(0, 1, entries))
    }

    @Test
    fun pasch_noBonusBelowThresholdOnceUpperPartIsComplete() {
        val paschRules = PaschRules()
        val entries = entriesOf(
            cell(0, 0, 0, 1), cell(1, 0, 0, 2), cell(2, 0, 0, 3),
            cell(3, 0, 0, 4), cell(4, 0, 0, 5), cell(5, 0, 0, 6),
        )
        val bonusRow = PaschCategory.UPPER_BONUS.ordinal
        assertEquals(0, paschRules.rowScore(bonusRow, 0, 1, entries))
    }

    @Test
    fun pasch_bonusRowStaysEmptyWhileUpperPartIsIncomplete() {
        val paschRules = PaschRules()
        val entries = entriesOf(cell(0, 0, 0, 3))
        
        assertNull(paschRules.rowScore(PaschCategory.UPPER_BONUS.ordinal, 0, 1, entries))
    }

    @Test
    fun pasch_extraFivesAreWorthOneHundredEach() {
        val paschRules = PaschRules()
        val extraRow = PaschCategory.EXTRA_BONUS.ordinal
        val entries = entriesOf(cell(extraRow, 0, 0, 2))
        
        assertEquals(200, paschRules.rowScore(extraRow, 0, 1, entries))
    }

    @Test
    fun pasch_bonusRowIsNotEditable() {
        val paschRules = PaschRules()
        val row = PaschCategory.UPPER_BONUS.ordinal

        assertEquals(PaschCategory.UPPER_BONUS, paschRules.paschCategory(row))
        assertEquals(FieldType.READONLY, paschRules.fieldType(row))
        assertEquals(FieldType.DEFAULT, paschRules.fieldType(PaschCategory.CHANCE.ordinal))
    }

    @Test
    fun openEnded_alwaysOffersOneEmptyRow() {
        val rummyRules =  RummyRules()
        
        assertEquals(1, rummyRules.rowCount(2, Entries()))
        assertEquals(4, rummyRules.rowCount(2, entriesOf(cell(2, 0, 1, 10))))
    }

    @Test
    fun rummy_sumsAndLowestWins() {
        val rummyRules =  RummyRules()
        val entries = entriesOf(
            cell(0, 0, 0, 10), cell(0, 0, 1, 0),
            cell(1, 0, 0, -5), cell(1, 0, 1, 30),
        )
        val totals = listOf(rummyRules.total(0, 2, entries), rummyRules.total(1, 2, entries))
        
        assertEquals(listOf(5, 30), totals)
        assertEquals(setOf(0), leaders(totals, rummyRules.optionBoolean("lowestWins"), hasEntries = true))
    }

    @Test
    fun sixtySix_hasTargetOfSeven() {
        val sixtySixRules =  SixtySixRules()
                        
        assertEquals(7, sixtySixRules.optionInt("targetScore"))
        assertEquals(3, sixtySixRules.maxValue(0, 0))
    }

    @Test
    fun leaders_returnsAllTiedPlayersAndNothingForEmptySheet() {
        assertEquals(setOf(1, 2), leaders(listOf(3, 5, 5), lowestWins = false, hasEntries = true))
        assertTrue(leaders(listOf(0, 0), lowestWins = false, hasEntries = false).isEmpty())
    }

    @Test
    fun gameTypeIds_roundTripAndUnknownFallsBackToFree() {
        GameType.entries.forEach { assertEquals(it, GameType.fromId(it.id)) }
        assertEquals(GameType.FREE, GameType.fromId("unbekannt"))
    }

    @Test
    fun everyGameTypeHasRules() {
        GameType.entries.forEach { assertEquals(it, rulesFor(it).type) }
    }
}
