package org.tabletennis.arena

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArenaAchievementsTest {
    private val ratings = SinglesRatings(RatedPlayer("a", 1200), RatedPlayer("b", 1700))

    @Test
    fun theLowerRatedWinnerMayBeOnEitherSide() {
        assertEquals("a", upsetRecipient("SINGLE", "FINISHED", "NORMAL", true, "A", ratings))
        val reversedPoints = SinglesRatings(RatedPlayer("a", 1700), RatedPlayer("b", 1200))
        assertEquals("b", upsetRecipient("SINGLE", "FINISHED", "NORMAL", true, "B", reversedPoints))
    }

    @Test
    fun theWinnerMustHaveAStrictlyLowerRating() {
        val tied = ratings.copy(b = ratings.b.copy(points = ratings.a.points))
        assertNull(upsetRecipient("SINGLE", "FINISHED", "NORMAL", true, "A", tied))
        assertNull(upsetRecipient("SINGLE", "FINISHED", "NORMAL", true, "B", ratings))
        assertNull(upsetRecipient("SINGLE", "FINISHED", "NORMAL", true, "A", null))
    }

    @Test
    fun aFinalSinglesResultWithAnActualWinnerCounts() {
        assertNull(upsetRecipient("DOUBLE", "FINISHED", "NORMAL", true, "A", ratings))
        assertNull(upsetRecipient("SINGLE", "LIVE", "NORMAL", true, "A", ratings))
        assertEquals("a", upsetRecipient("SINGLE", "FINISHED", "FORFEIT", true, "A", ratings))
        assertNull(upsetRecipient("SINGLE", "FINISHED", "CANCELLED", true, "A", ratings))
        assertNull(upsetRecipient("SINGLE", "FINISHED", "NORMAL", false, "A", ratings))
        assertNull(upsetRecipient("SINGLE", "FINISHED", "NORMAL", true, "DRAW", ratings))
    }
}
