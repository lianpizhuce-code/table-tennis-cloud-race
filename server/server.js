import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import crypto from "node:crypto";
import { fileURLToPath } from "node:url";
import { promisify } from "node:util";
import { loadAccess, openStorage } from "./storage.js";
import { finishedResult, ratedUpsetAwards, splitParticipants } from "./match-achievements.js";
import {
  ClubError, achievementProfile, createPlayer, disablePlayer, getRoster, initializeMembers,
  issueAdminKey, registerMember, updatePlayer, userView, weeklyLosers
} from "./club.js";

const rootDir = path.dirname(fileURLToPath(import.meta.url));
const port = Number(process.env.PORT || 3010);
const dataDir = path.resolve(process.env.ARENA_DATA_DIR || path.join(rootDir, "data"));
const { jwtSecret, setupCode } = loadAccess(dataDir);
const pool = openStorage(dataDir);
const rateLimit = new Map();
const scrypt = promisify(crypto.scrypt);

const schema = `
CREATE TABLE IF NOT EXISTS users (
  id TEXT PRIMARY KEY,
  username TEXT NOT NULL UNIQUE,
  password_hash TEXT NOT NULL,
  role TEXT NOT NULL DEFAULT 'REFEREE',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE IF NOT EXISTS players (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  club TEXT NOT NULL DEFAULT '',
  gender TEXT NOT NULL DEFAULT '',
  rating INTEGER NOT NULL DEFAULT 0,
  active BOOLEAN NOT NULL DEFAULT true,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
ALTER TABLE players ADD COLUMN IF NOT EXISTS kaiqiu_points INTEGER CHECK (kaiqiu_points >= 0);
CREATE TABLE IF NOT EXISTS matches (
  id TEXT PRIMARY KEY,
  event_name TEXT NOT NULL DEFAULT '',
  table_no TEXT NOT NULL DEFAULT '',
  mode TEXT NOT NULL,
  format TEXT NOT NULL,
  side_a TEXT NOT NULL,
  side_b TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'LIVE',
  winner TEXT NOT NULL DEFAULT '',
  state JSONB NOT NULL DEFAULT '{}'::jsonb,
  version INTEGER NOT NULL DEFAULT 0,
  created_by TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  finished_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS matches_status_idx ON matches(status);
CREATE INDEX IF NOT EXISTS matches_updated_idx ON matches(updated_at DESC);
CREATE INDEX IF NOT EXISTS matches_achievement_idx ON matches(id) WHERE status='FINISHED' AND state ? 'achievementAwards';
CREATE TABLE IF NOT EXISTS tournaments (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  format TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'LIVE',
  state JSONB NOT NULL DEFAULT '{}'::jsonb,
  version INTEGER NOT NULL DEFAULT 0,
  created_by TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS tournaments_updated_idx ON tournaments(updated_at DESC);
`;

function json(res, status, payload, headers = {}) {
  const body = JSON.stringify(payload);
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store",
    ...headers,
    "Content-Length": Buffer.byteLength(body)
  });
  res.end(body);
}

function text(res, status, body, contentType = "text/plain; charset=utf-8") {
  res.writeHead(status, {
    "Content-Type": contentType,
    "Cache-Control": "no-store",
    "Content-Length": Buffer.byteLength(body)
  });
  res.end(body);
}

function b64(value) {
  return Buffer.from(value).toString("base64url");
}

function unb64(value) {
  return Buffer.from(value, "base64url").toString("utf8");
}

function createToken(user) {
  const header = b64(JSON.stringify({ alg: "HS256", typ: "JWT" }));
  const payload = b64(JSON.stringify({
    sub: user.id,
    username: user.username,
    role: user.role,
    exp: Math.floor(Date.now() / 1000) + 60 * 60 * 24 * 30
  }));
  const unsigned = `${header}.${payload}`;
  const signature = crypto.createHmac("sha256", jwtSecret).update(unsigned).digest("base64url");
  return `${unsigned}.${signature}`;
}

function verifyToken(token) {
  const parts = String(token || "").split(".");
  if (parts.length !== 3) return null;
  const expected = crypto.createHmac("sha256", jwtSecret).update(`${parts[0]}.${parts[1]}`).digest("base64url");
  const actual = Buffer.from(parts[2]);
  const wanted = Buffer.from(expected);
  if (actual.length !== wanted.length || !crypto.timingSafeEqual(actual, wanted)) return null;
  const payload = JSON.parse(unb64(parts[1]));
  if (!payload.exp || payload.exp < Math.floor(Date.now() / 1000)) return null;
  return payload;
}

