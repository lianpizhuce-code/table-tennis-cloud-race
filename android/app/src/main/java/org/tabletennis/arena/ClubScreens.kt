package org.tabletennis.arena

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import android.os.SystemClock
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.max

internal data class AchievementProfile(
    val player: PlayerRecord,
    val unlocked: Int,
    val total: Int,
    val surpassedPercent: Int
) {
    companion object {
        fun fromJson(json: JSONObject) = AchievementProfile(
            PlayerRecord.fromJson(json.getJSONObject("player")),
            json.optInt("unlocked"),
            json.optInt("total", PlayerAchievement.entries.size),
            json.optInt("surpassedPercent").coerceIn(0, 100)
        )
    }
}

@Composable
internal fun LoginScreen(state: ArenaState, scope: CoroutineScope) {
    var name by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val taps = remember { ArrayDeque<Long>() }
    val empty = name.isEmpty() && password.isEmpty()
    FormPage(width = 488.dp) {
        ArenaTopBar(stringResource(R.string.app_name), emblem = true) { CloudControl(state, enabled = !busy) }
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CourtHero("登录赛事控制台")
            ArenaPanel {
                OutlinedTextField(name, { name = it; taps.clear() }, Modifier.fillMaxWidth(), label = { Text("姓名") },
                    singleLine = true, enabled = !busy, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text))
                PasswordField(password, { password = it; taps.clear() }, "密码", enabled = !busy)
                Notice(state)
                Button(
                    enabled = !busy && (empty || (state.serverUrl.isNotBlank() && name.isNotBlank() && password.isNotBlank())),
                    onClick = {
                        if (empty) {
                            val time = SystemClock.elapsedRealtime()
                            while (taps.firstOrNull()?.let { time - it > 3_000L } == true) taps.removeFirst()
                            taps.addLast(time)
                            if (taps.size == 5) {
                                taps.clear()
                                state.message = ""
                                state.screen = Screen.SETUP
                            }
                        } else {
                            busy = true
                            scope.launch {
                                try { state.login(name, password) }
                                catch (error: CancellationException) { throw error }
                                catch (error: Exception) { state.message = connectionError(error, "登录失败") }
                                finally { busy = false }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
                ) { BusyLabel("登录", busy) }
                OutlinedButton(onClick = {
                    state.message = ""
                    state.screen = Screen.REGISTER
                }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text("注册") }
                TextButton(onClick = state::offline, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("离线进入")
                }
            }
        }
    }
}

private fun pointsNumber(text: String): Int? =
    text.takeIf { value -> value.isNotEmpty() && value.all { it in '0'..'9' } }?.toIntOrNull()

@Composable
private fun PointsField(value: String, onChange: (String) -> Unit, enabled: Boolean, optional: Boolean = false) {
    val invalid = value.isNotEmpty() && pointsNumber(value) == null
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), label = { Text("开球网积分") },
        enabled = enabled, singleLine = true, isError = invalid, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        supportingText = when {
            invalid -> { { Text("请输入有效的非负整数") } }
            optional -> { { Text("可留空") } }
            else -> null
        }
    )
}

@Composable
internal fun RegistrationScreen(state: ArenaState, scope: CoroutineScope, administrator: Boolean) {
    var name by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var points by rememberSaveable { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val rating = pointsNumber(points)
    FormPage(width = 488.dp) {
        ArenaTopBar(if (administrator) "管理员注册" else "注册", onBack = state::goBack)
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ArenaPanel {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("姓名") }, singleLine = true, enabled = !busy)
                PasswordField(password, { password = it }, "密码，至少 6 位", enabled = !busy)
                PointsField(points, { points = it }, enabled = !busy)
                if (administrator) PasswordField(key, { key = it }, "一次性管理员密钥", enabled = !busy)
                Notice(state)
                Button(
                    enabled = !busy && state.serverUrl.isNotBlank() && name.trim().length in 1..32 &&
                        password.length in 6..128 && rating != null && (!administrator || key.isNotBlank()),
                    onClick = {
                        val number = rating ?: return@Button
                        busy = true
                        scope.launch {
                            try { state.register(name, password, number, key.takeIf { administrator }) }
                            catch (error: CancellationException) { throw error }
                            catch (error: Exception) { state.message = connectionError(error, "注册失败") }
                            finally { busy = false }
                        }
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
                ) { BusyLabel("注册并登录", busy) }
            }
        }
    }
}

