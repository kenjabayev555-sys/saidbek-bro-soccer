// Authoritative football match simulation shared by server rooms.
// Coordinates:
//   X: [-45, +45] (pitch length; Home defends -45, Away defends +45)
//   Y: [0, ...]   (height above turf)
//   Z: [-28, +28] (pitch width)

const PITCH_HALF_X = 45.0;
const PITCH_HALF_Z = 28.0;
const GOAL_HALF_Z = 4.6;
const GOAL_HEIGHT = 2.8;
const GOAL_DEPTH = 2.4;
const BALL_RADIUS = 0.45;
const PLAYER_RADIUS = 0.72;

const MATCH_DURATION_SEC = 120;
const CELEBRATION_DURATION_SEC = 3.0;
const COUNTDOWN_DURATION_SEC = 2.5;

function clamp(v, min, max) {
  return Math.max(min, Math.min(max, v));
}

function createInitialPlayers() {
  return [
    // Home team (0..3), attacking +X
    { id: 0, team: 0, role: 'ST', number: 9, x: -7.5, z: 0.0, vx: 0, vz: 0, yaw: 0, stamina: 1.0, kickTimer: 0 },
    { id: 1, team: 0, role: 'MF', number: 10, x: -16.5, z: -10.5, vx: 0, vz: 0, yaw: 0, stamina: 1.0, kickTimer: 0 },
    { id: 2, team: 0, role: 'DF', number: 4, x: -25.0, z: 9.5, vx: 0, vz: 0, yaw: 0, stamina: 1.0, kickTimer: 0 },
    { id: 3, team: 0, role: 'GK', number: 1, x: -42.5, z: 0.0, vx: 0, vz: 0, yaw: 0, stamina: 1.0, kickTimer: 0 },
    // Away team (4..7), attacking -X
    { id: 4, team: 1, role: 'ST', number: 9, x: 7.5, z: 0.0, vx: 0, vz: 0, yaw: Math.PI, stamina: 1.0, kickTimer: 0 },
    { id: 5, team: 1, role: 'MF', number: 10, x: 16.5, z: 10.5, vx: 0, vz: 0, yaw: Math.PI, stamina: 1.0, kickTimer: 0 },
    { id: 6, team: 1, role: 'DF', number: 4, x: 25.0, z: -9.5, vx: 0, vz: 0, yaw: Math.PI, stamina: 1.0, kickTimer: 0 },
    { id: 7, team: 1, role: 'GK', number: 1, x: 42.5, z: 0.0, vx: 0, vz: 0, yaw: Math.PI, stamina: 1.0, kickTimer: 0 },
  ];
}

function createMatchState() {
  return {
    phase: 'countdown', // countdown | playing | goal | finished
    phaseTimer: COUNTDOWN_DURATION_SEC,
    timeRemaining: MATCH_DURATION_SEC,
    scoreHome: 0,
    scoreAway: 0,
    lastScorerTeam: -1,
    activePlayerIds: [0, 4],
    ball: { x: 0, y: BALL_RADIUS, z: 0, vx: 0, vy: 0, vz: 0, lastTouchTeam: -1 },
    players: createInitialPlayers(),
    tick: 0,
  };
}

function resetPositionsForKickoff(state) {
  const fresh = createInitialPlayers();
  for (let i = 0; i < state.players.length; i++) {
    state.players[i].x = fresh[i].x;
    state.players[i].z = fresh[i].z;
    state.players[i].vx = 0;
    state.players[i].vz = 0;
    state.players[i].yaw = fresh[i].yaw;
    state.players[i].kickTimer = 0;
  }
  state.activePlayerIds = [0, 4];
  state.ball = { x: 0, y: BALL_RADIUS, z: 0, vx: 0, vy: 0, vz: 0, lastTouchTeam: -1 };
}

function findClosestTeammate(state, team, excludeId, refX, refZ) {
  let bestId = excludeId;
  let bestDist = Infinity;
  const start = team === 0 ? 0 : 4;
  const end = start + 3; // outfielders preferred
  for (let i = start; i < end; i++) {
    if (i === excludeId) continue;
    const p = state.players[i];
    const d = Math.hypot(p.x - refX, p.z - refZ);
    if (d < bestDist) {
      bestDist = d;
      bestId = i;
    }
  }
  return bestId;
}

