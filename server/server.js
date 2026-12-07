const http = require('http');
const crypto = require('crypto');
const { attachWebSocketServer } = require('./wsServer');
const { createMatchState, stepMatch } = require('./physics');

const PORT = Number(process.env.PORT || 8080);
const TICK_RATE_HZ = 30;
const TICK_DT = 1 / TICK_RATE_HZ;
const RECONNECT_GRACE_MS = 25000;
const ROOM_CHARS = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';

const rooms = new Map();
const quickMatchQueue = [];

function generateRoomCode() {
  for (let attempt = 0; attempt < 20; attempt++) {
    let code = '';
    for (let i = 0; i < 6; i++) {
      code += ROOM_CHARS[crypto.randomInt(0, ROOM_CHARS.length)];
    }
    if (!rooms.has(code)) return code;
  }
  return crypto.randomBytes(3).toString('hex').toUpperCase();
}

function sanitizeNickname(raw) {
  const clean = String(raw || 'GuestPro')
    .replace(/[^a-zA-Z0-9_\- ]/g, '')
    .trim()
    .slice(0, 16);
  return clean.length > 0 ? clean : 'GuestPro';
}

function createRoom(code, isQuickMatch = false) {
  const room = {
    code,
    isQuickMatch,
    status: 'waiting', // waiting | playing | finished
    slots: [null, null], // { token, nickname, ready, ws, connected, disconnectTimeout, input }
    match: null,
    intervalId: null,
    createdAt: Date.now(),
  };
  rooms.set(code, room);
  return room;
}

function sendJson(ws, payload) {
  if (ws && ws.readyState === 1) {
    ws.send(JSON.stringify(payload));
  }
}

function broadcastRoom(room, payload) {
  for (const slot of room.slots) {
    if (slot && slot.connected && slot.ws) {
      sendJson(slot.ws, payload);
    }
  }
}

function serializeLobby(room) {
  return {
    type: 'room_lobby',
    roomCode: room.code,
    status: room.status,
    players: room.slots.map((s, idx) =>
      s
        ? {
            team: idx,
            nickname: s.nickname,
            ready: s.ready,
            connected: s.connected,
          }
        : null
    ),
  };
}

function serializeMatchSnapshot(room) {
  const m = room.match;
  return {
    type: 'match_state',
    roomCode: room.code,
    tick: m.tick,
    phase: m.phase,
    phaseTimer: Number(m.phaseTimer.toFixed(2)),
    timeRemaining: Number(m.timeRemaining.toFixed(1)),
    scoreHome: m.scoreHome,
    scoreAway: m.scoreAway,
    lastScorerTeam: m.lastScorerTeam,
    activePlayerIds: m.activePlayerIds,
    homeName: room.slots[0]?.nickname || 'HOME',
    awayName: room.slots[1]?.nickname || 'AWAY',
    ball: {
      x: Number(m.ball.x.toFixed(3)),
      y: Number(m.ball.y.toFixed(3)),
      z: Number(m.ball.z.toFixed(3)),
      vx: Number(m.ball.vx.toFixed(2)),
      vy: Number(m.ball.vy.toFixed(2)),
      vz: Number(m.ball.vz.toFixed(2)),
    },
    players: m.players.map((p) => ({
      id: p.id,
      team: p.team,
      x: Number(p.x.toFixed(3)),
      z: Number(p.z.toFixed(3)),
      vx: Number(p.vx.toFixed(2)),
      vz: Number(p.vz.toFixed(2)),
      yaw: Number(p.yaw.toFixed(3)),
      stamina: Number(p.stamina.toFixed(2)),
      kickTimer: Number(p.kickTimer.toFixed(2)),
    })),
  };
}

function startRoomMatch(room) {
  if (room.intervalId) clearInterval(room.intervalId);
  room.status = 'playing';
  room.match = createMatchState();
  broadcastRoom(room, {
    type: 'match_started',
    roomCode: room.code,
    homeName: room.slots[0]?.nickname || 'HOME',
    awayName: room.slots[1]?.nickname || 'AWAY',
  });

  room.intervalId = setInterval(() => {
    if (!rooms.has(room.code)) {
      clearInterval(room.intervalId);
      return;
    }
    const inputsByTeam = {
      0: room.slots[0]?.input || { moveX: 0, moveY: 0, sprint: false },
      1: room.slots[1]?.input || { moveX: 0, moveY: 0, sprint: false },
    };
    const event = stepMatch(room.match, inputsByTeam, TICK_DT);
    broadcastRoom(room, serializeMatchSnapshot(room));

    if (event) {
      broadcastRoom(room, event);
      if (event.type === 'match_over') {
        room.status = 'finished';
        clearInterval(room.intervalId);
        room.intervalId = null;
      }
    }
  }, Math.round(1000 / TICK_RATE_HZ));
}

