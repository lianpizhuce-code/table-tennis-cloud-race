import crypto from "node:crypto";
import { collectMatchAchievements, finishedResult, matchAchievementCodes } from "./match-achievements.js";

export const memberSchema = `
ALTER TABLE users ADD COLUMN IF NOT EXISTS active BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE users ADD COLUMN IF NOT EXISTS player_id TEXT REFERENCES players(id);
ALTER TABLE users ALTER COLUMN role SET DEFAULT 'USER';
UPDATE users SET role='USER' WHERE role='REFEREE';
CREATE UNIQUE INDEX IF NOT EXISTS users_player_id_idx ON users(player_id) WHERE player_id IS NOT NULL;
ALTER TABLE players ADD COLUMN IF NOT EXISTS former_names TEXT[] NOT NULL DEFAULT '{}';
ALTER TABLE players ADD COLUMN IF NOT EXISTS avatar TEXT;
ALTER TABLE players ADD COLUMN IF NOT EXISTS avatar_revision TEXT;
CREATE TABLE IF NOT EXISTS admin_registration_keys (
  hash TEXT PRIMARY KEY,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  used_at TIMESTAMPTZ
);
CREATE TABLE IF NOT EXISTS player_record_adjustments (
  id TEXT PRIMARY KEY,
  player_id TEXT NOT NULL REFERENCES players(id),
  wins INTEGER NOT NULL,
  losses INTEGER NOT NULL,
  week_at TIMESTAMPTZ,
  created_by TEXT NOT NULL REFERENCES users(id)
);
CREATE INDEX IF NOT EXISTS player_adjustments_player_idx ON player_record_adjustments(player_id);
CREATE TABLE IF NOT EXISTS player_awards (
  player_id TEXT NOT NULL REFERENCES players(id),
  code TEXT NOT NULL,
  unlocked_at TIMESTAMPTZ NOT NULL,
  PRIMARY KEY(player_id, code)
);
`;

export const textValue = (value) => String(value ?? "").trim();
const nameKey = (value) => textValue(value).toLowerCase();
const keyHash = (value) => crypto.createHash("sha256").update(value).digest("hex");
export const validPoints = (value) => Number.isInteger(value) && value >= 0 && value <= 2147483647;
const validName = (value) => typeof value === "string" && value.length >= 1 && value.length <= 32 && !/[\u0000-\u001f\u007f]/.test(value);
const day = 86_400_000;
const chinaOffset = 8 * 3_600_000;
const codes = [...matchAchievementCodes, "WEEKLY_LOSSES", "KAIQIU_1800"];

export class ClubError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

function dateOf(value) {
  return value == null ? NaN : new Date(value).getTime();
}

function weekOf(time) {
  const local = new Date(time + chinaOffset);
  local.setUTCHours(0, 0, 0, 0);
  return local.getTime() - ((local.getUTCDay() + 6) % 7) * day - chinaOffset;
}

export function userView(row) {
  return { id: row.id, username: row.username, role: row.role === "ADMIN" ? "ADMIN" : "USER", playerId: row.player_id };
}

async function unlock(db, id, code, at = new Date()) {
  await db.query(
    "INSERT INTO player_awards(player_id,code,unlocked_at) VALUES($1,$2,$3) ON CONFLICT DO NOTHING",
    [id, code, at]
  );
}

async function checkName(tx, name, except = "") {
  if (!validName(name)) throw new ClubError(400, "姓名须为 1–32 个字符");
  const found = await tx.query(
    `SELECT 1 FROM players WHERE id<>$2 AND (
       lower(btrim(name))=lower($1) OR EXISTS (
         SELECT 1 FROM unnest(former_names) AS previous(name) WHERE lower(btrim(previous.name))=lower($1)
       )
     ) LIMIT 1`, [name, except]
  );
  if (found.rowCount) throw new ClubError(409, "该姓名已被使用");
}

