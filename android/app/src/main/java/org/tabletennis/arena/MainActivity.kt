package org.tabletennis.arena

import android.animation.ValueAnimator
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.util.Base64
import android.util.LruCache
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SportsTennis
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val accessCodeRandom = SecureRandom()
private val punishmentRandom = SecureRandom()
private val punishmentTemplates = listOf(
    "发朋友圈，承认自己打不过%s",
    "10 个俯卧撑",
    "做正手挥拍动作同时绕球桌跑一圈",
    "做反手挥拍动作同时绕球桌跑一圈",
    "10 个蛙跳",
    "平板支撑一分钟"
)

private fun generateAccessCode(): String = (1000 + accessCodeRandom.nextInt(9000)).toString()

internal enum class Screen { LOGIN, REGISTER, SETUP, CLOUD, HOME, MATCHES, PLAYERS, ACHIEVEMENTS, ADMIN, CREATE, SCORE, TOURNAMENTS, CREATE_TOURNAMENT, SPECTATOR }

internal data class UserSession(val id: String, val username: String, val role: String, val token: String, val playerId: String = "") {
    fun toJson() = JSONObject().put("id", id).put("username", username).put("role", role).put("token", token).put("playerId", playerId)

    companion object {
        fun fromJson(value: String): UserSession {
            val json = JSONObject(value)
            return fromServer(json, json.optString("token"))
        }

        fun fromServer(json: JSONObject, token: String) = UserSession(
            json.optString("id"), json.optString("username"), json.optString("role", "USER"), token,
            json.optString("playerId").takeUnless { it == "null" }.orEmpty()
        )
    }
}

internal enum class PlayerChange { CREATE, KAIQIU_POINTS }

internal data class PlayerRecord(
    val id: String,
    val name: String,
    val club: String,
    val rating: Int,
    val totalMatches: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val winRate: Double = 0.0,
    val pointsFor: Int = 0,
    val pointsAgainst: Int = 0,
    val netPoints: Int = 0,
    val weekMatches: Int = 0,
    val weekWins: Int = 0,
    val weekLosses: Int = 0,
    val weekWinRate: Double = 0.0,
    val title: String = "",
    val kaiqiuPoints: Int? = null,
    val avatarRevision: String? = null,
    val formerNames: List<String> = emptyList(),
    val achievementDates: Map<PlayerAchievement, String> = emptyMap(),
    val pendingChange: PlayerChange? = null
) {
    companion object {
        fun fromJson(value: JSONObject) = PlayerRecord(
            id = value.optString("id"),
            name = value.optString("name"),
            club = value.optString("club"),
            rating = value.optInt("rating"),
            totalMatches = value.optInt("totalMatches"),
            wins = value.optInt("wins"),
            losses = value.optInt("losses"),
            winRate = value.optDouble("winRate"),
            pointsFor = value.optInt("pointsFor"),
            pointsAgainst = value.optInt("pointsAgainst"),
            netPoints = value.optInt("netPoints"),
            weekMatches = value.optInt("weekMatches"),
            weekWins = value.optInt("weekWins"),
            weekLosses = value.optInt("weekLosses", (value.optInt("weekMatches") - value.optInt("weekWins")).coerceAtLeast(0)),
            weekWinRate = value.optDouble("weekWinRate"),
            title = value.optString("title"),
            kaiqiuPoints = value.optString("kaiqiuPoints").toIntOrNull()?.takeIf { it >= 0 },
            avatarRevision = value.optString("avatarRevision").takeUnless { it.isBlank() || it == "null" },
            formerNames = jsonStrings(value.optJSONArray("formerNames")),
            achievementDates = PlayerAchievement.entries.mapNotNull { achievement ->
                value.optJSONObject("achievementDates")?.optString(achievement.name)
                    ?.takeUnless { it.isBlank() || it == "null" }?.let { achievement to it }
            }.toMap(),
            pendingChange = PlayerChange.entries.firstOrNull { it.name == value.optString("pendingChange") }
        )
    }
}

private fun jsonStrings(array: JSONArray?): List<String> =
    if (array == null) emptyList() else (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }

private fun SinglesRatings.toJson() = JSONObject()
    .put("a", JSONObject().put("id", a.id).put("points", a.points))
    .put("b", JSONObject().put("id", b.id).put("points", b.points))

private fun readSinglesRatings(json: JSONObject): SinglesRatings? {
    fun player(key: String): RatedPlayer? {
        val item = json.optJSONObject(key) ?: return null
        val id = item.optString("id").takeIf { it.isNotBlank() } ?: return null
        val points = item.optString("points").toIntOrNull()?.takeIf { it >= 0 } ?: return null
        return RatedPlayer(id, points)
    }
    val a = player("a") ?: return null
    val b = player("b") ?: return null
    return SinglesRatings(a, b)
}

internal data class GameScore(val a: Int = 0, val b: Int = 0, val finishedAt: Long = 0L) {
    fun toJson() = JSONObject().put("a", a).put("b", b).put("finishedAt", finishedAt.takeIf { it > 0 })

    companion object {
        fun fromJson(value: JSONObject) = GameScore(value.optInt("a"), value.optInt("b"), value.optLong("finishedAt"))
    }
}

internal data class TeamLegResult(val index: Int, val winner: String, val scores: List<GameScore>, val finishedAt: Long) {
    fun toJson() = JSONObject().put("index", index).put("winner", winner).put("finishedAt", finishedAt)
        .put("scores", JSONArray(scores.map(GameScore::toJson)))

    companion object {
        fun fromJson(value: JSONObject) = TeamLegResult(
            value.optInt("index"), value.optString("winner"), readGameScores(value.optJSONArray("scores")), value.optLong("finishedAt")
        )
    }
}

internal data class ServiceFault(val player: String, val at: Long) {
    fun toJson() = JSONObject().put("player", player).put("at", at)

    companion object {
        fun fromJson(value: JSONObject) = ServiceFault(value.optString("player"), value.optLong("at"))
    }
}

private fun readGameScores(array: JSONArray?): List<GameScore> =
    if (array == null) emptyList()
    else (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let(GameScore::fromJson) }

internal data class MatchRecord(
    val id: String,
    val eventName: String,
    val tableNo: String,
    val mode: String,
    val format: String,
    val sideA: String,
    val sideB: String,
    val sideAPlayers: List<String> = emptyList(),
    val sideBPlayers: List<String> = emptyList(),
    val gameScores: List<GameScore> = listOf(GameScore()),
    val currentGame: Int = 0,
    val setsA: Int = 0,
    val setsB: Int = 0,
    val firstServer: String = "A",
    val teamLegIndex: Int = 0,
    val teamWinsA: Int = 0,
    val teamWinsB: Int = 0,
    val teamLegs: List<String> = emptyList(),
    val teamResults: List<String> = emptyList(),
    val status: String = "LIVE",
    val winner: String = "",
    val version: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
    val accessCode: String = "",
    val accessGranted: Boolean = false,
    val hasAccessCode: Boolean = accessCode.isNotBlank(),
    val joinToken: String = "",
    val createdBy: String = "",
    val totalPointsA: Int = 0,
    val totalPointsB: Int = 0,
    val forcedEnd: Boolean = false,
    val penaltyLoser: String = "",
    val penaltyName: String = "",
    val penaltyBy: String = "",
    val penaltyDrawnAt: Long = 0L,
    val matchLevel: String = MATCH_LEVEL_CASUAL,
    val finishType: String = "",
    val finishReason: String = "",
    val forceTieDecision: String = "",
    val resultConfirmed: Boolean = false,
    val resultConfirmedBy: String = "",
    val resultConfirmedAt: Long = 0L,
    val timeoutAUsed: Boolean = false,
    val timeoutBUsed: Boolean = false,
    val activeTimeoutSide: String = "",
    val timeoutStartedAt: Long = 0L,
    val timeoutEndsAt: Long = 0L,
    val timeoutStartedBy: String = "",
    val intervalPromptId: String = "",
    val intervalAfterGame: Int = 0,
    val intervalEndsAt: Long = 0L,
    val intervalStartedBy: String = "",
    val gameStartedAt: Long = 0L,
    val gamePausedMillis: Long = 0L,
    val expediteActive: Boolean = false,
    val expediteBasePoints: Int = 0,
    val expediteBaseTurn: Int = 0,
    val expediteReturns: Int = 0,
    val serviceCycle: List<ServicePair> = emptyList(),
    val previousServiceCycle: List<ServicePair> = emptyList(),
    val legFirstServer: String = "A",
    val serviceSetupRequired: Boolean = false,
    val endsChanged: Boolean = false,
    val teamParticipantsA: List<String> = emptyList(),
    val teamParticipantsB: List<String> = emptyList(),
    val checkInA: Boolean = false,
    val checkInB: Boolean = false,
    val callStatus: String = "WAITING",
    val tournamentId: String = "",
    val tournamentRound: Int = 0,
    val tournamentSlot: Int = 0,
    val events: List<MatchEvent> = emptyList(),
    val completedTeamLegs: List<TeamLegResult> = emptyList(),
    val serviceFaults: List<ServiceFault> = emptyList(),
    val openingKaiqiuRatings: SinglesRatings? = null
) {
    fun requiredGames(): Int = when (format) {
        "ONE" -> 1
        "BEST_OF_3" -> 2
        "BEST_OF_5", "TEAM_SWAYTHLING", "TEAM_CORBILLON", "TEAM_OLYMPIC" -> 3
        "BEST_OF_7", "TEAM_SEVEN" -> 4
        else -> 2
    }

    fun teamTarget(): Int = if (format == "TEAM_SEVEN") 4 else 3

    fun currentPoints(): GameScore = gameScores.getOrElse(currentGame) { GameScore() }

    fun currentLegLabel(): String = teamLegs.getOrElse(teamLegIndex) { "待定" }

    fun isProfessional(): Boolean = matchLevel == MATCH_LEVEL_PROFESSIONAL

    fun upsetRecipient(): String? = upsetRecipient(
        mode, status, finishType, !isProfessional() || resultConfirmed, winner, openingKaiqiuRatings
    )

    fun currentParticipants(side: String): List<String> {
        if (mode != "TEAM") return if (side == "A") sideAPlayers else sideBPlayers
        val source = if (side == "A") teamParticipantsA else teamParticipantsB
        return source.getOrNull(teamLegIndex)?.let(::decodeParticipants).orEmpty()
    }

    fun isCurrentDoubles(): Boolean = mode == "DOUBLE" || (mode == "TEAM" && currentParticipants("A").size == 2 && currentParticipants("B").size == 2)

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("eventName", eventName)
        put("tableNo", tableNo)
        put("mode", mode)
        put("format", format)
        put("sideA", sideA)
        put("sideB", sideB)
        put("sideAPlayers", JSONArray(sideAPlayers))
        put("sideBPlayers", JSONArray(sideBPlayers))
        put("gameScores", JSONArray(gameScores.map(GameScore::toJson)))
        put("currentGame", currentGame)
        put("setsA", setsA)
        put("setsB", setsB)
        put("firstServer", firstServer)
        put("teamLegIndex", teamLegIndex)
        put("teamWinsA", teamWinsA)
        put("teamWinsB", teamWinsB)
        put("teamLegs", JSONArray(teamLegs))
        put("teamResults", JSONArray(teamResults))
        put("completedTeamLegs", JSONArray(completedTeamLegs.map(TeamLegResult::toJson)))
        put("serviceFaults", JSONArray(serviceFaults.map(ServiceFault::toJson)))
        put("status", status)
        put("winner", winner)
        put("version", version)
        put("updatedAt", updatedAt)
        put("accessCode", accessCode)
        put("accessGranted", accessGranted)
        put("hasAccessCode", hasAccessCode)
        put("joinToken", joinToken)
        put("createdBy", createdBy)
        put("totalPointsA", totalPointsA)
        put("totalPointsB", totalPointsB)
        put("forcedEnd", forcedEnd)
        put("penaltyLoser", penaltyLoser)
        put("penaltyName", penaltyName)
        put("penaltyBy", penaltyBy)
        put("penaltyDrawnAt", penaltyDrawnAt)
        put("matchLevel", matchLevel)
        put("finishType", finishType)
        put("finishReason", finishReason)
        put("forceTieDecision", forceTieDecision)
        put("resultConfirmed", resultConfirmed)
        put("resultConfirmedBy", resultConfirmedBy)
        put("resultConfirmedAt", resultConfirmedAt)
        put("timeoutAUsed", timeoutAUsed)
        put("timeoutBUsed", timeoutBUsed)
        put("activeTimeoutSide", activeTimeoutSide)
        put("timeoutStartedAt", timeoutStartedAt)
        put("timeoutEndsAt", timeoutEndsAt)
        put("timeoutStartedBy", timeoutStartedBy)
        put("intervalPromptId", intervalPromptId)
        put("intervalAfterGame", intervalAfterGame)
        put("intervalEndsAt", intervalEndsAt)
        put("intervalStartedBy", intervalStartedBy)
        put("gameStartedAt", gameStartedAt)
        put("gamePausedMillis", gamePausedMillis)
        put("expediteActive", expediteActive)
        put("expediteBasePoints", expediteBasePoints)
        put("expediteBaseTurn", expediteBaseTurn)
        put("expediteReturns", expediteReturns)
        put("serviceCycle", JSONArray().also { array -> serviceCycle.forEach { array.put(it.toJson()) } })
        put("previousServiceCycle", JSONArray().also { array -> previousServiceCycle.forEach { array.put(it.toJson()) } })
        put("legFirstServer", legFirstServer)
        put("serviceSetupRequired", serviceSetupRequired)
        put("endsChanged", endsChanged)
        put("teamParticipantsA", JSONArray(teamParticipantsA))
        put("teamParticipantsB", JSONArray(teamParticipantsB))
        put("checkInA", checkInA)
        put("checkInB", checkInB)
        put("callStatus", callStatus)
        put("tournamentId", tournamentId)
        put("tournamentRound", tournamentRound)
        put("tournamentSlot", tournamentSlot)
        put("openingKaiqiuRatings", openingKaiqiuRatings?.toJson() ?: JSONObject.NULL)
        put("events", JSONArray().also { array -> events.forEach { array.put(it.toJson()) } })
    }

    companion object {
        private fun strings(json: JSONObject, key: String): List<String> {
            val array = json.optJSONArray(key) ?: return emptyList()
            return (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }
        }

        private fun servicePairs(json: JSONObject, key: String): List<ServicePair> {
            val array = json.optJSONArray(key) ?: return emptyList()
            return (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let(ServicePair::fromJson) }
                .filter { it.server.isNotBlank() && it.receiver.isNotBlank() }
        }

        private fun events(json: JSONObject): List<MatchEvent> {
            val array = json.optJSONArray("events") ?: return emptyList()
            return (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let(MatchEvent::fromJson) }
        }

        fun fromJson(json: JSONObject): MatchRecord {
            val gameArray = json.optJSONArray("gameScores") ?: JSONArray().put(JSONObject().put("a", json.optInt("scoreA")).put("b", json.optInt("scoreB")))
            val games = readGameScores(gameArray).ifEmpty { listOf(GameScore()) }
            val legArray = json.optJSONArray("completedTeamLegs") ?: JSONArray()
            val faultArray = json.optJSONArray("serviceFaults") ?: JSONArray()
            return MatchRecord(
                id = json.optString("id", UUID.randomUUID().toString()),
                eventName = json.optString("eventName"),
                tableNo = json.optString("tableNo"),
                mode = json.optString("mode", "SINGLE"),
                format = json.optString("format", "BEST_OF_3"),
                sideA = json.optString("sideA", "甲方"),
                sideB = json.optString("sideB", "乙方"),
                sideAPlayers = strings(json, "sideAPlayers"),
                sideBPlayers = strings(json, "sideBPlayers"),
                gameScores = games,
                currentGame = json.optInt("currentGame", 0).coerceIn(0, games.lastIndex),
                setsA = json.optInt("setsA"),
                setsB = json.optInt("setsB"),
                firstServer = json.optString("firstServer", "A"),
                teamLegIndex = json.optInt("teamLegIndex"),
                teamWinsA = json.optInt("teamWinsA"),
                teamWinsB = json.optInt("teamWinsB"),
                teamLegs = strings(json, "teamLegs"),
                teamResults = strings(json, "teamResults"),
                status = json.optString("status", "LIVE"),
                winner = json.optString("winner"),
                version = json.optInt("version"),
                updatedAt = json.optLong("updatedAt", System.currentTimeMillis()),
                accessCode = json.optString("accessCode"),
                accessGranted = json.optBoolean("accessGranted"),
                hasAccessCode = json.optBoolean("hasAccessCode", json.optString("accessCode").isNotBlank()),
                joinToken = json.optString("joinToken"),
                createdBy = json.optString("createdBy"),
                totalPointsA = json.optInt("totalPointsA"),
                totalPointsB = json.optInt("totalPointsB"),
                forcedEnd = json.optBoolean("forcedEnd"),
                penaltyLoser = json.optString("penaltyLoser"),
                penaltyName = json.optString("penaltyName"),
                penaltyBy = json.optString("penaltyBy"),
                penaltyDrawnAt = json.optLong("penaltyDrawnAt"),
                matchLevel = json.optString("matchLevel", MATCH_LEVEL_CASUAL),
                finishType = json.optString("finishType", if (json.optBoolean("forcedEnd")) "FORCED" else if (json.optString("status") == "FINISHED") "NORMAL" else ""),
                finishReason = json.optString("finishReason"),
                forceTieDecision = json.optString("forceTieDecision"),
                resultConfirmed = json.optBoolean("resultConfirmed"),
                resultConfirmedBy = json.optString("resultConfirmedBy"),
                resultConfirmedAt = json.optLong("resultConfirmedAt"),
                timeoutAUsed = json.optBoolean("timeoutAUsed"),
                timeoutBUsed = json.optBoolean("timeoutBUsed"),
                activeTimeoutSide = json.optString("activeTimeoutSide"),
                timeoutStartedAt = json.optLong("timeoutStartedAt"),
                timeoutEndsAt = json.optLong("timeoutEndsAt"),
                timeoutStartedBy = json.optString("timeoutStartedBy"),
                intervalPromptId = json.optString("intervalPromptId"),
                intervalAfterGame = json.optInt("intervalAfterGame"),
                intervalEndsAt = json.optLong("intervalEndsAt"),
                intervalStartedBy = json.optString("intervalStartedBy"),
                gameStartedAt = json.optLong("gameStartedAt"),
                gamePausedMillis = json.optLong("gamePausedMillis"),
                expediteActive = json.optBoolean("expediteActive"),
                expediteBasePoints = json.optInt("expediteBasePoints"),
                expediteBaseTurn = json.optInt("expediteBaseTurn"),
                expediteReturns = json.optInt("expediteReturns"),
                serviceCycle = servicePairs(json, "serviceCycle"),
                previousServiceCycle = servicePairs(json, "previousServiceCycle"),
                legFirstServer = json.optString("legFirstServer", json.optString("firstServer", "A")),
                serviceSetupRequired = json.optBoolean("serviceSetupRequired"),
                endsChanged = json.optBoolean("endsChanged"),
                teamParticipantsA = strings(json, "teamParticipantsA"),
                teamParticipantsB = strings(json, "teamParticipantsB"),
                checkInA = json.optBoolean("checkInA"),
                checkInB = json.optBoolean("checkInB"),
                callStatus = json.optString("callStatus", "WAITING"),
                tournamentId = json.optString("tournamentId"),
                tournamentRound = json.optInt("tournamentRound"),
                tournamentSlot = json.optInt("tournamentSlot"),
                events = events(json),
                completedTeamLegs = (0 until legArray.length()).mapNotNull { legArray.optJSONObject(it)?.let(TeamLegResult::fromJson) },
                serviceFaults = (0 until faultArray.length()).mapNotNull { faultArray.optJSONObject(it)?.let(ServiceFault::fromJson) },
                openingKaiqiuRatings = json.optJSONObject("openingKaiqiuRatings")?.let(::readSinglesRatings)
            )
        }

        fun fromServer(json: JSONObject): MatchRecord {
            val state = json.optJSONObject("state") ?: json
            return fromJson(state).copy(
                version = json.optInt("version", state.optInt("version")),
                createdBy = json.optString("createdBy", state.optString("createdBy")),
                hasAccessCode = json.optBoolean("hasAccessCode", state.optBoolean("hasAccessCode")),
                accessGranted = json.optBoolean("accessGranted"),
                joinToken = json.optString("joinToken", state.optString("joinToken"))
            )
        }
    }
}