function createMatchToken(userId, matchId) {
  const payload = b64(JSON.stringify({ scope: "MATCH", sub: userId, match: matchId, exp: Math.floor(Date.now() / 1000) + 60 * 60 * 12 }));
  const signature = crypto.createHmac("sha256", jwtSecret).update(payload).digest("base64url");
  return `${payload}.${signature}`;
}

function verifyMatchToken(token, userId, matchId) {
  try {
    const parts = String(token || "").split(".");
    if (parts.length !== 2) return false;
    const expected = crypto.createHmac("sha256", jwtSecret).update(parts[0]).digest("base64url");
    const actual = Buffer.from(parts[1]);
    const wanted = Buffer.from(expected);
    if (actual.length !== wanted.length || !crypto.timingSafeEqual(actual, wanted)) return false;
    const payload = JSON.parse(unb64(parts[0]));
    return payload.scope === "MATCH" && payload.sub === userId && payload.match === matchId && payload.exp > Math.floor(Date.now() / 1000);
  } catch {
    return false;
  }
}

async function hashPassword(password) {
  const salt = crypto.randomBytes(16).toString("hex");
  const hash = (await scrypt(password, salt, 64)).toString("hex");
  return `scrypt$${salt}$${hash}`;
}

async function verifyPassword(password, stored) {
  const [kind, salt, hash] = String(stored || "").split("$");
  if (kind !== "scrypt" || !salt || !hash) return false;
  const actual = await scrypt(password, salt, 64);
  const expected = Buffer.from(hash, "hex");
  return actual.length === expected.length && crypto.timingSafeEqual(actual, expected);
}

function clientIp(req) {
  return String(req.headers["x-forwarded-for"] || req.socket.remoteAddress || "unknown").split(",").at(-1).trim();
}

function limited(key, limit = 30) {
  const now = Date.now();
  if (rateLimit.size >= 4096) {
    for (const [id, value] of rateLimit) if (value.reset < now) rateLimit.delete(id);
    if (rateLimit.size >= 4096 && !rateLimit.has(key)) return true;
  }
  const record = rateLimit.get(key) || { count: 0, reset: now + 10 * 60 * 1000 };
  if (now > record.reset) {
    record.count = 0;
    record.reset = now + 10 * 60 * 1000;
  }
  record.count += 1;
  rateLimit.set(key, record);
  return record.count > limit;
}

function body(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let size = 0;
    req.on("data", chunk => {
      size += chunk.length;
      if (size <= 1024 * 1024) chunks.push(chunk);
      else if (chunks.length) {
        chunks.length = 0;
        reject(new ClubError(413, "请求内容过大"));
      }
    });
    req.on("end", () => {
      if (size > 1024 * 1024) return reject(new ClubError(413, "请求内容过大"));
      if (!size) return resolve({});
      try {
        const data = JSON.parse(Buffer.concat(chunks).toString("utf8"));
        if (!data || typeof data !== "object" || Array.isArray(data)) throw new Error();
        resolve(data);
      } catch {
        reject(new ClubError(400, "请求格式错误"));
      }
    });
    req.on("error", reject);
  });
}

async function auth(req) {
  const header = String(req.headers.authorization || "");
  if (!header.startsWith("Bearer ")) return null;
  const token = verifyToken(header.slice(7));
  if (!token?.sub) return null;
  const { rows } = await pool.query("SELECT id,username,role,player_id FROM users WHERE id=$1 AND active", [token.sub]);
  return rows[0] ? { sub: token.sub, ...userView(rows[0]) } : null;
}

function admin(user) {
  return user && user.role === "ADMIN";
}

function requiredText(value, fallback = "") {
  return String(value ?? fallback).trim();
}

function serializeMatch(row) {
  const state = row.state && typeof row.state === "object" ? { ...row.state } : {};
  const hasAccessCode = /^\d{4}$/.test(requiredText(state.accessCode));
  delete state.accessCode;
  delete state.joinToken;
  return {
    id: row.id,
    eventName: row.event_name,
    tableNo: row.table_no,
    mode: row.mode,
    format: row.format,
    sideA: row.side_a,
    sideB: row.side_b,
    status: row.status,
    winner: row.winner,
    state,
    version: row.version,
    createdBy: row.created_by,
    hasAccessCode,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
    finishedAt: row.finished_at
  };
}

