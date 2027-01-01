/*
 * The hidden page behind friends-link.js. Every friend has one WebRTC connection here; each TCP connection of
 * Minecraft travels in its own data channel. The guest's side opens a port that only programs on this PC can reach,
 * the host's side connects to the open world on 127.0.0.1.
 */
const { ipcRenderer } = require('electron');
const nodeNet = require('net');
const upnp = require('./upnp');
const { Tunnel } = require('./friends-tunnel');

const GATHER_MS = 2500, SETTLE_MS = 400, ROUTER_MS = 1200, CONNECT_MS = 9000, TUNNEL_MS = 30000, CHUNK = 16 * 1024, FULL = 1024 * 1024, LOW = 256 * 1024;
const peers = new Map(); // sid -> { pc, port, server, sockets, up }

const tell = (sid, s) => ipcRenderer.send('link:state', { sid, ...s });

/** The first channel of every connection. It only says goodbye, because WebRTC notices a lost friend after many seconds. */
function hello(sid, p) {
  p.hello = p.pc.createDataChannel('hello', { negotiated: true, id: 0 });
  p.hello.onmessage = () => close(sid);
  p.hello.onclose = () => close(sid);
}

function close(sid) {
  const p = peers.get(sid);
  if (!p) return;
  peers.delete(sid);
  clearInterval(p.timer);
  if (p.server) p.server.close();
  if (p.way) p.way.close();
  p.gone = true;
  if (p.tunnel) { p.tunnel.close(); return tell(sid, { state: 'closed', full: p.full === true }); }
  for (const s of p.sockets) s.destroy();
  if (p.hello && p.hello.readyState === 'open') {
    p.hello.send('bye');
    setTimeout(() => p.pc.close(), 500);
  } else p.pc.close();
  tell(sid, { state: 'closed' });
}

/** Carries bytes between a socket and a data channel until one of them ends. */
function pipe(p, socket, ch) {
  ch.binaryType = 'arraybuffer';
  ch.bufferedAmountLowThreshold = LOW;
  socket.setNoDelay(true); // small packets leave right away, which keeps the ping low
  p.sockets.add(socket);
  tell(p.sid, { playing: true });
  socket.pause();
  const flow = () => { if (ch.readyState === 'open' && ch.bufferedAmount <= LOW) socket.resume(); };
  ch.onopen = flow;
  ch.onbufferedamountlow = flow;
  ch.onmessage = (e) => { if (socket.writable) socket.write(Buffer.from(e.data)); };
  ch.onclose = () => socket.end();
  socket.on('data', (b) => {
    if (ch.readyState !== 'open') return;
    for (let i = 0; i < b.length; i += CHUNK) ch.send(b.subarray(i, i + CHUNK));
    if (ch.bufferedAmount > FULL) socket.pause();
  });
  socket.on('error', () => {});
  socket.on('close', () => { p.sockets.delete(socket); ch.close(); if (!p.sockets.size) tell(p.sid, { playing: false }); });
  flow();
}

function create(sid, iceServers) {
  close(sid);
  const pc = new RTCPeerConnection({ iceServers, bundlePolicy: 'max-bundle' });
  const p = { sid, pc, sockets: new Set(), up: false };
  p.connected = new Promise((resolve) => {
    pc.onconnectionstatechange = () => {
      const s = pc.connectionState;
      if (s === 'connected') { p.up = true; resolve(true); tell(sid, { state: 'connected' }); measure(sid, p); }
      if (s === 'failed' || s === 'closed') { resolve(false); if (p.up || p.port) close(sid); }
    };
  });
  p.timer = setInterval(() => measure(sid, p), 5000);
  peers.set(sid, p);
  return p;
}

/** The delay to the friend, and whether a relay is in between. */
async function measure(sid, p) {
  if (!p.up) return;
  const stats = await p.pc.getStats();
  let pair = null;
  stats.forEach((s) => { if (s.type === 'transport' && s.selectedCandidatePairId) pair = stats.get(s.selectedCandidatePairId); });
  if (!pair || !peers.has(sid)) return;
  const a = stats.get(pair.localCandidateId), b = stats.get(pair.remoteCandidateId);
  tell(sid, { ping: Math.round((pair.currentRoundTripTime || 0) * 1000), relay: [a, b].some((c) => c && c.candidateType === 'relay') });
}