private class LocalStore(private val context: Context) {
    private val settings = context.getSharedPreferences("arena_settings", Context.MODE_PRIVATE)
    private var prefs = dataFor(serverUrl())

    private fun dataFor(origin: String): android.content.SharedPreferences {
        val hash = MessageDigest.getInstance("SHA-256").digest(origin.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return context.getSharedPreferences("arena_data_$hash", Context.MODE_PRIVATE)
    }

    fun session(): UserSession? = settings.getString("session", null)?.let { runCatching { UserSession.fromJson(it) }.getOrNull() }

    fun sessionOrigin(): String? = settings.getString("session_origin", null)

    fun serverUrl(): String = settings.getString("server_url", null).orEmpty()

    fun saveServerUrl(value: String) {
        prefs = dataFor(value)
        settings.edit().putString("server_url", value).apply()
    }

    fun saveSession(value: UserSession?, origin: String) {
        settings.edit().apply {
            if (value == null) remove("session").remove("session_origin")
            else putString("session", value.toJson().toString()).putString("session_origin", origin)
        }.apply()
    }

    fun matches(): List<MatchRecord> {
        val array = runCatching { JSONArray(prefs.getString("matches", "[]")) }.getOrElse { JSONArray() }
        return (0 until array.length()).mapNotNull { runCatching { MatchRecord.fromJson(array.getJSONObject(it)) }.getOrNull() }
    }

    fun saveMatches(values: List<MatchRecord>) {
        val array = JSONArray()
        values.forEach { array.put(it.toJson()) }
        prefs.edit().putString("matches", array.toString()).apply()
    }

    fun players(): List<PlayerRecord> {
        val array = runCatching { JSONArray(prefs.getString("players", "[]")) }.getOrElse { JSONArray() }
        return (0 until array.length()).mapNotNull {
            val value = array.optJSONObject(it) ?: return@mapNotNull null
            PlayerRecord.fromJson(value)
        }
    }

    fun savePlayers(values: List<PlayerRecord>) {
        val array = JSONArray()
        values.forEach {
            array.put(JSONObject().put("id", it.id).put("name", it.name).put("club", it.club).put("rating", it.rating)
                .put("totalMatches", it.totalMatches).put("wins", it.wins).put("losses", it.losses)
                .put("winRate", it.winRate).put("pointsFor", it.pointsFor).put("pointsAgainst", it.pointsAgainst)
                .put("netPoints", it.netPoints).put("weekMatches", it.weekMatches).put("weekWins", it.weekWins)
                .put("weekLosses", it.weekLosses)
                .put("weekWinRate", it.weekWinRate).put("title", it.title)
                .put("kaiqiuPoints", it.kaiqiuPoints ?: JSONObject.NULL)
                .put("avatarRevision", it.avatarRevision ?: JSONObject.NULL)
                .put("formerNames", JSONArray(it.formerNames))
                .put("pendingChange", it.pendingChange?.name)
                .put("achievementDates", JSONObject().apply {
                    it.achievementDates.forEach { (achievement, at) -> put(achievement.name, at) }
                }))
        }
        prefs.edit().putString("players", array.toString()).apply()
    }

    fun tournaments(): List<TournamentRecord> {
        val array = runCatching { JSONArray(prefs.getString("tournaments", "[]")) }.getOrElse { JSONArray() }
        return (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let(TournamentRecord::fromJson) }
    }

    fun saveTournaments(values: List<TournamentRecord>) {
        val array = JSONArray()
        values.forEach { array.put(it.toJson()) }
        prefs.edit().putString("tournaments", array.toString()).apply()
    }

    fun dirtyMatchIds(): Set<String> = prefs.getStringSet("dirty_match_ids", emptySet()).orEmpty()

    fun saveDirtyMatchIds(values: Set<String>) {
        prefs.edit().putStringSet("dirty_match_ids", values).apply()
    }

    fun deletedMatchIds(): Set<String> = prefs.getStringSet("deleted_match_ids", emptySet()).orEmpty()

    fun saveDeletedMatchIds(values: Set<String>) {
        prefs.edit().putStringSet("deleted_match_ids", values).apply()
    }

    fun voiceEnabled(): Boolean = settings.getBoolean("voice_enabled", false)

    fun saveVoiceEnabled(value: Boolean) {
        settings.edit().putBoolean("voice_enabled", value).apply()
    }
}

internal class ApiError(val status: Int, message: String, val match: JSONObject? = null) : Exception(message)

private fun normalizedServerUrl(value: String): String? = runCatching {
    val input = value.trim().trimEnd('/')
    val uri = URI(input)
    require(uri.scheme.equals("https", true) && !uri.host.isNullOrBlank())
    require(uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null && uri.port in -1..65535 && uri.port != 0)
    val path = uri.normalize().rawPath
    require(!path.startsWith("//") && path.split('/').none { it == ".." })
    "https://${uri.rawAuthority.lowercase(Locale.ROOT)}$path"
}.getOrNull()

internal fun connectionError(error: Throwable, fallback: String): String = when (error) {
    is ApiError -> error.message ?: fallback
    is IOException -> "无法连接云端，请检查网络或云端地址"
    else -> fallback
}

private class ApiClient(private val baseUrl: String) {
    private suspend fun request(path: String, method: String, token: String?, payload: JSONObject? = null): JSONObject = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) throw IOException("Missing server URL")
        val connection = URL("${baseUrl.trimEnd('/')}/${path.trimStart('/')}").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 6000
            connection.readTimeout = 8000
            connection.setRequestProperty("Accept", "application/json")
            if (!token.isNullOrBlank()) connection.setRequestProperty("Authorization", "Bearer $token")
            if (payload != null) {
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.doOutput = true
                connection.outputStream.use { it.write(payload.toString().toByteArray(StandardCharsets.UTF_8)) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (status !in 200..299) throw ApiError(status, json?.optString("error", "云端请求失败") ?: "云端请求失败", json?.optJSONObject("match"))
            json ?: throw IOException("Unexpected response format")
        } finally {
            connection.disconnect()
        }
    }

    suspend fun status(): JSONObject {
        val status = request("api/auth/status", "GET", null)
        if (status.opt("needsSetup") !is Boolean) throw IOException("Unrecognized service")
        return status
    }

    suspend fun login(username: String, password: String) = request("api/auth/login", "POST", null, JSONObject().put("username", username).put("password", password))

    suspend fun register(username: String, password: String, points: Int, key: String?) = request(
        if (key == null) "api/auth/register" else "api/auth/register-admin", "POST", null,
        JSONObject().put("username", username).put("password", password).put("kaiqiuPoints", points).put("setupCode", key)
    )

    suspend fun me(token: String) = request("api/me", "GET", token).getJSONObject("user")

    suspend fun achievements(token: String) = request("api/achievements", "GET", token)

    suspend fun administratorKey(token: String) = request("api/admin/registration-keys", "POST", token, JSONObject()).getString("key")

    suspend fun editPlayer(token: String, id: String?, input: JSONObject) = request(
        if (id == null) "api/players" else "api/players/${android.net.Uri.encode(id)}",
        if (id == null) "POST" else "PATCH", token, input
    )

    suspend fun deletePlayer(token: String, id: String) = request("api/players/${android.net.Uri.encode(id)}", "DELETE", token)

    suspend fun avatar(token: String, id: String) =
        request("api/players/${android.net.Uri.encode(id)}/avatar", "GET", token).getString("avatar")

    suspend fun dashboard(token: String) = request("api/dashboard", "GET", token)

    suspend fun players(token: String) = request("api/players", "GET", token)

    suspend fun addPlayer(token: String, player: PlayerRecord): JSONObject = request("api/players", "POST", token,
        JSONObject().put("id", player.id).put("name", player.name).put("club", player.club).put("rating", player.rating)
            .put("kaiqiuPoints", player.kaiqiuPoints ?: JSONObject.NULL)).getJSONObject("player")

    suspend fun updateKaiqiuPoints(token: String, player: PlayerRecord): JSONObject = request(
        "api/players/${android.net.Uri.encode(player.id)}", "PATCH", token,
        JSONObject().put("kaiqiuPoints", player.kaiqiuPoints ?: JSONObject.NULL)
    ).getJSONObject("player")

    suspend fun matches(token: String) = request("api/matches", "GET", token)

    suspend fun match(token: String, id: String) = request("api/matches/$id", "GET", token)

    suspend fun deleteMatch(token: String, id: String) = request("api/matches/${android.net.Uri.encode(id)}", "DELETE", token)

    suspend fun joinMatch(token: String, id: String, accessCode: String) = request(
        "api/matches/$id/join",
        "POST",
        token,
        JSONObject().put("password", accessCode)
    )

    suspend fun sync(token: String, match: MatchRecord) = request(
        "api/matches/sync",
        "POST",
        token,
        JSONObject().put("id", match.id).put("clientVersion", match.version).put("joinToken", match.joinToken).put("state", match.toJson())
    )

    suspend fun tournaments(token: String) = request("api/tournaments", "GET", token)

    suspend fun syncTournament(token: String, tournament: TournamentRecord) = request(
        "api/tournaments/sync",
        "POST",
        token,
        JSONObject().put("id", tournament.id).put("clientVersion", tournament.version).put("state", tournament.toJson())
    )
}

internal data class PendingConflict(val local: MatchRecord, val remote: MatchRecord)

internal class ArenaState(context: Context) {
    private val store = LocalStore(context)
    var serverUrl by mutableStateOf(store.serverUrl())
        private set
    private val api get() = ApiClient(serverUrl)
    var session by mutableStateOf(store.session()?.takeIf { it.token.isNotBlank() && store.sessionOrigin() == serverUrl })
    var screen by mutableStateOf(if (session == null) Screen.LOGIN else homeScreen())
    var deletedMatchIds by mutableStateOf(store.deletedMatchIds())
        private set
    var matches by mutableStateOf(store.matches().filterNot { it.id in deletedMatchIds })
    var players by mutableStateOf(store.players())
    var tournaments by mutableStateOf(store.tournaments())
    var online by mutableStateOf(false)
    var cloudReachable by mutableStateOf(false)
        private set
    var checkingCloud by mutableStateOf(false)
        private set
    var loadingInitialRoster by mutableStateOf(false)
        private set
    var celebration by mutableStateOf<LoginCelebration?>(null)
        private set
    var achievementProfile by mutableStateOf<AchievementProfile?>(null)
        private set
    var showFinishedMatches by mutableStateOf(false)
    var scoreLandscape by mutableStateOf(false)
    private var cloudReturn = Screen.LOGIN
    private var scoreReturn = Screen.HOME
    private var spectatorReturn = Screen.SCORE
    private var weeklyLosers = emptyList<String>()
    var message by mutableStateOf("")
    var selectedMatchId by mutableStateOf<String?>(null)
    var pendingJoinMatchId by mutableStateOf<String?>(null)
    var passwordNoticeMatchId by mutableStateOf<String?>(null)
    var penaltyNoticeMatchId by mutableStateOf<String?>(null)
    var resultNoticeMatchId by mutableStateOf<String?>(null)
    var selectedTournamentId by mutableStateOf<String?>(null)
    var pendingConflict by mutableStateOf<PendingConflict?>(null)
    var syncStatus by mutableStateOf<Map<String, String>>(emptyMap())
    var lastSyncAt by mutableStateOf<Map<String, Long>>(emptyMap())
    var voiceEnabled by mutableStateOf(store.voiceEnabled())
    private var dirtyMatchIds = (store.dirtyMatchIds() - deletedMatchIds).toMutableSet()
    private val undoStack = mutableMapOf<String, MutableList<MatchRecord>>()
    private val syncMutexes = mutableMapOf<String, Mutex>()
    private val playerSyncMutex = Mutex()
    private val avatars = LruCache<String, Bitmap>(64)

    fun canManagePlayers(): Boolean = session?.let { it.token.isNotBlank() && it.role == "ADMIN" } == true

    fun homeScreen(): Screen = if (canManagePlayers()) Screen.HOME else Screen.PLAYERS

    fun clearCelebration() { celebration = null }

    private fun preserveLocalAccess(remote: MatchRecord, local: MatchRecord?): MatchRecord {
        if (local == null) return remote
        return remote.copy(
            accessCode = local.accessCode,
            accessGranted = local.accessGranted || remote.accessGranted,
            hasAccessCode = remote.hasAccessCode || local.hasAccessCode,
            joinToken = local.joinToken
        )
    }

    private fun setSyncStatus(id: String, value: String) {
        syncStatus = syncStatus + (id to value)
    }

    private fun markDirty(id: String) {
        dirtyMatchIds.add(id)
        store.saveDirtyMatchIds(dirtyMatchIds)
        setSyncStatus(id, if (online) "PENDING" else "OFFLINE")
    }

    private fun markClean(id: String) {
        dirtyMatchIds.remove(id)
        store.saveDirtyMatchIds(dirtyMatchIds)
        setSyncStatus(id, "SYNCED")
        lastSyncAt = lastSyncAt + (id to System.currentTimeMillis())
    }

    private fun commit(next: MatchRecord, dirty: Boolean = true) {
        if (next.id in deletedMatchIds) return
        matches = (matches.filterNot { it.id == next.id } + next).sortedByDescending { it.updatedAt }
        store.saveMatches(matches)
        if (dirty) markDirty(next.id)
    }

    private fun removeDeletedMatches(ids: Set<String>) {
        val newlyDeleted = ids - deletedMatchIds
        if (newlyDeleted.isEmpty()) return
        deletedMatchIds = deletedMatchIds + newlyDeleted
        store.saveDeletedMatchIds(deletedMatchIds)
        val remaining = matches.filterNot { it.id in newlyDeleted }
        if (remaining.size != matches.size) {
            matches = remaining
            store.saveMatches(matches)
        }
        if (dirtyMatchIds.removeAll(newlyDeleted)) store.saveDirtyMatchIds(dirtyMatchIds)
        undoStack.keys.removeAll(newlyDeleted)
        syncStatus = syncStatus - newlyDeleted
        lastSyncAt = lastSyncAt - newlyDeleted
        if (pendingConflict?.local?.id in newlyDeleted) pendingConflict = null
        if (pendingJoinMatchId in newlyDeleted) pendingJoinMatchId = null
        if (passwordNoticeMatchId in newlyDeleted) passwordNoticeMatchId = null
        if (penaltyNoticeMatchId in newlyDeleted) penaltyNoticeMatchId = null
        if (resultNoticeMatchId in newlyDeleted) resultNoticeMatchId = null
        if (selectedMatchId in newlyDeleted) {
            selectedMatchId = null
            scoreLandscape = false
            if (screen == Screen.SCORE || screen == Screen.SPECTATOR) {
                screen = if (canManagePlayers()) Screen.MATCHES else Screen.PLAYERS
                message = "对局已删除"
            }
        }
    }

    private fun event(match: MatchRecord, type: String, text: String, score: GameScore = match.currentPoints()): MatchEvent = MatchEvent(
        type = type,
        text = text,
        actor = session?.username.orEmpty(),
        actorId = session?.id.orEmpty(),
        gameIndex = match.currentGame,
        scoreA = score.a,
        scoreB = score.b
    )

    suspend fun initialize() {
        if (serverUrl.isBlank()) return
        try {
            checkingCloud = true
            val target = serverUrl
            val result = ApiClient(target).status()
            if (target != serverUrl) return
            updateCloudStatus(result)
            if (session?.token?.isNotBlank() == true) refresh()
        } catch (error: IOException) {
            if (!cloudReachable) online = false
        } catch (error: ApiError) {
            if (!cloudReachable) online = false
        } finally {
            checkingCloud = false
        }
    }

    private fun updateCloudStatus(result: JSONObject) {
        if (result.opt("needsSetup") !is Boolean) return
        cloudReachable = true
    }

    fun openCloud() {
        cloudReturn = screen
        screen = Screen.CLOUD
    }

    fun goBack() {
        screen = when (screen) {
            Screen.REGISTER, Screen.SETUP -> Screen.LOGIN
            Screen.CLOUD -> if (session == null) Screen.LOGIN else cloudReturn
            Screen.SPECTATOR -> spectatorReturn
            Screen.SCORE -> if (scoreLandscape) {
                scoreLandscape = false
                Screen.SCORE
            } else scoreReturn
            Screen.CREATE_TOURNAMENT -> Screen.TOURNAMENTS
            Screen.TOURNAMENTS -> if (selectedTournamentId != null) {
                selectedTournamentId = null
                Screen.TOURNAMENTS
            } else homeScreen()
            else -> homeScreen()
        }
    }

    suspend fun connectServer(input: String): Boolean {
        val target = normalizedServerUrl(input) ?: throw ApiError(0, "请输入有效的 HTTPS 云端地址")
        val status = ApiClient(target).status()
        val changed = target != serverUrl
        if (changed) {
            if (session?.token?.isNotBlank() == true) logout()
            serverUrl = target
            store.saveServerUrl(target)
            deletedMatchIds = store.deletedMatchIds()
            matches = store.matches().filterNot { it.id in deletedMatchIds }
            dirtyMatchIds = (store.dirtyMatchIds() - deletedMatchIds).toMutableSet()
            players = store.players()
            tournaments = store.tournaments()
            selectedMatchId = null
            selectedTournamentId = null
            undoStack.clear()
            avatars.evictAll()
            online = false
            pendingConflict = null
            syncStatus = emptyMap()
            lastSyncAt = emptyMap()
        }
        message = ""
        updateCloudStatus(status)
        return changed
    }

    suspend fun login(username: String, password: String) {
        val result = api.login(username.trim(), password)
        acceptSession(result)
    }

    suspend fun register(username: String, password: String, points: Int, key: String?) {
        acceptSession(api.register(username.trim(), password, points, key?.trim()))
    }

    private suspend fun acceptSession(result: JSONObject) {
        val user = result.optJSONObject("user") ?: throw IOException("Missing user")
        val token = result.optString("token").takeIf { it.isNotBlank() } ?: throw IOException("Missing token")
        val value = UserSession.fromServer(user, token)
        session = value
        online = true
        cloudReachable = true
        weeklyLosers = emptyList()
        achievementProfile = null
        store.saveSession(value, serverUrl)
        message = ""
        loadingInitialRoster = true
        screen = homeScreen()
        try {
            refresh(includeMatches = canManagePlayers(), celebrateLogin = true)
        } finally {
            loadingInitialRoster = false
        }
    }

    fun offline() {
        val value = UserSession("offline", "离线访客", "USER", "")
        session = value
        online = false
        store.saveSession(null, serverUrl)
        message = ""
        screen = Screen.PLAYERS
    }

    fun logout() {
        session = null
        online = false
        store.saveSession(null, serverUrl)
        pendingJoinMatchId = null
        pendingConflict = null
        celebration = null
        achievementProfile = null
        weeklyLosers = emptyList()
        message = ""
        screen = Screen.LOGIN
    }

