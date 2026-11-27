package org.tabletennis.arena

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal const val MATCH_LEVEL_CASUAL = "CASUAL"
internal const val MATCH_LEVEL_PROFESSIONAL = "PROFESSIONAL"

internal data class MatchEvent(
    val id: String = UUID.randomUUID().toString(),
    val type: String,
    val text: String,
    val actor: String = "",
    val actorId: String = "",
    val at: Long = System.currentTimeMillis(),
    val gameIndex: Int = 0,
    val scoreA: Int = 0,
    val scoreB: Int = 0
) {
    fun toJson() = JSONObject()
        .put("id", id)
        .put("type", type)
        .put("text", text)
        .put("actor", actor)
        .put("actorId", actorId)
        .put("at", at)
        .put("gameIndex", gameIndex)
        .put("scoreA", scoreA)
        .put("scoreB", scoreB)

    companion object {
        fun fromJson(value: JSONObject) = MatchEvent(
            id = value.optString("id", UUID.randomUUID().toString()),
            type = value.optString("type"),
            text = value.optString("text"),
            actor = value.optString("actor"),
            actorId = value.optString("actorId"),
            at = value.optLong("at", System.currentTimeMillis()),
            gameIndex = value.optInt("gameIndex"),
            scoreA = value.optInt("scoreA"),
            scoreB = value.optInt("scoreB")
        )
    }
}

internal data class ServicePair(val server: String, val receiver: String) {
    fun toJson() = JSONObject().put("server", server).put("receiver", receiver)

    companion object {
        fun fromJson(value: JSONObject) = ServicePair(
            server = value.optString("server"),
            receiver = value.optString("receiver")
        )
    }
}

internal data class TeamLineup(
    val labels: List<String>,
    val participantsA: List<String>,
    val participantsB: List<String>
)

internal fun requiredTeamPlayers(format: String): Int = if (format == "TEAM_CORBILLON") 2 else 3

internal fun buildTeamLineup(format: String, rosterA: List<String>, rosterB: List<String>): TeamLineup? {
    val required = requiredTeamPlayers(format)
    if (rosterA.size < required || rosterB.size < required) return null
    val a = rosterA.take(required)
    val b = rosterB.take(required)
    val legs = when (format) {
        "TEAM_CORBILLON" -> listOf(
            listOf(a[0]) to listOf(b[0]),
            listOf(a[1]) to listOf(b[1]),
            listOf(a[0], a[1]) to listOf(b[0], b[1]),
            listOf(a[0]) to listOf(b[1]),
            listOf(a[1]) to listOf(b[0])
        )
        "TEAM_OLYMPIC" -> listOf(
            listOf(a[1], a[2]) to listOf(b[1], b[2]),
            listOf(a[0]) to listOf(b[0]),
            listOf(a[2]) to listOf(b[2]),
            listOf(a[0]) to listOf(b[1]),
            listOf(a[1]) to listOf(b[0])
        )
        "TEAM_SEVEN" -> listOf(
            listOf(a[0]) to listOf(b[0]),
            listOf(a[1]) to listOf(b[1]),
            listOf(a[2]) to listOf(b[2]),
            listOf(a[0], a[1]) to listOf(b[0], b[1]),
            listOf(a[0]) to listOf(b[1]),
            listOf(a[2]) to listOf(b[0]),
            listOf(a[1]) to listOf(b[2])
        )
        else -> listOf(
            listOf(a[0]) to listOf(b[0]),
            listOf(a[1]) to listOf(b[1]),
            listOf(a[2]) to listOf(b[2]),
            listOf(a[0]) to listOf(b[1]),
            listOf(a[1]) to listOf(b[0])
        )
    }
    return TeamLineup(
        labels = legs.map { (left, right) -> "${left.joinToString(" / ")} 对 ${right.joinToString(" / ")}" },
        participantsA = legs.map { it.first.joinToString("\u001F") },
        participantsB = legs.map { it.second.joinToString("\u001F") }
    )
}

internal fun decodeParticipants(value: String): List<String> = value.split('\u001F').map(String::trim).filter(String::isNotBlank)

internal fun buildDoublesCycle(
    server: String,
    receiver: String,
    participantsA: List<String>,
    participantsB: List<String>
): List<ServicePair>? {
    if (participantsA.size != 2 || participantsB.size != 2) return null
    val serverSide = when (server) {
        in participantsA -> participantsA
        in participantsB -> participantsB
        else -> return null
    }
    val receiverSide = if (serverSide === participantsA) participantsB else participantsA
    if (receiver !in receiverSide) return null
    val serverPartner = serverSide.firstOrNull { it != server } ?: return null
    val receiverPartner = receiverSide.firstOrNull { it != receiver } ?: return null
    return listOf(
        ServicePair(server, receiver),
        ServicePair(receiver, serverPartner),
        ServicePair(serverPartner, receiverPartner),
        ServicePair(receiverPartner, server)
    )
}