export async function initializeMembers(pool, setupCode) {
  await pool.schema(memberSchema);
  await pool.transaction(async (tx) => {
    await tx.query(
      `INSERT INTO admin_registration_keys(hash,used_at)
       VALUES($1, CASE WHEN EXISTS (SELECT 1 FROM users WHERE role='ADMIN') THEN now() ELSE NULL END)
       ON CONFLICT DO NOTHING`, [keyHash(setupCode)]
    );
    const { rows } = await tx.query("SELECT id,username,active FROM users WHERE player_id IS NULL ORDER BY created_at,id");
    for (const user of rows) {
      const existing = await tx.query(
        `SELECT p.id FROM players p LEFT JOIN users u ON u.player_id=p.id
         WHERE p.active AND u.id IS NULL AND lower(btrim(p.name))=lower(btrim($1))
         ORDER BY p.created_at,p.id LIMIT 1`, [user.username]
      );
      const id = existing.rows[0]?.id ?? crypto.randomUUID();
      if (!existing.rowCount) {
        await tx.query("INSERT INTO players(id,name,active) VALUES($1,$2,$3)", [id, user.username, user.active]);
      }
      await tx.query("UPDATE users SET player_id=$2 WHERE id=$1", [user.id, id]);
    }
    await tx.query(
      `INSERT INTO player_awards(player_id,code,unlocked_at)
       SELECT id,'KAIQIU_1800',updated_at FROM players WHERE kaiqiu_points>1800 ON CONFLICT DO NOTHING`
    );
  });
}

export async function registerMember(pool, { name, passwordHash, points, key, isAdmin, allowMissingPoints }) {
  if (!validName(name)) throw new ClubError(400, "姓名须为 1–32 个字符");
  if (!(allowMissingPoints && points === undefined) && !validPoints(points)) {
    throw new ClubError(400, "请填写有效的开球网积分");
  }
  return pool.transaction(async (tx) => {
    await tx.query("LOCK TABLE users, players IN SHARE ROW EXCLUSIVE MODE");
    if (isAdmin) {
      const consumed = await tx.query(
        "UPDATE admin_registration_keys SET used_at=now() WHERE hash=$1 AND used_at IS NULL RETURNING hash",
        [keyHash(key)]
      );
      if (!consumed.rowCount) throw new ClubError(403, "管理员密钥无效或已使用");
    }
    const existing = await tx.query("SELECT 1 FROM users WHERE lower(btrim(username))=lower($1) LIMIT 1", [name]);
    if (existing.rowCount) throw new ClubError(409, "该姓名已被使用");
    await checkName(tx, name);
    const playerId = crypto.randomUUID();
    await tx.query("INSERT INTO players(id,name,kaiqiu_points) VALUES($1,$2,$3)", [playerId, name, points ?? null]);
    const { rows } = await tx.query(
      "INSERT INTO users(id,username,password_hash,role,player_id) VALUES($1,$2,$3,$4,$5) RETURNING *",
      [crypto.randomUUID(), name, passwordHash, isAdmin ? "ADMIN" : "USER", playerId]
    );
    if (points > 1800) await unlock(tx, playerId, "KAIQIU_1800");
    return userView(rows[0]);
  });
}

export async function issueAdminKey(pool) {
  const key = crypto.randomBytes(16).toString("hex");
  await pool.query("INSERT INTO admin_registration_keys(hash) VALUES($1)", [keyHash(key)]);
  return key;
}