    suspend fun refresh(includeMatches: Boolean = true, celebrateLogin: Boolean = false) {
        val token = session?.token.orEmpty()
        if (token.isBlank()) return
        val client = api
        runCatching {
            val account = UserSession.fromServer(client.me(token), token)
            if (session?.token != token) return
            if (account != session) {
                session = account
                store.saveSession(account, serverUrl)
                if (!canManagePlayers() && screen in setOf(Screen.ADMIN, Screen.CREATE, Screen.CREATE_TOURNAMENT, Screen.SCORE, Screen.HOME)) screen = Screen.PLAYERS
            }
            refreshPlayers(client, token)
            if (celebrateLogin && session?.token == token && weeklyLosers.isNotEmpty()) {
                celebration = LoginCelebration(weeklyLosers)
            }
            if (!includeMatches) {
                online = true
                cloudReachable = true
                return
            }
            val matchResponse = client.matches(token)
            if (session?.token != token) return
            removeDeletedMatches(jsonStrings(matchResponse.optJSONArray("deletedIds")).toSet())
            val remoteMatches = matchResponse.optJSONArray("matches") ?: JSONArray()
            val remoteTournaments = client.tournaments(token).optJSONArray("tournaments") ?: JSONArray()
            if (session?.token != token) return
            val incoming = (0 until remoteMatches.length()).mapNotNull {
                runCatching { MatchRecord.fromServer(remoteMatches.getJSONObject(it)) }.getOrNull()
            }.filterNot { it.id in deletedMatchIds }
            val local = matches.associateBy { it.id }
            val merged = incoming.map { remote ->
                val cached = local[remote.id]
                when {
                    cached == null -> remote
                    canManagePlayers() && remote.id in dirtyMatchIds && remote.version > cached.version -> {
                        if (pendingConflict?.local?.id != remote.id) pendingConflict = PendingConflict(cached, preserveLocalAccess(remote, cached))
                        setSyncStatus(remote.id, "CONFLICT")
                        cached
                    }
                    remote.id in dirtyMatchIds -> cached
                    cached.version > remote.version -> cached
                    else -> preserveLocalAccess(remote, cached)
                }
            }.toMutableList()
            matches.filter { item -> incoming.none { it.id == item.id } }.forEach { merged.add(it) }
            matches = merged.sortedByDescending { it.updatedAt }
            store.saveMatches(matches)
            tournaments = (0 until remoteTournaments.length()).mapNotNull {
                remoteTournaments.optJSONObject(it)?.let(TournamentRecord::fromServer)
            }.sortedByDescending { it.updatedAt }
            store.saveTournaments(tournaments)
            online = true
            cloudReachable = true
            if (message == "云端同步失败，已保留本地数据") message = ""
        }.onFailure { error ->
            if (error is CancellationException) throw error
            if (session?.token != token) return
            if (error is ApiError && error.status == 401) {
                logout()
                message = "登录已失效，请重新登录"
                return
            }
            online = false
            message = "云端同步失败，已保留本地数据"
        }
        if (online && canManagePlayers()) dirtyMatchIds.toList().forEach { id -> matches.firstOrNull { it.id == id }?.let { sync(it) } }
    }

    suspend fun deleteMatch(id: String) {
        if (!canManagePlayers()) throw ApiError(403, "需要管理员权限")
        val token = session?.token.orEmpty()
        val client = api
        syncMutexes.getOrPut(id) { Mutex() }.withLock {
            if (session?.token != token) return
            client.deleteMatch(token, id)
            if (session?.token != token) return
            removeDeletedMatches(setOf(id))
            online = true
            cloudReachable = true
            message = "对局已删除"
        }
        refresh(includeMatches = false)
    }

    suspend fun sync(match: MatchRecord) {
        if (!canManagePlayers() || match.id in deletedMatchIds) return
        val token = session?.token.orEmpty()
        if (token.isBlank()) {
            markDirty(match.id)
            return
        }
        val client = api
        val ratingPlayerIds = match.openingKaiqiuRatings?.let { setOf(it.a.id, it.b.id) }.orEmpty()
        if (session?.role == "ADMIN" && players.any { it.id in ratingPlayerIds && it.pendingChange != null }) {
            playerSyncMutex.withLock { ratingPlayerIds.forEach { syncPendingPlayers(client, token, it) } }
            if (players.any { it.id in ratingPlayerIds && it.pendingChange != null }) return
        }
        var synchronized: MatchRecord? = null
        syncMutexes.getOrPut(match.id) { Mutex() }.withLock {
            var attempts = 0
            while (session?.token == token && match.id in dirtyMatchIds && attempts < 50) {
                attempts += 1
                val target = matches.firstOrNull { it.id == match.id } ?: break
                setSyncStatus(match.id, "SYNCING")
                val result = runCatching { client.sync(token, target) }
                if (session?.token != token || match.id in deletedMatchIds) break
                val response = result.getOrNull()
                if (response != null) {
                    val server = MatchRecord.fromServer(response.optJSONObject("match") ?: target.toJson())
                    val latest = matches.firstOrNull { it.id == match.id } ?: target
                    val noNewerLocalChange = latest.updatedAt == target.updatedAt && latest.events.lastOrNull()?.id == target.events.lastOrNull()?.id
                    val merged = latest.copy(version = server.version, openingKaiqiuRatings = server.openingKaiqiuRatings)
                    matches = matches.map { if (it.id == match.id) merged else it }
                    store.saveMatches(matches)
                    online = true
                    if (noNewerLocalChange) {
                        markClean(match.id)
                        synchronized = merged
                    } else {
                        markDirty(match.id)
                    }
                    continue
                }
                val error = result.exceptionOrNull()
                if (error is CancellationException) throw error
                if (error is ApiError && error.status == 410) {
                    removeDeletedMatches(setOf(match.id))
                    online = true
                    break
                }
                online = false
                if (error is ApiError && error.status == 409 && error.match != null) {
                    val remote = MatchRecord.fromServer(error.match)
                    val latest = matches.firstOrNull { it.id == match.id } ?: target
                    val safeRemote = preserveLocalAccess(remote, latest)
                    if (latest.intervalPromptId.isNotBlank() && latest.intervalPromptId == remote.intervalPromptId && latest.intervalEndsAt > 0L && remote.intervalEndsAt > 0L) {
                        commit(safeRemote, dirty = false)
                        markClean(match.id)
                        online = true
                    } else {
                        pendingConflict = PendingConflict(latest, safeRemote)
                        setSyncStatus(match.id, "CONFLICT")
                        message = "检测到其他设备的更新，请选择保留版本"
                    }
                } else {
                    markDirty(match.id)
                    setSyncStatus(match.id, "OFFLINE")
                }
                break
            }
        }
        synchronized?.takeIf { it.status == "FINISHED" && it.tournamentId.isNotBlank() && (!it.isProfessional() || it.resultConfirmed) }?.let { completed ->
            reconcileTournament(completed.tournamentId)?.let { (tournament, generated) ->
                syncTournament(tournament)
                generated.forEach { sync(it) }
            }
        }
    }

    suspend fun refreshMatch(id: String) {
        val token = session?.token.orEmpty()
        val local = matches.firstOrNull { it.id == id } ?: return
        if (token.isBlank() || id in dirtyMatchIds) return
        runCatching {
            val remote = MatchRecord.fromServer(api.match(token, id).optJSONObject("match") ?: return@runCatching)
            if (session?.token != token || id in deletedMatchIds) return
            val safeRemote = preserveLocalAccess(remote, local)
            if (id in dirtyMatchIds && remote.version > local.version) {
                pendingConflict = PendingConflict(local, safeRemote)
                setSyncStatus(id, "CONFLICT")
            } else if (id !in dirtyMatchIds && remote.version > local.version) {
                commit(safeRemote, dirty = false)
                markClean(id)
            }
            online = true
        }.onFailure { error ->
            if (error is CancellationException) throw error
            if (session?.token != token) return
            if (error is ApiError && error.status == 410) {
                removeDeletedMatches(setOf(id))
                online = true
            } else {
                online = false
            }
        }
    }

    suspend fun pollScore(id: String) {
        if (!canManagePlayers()) return
        if (id in dirtyMatchIds && pendingConflict?.local?.id != id) {
            matches.firstOrNull { it.id == id }?.let { sync(it) }
        } else {
            refreshMatch(id)
        }
    }

    suspend fun resolveConflict(keepLocal: Boolean) {
        if (!canManagePlayers()) return
        val conflict = pendingConflict ?: return
        pendingConflict = null
        if (keepLocal) {
            val local = conflict.local.copy(
                version = conflict.remote.version, openingKaiqiuRatings = conflict.remote.openingKaiqiuRatings,
                updatedAt = System.currentTimeMillis()
            )
            commit(local)
            sync(local)
        } else {
            commit(preserveLocalAccess(conflict.remote, conflict.local), dirty = false)
            markClean(conflict.remote.id)
            message = "已采用云端记录"
        }
    }

    fun updateVoiceSetting(value: Boolean) {
        voiceEnabled = value
        store.saveVoiceEnabled(value)
    }

    suspend fun joinScanned(payload: JoinPayload) {
        val token = session?.token.orEmpty()
        if (matches.none { it.id == payload.matchId } && token.isNotBlank()) {
            runCatching {
                val remote = MatchRecord.fromServer(api.match(token, payload.matchId).optJSONObject("match") ?: JSONObject())
                commit(remote, dirty = false)
            }.onFailure {
                message = "没有找到二维码对应的比赛"
                return
            }
        }
        pendingJoinMatchId = payload.matchId
        joinMatch(payload.accessCode)
    }

    suspend fun syncTournament(tournament: TournamentRecord) {
        if (!canManagePlayers()) return
        val token = session?.token.orEmpty()
        if (token.isBlank()) {
            message = "赛程需要联网后保存"
            return
        }
        runCatching {
            val result = api.syncTournament(token, tournament)
            if (session?.token != token) return
            val remote = TournamentRecord.fromServer(result.optJSONObject("tournament") ?: tournament.toJson())
            tournaments = (tournaments.filterNot { it.id == remote.id } + remote).sortedByDescending { it.updatedAt }
            store.saveTournaments(tournaments)
            online = true
        }.onFailure { error ->
            if (error is CancellationException) throw error
            if (session?.token == token) message = error.message ?: "赛程同步失败"
        }
    }

    private fun savePlayer(player: PlayerRecord) {
        players = (players.filterNot { it.id == player.id } + player).sortedBy { it.name }
        store.savePlayers(players)
    }

    private suspend fun refreshPlayers(client: ApiClient, token: String) = playerSyncMutex.withLock {
        syncPendingPlayers(client, token)
        val result = client.players(token)
        val remote = result.optJSONArray("players") ?: JSONArray()
        if (session?.token != token) return@withLock
        weeklyLosers = jsonStrings(result.optJSONArray("weeklyLosers"))
        val pending = players.filter { it.pendingChange != null }.associateBy { it.id }.toMutableMap()
        val incoming = (0 until remote.length()).mapNotNull { index ->
            val server = PlayerRecord.fromJson(remote.optJSONObject(index) ?: return@mapNotNull null)
            pending.remove(server.id)?.let { player ->
                server.copy(kaiqiuPoints = player.kaiqiuPoints, pendingChange = player.pendingChange)
            } ?: server
        }
        players = (incoming + pending.values).sortedBy { it.name }
        store.savePlayers(players)
    }

    private suspend fun syncPendingPlayers(client: ApiClient, token: String, playerId: String? = null) {
        if (token.isBlank() || session?.token != token || session?.role != "ADMIN") return
        val pending = players.filter { it.pendingChange != null && (playerId == null || it.id == playerId) }
        for (player in pending) {
            try {
                val created = if (player.pendingChange == PlayerChange.CREATE) PlayerRecord.fromJson(client.addPlayer(token, player)) else null
                val saved = if (created == null || created.kaiqiuPoints != player.kaiqiuPoints) {
                    PlayerRecord.fromJson(client.updateKaiqiuPoints(token, player))
                } else created
                if (session?.token != token) return
                if (saved.kaiqiuPoints == player.kaiqiuPoints && players.firstOrNull { it.id == player.id } == player) {
                    savePlayer(player.copy(pendingChange = null))
                    if (message == "已保存到本机，等待同步" && players.none { it.pendingChange != null }) message = ""
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (session?.token != token) return
                if (playerId != null) message = "已保存到本机，等待同步"
            }
        }
    }

    suspend fun saveClubPlayer(id: String?, input: JSONObject) {
        if (!canManagePlayers()) throw ApiError(403, "需要管理员权限")
        val token = session?.token.orEmpty()
        val client = api
        val saved = client.editPlayer(token, id, input).getJSONObject("player")
        if (session?.token != token) return
        val player = PlayerRecord.fromJson(saved)
        val previous = players.firstOrNull { it.id == player.id }
        if (previous == null) savePlayer(player) else savePlayer(previous.copy(
            name = player.name, club = player.club, kaiqiuPoints = player.kaiqiuPoints, avatarRevision = player.avatarRevision,
            formerNames = player.formerNames, pendingChange = null
        ))
        refresh(includeMatches = false)
    }

    suspend fun deleteClubPlayer(id: String) {
        if (!canManagePlayers()) throw ApiError(403, "需要管理员权限")
        val token = session?.token.orEmpty()
        api.deletePlayer(token, id)
        if (session?.token != token) return
        players = players.filterNot { it.id == id }
        store.savePlayers(players)
        refresh(includeMatches = false)
    }

    suspend fun issueAdministratorKey(): String {
        if (!canManagePlayers()) throw ApiError(403, "需要管理员权限")
        return api.administratorKey(session?.token.orEmpty())
    }

    suspend fun loadAchievements() {
        val token = session?.token.orEmpty()
        if (token.isBlank()) return
        val result = AchievementProfile.fromJson(api.achievements(token))
        if (session?.token == token) achievementProfile = result
    }

    suspend fun fetchAvatar(player: PlayerRecord): Bitmap? {
        val revision = player.avatarRevision ?: return null
        val token = session?.token?.takeIf { it.isNotBlank() } ?: return null
        val origin = serverUrl
        val cacheKey = "$origin:${player.id}:$revision"
        avatars.get(cacheKey)?.let { return it }
        val encoded = api.avatar(token, player.id)
        val bitmap = withContext(Dispatchers.IO) {
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } ?: return null
        avatars.put(cacheKey, bitmap)
        return bitmap
    }

    private fun captureSinglesRatings(match: MatchRecord): SinglesRatings? {
        if (match.mode != "SINGLE") return null
        fun ratedPlayer(name: String): RatedPlayer? {
            val player = players.singleOrNull {
                (it.formerNames + it.name).any { value -> value.trim().equals(name.trim(), ignoreCase = true) }
            } ?: return null
            return RatedPlayer(player.id, player.kaiqiuPoints ?: return null)
        }
        val a = ratedPlayer(match.sideA) ?: return null
        val b = ratedPlayer(match.sideB) ?: return null
        return if (a.id != b.id) SinglesRatings(a, b) else null
    }

    fun createMatch(match: MatchRecord, openScore: Boolean = true): MatchRecord {
        val base = match.copy(
            createdBy = session?.id.orEmpty(),
            accessGranted = true,
            hasAccessCode = match.accessCode.isNotBlank(),
            openingKaiqiuRatings = captureSinglesRatings(match)
        )
        val ready = base.copy(events = base.events + event(base, "MATCH_CREATED", "创建比赛"))
        commit(ready)
        if (openScore) {
            scoreReturn = Screen.HOME
            scoreLandscape = false
            selectedMatchId = ready.id
            passwordNoticeMatchId = ready.id
            screen = Screen.SCORE
        }
        return ready
    }

    fun openMatch(match: MatchRecord) {
        if (match.id in deletedMatchIds) return
        val canBypass = session?.role == "ADMIN" || match.createdBy == session?.id || !match.hasAccessCode
        if (!canBypass && !match.accessGranted) {
            pendingJoinMatchId = match.id
            return
        }
        enterScore(match.id)
    }

    private fun enterScore(id: String) {
        if (!canManagePlayers()) {
            selectedMatchId = id
            showSpectator()
            return
        }
        scoreReturn = screen
        scoreLandscape = false
        selectedMatchId = id
        screen = Screen.SCORE
    }

    fun showSpectator() {
        spectatorReturn = screen
        screen = Screen.SPECTATOR
    }

    suspend fun joinMatch(accessCode: String) {
        val id = pendingJoinMatchId ?: return
        val current = matches.firstOrNull { it.id == id } ?: return
        if (!Regex("\\d{4}").matches(accessCode)) {
            message = "请输入四位比赛密码"
            return
        }
        val token = session?.token.orEmpty()
        if (token.isBlank()) {
            if (current.accessCode != accessCode) {
                message = "比赛密码错误"
                return
            }
            val authorized = current.copy(accessGranted = true)
            commit(authorized, dirty = false)
            pendingJoinMatchId = null
            enterScore(id)
            return
        }
        runCatching {
            val response = api.joinMatch(token, id, accessCode)
            val remote = MatchRecord.fromServer(response.optJSONObject("match") ?: current.toJson())
            val authorized = remote.copy(accessCode = accessCode, accessGranted = true, hasAccessCode = true, joinToken = response.optString("joinToken"))
            commit(authorized, dirty = false)
            online = true
            pendingJoinMatchId = null
            enterScore(id)
        }.onFailure {
            message = it.message ?: "比赛密码错误"
            online = token.isNotBlank()
        }
    }

    private fun notifyFinished(match: MatchRecord) {
        if (match.isProfessional()) {
            resultNoticeMatchId = match.id
        } else if (match.winner != "DRAW") {
            penaltyNoticeMatchId = match.id
        }
    }

    fun forceFinish(id: String, tieDecision: String, reason: String): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        if (current.status != "LIVE") return current
        val bigA = if (current.mode == "TEAM") current.teamWinsA else current.setsA
        val bigB = if (current.mode == "TEAM") current.teamWinsB else current.setsB
        val winner = when {
            bigA > bigB -> "A"
            bigB > bigA -> "B"
            tieDecision in listOf("A", "B") -> tieDecision
            else -> "DRAW"
        }
        val decisionText = if (winner == "DRAW") "无比赛结果" else "${if (winner == "A") current.sideA else current.sideB}获胜"
        val next = current.copy(
            status = "FINISHED",
            winner = winner,
            forcedEnd = true,
            finishType = "FORCED",
            finishReason = reason.trim(),
            forceTieDecision = if (bigA == bigB) winner else "",
            activeTimeoutSide = "",
            timeoutEndsAt = 0L,
            intervalPromptId = "",
            intervalEndsAt = 0L,
            events = current.events + event(current, "FORCE_FINISH", "强制结束：$decisionText"),
            updatedAt = System.currentTimeMillis()
        )
        undoStack.remove(id)
        commit(next)
        notifyFinished(next)
        return next
    }

    fun canDrawPenalty(match: MatchRecord): Boolean {
        val role = session?.role.orEmpty()
        return !match.isProfessional() && (session == null || role == "ADMIN" || role == "REFEREE" || match.createdBy == session?.id)
    }

