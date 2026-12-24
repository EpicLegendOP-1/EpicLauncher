/*
 * Which server a running game is on, for the activity report (see activity.js). Only the current one is known,
 * nothing is kept. There are two ways to know it:
 * - Epic Client's in-game mod writes it to the file named by EPIC_SERVER_FILE (mod: ServerFile.java). Always right.
 * - Without that mod (vanilla, Forge, the smaller builds) Minecraft's log says when the player joins a server, but
 *   not when they leave. Those answers say sure: false.
 */
const fs = require('fs');
const path = require('path');
const { P, readJson } = require('./paths');

const DIR = path.join(P.root, '.server');
const seen = new Map(); // instance id -> what its log said last

const file = (id) => path.join(DIR, `${id}.json`);

/** Makes room for a game that starts now, and returns the file for EPIC_SERVER_FILE. */
function start(id) {
  clear(id);
  fs.mkdirSync(DIR, { recursive: true });
  return file(id);
}
function clear(id) { seen.delete(id); fs.rmSync(file(id), { force: true }); }

function fromLog(id, line) {
  if (line.length > 400 || line.includes('[CHAT]')) return; // players can write anything in chat
  const m = /(?:^|[\]:] |<!\[CDATA\[)Connecting to ([^\s,]+), (\d{1,5})(?:\]\]>.*)?\s*$/.exec(line);
  if (m) seen.set(id, { kind: 'server', address: `${m[1].includes(':') ? `[${m[1]}]` : m[1]}:${m[2]}`, sure: false });
  else if (/Starting integrated minecraft server version/i.test(line)) seen.set(id, { kind: 'single' });
}

// Addresses inside a home network stay on this PC
const PRIVATE = /^(localhost|.*\.local|127\..*|10\..*|192\.168\..*|169\.254\..*|172\.(1[6-9]|2\d|3[01])\..*|::1|f[cd][0-9a-f]{2}:.*|fe80:.*)$/i;
function hostOf(address) {
  const a = String(address).trim();
  const v6 = /^\[([^\]]*)\]/.exec(a);
  if (v6) return v6[1];
  return a.split(':').length === 2 ? a.split(':')[0] : a;
}

/** { kind: 'server', address, sure } | { kind: 'single' | 'lan' | 'other' } | null (in no world, or unknown) */
function get(id) {
  let s = readJson(file(id), null) || seen.get(id) || null;
  // the oldest versions don't remember the address when the game was started straight into a server
  if (s && s.kind === 'other' && (seen.get(id) || {}).kind === 'server') s = { ...seen.get(id), sure: true };
  if (!s || !['server', 'single', 'other'].includes(s.kind)) return null;
  if (s.kind !== 'server') return { kind: s.kind };
  if (PRIVATE.test(hostOf(s.address))) return { kind: 'lan' };
  return { kind: 'server', address: String(s.address).slice(0, 120), sure: s.sure !== false };
}

module.exports = { start, clear, fromLog, get };