function destroyRoom(room) {
  if (room.intervalId) {
    clearInterval(room.intervalId);
    room.intervalId = null;
  }
  for (const slot of room.slots) {
    if (slot && slot.disconnectTimeout) {
      clearTimeout(slot.disconnectTimeout);
    }
  }
  rooms.delete(room.code);
}

function removeFromQueue(ws) {
  const idx = quickMatchQueue.findIndex((item) => item.ws === ws);
  if (idx !== -1) quickMatchQueue.splice(idx, 1);
}

function attachClientToSlot(ws, room, teamIndex, nickname, existingToken = null) {
  const token = existingToken || crypto.randomBytes(12).toString('hex');
  if (room.slots[teamIndex]?.disconnectTimeout) {
    clearTimeout(room.slots[teamIndex].disconnectTimeout);
  }
  room.slots[teamIndex] = {
    token,
    nickname,
    ready: room.slots[teamIndex]?.ready || false,
    ws,
    connected: true,
    disconnectTimeout: null,
    input: { moveX: 0, moveY: 0, sprint: false, passPressed: false, shootPressed: false, switchPressed: false },
  };
  ws.roomCode = room.code;
  ws.teamIndex = teamIndex;
  ws.playerToken = token;

  sendJson(ws, {
    type: 'room_joined',
    roomCode: room.code,
    team: teamIndex,
    playerToken: token,
    nickname,
  });
  broadcastRoom(room, serializeLobby(room));
}

function handleDisconnect(ws) {
  removeFromQueue(ws);
  if (!ws.roomCode) return;
  const room = rooms.get(ws.roomCode);
  if (!room) return;
  const slot = room.slots[ws.teamIndex];
  if (!slot || slot.ws !== ws) return;

  slot.connected = false;
  slot.ws = null;

  broadcastRoom(room, {
    type: 'opponent_status',
    team: ws.teamIndex,
    connected: false,
    message: `${slot.nickname} disconnected. Waiting 25s for reconnection...`,
  });
  broadcastRoom(room, serializeLobby(room));

  slot.disconnectTimeout = setTimeout(() => {
    if (!rooms.has(room.code)) return;
    if (room.status === 'playing') {
      const winnerTeam = ws.teamIndex === 0 ? 1 : 0;
      room.status = 'finished';
      if (room.intervalId) {
        clearInterval(room.intervalId);
        room.intervalId = null;
      }
      broadcastRoom(room, {
        type: 'match_forfeit',
        winnerTeam,
        reason: `${slot.nickname} did not reconnect in time.`,
      });
    } else {
      room.slots[ws.teamIndex] = null;
      if (!room.slots[0] && !room.slots[1]) {
        destroyRoom(room);
      } else {
        broadcastRoom(room, serializeLobby(room));
      }
    }
  }, RECONNECT_GRACE_MS);
}

