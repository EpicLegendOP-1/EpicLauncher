/*
 * The last way to a friend, when the two PCs can't reach each other: through our own server (api/launcher/relay.js in the
 * EpicStudios repo). Slower than a direct connection, and how much may go through it is limited.
 *
 * It offers the same channels as WebRTC does, so friends-page.js treats both alike. The server ends every connection after
 * 5 minutes. So each piece has a number and is kept until the friend has it, and every few minutes both open a new
 * connection, say what they have got, and go on there; Minecraft doesn't notice. Everything is encrypted with a key that
 * only the two launchers know.
 */
const crypto = require('crypto');

const RENEW_MS = 200000, QUIET_MS = 15000, PING_MS = 5000, LOST_MS = 30000, ACK_MS = 50, ACK_BYTES = 64 * 1024;
const OPEN = 1, DATA = 2, CLOSE = 3, MOVE = 4, BYE = 5; // what is in a piece
const PIECE = 0, ACK = 1, HELLO = 2, PING = 3, PONG = 4; // what is in a message
const FULL = 4003, BAD = 4000;

class Channel {
  constructor(tunnel, id) { Object.assign(this, { tunnel, id, readyState: 'open', bufferedAmountLowThreshold: 0, onopen: null, onclose: null, onmessage: null, onbufferedamountlow: null }); }
  /** All channels share the way, so they share what waits on it. */
  get bufferedAmount() { return this.tunnel.behind; }
  send(b) { if (this.readyState === 'open') this.tunnel.piece(DATA, this.id, b); }
  close() {
    if (this.readyState !== 'open') return;
    this.tunnel.piece(CLOSE, this.id);
    this.end();
  }
  end() {
    this.readyState = 'closed';
    this.tunnel.channels.delete(this.id);
    if (this.onclose) this.onclose();
  }
}

class Tunnel {
  /** key: 32 bytes that only the two launchers know. on: { ready(), ping(ms), channel(ch), closed(why) } */
  constructor({ url, ticket, key, guest, on, renew = RENEW_MS }) {
    Object.assign(this, { url, ticket, key: Buffer.from(key), guest, on, renew });
    this.active = null; // the connection in use
    this.next = null; // the one that is being made
    this.out = []; // pieces the friend hasn't confirmed: { n, b }
    this.sent = 0; this.got = 0; this.behind = 0; this.unconfirmed = 0;
    this.channels = new Map();
    this.nextId = 1;
    this.ended = false;
    this.lostAt = Date.now();
    this.heard = 0;
    this.beat = setInterval(() => this.look(), 1000);
    this.pinged = 0;
    this.dial();
  }

  // ---- connections
  dial() {
    if (this.ended || this.next) return;
    const ws = this.next = new WebSocket(this.url);
    ws.binaryType = 'arraybuffer';
    ws.onopen = () => ws.send(this.ticket);
    ws.onmessage = ({ data }) => {
      if (typeof data !== 'string') return this.message(ws, Buffer.from(data));
      if (data !== 'ready') return;
      const b = Buffer.alloc(5);
      b[0] = HELLO;
      b.writeUInt32BE(this.got, 1);
      ws.send(b);
    };
    ws.onclose = ({ code }) => {
      if (this.ended) return;
      if (code === FULL) return this.close('full');
      if (code === BAD) return this.close('refused');
      if (ws === this.next) { this.next = null; setTimeout(() => this.dial(), 300 + Math.random() * 700); }
      if (ws === this.active) { this.active = null; this.lostAt = Date.now(); this.dial(); }
    };
  }
  /** The friend is there and said what they have got: from now on everything goes this way. */
  use(ws, theirs) {
    if (ws !== this.next) return;
    const old = this.active, first = !this.since;
    this.next = null;
    this.active = ws;
    this.since = this.heard = Date.now();
    this.confirm(theirs);
    for (const p of this.out) ws.send(p.b);
    // what is still on its way on the old one came again on this one, or is a repetition
    if (old) setTimeout(() => old.close(), 2000);
    if (first) this.on.ready();
  }
  look() {
    const now = Date.now();
    if (!this.active) { if (now - this.lostAt > LOST_MS) this.close('lost'); return; }
    if (now - this.heard > QUIET_MS) {
      const ws = this.active;
      this.active = null;
      this.lostAt = now;
      ws.close();
      return this.dial();
    }
    if (this.guest && now - this.since > this.renew && !this.next) { this.piece(MOVE, 0); this.dial(); }
    if (now - this.pinged > PING_MS) {
      this.pinged = now;
      const b = Buffer.alloc(9);
      b[0] = PING;
      b.writeDoubleBE(now, 1);
      this.active.send(b);
    }
  }