@Composable
internal fun PlayerLibraryScreen(state: ArenaState, scope: CoroutineScope) {
    var query by rememberSaveable { mutableStateOf("") }
    var descending by rememberSaveable { mutableStateOf(true) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    val manage = state.canManagePlayers()
    val needle = query.trim()
    val visible = remember(state.players, needle, descending, manage) {
        val byPoints = if (descending) compareByDescending<PlayerRecord> { it.kaiqiuPoints }
        else compareBy<PlayerRecord> { it.kaiqiuPoints ?: Int.MAX_VALUE }
        state.players.asSequence()
            .filter { manage || it.pendingChange == null }
            .filter { needle.isEmpty() || it.name.contains(needle, true) || it.club.contains(needle, true) }
            .sortedWith(compareBy<PlayerRecord> { it.kaiqiuPoints == null }.then(byPoints).thenBy { it.name })
            .toList()
    }
    Column(Modifier.fillMaxSize()) {
        ArenaTopBar("球员库") {
            if (refreshing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else ArenaActionIcon(Icons.Outlined.Refresh, "刷新球员库", {
                scope.launch {
                    refreshing = true
                    try { state.refresh(includeMatches = false) } finally { refreshing = false }
                }
            })
            ArenaActionIcon(Icons.AutoMirrored.Outlined.Logout, if (state.session?.token.isNullOrBlank()) "返回登录" else "退出", state::logout)
        }
        LazyColumn(
            Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("搜索姓名或俱乐部") }, leadingIcon = { Icon(Icons.Outlined.Search, null) })
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = true, onClick = { descending = !descending },
                        label = { Text(if (descending) "积分从高到低" else "积分从低到高") })
                    Spacer(Modifier.weight(1f))
                    if (manage) Button(onClick = { adding = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("新增球员")
                    }
                }
            }
            if (state.message.isNotBlank()) item { Notice(state) }
            if (visible.isEmpty()) item {
                if (state.loadingInitialRoster || refreshing) {
                    Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else {
                    EmptyCard(if (needle.isBlank()) "还没有球员" else "找不到匹配的球员", Icons.Outlined.People)
                }
            }
            items(visible, key = { it.id }) { player ->
                ClubPlayerCard(state, player, if (manage) { { selectedId = player.id } } else null)
            }
        }
    }
    if (manage && adding) ClubPlayerEditor(state, scope, null, onDismiss = { adding = false })
    val selected = state.players.firstOrNull { it.id == selectedId }
    if (manage && selected != null) ClubPlayerEditor(state, scope, selected,
        onDismiss = { selectedId = null }, onDelete = { selectedId = null; deleteId = selected.id })
    val target = state.players.firstOrNull { it.id == deleteId }
    if (manage && target != null) DeletePlayerDialog(state, scope, target) { deleteId = null }
}

