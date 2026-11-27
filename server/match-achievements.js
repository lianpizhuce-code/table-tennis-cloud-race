export const matchAchievementCodes = [
  "UPSET", "UPSET_LOSS", "THREE_LOSSES", "ELEVEN_ONE_WIN", "ELEVEN_ONE_LOSS",
  "RIVALRY_LOSSES", "RIVALRY_WINS", "SHUTOUT_WIN", "SHUTOUT_LOSS", "THREE_WINS",
  "SERVICE_FAULT", "FIVE_LOSSES"
];

const list = value => Array.isArray(value) ? value : [];
const text = value => String(value ?? "").trim();
const time = value => value == null || value === 0 ? NaN : new Date(value).getTime();
const atOr = (candidate, fallback) => Number.isFinite(time(candidate)) ? time(candidate) : fallback;
const opposite = index => 1 - index;
const gameWinner = (a, b) => Number.isInteger(a) && Number.isInteger(b) && Math.min(a, b) >= 0 &&
  Math.max(a, b) >= 11 && Math.abs(a - b) >= 2 ? (a > b ? "A" : "B") : "";

export function splitParticipants(value) {
  return typeof value === "string" ? value.split("\u001f").map(text).filter(Boolean) : [];
}

export function ratedUpsetAwards(winner, ratings) {
  if (!["A", "B"].includes(winner) || !ratings?.a?.id || !ratings?.b?.id || ratings.a.id === ratings.b.id ||
      ![ratings.a.points, ratings.b.points].every(points => Number.isInteger(points) && points >= 0)) return null;
  const winnerRating = ratings[winner.toLowerCase()];
  const loserRating = ratings[winner === "A" ? "b" : "a"];
  if (winnerRating.points >= loserRating.points) return null;
  return { UPSET: winnerRating.id, UPSET_LOSS: loserRating.id };
}

export function finishedResult(match) {
  const state = match.state;
  const winner = text(match.winner || state.winner);
  if (match.status !== "FINISHED" || state.finishType === "CANCELLED" ||
      (state.matchLevel === "PROFESSIONAL" && state.resultConfirmed !== true)) return "";
  return ["A", "B", "DRAW"].includes(winner) ? winner : "";
}

function resolveSides(results, idForName) {
  const sides = results.map(names => new Set(names.map(idForName).filter(Boolean)));
  return sides.map((ids, index) => [...ids].filter(id => !sides[opposite(index)].has(id)));
}

function wholeSides(match, idForName) {
  return resolveSides([
    [match.side_a, ...list(match.state.sideAPlayers)],
    [match.side_b, ...list(match.state.sideBPlayers)]
  ], idForName);
}

function legSides(state, index, idForName) {
  return resolveSides([splitParticipants(list(state.teamParticipantsA)[index]),
    splitParticipants(list(state.teamParticipantsB)[index])], idForName);
}

function standings(scores) {
  const winners = scores.map(score => gameWinner(score?.a, score?.b));
  const a = winners.filter(side => side === "A").length;
  const b = winners.filter(side => side === "B").length;
  return a === b ? "" : a > b ? "A" : "B";
}

function legacyCompletedLegs(state, index) {
  const events = list(state.teamEvents);
  if (index === 0 || events[0]?.type !== "MATCH_CREATED" || events.some(event => event?.type === "UNDO")) return [];
  const legs = [];
  let scores = [];
  for (const event of events) {
    if (event?.type === "GAME_FINISHED") {
      if (event.gameIndex !== scores.length || !gameWinner(event.scoreA, event.scoreB)) return [];
      scores.push({ a: event.scoreA, b: event.scoreB, finishedAt: event.at });
    } else if (event?.type === "TEAM_LEG_FINISHED") {
      const winner = standings(scores);
      if (!winner) return [];
      legs.push({ index: legs.length, scores, winner, finishedAt: event.at });
      if (legs.length === index) return legs;
      scores = [];
    }
  }
  return [];
}

function teamLegs(state) {
  const index = state.teamLegIndex ?? 0;
  if (!Number.isInteger(index) || index < 0 || index > 15) return [];
  const saved = list(state.completedTeamLegs).filter(leg => Number.isInteger(leg?.index) && leg.index >= 0 && leg.index <= index);
  const byIndex = new Map();
  if (saved.filter(leg => leg.index < index).length < index) {
    for (const leg of legacyCompletedLegs(state, index)) byIndex.set(leg.index, leg);
  }
  for (const leg of saved) byIndex.set(leg.index, leg);
  if (!byIndex.has(index)) {
    const scores = list(state.gameScores);
    const winner = list(state.teamResults).length > index ? standings(scores) : "";
    byIndex.set(index, { index, scores, winner });
  }
  return [...byIndex.values()];
}

const resultOrder = (a, b) => a.at - b.at || a.matchId.localeCompare(b.matchId) || (a.leg ?? 0) - (b.leg ?? 0);

