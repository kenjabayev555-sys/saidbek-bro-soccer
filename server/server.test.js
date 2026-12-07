const test = require('node:test');
const assert = require('node:assert/strict');
const net = require('node:net');
const crypto = require('node:crypto');
const { createServer, rooms } = require('./server');
const { createMatchState, stepMatch, PITCH_HALF_X } = require('./physics');

function connectTestWs(port) {
  return new Promise((resolve, reject) => {
    const socket = net.createConnection({ port, host: '127.0.0.1' });
    const key = crypto.randomBytes(16).toString('base64');
    let upgraded = false;
    let buf = Buffer.alloc(0);
    const messages = [];
    const waiters = [];

    const client = {
      sendJson(obj) {
        const payload = Buffer.from(JSON.stringify(obj), 'utf8');
        const mask = crypto.randomBytes(4);
        const len = payload.length;
        let header;
        if (len < 126) {
          header = Buffer.alloc(6);
          header[0] = 0x81;
          header[1] = 0x80 | len;
          mask.copy(header, 2);
        } else {
          header = Buffer.alloc(8);
          header[0] = 0x81;
          header[1] = 0x80 | 126;
          header.writeUInt16BE(len, 2);
          mask.copy(header, 4);
        }
        const masked = Buffer.from(payload);
        for (let i = 0; i < masked.length; i++) masked[i] ^= mask[i & 3];
        socket.write(Buffer.concat([header, masked]));
      },
      nextMessage(predicate = () => true, timeoutMs = 2000) {
        const idx = messages.findIndex(predicate);
        if (idx !== -1) {
          return Promise.resolve(messages.splice(idx, 1)[0]);
        }
        return new Promise((res, rej) => {
          const timer = setTimeout(() => rej(new Error('Timeout waiting for WS message')), timeoutMs);
          waiters.push({ predicate, res, timer });
        });
      },
      close() {
        socket.end();
        socket.destroy();
      },
    };

    socket.on('connect', () => {
      socket.write(
        [
          'GET / HTTP/1.1',
          `Host: 127.0.0.1:${port}`,
          'Upgrade: websocket',
          'Connection: Upgrade',
          `Sec-WebSocket-Key: ${key}`,
          'Sec-WebSocket-Version: 13',
          '\r\n',
        ].join('\r\n')
      );
    });

    socket.on('data', (chunk) => {
      buf = Buffer.concat([buf, chunk]);
      if (!upgraded) {
        const end = buf.indexOf('\r\n\r\n');
        if (end === -1) return;
        upgraded = true;
        buf = buf.subarray(end + 4);
        resolve(client);
      }
      while (buf.length >= 2) {
        const opcode = buf[0] & 0x0f;
        let len = buf[1] & 0x7f;
        let offset = 2;
        if (len === 126) {
          if (buf.length < 4) return;
          len = buf.readUInt16BE(2);
          offset = 4;
        }
        if (buf.length < offset + len) return;
        const payload = buf.subarray(offset, offset + len);
        buf = buf.subarray(offset + len);
        if (opcode === 0x1) {
          const parsed = JSON.parse(payload.toString('utf8'));
          const wIdx = waiters.findIndex((w) => w.predicate(parsed));
          if (wIdx !== -1) {
            const [w] = waiters.splice(wIdx, 1);
            clearTimeout(w.timer);
            w.res(parsed);
          } else {
            messages.push(parsed);
          }
        }
      }
    });

    socket.on('error', reject);
  });
}

test('Authoritative physics validates goal detection on server', () => {
  const state = createMatchState();
  state.phase = 'playing';
  state.ball.x = PITCH_HALF_X + 0.5;
  state.ball.y = 0.8;
  state.ball.z = 0.0;
  const event = stepMatch(state, { 0: {}, 1: {} }, 1 / 30);
  assert.equal(event?.type, 'goal_scored');
  assert.equal(event?.team, 0);
  assert.equal(state.scoreHome, 1);
});

test('WebSocket room creation, 6-char code join, ready start, and sync', async () => {
  const server = createServer();
  await new Promise((res) => server.listen(0, '127.0.0.1', res));
  const { port } = server.address();

  const c1 = await connectTestWs(port);
  const c2 = await connectTestWs(port);

  try {
    c1.sendJson({ type: 'create_room', nickname: 'Saidbek' });
    const joined1 = await c1.nextMessage((m) => m.type === 'room_joined');
    assert.equal(joined1.roomCode.length, 6);
    assert.equal(joined1.team, 0);

    c2.sendJson({ type: 'join_room', roomCode: joined1.roomCode, nickname: 'Aziz' });
    const joined2 = await c2.nextMessage((m) => m.type === 'room_joined');
    assert.equal(joined2.roomCode, joined1.roomCode);
    assert.equal(joined2.team, 1);

    c1.sendJson({ type: 'set_ready', ready: true });
    c2.sendJson({ type: 'set_ready', ready: true });

    const started1 = await c1.nextMessage((m) => m.type === 'match_started');
    const started2 = await c2.nextMessage((m) => m.type === 'match_started');
    assert.equal(started1.roomCode, joined1.roomCode);
    assert.equal(started2.homeName, 'Saidbek');

    c1.sendJson({ type: 'player_input', moveX: 1, moveY: 0, sprint: true });
    const stateFrame = await c2.nextMessage((m) => m.type === 'match_state');
    assert.ok(Array.isArray(stateFrame.players));
    assert.equal(stateFrame.players.length, 8);
  } finally {
    c1.close();
    c2.close();
    for (const room of rooms.values()) {
      if (room.intervalId) clearInterval(room.intervalId);
      for (const s of room.slots) {
        if (s?.disconnectTimeout) clearTimeout(s.disconnectTimeout);
      }
    }
    rooms.clear();
    server.close();
  }
});