    fun drawPenalty(id: String, loser: String, name: String): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        if (current.isProfessional() || current.status != "FINISHED" || loser !in listOf("A", "B") || name.isBlank() || current.penaltyName.isNotBlank()) return null
        val now = System.currentTimeMillis()
        val next = current.copy(
            penaltyLoser = loser,
            penaltyName = name,
            penaltyBy = session?.username.orEmpty(),
            penaltyDrawnAt = now,
            events = current.events + event(current, "PENALTY_DRAW", "惩罚抽取：$name"),
            updatedAt = now
        )
        commit(next)
        return next
    }

    fun startTimeout(id: String, side: String): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        val now = System.currentTimeMillis()
        if (current.status != "LIVE" || side !in listOf("A", "B") || current.timeoutEndsAt > now) return null
        if ((side == "A" && current.timeoutAUsed) || (side == "B" && current.timeoutBUsed)) return null
        val name = if (side == "A") current.sideA else current.sideB
        val settledPause = current.gamePausedMillis + if (current.timeoutStartedAt > 0L && current.timeoutEndsAt <= now) (current.timeoutEndsAt - current.timeoutStartedAt).coerceAtLeast(0L) else 0L
        val next = current.copy(
            timeoutAUsed = current.timeoutAUsed || side == "A",
            timeoutBUsed = current.timeoutBUsed || side == "B",
            activeTimeoutSide = side,
            timeoutStartedAt = now,
            timeoutEndsAt = now + 60_000L,
            timeoutStartedBy = session?.username.orEmpty(),
            gamePausedMillis = settledPause,
            events = current.events + event(current, "TIMEOUT", "$name 请求暂停"),
            updatedAt = now
        )
        commit(next)
        return next
    }

    fun startInterval(id: String): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        if (current.status != "LIVE" || current.intervalPromptId.isBlank()) return null
        val now = System.currentTimeMillis()
        val next = current.copy(
            intervalEndsAt = now + 60_000L,
            intervalStartedBy = session?.username.orEmpty(),
            events = current.events + event(current, "INTERVAL", "启动局间一分钟倒计时"),
            updatedAt = now
        )
        commit(next)
        return next
    }

    fun endCountdown(id: String, kind: String): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        val now = System.currentTimeMillis()
        val next = when (kind) {
            "TIMEOUT" -> current.copy(
                activeTimeoutSide = "",
                timeoutStartedAt = 0L,
                timeoutEndsAt = now,
                gamePausedMillis = current.gamePausedMillis + if (current.timeoutStartedAt > 0L) (now - current.timeoutStartedAt).coerceAtLeast(0L) else 0L,
                events = current.events + event(current, "TIMEOUT_END", "暂停结束"),
                updatedAt = now
            )
            "INTERVAL" -> current.copy(
                intervalEndsAt = now,
                events = current.events + event(current, "INTERVAL_END", "局间休息结束"),
                updatedAt = now
            )
            else -> return null
        }
        commit(next)
        return next
    }

    fun recordLet(id: String): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        if (current.status != "LIVE") return null
        val next = current.copy(
            events = current.events + event(current, "LET", "重发球"),
            updatedAt = System.currentTimeMillis()
        )
        commit(next)
        return next
    }

    fun startExpedite(id: String): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        if (current.status != "LIVE" || current.expediteActive || current.currentPoints().a + current.currentPoints().b >= 18) return null
        val total = current.currentPoints().a + current.currentPoints().b
        val next = current.copy(
            expediteActive = true,
            expediteBasePoints = total,
            expediteBaseTurn = expediteStartTurn(total),
            expediteReturns = 0,
            events = current.events + event(current, "EXPEDITE", "启动促进行球制"),
            updatedAt = System.currentTimeMillis()
        )
        commit(next)
        return next
    }

    fun changeExpediteReturns(id: String, value: Int): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        if (!current.expediteActive || current.status != "LIVE") return null
        val next = current.copy(expediteReturns = value.coerceIn(0, 13), updatedAt = System.currentTimeMillis())
        commit(next)
        return next
    }

    fun setDoublesOrder(id: String, server: String, receiver: String, correction: Boolean): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        val participantsA = current.currentParticipants("A")
        val participantsB = current.currentParticipants("B")
        val cycle = buildDoublesCycle(server, receiver, participantsA, participantsB) ?: return null
        val game = current.currentPoints()
        val turn = serviceTurn(game.a + game.b, current.expediteActive, current.expediteBasePoints, current.expediteBaseTurn)
        val aligned = if (correction) alignCycleAtTurn(cycle, turn) else cycle
        val text = if (correction) "纠正发接发顺序：$server 发球，$receiver 接发" else "确认发接发顺序：$server 发球，$receiver 接发"
        val next = current.copy(
            serviceCycle = aligned,
            serviceSetupRequired = false,
            events = current.events + event(current, if (correction) "ORDER_CORRECTION" else "SERVICE_ORDER", text),
            updatedAt = System.currentTimeMillis()
        )
        commit(next)
        return next
    }

    fun setSinglesOrder(id: String, firstServer: String): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        if (firstServer !in listOf("A", "B")) return null
        val next = current.copy(
            legFirstServer = firstServer,
            serviceSetupRequired = false,
            events = current.events + event(current, "SERVICE_ORDER", "确认本场首发球方：${if (firstServer == "A") current.sideA else current.sideB}"),
            updatedAt = System.currentTimeMillis()
        )
        commit(next)
        return next
    }

    fun correctSinglesServer(id: String, currentServer: String): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        if (currentServer !in listOf("A", "B")) return null
        val game = current.currentPoints()
        val turn = serviceTurn(game.a + game.b, current.expediteActive, current.expediteBasePoints, current.expediteBaseTurn)
        val gameFirst = if (turn % 2 == 0) currentServer else if (currentServer == "A") "B" else "A"
        val legFirst = if (current.currentGame % 2 == 0) gameFirst else if (gameFirst == "A") "B" else "A"
        val next = current.copy(
            legFirstServer = legFirst,
            serviceSetupRequired = false,
            events = current.events + event(current, "ORDER_CORRECTION", "纠正当前发球方：${if (currentServer == "A") current.sideA else current.sideB}"),
            updatedAt = System.currentTimeMillis()
        )
        commit(next)
        return next
    }

    fun acknowledgeEndCorrection(id: String): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        val next = current.copy(
            endsChanged = true,
            events = current.events + event(current, "ENDS_CORRECTION", "完成换边纠正，原有分数保留"),
            updatedAt = System.currentTimeMillis()
        )
        commit(next)
        return next
    }

    fun confirmResult(id: String): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        if (!current.isProfessional() || current.status != "FINISHED" || current.resultConfirmed) return null
        val now = System.currentTimeMillis()
        val next = current.copy(
            resultConfirmed = true,
            resultConfirmedBy = session?.username.orEmpty(),
            resultConfirmedAt = now,
            events = current.events + event(current, "RESULT_CONFIRMED", "确认并封存比赛结果"),
            updatedAt = now
        )
        commit(next)
        return next
    }

    fun specialFinish(id: String, type: String, winner: String, reason: String): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        if (current.status != "LIVE" || type !in listOf("FORFEIT", "RETIRED", "NO_SHOW", "CANCELLED") || winner !in listOf("A", "B", "DRAW")) return null
        val labels = mapOf("FORFEIT" to "弃权", "RETIRED" to "伤退", "NO_SHOW" to "未到场", "CANCELLED" to "取消比赛")
        val next = current.copy(
            status = "FINISHED",
            winner = if (type == "CANCELLED") "DRAW" else winner,
            finishType = type,
            finishReason = reason.trim(),
            activeTimeoutSide = "",
            timeoutEndsAt = 0L,
            intervalPromptId = "",
            intervalEndsAt = 0L,
            events = current.events + event(current, "SPECIAL_FINISH", labels[type].orEmpty()),
            updatedAt = System.currentTimeMillis()
        )
        undoStack.remove(id)
        commit(next)
        notifyFinished(next)
        return next
    }

    fun updateCheckIn(id: String, side: String, checked: Boolean): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        if (!current.isProfessional() || side !in listOf("A", "B")) return null
        val nextCheckInA = if (side == "A") checked else current.checkInA
        val nextCheckInB = if (side == "B") checked else current.checkInB
        val next = current.copy(
            checkInA = nextCheckInA,
            checkInB = nextCheckInB,
            callStatus = if (nextCheckInA && nextCheckInB) "READY" else if (current.callStatus == "READY") "CALLED" else current.callStatus,
            events = current.events + event(current, "CHECK_IN", "${if (side == "A") current.sideA else current.sideB}${if (checked) "签到" else "取消签到"}"),
            updatedAt = System.currentTimeMillis()
        )
        commit(next)
        return next
    }

    fun updateCallStatus(id: String, status: String): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        if (!current.isProfessional() || status !in listOf("WAITING", "CALLED", "READY", "LATE", "NO_SHOW")) return null
        val labels = mapOf("WAITING" to "待上场", "CALLED" to "已呼叫", "READY" to "已就绪", "LATE" to "迟到", "NO_SHOW" to "未到场")
        val next = current.copy(
            callStatus = status,
            events = current.events + event(current, "CALL_STATUS", labels[status].orEmpty()),
            updatedAt = System.currentTimeMillis()
        )
        commit(next)
        return next
    }

    fun applyPoint(id: String, side: String): MatchRecord? = scorePoint(id, side)

    fun callServiceFault(id: String): MatchRecord? {
        val match = matches.firstOrNull { it.id == id } ?: return null
        val player = serviceFaultPlayer(match) ?: return null
        return scorePoint(id, receivingSide(match), player)
    }

    private fun scorePoint(id: String, side: String, faultPlayer: String? = null): MatchRecord? {
        if (!canManagePlayers()) return null
        val stored = matches.firstOrNull { it.id == id } ?: return null
        val now = System.currentTimeMillis()
        val before = if (stored.timeoutStartedAt > 0L && stored.timeoutEndsAt <= now) stored.copy(
            activeTimeoutSide = "",
            timeoutStartedAt = 0L,
            gamePausedMillis = stored.gamePausedMillis + (stored.timeoutEndsAt - stored.timeoutStartedAt).coerceAtLeast(0L)
        ) else stored
        if (before.status != "LIVE" || before.serviceSetupRequired || before.timeoutEndsAt > now || before.intervalEndsAt > now) return null
        undoStack.getOrPut(id) { mutableListOf() }.add(before)
        val current = if (faultPlayer == null) before
        else before.copy(serviceFaults = before.serviceFaults + ServiceFault(faultPlayer, now))
        val game = current.currentPoints()
        val a = if (side == "A") game.a + 1 else game.a
        val b = if (side == "B") game.b + 1 else game.b
        val totalPointsA = current.totalPointsA + if (side == "A") 1 else 0
        val totalPointsB = current.totalPointsB + if (side == "B") 1 else 0
        val gameWinner = if (gameWon(a, b)) if (a > b) "A" else "B" else ""
        val scored = GameScore(a, b, if (gameWinner.isNotBlank()) now else 0L)
        val updatedGames = current.gameScores.toMutableList().apply { set(current.currentGame, scored) }
        val events = current.events.toMutableList().apply {
            val scoringSide = if (side == "A") current.sideA else current.sideB
            if (faultPlayer == null) add(event(current, "POINT", "${scoringSide}得分", scored))
            else add(event(current, "SERVICE_FAULT", "${faultPlayer}发球违例，${scoringSide}得分", scored))
        }
        var nextCycle = current.serviceCycle
        var nextEndsChanged = current.endsChanged
        val next = if (gameWinner.isBlank()) {
            val rallyTotal = a + b
            if (rallyTotal > 0 && rallyTotal % 6 == 0) {
                events += event(current, "TOWEL", "擦汗时间", scored)
            }
            val decidingGameIndex = current.requiredGames() * 2 - 2
            if (!current.endsChanged && current.currentGame == decidingGameIndex && (a == 5 || b == 5)) {
                nextEndsChanged = true
                if (current.isCurrentDoubles() && current.serviceCycle.size == 4) {
                    val turn = serviceTurn(rallyTotal, current.expediteActive, current.expediteBasePoints, current.expediteBaseTurn)
                    val currentPair = current.serviceCycle[Math.floorMod(turn, current.serviceCycle.size)]
                    val receiverSide = if (currentPair.receiver in current.currentParticipants("A")) current.currentParticipants("A") else current.currentParticipants("B")
                    val changedReceiver = receiverSide.firstOrNull { it != currentPair.receiver }
                    if (changedReceiver != null) {
                        buildDoublesCycle(currentPair.server, changedReceiver, current.currentParticipants("A"), current.currentParticipants("B"))
                            ?.let { nextCycle = alignCycleAtTurn(it, turn) }
                    }
                }
                events += event(current, "CHANGE_ENDS", "决胜局5分，请换边", scored)
            }
            current.copy(
                gameScores = updatedGames,
                totalPointsA = totalPointsA,
                totalPointsB = totalPointsB,
                intervalPromptId = "",
                intervalEndsAt = 0L,
                gameStartedAt = if (current.gameStartedAt > 0L) current.gameStartedAt else now,
                expediteReturns = 0,
                serviceCycle = nextCycle,
                endsChanged = nextEndsChanged,
                events = events,
                updatedAt = now
            )
        } else {
            events += event(current, "GAME_FINISHED", "第${current.currentGame + 1}局结束：$a-$b", scored)
            val newSetsA = current.setsA + if (gameWinner == "A") 1 else 0
            val newSetsB = current.setsB + if (gameWinner == "B") 1 else 0
            val required = current.requiredGames()
            if (current.mode == "TEAM" && (newSetsA >= required || newSetsB >= required)) {
                val teamA = current.teamWinsA + if (newSetsA > newSetsB) 1 else 0
                val teamB = current.teamWinsB + if (newSetsB > newSetsA) 1 else 0
                val result = current.teamResults + "${current.currentLegLabel()}  ${newSetsA}-${newSetsB}"
                val completedLegs = current.completedTeamLegs + TeamLegResult(current.teamLegIndex, gameWinner, updatedGames, now)
                val teamWinner = if (teamA >= current.teamTarget() || teamB >= current.teamTarget()) if (teamA > teamB) "A" else "B" else ""
                if (teamWinner.isNotBlank()) {
                    events += event(current, "MATCH_FINISHED", "比赛结束", scored)
                    current.copy(
                        gameScores = updatedGames,
                        setsA = newSetsA,
                        setsB = newSetsB,
                        teamWinsA = teamA,
                        teamWinsB = teamB,
                        teamResults = result,
                        completedTeamLegs = completedLegs,
                        status = "FINISHED",
                        winner = teamWinner,
                        finishType = "NORMAL",
                        totalPointsA = totalPointsA,
                        totalPointsB = totalPointsB,
                        activeTimeoutSide = "",
                        timeoutEndsAt = 0L,
                        intervalPromptId = "",
                        intervalEndsAt = 0L,
                        expediteReturns = 0,
                        events = events,
                        updatedAt = now
                    )
                } else {
                    events += event(current, "TEAM_LEG_FINISHED", "单项结束：${current.currentLegLabel()} ${newSetsA}-${newSetsB}", scored)
                    current.copy(
                        gameScores = listOf(GameScore()),
                        currentGame = 0,
                        setsA = 0,
                        setsB = 0,
                        teamLegIndex = current.teamLegIndex + 1,
                        teamWinsA = teamA,
                        teamWinsB = teamB,
                        teamResults = result,
                        completedTeamLegs = completedLegs,
                        totalPointsA = totalPointsA,
                        totalPointsB = totalPointsB,
                        timeoutAUsed = false,
                        timeoutBUsed = false,
                        activeTimeoutSide = "",
                        timeoutStartedAt = 0L,
                        timeoutEndsAt = 0L,
                        intervalPromptId = "",
                        intervalEndsAt = 0L,
                        gameStartedAt = 0L,
                        gamePausedMillis = 0L,
                        expediteActive = false,
                        expediteBasePoints = 0,
                        expediteBaseTurn = 0,
                        expediteReturns = 0,
                        serviceCycle = emptyList(),
                        previousServiceCycle = emptyList(),
                        serviceSetupRequired = true,
                        endsChanged = false,
                        events = events,
                        updatedAt = now
                    )
                }
            } else if (newSetsA >= required || newSetsB >= required) {
                events += event(current, "MATCH_FINISHED", "比赛结束", scored)
                current.copy(
                    gameScores = updatedGames,
                    setsA = newSetsA,
                    setsB = newSetsB,
                    status = "FINISHED",
                    winner = if (newSetsA > newSetsB) "A" else "B",
                    finishType = "NORMAL",
                    totalPointsA = totalPointsA,
                    totalPointsB = totalPointsB,
                    activeTimeoutSide = "",
                    timeoutStartedAt = 0L,
                    timeoutEndsAt = 0L,
                    intervalPromptId = "",
                    intervalEndsAt = 0L,
                    expediteReturns = 0,
                    events = events,
                    updatedAt = now
                )
            } else {
                current.copy(
                    gameScores = updatedGames + GameScore(),
                    currentGame = current.currentGame + 1,
                    setsA = newSetsA,
                    setsB = newSetsB,
                    totalPointsA = totalPointsA,
                    totalPointsB = totalPointsB,
                    activeTimeoutSide = "",
                    timeoutEndsAt = 0L,
                    intervalPromptId = UUID.randomUUID().toString(),
                    intervalAfterGame = current.currentGame + 1,
                    intervalEndsAt = 0L,
                    intervalStartedBy = "",
                    gameStartedAt = 0L,
                    gamePausedMillis = 0L,
                    expediteBasePoints = 0,
                    expediteBaseTurn = 0,
                    expediteReturns = 0,
                    previousServiceCycle = if (current.isCurrentDoubles()) current.serviceCycle else emptyList(),
                    serviceCycle = if (current.isCurrentDoubles()) emptyList() else current.serviceCycle,
                    serviceSetupRequired = current.isCurrentDoubles(),
                    endsChanged = false,
                    events = events,
                    updatedAt = now
                )
            }
        }
        commit(next)
        if (next.status == "FINISHED") notifyFinished(next)
        return next
    }

    fun undo(id: String, reason: String): MatchRecord? {
        val current = matches.firstOrNull { it.id == id } ?: return null
        val previous = undoStack[id]?.removeLastOrNull() ?: return null
        val next = previous.copy(
            version = current.version,
            accessCode = current.accessCode,
            accessGranted = current.accessGranted,
            hasAccessCode = current.hasAccessCode,
            joinToken = current.joinToken,
            openingKaiqiuRatings = current.openingKaiqiuRatings,
            events = current.events + event(current, "UNDO", "撤销：${reason.trim().ifBlank { "裁判更正" }}"),
            updatedAt = System.currentTimeMillis()
        )
        penaltyNoticeMatchId = null
        resultNoticeMatchId = null
        commit(next)
        return next
    }

    fun canUndo(id: String) = !undoStack[id].isNullOrEmpty()

    fun createTournament(name: String, format: String, participants: List<String>, gameFormat: String, groupCount: Int): TournamentRecord? {
        val clean = participants.map(String::trim).filter(String::isNotBlank).distinct()
        if (name.isBlank() || clean.size < 2) return null
        val safeGroupCount = groupCount.coerceIn(1, (clean.size / 2).coerceAtLeast(1))
        val fixtures = if (format == "KNOCKOUT") buildKnockoutFixtures(clean) else buildRoundRobinFixtures(clean, safeGroupCount)
        var tournament = TournamentRecord(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            format = format,
            participants = clean,
            gameFormat = gameFormat,
            groupCount = if (format == "ROUND_ROBIN") safeGroupCount else 1,
            fixtures = fixtures,
            createdBy = session?.id.orEmpty()
        )
        val updatedFixtures = tournament.fixtures.map { fixture ->
            if (fixture.status != "READY" || fixture.sideA.isBlank() || fixture.sideB.isBlank()) return@map fixture
            val match = createTournamentMatch(tournament, fixture)
            fixture.copy(matchId = match.id, status = "SCHEDULED")
        }
        tournament = tournament.copy(fixtures = updatedFixtures, updatedAt = System.currentTimeMillis())
        tournaments = (tournaments + tournament).sortedByDescending { it.updatedAt }
        store.saveTournaments(tournaments)
        selectedTournamentId = tournament.id
        screen = Screen.TOURNAMENTS
        return tournament
    }

    private fun createTournamentMatch(tournament: TournamentRecord, fixture: TournamentFixture): MatchRecord {
        val match = MatchRecord(
            id = UUID.randomUUID().toString(),
            eventName = tournament.name,
            tableNo = "",
            mode = "SINGLE",
            format = tournament.gameFormat,
            sideA = fixture.sideA,
            sideB = fixture.sideB,
            sideAPlayers = listOf(fixture.sideA),
            sideBPlayers = listOf(fixture.sideB),
            firstServer = "A",
            legFirstServer = "A",
            matchLevel = MATCH_LEVEL_PROFESSIONAL,
            accessCode = generateAccessCode(),
            accessGranted = true,
            hasAccessCode = true,
            tournamentId = tournament.id,
            tournamentRound = fixture.round,
            tournamentSlot = fixture.position,
            serviceSetupRequired = false
        )
        return createMatch(match, openScore = false)
    }

    private fun reconcileTournament(id: String): Pair<TournamentRecord, List<MatchRecord>>? {
        val current = tournaments.firstOrNull { it.id == id } ?: return null
        val matchesById = matches.associateBy { it.id }
        var fixtures = current.fixtures.map { fixture ->
            val match = matchesById[fixture.matchId]
            if (match?.status == "FINISHED" && match.winner in listOf("A", "B") && (!match.isProfessional() || match.resultConfirmed)) {
                fixture.copy(
                    winner = if (match.winner == "A") fixture.sideA else fixture.sideB,
                    status = "FINISHED"
                )
            } else fixture
        }
        if (current.format == "KNOCKOUT") fixtures = propagateKnockoutFixtures(fixtures)
        val generated = mutableListOf<MatchRecord>()
        fixtures = fixtures.map { fixture ->
            if (fixture.status == "READY" && fixture.matchId.isBlank() && fixture.sideA.isNotBlank() && fixture.sideB.isNotBlank()) {
                val match = createTournamentMatch(current.copy(fixtures = fixtures), fixture)
                generated += match
                fixture.copy(matchId = match.id, status = "SCHEDULED")
            } else fixture
        }
        val finished = if (current.format == "KNOCKOUT") {
            fixtures.filter { it.round == fixtures.maxOfOrNull(TournamentFixture::round) }.all { it.winner.isNotBlank() }
        } else fixtures.all { it.winner.isNotBlank() }
        val next = current.copy(
            fixtures = fixtures,
            status = if (finished) "FINISHED" else "LIVE",
            updatedAt = System.currentTimeMillis()
        )
        tournaments = tournaments.map { if (it.id == id) next else it }.sortedByDescending { it.updatedAt }
        store.saveTournaments(tournaments)
        return next to generated
    }

    private fun gameWon(a: Int, b: Int) = (a >= 11 || b >= 11) && kotlin.math.abs(a - b) >= 2
}