export function collectMatchAchievements(matches, idForName, unlock) {
  const fixtures = [];
  const encounters = [];
  for (const match of matches) {
    const state = match.state;
    if (!state || state.finishType === "CANCELLED" || !["LIVE", "FINISHED"].includes(match.status)) continue;
    const at = time(match.finished_at ?? match.updated_at);
    if (!Number.isFinite(at)) continue;
    const sides = wholeSides(match, idForName);
    const winner = finishedResult(match);
    const matchId = match.id;
    if (winner) fixtures.push({ sides, winner, at, matchId });
    if (match.mode === "TEAM") {
      for (const leg of teamLegs(state)) {
        const players = legSides(state, leg.index, idForName);
        const legAt = atOr(leg.finishedAt, at);
        if (["A", "B"].includes(leg.winner)) {
          encounters.push({ sides: players, winner: leg.winner, at: legAt, matchId, leg: leg.index });
          recordUpset(ratedUpsetAwards(leg.winner, state.teamOpeningKaiqiuRatings?.[leg.index]), legAt, matchId, unlock);
        }
        recordGames(leg.scores, players, legAt, matchId, unlock);
      }
    } else {
      if (winner) encounters.push({ sides, winner, at, matchId });
      if (match.mode === "SINGLE" && winner && winner !== "DRAW") {
        const evidence = ratedUpsetAwards(winner, state.openingKaiqiuRatings);
        const previous = state.achievementAwards?.UPSET;
        recordUpset(evidence ?? (previous && sides[winner === "A" ? 0 : 1].includes(previous) ? { UPSET: previous } : null),
          at, matchId, unlock);
      }
      recordGames(state.gameScores, sides, at, matchId, unlock);
    }
    const roster = new Set(sides.flat());
    if (match.mode === "TEAM") {
      for (const lineup of [list(state.teamParticipantsA), list(state.teamParticipantsB)]) {
        for (const id of lineup.flatMap(splitParticipants).map(idForName).filter(Boolean)) roster.add(id);
      }
    }
    for (const fault of list(state.serviceFaults)) {
      const player = idForName(fault?.player);
      if (player && roster.has(player)) {
        unlock(player, "SERVICE_FAULT", atOr(fault.at, at), matchId);
      }
    }
  }

  const streaks = new Map();
  for (const result of fixtures.sort(resultOrder)) {
    for (const [index, players] of result.sides.entries()) for (const player of players) {
      const outcome = result.winner === "DRAW" ? 0 : result.winner === (index === 0 ? "A" : "B") ? 1 : -1;
      const length = extend(streaks, player, outcome);
      if (length === 3) unlock(player, "THREE_WINS", result.at, result.matchId);
      if (length === -3) unlock(player, "THREE_LOSSES", result.at, result.matchId);
      if (length === -5) unlock(player, "FIVE_LOSSES", result.at, result.matchId);
    }
  }

  const rivals = new Map();
  for (const result of encounters.sort(resultOrder)) {
    for (const [index, players] of result.sides.entries()) for (const player of players) {
      if (!rivals.has(player)) rivals.set(player, new Map());
      const outcome = result.winner === "DRAW" ? 0 : result.winner === (index === 0 ? "A" : "B") ? 1 : -1;
      for (const rival of result.sides[opposite(index)]) {
        const length = extend(rivals.get(player), rival, outcome);
        if (length === 3) unlock(player, "RIVALRY_WINS", result.at, result.matchId);
        if (length === -3) unlock(player, "RIVALRY_LOSSES", result.at, result.matchId);
      }
    }
  }
}

function extend(streaks, key, outcome) {
  const previous = streaks.get(key) ?? 0;
  const next = Math.sign(previous) === outcome ? previous + outcome : outcome;
  streaks.set(key, next);
  return next;
}

function recordGames(scores, sides, fallback, matchId, unlock) {
  for (const score of list(scores)) {
    if (!score || Math.max(score.a, score.b) !== 11 || ![0, 1].includes(Math.min(score.a, score.b))) continue;
    const winner = gameWinner(score.a, score.b);
    if (!winner) continue;
    const at = atOr(score.finishedAt, fallback);
    const winningSide = winner === "A" ? 0 : 1;
    const shutout = Math.min(score.a, score.b) === 0;
    for (const player of sides[winningSide]) unlock(player, shutout ? "SHUTOUT_WIN" : "ELEVEN_ONE_WIN", at, matchId);
    for (const player of sides[opposite(winningSide)]) unlock(player, shutout ? "SHUTOUT_LOSS" : "ELEVEN_ONE_LOSS", at, matchId);
  }
}

function recordUpset(evidence, at, matchId, unlock) {
  for (const [code, player] of Object.entries(evidence ?? {})) unlock(player, code, at, matchId);
}