function serializeTournament(row) {
  const state = row.state && typeof row.state === "object" ? { ...row.state } : {};
  return {
    id: row.id,
    name: row.name,
    format: row.format,
    status: row.status,
    state,
    version: row.version,
    createdBy: row.created_by,
    createdAt: row.created_at,
    updatedAt: row.updated_at
  };
}

function normalizeMatchEvents(storedState, incomingState, user) {
  const stored = Array.isArray(storedState?.events) ? storedState.events.filter(event => event && typeof event === "object") : [];
  const incoming = Array.isArray(incomingState?.events) ? incomingState.events.filter(event => event && typeof event === "object") : [];
  const known = new Set(stored.map(event => requiredText(event.id)).filter(Boolean));
  const appended = [];
  for (const event of incoming) {
    const id = requiredText(event.id) || crypto.randomUUID();
    if (known.has(id)) continue;
    known.add(id);
    appended.push({
      id,
      type: requiredText(event.type).slice(0, 40),
      text: requiredText(event.text).slice(0, 240),
      actor: requiredText(user.username).slice(0, 64),
      actorId: requiredText(user.sub),
      at: Number.isFinite(Number(event.at)) ? Number(event.at) : Date.now(),
      serverAt: Date.now(),
      gameIndex: Math.max(0, Number(event.gameIndex || 0)),
      scoreA: Math.max(0, Number(event.scoreA || 0)),
      scoreB: Math.max(0, Number(event.scoreB || 0))
    });
  }
  return [...stored, ...appended].slice(-1000);
}

function normalized(value) {
  return requiredText(value).toLocaleLowerCase();
}

function validKaiqiuPoints(value) {
  return Number.isInteger(value) && value >= 0 && value <= 2147483647;
}

async function captureSinglesRatings(sideA, sideB, input, allowSnapshot) {
  if (allowSnapshot && input === null) return null;
  const result = await pool.query(
    `SELECT id,name,former_names,kaiqiu_points FROM players WHERE active AND (
      lower(btrim(name)) IN (lower($1),lower($2)) OR EXISTS (
        SELECT 1 FROM unnest(former_names) AS previous(name) WHERE lower(btrim(previous.name)) IN (lower($1),lower($2))
      ))`,
    [sideA, sideB]
  );
  const matchesName = (player, name) => [player.name, ...(player.former_names ?? [])].some(value => normalized(value) === normalized(name));
  const matchesA = result.rows.filter(player => matchesName(player, sideA));
  const matchesB = result.rows.filter(player => matchesName(player, sideB));
  if (matchesA.length !== 1 || matchesB.length !== 1 || matchesA[0].id === matchesB[0].id) return null;
  const [a] = matchesA;
  const [b] = matchesB;
  if (allowSnapshot && input?.a?.id === a.id && input?.b?.id === b.id &&
      validKaiqiuPoints(input.a.points) && validKaiqiuPoints(input.b.points)) {
    return { a: { id: a.id, points: input.a.points }, b: { id: b.id, points: input.b.points } };
  }
  if (!validKaiqiuPoints(a.kaiqiu_points) || !validKaiqiuPoints(b.kaiqiu_points)) return null;
  return { a: { id: a.id, points: a.kaiqiu_points }, b: { id: b.id, points: b.kaiqiu_points } };
}

async function captureTeamRatings(state) {
  const left = Array.isArray(state.teamParticipantsA) ? state.teamParticipantsA : [];
  const right = Array.isArray(state.teamParticipantsB) ? state.teamParticipantsB : [];
  const snapshots = {};
  for (let i = 0; i < Math.min(left.length, right.length, 7); i++) {
    const a = splitParticipants(left[i]);
    const b = splitParticipants(right[i]);
    if (a.length !== 1 || b.length !== 1) continue;
    const ratings = await captureSinglesRatings(a[0], b[0], undefined, false);
    if (ratings) snapshots[i] = ratings;
  }
  return snapshots;
}