function stepMatch(state, inputsByTeam, dt) {
  state.tick += 1;

  if (state.phase === 'finished') {
    return null;
  }

  if (state.phase === 'countdown') {
    state.phaseTimer -= dt;
    if (state.phaseTimer <= 0) {
      state.phase = 'playing';
      state.phaseTimer = 0;
    }
    return null;
  }

  if (state.phase === 'goal') {
    state.phaseTimer -= dt;
    stepBallPhysics(state, dt, true);
    if (state.phaseTimer <= 0) {
      resetPositionsForKickoff(state);
      state.phase = 'playing';
      state.phaseTimer = 0;
    }
    return null;
  }

  // Playing phase
  state.timeRemaining = Math.max(0, state.timeRemaining - dt);
  if (state.timeRemaining <= 0) {
    state.phase = 'finished';
    return { type: 'match_over', scoreHome: state.scoreHome, scoreAway: state.scoreAway };
  }

  // Handle player switching & actions
  for (const team of [0, 1]) {
    const input = inputsByTeam[team] || { moveX: 0, moveY: 0, sprint: false };
    if (input.switchPressed) {
      state.activePlayerIds[team] = findClosestTeammate(
        state,
        team,
        state.activePlayerIds[team],
        state.ball.x,
        state.ball.z
      );
      input.switchPressed = false;
    }
  }

  // Move all 8 players
  for (let i = 0; i < state.players.length; i++) {
    const p = state.players[i];
    if (p.kickTimer > 0) p.kickTimer = Math.max(0, p.kickTimer - dt);

    const isControlled = state.activePlayerIds[p.team] === p.id;
    let dirX = 0;
    let dirZ = 0;
    let sprint = false;

    if (isControlled) {
      const input = inputsByTeam[p.team] || { moveX: 0, moveY: 0, sprint: false };
      dirX = clamp(Number(input.moveX) || 0, -1, 1);
      dirZ = clamp(Number(input.moveY) || 0, -1, 1);
      const mag = Math.hypot(dirX, dirZ);
      if (mag > 1) {
        dirX /= mag;
        dirZ /= mag;
      }
      sprint = Boolean(input.sprint) && p.stamina > 0.08 && mag > 0.1;
    } else {
      const ai = computeTeammateAi(state, p);
      dirX = ai.dirX;
      dirZ = ai.dirZ;
      sprint = ai.sprint;
    }

    if (sprint) {
      p.stamina = Math.max(0, p.stamina - 0.35 * dt);
    } else {
      p.stamina = Math.min(1.0, p.stamina + 0.22 * dt);
    }

    const baseSpeed = p.role === 'GK' ? 9.5 : 11.2;
    const speed = sprint ? baseSpeed * 1.42 : baseSpeed;
    const targetVx = dirX * speed;
    const targetVz = dirZ * speed;
    const accel = 11.0 * dt;
    p.vx += (targetVx - p.vx) * Math.min(1, accel);
    p.vz += (targetVz - p.vz) * Math.min(1, accel);

    p.x = clamp(p.x + p.vx * dt, -PITCH_HALF_X - 1.5, PITCH_HALF_X + 1.5);
    p.z = clamp(p.z + p.vz * dt, -PITCH_HALF_Z - 1.5, PITCH_HALF_Z + 1.5);

    if (Math.hypot(p.vx, p.vz) > 0.6) {
      p.yaw = Math.atan2(p.vx, p.vz);
    }

    // Dribble contact with ball
    const dx = state.ball.x - p.x;
    const dz = state.ball.z - p.z;
    const dist = Math.hypot(dx, dz);
    const minDist = PLAYER_RADIUS + BALL_RADIUS;
    if (dist < minDist && state.ball.y < 1.8) {
      const nx = dist > 0.001 ? dx / dist : Math.sin(p.yaw);
      const nz = dist > 0.001 ? dz / dist : Math.cos(p.yaw);
      state.ball.x = p.x + nx * (minDist + 0.04);
      state.ball.z = p.z + nz * (minDist + 0.04);
      state.ball.vx = p.vx * 1.15 + nx * 3.8;
      state.ball.vz = p.vz * 1.15 + nz * 3.8;
      state.ball.lastTouchTeam = p.team;
    }

    // Pass / Shoot for controlled players
    if (isControlled) {
      const input = inputsByTeam[p.team] || {};
      const reach = Math.hypot(state.ball.x - p.x, state.ball.z - p.z);
      if (reach < 2.35 && state.ball.y < 2.0) {
        if (input.shootPressed) {
          performShot(state, p);
          input.shootPressed = false;
        } else if (input.passPressed) {
          performPass(state, p);
          input.passPressed = false;
        }
      } else {
        input.shootPressed = false;
        input.passPressed = false;
      }
    }
  }

  // Player-to-player separation
  for (let i = 0; i < state.players.length; i++) {
    for (let j = i + 1; j < state.players.length; j++) {
      const a = state.players[i];
      const b = state.players[j];
      const dx = b.x - a.x;
      const dz = b.z - a.z;
      const d = Math.hypot(dx, dz);
      const minSep = PLAYER_RADIUS * 2.0;
      if (d > 0.001 && d < minSep) {
        const push = (minSep - d) * 0.5;
        const nx = dx / d;
        const nz = dz / d;
        a.x -= nx * push;
        a.z -= nz * push;
        b.x += nx * push;
        b.z += nz * push;
      }
    }
  }

  const goalEvent = stepBallPhysics(state, dt, false);
  if (goalEvent) {
    return goalEvent;
  }
  return null;
}