export function serializePlayer(row, stats = {}) {
  return {
    id: row.id, name: row.name, club: row.club, gender: row.gender, rating: row.rating,
    kaiqiuPoints: row.kaiqiu_points, avatarRevision: row.avatar_revision,
    formerNames: row.former_names ?? [], active: row.active,
    totalMatches: stats.totalMatches ?? 0, wins: stats.wins ?? 0, losses: stats.losses ?? 0,
    winRate: stats.winRate ?? 0, pointsFor: stats.pointsFor ?? 0, pointsAgainst: stats.pointsAgainst ?? 0,
    netPoints: stats.netPoints ?? 0, weekMatches: stats.weekMatches ?? 0, weekWins: stats.weekWins ?? 0,
    weekLosses: stats.weekLosses ?? 0, weekWinRate: stats.weekWinRate ?? 0, title: stats.title ?? "",
    achievementMatches: stats.achievementMatches ?? {}, achievementDates: stats.achievementDates ?? {},
    createdAt: row.created_at, updatedAt: row.updated_at
  };
}

export async function createPlayer(pool, input, actorId) {
  const name = textValue(input.name);
  if (input.kaiqiuPoints != null && !validPoints(input.kaiqiuPoints)) throw new ClubError(400, "开球网积分须为有效的非负整数");
  const avatar = checkedAvatar(input.avatar);
  return pool.transaction(async (tx) => {
    await tx.query("LOCK TABLE players IN SHARE ROW EXCLUSIVE MODE");
    const id = textValue(input.id) || crypto.randomUUID();
    const existing = (await tx.query("SELECT * FROM players WHERE id=$1", [id])).rows[0];
    if (existing) {
      if (!existing.active) throw new ClubError(409, "球员已停用");
      return { player: serializePlayer(existing), created: false };
    }
    await checkName(tx, name);
    const { rows } = await tx.query(
      `INSERT INTO players(id,name,club,gender,rating,kaiqiu_points,avatar,avatar_revision)
       VALUES($1,$2,$3,$4,$5,$6,$7,$8) RETURNING *`,
      [id, name, textValue(input.club).slice(0, 64), textValue(input.gender), Number(input.rating || 0),
        input.kaiqiuPoints ?? null, avatar, avatar ? crypto.randomUUID() : null]
    );
    if (input.kaiqiuPoints > 1800) await unlock(tx, id, "KAIQIU_1800");
    if (input.winsDelta != null || input.lossesDelta != null) await adjustRecord(tx, id, input, actorId);
    return { player: serializePlayer(rows[0]), created: true };
  });
}

function checkedAvatar(value) {
  if (value == null || value === "") return null;
  if (typeof value !== "string" || value.length > 49_152 || !/^[A-Za-z0-9+/]+={0,2}$/.test(value)) {
    throw new ClubError(400, "头像文件无效或过大");
  }
  const bytes = Buffer.from(value, "base64");
  if (bytes.length < 4 || bytes[0] !== 0xff || bytes[1] !== 0xd8 || bytes.at(-2) !== 0xff || bytes.at(-1) !== 0xd9) {
    throw new ClubError(400, "头像格式无效");
  }
  return value;
}

async function adjustRecord(tx, id, input, actorId) {
  const wins = input.winsDelta ?? 0;
  const losses = input.lossesDelta ?? 0;
  if (![wins, losses].every(value => Number.isInteger(value) && Math.abs(value) <= 1000)) {
    throw new ClubError(400, "胜负场次调整须为 −1000 至 1000 的整数");
  }
  if (wins === 0 && losses === 0) return;
  const inWeek = input.adjustThisWeek !== false;
  const adjustmentId = typeof input.adjustmentId === "string" && /^[0-9a-f-]{36}$/i.test(input.adjustmentId)
    ? input.adjustmentId : crypto.randomUUID();
  const existing = (await tx.query("SELECT * FROM player_record_adjustments WHERE id=$1", [adjustmentId])).rows[0];
  if (existing) {
    if (existing.player_id === id && existing.wins === wins && existing.losses === losses &&
        Boolean(existing.week_at) === inWeek && existing.created_by === actorId) return;
    throw new ClubError(409, "该场次调整已提交");
  }
  const current = (await getRoster(tx)).find(item => item.player.id === id).player;
  const weekWins = current.weekWins + (inWeek ? wins : 0);
  const weekLosses = current.weekLosses + (inWeek ? losses : 0);
  if (weekWins < 0 || weekLosses < 0 || current.wins + wins < weekWins || current.losses + losses < weekLosses) {
    throw new ClubError(400, "调整后的胜负场次超出可用范围");
  }
  await tx.query(
    "INSERT INTO player_record_adjustments(id,player_id,wins,losses,week_at,created_by) VALUES($1,$2,$3,$4,$5,$6)",
    [adjustmentId, id, wins, losses, inWeek ? new Date() : null, actorId]
  );
  if (weekLosses > 5) await unlock(tx, id, "WEEKLY_LOSSES");
}