function handleMessage(ws, raw) {
  let msg;
  try {
    msg = JSON.parse(raw);
  } catch (_) {
    sendJson(ws, { type: 'error', code: 'BAD_JSON', message: 'Invalid message format.' });
    return;
  }

  switch (msg.type) {
    case 'create_room': {
      handleLeaveRoom(ws);
      const nickname = sanitizeNickname(msg.nickname);
      const code = generateRoomCode();
      const room = createRoom(code, false);
      attachClientToSlot(ws, room, 0, nickname);
      break;
    }

    case 'join_room': {
      handleLeaveRoom(ws);
      const code = String(msg.roomCode || '').trim().toUpperCase();
      const nickname = sanitizeNickname(msg.nickname);
      const room = rooms.get(code);
      if (!room) {
        sendJson(ws, { type: 'error', code: 'ROOM_NOT_FOUND', message: `Room "${code}" was not found.` });
        return;
      }
      if (room.status !== 'waiting') {
        sendJson(ws, { type: 'error', code: 'MATCH_IN_PROGRESS', message: 'This match has already started.' });
        return;
      }
      const openIndex = room.slots[0] === null ? 0 : room.slots[1] === null ? 1 : -1;
      if (openIndex === -1) {
        sendJson(ws, { type: 'error', code: 'ROOM_FULL', message: 'Room is already full (2/2 players).' });
        return;
      }
      attachClientToSlot(ws, room, openIndex, nickname);
      break;
    }

    case 'quick_match': {
      handleLeaveRoom(ws);
      const nickname = sanitizeNickname(msg.nickname);
      // Pair with waiting opponent if still open
      while (quickMatchQueue.length > 0) {
        const waiting = quickMatchQueue.shift();
        if (waiting.ws.readyState === 1 && !waiting.ws.roomCode) {
          const code = generateRoomCode();
          const room = createRoom(code, true);
          attachClientToSlot(waiting.ws, room, 0, waiting.nickname);
          attachClientToSlot(ws, room, 1, nickname);
          return;
        }
      }
      quickMatchQueue.push({ ws, nickname });
      sendJson(ws, { type: 'queue_waiting', message: 'Searching for an online opponent...' });
      break;
    }

    case 'cancel_quick_match': {
      removeFromQueue(ws);
      sendJson(ws, { type: 'queue_cancelled' });
      break;
    }

    case 'set_ready': {
      const room = rooms.get(ws.roomCode);
      if (!room || room.status !== 'waiting') return;
      const slot = room.slots[ws.teamIndex];
      if (!slot) return;
      slot.ready = Boolean(msg.ready);
      broadcastRoom(room, serializeLobby(room));
      if (room.slots[0]?.ready && room.slots[1]?.ready && room.slots[0].connected && room.slots[1].connected) {
        startRoomMatch(room);
      }
      break;
    }

    case 'player_input': {
      const room = rooms.get(ws.roomCode);
      if (!room || room.status !== 'playing') return;
      const slot = room.slots[ws.teamIndex];
      if (!slot) return;
      // Validate and sanitize inputs strictly on server
      const mx = Number(msg.moveX);
      const my = Number(msg.moveY);
      slot.input.moveX = Number.isFinite(mx) ? Math.max(-1, Math.min(1, mx)) : 0;
      slot.input.moveY = Number.isFinite(my) ? Math.max(-1, Math.min(1, my)) : 0;
      slot.input.sprint = Boolean(msg.sprint);
      if (msg.pass) slot.input.passPressed = true;
      if (msg.shoot) slot.input.shootPressed = true;
      if (msg.switchPlayer) slot.input.switchPressed = true;
      break;
    }

    case 'reconnect': {
      const code = String(msg.roomCode || '').trim().toUpperCase();
      const token = String(msg.playerToken || '');
      const room = rooms.get(code);
      if (!room) {
        sendJson(ws, { type: 'error', code: 'ROOM_EXPIRED', message: 'Match room is no longer active.' });
        return;
      }
      const idx = room.slots.findIndex((s) => s && s.token === token);
      if (idx === -1) {
        sendJson(ws, { type: 'error', code: 'RECONNECT_DENIED', message: 'Invalid session token for room.' });
        return;
      }
      attachClientToSlot(ws, room, idx, room.slots[idx].nickname, token);
      broadcastRoom(room, {
        type: 'opponent_status',
        team: idx,
        connected: true,
        message: `${room.slots[idx].nickname} reconnected!`,
      });
      if (room.status === 'playing' && room.match) {
        sendJson(ws, {
          type: 'match_started',
          roomCode: room.code,
          homeName: room.slots[0]?.nickname || 'HOME',
          awayName: room.slots[1]?.nickname || 'AWAY',
        });
        sendJson(ws, serializeMatchSnapshot(room));
      }
      break;
    }

    case 'leave_room': {
      handleLeaveRoom(ws);
      break;
    }

    case 'ping': {
      sendJson(ws, { type: 'pong', ts: Date.now() });
      break;
    }

    default:
      sendJson(ws, { type: 'error', code: 'UNKNOWN_TYPE', message: `Unsupported command: ${msg.type}` });
  }
}

function handleLeaveRoom(ws) {
  removeFromQueue(ws);
  if (!ws.roomCode) return;
  const room = rooms.get(ws.roomCode);
  const team = ws.teamIndex;
  ws.roomCode = null;
  ws.teamIndex = null;
  if (!room) return;
  const slot = room.slots[team];
  if (slot && slot.disconnectTimeout) clearTimeout(slot.disconnectTimeout);

  if (room.status === 'playing') {
    const winnerTeam = team === 0 ? 1 : 0;
    room.status = 'finished';
    if (room.intervalId) {
      clearInterval(room.intervalId);
      room.intervalId = null;
    }
    broadcastRoom(room, {
      type: 'match_forfeit',
      winnerTeam,
      reason: `${slot?.nickname || 'Opponent'} left the match.`,
    });
    destroyRoom(room);
  } else {
    room.slots[team] = null;
    if (!room.slots[0] && !room.slots[1]) {
      destroyRoom(room);
    } else {
      broadcastRoom(room, serializeLobby(room));
    }
  }
}

function createServer() {
  const httpServer = http.createServer((req, res) => {
    if (req.url === '/health') {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(
        JSON.stringify({
          status: 'ok',
          game: 'SAIDBEK BRO SOCCER',
          activeRooms: rooms.size,
          queuedPlayers: quickMatchQueue.length,
        })
      );
      return;
    }
    res.writeHead(200, { 'Content-Type': 'text/plain' });
    res.end('SAIDBEK BRO SOCCER Authoritative WebSocket Server');
  });

  attachWebSocketServer(httpServer, (ws) => {
    ws.on('message', (data) => handleMessage(ws, data));
    ws.on('close', () => handleDisconnect(ws));
  });

  return httpServer;
}

if (require.main === module) {
  const server = createServer();
  server.listen(PORT, () => {
    console.log(`SAIDBEK BRO SOCCER WebSocket server listening on port ${PORT}`);
  });
}

module.exports = { createServer, rooms };