private fun teamTemplate(format: String): List<String> = when (format) {
    "TEAM_CORBILLON" -> listOf("A 对 X", "B 对 Y", "双打", "A 对 Y", "B 对 X")
    "TEAM_OLYMPIC" -> listOf("双打 B/C 对 Y/Z", "A 对 X", "C 对 Z", "A 对 Y", "B 对 X")
    "TEAM_SEVEN" -> listOf("A 对 X", "B 对 Y", "C 对 Z", "双打", "A 对 Y", "C 对 X", "B 对 Z")
    else -> listOf("A 对 X", "B 对 Y", "C 对 Z", "A 对 Y", "B 对 X")
}

private fun parseRoster(value: String): List<String> = value
    .replace('，', ',')
    .split(',')
    .map(String::trim)
    .filter(String::isNotBlank)
    .distinct()

private fun modeLabel(mode: String) = when (mode) {
    "SINGLE" -> "单打"
    "DOUBLE" -> "双打"
    "TEAM" -> "团体"
    else -> mode
}

private fun formatLabel(format: String) = when (format) {
    "ONE" -> "一局定胜负"
    "BEST_OF_3" -> "三局两胜"
    "BEST_OF_5" -> "五局三胜"
    "BEST_OF_7" -> "七局四胜"
    "TEAM_SWAYTHLING" -> "五场三胜 · 新斯韦思林"
    "TEAM_CORBILLON" -> "五场三胜 · 科比伦"
    "TEAM_OLYMPIC" -> "五场三胜 · 奥运制"
    "TEAM_SEVEN" -> "七场四胜 · 6单1双"
    else -> format
}

private fun punishmentText(template: String, loser: String, match: MatchRecord): String {
    if (!template.contains("%s")) return template
    val opponent = if (loser == "A") match.sideB else match.sideA
    return template.replace("%s", opponent)
}

private fun percent(rate: Double): String = "${(rate * 100).toInt()}%"

private fun qrBitmap(value: String, size: Int = 640): Bitmap {
    val matrix = QRCodeWriter().encode(value, BarcodeFormat.QR_CODE, size, size)
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
        for (x in 0 until size) pixels[y * size + x] = if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply { setPixels(pixels, 0, size, 0, 0, size, size) }
}

private fun countdownText(milliseconds: Long): String {
    val seconds = (milliseconds.coerceAtLeast(0L) + 999L) / 1000L
    return "%02d:%02d".format(seconds / 60L, seconds % 60L)
}

private fun finishTypeLabel(value: String): String = when (value) {
    "NORMAL" -> "正常结束"
    "FORCED" -> "强制结束"
    "FORFEIT" -> "弃权"
    "RETIRED" -> "伤退"
    "NO_SHOW" -> "未到场"
    "CANCELLED" -> "取消比赛"
    else -> "已结束"
}

private class ScoreSpeaker(context: Context) : TextToSpeech.OnInitListener {
    private val engine = TextToSpeech(context.applicationContext, this)
    private var ready = false

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) engine.language = Locale.SIMPLIFIED_CHINESE
    }

    fun announce(scoreA: Int, scoreB: Int, utteranceId: String) {
        if (!ready) return
        engine.speak("${scoreA}比${scoreB}", TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun close() {
        engine.stop()
        engine.shutdown()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lightSystemBars = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.BLACK)
        enableEdgeToEdge(statusBarStyle = lightSystemBars, navigationBarStyle = lightSystemBars)
        if (android.os.Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        setContent { ArenaTheme { ArenaApp() } }
    }
}

@Composable
private fun ArenaApp() {
    val context = LocalContext.current
    val state = remember { ArenaState(context) }
    val scope = rememberCoroutineScope()
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val payload = result.contents?.let(::parseJoinPayload)
        if (payload == null && result.contents != null) {
            state.message = "这不是有效的比赛二维码"
        } else if (payload != null) {
            scope.launch { state.joinScanned(payload) }
        }
    }
    val startScanner = {
        scanner.launch(
            ScanOptions()
                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setPrompt("扫描比赛二维码")
                .setBeepEnabled(false)
                .setOrientationLocked(false)
        )
    }
    LaunchedEffect(Unit) { state.initialize() }
    BackHandler(state.screen != Screen.LOGIN && state.screen != state.homeScreen(), onBack = state::goBack)
    val fullBoard = state.screen == Screen.SPECTATOR || (state.screen == Screen.SCORE && state.scoreLandscape)
    Surface(modifier = Modifier.fillMaxSize(), color = if (fullBoard) ArenaBoard.background else MaterialTheme.colorScheme.background) {
        WithCourtWatermark {
            when (state.screen) {
                Screen.HOME, Screen.MATCHES, Screen.PLAYERS, Screen.ACHIEVEMENTS, Screen.ADMIN -> AppShell(state) {
                    when (state.screen) {
                        Screen.MATCHES -> MatchesScreen(state, scope, startScanner)
                        Screen.PLAYERS -> PlayerLibraryScreen(state, scope)
                        Screen.ACHIEVEMENTS -> AchievementsScreen(state, scope)
                        Screen.ADMIN -> if (state.canManagePlayers()) AdminScreen(state, scope) else PlayerLibraryScreen(state, scope)
                        else -> if (state.canManagePlayers()) HomeScreen(state, startScanner) else PlayerLibraryScreen(state, scope)
                    }
                }
                else -> Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
                    when (state.screen) {
                        Screen.LOGIN -> LoginScreen(state, scope)
                        Screen.REGISTER, Screen.SETUP -> RegistrationScreen(state, scope, administrator = state.screen == Screen.SETUP)
                        Screen.CLOUD -> CloudScreen(state, scope)
                        Screen.CREATE -> if (state.canManagePlayers()) CreateMatchScreen(state, scope)
                        Screen.CREATE_TOURNAMENT -> if (state.canManagePlayers()) CreateTournamentScreen(state, scope)
                        Screen.SCORE -> if (state.canManagePlayers()) ScoreScreen(state, scope) else SpectatorScreen(state, scope)
                        Screen.SPECTATOR -> SpectatorScreen(state, scope)
                        Screen.TOURNAMENTS -> TournamentScreen(state, scope)
                        else -> Unit
                    }
                }
            }
            Box(Modifier.fillMaxSize()) {
                state.pendingJoinMatchId?.let { JoinMatchDialog(state, it, scope) }
                if (state.canManagePlayers()) state.pendingConflict?.let { ConflictDialog(state, it, scope) }
            }
            state.celebration?.let { LoginCelebrationOverlay(it, state::clearCelebration) }
        }
    }
}

@Composable
private fun AppShell(state: ArenaState, content: @Composable () -> Unit) {
    val isAdmin = state.canManagePlayers()
    val tabs = buildList {
        if (isAdmin) add(Triple(Screen.HOME, "首页", Icons.Outlined.Home))
        add(Triple(Screen.MATCHES, "比赛", Icons.Outlined.History))
        add(Triple(Screen.PLAYERS, "球员库", Icons.Outlined.People))
        add(Triple(Screen.ACHIEVEMENTS, "成就系统", Icons.Outlined.EmojiEvents))
        if (isAdmin) add(Triple(Screen.ADMIN, "管理", Icons.Outlined.AdminPanelSettings))
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp && maxHeight < 560.dp
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    windowInsets = NavigationBarDefaults.windowInsets.union(WindowInsets(bottom = 16.dp))
                ) {
                    tabs.forEach { (screen, label, icon) ->
                        NavigationBarItem(
                            selected = state.screen == screen, onClick = { state.screen = screen },
                            modifier = Modifier.semantics { contentDescription = label },
                            icon = { Icon(icon, null) }, label = { Text(label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                }
            }
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        tabs.forEach { (screen, label, icon) ->
                            NavigationRailItem(
                                selected = state.screen == screen, onClick = { state.screen = screen },
                                modifier = Modifier.semantics { contentDescription = label },
                                icon = { Icon(icon, null) }, label = { Text(label, maxLines = 1) }
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 840.dp).fillMaxSize()) { content() }
                }
            }
        }
    }
}

@Composable
internal fun Notice(state: ArenaState) {
    if (state.message.isNotBlank()) InlineFeedback(state.message, error = !state.online)
}

@Composable
internal fun InlineFeedback(message: String, error: Boolean = true) {
    val tone = ArenaStatus
    Surface(
        color = if (error) tone.cautionContainer else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (error) tone.caution else MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Text(message, Modifier.padding(horizontal = 12.dp, vertical = 10.dp), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun JoinMatchDialog(state: ArenaState, id: String, scope: kotlinx.coroutines.CoroutineScope) {
    var accessCode by remember(id) { mutableStateOf("") }
    val match = state.matches.firstOrNull { it.id == id }
    ArenaAlertDialog(
        onDismissRequest = { state.pendingJoinMatchId = null },
        title = { Text("进入比赛") },
        text = {
            Column {
                Text(match?.let { "${it.sideA} 对 ${it.sideB}" } ?: "比赛")
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = accessCode,
                    onValueChange = { value -> if (value.length <= 4 && value.all(Char::isDigit)) accessCode = value },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("四位比赛密码") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation()
                )
                if (state.message.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    InlineFeedback(state.message)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = accessCode.length == 4, onClick = { scope.launch { state.joinMatch(accessCode) } }) { Text("验证进入") }
        },
        dismissButton = { TextButton(onClick = { state.pendingJoinMatchId = null }) { Text("取消") } }
    )
}

@Composable
private fun CloudScreen(state: ArenaState, scope: kotlinx.coroutines.CoroutineScope) {
    val connectErrorText = stringResource(R.string.cloud_connection_failed)
    var url by rememberSaveable(state.serverUrl) { mutableStateOf(state.serverUrl) }
    var feedback by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(false) }
    FormPage(width = 540.dp) {
        ArenaTopBar("云端设置", onBack = state::goBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ArenaPanel {
                OutlinedTextField(
                    url, { url = it; feedback = "" }, Modifier.fillMaxWidth(), label = { Text("HTTPS 云端地址") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), singleLine = true, enabled = !busy
                )
                if (state.session?.token?.isNotBlank() == true) {
                    Text("更换地址后需重新登录，本机记录按云端地址保存。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (feedback.isNotBlank()) InlineFeedback(feedback, error = !connected)
                Button(
                    enabled = !busy && url.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    onClick = {
                        busy = true
                        feedback = ""
                        scope.launch {
                            try {
                                state.connectServer(url)
                                connected = true
                                feedback = "云端连接成功"
                            } catch (error: Exception) {
                                connected = false
                                feedback = connectionError(error, connectErrorText)
                            } finally { busy = false }
                        }
                    }
                ) { BusyLabel("测试并保存", busy) }
                if (connected && state.session?.token.isNullOrBlank()) {
                    OutlinedButton(onClick = state::logout, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("前往登录") }
                } else if (state.session?.token?.isNotBlank() == true) {
                    OutlinedButton(onClick = { scope.launch { state.refresh() } }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("刷新云端数据") }
                    Notice(state)
                }
            }
        }
    }
}

@Composable
internal fun PasswordField(value: String, onValueChange: (String) -> Unit, title: String, enabled: Boolean) {
    OutlinedTextField(
        value, onValueChange, Modifier.fillMaxWidth(), label = { Text(title) }, enabled = enabled,
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = PasswordVisualTransformation()
    )
}

@Composable
internal fun BusyLabel(label: String, busy: Boolean) {
    if (busy) {
        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(8.dp))
    }
    Text(label)
}

@Composable
internal fun FormPage(width: androidx.compose.ui.unit.Dp = 690.dp, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(Modifier.widthIn(max = width).fillMaxSize(), content = content)
}

@Composable
internal fun CloudControl(state: ArenaState, enabled: Boolean = true) {
    val ready = state.online || (state.session == null && state.cloudReachable)
    val label = when {
        state.checkingCloud -> "连接中"
        state.serverUrl.isBlank() -> "配置云端"
        state.online -> "云端在线"
        ready -> "云端可用"
        else -> "离线模式"
    }
    val colors = MaterialTheme.colorScheme
    val icon = if (ready) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff
    val tint = if (ready) ArenaStatus.positive else colors.onSurfaceVariant
    if (LocalDensity.current.fontScale > 1.4f) {
        IconButton(onClick = state::openCloud, enabled = enabled) { Icon(icon, "云端设置，$label", tint = tint) }
        return
    }
    TextButton(
        onClick = state::openCloud, enabled = enabled,
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "云端设置，$label" },
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = tint)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
    }
}

@Composable
internal fun CourtHero(title: String, action: (@Composable () -> Unit)? = null) {
    Surface(color = HeroBlue, contentColor = Color.White, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min = if (action == null) 128.dp else 158.dp)) {
            val artWidth = if (maxWidth >= 315.dp && LocalDensity.current.fontScale <= 1.30f) 148.dp else 0.dp
            if (artWidth > 0.dp) CourtArtwork(Modifier.align(Alignment.CenterEnd).width(artWidth).height(138.dp).padding(end = 5.dp))
            Column(
                Modifier.align(Alignment.CenterStart).fillMaxWidth().padding(start = 20.dp, end = if (artWidth > 0.dp) artWidth - 8.dp else 20.dp, top = 20.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(title, style = MaterialTheme.typography.headlineMedium)
                action?.invoke()
            }
        }
    }
}

@Composable
private fun HomeScreen(state: ArenaState, onScan: () -> Unit) {
    val active = state.matches.filter { it.status == "LIVE" }
    val finished = state.matches.count { it.status == "FINISHED" }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        ArenaTopBar(stringResource(R.string.app_name), emblem = true) {
            CloudControl(state)
            ArenaActionIcon(Icons.AutoMirrored.Outlined.Logout, "退出", state::logout)
        }
        LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                CourtHero("赛事控制台") {
                    Button(
                        onClick = { state.screen = Screen.CREATE }, modifier = Modifier.heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = HeroAction, contentColor = HeroActionText)
                    ) {
                        Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("创建新比赛")
                    }
                }
            }
            if (state.message.isNotBlank()) item { Notice(state) }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCard("进行中", active.size, ArenaStatus.positive, Modifier.weight(1f)) {
                        state.showFinishedMatches = false
                        state.screen = Screen.MATCHES
                    }
                    MetricCard("已完成", finished, colors.onSurface, Modifier.weight(1f)) {
                        state.showFinishedMatches = true
                        state.screen = Screen.MATCHES
                    }
                    MetricCard("球员", state.players.size, colors.onSurface, Modifier.weight(1f)) { state.screen = Screen.PLAYERS }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickAction("扫码加入比赛", Icons.Outlined.QrCodeScanner, Modifier.weight(1f), onScan)
                    QuickAction("专业赛事赛程", Icons.Outlined.EditCalendar, Modifier.weight(1f)) {
                        state.selectedTournamentId = null
                        state.screen = Screen.TOURNAMENTS
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("正在进行", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = {
                        state.showFinishedMatches = false
                        state.screen = Screen.MATCHES
                    }, modifier = Modifier.heightIn(min = 48.dp)) { Text("比赛记录") }
                }
            }
            if (active.isEmpty()) item { EmptyCard("当前没有进行中的比赛") }
            items(active.take(5), key = { it.id }) { match -> MatchListCard(match) { state.openMatch(match) } }
        }
    }
}

@Composable
private fun MetricCard(label: String, value: Int, accent: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            ArenaNumber(value, 30.sp, accent)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun QuickAction(label: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 11.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.width(8.dp))
            Text(label, color = MaterialTheme.colorScheme.onSecondaryContainer, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
internal fun SectionTitle(title: String, subtitle: String? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        if (!subtitle.isNullOrBlank()) Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun EmptyCard(text: String, icon: ImageVector = Icons.Outlined.SportsTennis) {
    ArenaPanel {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.secondary)
            Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun callStatusLabel(value: String?) = when (value) {
    "CALLED" -> "已呼叫"
    "READY" -> "已就绪"
    "LATE" -> "迟到"
    "NO_SHOW" -> "未到场"
    else -> "待上场"
}

private fun MatchRecord.tableLabel() = if (tableNo.isBlank()) "未分配球桌" else "球桌 $tableNo"
private fun MatchRecord.gamesA() = if (mode == "TEAM") teamWinsA else setsA
private fun MatchRecord.gamesB() = if (mode == "TEAM") teamWinsB else setsB

@Composable
internal fun MatchListCard(match: MatchRecord, onDelete: (() -> Unit)? = null, onClick: () -> Unit) {
    val game = match.currentPoints()
    val tone = ArenaStatus
    val colors = MaterialTheme.colorScheme
    val live = match.status == "LIVE"
    Surface(
        onClick = onClick, modifier = Modifier.fillMaxWidth(), color = colors.surface,
        shape = MaterialTheme.shapes.large
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(match.tableLabel(), color = colors.secondary, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (match.eventName.isNotBlank()) Text(match.eventName, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                StatusBadge(
                    if (!live) finishTypeLabel(match.finishType) else if (match.isProfessional()) callStatusLabel(match.callStatus) else "进行中",
                    if (live) tone.positive else colors.onSurfaceVariant,
                    if (live) colors.secondaryContainer else colors.surfaceVariant
                )
                if (onDelete != null) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.Delete, "删除对局 ${match.sideA} 对 ${match.sideB}", tint = colors.onSurfaceVariant)
                    }
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${if (match.isProfessional()) "专业" else "娱乐"} · ${modeLabel(match.mode)} · ${formatLabel(match.format)}", Modifier.weight(1f), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                if (match.hasAccessCode && !match.accessGranted) {
                    Icon(Icons.Outlined.Lock, "比赛设有密码", Modifier.size(16.dp), tint = tone.caution)
                }
                Text(if (match.mode == "TEAM") "场分" else "局分", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                if (live) Text("当前局", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            }
            ListScoreRow(match.sideA, "甲", match.gamesA(), game.a.takeIf { live }, tone.sideA)
            ListScoreRow(match.sideB, "乙", match.gamesB(), game.b.takeIf { live }, tone.sideB)
        }
    }
}

@Composable
private fun ListScoreRow(name: String, side: String, games: Int, points: Int?, color: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        SideMark(side, color, Modifier.size(28.dp))
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        ArenaNumber(games, 20.sp, MaterialTheme.colorScheme.onSurface, Modifier.widthIn(min = 32.dp), TextAlign.Center)
        if (points != null) ArenaNumber(points, 23.sp, color, Modifier.widthIn(min = 42.dp), TextAlign.Center)
    }
}

@Composable
private fun MatchesScreen(state: ArenaState, scope: kotlinx.coroutines.CoroutineScope, onScan: () -> Unit) {
    LaunchedEffect(Unit) { state.refresh() }
    val list = state.matches.filter { it.status == if (state.showFinishedMatches) "FINISHED" else "LIVE" }
    val canDelete = state.canManagePlayers()
    var deleteMatchId by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        ArenaTopBar("比赛记录") {
            ArenaActionIcon(Icons.Outlined.QrCodeScanner, "扫码加入", onScan)
            ArenaActionIcon(Icons.Outlined.Refresh, "刷新云端数据", {
                if (state.session?.token.isNullOrBlank()) state.openCloud() else scope.launch { state.refresh() }
            })
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            SelectorRow(listOf("LIVE" to "进行中", "FINISHED" to "已完成"), if (state.showFinishedMatches) "FINISHED" else "LIVE") {
                state.showFinishedMatches = it == "FINISHED"
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.message.isNotBlank()) item { Notice(state) }
            if (list.isEmpty()) item { EmptyCard(if (state.showFinishedMatches) "还没有已完成的比赛" else "当前没有进行中的比赛") }
            items(list, key = { it.id }) { match ->
                MatchListCard(match, onDelete = if (canDelete) ({ deleteMatchId = match.id }) else null) { state.openMatch(match) }
            }
        }
    }
    val target = state.matches.firstOrNull { it.id == deleteMatchId }
    if (canDelete && target != null) {
        DeleteMatchDialog(state, scope, target, onDismiss = { deleteMatchId = null })
    }
}

@Composable
private fun DeleteMatchDialog(state: ArenaState, scope: kotlinx.coroutines.CoroutineScope, match: MatchRecord, onDismiss: () -> Unit) {
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    ArenaAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("删除对局") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("确定删除「${match.sideA} 对 ${match.sideB}」？")
                if (match.eventName.isNotBlank()) Text(match.eventName)
                Text("删除后无法恢复，相关战绩和成就会重新计算。")
                if (match.tournamentId.isNotBlank()) Text("赛事赛程会保留原签位。")
                if (error.isNotBlank()) InlineFeedback(error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                onClick = {
                    busy = true
                    error = ""
                    scope.launch {
                        try {
                            state.deleteMatch(match.id)
                            onDismiss()
                        }
                        catch (exception: CancellationException) { throw exception }
                        catch (exception: Exception) { error = connectionError(exception, "删除失败") }
                        finally { busy = false }
                    }
                }
            ) { BusyLabel("确认删除", busy) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("取消") } }
    )
}