export async function updatePlayer(pool, id, input, actorId) {
  return pool.transaction(async (tx) => {
    await tx.query("LOCK TABLE players IN SHARE ROW EXCLUSIVE MODE");
    const row = (await tx.query("SELECT * FROM players WHERE id=$1 AND active", [id])).rows[0];
    if (!row) throw new ClubError(404, "球员不存在");
    const name = Object.hasOwn(input, "name") ? textValue(input.name) : row.name;
    if (name !== row.name) await checkName(tx, name, id);
    const formerNames = nameKey(name) === nameKey(row.name)
      ? row.former_names : [...new Set([...row.former_names, row.name])].filter(old => nameKey(old) !== nameKey(name));
    const points = Object.hasOwn(input, "kaiqiuPoints") ? input.kaiqiuPoints : row.kaiqiu_points;
    if (points != null && !validPoints(points)) throw new ClubError(400, "开球网积分须为有效的非负整数");
    const club = Object.hasOwn(input, "club") ? textValue(input.club).slice(0, 64) : row.club;
    const avatar = Object.hasOwn(input, "avatar") ? checkedAvatar(input.avatar) : row.avatar;
    const avatarRevision = avatar === row.avatar ? row.avatar_revision : avatar ? crypto.randomUUID() : null;
    const result = await tx.query(
      `UPDATE players SET name=$2,former_names=$3,club=$4,kaiqiu_points=$5,avatar=$6,avatar_revision=$7,
       updated_at=now() WHERE id=$1 RETURNING *`, [id, name, formerNames, club, points, avatar, avatarRevision]
    );
    if (points > 1800) await unlock(tx, id, "KAIQIU_1800");
    if (input.winsDelta != null || input.lossesDelta != null) await adjustRecord(tx, id, input, actorId);
    return serializePlayer(result.rows[0]);
  });
}

export async function disablePlayer(pool, id, actorId) {
  await pool.transaction(async (tx) => {
    await tx.query("LOCK TABLE users, players IN SHARE ROW EXCLUSIVE MODE");
    const player = (await tx.query("SELECT id FROM players WHERE id=$1 AND active", [id])).rows[0];
    if (!player) throw new ClubError(404, "球员不存在");
    const account = (await tx.query("SELECT id FROM users WHERE player_id=$1 AND active", [id])).rows[0];
    if (account?.id === actorId) throw new ClubError(409, "不能删除当前登录账号");
    await tx.query("UPDATE users SET active=false WHERE player_id=$1", [id]);
    await tx.query("UPDATE players SET active=false, updated_at=now() WHERE id=$1", [id]);
  });
}

function scoreTotals(state) {
  const games = Array.isArray(state.gameScores) ? state.gameScores : [];
  return ["a", "b"].map((side, index) => {
    const total = state[index === 0 ? "totalPointsA" : "totalPointsB"];
    return total != null && Number.isFinite(Number(total))
      ? Number(total) : games.reduce((sum, game) => sum + Number(game?.[side] || 0), 0);
  });
}