internal fun alignCycleAtTurn(cycleFromCurrent: List<ServicePair>, turnIndex: Int): List<ServicePair> {
    if (cycleFromCurrent.size != 4) return cycleFromCurrent
    val offset = Math.floorMod(turnIndex, cycleFromCurrent.size)
    return List(cycleFromCurrent.size) { index -> cycleFromCurrent[Math.floorMod(index - offset, cycleFromCurrent.size)] }
}

internal fun normalServiceTurn(totalPoints: Int): Int = if (totalPoints < 20) totalPoints / 2 else 10 + totalPoints - 20

internal fun expediteStartTurn(totalPoints: Int): Int = if (totalPoints <= 0) 0 else normalServiceTurn(totalPoints - 1) + 1

internal fun serviceTurn(
    totalPoints: Int,
    expediteActive: Boolean,
    expediteBasePoints: Int,
    expediteBaseTurn: Int
): Int = if (expediteActive) expediteBaseTurn + (totalPoints - expediteBasePoints).coerceAtLeast(0) else normalServiceTurn(totalPoints)

internal data class JoinPayload(val matchId: String, val accessCode: String)

internal fun joinPayload(matchId: String, accessCode: String): String = "TTARENA1:$matchId:$accessCode"

internal fun parseJoinPayload(value: String): JoinPayload? {
    val parts = value.trim().split(':')
    if (parts.size != 3 || parts[0] != "TTARENA1" || !Regex("\\d{4}").matches(parts[2])) return null
    if (parts[1].isBlank()) return null
    return JoinPayload(parts[1], parts[2])
}

internal data class TournamentFixture(
    val id: String = UUID.randomUUID().toString(),
    val round: Int,
    val position: Int,
    val groupName: String = "",
    val sideA: String = "",
    val sideB: String = "",
    val matchId: String = "",
    val winner: String = "",
    val sourceA: String = "",
    val sourceB: String = "",
    val status: String = "WAITING"
) {
    fun toJson() = JSONObject()
        .put("id", id)
        .put("round", round)
        .put("position", position)
        .put("groupName", groupName)
        .put("sideA", sideA)
        .put("sideB", sideB)
        .put("matchId", matchId)
        .put("winner", winner)
        .put("sourceA", sourceA)
        .put("sourceB", sourceB)
        .put("status", status)

    companion object {
        fun fromJson(value: JSONObject) = TournamentFixture(
            id = value.optString("id", UUID.randomUUID().toString()),
            round = value.optInt("round", 1),
            position = value.optInt("position"),
            groupName = value.optString("groupName"),
            sideA = value.optString("sideA"),
            sideB = value.optString("sideB"),
            matchId = value.optString("matchId"),
            winner = value.optString("winner"),
            sourceA = value.optString("sourceA"),
            sourceB = value.optString("sourceB"),
            status = value.optString("status", "WAITING")
        )
    }
}

internal data class TournamentRecord(
    val id: String,
    val name: String,
    val format: String,
    val participants: List<String>,
    val gameFormat: String,
    val groupCount: Int = 1,
    val fixtures: List<TournamentFixture> = emptyList(),
    val status: String = "LIVE",
    val version: Int = 0,
    val createdBy: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toJson() = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("format", format)
        .put("participants", JSONArray(participants))
        .put("gameFormat", gameFormat)
        .put("groupCount", groupCount)
        .put("fixtures", JSONArray().also { array -> fixtures.forEach { array.put(it.toJson()) } })
        .put("status", status)
        .put("version", version)
        .put("createdBy", createdBy)
        .put("updatedAt", updatedAt)

    companion object {
        fun fromJson(value: JSONObject): TournamentRecord {
            val participantsJson = value.optJSONArray("participants") ?: JSONArray()
            val fixturesJson = value.optJSONArray("fixtures") ?: JSONArray()
            return TournamentRecord(
                id = value.optString("id", UUID.randomUUID().toString()),
                name = value.optString("name"),
                format = value.optString("format", "ROUND_ROBIN"),
                participants = (0 until participantsJson.length()).map { participantsJson.optString(it) }.filter(String::isNotBlank),
                gameFormat = value.optString("gameFormat", "BEST_OF_5"),
                groupCount = value.optInt("groupCount", 1).coerceAtLeast(1),
                fixtures = (0 until fixturesJson.length()).mapNotNull { fixturesJson.optJSONObject(it)?.let(TournamentFixture::fromJson) },
                status = value.optString("status", "LIVE"),
                version = value.optInt("version"),
                createdBy = value.optString("createdBy"),
                updatedAt = value.optLong("updatedAt", System.currentTimeMillis())
            )
        }

        fun fromServer(value: JSONObject): TournamentRecord {
            val state = value.optJSONObject("state") ?: value
            return fromJson(state).copy(
                version = value.optInt("version", state.optInt("version")),
                createdBy = value.optString("createdBy", state.optString("createdBy")),
                updatedAt = value.optLong("updatedAt", state.optLong("updatedAt", System.currentTimeMillis()))
            )
        }
    }
}