@Composable
private fun SpectatorScreen(state: ArenaState, scope: kotlinx.coroutines.CoroutineScope) {
    val match = state.matches.firstOrNull { it.id == state.selectedMatchId } ?: return
    val board = ArenaBoard
    val activity = LocalActivity.current
    var now by remember(match.id) { mutableStateOf(System.currentTimeMillis()) }
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    LaunchedEffect(match.id) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    LaunchedEffect(match.id) {
        while (state.session?.token?.isNotBlank() == true) {
            state.refreshMatch(match.id)
            delay(2_500L)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 620.dp
        val compact = maxHeight < 460.dp
        Column(Modifier.fillMaxSize().padding(horizontal = if (wide) 20.dp else 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(match.eventName.ifBlank { "观众大屏" }, color = board.text, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${match.tableLabel()} · ${modeLabel(match.mode)}", color = board.muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (state.session?.token?.isNotBlank() == true) {
                    IconButton(onClick = { scope.launch { state.refreshMatch(match.id) } }) {
                        Icon(Icons.Outlined.Refresh, "刷新比分", tint = board.accent)
                    }
                }
                TextButton(onClick = state::goBack, modifier = Modifier.heightIn(min = 48.dp)) { Text("退出大屏", color = board.accent) }
            }
            BoardSummary(match, now, compact = compact)
            val game = match.currentPoints()
            val server = servingSide(match).takeIf { match.status != "FINISHED" }
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ScoreTile(match.sideA, "甲", game.a, ScoreA, ScoreASecondary, server == "A", Modifier.weight(1f).fillMaxSize(), large = true)
                ScoreTile(match.sideB, "乙", game.b, ScoreB, ScoreBSecondary, server == "B", Modifier.weight(1f).fillMaxSize(), large = true)
            }
        }
    }
}

private data class GroupStanding(
    val name: String,
    var played: Int = 0,
    var wins: Int = 0,
    var losses: Int = 0,
    var gamesFor: Int = 0,
    var gamesAgainst: Int = 0,
    var pointsFor: Int = 0,
    var pointsAgainst: Int = 0
)

private fun tournamentStandings(tournament: TournamentRecord, matches: List<MatchRecord>, groupName: String): List<GroupStanding> {
    val fixtures = tournament.fixtures.filter { it.groupName == groupName }
    val names = fixtures.flatMap { listOf(it.sideA, it.sideB) }.filter(String::isNotBlank).distinct()
    val values = names.associateWith { GroupStanding(it) }
    fixtures.forEach { fixture ->
        val match = matches.firstOrNull { it.id == fixture.matchId && it.status == "FINISHED" && (!it.isProfessional() || it.resultConfirmed) } ?: return@forEach
        val a = values[fixture.sideA] ?: return@forEach
        val b = values[fixture.sideB] ?: return@forEach
        a.played += 1
        b.played += 1
        a.gamesFor += match.setsA
        a.gamesAgainst += match.setsB
        b.gamesFor += match.setsB
        b.gamesAgainst += match.setsA
        a.pointsFor += match.totalPointsA
        a.pointsAgainst += match.totalPointsB
        b.pointsFor += match.totalPointsB
        b.pointsAgainst += match.totalPointsA
        if (match.winner == "A") { a.wins += 1; b.losses += 1 } else if (match.winner == "B") { b.wins += 1; a.losses += 1 }
    }
    fun ratio(forValue: Int, againstValue: Int): Double = if (againstValue == 0) forValue.toDouble() else forValue.toDouble() / againstValue
    return values.values.sortedWith(
        compareByDescending<GroupStanding> { it.wins }
            .thenByDescending { ratio(it.gamesFor, it.gamesAgainst) }
            .thenByDescending { ratio(it.pointsFor, it.pointsAgainst) }
            .thenBy { it.name }
    )
}

@Composable
private fun TournamentScreen(state: ArenaState, scope: kotlinx.coroutines.CoroutineScope) {
    val selected = state.tournaments.firstOrNull { it.id == state.selectedTournamentId }
    FormPage {
        ArenaTopBar(selected?.name ?: "专业赛事赛程", onBack = state::goBack) {
            if (selected != null) ArenaActionIcon(Icons.Outlined.Refresh, "刷新赛程", { scope.launch { state.refresh() } }, state.online)
        }
        if (selected == null) {
            LazyColumn(
                Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    FilledAction("创建赛程", Icons.Default.Add) { state.screen = Screen.CREATE_TOURNAMENT }
                }
                if (state.message.isNotBlank()) item { Notice(state) }
                if (state.tournaments.isEmpty()) item { EmptyCard("还没有专业赛事赛程", Icons.Outlined.EditCalendar) }
                items(state.tournaments, key = { it.id }) { tournament ->
                    Surface(
                        onClick = { state.selectedTournamentId = tournament.id }, modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Outlined.EditCalendar, null, tint = MaterialTheme.colorScheme.secondary)
                            Column(Modifier.weight(1f)) {
                                Text(tournament.name, style = MaterialTheme.typography.titleMedium)
                                Text("${tournamentLabel(tournament.format)} · ${tournament.participants.size} 人", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusBadge(
                                if (tournament.status == "FINISHED") "已结束" else "进行中",
                                MaterialTheme.colorScheme.onSecondaryContainer, MaterialTheme.colorScheme.secondaryContainer
                            )
                        }
                    }
                }
            }
        } else {
            TournamentDetail(selected, state, scope)
        }
    }
}

private fun tournamentLabel(format: String) = if (format == "KNOCKOUT") "单淘汰赛" else "小组循环"