function retainOlderClientEvidence(state, stored) {
  if (!stored) return;
  for (const key of ["serviceFaults", "completedTeamLegs"]) {
    if (!Object.hasOwn(state, key) && Array.isArray(stored[key])) state[key] = stored[key];
  }
  if ((state.teamLegIndex ?? 0) !== (stored.teamLegIndex ?? 0) || !Array.isArray(state.gameScores) || !Array.isArray(stored.gameScores)) return;
  state.gameScores = state.gameScores.map((game, index) => {
    const previous = stored.gameScores[index];
    if (game && !game.finishedAt && previous?.finishedAt && game.a === previous.a && game.b === previous.b) {
      return { ...game, finishedAt: previous.finishedAt };
    }
    return game;
  });
}

async function initDb() {
  await pool.schema(schema);
  await initializeMembers(pool, setupCode);
}

function requireMatchNotDeleted(row) {
  if (row?.status === "DELETED") throw new ClubError(410, "对局已删除");
}

async function deleteMatch(id, user) {
  await pool.query(
    `INSERT INTO matches(id,mode,format,side_a,side_b,status,created_by)
     VALUES($1,'','','','','DELETED',$2)
     ON CONFLICT (id) DO UPDATE SET status='DELETED',event_name='',table_no='',mode='',format='',
       side_a='',side_b='',winner='',state='{}'::jsonb,version=matches.version+1,updated_at=now(),finished_at=NULL
     WHERE matches.status<>'DELETED'`,
    [id, user.sub]
  );
}

async function syncMatch(user, input) {
  const sourceState = input.state && typeof input.state === "object" ? input.state : input;
  const state = { ...sourceState };
  const id = requiredText(input.id || state.id) || crypto.randomUUID();
  const clientVersion = Number(input.clientVersion ?? state.version ?? 0);
  const eventName = requiredText(input.eventName ?? state.eventName);
  const tableNo = requiredText(input.tableNo ?? state.tableNo);
  const mode = requiredText(input.mode ?? state.mode, "SINGLE");
  const format = requiredText(input.format ?? state.format, "BEST_OF_3");
  const sideA = requiredText(input.sideA ?? state.sideA, "甲方");
  const sideB = requiredText(input.sideB ?? state.sideB, "乙方");
  const status = requiredText(state.status, "LIVE");
  if (status === "DELETED") throw new ClubError(400, "请通过删除操作移除对局");
  let winner = requiredText(state.winner);
  if (state.forcedEnd === true) {
    const bigA = mode === "TEAM" ? Number(state.teamWinsA || 0) : Number(state.setsA || 0);
    const bigB = mode === "TEAM" ? Number(state.teamWinsB || 0) : Number(state.setsB || 0);
    const tieDecision = requiredText(state.forceTieDecision);
    winner = bigA === bigB ? (["A", "B"].includes(tieDecision) ? tieDecision : "DRAW") : bigA > bigB ? "A" : "B";
    state.winner = winner;
  }
  const existing = await pool.query("SELECT * FROM matches WHERE id = $1", [id]);
  requireMatchNotDeleted(existing.rows[0]);
  const stored = existing.rows[0]?.state;
  retainOlderClientEvidence(state, stored);
  state.events = normalizeMatchEvents(stored, state, user);
  const storedAccessCode = requiredText(stored?.accessCode);
  const joinToken = requiredText(input.joinToken ?? state.joinToken);
  delete state.joinToken;
  const providedAccessCode = requiredText(input.accessCode ?? state.accessCode);
  const accessCode = providedAccessCode || storedAccessCode;
  if (existing.rowCount === 0 && !/^\d{4}$/.test(accessCode)) {
    const error = new Error("比赛密码必须是四位数字");
    error.code = "VALIDATION";
    throw error;
  }
  if (existing.rowCount > 0 && storedAccessCode && !admin(user) && providedAccessCode !== storedAccessCode && !verifyMatchToken(joinToken, user.sub, id)) {
    const error = new Error("请先输入比赛密码验证");
    error.code = "MATCH_AUTH";
    throw error;
  }
  if (accessCode) state.accessCode = accessCode;
  state.openingKaiqiuRatings = existing.rowCount > 0
    ? stored?.openingKaiqiuRatings ?? null
    : mode === "SINGLE" ? await captureSinglesRatings(sideA, sideB, sourceState.openingKaiqiuRatings, admin(user)) : null;
  if (mode === "TEAM") {
    state.teamOpeningKaiqiuRatings = existing.rowCount ? stored?.teamOpeningKaiqiuRatings ?? {}
      : status === "LIVE" ? await captureTeamRatings(state) : {};
  }
  const awards = mode === "SINGLE" ? ratedUpsetAwards(finishedResult({ status, winner, state }), state.openingKaiqiuRatings) : null;
  if (awards) state.achievementAwards = awards;
  else delete state.achievementAwards;
  if (existing.rowCount === 0) {
    const created = await pool.query(
      `INSERT INTO matches(id,event_name,table_no,mode,format,side_a,side_b,status,winner,state,version,created_by,updated_at,finished_at)
       VALUES($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,now(),CASE WHEN $8 = 'FINISHED' THEN now() ELSE NULL END)
       ON CONFLICT (id) DO NOTHING RETURNING *`,
      [id, eventName, tableNo, mode, format, sideA, sideB, status, winner, state, clientVersion, user.sub]
    );
    if (created.rowCount) return serializeMatch(created.rows[0]);
    return syncMatch(user, input);
  }
  const current = existing.rows[0];
  if (Number(current.version) > clientVersion) {
    const error = new Error("比赛已在其他设备更新");
    error.code = "CONFLICT";
    error.current = serializeMatch(current);
    throw error;
  }
  const nextVersion = Number(current.version) + 1;
  const updated = await pool.query(
    `UPDATE matches SET event_name=$2,table_no=$3,mode=$4,format=$5,side_a=$6,side_b=$7,status=$8,winner=$9,state=$10,version=$11,updated_at=now(),finished_at=CASE WHEN $8 = 'FINISHED' THEN COALESCE(finished_at,now()) ELSE NULL END WHERE id=$1 AND version=$12 RETURNING *`,
    [id, eventName, tableNo, mode, format, sideA, sideB, status, winner, state, nextVersion, current.version]
  );
  if (updated.rowCount) return serializeMatch(updated.rows[0]);
  const latest = await pool.query("SELECT * FROM matches WHERE id = $1", [id]);
  requireMatchNotDeleted(latest.rows[0]);
  throw Object.assign(new Error("比赛已在其他设备更新"), { code: "CONFLICT", current: serializeMatch(latest.rows[0]) });
}