@Composable
private fun ClubPlayerCard(state: ArenaState, player: PlayerRecord, onEdit: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    ArenaPanel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            PlayerAvatar(state, player, Modifier.size(44.dp))
            Column(Modifier.weight(1f)) {
                Text(player.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (player.club.isNotBlank()) Text(player.club, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(player.kaiqiuPoints?.toString() ?: "—", style = MaterialTheme.typography.titleMedium, color = colors.primary)
                Text("开球网积分", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            }
            if (onEdit != null) ArenaActionIcon(Icons.Outlined.Edit, "编辑${player.name}", onEdit)
        }
        Text("本周 ${player.weekWins} 胜 ${player.weekLosses} 负", style = MaterialTheme.typography.labelLarge)
        Text("历史 ${player.totalMatches} 场 · ${player.wins} 胜 ${player.losses} 负",
            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

@Composable
internal fun SinglePlayerPicker(
    state: ArenaState,
    currentA: String,
    currentB: String,
    onDismiss: () -> Unit,
    onConfirm: (PlayerRecord, PlayerRecord) -> Unit
) {
    val players = state.players
    var query by rememberSaveable { mutableStateOf("") }
    var firstId by rememberSaveable {
        mutableStateOf(players.firstOrNull { it.name.equals(currentA.trim(), ignoreCase = true) }?.id)
    }
    var secondId by rememberSaveable {
        mutableStateOf(players.firstOrNull { it.id != firstId && it.name.equals(currentB.trim(), ignoreCase = true) }?.id)
    }
    val first = players.firstOrNull { it.id == firstId }
    val second = players.firstOrNull { it.id == secondId }
    val matches = remember(players, query) {
        players.filter { it.name.contains(query.trim(), ignoreCase = true) || it.club.contains(query.trim(), ignoreCase = true) }
            .sortedBy { it.name }
    }

    ArenaAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("从球员库选择") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("甲方 ${first?.name ?: "未选择"} · 乙方 ${second?.name ?: "未选择"}",
                    style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("搜索球员") }, leadingIcon = { Icon(Icons.Outlined.Search, null) })
                if (matches.isEmpty()) Text(if (players.isEmpty()) "球员库还没有球员" else "找不到匹配的球员")
                else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                    items(matches, key = { it.id }) { player ->
                        val position = when (player.id) { firstId -> "甲方"; secondId -> "乙方"; else -> null }
                        val enabled = position != null || first == null || second == null
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(
                                value = position != null, enabled = enabled, role = Role.Checkbox,
                                onValueChange = { selected ->
                                    if (!selected) {
                                        if (firstId == player.id) firstId = null else secondId = null
                                    } else if (first == null) firstId = player.id
                                    else secondId = player.id
                                }
                            ).padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(checked = position != null, onCheckedChange = null, enabled = enabled, modifier = Modifier.size(40.dp))
                            Column(Modifier.weight(1f)) {
                                Text(player.name, color = MaterialTheme.colorScheme.onSurface)
                                player.kaiqiuPoints?.let { Text("开球网积分 $it", style = MaterialTheme.typography.bodySmall) }
                            }
                            if (position != null) Text(position, color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = first != null && second != null, onClick = {
                if (first != null && second != null) onConfirm(first, second)
            }) { Text("确定球员") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun PlayerAvatar(state: ArenaState, player: PlayerRecord?, modifier: Modifier, override: Bitmap? = null, removed: Boolean = false) {
    val bitmap by produceState<Bitmap?>(null, state.serverUrl, player?.id, player?.avatarRevision) {
        value = null
        if (player != null) {
            try { value = state.fetchAvatar(player) }
            catch (error: CancellationException) { throw error }
            catch (_: Exception) { value = null }
        }
    }
    val image = if (removed) null else override ?: bitmap
    if (image != null) {
        Image(image.asImageBitmap(), null, modifier.clip(CircleShape), contentScale = ContentScale.Crop)
    } else {
        Surface(modifier, shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
            Box(contentAlignment = Alignment.Center) {
                val initial = player?.name?.firstOrNull()
                if (initial == null) Icon(Icons.Outlined.People, null, Modifier.size(22.dp))
                else Text(initial.toString(), color = MaterialTheme.colorScheme.onSecondaryContainer,
                    style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

private data class PickedAvatar(val encoded: String, val preview: Bitmap)

private suspend fun readAvatar(context: Context, uri: Uri): PickedAvatar = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth > 0 && bounds.outHeight > 0)
    val options = BitmapFactory.Options().apply {
        while (max(bounds.outWidth, bounds.outHeight).toLong() / inSampleSize > 720) inSampleSize *= 2
    }
    val original = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        ?: error("Unreadable image")
    val orientation = runCatching {
        resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
    }.getOrNull()
    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    val side = minOf(original.width, original.height)
    val crop = Bitmap.createBitmap(original, (original.width - side) / 2, (original.height - side) / 2, side, side,
        android.graphics.Matrix().apply { postRotate(degrees) }, true)
    val thumb = Bitmap.createScaledBitmap(crop, 160, 160, true)
    val bytes = ByteArrayOutputStream().use { output ->
        thumb.compress(Bitmap.CompressFormat.JPEG, 82, output)
        output.toByteArray()
    }
    PickedAvatar(Base64.encodeToString(bytes, Base64.NO_WRAP), thumb)
}

@Composable
private fun ClubPlayerEditor(
    state: ArenaState, scope: CoroutineScope, player: PlayerRecord?, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val operationId = rememberSaveable(player?.id) { UUID.randomUUID().toString() }
    var name by rememberSaveable(player?.id) { mutableStateOf(player?.name.orEmpty()) }
    var club by rememberSaveable(player?.id) { mutableStateOf(player?.club.orEmpty()) }
    var points by rememberSaveable(player?.id) { mutableStateOf(player?.kaiqiuPoints?.toString().orEmpty()) }
    var wins by rememberSaveable(player?.id) { mutableStateOf("") }
    var losses by rememberSaveable(player?.id) { mutableStateOf("") }
    var countedThisWeek by rememberSaveable(player?.id) { mutableStateOf(true) }
    var upload by remember(player?.id) { mutableStateOf<PickedAvatar?>(null) }
    var removeAvatar by remember(player?.id) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            reading = true
            try {
                upload = readAvatar(context, uri)
                removeAvatar = false
                error = ""
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                error = "无法读取头像，请选择其他图片"
            } finally { reading = false }
        }
    }
    val adjustment = { value: String -> if (value.isBlank()) 0 else value.toIntOrNull()?.takeIf { it in -1000..1000 } }
    val winsDelta = adjustment(wins)
    val lossesDelta = adjustment(losses)
    ArenaAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (player == null) "新增球员" else "编辑球员") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayerAvatar(state, player, Modifier.size(40.dp), upload?.preview, removeAvatar)
                    TextButton(onClick = { picker.launch("image/*") }, enabled = !busy && !reading,
                        modifier = Modifier.heightIn(min = 48.dp)) { Text("选择头像") }
                    if (upload != null || (!removeAvatar && player?.avatarRevision != null)) {
                        ArenaActionIcon(Icons.Outlined.Delete, "移除头像", { upload = null; removeAvatar = true }, enabled = !busy && !reading)
                    }
                }
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("姓名") }, singleLine = true, enabled = !busy)
                OutlinedTextField(club, { club = it }, Modifier.fillMaxWidth(), label = { Text("俱乐部，可选") }, singleLine = true, enabled = !busy)
                PointsField(points, { points = it }, enabled = !busy, optional = true)
                if (player != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(wins, { wins = it }, Modifier.weight(1f), label = { Text("胜场调整") },
                            placeholder = { Text("+1 / -1") }, singleLine = true, isError = winsDelta == null, enabled = !busy)
                        OutlinedTextField(losses, { losses = it }, Modifier.weight(1f), label = { Text("负场调整") },
                            placeholder = { Text("+1 / -1") }, singleLine = true, isError = lossesDelta == null, enabled = !busy)
                    }
                    FilterChip(selected = countedThisWeek, onClick = { countedThisWeek = !countedThisWeek },
                        enabled = !busy, label = { Text(if (countedThisWeek) "计入本周" else "仅调整历史") })
                }
                if (error.isNotBlank()) InlineFeedback(error)
                if (onDelete != null && state.session?.playerId != player?.id) {
                    TextButton(onClick = onDelete, enabled = !busy && !reading, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("删除球员", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && !reading && name.trim().length in 1..32 && (points.isBlank() || pointsNumber(points) != null) &&
                    winsDelta != null && lossesDelta != null,
                onClick = {
                    val input = JSONObject().put("name", name.trim()).put("club", club.trim())
                        .put("kaiqiuPoints", pointsNumber(points) ?: JSONObject.NULL)
                    if (player == null) input.put("id", operationId)
                    if (winsDelta != 0 || lossesDelta != 0) input.put("adjustmentId", operationId)
                        .put("winsDelta", winsDelta).put("lossesDelta", lossesDelta).put("adjustThisWeek", countedThisWeek)
                    if (removeAvatar || upload != null) input.put("avatar", upload?.encoded ?: JSONObject.NULL)
                    busy = true
                    scope.launch {
                        try { state.saveClubPlayer(player?.id, input); onDismiss() }
                        catch (exception: CancellationException) { throw exception }
                        catch (exception: Exception) { error = connectionError(exception, "保存失败") }
                        finally { busy = false }
                    }
                }
            ) { BusyLabel("保存", busy) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("取消") } }
    )
}

@Composable
private fun DeletePlayerDialog(state: ArenaState, scope: CoroutineScope, player: PlayerRecord, onDismiss: () -> Unit) {
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    ArenaAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("删除球员") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("删除 ${player.name} 的球员资料，并停用关联账号？")
                if (error.isNotBlank()) InlineFeedback(error)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try { state.deleteClubPlayer(player.id); onDismiss() }
                    catch (exception: CancellationException) { throw exception }
                    catch (exception: Exception) { error = connectionError(exception, "删除失败") }
                    finally { busy = false }
                }
            }) { Text("删除", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("取消") } }
    )
}