@Composable
private fun TournamentDetail(tournament: TournamentRecord, state: ArenaState, scope: kotlinx.coroutines.CoroutineScope) {
    val matches = remember(state.matches) { state.matches.associateBy { it.id } }
    val roundRobin = tournament.format == "ROUND_ROBIN"
    val standings = remember(tournament, state.matches) {
        if (roundRobin) tournament.fixtures.map { it.groupName }.distinct().associateWith { tournamentStandings(tournament, state.matches, it) }
        else emptyMap()
    }
    val groups = remember(tournament.fixtures, roundRobin) {
        tournament.fixtures.groupBy { if (roundRobin) "${it.groupName} · 第${it.round}轮" else "第${it.round}轮" }
    }
    val colors = MaterialTheme.colorScheme
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        item {
            ArenaPanel(color = colors.secondaryContainer) {
                Text("${tournamentLabel(tournament.format)} · ${formatLabel(tournament.gameFormat)}", color = colors.onSecondaryContainer, style = MaterialTheme.typography.titleMedium)
                Text("${tournament.participants.size} 人 · ${tournament.fixtures.size} 场", color = colors.onSecondaryContainer, style = MaterialTheme.typography.bodySmall)
            }
        }
        standings.forEach { (group, values) ->
            item { SectionTitle("$group 排名", "胜场 · 局分率 · 小分率") }
            items(values.size) { index ->
                val standing = values[index]
                ArenaPanel {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ArenaNumber(index + 1, 23.sp, colors.secondary, Modifier.widthIn(min = 28.dp), TextAlign.Center)
                        Text(standing.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text("${standing.wins}胜 ${standing.losses}负", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        groups.forEach { (label, fixtures) ->
            item { SectionTitle(label) }
            items(fixtures.sortedBy { it.position }, key = { it.id }) { fixture ->
                val match = matches[fixture.matchId]
                val deleted = fixture.matchId in state.deletedMatchIds
                ArenaPanel {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${fixture.sideA.ifBlank { "待定" }} 对 ${fixture.sideB.ifBlank { "待定" }}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                when {
                                    deleted -> "对局已删除"
                                    fixture.winner.isNotBlank() -> "晋级：${fixture.winner}"
                                    match == null -> "等待晋级"
                                    else -> callStatusLabel(match.callStatus)
                                },
                                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant
                            )
                        }
                        if (match != null) TextButton(onClick = { state.openMatch(match) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(if (match.status == "FINISHED") "查看" else "计分") }
                    }
                }
            }
        }
        if (state.message.isNotBlank()) item { Notice(state) }
        item { OutlinedButton(onClick = { scope.launch { state.refresh() } }, enabled = state.session?.token?.isNotBlank() == true, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("刷新赛程") } }
    }
}

@Composable
private fun CreateTournamentScreen(state: ArenaState, scope: kotlinx.coroutines.CoroutineScope) {
    var name by rememberSaveable { mutableStateOf("") }
    var format by rememberSaveable { mutableStateOf("ROUND_ROBIN") }
    var gameFormat by rememberSaveable { mutableStateOf("BEST_OF_5") }
    var participantsText by rememberSaveable { mutableStateOf("") }
    var groupCount by rememberSaveable { mutableStateOf("1") }
    val participants = participantsText.replace('，', '\n').replace(',', '\n').lines().map(String::trim).filter(String::isNotBlank).distinct()
    FormPage {
        ArenaTopBar("创建专业赛事", onBack = state::goBack)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Notice(state)
            ArenaPanel {
                OutlinedTextField(name, { name = it.take(80) }, Modifier.fillMaxWidth(), label = { Text("赛事名称") }, singleLine = true)
                SectionTitle("赛制")
                SelectorRow(listOf("ROUND_ROBIN" to "小组循环", "KNOCKOUT" to "单淘汰赛"), format) { format = it }
                SectionTitle("单场局制")
                SelectorRow(listOf("BEST_OF_3", "BEST_OF_5", "BEST_OF_7").map { it to formatLabel(it) }, gameFormat) { gameFormat = it }
                if (format == "ROUND_ROBIN") OutlinedTextField(
                    groupCount, { if (it.all(Char::isDigit) && it.length <= 2) groupCount = it }, Modifier.fillMaxWidth(),
                    label = { Text("小组数量") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
            ArenaPanel {
                OutlinedTextField(participantsText, { participantsText = it }, Modifier.fillMaxWidth(), minLines = 4, maxLines = 8, label = { Text("参赛名单，每行一人") })
                Text("共 ${participants.size} 人", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            if (!state.online) InlineFeedback("联网后可生成专业赛事赛程")
        }
        FormFooter {
            FilledAction("生成赛程", Icons.Outlined.EditCalendar, enabled = state.online && name.isNotBlank() && participants.size in 2..32) {
                val tournament = state.createTournament(name, format, participants, gameFormat, groupCount.toIntOrNull() ?: 1) ?: return@FilledAction
                scope.launch {
                    state.syncTournament(tournament)
                    state.matches.filter { it.tournamentId == tournament.id }.forEach { state.sync(it) }
                }
            }
        }
    }
}

@Composable
private fun CreateMatchScreen(state: ArenaState, scope: kotlinx.coroutines.CoroutineScope) {
    var matchLevel by rememberSaveable { mutableStateOf(MATCH_LEVEL_CASUAL) }
    var mode by rememberSaveable { mutableStateOf("SINGLE") }
    var format by rememberSaveable { mutableStateOf("BEST_OF_3") }
    var firstServer by rememberSaveable { mutableStateOf("A") }
    var eventName by rememberSaveable { mutableStateOf("") }
    var tableNo by rememberSaveable { mutableStateOf("") }
    var sideA by rememberSaveable { mutableStateOf("") }
    var sideB by rememberSaveable { mutableStateOf("") }
    var rosterA by rememberSaveable { mutableStateOf("") }
    var rosterB by rememberSaveable { mutableStateOf("") }
    var showPlayerPicker by rememberSaveable { mutableStateOf(false) }
    val formats = if (mode == "TEAM") listOf("TEAM_SWAYTHLING", "TEAM_CORBILLON", "TEAM_OLYMPIC", "TEAM_SEVEN") else listOf("ONE", "BEST_OF_3", "BEST_OF_5", "BEST_OF_7")
    val playersA = parseRoster(rosterA)
    val playersB = parseRoster(rosterB)
    val lineup = if (mode == "TEAM") buildTeamLineup(format, playersA, playersB) else null
    val rosterReady = when (mode) {
        "DOUBLE" -> playersA.size == 2 && playersB.size == 2
        "TEAM" -> lineup != null
        else -> sideA.isBlank() || sideB.isBlank() || !sideA.trim().equals(sideB.trim(), ignoreCase = true)
    }

    FormPage {
        ArenaTopBar("创建比赛", onBack = state::goBack)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ArenaPanel {
                SectionTitle("比赛类型")
                SelectorRow(listOf("SINGLE" to "单打", "DOUBLE" to "双打", "TEAM" to "团体"), mode) {
                    if (it != mode) {
                        mode = it
                        format = if (it == "TEAM") "TEAM_SWAYTHLING" else "BEST_OF_3"
                    }
                }
                SectionTitle(if (mode == "TEAM") "队伍信息" else "对阵信息")
                if (mode == "SINGLE") {
                    OutlinedButton(
                        onClick = { showPlayerPicker = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.People, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("从球员库选择")
                    }
                }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val labelA = if (mode == "TEAM") "甲队名称" else "甲方名称"
                    val labelB = if (mode == "TEAM") "乙队名称" else "乙方名称"
                    if (maxWidth >= 280.dp && LocalDensity.current.fontScale <= 1.3f) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(sideA, { sideA = it }, Modifier.weight(1f), label = { Text(labelA) }, singleLine = true)
                            OutlinedTextField(sideB, { sideB = it }, Modifier.weight(1f), label = { Text(labelB) }, singleLine = true)
                        }
                    } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(sideA, { sideA = it }, Modifier.fillMaxWidth(), label = { Text(labelA) }, singleLine = true)
                        OutlinedTextField(sideB, { sideB = it }, Modifier.fillMaxWidth(), label = { Text(labelB) }, singleLine = true)
                    }
                }
                if (mode == "DOUBLE" || mode == "TEAM") {
                    OutlinedTextField(rosterA, { rosterA = it }, Modifier.fillMaxWidth(), label = { Text(if (mode == "TEAM") "甲队名单，用逗号分隔" else "甲方球员，用逗号分隔") }, singleLine = true)
                    OutlinedTextField(rosterB, { rosterB = it }, Modifier.fillMaxWidth(), label = { Text(if (mode == "TEAM") "乙队名单，用逗号分隔" else "乙方球员，用逗号分隔") }, singleLine = true)
                    if (!rosterReady) InlineFeedback(if (mode == "DOUBLE") "双打双方均需填写2名球员" else "${formatLabel(format)}双方均需至少填写${requiredTeamPlayers(format)}名球员")
                } else if (!rosterReady) {
                    InlineFeedback("请选择两名不同的球员")
                }
            }
            ArenaPanel {
                SectionTitle("使用场景")
                SelectorRow(listOf(MATCH_LEVEL_CASUAL to "日常娱乐", MATCH_LEVEL_PROFESSIONAL to "专业赛事"), matchLevel) { matchLevel = it }
                SectionTitle("比赛局制")
                SelectorRow(formats.map { it to formatLabel(it) }, format) { format = it }
                SectionTitle("首个发球方")
                SelectorRow(listOf("A" to "甲方", "B" to "乙方"), firstServer) { firstServer = it }
            }
            ArenaPanel {
                OutlinedTextField(eventName, { eventName = it }, Modifier.fillMaxWidth(), label = { Text("赛事名称，可选") }, singleLine = true)
                OutlinedTextField(tableNo, { tableNo = it }, Modifier.fillMaxWidth(), label = { Text("球桌编号，可选") }, singleLine = true)
            }
            val colors = MaterialTheme.colorScheme
            ArenaPanel(color = colors.secondaryContainer) {
                Text(if (mode == "TEAM") "团体模板" else "计分规则", style = MaterialTheme.typography.titleMedium, color = colors.onSecondaryContainer)
                Text(if (mode == "TEAM") "${formatLabel(format)} · 每场单打按五局三胜" else "11 分制，领先 2 分获胜；${formatLabel(format)}", color = colors.onSecondaryContainer, style = MaterialTheme.typography.bodySmall)
                lineup?.labels?.forEachIndexed { index, label ->
                    Text("${index + 1}. $label", color = colors.onSecondaryContainer, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        FormFooter {
            FilledAction("开始比赛", Icons.Outlined.PlayArrow, enabled = rosterReady) {
                val match = MatchRecord(
                    id = UUID.randomUUID().toString(), eventName = eventName.trim(), tableNo = tableNo.trim(),
                    mode = mode, format = format, sideA = sideA.trim().ifBlank { "甲方" }, sideB = sideB.trim().ifBlank { "乙方" },
                    sideAPlayers = if (mode == "SINGLE") listOf(sideA.trim()).filter(String::isNotBlank) else playersA,
                    sideBPlayers = if (mode == "SINGLE") listOf(sideB.trim()).filter(String::isNotBlank) else playersB,
                    firstServer = firstServer, legFirstServer = firstServer,
                    accessCode = generateAccessCode(), accessGranted = true, hasAccessCode = true, matchLevel = matchLevel,
                    teamLegs = lineup?.labels.orEmpty(), teamParticipantsA = lineup?.participantsA.orEmpty(),
                    teamParticipantsB = lineup?.participantsB.orEmpty(), serviceSetupRequired = mode == "DOUBLE" || mode == "TEAM"
                )
                val created = state.createMatch(match)
                scope.launch { state.sync(created) }
            }
        }
    }
    if (showPlayerPicker && mode == "SINGLE") {
        LaunchedEffect(Unit) { state.refresh(includeMatches = false) }
        SinglePlayerPicker(state, sideA, sideB, onDismiss = { showPlayerPicker = false }) { first, second ->
            sideA = first.name
            sideB = second.name
            showPlayerPicker = false
        }
    }
}

@Composable
private fun FormFooter(content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) { content() }
        }
    }
}

@Composable
private fun FilledAction(label: String, icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
        Icon(icon, null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectorRow(items: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (key, label) ->
            FilterChip(selected = selected == key, onClick = { onSelect(key) }, modifier = Modifier.heightIn(min = 48.dp), label = { Text(label) })
        }
    }
}

@Composable
private fun ScoreScreen(state: ArenaState, scope: kotlinx.coroutines.CoroutineScope) {
    val match = state.matches.firstOrNull { it.id == state.selectedMatchId }
    if (match == null) {
        state.screen = Screen.HOME
        return
    }
    val game = match.currentPoints()
    val board = ArenaBoard
    val finished = match.status == "FINISHED"
    val context = LocalContext.current
    val activity = LocalActivity.current
    val haptic = LocalHapticFeedback.current
    val speaker = remember { ScoreSpeaker(context) }
    var now by remember(match.id) { mutableStateOf(System.currentTimeMillis()) }
    var forceStep by remember(match.id) { mutableStateOf(0) }
    var showPassword by remember(match.id) { mutableStateOf(false) }
    var showQr by remember(match.id) { mutableStateOf(false) }
    var showPunishment by remember(match.id) { mutableStateOf(false) }
    var showResultConfirm by remember(match.id) { mutableStateOf(false) }
    var showIntervalPrompt by remember(match.id) { mutableStateOf(false) }
    var handledIntervalPrompt by remember(match.id) { mutableStateOf("") }
    var showTimeoutPicker by remember(match.id) { mutableStateOf(false) }
    var showUndo by remember(match.id) { mutableStateOf(false) }
    var showSpecialFinish by remember(match.id) { mutableStateOf(false) }
    var showOrderCorrection by remember(match.id) { mutableStateOf(false) }
    var showServiceSetup by remember(match.id) { mutableStateOf(false) }
    var showExpediteConfirm by remember(match.id) { mutableStateOf(false) }
    var dismissedExpediteGame by remember(match.id) { mutableStateOf(-1) }
    var showEvents by remember(match.id) { mutableStateOf(false) }
    var showOperations by remember(match.id) { mutableStateOf(false) }
    var noticeText by remember(match.id) { mutableStateOf("") }
    var seenNoticeEventId by remember(match.id) { mutableStateOf(match.events.lastOrNull()?.id.orEmpty()) }
    val landscapeMode = state.scoreLandscape

    fun submit(updated: MatchRecord?) {
        updated?.let { scope.launch { state.sync(it) } }
    }

    fun addPoint(side: String, serviceFault: Boolean = false) {
        val spokenA = game.a + if (side == "A") 1 else 0
        val spokenB = game.b + if (side == "B") 1 else 0
        val updated = if (serviceFault) state.callServiceFault(match.id) else state.applyPoint(match.id, side)
        if (updated != null && updated.updatedAt != match.updatedAt) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (state.voiceEnabled) speaker.announce(spokenA, spokenB, "score-${match.id}-${updated.updatedAt}")
            submit(updated)
        }
    }

    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            speaker.close()
        }
    }
    DisposableEffect(landscapeMode) {
        activity?.requestedOrientation = if (landscapeMode) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        onDispose { }
    }
    LaunchedEffect(match.id) {
        while (state.screen == Screen.SCORE) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    LaunchedEffect(match.id) {
        while (state.session?.token?.isNotBlank() == true && state.screen == Screen.SCORE) {
            state.pollScore(match.id)
            delay(if (state.online) 2_500L else 7_500L)
        }
    }
    LaunchedEffect(match.id, state.passwordNoticeMatchId) {
        if (state.passwordNoticeMatchId == match.id) {
            showPassword = true
            state.passwordNoticeMatchId = null
        }
    }
    LaunchedEffect(match.id, state.penaltyNoticeMatchId, finished, match.penaltyName) {
        if (!match.isProfessional() && finished && match.winner != "DRAW" && match.penaltyName.isBlank() && state.penaltyNoticeMatchId == match.id) {
            if (state.canDrawPenalty(match)) showPunishment = true
            state.penaltyNoticeMatchId = null
        }
    }
    LaunchedEffect(match.id, state.resultNoticeMatchId, match.resultConfirmed) {
        if (match.isProfessional() && finished && !match.resultConfirmed && state.resultNoticeMatchId == match.id) {
            showResultConfirm = true
            state.resultNoticeMatchId = null
        }
    }
    LaunchedEffect(match.intervalPromptId, match.intervalEndsAt) {
        if (match.intervalPromptId.isNotBlank() && match.intervalEndsAt == 0L && handledIntervalPrompt != match.intervalPromptId) {
            handledIntervalPrompt = match.intervalPromptId
            showIntervalPrompt = true
        } else if (match.intervalEndsAt > 0L) {
            showIntervalPrompt = false
        }
    }
    LaunchedEffect(match.events.lastOrNull()?.id) {
        val latest = match.events.lastOrNull() ?: return@LaunchedEffect
        if (latest.id != seenNoticeEventId && latest.type in listOf("TOWEL", "CHANGE_ENDS")) noticeText = latest.text
        seenNoticeEventId = latest.id
    }
    val activePause = if (match.timeoutStartedAt > 0L) (minOf(now, match.timeoutEndsAt) - match.timeoutStartedAt).coerceAtLeast(0L) else 0L
    val elapsed = if (match.gameStartedAt > 0L) (now - match.gameStartedAt - match.gamePausedMillis - activePause).coerceAtLeast(0L) else 0L
    LaunchedEffect(elapsed / 1_000L, match.currentGame, match.expediteActive, game.a + game.b) {
        if (!finished && !match.expediteActive && game.a + game.b < 18 && elapsed >= 600_000L && dismissedExpediteGame != match.currentGame) {
            showExpediteConfirm = true
        }
    }
    LaunchedEffect(match.serviceSetupRequired, showPassword) {
        if (!finished && match.serviceSetupRequired && !showPassword) showServiceSetup = true
    }

    val blockedByClock = match.timeoutEndsAt > now || match.intervalEndsAt > now
    val scoringEnabled = !finished && !blockedByClock && !match.serviceSetupRequired
    val faultEnabled = scoringEnabled && serviceFaultPlayer(match) != null
    val onServiceFault = { addPoint(receivingSide(match), serviceFault = true) }

    if (landscapeMode) {
        LandscapeScoreContent(
            match = match, now = now, scoringEnabled = scoringEnabled, voiceEnabled = state.voiceEnabled,
            canUndo = state.canUndo(match.id), onVoiceChange = state::updateVoiceSetting, onPoint = { addPoint(it) },
            faultEnabled = faultEnabled, onServiceFault = onServiceFault,
            onUndo = { showUndo = true }, onExit = { state.scoreLandscape = false }
        )
    } else FormPage(width = 740.dp) {
        ArenaTopBar(if (match.tableNo.isBlank()) "比赛计分" else match.tableLabel(), onBack = state::goBack) {
            ArenaActionIcon(Icons.Outlined.Visibility, "观众大屏", { state.showSpectator() })
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(color = board.background, contentColor = board.text, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (match.eventName.isNotBlank()) {
                        Text(match.eventName, Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    BoardSummary(match, now, compact = false, showTimer = false)
                    val server = servingSide(match).takeIf { !finished && !match.serviceSetupRequired }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScoreTile(match.sideA, "甲", game.a, ScoreA, ScoreASecondary, server == "A", Modifier.weight(1f), enabled = scoringEnabled) { addPoint("A") }
                        ScoreTile(match.sideB, "乙", game.b, ScoreB, ScoreBSecondary, server == "B", Modifier.weight(1f), enabled = scoringEnabled) { addPoint("B") }
                    }
                }
            }
            SyncStatusCard(state, match)
            if (match.timeoutEndsAt > now) CountdownCard("${if (match.activeTimeoutSide == "A") match.sideA else match.sideB} 暂停", match.timeoutEndsAt - now) { submit(state.endCountdown(match.id, "TIMEOUT")) }
            if (match.intervalEndsAt > now) CountdownCard("局间休息", match.intervalEndsAt - now) { submit(state.endCountdown(match.id, "INTERVAL")) }

            if (finished && match.isProfessional() && !match.resultConfirmed) {
                FilledAction("确认并封存结果", Icons.Default.CheckCircle) { showResultConfirm = true }
            }
            if (match.isProfessional() && match.resultConfirmed) {
                InlineFeedback("结果已由 ${match.resultConfirmedBy.ifBlank { "裁判" }} 确认", error = false)
            }
            if (match.upsetRecipient() != null) {
                val winner = if (match.winner == "A") match.sideA else match.sideB
                InlineFeedback("$winner 达成「${PlayerAchievement.UPSET.title}」", error = false)
            }
            if (finished && match.penaltyName.isNotBlank()) {
                ArenaPanel(color = ArenaStatus.cautionContainer) {
                    Text("惩罚结果", style = MaterialTheme.typography.titleMedium, color = ArenaStatus.caution)
                    Text("负方：${if (match.penaltyLoser == "A") match.sideA else match.sideB}", color = ArenaStatus.caution, style = MaterialTheme.typography.bodySmall)
                    Text(match.penaltyName, color = ArenaStatus.caution, style = MaterialTheme.typography.titleMedium)
                }
            }
            if (!match.isProfessional() && finished && match.winner != "DRAW" && match.penaltyName.isBlank() && state.canDrawPenalty(match)) {
                OutlinedButton(onClick = { showPunishment = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("惩罚转盘") }
            }
            if (!finished) ArenaPanel {
                SectionTitle("裁判操作")
                ActionPair {
                    ScoreAction("撤销", Modifier.weight(1f), state.canUndo(match.id), Icons.AutoMirrored.Outlined.Undo) { showUndo = true }
                    ScoreAction("暂停", Modifier.weight(1f), !blockedByClock, Icons.Outlined.Timer) { showTimeoutPicker = true }
                }
                ActionPair {
                    ScoreAction("重发球", Modifier.weight(1f), scoringEnabled) { submit(state.recordLet(match.id)) }
                    ScoreAction("发球违例", Modifier.weight(1f), faultEnabled, onClick = onServiceFault)
                }
                ActionPair {
                    ScoreAction("顺序纠正", Modifier.weight(1f)) { showOrderCorrection = true }
                    ScoreAction("比赛日志", Modifier.weight(1f)) { showEvents = true }
                }
                ScoreAction(if (match.expediteActive) "促进行球已启用" else "促进行球", Modifier.fillMaxWidth(),
                    !match.expediteActive && game.a + game.b < 18) { showExpediteConfirm = true }
                if (match.isProfessional()) ScoreAction("球台呼叫与签到", Modifier.fillMaxWidth()) { showOperations = true }
            } else {
                OutlinedButton(onClick = { showEvents = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("比赛日志") }
                if (state.canUndo(match.id)) ScoreAction("撤销", Modifier.fillMaxWidth(), icon = Icons.AutoMirrored.Outlined.Undo) { showUndo = true }
            }
            if (match.expediteActive && !finished) {
                ExpeditedPlayCard(match, onChange = { submit(state.changeExpediteReturns(match.id, it)) }, onAwardReceiver = { addPoint(receivingSide(match)) })
            }
            ArenaPanel {
                SectionTitle("展示与共享")
                ActionPair {
                    ScoreAction("横屏裁判", Modifier.weight(1f)) { state.scoreLandscape = true }
                    ScoreAction("观众大屏", Modifier.weight(1f)) { state.showSpectator() }
                }
                if (match.accessCode.isNotBlank()) ActionPair {
                    ScoreAction("查看密码", Modifier.weight(1f)) { showPassword = true }
                    ScoreAction("加入二维码", Modifier.weight(1f)) { showQr = true }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("中文语音报分", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = state.voiceEnabled, onCheckedChange = state::updateVoiceSetting, modifier = Modifier.semantics { contentDescription = "中文语音报分" })
                }
            }
            if (!finished) ActionPair {
                ScoreAction("特殊结束", Modifier.weight(1f)) { showSpecialFinish = true }
                ScoreAction("强制结束", Modifier.weight(1f), destructive = true) { forceStep = 1 }
            }
            if (match.gameScores.size > 1 || match.teamResults.isNotEmpty()) {
                ArenaPanel {
                    SectionTitle(if (match.mode == "TEAM") "场次记录" else "局分记录")
                    match.teamResults.forEach { ResultRow(it) }
                    if (match.mode != "TEAM") match.gameScores.dropLast(if (finished) 0 else 1).forEachIndexed { index, value -> ResultRow("第 ${index + 1} 局    ${value.a} : ${value.b}") }
                }
            }
            Notice(state)
        }
    }
    if (forceStep > 0) ForceFinishDialog(match, forceStep, { forceStep = it }) { tieDecision, reason ->
        state.forceFinish(match.id, tieDecision, reason)?.let { updated ->
            forceStep = 0
            submit(updated)
        }
    }
    if (showPassword && match.accessCode.isNotBlank()) {
        PasswordDialog(match.accessCode) { showPassword = false }
    }
    if (showQr && match.accessCode.isNotBlank()) QrJoinDialog(match) { showQr = false }
    if (showPunishment) {
        PunishmentDialog(
            match = match,
            initialLoser = if (match.winner == "A") "B" else "A",
            onDismiss = { showPunishment = false },
            onDraw = { loser, name ->
                state.drawPenalty(match.id, loser, name)?.let { updated -> scope.launch { state.sync(updated) } }
                showPunishment = false
            }
        )
    }
    if (showResultConfirm) ResultConfirmDialog(match, onDismiss = { showResultConfirm = false }) {
        submit(state.confirmResult(match.id))
        showResultConfirm = false
    }
    if (showIntervalPrompt) IntervalPromptDialog(match, onDismiss = { showIntervalPrompt = false }) {
        submit(state.startInterval(match.id))
        showIntervalPrompt = false
    }
    if (showTimeoutPicker) TimeoutPickerDialog(match, now, onDismiss = { showTimeoutPicker = false }) { side ->
        submit(state.startTimeout(match.id, side))
        showTimeoutPicker = false
    }
    if (showUndo) UndoDialog(onDismiss = { showUndo = false }) { reason ->
        submit(state.undo(match.id, reason))
        showUndo = false
    }
    if (showSpecialFinish) SpecialFinishDialog(match, onDismiss = { showSpecialFinish = false }) { type, winner, reason ->
        submit(state.specialFinish(match.id, type, winner, reason))
        showSpecialFinish = false
    }
    if (showOrderCorrection) OrderDialog(match, correction = true, onDismiss = { showOrderCorrection = false }) { server, receiver ->
        submit(if (server == "ENDS") state.acknowledgeEndCorrection(match.id) else if (match.isCurrentDoubles()) state.setDoublesOrder(match.id, server, receiver, true) else state.correctSinglesServer(match.id, server))
        showOrderCorrection = false
    }
    if (showServiceSetup) OrderDialog(match, correction = false, onDismiss = {}) { server, receiver ->
        submit(if (match.isCurrentDoubles()) state.setDoublesOrder(match.id, server, receiver, false) else state.setSinglesOrder(match.id, server))
        showServiceSetup = false
    }
    if (showExpediteConfirm) ExpediteConfirmDialog(match, onDismiss = {
        dismissedExpediteGame = match.currentGame
        showExpediteConfirm = false
    }) {
        submit(state.startExpedite(match.id))
        showExpediteConfirm = false
    }
    if (showEvents) EventLogDialog(match) { showEvents = false }
    if (showOperations) MatchOperationsDialog(match, onDismiss = { showOperations = false }, onCheckIn = { side, checked -> submit(state.updateCheckIn(match.id, side, checked)) }, onStatus = { submit(state.updateCallStatus(match.id, it)) })
    if (noticeText.isNotBlank()) ArenaAlertDialog(onDismissRequest = { noticeText = "" }, title = { Text(noticeText) }, text = { if (noticeText.contains("换边")) Text("请完成换边后继续比赛。") }, confirmButton = { TextButton(onClick = { noticeText = "" }) { Text("已完成") } })
}

@Composable
private fun SyncStatusCard(state: ArenaState, match: MatchRecord) {
    val status = state.syncStatus[match.id] ?: if (state.online) "SYNCED" else "OFFLINE"
    val label = when (status) {
        "SYNCING" -> "正在同步"
        "PENDING" -> "等待同步"
        "OFFLINE" -> "离线已保存"
        "CONFLICT" -> "需要处理冲突"
        else -> "已同步"
    }
    val tone = ArenaStatus
    val colors = MaterialTheme.colorScheme
    val caution = status == "OFFLINE" || status == "PENDING"
    val statusColor = when {
        caution -> tone.caution
        status == "CONFLICT" -> colors.error
        else -> tone.positive
    }
    val statusBg = when {
        caution -> tone.cautionContainer
        status == "CONFLICT" -> colors.primaryContainer
        else -> colors.secondaryContainer
    }
    val time = state.lastSyncAt[match.id]?.let { SimpleDateFormat("HH:mm:ss", Locale.CHINA).format(Date(it)) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        StatusBadge(label, statusColor, statusBg)
        if (time != null) Text("最近同步 $time", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun CountdownCard(label: String, remaining: Long, onContinue: () -> Unit) {
    val tone = ArenaStatus
    ArenaPanel(color = tone.cautionContainer) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, color = tone.caution, style = MaterialTheme.typography.titleMedium)
                Text(countdownText(remaining), color = tone.caution, style = MaterialTheme.typography.headlineMedium)
            }
            TextButton(onClick = onContinue, modifier = Modifier.heightIn(min = 48.dp)) { Text("继续比赛", color = tone.caution) }
        }
    }
}

@Composable
private fun ExpeditedPlayCard(match: MatchRecord, onChange: (Int) -> Unit, onAwardReceiver: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    ArenaPanel(color = colors.secondaryContainer) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("促进行球制", color = colors.onSecondaryContainer, style = MaterialTheme.typography.titleMedium)
                Text("接发方：${if (receivingSide(match) == "A") match.sideA else match.sideB}", color = colors.onSecondaryContainer, style = MaterialTheme.typography.bodySmall)
            }
            Text("${match.expediteReturns}/13", color = colors.onSecondaryContainer, style = MaterialTheme.typography.titleLarge)
        }
        ActionPair {
            ScoreAction("清零", Modifier.weight(1f)) { onChange(0) }
            ScoreAction("接球 +1", Modifier.weight(1f), match.expediteReturns < 13) { onChange(match.expediteReturns + 1) }
        }
        if (match.expediteReturns >= 13) FilledAction("接发方得分", Icons.Default.Add, onClick = onAwardReceiver)
    }
}

@Composable
private fun LandscapeScoreContent(
    match: MatchRecord,
    now: Long,
    scoringEnabled: Boolean,
    voiceEnabled: Boolean,
    canUndo: Boolean,
    onVoiceChange: (Boolean) -> Unit,
    onPoint: (String) -> Unit,
    faultEnabled: Boolean,
    onServiceFault: () -> Unit,
    onUndo: () -> Unit,
    onExit: () -> Unit
) {
    val game = match.currentPoints()
    val board = ArenaBoard
    val server = servingSide(match).takeIf { match.status != "FINISHED" && !match.serviceSetupRequired }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val hasWidth = maxWidth > 590.dp
        val compact = maxHeight < 395.dp
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (match.tableNo.isBlank()) "比赛计分" else match.tableLabel(), Modifier.weight(1f), color = board.text, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (hasWidth) Text("语音", color = board.muted, style = MaterialTheme.typography.bodySmall)
                Switch(checked = voiceEnabled, onCheckedChange = onVoiceChange, modifier = Modifier.semantics { contentDescription = "中文语音报分" })
                TextButton(onClick = onServiceFault, enabled = faultEnabled, modifier = Modifier.heightIn(min = 48.dp)) { Text("发球违例") }
                if (hasWidth) TextButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.heightIn(min = 48.dp)) { Text("撤销", color = if (canUndo) board.accent else board.muted.copy(alpha = .54f)) }
                TextButton(onClick = onExit, modifier = Modifier.heightIn(min = 48.dp)) { Text("退出横屏", color = board.accent) }
            }
            BoardSummary(match, now, compact = compact)
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ScoreTile(match.sideA, "甲", game.a, ScoreA, ScoreASecondary, server == "A", Modifier.weight(1f).fillMaxSize(), large = true, enabled = scoringEnabled) { onPoint("A") }
                ScoreTile(match.sideB, "乙", game.b, ScoreB, ScoreBSecondary, server == "B", Modifier.weight(1f).fillMaxSize(), large = true, enabled = scoringEnabled) { onPoint("B") }
            }
        }
    }
}