internal fun buildRoundRobinFixtures(participants: List<String>, groupCount: Int): List<TournamentFixture> {
    val groups = List(groupCount.coerceIn(1, participants.size.coerceAtLeast(1))) { mutableListOf<String>() }
    participants.forEachIndexed { index, player -> groups[index % groups.size].add(player) }
    val fixtures = mutableListOf<TournamentFixture>()
    groups.forEachIndexed { groupIndex, group ->
        val values = group.map<String, String?> { it }.toMutableList()
        if (values.size % 2 == 1) values.add(null)
        if (values.size < 2) return@forEachIndexed
        repeat(values.size - 1) { round ->
            for (index in 0 until values.size / 2) {
                val left = values[index]
                val right = values[values.lastIndex - index]
                if (left != null && right != null) {
                    fixtures += TournamentFixture(
                        round = round + 1,
                        position = fixtures.count { it.groupName == "${('A'.code + groupIndex).toChar()}组" && it.round == round + 1 },
                        groupName = "${('A'.code + groupIndex).toChar()}组",
                        sideA = left,
                        sideB = right,
                        status = "READY"
                    )
                }
            }
            val last = values.removeAt(values.lastIndex)
            values.add(1, last)
        }
    }
    return fixtures
}

internal fun buildKnockoutFixtures(participants: List<String>): List<TournamentFixture> {
    if (participants.size < 2) return emptyList()
    var bracketSize = 2
    while (bracketSize < participants.size) bracketSize *= 2
    var seedOrder = listOf(1, 2)
    while (seedOrder.size < bracketSize) {
        val sum = seedOrder.size * 2 + 1
        seedOrder = seedOrder.flatMap { listOf(it, sum - it) }
    }
    val seeded = seedOrder.map { seed -> participants.getOrNull(seed - 1).orEmpty() }
    val fixtures = mutableListOf<TournamentFixture>()
    for (index in 0 until bracketSize / 2) {
        val left = seeded[index * 2]
        val right = seeded[index * 2 + 1]
        fixtures += TournamentFixture(
            round = 1,
            position = index,
            sideA = left,
            sideB = right,
            winner = if (left.isBlank()) right else if (right.isBlank()) left else "",
            status = if (left.isBlank() || right.isBlank()) "BYE" else "READY"
        )
    }
    var fixturesInRound = bracketSize / 4
    var round = 2
    while (fixturesInRound >= 1) {
        repeat(fixturesInRound) { index ->
            val previous = fixtures.filter { it.round == round - 1 }
            fixtures += TournamentFixture(
                round = round,
                position = index,
                sourceA = previous[index * 2].id,
                sourceB = previous[index * 2 + 1].id
            )
        }
        fixturesInRound /= 2
        round += 1
    }
    return propagateKnockoutFixtures(fixtures)
}

internal fun propagateKnockoutFixtures(values: List<TournamentFixture>): List<TournamentFixture> {
    val fixtures = values.toMutableList()
    val maxRound = fixtures.maxOfOrNull { it.round } ?: return fixtures
    for (round in 2..maxRound) {
        fixtures.indices.filter { fixtures[it].round == round }.forEach { index ->
            val fixture = fixtures[index]
            val left = fixtures.firstOrNull { it.id == fixture.sourceA }?.winner.orEmpty()
            val right = fixtures.firstOrNull { it.id == fixture.sourceB }?.winner.orEmpty()
            val winner = when {
                left.isNotBlank() && right.isBlank() && fixtures.firstOrNull { it.id == fixture.sourceB }?.status == "BYE" -> left
                right.isNotBlank() && left.isBlank() && fixtures.firstOrNull { it.id == fixture.sourceA }?.status == "BYE" -> right
                else -> fixture.winner
            }
            fixtures[index] = fixture.copy(
                sideA = left,
                sideB = right,
                winner = winner,
                status = when {
                    winner.isNotBlank() -> "BYE"
                    left.isNotBlank() && right.isNotBlank() -> if (fixture.matchId.isBlank()) "READY" else fixture.status
                    else -> "WAITING"
                }
            )
        }
    }
    return fixtures
}