async function syncTournament(user, input) {
  const sourceState = input.state && typeof input.state === "object" ? input.state : input;
  const state = { ...sourceState };
  const id = requiredText(input.id || state.id) || crypto.randomUUID();
  const name = requiredText(input.name ?? state.name);
  const format = requiredText(input.format ?? state.format, "ROUND_ROBIN");
  const status = requiredText(input.status ?? state.status, "LIVE");
  const clientVersion = Number(input.clientVersion ?? state.version ?? 0);
  if (!name || name.length > 80) {
    const error = new Error("赛事名称不能为空且不能超过80个字符");
    error.code = "VALIDATION";
    throw error;
  }
  if (!["ROUND_ROBIN", "KNOCKOUT"].includes(format)) {
    const error = new Error("不支持的赛程类型");
    error.code = "VALIDATION";
    throw error;
  }
  if (!Array.isArray(state.participants) || state.participants.length < 2 || state.participants.length > 64) {
    const error = new Error("参赛名单需要2至64人");
    error.code = "VALIDATION";
    throw error;
  }
  if (!Array.isArray(state.fixtures) || state.fixtures.length > 2048) {
    const error = new Error("赛程数据无效");
    error.code = "VALIDATION";
    throw error;
  }
  const existing = await pool.query("SELECT * FROM tournaments WHERE id=$1", [id]);
  if (existing.rowCount === 0) {
    const created = await pool.query(
      `INSERT INTO tournaments(id,name,format,status,state,version,created_by,updated_at)
       VALUES($1,$2,$3,$4,$5,$6,$7,now()) ON CONFLICT (id) DO NOTHING RETURNING *`,
      [id, name, format, status, state, clientVersion, user.sub]
    );
    if (created.rowCount) return serializeTournament(created.rows[0]);
    return syncTournament(user, input);
  }
  const current = existing.rows[0];
  if (!admin(user) && current.created_by !== user.sub) {
    const error = new Error("只有赛事创建者或管理员可以修改赛程");
    error.code = "FORBIDDEN";
    throw error;
  }
  if (Number(current.version) > clientVersion) {
    const error = new Error("赛程已在其他设备更新");
    error.code = "CONFLICT";
    error.current = serializeTournament(current);
    throw error;
  }
  const updated = await pool.query(
    "UPDATE tournaments SET name=$2,format=$3,status=$4,state=$5,version=$6,updated_at=now() WHERE id=$1 AND version=$7 RETURNING *",
    [id, name, format, status, state, Number(current.version) + 1, current.version]
  );
  if (updated.rowCount) return serializeTournament(updated.rows[0]);
  const latest = await pool.query("SELECT * FROM tournaments WHERE id=$1", [id]);
  throw Object.assign(new Error("赛程已在其他设备更新"), { code: "CONFLICT", current: serializeTournament(latest.rows[0]) });
}