/** Waits for the addresses, but not longer than needed: a slow server must not hold everything up. */
function gathered(pc, relay) {
  if (pc.iceGatheringState === 'complete') return Promise.resolve();
  return new Promise((resolve) => {
    setTimeout(resolve, GATHER_MS);
    pc.addEventListener('icegatheringstatechange', () => { if (pc.iceGatheringState === 'complete') resolve(); });
    // the address from outside is what counts, or the relay's when there is one; the rest comes right after it or never
    pc.addEventListener('icecandidate', ({ candidate: c }) => { if (c && c.type === (relay ? 'relay' : 'srflx')) setTimeout(resolve, SETTLE_MS); });
  });
}
/** What the friend has to know to find this PC, with the port that the router opened for it if it did. */
async function described(p, iceServers) {
  // the ports of this PC are known right away, so the router is asked while the servers are
  const router = new Promise((resolve) => {
    const ports = [];
    p.pc.addEventListener('icecandidate', ({ candidate: c }) => {
      if (!c || c.type !== 'host' || c.protocol !== 'udp' || !/^\d+\.\d+\.\d+\.\d+$/.test(c.address || '')) return;
      ports.push({ address: c.address, port: c.port });
      if (ports.length === 1) setTimeout(() => upnp.openPort(ports).then((w) => { if (w && p.gone) w.close(); else p.way = w; resolve(w); }, () => resolve(null)), 30);
    });
  });
  const ready = gathered(p.pc, JSON.stringify(iceServers).includes('turn:'));
  await ready;
  const way = await Promise.race([router, new Promise((r) => setTimeout(r, ROUTER_MS, null))]);
  const sdp = p.pc.localDescription.sdp;
  if (!way) return sdp;
  const last = sdp.lastIndexOf('a=candidate:'), end = last < 0 ? -1 : sdp.indexOf('\r\n', last) + 2;
  return end < 2 ? sdp : `${sdp.slice(0, end)}a=candidate:${way.inner ? '7778 1 udp 1694498559' : '7777 1 udp 1694498815'} ${way.ip} ${way.port} typ srflx raddr 0.0.0.0 rport 0 generation 0\r\n${sdp.slice(end)}`;
}

/** Guest: waits for the connection and opens the port on this PC that leads to the friend's world. Returns 0 without one. */
async function entrance(p, ms, channel) {
  const ok = await Promise.race([p.connected, new Promise((r) => setTimeout(r, ms, false))]);
  if (!ok || !peers.has(p.sid)) return 0;
  p.server = nodeNet.createServer({ pauseOnConnect: true }, (socket) => pipe(p, socket, channel()));
  await new Promise((resolve, reject) => { p.server.on('error', reject); p.server.listen(0, '127.0.0.1', resolve); });
  return p.server.address().port;
}

const DO = {
  async offer({ sid, iceServers }) {
    const p = create(sid, iceServers);
    hello(sid, p); // the connection needs a channel from the start
    const text = described(p, iceServers);
    await p.pc.setLocalDescription(await p.pc.createOffer());
    return text;
  },
  async answer({ sid, iceServers, sdp, port }) {
    const p = create(sid, iceServers);
    p.port = port;
    hello(sid, p);
    p.pc.ondatachannel = ({ channel }) => pipe(p, nodeNet.connect(port, '127.0.0.1'), channel);
    await p.pc.setRemoteDescription({ type: 'offer', sdp });
    const text = described(p, iceServers);
    await p.pc.setLocalDescription(await p.pc.createAnswer());
    setTimeout(() => { if (!p.up) close(sid); }, 60000); // the guest gave up
    return text;
  },
  async finish({ sid, sdp }) {
    const p = peers.get(sid);
    if (!p) return 0;
    await p.pc.setRemoteDescription({ type: 'answer', sdp });
    return entrance(p, CONNECT_MS, () => p.pc.createDataChannel('game'));
  },
  /** Both, when there is no direct way. With a port of a world this is the host's side; the guest gets a port like from finish. */
  async tunnel({ sid, url, ticket, key, port }) {
    close(sid);
    const p = { sid, port, sockets: new Set(), up: false };
    peers.set(sid, p);
    p.connected = new Promise((resolve) => {
      p.tunnel = new Tunnel({ url, ticket, key, guest: !port, on: {
        ready() { p.up = true; resolve(true); tell(sid, { state: 'connected', relay: true }); },
        ping: (ping) => tell(sid, { ping, relay: true }),
        channel: (ch) => pipe(p, nodeNet.connect(port, '127.0.0.1'), ch),
        closed(why) { p.full = why === 'full'; resolve(false); close(sid); },
      } });
    });
    return port ? 0 : entrance(p, TUNNEL_MS, () => p.tunnel.createDataChannel());
  },
  async close({ sid }) { close(sid); },
  /** A connection will be needed soon. */
  async prepare() { upnp.prepare(); },
};

ipcRenderer.on('link:do', async (_e, { id, what, data }) => {
  try { ipcRenderer.send('link:reply', { id, data: await DO[what](data) }); } catch (e) { ipcRenderer.send('link:reply', { id, error: e.message || 'The connection failed.' }); }
});
