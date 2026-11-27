package org.tabletennis.arena

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArenaFeaturesTest {
    @Test
    fun serviceTurnsSwitchEveryTwoPointsAndEveryPointAfterDeuce() {
        assertEquals(0, normalServiceTurn(0))
        assertEquals(0, normalServiceTurn(1))
        assertEquals(1, normalServiceTurn(2))
        assertEquals(9, normalServiceTurn(19))
        assertEquals(10, normalServiceTurn(20))
        assertEquals(11, normalServiceTurn(21))
    }

    @Test
    fun expediteUsesOnePointTurnsFromActivationPoint() {
        assertEquals(4, expediteStartTurn(7))
        assertEquals(4, serviceTurn(7, true, 7, 4))
        assertEquals(5, serviceTurn(8, true, 7, 4))
        assertEquals(6, serviceTurn(9, true, 7, 4))
    }

    @Test
    fun doublesCycleFollowsServerReceiverPartners() {
        val cycle = buildDoublesCycle("甲1", "乙1", listOf("甲1", "甲2"), listOf("乙1", "乙2"))
        assertNotNull(cycle)
        assertEquals(
            listOf(
                ServicePair("甲1", "乙1"),
                ServicePair("乙1", "甲2"),
                ServicePair("甲2", "乙2"),
                ServicePair("乙2", "甲1")
            ),
            cycle
        )
    }

    @Test
    fun teamLineupLocksExactParticipants() {
        val lineup = buildTeamLineup("TEAM_OLYMPIC", listOf("甲A", "甲B", "甲C"), listOf("乙X", "乙Y", "乙Z"))
        assertNotNull(lineup)
        assertEquals("甲B / 甲C 对 乙Y / 乙Z", lineup?.labels?.first())
        assertEquals(listOf("甲B", "甲C"), decodeParticipants(lineup?.participantsA?.first().orEmpty()))
    }

    @Test
    fun qrPayloadRoundTripsWithoutNetworkAddress() {
        val encoded = joinPayload("match-id", "4821")
        assertTrue(!encoded.contains("http"))
        assertEquals(JoinPayload("match-id", "4821"), parseJoinPayload(encoded))
    }

    @Test
    fun roundRobinCreatesEveryPairOnce() {
        val fixtures = buildRoundRobinFixtures(listOf("甲", "乙", "丙", "丁"), 1)
        assertEquals(6, fixtures.size)
        val pairs = fixtures.map { setOf(it.sideA, it.sideB) }
        assertEquals(pairs.size, pairs.distinct().size)
    }

    @Test
    fun knockoutBuildsAllBracketRounds() {
        val fixtures = buildKnockoutFixtures(listOf("1号", "2号", "3号", "4号", "5号"))
        assertEquals(7, fixtures.size)
        assertEquals(3, fixtures.maxOf { it.round })
        assertTrue(fixtures.any { it.status == "BYE" })
    }
}