function computeTeammateAi(state, p) {
  const attackDir = p.team === 0 ? 1 : -1;
  const ball = state.ball;

  if (p.role === 'GK') {
    const homeX = p.team === 0 ? -42.2 : 42.2;
    const targetZ = clamp(ball.z * 0.65, -GOAL_HALF_Z + 0.6, GOAL_HALF_Z - 0.6);
    const dx = homeX - p.x;
    const dz = targetZ - p.z;
    const dist = Math.hypot(dx, dz);
    if (dist < 0.25) return { dirX: 0, dirZ: 0, sprint: false };
    return { dirX: dx / dist, dirZ: dz / dist, sprint: Math.abs(dz) > 1.5 };
  }

  let anchorX = 0;
  let anchorZ = 0;
  if (p.role === 'ST') {
    anchorX = clamp(ball.x + attackDir * 10.0, -30, 38 * attackDir);
    anchorZ = clamp(-ball.z * 0.45, -14, 14);
  } else if (p.role === 'MF') {
    anchorX = clamp(ball.x - attackDir * 7.0, -34, 34);
    anchorZ = clamp(ball.z > 0 ? -10 : 10, -18, 18);
  } else {
    anchorX = clamp(ball.x * 0.45 - attackDir * 22.0, -36, 36);
    anchorZ = clamp(ball.z * 0.5, -12, 12);
  }

  const dx = anchorX - p.x;
  const dz = anchorZ - p.z;
  const dist = Math.hypot(dx, dz);
  if (dist < 1.2) return { dirX: 0, dirZ: 0, sprint: false };
  return { dirX: dx / dist, dirZ: dz / dist, sprint: dist > 12.0 };
}

function performPass(state, p) {
  p.kickTimer = 0.28;
  const start = p.team === 0 ? 0 : 4;
  let target = null;
  let bestScore = -Infinity;

  for (let i = start; i < start + 3; i++) {
    const mate = state.players[i];
    if (mate.id === p.id) continue;
    const dx = mate.x - p.x;
    const dz = mate.z - p.z;
    const dist = Math.hypot(dx, dz);
    if (dist < 1.0) continue;
    const forwardAlign = (dx / dist) * Math.sin(p.yaw) + (dz / dist) * Math.cos(p.yaw);
    const score = forwardAlign * 2.0 - dist * 0.025;
    if (score > bestScore) {
      bestScore = score;
      target = mate;
    }
  }

  if (target) {
    const dx = target.x + target.vx * 0.25 - state.ball.x;
    const dz = target.z + target.vz * 0.25 - state.ball.z;
    const dist = Math.max(0.1, Math.hypot(dx, dz));
    const power = clamp(14.5 + dist * 0.38, 15.0, 24.5);
    state.ball.vx = (dx / dist) * power;
    state.ball.vz = (dz / dist) * power;
    state.ball.vy = 2.6;
    state.ball.lastTouchTeam = p.team;
    state.activePlayerIds[p.team] = target.id;
  } else {
    state.ball.vx = Math.sin(p.yaw) * 18.0;
    state.ball.vz = Math.cos(p.yaw) * 18.0;
    state.ball.vy = 2.4;
    state.ball.lastTouchTeam = p.team;
  }
}