@Composable
private fun BoardSummary(match: MatchRecord, now: Long, compact: Boolean, showTimer: Boolean = true) {
    val board = ArenaBoard
    val finished = match.status == "FINISHED"
    val phase = when {
        finished -> finishTypeLabel(match.finishType)
        match.mode == "TEAM" -> "第 ${match.teamLegIndex + 1} 场"
        else -> "第 ${match.currentGame + 1} 局"
    }
    val info = when {
        !finished -> servingText(match)
        match.winner == "A" -> "胜者：${match.sideA}"
        match.winner == "B" -> "胜者：${match.sideB}"
        match.winner == "DRAW" -> "结果：平局"
        else -> phase
    }
    val timer = maxOf(match.timeoutEndsAt, match.intervalEndsAt) - now
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text(phase, color = board.accent, style = MaterialTheme.typography.labelLarge)
                if (!compact) {
                    Text("${if (match.isProfessional()) "专业赛事" else "日常娱乐"} · ${modeLabel(match.mode)} · ${formatLabel(match.format)}", color = board.muted, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(if (match.mode == "TEAM") "场分" else "局分", color = board.muted, style = MaterialTheme.typography.labelMedium)
                Text("${match.gamesA()} : ${match.gamesB()}", color = board.text, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"))
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(info, Modifier.weight(1f), color = board.text, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (showTimer && timer > 0) Text(countdownText(timer), color = board.accent, style = MaterialTheme.typography.titleMedium)
        }
        if (!finished && match.mode == "TEAM" && !compact) {
            Text(match.currentLegLabel(), color = board.muted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (!finished && match.isProfessional() && !compact) {
            Text(callStatusLabel(match.callStatus), color = board.muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ScoreTile(
    name: String, side: String, points: Int, color: Color, accent: Color, serving: Boolean, modifier: Modifier = Modifier,
    large: Boolean = false, enabled: Boolean = true, onPoint: (() -> Unit)? = null
) {
    val border = BorderStroke(1.dp, if (serving) HeroAction else accent.copy(alpha = .26f))
    val shape = MaterialTheme.shapes.large
    val description = "${side}方，$name，$points 分${if (serving) "，发球" else ""}"
    val layout = modifier.heightIn(min = if (large) 70.dp else 150.dp).semantics(mergeDescendants = true) { contentDescription = description }

    val content: @Composable () -> Unit = {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 9.dp), contentAlignment = Alignment.Center) {
            val scale = LocalDensity.current.fontScale
            val digitCount = points.toString().length.coerceAtLeast(2)
            val maxByWidth = maxWidth.value / (digitCount * .62f * scale)
            val tight = large && maxHeight < if (scale > 1.3f) 190.dp else 145.dp
            val maxByHeight = if (maxHeight.value.isFinite()) maxHeight.value * if (tight) .58f else .46f else 110f
            val size = minOf(if (large) 108f else 62f, maxByWidth, maxByHeight / scale).coerceAtLeast(22f)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (tight) 1.dp else 4.dp)) {
                if (!tight) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(6.dp).background(if (serving) HeroAction else accent, CircleShape))
                        Text(if (serving) "${side}方 · 发球" else "${side}方", color = if (serving) HeroAction else accent, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
                Text(name, color = Color.White, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = if (tight) 1 else 2, overflow = TextOverflow.Ellipsis)
                ArenaNumber(points, size.sp, Color.White, align = TextAlign.Center)
                if (enabled && onPoint != null && !tight) {
                    Text("+1 得分", color = accent, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
    if (onPoint != null) {
        Surface(onClick = onPoint, enabled = enabled, modifier = layout, color = color, contentColor = Color.White, shape = shape, border = border, content = content)
    } else {
        Surface(modifier = layout, color = color, contentColor = Color.White, shape = shape, border = border, content = content)
    }
}

@Composable
private fun ActionPair(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
private fun ScoreAction(
    label: String, modifier: Modifier, enabled: Boolean = true, icon: ImageVector? = null,
    destructive: Boolean = false, onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary)
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)) }
        Text(label, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PasswordDialog(code: String, onDismiss: () -> Unit) {
    ArenaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("比赛密码") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(code, color = MaterialTheme.colorScheme.onSurface, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                Text("请将此密码提供给加入本场比赛的人员。", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("知道了") } }
    )
}

@Composable
private fun QrJoinDialog(match: MatchRecord, onDismiss: () -> Unit) {
    val bitmap = remember(match.id, match.accessCode) { qrBitmap(joinPayload(match.id, match.accessCode)) }
    ArenaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("扫码加入比赛") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Image(bitmap.asImageBitmap(), contentDescription = "比赛加入二维码", modifier = Modifier.size(200.dp))
                Text("密码 ${match.accessCode}", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@Composable
private fun ResultConfirmDialog(match: MatchRecord, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    ArenaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("确认比赛结果") },
        text = {
            Column {
                Text("${match.sideA}  ${if (match.mode == "TEAM") match.teamWinsA else match.setsA} : ${if (match.mode == "TEAM") match.teamWinsB else match.setsB}  ${match.sideB}", fontWeight = FontWeight.Bold)
                Text("胜者：${if (match.winner == "A") match.sideA else if (match.winner == "B") match.sideB else "无比赛结果"}", color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 8.dp))
                Text("${finishTypeLabel(match.finishType)}后将封存结果", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("确认封存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("稍后确认") } }
    )
}

@Composable
private fun IntervalPromptDialog(match: MatchRecord, onDismiss: () -> Unit, onStart: () -> Unit) {
    ArenaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("第${match.intervalAfterGame}局结束") },
        text = { Text("是否启动局间一分钟倒计时？") },
        confirmButton = { TextButton(onClick = onStart) { Text("启动倒计时") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("暂不启动") } }
    )
}

@Composable
private fun TimeoutPickerDialog(match: MatchRecord, now: Long, onDismiss: () -> Unit, onSelect: (String) -> Unit) {
    ArenaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("一分钟暂停") },
        text = {
            Column {
                Button(onClick = { onSelect("A") }, enabled = !match.timeoutAUsed && match.timeoutEndsAt <= now, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)) { Text("${match.sideA}${if (match.timeoutAUsed) " · 已使用" else ""}") }
                Spacer(Modifier.height(10.dp))
                Button(onClick = { onSelect("B") }, enabled = !match.timeoutBUsed && match.timeoutEndsAt <= now, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("${match.sideB}${if (match.timeoutBUsed) " · 已使用" else ""}") }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun UndoDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var kind by remember { mutableStateOf("误触加分") }
    var custom by remember { mutableStateOf("") }
    ArenaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("撤销上一操作") },
        text = {
            Column {
                SelectorRow(listOf("误触加分" to "误触加分", "裁判更正" to "裁判更正", "记录错误" to "记录错误", "其他" to "其他"), kind) { kind = it }
                if (kind == "其他") OutlinedTextField(custom, { custom = it }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), label = { Text("原因") })
            }
        },
        confirmButton = { TextButton(enabled = kind != "其他" || custom.isNotBlank(), onClick = { onConfirm(if (kind == "其他") custom else kind) }) { Text("确认撤销") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun SpecialFinishDialog(match: MatchRecord, onDismiss: () -> Unit, onConfirm: (String, String, String) -> Unit) {
    var type by remember(match.id) { mutableStateOf("FORFEIT") }
    var winner by remember(match.id) { mutableStateOf("A") }
    var reason by remember(match.id) { mutableStateOf("") }
    ArenaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("特殊结束") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("结束类型", fontWeight = FontWeight.Bold)
                SelectorRow(listOf("FORFEIT" to "弃权", "RETIRED" to "伤退", "NO_SHOW" to "未到场", "CANCELLED" to "取消"), type) { type = it; if (it == "CANCELLED") winner = "DRAW" }
                if (type != "CANCELLED") {
                    Text("判定结果", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
                    SelectorRow(listOf("A" to match.sideA, "B" to match.sideB, "DRAW" to "无结果"), winner) { winner = it }
                }
                OutlinedTextField(reason, { reason = it }, modifier = Modifier.fillMaxWidth().padding(top = 14.dp), label = { Text("结束原因") })
            }
        },
        confirmButton = { TextButton(enabled = reason.isNotBlank(), onClick = { onConfirm(type, winner, reason) }) { Text("确认结束") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun OrderDialog(match: MatchRecord, correction: Boolean, onDismiss: () -> Unit, onConfirm: (String, String) -> Unit) {
    if (!match.isCurrentDoubles()) {
        var server by remember(match.id, correction) { mutableStateOf(servingSide(match)) }
        ArenaAlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(if (correction) "纠正发球顺序" else "确认首发球方") },
            text = {
                Column {
                    SelectorRow(listOf("A" to match.sideA, "B" to match.sideB), server) { server = it }
                    if (correction) Text("确认后保留当前全部得分", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                    if (correction) OutlinedButton(onClick = { onConfirm("ENDS", "") }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) { Text("仅纠正换边") }
                }
            },
            confirmButton = { TextButton(onClick = { onConfirm(server, "") }) { Text("确认") } },
            dismissButton = { if (correction) TextButton(onClick = onDismiss) { Text("取消") } }
        )
        return
    }
    val participantsA = match.currentParticipants("A")
    val participantsB = match.currentParticipants("B")
    val firstSide = firstServerForGame(match)
    val serverOptions = if (correction) participantsA + participantsB else if (firstSide == "A") participantsA else participantsB
    var server by remember(match.id, match.currentGame, correction) { mutableStateOf(serverOptions.firstOrNull().orEmpty()) }
    val automaticReceiver = match.previousServiceCycle.firstOrNull { it.receiver == server }?.server.orEmpty()
    val receiverOptions = if (server in participantsA) participantsB else participantsA
    var receiver by remember(match.id, match.currentGame, correction, server) { mutableStateOf(automaticReceiver.ifBlank { receiverOptions.firstOrNull().orEmpty() }) }
    ArenaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (correction) "纠正双打顺序" else "确认双打发接发") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(if (correction) "当前发球员" else "首位发球员", fontWeight = FontWeight.Bold)
                SelectorRow(serverOptions.map { it to it }, server) { server = it }
                Text(if (correction) "当前接发球员" else "首位接发球员", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
                if (!correction && automaticReceiver.isNotBlank()) {
                    Text(automaticReceiver, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                } else {
                    SelectorRow(receiverOptions.map { it to it }, receiver) { receiver = it }
                }
                if (correction) Text("确认后保留当前全部得分", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                if (correction) OutlinedButton(onClick = { onConfirm("ENDS", "") }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) { Text("仅纠正换边") }
            }
        },
        confirmButton = { TextButton(enabled = server.isNotBlank() && receiver.isNotBlank(), onClick = { onConfirm(server, receiver) }) { Text("确认") } },
        dismissButton = { if (correction) TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun ExpediteConfirmDialog(match: MatchRecord, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    ArenaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("促进行球制") },
        text = { Text("启用后每人轮流发1分，接发方完成13次正确还击时得分，并持续到本场比赛结束。") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("确认启用") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("暂不启用") } }
    )
}

@Composable
private fun EventLogDialog(match: MatchRecord, onDismiss: () -> Unit) {
    ArenaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("比赛日志") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                if (match.events.isEmpty()) Text("暂无记录", color = MaterialTheme.colorScheme.onSurfaceVariant)
                match.events.asReversed().forEach { event ->
                    Text(event.text, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    Text("${SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA).format(Date(event.at))} · ${event.actor.ifBlank { "离线裁判" }} · ${event.scoreA}:${event.scoreB}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(bottom = 10.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@Composable
private fun MatchOperationsDialog(
    match: MatchRecord,
    onDismiss: () -> Unit,
    onCheckIn: (String, Boolean) -> Unit,
    onStatus: (String) -> Unit
) {
    ArenaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("球台呼叫与签到") },
        text = {
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(match.sideA); Switch(match.checkInA, { onCheckIn("A", it) }) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(match.sideB); Switch(match.checkInB, { onCheckIn("B", it) }) }
                Text("当前状态", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                SelectorRow(listOf("WAITING" to "待上场", "CALLED" to "已呼叫", "READY" to "已就绪", "LATE" to "迟到", "NO_SHOW" to "未到场"), match.callStatus, onStatus)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("完成") } }
    )
}

@Composable
private fun ConflictDialog(state: ArenaState, conflict: PendingConflict, scope: kotlinx.coroutines.CoroutineScope) {
    val local = conflict.local.currentPoints()
    val remote = conflict.remote.currentPoints()
    ArenaAlertDialog(
        onDismissRequest = {},
        title = { Text("发现计分冲突") },
        text = {
            Column {
                Text("本机记录  ${local.a}:${local.b} · 大比分 ${if (conflict.local.mode == "TEAM") conflict.local.teamWinsA else conflict.local.setsA}:${if (conflict.local.mode == "TEAM") conflict.local.teamWinsB else conflict.local.setsB}")
                Text("云端记录  ${remote.a}:${remote.b} · 大比分 ${if (conflict.remote.mode == "TEAM") conflict.remote.teamWinsA else conflict.remote.setsA}:${if (conflict.remote.mode == "TEAM") conflict.remote.teamWinsB else conflict.remote.setsB}", modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = { scope.launch { state.resolveConflict(true) } }) { Text("保留本机") } },
        dismissButton = { TextButton(onClick = { scope.launch { state.resolveConflict(false) } }) { Text("采用云端") } }
    )
}

@Composable
private fun PunishmentDialog(
    match: MatchRecord,
    initialLoser: String,
    onDismiss: () -> Unit,
    onDraw: (String, String) -> Unit
) {
    var loser by remember(match.id) { mutableStateOf(initialLoser) }
    var displayedIndex by remember(match.id) { mutableStateOf(0) }
    var spinning by remember(match.id) { mutableStateOf(false) }
    LaunchedEffect(spinning) {
        if (!spinning) return@LaunchedEffect
        if (ValueAnimator.areAnimatorsEnabled()) repeat(22) { step ->
            displayedIndex = (displayedIndex + 1) % punishmentTemplates.size
            delay(55L + step * 8L)
        }
        displayedIndex = punishmentRandom.nextInt(punishmentTemplates.size)
        spinning = false
        onDraw(loser, punishmentText(punishmentTemplates[displayedIndex], loser, match))
    }
    ArenaAlertDialog(
        onDismissRequest = { if (!spinning) onDismiss() },
        title = { Text("惩罚转盘") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text("选择负方", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = loser == "A", onClick = { if (!spinning) loser = "A" }, label = { Text(match.sideA, maxLines = 1) }, modifier = Modifier.weight(1f))
                    FilterChip(selected = loser == "B", onClick = { if (!spinning) loser = "B" }, label = { Text(match.sideB, maxLines = 1) }, modifier = Modifier.weight(1f))
                }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), shape = CircleShape, modifier = Modifier.padding(top = 18.dp).size(180.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize().padding(18.dp)) {
                        Text(if (spinning) "抽取中" else "惩罚", color = MaterialTheme.colorScheme.secondary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(punishmentText(punishmentTemplates[displayedIndex], loser, match), color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = !spinning, onClick = { spinning = true }) { Text("开始抽取") } },
        dismissButton = { TextButton(enabled = !spinning, onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun ForceFinishDialog(match: MatchRecord, step: Int, onStepChange: (Int) -> Unit, onConfirm: (String, String) -> Unit) {
    var phrase by remember(match.id) { mutableStateOf("") }
    var tieDecision by remember(match.id) { mutableStateOf("DRAW") }
    var reason by remember(match.id) { mutableStateOf("") }
    val bigA = if (match.mode == "TEAM") match.teamWinsA else match.setsA
    val bigB = if (match.mode == "TEAM") match.teamWinsB else match.setsB
    val result = when {
        bigA > bigB -> "${match.sideA} 获胜"
        bigB > bigA -> "${match.sideB} 获胜"
        else -> "当前大比分平局"
    }
    ArenaAlertDialog(
        onDismissRequest = { onStepChange(0) },
        title = { Text("强制结束 · 验证 $step/3") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                when (step) {
                    1 -> {
                        Text("请核对比赛")
                        Text(if (match.eventName.isBlank()) "${match.sideA} 对 ${match.sideB}" else "${match.eventName}\n${match.sideA} 对 ${match.sideB}", modifier = Modifier.padding(top = 8.dp))
                        if (match.tableNo.isNotBlank()) Text("球桌 ${match.tableNo}", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 5.dp))
                    }
                    2 -> {
                        Text("请核对当前大比分")
                        Text("${match.sideA}  $bigA : $bigB  ${match.sideB}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                        Text("强制结束后按大比分判定：$result", color = MaterialTheme.colorScheme.secondary, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                    }
                    else -> {
                        Text("最后确认")
                        if (bigA == bigB) {
                            Text("平局处理", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                            SelectorRow(listOf("DRAW" to "无比赛结果", "A" to match.sideA, "B" to match.sideB), tieDecision) { tieDecision = it }
                        }
                        OutlinedTextField(reason, { reason = it }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), label = { Text("结束原因") }, singleLine = true)
                        Text("请输入“强制结束”后提交。", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                        OutlinedTextField(phrase, { phrase = it }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), label = { Text("确认文字") }, singleLine = true)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = step < 3 || phrase == "强制结束" && reason.isNotBlank(),
                onClick = { if (step < 3) onStepChange(step + 1) else onConfirm(tieDecision, reason) }
            ) { Text(if (step < 3) "下一步" else "确认结束") }
        },
        dismissButton = { TextButton(onClick = { onStepChange(0) }) { Text("取消") } }
    )
}

@Composable
private fun ResultRow(text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.CheckCircle, null, tint = ArenaStatus.positive, modifier = Modifier.size(17.dp)); Text(text, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp)) }
}

private fun oppositeSide(side: String): String = if (side == "A") "B" else "A"

private fun firstServerForGame(match: MatchRecord): String = if (match.currentGame % 2 == 0) match.legFirstServer else oppositeSide(match.legFirstServer)

private fun currentServicePair(match: MatchRecord): ServicePair? {
    if (match.serviceCycle.isEmpty()) return null
    val game = match.currentPoints()
    val turn = serviceTurn(game.a + game.b, match.expediteActive, match.expediteBasePoints, match.expediteBaseTurn)
    return match.serviceCycle[Math.floorMod(turn, match.serviceCycle.size)]
}

private fun servingSide(match: MatchRecord): String {
    val pair = currentServicePair(match)
    if (pair != null) return if (pair.server in match.currentParticipants("A")) "A" else "B"
    val game = match.currentPoints()
    val turn = serviceTurn(game.a + game.b, match.expediteActive, match.expediteBasePoints, match.expediteBaseTurn)
    val first = firstServerForGame(match)
    return if (turn % 2 == 0) first else oppositeSide(first)
}

private fun receivingSide(match: MatchRecord): String = oppositeSide(servingSide(match))

private fun serviceFaultPlayer(match: MatchRecord): String? {
    if (match.serviceSetupRequired) return null
    val side = servingSide(match)
    val participants = match.currentParticipants(side)
    if (match.isCurrentDoubles()) return currentServicePair(match)?.server?.takeIf { it in participants }
    return participants.singleOrNull() ?: if (match.mode == "SINGLE") {
        (if (side == "A") match.sideA else match.sideB).takeIf(String::isNotBlank)
    } else null
}

private fun servingText(match: MatchRecord): String {
    if (match.serviceSetupRequired) return "等待确认发接发顺序"
    val pair = currentServicePair(match)
    if (pair != null) return "发球：${pair.server} · 接发：${pair.receiver}"
    return "发球方：${if (servingSide(match) == "A") match.sideA else match.sideB}"
}