async function handle(req, res) {
  const url = new URL(req.url || "/", "http://127.0.0.1");
  const pathname = url.pathname;
  if (req.method === "OPTIONS") {
    res.writeHead(204, { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "Authorization, Content-Type", "Access-Control-Allow-Methods": "GET,POST,PATCH,DELETE,OPTIONS" });
    return res.end();
  }
  if (pathname === "/health" && req.method === "GET") {
    try {
      await pool.query("SELECT 1");
      return json(res, 200, { ok: true, service: "tabletennis-arena", database: true });
    } catch {
      return json(res, 503, { ok: false, service: "tabletennis-arena", database: false });
    }
  }
  if (pathname === "/" && req.method === "GET") {
    return text(res, 200, "球台云赛\n", "text/plain; charset=utf-8");
  }
  if ((pathname === "/admin" || pathname === "/admin/") && req.method === "GET") {
    const html = fs.readFileSync(path.join(rootDir, "public", "admin.html"), "utf8");
    return text(res, 200, html, "text/html; charset=utf-8");
  }
  if (pathname === "/api/auth/status" && req.method === "GET") {
    const result = await pool.query("SELECT 1 FROM users WHERE role='ADMIN' AND active LIMIT 1");
    const needsSetup = !result.rowCount;
    return json(res, 200, { needsSetup, setupProtected: needsSetup, selfRegistration: true });
  }
  const legacySetup = pathname === "/api/auth/setup";
  const adminRegistration = legacySetup || pathname === "/api/auth/register-admin";
  if ((adminRegistration || pathname === "/api/auth/register") && req.method === "POST") {
    const action = adminRegistration ? "setup" : "register";
    if (limited(`${action}:${clientIp(req)}`)) return json(res, 429, { error: "请求过于频繁" });
    const input = await body(req);
    const name = typeof input.username === "string" ? input.username.trim() : "";
    if (typeof input.password !== "string" || input.password.length < 6 || input.password.length > 128) {
      return json(res, 400, { error: "密码须为 6–128 个字符" });
    }
    const key = typeof input.setupCode === "string" ? input.setupCode.trim() : "";
    if (adminRegistration && (!key || key.length > 128)) return json(res, 403, { error: "管理员密钥无效或已使用" });
    const user = await registerMember(pool, {
      name, passwordHash: await hashPassword(input.password), points: input.kaiqiuPoints,
      key, isAdmin: adminRegistration, allowMissingPoints: legacySetup
    });
    return json(res, 201, { token: createToken(user), user });
  }
  if (pathname === "/api/auth/login" && req.method === "POST") {
    if (limited(`login:${clientIp(req)}`)) return json(res, 429, { error: "请求过于频繁" });
    const input = await body(req);
    const username = typeof input.username === "string" ? input.username.trim() : "";
    if (username.length > 32 || typeof input.password !== "string" || input.password.length > 128) {
      return json(res, 401, { error: "姓名或密码错误" });
    }
    const { rows } = await pool.query(
      `SELECT id,username,password_hash,role,player_id FROM users WHERE active AND lower(btrim(username))=lower($1)
       ORDER BY (username=$1) DESC LIMIT 2`, [username]
    );
    const account = rows.find(row => row.username === username) ?? (rows.length === 1 ? rows[0] : null);
    if (!account || !await verifyPassword(input.password, account.password_hash)) {
      return json(res, 401, { error: "姓名或密码错误" });
    }
    const user = userView(account);
    return json(res, 200, { token: createToken(user), user });
  }
  const user = await auth(req);
  if (!user) return json(res, 401, { error: "请先登录" });
  if (pathname === "/api/me" && req.method === "GET") return json(res, 200, { user });
  if ((pathname === "/api/dashboard" || pathname === "/api/admin/dashboard") && req.method === "GET") {
    if (!admin(user)) return json(res, 403, { error: "需要管理员权限" });
    const [live, finished, players, tables] = await Promise.all([
      pool.query("SELECT COUNT(*)::int AS count FROM matches WHERE status='LIVE'"),
      pool.query("SELECT COUNT(*)::int AS count FROM matches WHERE status='FINISHED'"),
      pool.query("SELECT COUNT(*)::int AS count FROM players WHERE active=true"),
      pool.query("SELECT COUNT(DISTINCT table_no)::int AS count FROM matches WHERE status='LIVE' AND table_no <> ''")
    ]);
    return json(res, 200, { live: live.rows[0].count, finished: finished.rows[0].count, players: players.rows[0].count, tables: tables.rows[0].count });
  }
  if (pathname === "/api/admin/registration-keys" && req.method === "POST") {
    if (!admin(user)) return json(res, 403, { error: "需要管理员权限" });
    if (limited(`admin-keys:${user.id}`, 10)) return json(res, 429, { error: "请求过于频繁" });
    return json(res, 201, { key: await issueAdminKey(pool) });
  }
  if (pathname === "/api/achievements" && req.method === "GET") {
    return json(res, 200, achievementProfile(await getRoster(pool), user.playerId));
  }
  if (pathname === "/api/players" && req.method === "GET") {
    const roster = await getRoster(pool);
    return json(res, 200, { players: roster.map(item => item.player), weeklyLosers: weeklyLosers(roster) });
  }
  if (pathname === "/api/players" && req.method === "POST") {
    if (!admin(user)) return json(res, 403, { error: "需要管理员权限" });
    const { player, created } = await createPlayer(pool, await body(req), user.id);
    return json(res, created ? 201 : 200, { player });
  }
  const avatar = pathname.match(/^\/api\/players\/([^/]+)\/avatar$/);
  if (avatar && req.method === "GET") {
    const { rows } = await pool.query("SELECT avatar FROM players WHERE id=$1 AND active", [decodeURIComponent(avatar[1])]);
    if (!rows[0]?.avatar) return json(res, 404, { error: "头像不存在" });
    return json(res, 200, { avatar: rows[0].avatar });
  }
  const player = pathname.match(/^\/api\/players\/([^/]+)$/);
  if (player && (req.method === "PATCH" || req.method === "DELETE")) {
    if (!admin(user)) return json(res, 403, { error: "需要管理员权限" });
    const id = decodeURIComponent(player[1]);
    if (req.method === "PATCH") return json(res, 200, { player: await updatePlayer(pool, id, await body(req), user.id) });
    await disablePlayer(pool, id, user.id);
    return json(res, 200, { ok: true });
  }
  if (pathname === "/api/matches" && req.method === "GET") {
    const status = requiredText(url.searchParams.get("status"));
    const tableNo = requiredText(url.searchParams.get("tableNo"));
    const result = status && tableNo
      ? await pool.query("SELECT * FROM matches WHERE status<>'DELETED' AND status=$1 AND table_no=$2 ORDER BY updated_at DESC LIMIT 200", [status, tableNo])
      : status
        ? await pool.query("SELECT * FROM matches WHERE status<>'DELETED' AND status=$1 ORDER BY updated_at DESC LIMIT 200", [status])
        : await pool.query("SELECT * FROM matches WHERE status<>'DELETED' ORDER BY updated_at DESC LIMIT 200");
    if (status) return json(res, 200, { matches: result.rows.map(serializeMatch) });
    const deleted = await pool.query("SELECT id FROM matches WHERE status='DELETED'");
    return json(res, 200, { matches: result.rows.map(serializeMatch), deletedIds: deleted.rows.map(row => row.id) });
  }
  if (pathname === "/api/admin/matches" && req.method === "GET") {
    if (!admin(user)) return json(res, 403, { error: "需要管理员权限" });
    const result = await pool.query("SELECT * FROM matches WHERE status<>'DELETED' ORDER BY updated_at DESC LIMIT 500");
    return json(res, 200, { matches: result.rows.map(serializeMatch) });
  }
  if (pathname === "/api/tournaments" && req.method === "GET") {
    const result = await pool.query("SELECT * FROM tournaments ORDER BY updated_at DESC LIMIT 200");
    return json(res, 200, { tournaments: result.rows.map(serializeTournament) });
  }
  if (pathname === "/api/tournaments/sync" && req.method === "POST") {
    if (!admin(user)) return json(res, 403, { error: "需要管理员权限" });
    try {
      const input = await body(req);
      return json(res, 200, { tournament: await syncTournament(user, input) });
    } catch (error) {
      if (error.code === "CONFLICT") return json(res, 409, { error: error.message, tournament: error.current });
      if (error.code === "VALIDATION") return json(res, 400, { error: error.message });
      if (error.code === "FORBIDDEN") return json(res, 403, { error: error.message });
      throw error;
    }
  }
  if (pathname === "/api/matches/sync" && req.method === "POST") {
    if (!admin(user)) return json(res, 403, { error: "需要管理员权限" });
    try {
      const input = await body(req);
      return json(res, 200, { match: await syncMatch(user, input) });
    } catch (error) {
      if (error.code === "CONFLICT") return json(res, 409, { error: error.message, match: error.current });
      if (error.code === "VALIDATION") return json(res, 400, { error: error.message });
      if (error.code === "MATCH_AUTH") return json(res, 403, { error: error.message });
      throw error;
    }
  }
  const joinMatch = pathname.match(/^\/api\/matches\/([^/]+)\/join$/);
  if (joinMatch && req.method === "POST") {
    if (limited(`join:${user.sub}:${joinMatch[1]}`)) return json(res, 429, { error: "请求过于频繁" });
    const input = await body(req);
    const accessCode = requiredText(input.password || input.accessCode);
    if (!/^\d{4}$/.test(accessCode)) return json(res, 400, { error: "请输入四位比赛密码" });
    const id = decodeURIComponent(joinMatch[1]);
    const result = await pool.query("SELECT * FROM matches WHERE id=$1", [id]);
    if (result.rowCount === 0) return json(res, 404, { error: "比赛不存在" });
    requireMatchNotDeleted(result.rows[0]);
    const expected = requiredText(result.rows[0].state?.accessCode);
    if (expected !== accessCode) return json(res, 403, { error: "比赛密码错误" });
    return json(res, 200, { match: serializeMatch(result.rows[0]), accessGranted: true, joinToken: createMatchToken(user.sub, id) });
  }
  const match = pathname.match(/^\/api\/matches\/([^/]+)$/);
  if (match && req.method === "DELETE") {
    if (!admin(user)) return json(res, 403, { error: "需要管理员权限" });
    const id = decodeURIComponent(match[1]);
    if (!id || id !== id.trim() || id.length > 128 || id.includes("\u0000")) {
      return json(res, 400, { error: "对局编号无效" });
    }
    await deleteMatch(id, user);
    return json(res, 200, { ok: true });
  }
  if (match && req.method === "GET") {
    const result = await pool.query("SELECT * FROM matches WHERE id=$1", [decodeURIComponent(match[1])]);
    if (result.rowCount === 0) return json(res, 404, { error: "比赛不存在" });
    requireMatchNotDeleted(result.rows[0]);
    return json(res, 200, { match: serializeMatch(result.rows[0]) });
  }
  if (match && req.method === "POST" && pathname.endsWith("/finish")) return json(res, 404, { error: "比赛路径不存在" });
  return json(res, 404, { error: "接口不存在" });
}

const server = http.createServer((req, res) => {
  handle(req, res).catch(error => {
    if (error instanceof ClubError) {
      if (!res.headersSent) json(res, error.status, { error: error.message });
      return;
    }
    if (!res.headersSent) json(res, 500, { error: "服务暂时不可用" });
    process.stderr.write(`${new Date().toISOString()} ${error.stack || error}\n`);
  });
});

initDb()
  .then(() => server.listen(port, "127.0.0.1", () => process.stdout.write(`tabletennis-arena listening on ${port}\n`)))
  .catch(error => {
    process.stderr.write(`${error.stack || error}\n`);
    process.exit(1);
  });

function shutdown() {
  server.close(async () => {
    await pool.close();
    process.exit(0);
  });
}

process.once("SIGTERM", shutdown);
process.once("SIGINT", shutdown);