@Composable
internal fun AchievementsScreen(state: ArenaState, scope: CoroutineScope) {
    var owned by rememberSaveable { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val authenticated = !state.session?.token.isNullOrBlank()
    val load: suspend () -> Unit = {
        busy = true
        error = ""
        try { state.loadAchievements() }
        catch (exception: CancellationException) { throw exception }
        catch (exception: Exception) { error = connectionError(exception, "无法加载成就") }
        finally { busy = false }
    }
    LaunchedEffect(state.session?.id) {
        if (authenticated) {
            load()
            while (true) {
                delay(15_000)
                try { state.loadAchievements(); error = "" }
                catch (exception: CancellationException) { throw exception }
                catch (exception: Exception) { error = connectionError(exception, "无法刷新成就") }
            }
        }
    }
    val profile = state.achievementProfile
    Column(Modifier.fillMaxSize()) {
        ArenaTopBar("成就系统") {
            if (authenticated && !busy) ArenaActionIcon(Icons.Outlined.Refresh, "刷新成就", { scope.launch { load() } })
        }
        LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                !authenticated -> item {
                    ArenaPanel {
                        Text("登录后查看个人成就")
                        Button(onClick = state::logout, modifier = Modifier.heightIn(min = 48.dp)) { Text("前往登录") }
                    }
                }
                profile == null && busy -> item {
                    Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                profile == null -> item { InlineFeedback(error.ifBlank { "无法加载成就" }) }
                else -> {
                    if (error.isNotBlank()) item { InlineFeedback(error) }
                    item {
                        ArenaPanel(color = MaterialTheme.colorScheme.primaryContainer) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                PlayerAvatar(state, profile.player, Modifier.size(42.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(profile.player.name, style = MaterialTheme.typography.titleMedium)
                                    Text("已解锁 ${profile.unlocked} / ${profile.total}", style = MaterialTheme.typography.headlineSmall)
                                }
                                Icon(Icons.Outlined.EmojiEvents, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                            }
                            LinearProgressIndicator(
                                progress = { (profile.unlocked.toFloat() / profile.total.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("你的成就数量已超越了 ${profile.surpassedPercent}% 的球友", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = owned, onClick = { owned = true }, label = { Text("已拥有的成就") })
                            FilterChip(selected = !owned, onClick = { owned = false }, label = { Text("未拥有的成就") })
                        }
                    }
                    val achievements = PlayerAchievement.entries.filter { (it in profile.player.achievementDates) == owned }
                    if (achievements.isEmpty()) item { EmptyCard(if (owned) "暂未解锁成就" else "已解锁所有成就", Icons.Outlined.EmojiEvents) }
                    items(achievements, key = { it.name }) { achievement ->
                        AchievementCard(achievement, profile.player.achievementDates[achievement])
                    }
                }
            }
        }
    }
}

private val unlockDate = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm", Locale.CHINA).withZone(ZoneId.of("Asia/Shanghai"))

@Composable
private fun AchievementCard(achievement: PlayerAchievement, at: String?) {
    val colors = MaterialTheme.colorScheme
    val date = at?.let { runCatching { unlockDate.format(Instant.parse(it)) }.getOrNull() }
    ArenaPanel(color = if (at != null) colors.secondaryContainer else colors.surfaceVariant) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(if (at != null) Icons.Outlined.EmojiEvents else Icons.Outlined.Lock, null,
                tint = if (at != null) colors.primary else colors.onSurfaceVariant, modifier = Modifier.size(26.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(achievement.title, style = MaterialTheme.typography.titleMedium,
                    color = if (at != null) colors.onSecondaryContainer else colors.onSurfaceVariant)
                Text(if (date != null) "解锁于 $date" else achievement.description,
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun AdminScreen(state: ArenaState, scope: CoroutineScope) {
    var key by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ArenaTopBar("管理员后台") { CloudControl(state) }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.message.isNotBlank()) item { Notice(state) }
            item {
                ArenaPanel {
                    SectionTitle("管理员注册")
                    Button(enabled = !busy, modifier = Modifier.heightIn(min = 48.dp), onClick = {
                        busy = true
                        scope.launch {
                            try { key = state.issueAdministratorKey() }
                            catch (exception: CancellationException) { throw exception }
                            catch (exception: Exception) { state.message = connectionError(exception, "生成密钥失败") }
                            finally { busy = false }
                        }
                    }) { BusyLabel("生成一次性密钥", busy) }
                }
            }
            item { SectionTitle("最近对局", "${state.matches.size} 场") }
            if (state.matches.isEmpty()) item { EmptyCard("暂无对局") }
            items(state.matches.take(8), key = { it.id }) { match -> MatchListCard(match) { state.openMatch(match) } }
        }
    }
    key?.let { value ->
        ArenaAlertDialog(onDismissRequest = { key = null }, title = { Text("一次性管理员密钥") },
            text = { SelectionContainer { Text(value, style = MaterialTheme.typography.titleMedium) } },
            confirmButton = { TextButton(onClick = { key = null }) { Text("关闭") } })
    }
}