function performShot(state, p) {
  p.kickTimer = 0.35;
  const goalX = p.team === 0 ? PITCH_HALF_X : -PITCH_HALF_X;
  const aimZ = clamp(Math.cos(p.yaw) * 3.2, -GOAL_HALF_Z + 0.7, GOAL_HALF_Z - 0.7);
  const dx = goalX - state.ball.x;
  const dz = aimZ - state.ball.z;
  const dist = Math.max(0.1, Math.hypot(dx, dz));
  const power = 29.5;
  state.ball.vx = (dx / dist) * power;
  state.ball.vz = (dz / dist) * power;
  state.ball.vy = 5.4;
  state.ball.lastTouchTeam = p.team;
}

function stepBallPhysics(state, dt, inGoalNetOnly) {
  const b = state.ball;
  b.vy += -22.0 * dt;
  b.x += b.vx * dt;
  b.y += b.vy * dt;
  b.z += b.vz * dt;

  if (b.y < BALL_RADIUS) {
    b.y = BALL_RADIUS;
    if (b.vy < -1.5) {
      b.vy = -b.vy * 0.58;
    } else {
      b.vy = 0;
    }
    const groundDamp = Math.exp(-1.15 * dt);
    b.vx *= groundDamp;
    b.vz *= groundDamp;
  } else {
    const airDamp = Math.exp(-0.22 * dt);
    b.vx *= airDamp;
    b.vz *= airDamp;
  }

  // Sideline bounce (keep fast arcade flow without dead throw-ins)
  if (b.z > PITCH_HALF_Z - BALL_RADIUS) {
    b.z = PITCH_HALF_Z - BALL_RADIUS;
    b.vz = -Math.abs(b.vz) * 0.72;
  } else if (b.z < -PITCH_HALF_Z + BALL_RADIUS) {
    b.z = -PITCH_HALF_Z + BALL_RADIUS;
    b.vz = Math.abs(b.vz) * 0.72;
  }

  if (inGoalNetOnly) {
    b.x = clamp(b.x, -(PITCH_HALF_X + GOAL_DEPTH - BALL_RADIUS), PITCH_HALF_X + GOAL_DEPTH - BALL_RADIUS);
    b.z = clamp(b.z, -(GOAL_HALF_Z - BALL_RADIUS), GOAL_HALF_Z - BALL_RADIUS);
    return null;
  }

  // Authoritative Goal Detection
  const inGoalMouthZ = Math.abs(b.z) < GOAL_HALF_Z - BALL_RADIUS * 0.3;
  const underCrossbar = b.y < GOAL_HEIGHT;

  if (b.x > PITCH_HALF_X + BALL_RADIUS && inGoalMouthZ && underCrossbar) {
    state.scoreHome += 1;
    state.lastScorerTeam = 0;
    state.phase = 'goal';
    state.phaseTimer = CELEBRATION_DURATION_SEC;
    return { type: 'goal_scored', team: 0, scoreHome: state.scoreHome, scoreAway: state.scoreAway };
  }

  if (b.x < -PITCH_HALF_X - BALL_RADIUS && inGoalMouthZ && underCrossbar) {
    state.scoreAway += 1;
    state.lastScorerTeam = 1;
    state.phase = 'goal';
    state.phaseTimer = CELEBRATION_DURATION_SEC;
    return { type: 'goal_scored', team: 1, scoreHome: state.scoreHome, scoreAway: state.scoreAway };
  }

  // Endline rebound outside goal mouth
  if (b.x > PITCH_HALF_X - BALL_RADIUS && (!inGoalMouthZ || !underCrossbar)) {
    b.x = PITCH_HALF_X - BALL_RADIUS;
    b.vx = -Math.abs(b.vx) * 0.72;
  } else if (b.x < -PITCH_HALF_X + BALL_RADIUS && (!inGoalMouthZ || !underCrossbar)) {
    b.x = -PITCH_HALF_X + BALL_RADIUS;
    b.vx = Math.abs(b.vx) * 0.72;
  }

  return null;
}

module.exports = {
  PITCH_HALF_X,
  PITCH_HALF_Z,
  GOAL_HALF_Z,
  GOAL_HEIGHT,
  MATCH_DURATION_SEC,
  createMatchState,
  stepMatch,
  resetPositionsForKickoff,
};
