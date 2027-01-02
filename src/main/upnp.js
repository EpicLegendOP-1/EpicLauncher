/*
 * Asks the router at home to let friends in (UPnP, which most home routers have switched on). Only the one port that a
 * connection between two friends uses is opened, and it is closed again with that connection. What arrives there still
 * has to know the secret both launchers agreed on, so nobody else gets anywhere.
 * Without it two strict routers can't find each other, and the game has to go through a relay.
 */
const dgram = require('dgram');
const http = require('http');
const os = require('os');

const SEARCH_MS = 2500, ASK_MS = 3000, KEEP_MS = 10 * 60000, LEASE = 4 * 3600;
const KINDS = ['urn:schemas-upnp-org:service:WANIPConnection:2', 'urn:schemas-upnp-org:service:WANIPConnection:1', 'urn:schemas-upnp-org:service:WANPPPConnection:1'];
const HOME = /^(10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.|169\.254\.)/;
/**
 * Addresses that can't be reached from outside: the provider has a router of its own in between, which many homes share.
 * Two friends behind the same one often can't use their common address from outside, but can reach each other's router
 * inside the provider's network, so such an address is still worth telling the friend.
 */
const SHARED = /^(0\.|10\.|127\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.|169\.254\.|100\.(6[4-9]|[7-9]\d|1[01]\d|12[0-7])\.)/;

const NOWHERE = /^(0|127|169\.254)\./;

let found = null, foundAt = 0; // promise of { local, ip, inner: only reachable inside the provider's network, url, kind } or null

function request(url, { method = 'GET', headers = {}, body = '' } = {}) {
  return new Promise((resolve, reject) => {
    const r = http.request(url, { method, headers, timeout: ASK_MS }, (res) => {
      let text = '';
      res.setEncoding('utf8');
      res.on('data', (d) => { text += d; if (text.length > 300000) r.destroy(new Error('too long')); });
      res.on('end', () => resolve({ ok: res.statusCode === 200, text }));
    });
    r.setTimeout(ASK_MS, () => r.destroy(new Error('no answer')));
    r.on('error', reject);
    r.end(body);
  });
}
const tag = (xml, name) => (new RegExp(`<(?:\\w+:)?${name}>\\s*([^<]*?)\\s*</(?:\\w+:)?${name}>`, 'i').exec(xml) || [])[1];

/** The addresses of routers that answer on this network card. */
function search(local) {
  return new Promise((resolve) => {
    const seen = new Set(), s = dgram.createSocket({ type: 'udp4', reuseAddr: true });
    const end = () => { try { s.close(); } catch {} resolve([...seen]); };
    s.on('error', end);
    s.on('message', (m, from) => {
      const at = (/^location:\s*(http:\/\/\S+)/im.exec(m.toString()) || [])[1];
      // only the device that answers itself, and only at home
      try { if (at && HOME.test(from.address) && new URL(at).hostname === from.address) { if (!seen.size) setTimeout(end, 300); seen.add(at); } } catch {}
    });
    s.bind(0, local, () => {
      for (const st of ['urn:schemas-upnp-org:device:InternetGatewayDevice:1', 'urn:schemas-upnp-org:device:InternetGatewayDevice:2', ...KINDS.slice(1)]) {
        const m = Buffer.from(`M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: "ssdp:discover"\r\nMX: 1\r\nST: ${st}\r\n\r\n`);
        for (const wait of [0, 500]) setTimeout(() => { try { s.send(m, 1900, '239.255.255.250', () => {}); } catch {} }, wait);
      }
    });
    setTimeout(end, SEARCH_MS);
  });
}

async function soap(d, action, args = {}) {
  const body = `<?xml version="1.0"?><s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/"><s:Body><u:${action} xmlns:u="${d.kind}">${
    Object.entries(args).map(([k, v]) => `<${k}>${v}</${k}>`).join('')}</u:${action}></s:Body></s:Envelope>`;
  return request(d.url, { method: 'POST', body, headers: { 'Content-Type': 'text/xml; charset="utf-8"', SOAPAction: `"${d.kind}#${action}"`, 'Content-Length': Buffer.byteLength(body) } });
}

async function look() {
  const cards = Object.values(os.networkInterfaces()).flat().filter((a) => a && (a.family === 'IPv4' || a.family === 4) && !a.internal && HOME.test(a.address)).slice(0, 6);
  const tried = await Promise.all(cards.map(async ({ address: local }) => {
    for (const at of (await search(local)).slice(0, 4)) {
      try {
        const { text } = await request(at);
        for (const kind of KINDS) {
          const service = text.split(/<service>/i).slice(1).find((x) => tag(x, 'serviceType') === kind);
          const url = service && new URL(tag(service, 'controlURL'), tag(text, 'URLBase') || at);
          if (!url || url.hostname !== new URL(at).hostname) continue;
          const d = { local, kind, url: url.href };
          const ip = tag((await soap(d, 'GetExternalIPAddress')).text, 'NewExternalIPAddress');
          if (/^\d+\.\d+\.\d+\.\d+$/.test(ip || '') && !NOWHERE.test(ip)) return { ...d, ip, inner: SHARED.test(ip) };
        }
      } catch {}
    }
    return null;
  }));
  return tried.find((d) => d && !d.inner) || tried.find(Boolean) || null;
}
/** Finds the router. Called early, so the answer is there when it is needed. */
function prepare() {
  if (!found || Date.now() - foundAt > KEEP_MS) { found = look().catch(() => null); foundAt = Date.now(); }
  return found;
}

/** Lets friends in on this UDP port of this PC. Returns { ip, inner, port, close } as seen from outside, or null. */
async function openPort(ports) {
  const d = await prepare();
  const own = d && ports.find((p) => p.address === d.local);
  if (!own) return null;
  for (const [port, lease] of [[own.port, LEASE], [own.port, 0], [20000 + Math.floor(Math.random() * 40000), LEASE]]) {
    const r = await soap(d, 'AddPortMapping', { NewRemoteHost: '', NewExternalPort: port, NewProtocol: 'UDP', NewInternalPort: own.port, NewInternalClient: d.local, NewEnabled: 1, NewPortMappingDescription: 'Epic Client', NewLeaseDuration: lease }).catch(() => null);
    if (!r) return null;
    if (r.ok) return { ip: d.ip, inner: d.inner, port, close: () => soap(d, 'DeletePortMapping', { NewRemoteHost: '', NewExternalPort: port, NewProtocol: 'UDP' }).catch(() => {}) };
  }
  return null;
}

module.exports = { prepare, openPort };
