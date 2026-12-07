// Zero-dependency RFC-6455 WebSocket server built on Node.js http & crypto
// Fully compatible with OkHttp WebSocket (Android) and standard browser WebSockets.

const crypto = require('crypto');
const EventEmitter = require('events');

const WS_MAGIC_GUID = '258EAFA5-E914-47DA-95CA-C5AB0DC85B11';

class WebSocketClient extends EventEmitter {
  constructor(socket) {
    super();
    this.socket = socket;
    this.readyState = 1; // 1 = OPEN, 3 = CLOSED
    this.buffer = Buffer.alloc(0);
    this.fragmentedOpcode = null;
    this.fragmentChunks = [];

    socket.on('data', (chunk) => this._onData(chunk));
    socket.on('close', () => {
      if (this.readyState !== 3) {
        this.readyState = 3;
        this.emit('close');
      }
    });
    socket.on('error', (err) => {
      this.emit('error', err);
      this.close();
    });
  }

  send(data) {
    if (this.readyState !== 1) return;
    const payload = Buffer.isBuffer(data) ? data : Buffer.from(String(data), 'utf8');
    const frame = encodeFrame(0x1, payload);
    try {
      this.socket.write(frame);
    } catch (_) {
      this.close();
    }
  }

  ping() {
    if (this.readyState !== 1) return;
    try {
      this.socket.write(encodeFrame(0x9, Buffer.alloc(0)));
    } catch (_) {
      this.close();
    }
  }

  close(code = 1000, reason = '') {
    if (this.readyState === 3) return;
    this.readyState = 3;
    try {
      const reasonBuf = Buffer.from(reason, 'utf8');
      const payload = Buffer.alloc(2 + reasonBuf.length);
      payload.writeUInt16BE(code, 0);
      reasonBuf.copy(payload, 2);
      this.socket.end(encodeFrame(0x8, payload));
    } catch (_) {
      this.socket.destroy();
    }
    this.emit('close');
  }

  _onData(chunk) {
    this.buffer = Buffer.concat([this.buffer, chunk]);
    while (this.buffer.length >= 2) {
      const firstByte = this.buffer[0];
      const secondByte = this.buffer[1];
      const fin = (firstByte & 0x80) !== 0;
      const opcode = firstByte & 0x0f;
      const masked = (secondByte & 0x80) !== 0;
      let payloadLen = secondByte & 0x7f;
      let offset = 2;

      if (payloadLen === 126) {
        if (this.buffer.length < 4) return;
        payloadLen = this.buffer.readUInt16BE(2);
        offset = 4;
      } else if (payloadLen === 127) {
        if (this.buffer.length < 10) return;
        const bigLen = this.buffer.readBigUInt64BE(2);
        if (bigLen > 1048576n) {
          this.close(1009, 'Payload too large');
          return;
        }
        payloadLen = Number(bigLen);
        offset = 10;
      }

      if (payloadLen > 1048576) {
        this.close(1009, 'Payload too large');
        return;
      }

      const maskLen = masked ? 4 : 0;
      if (this.buffer.length < offset + maskLen + payloadLen) return;

      let maskKey = null;
      if (masked) {
        maskKey = this.buffer.subarray(offset, offset + 4);
        offset += 4;
      }

      const payload = Buffer.from(this.buffer.subarray(offset, offset + payloadLen));
      this.buffer = this.buffer.subarray(offset + payloadLen);

      if (masked && maskKey) {
        for (let i = 0; i < payload.length; i++) {
          payload[i] ^= maskKey[i & 3];
        }
      }

      if (opcode === 0x8) {
        this.close(1000, 'Client closed');
        return;
      }
      if (opcode === 0x9) {
        if (this.readyState === 1) {
          this.socket.write(encodeFrame(0xA, payload));
        }
        continue;
      }
      if (opcode === 0xA) {
        this.emit('pong');
        continue;
      }

      if (opcode === 0x1 || opcode === 0x2) {
        if (fin) {
          this.emit('message', payload.toString('utf8'));
        } else {
          this.fragmentedOpcode = opcode;
          this.fragmentChunks = [payload];
        }
      } else if (opcode === 0x0 && this.fragmentedOpcode !== null) {
        this.fragmentChunks.push(payload);
        if (fin) {
          const full = Buffer.concat(this.fragmentChunks);
          this.fragmentedOpcode = null;
          this.fragmentChunks = [];
          this.emit('message', full.toString('utf8'));
        }
      }
    }
  }
}

function encodeFrame(opcode, payload) {
  const len = payload.length;
  let header;
  if (len < 126) {
    header = Buffer.alloc(2);
    header[0] = 0x80 | opcode;
    header[1] = len;
  } else if (len < 65536) {
    header = Buffer.alloc(4);
    header[0] = 0x80 | opcode;
    header[1] = 126;
    header.writeUInt16BE(len, 2);
  } else {
    header = Buffer.alloc(10);
    header[0] = 0x80 | opcode;
    header[1] = 127;
    header.writeBigUInt64BE(BigInt(len), 2);
  }
  return Buffer.concat([header, payload]);
}

function attachWebSocketServer(httpServer, onConnection) {
  httpServer.on('upgrade', (req, socket) => {
    const key = req.headers['sec-websocket-key'];
    if (!key) {
      socket.write('HTTP/1.1 400 Bad Request\r\n\r\n');
      socket.destroy();
      return;
    }
    const acceptKey = crypto
      .createHash('sha1')
      .update(key + WS_MAGIC_GUID)
      .digest('base64');

    const headers = [
      'HTTP/1.1 101 Switching Protocols',
      'Upgrade: websocket',
      'Connection: Upgrade',
      `Sec-WebSocket-Accept: ${acceptKey}`,
      '\r\n',
    ];
    socket.write(headers.join('\r\n'));
    socket.setNoDelay(true);

    const client = new WebSocketClient(socket);
    onConnection(client, req);
  });
}

module.exports = { attachWebSocketServer, WebSocketClient, encodeFrame };