  // ---- pieces
  nonce(guest, n) { const b = Buffer.alloc(12); b[0] = guest ? 1 : 2; b.writeUInt32BE(n, 8); return b; }
  piece(kind, id, data = Buffer.alloc(0)) {
    if (this.ended) return;
    const n = ++this.sent, head = Buffer.alloc(5);
    head[0] = kind;
    head.writeUInt32BE(id, 1);
    const c = crypto.createCipheriv('aes-256-gcm', this.key, this.nonce(this.guest, n));
    const num = Buffer.alloc(5);
    num[0] = PIECE;
    num.writeUInt32BE(n, 1);
    const b = Buffer.concat([num, c.update(head), c.update(data), c.final(), c.getAuthTag()]);
    this.out.push({ n, b });
    this.behind += b.length;
    if (this.active && this.active.readyState === 1) this.active.send(b);
  }
  confirm(n) {
    let i = 0;
    while (i < this.out.length && this.out[i].n <= n) this.behind -= this.out[i++].b.length;
    if (!i) return;
    const before = this.behind;
    this.out.splice(0, i);
    for (const ch of [...this.channels.values()]) if (ch.onbufferedamountlow && before <= ch.bufferedAmountLowThreshold) ch.onbufferedamountlow();
  }
  sayGot() {
    clearTimeout(this.ackTimer);
    this.ackTimer = null;
    this.unconfirmed = 0;
    if (!this.active || this.active.readyState !== 1) return;
    const b = Buffer.alloc(5);
    b[0] = ACK;
    b.writeUInt32BE(this.got, 1);
    this.active.send(b);
  }
  message(ws, b) {
    if (this.ended || !b.length) return;
    if (ws === this.active) this.heard = Date.now();
    if (b[0] === HELLO && b.length === 5) return this.use(ws, b.readUInt32BE(1));
    if (b[0] === ACK && b.length === 5) return this.confirm(b.readUInt32BE(1));
    if (b[0] === PING) { b[0] = PONG; if (ws.readyState === 1) ws.send(b); return; }
    if (b[0] === PONG && b.length === 9) return this.on.ping(Math.max(0, Date.now() - b.readDoubleBE(1)));
    if (b[0] !== PIECE || b.length < 26) return;
    const n = b.readUInt32BE(1);
    if (n !== this.got + 1) return; // a repetition; nothing is ever left out, because a connection keeps the order
    let text;
    try {
      const d = crypto.createDecipheriv('aes-256-gcm', this.key, this.nonce(!this.guest, n));
      d.setAuthTag(b.subarray(b.length - 16));
      text = Buffer.concat([d.update(b.subarray(5, b.length - 16)), d.final()]);
    } catch { return this.close('refused'); }
    this.got = n;
    this.unconfirmed += b.length;
    if (this.unconfirmed > ACK_BYTES) this.sayGot(); else if (!this.ackTimer) this.ackTimer = setTimeout(() => this.sayGot(), ACK_MS);
    this.take(text[0], text.readUInt32BE(1), text.subarray(5));
  }
  take(kind, id, data) {
    const ch = this.channels.get(id);
    if (kind === OPEN && !this.guest && !ch) { const c = new Channel(this, id); this.channels.set(id, c); this.on.channel(c); }
    if (kind === DATA && ch && ch.onmessage) ch.onmessage({ data });
    if (kind === CLOSE && ch) ch.end();
    if (kind === MOVE) this.dial();
    if (kind === BYE) this.close('bye');
  }

  // ---- like RTCPeerConnection
  createDataChannel() {
    const ch = new Channel(this, this.nextId++);
    this.channels.set(ch.id, ch);
    this.piece(OPEN, ch.id);
    return ch;
  }
  close(why = '') {
    if (this.ended) return;
    if (!why) this.piece(BYE, 0);
    this.ended = true;
    clearInterval(this.beat);
    clearTimeout(this.ackTimer);
    for (const ch of [...this.channels.values()]) ch.end();
    for (const ws of [this.active, this.next]) if (ws) setTimeout(() => ws.close(), why ? 0 : 300);
    this.on.closed(why);
  }
}

module.exports = { Tunnel };