export async function getRoster(db) {
  const [players, matches, adjustments, awards] = await Promise.all([
    db.query(`SELECT p.id,p.name,p.club,p.gender,p.rating,p.kaiqiu_points,p.active,p.created_at,p.updated_at,
      p.former_names,p.avatar_revision,(u.id IS NOT NULL) AS member
      FROM players p LEFT JOIN users u ON u.player_id=p.id AND u.active WHERE p.active ORDER BY p.name,p.id`),
    db.query(`SELECT id,mode,status,side_a,side_b,winner,finished_at,updated_at,
      jsonb_build_object('sideAPlayers',state->'sideAPlayers','sideBPlayers',state->'sideBPlayers',
      'matchLevel',state->'matchLevel','finishType',state->'finishType','winner',state->'winner',
      'resultConfirmed',state->'resultConfirmed','totalPointsA',state->'totalPointsA','totalPointsB',state->'totalPointsB',
      'gameScores',state->'gameScores','achievementAwards',state->'achievementAwards',
      'openingKaiqiuRatings',state->'openingKaiqiuRatings','teamOpeningKaiqiuRatings',state->'teamOpeningKaiqiuRatings',
      'teamLegIndex',state->'teamLegIndex','teamResults',state->'teamResults',
      'teamParticipantsA',state->'teamParticipantsA','teamParticipantsB',state->'teamParticipantsB',
      'completedTeamLegs',state->'completedTeamLegs','serviceFaults',state->'serviceFaults',
      'teamEvents',CASE WHEN mode='TEAM' AND state ? 'events' AND
        (CASE WHEN jsonb_typeof(state->'completedTeamLegs')='array' THEN jsonb_array_length(state->'completedTeamLegs') ELSE 0 END)
        < (CASE WHEN jsonb_typeof(state->'teamLegIndex')='number' THEN (state->>'teamLegIndex')::numeric ELSE 0 END)
        THEN state->'events' ELSE NULL END) AS state
      FROM matches WHERE status IN('LIVE','FINISHED') ORDER BY COALESCE(finished_at,updated_at),id`),
    db.query("SELECT player_id,wins,losses,week_at FROM player_record_adjustments"),
    db.query("SELECT player_id,code,unlocked_at FROM player_awards")
  ]);
  const week = weekOf(Date.now());
  const entries = new Map(players.rows.map(row => [row.id, {
    row, wins: 0, losses: 0, weekWins: 0, weekLosses: 0, pointsFor: 0, pointsAgainst: 0,
    lossEvents: [], achievementMatches: {}, achievementDates: {}
  }]));
  const names = new Map();
  for (const row of players.rows) {
    if (!names.has(nameKey(row.name))) names.set(nameKey(row.name), row.id);
  }
  for (const row of players.rows) for (const name of row.former_names ?? []) {
    if (!names.has(nameKey(name))) names.set(nameKey(name), row.id);
  }
  for (const award of awards.rows) {
    const stats = entries.get(award.player_id);
    if (stats && codes.includes(award.code)) stats.achievementDates[award.code] = new Date(award.unlocked_at).toISOString();
  }
  for (const match of matches.rows) {
    const state = match.state;
    const winner = finishedResult(match);
    if (!["A", "B"].includes(winner)) continue;
    const at = dateOf(match.finished_at ?? match.updated_at);
    if (!Number.isFinite(at)) continue;
    const inWeek = at >= week && at < week + 7 * day;
    const sides = [[match.side_a, ...(Array.isArray(state.sideAPlayers) ? state.sideAPlayers : [])],
      [match.side_b, ...(Array.isArray(state.sideBPlayers) ? state.sideBPlayers : [])]]
      .map(list => new Set(list.map(name => names.get(nameKey(name))).filter(Boolean)));
    const totals = scoreTotals(state);
    for (const [index, ids] of sides.entries()) for (const id of ids) {
      if (index === 1 && sides[0].has(id)) continue;
      const stats = entries.get(id);
      stats.pointsFor += totals[index];
      stats.pointsAgainst += totals[1 - index];
      if ((index === 0 ? "A" : "B") === winner) {
        stats.wins++;
        if (inWeek) stats.weekWins++;
      } else {
        stats.losses++;
        if (inWeek) stats.weekLosses++;
        stats.lossEvents.push({ at, losses: 1 });
      }
    }
  }
  collectMatchAchievements(matches.rows, name => names.get(nameKey(name)), (player, code, at, matchId) => {
    const stats = entries.get(player);
    if (!stats) return;
    const date = new Date(at).toISOString();
    if (!stats.achievementDates[code] || date < stats.achievementDates[code]) stats.achievementDates[code] = date;
    const evidence = stats.achievementMatches[code] ??= [];
    if (!evidence.includes(matchId)) evidence.push(matchId);
  });
  for (const adjust of adjustments.rows) {
    const stats = entries.get(adjust.player_id);
    if (!stats) continue;
    stats.wins += adjust.wins;
    stats.losses += adjust.losses;
    const at = dateOf(adjust.week_at);
    if (at >= week && at < week + 7 * day) {
      stats.weekWins += adjust.wins;
      stats.weekLosses += adjust.losses;
    }
    if (Number.isFinite(at) && adjust.losses) stats.lossEvents.push({ at, losses: adjust.losses });
  }
  for (const stats of entries.values()) {
    if (!stats.achievementDates.WEEKLY_LOSSES) {
      const lossCounts = new Map();
      for (const event of stats.lossEvents.sort((a, b) => a.at - b.at)) {
        const eventWeek = weekOf(event.at);
        const count = (lossCounts.get(eventWeek) ?? 0) + event.losses;
        if (count > 5) {
          const at = new Date(event.at);
          await unlock(db, stats.row.id, "WEEKLY_LOSSES", at);
          stats.achievementDates.WEEKLY_LOSSES = at.toISOString();
          break;
        }
        lossCounts.set(eventWeek, count);
      }
    }
    stats.weekWins = Math.max(0, stats.weekWins);
    stats.weekLosses = Math.max(0, stats.weekLosses);
    stats.wins = Math.max(stats.weekWins, stats.wins);
    stats.losses = Math.max(stats.weekLosses, stats.losses);
    stats.totalMatches = stats.wins + stats.losses;
    stats.weekMatches = stats.weekWins + stats.weekLosses;
    stats.winRate = stats.totalMatches ? stats.wins / stats.totalMatches : 0;
    stats.weekWinRate = stats.weekMatches ? stats.weekWins / stats.weekMatches : 0;
    stats.netPoints = stats.pointsFor - stats.pointsAgainst;
  }
  const eligible = [...entries.values()].filter(stats => stats.weekMatches > 0);
  eligible.sort((a, b) => b.weekWinRate - a.weekWinRate || b.weekMatches - a.weekMatches || a.row.name.localeCompare(b.row.name, "zh"));
  if (eligible[0]) eligible[0].title = "球王";
  if (eligible.length > 1) eligible.at(-1).title = "哥哥";
  return [...entries.values()].map(stats => ({ member: stats.row.member, player: serializePlayer(stats.row, stats) }));
}

export function weeklyLosers(roster) {
  const maximum = roster.reduce((value, item) => Math.max(value, item.player.weekLosses), 0);
  return maximum === 0 ? [] : roster.filter(item => item.player.weekLosses === maximum).map(item => item.player.name);
}

export function achievementProfile(roster, playerId) {
  const profile = roster.find(item => item.player.id === playerId)?.player;
  if (!profile) throw new ClubError(404, "球员资料不存在");
  const count = player => codes.filter(code => player.achievementDates[code]).length;
  const unlocked = count(profile);
  const peers = roster.filter(item => item.member && item.player.id !== playerId);
  const surpassed = peers.filter(item => count(item.player) < unlocked).length;
  return {
    player: profile,
    unlocked, total: codes.length,
    surpassedPercent: peers.length ? Math.floor(surpassed * 100 / peers.length) : 0,
    achievements: codes.map(code => ({ code, unlockedAt: profile.achievementDates[code] ?? null }))
  };
}
