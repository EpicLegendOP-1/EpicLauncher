// Activity sharing for the Epic Studios control panel.
// Always on since 1.3.12 (anti-cheat, Amir's decision). It starts once the player has seen the one-time notice
// (settings.activityNoticeSeen); the same list is in Settings > Privacy. The notice was extended in 1.4.5: what it
// added (the current server) is only sent after settings.activityNotice reaches 2.
// Sends: the selected account's name/UUID/type (the server keeps the ones used before), launcher version, OS, which instances are running
// and which server each is on right now (public addresses only; the server forgets them after minutes),
// whether the Epic Client logo should show next to the player's name (see logo.js),
// and each instance's name, game version, loader, play time and mod list. Nothing else
// (no tokens, files, worlds, chat, IP-based tracking or hardware info).
const crypto = require('crypto');
const os = require('os');
const fs = require('fs');
const path = require('path');
const { app, net } = require('electron');
const { P, readJson, writeJson } = require('./paths');
const instances = require('./instances');
const auth = require('./auth');
const currentServer = require('./current-server');
const logo = require('./logo');

const API = process.env.EPIC_ACTIVITY_API || 'https://epicstudios.vercel.app/api/launcher/report';
const FILE = path.join(P.root, 'activity.json');
const HEARTBEAT_MS = 60 * 1000;
const SERVER_CHECK_MS = 5 * 1000;
const FULL_SYNC_MS = 30 * 60 * 1000;
const RANK_MS = 5 * 60 * 1000;

let timer = null;
let serverTimer = null;
let lastServers = '';
let getRunning = () => [];
let mayShareServer = () => false;
let lastFingerprint = null;
let lastFull = 0;
let onBan = () => {};
/** The rank Epic Studios gave this player: { account: its ID, rank: { name, color, glint? } or null, at: when the server said so }. */
let mine = { account: null, rank: null, at: 0 };
let onRank = () => {};

function identity() {
  let id = readJson(FILE, null);
  if (!id || !/^[a-f0-9]{32}$/.test(id.installId || '') || !id.secret) {
    id = { installId: crypto.randomBytes(16).toString('hex'), secret: crypto.randomBytes(32).toString('hex') };
    writeJson(FILE, id);
  }
  return id;
}

function osLabel() {
  const name = { win32: 'Windows', darwin: 'macOS', linux: 'Linux' }[process.platform] || process.platform;
  return `${name} ${os.release()}`.slice(0, 40);
}

function account() {
  const l = auth.publicList();
  const a = l.accounts.find((x) => x.id === l.selected);
  return a ? { name: a.name, uuid: a.id, type: a.type } : null;
}

/** Cheap check of instance folders and mod files, so mod jars are only read when something changed. */
function fingerprint(list) {
  const h = crypto.createHash('sha1');
  for (const i of list) {
    h.update(`${i.id}|${i.name}|${i.gameVersion}|${i.loader}|${i.loaderVersion}|${i.playTime}\n`);
    try { for (const f of fs.readdirSync(path.join(i.dir, 'mods'))) h.update(f + '\n'); } catch {}
  }
  return h.digest('hex');
}

function inventory(list) {
  return list.map((i) => {
    let mods = [];
    try { mods = instances.listContent(i.id, 'mod').map((m) => ({ title: m.title, version: m.version, enabled: m.enabled, projectId: m.projectId })); } catch {}
    return { name: i.name, gameVersion: i.gameVersion, loader: i.loader, loaderVersion: i.loaderVersion, playTime: i.playTime || 0, lastPlayed: i.lastPlayed || null, mods };
  });
}

async function post(body) {
  // net.fetch = Chromium networking: follows the PC's proxy and certificate settings
  const r = await net.fetch(API, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body), signal: AbortSignal.timeout(15000) });
  return r.json().catch(() => ({}));
}

async function report({ offline = false, forceFull = false } = {}) {
  const { installId, secret } = identity();
  const who = account();
  const body = { installId, secret, launcherVersion: app.getVersion(), os: osLabel(), device: 'pc', account: who, offline };
  // not every minute, because it is one more question for the server's database
  if (!offline && who && (who.uuid !== mine.account || Date.now() - mine.at > RANK_MS)) body.rank = true;
  if (!offline) {
    let list = [];
    try { list = instances.list(); } catch {}
    const byId = new Map(list.map((i) => [i.id, i]));
    body.playing = getRunning().map(({ id: iid, started, mod }) => {
      const i = byId.get(iid);
      return i ? { instance: i.name, gameVersion: i.gameVersion, loader: i.loader, since: started, server: mayShareServer() ? currentServer.get(iid) : null,
        ...(logo.wanted(i, mod, currentServer.get(iid)) ? { logo: true } : {}) } : null;
    }).filter(Boolean);
    const fp = fingerprint(list);
    if (forceFull || fp !== lastFingerprint || Date.now() - lastFull > FULL_SYNC_MS) {
      body.instances = inventory(list);
      lastFingerprint = fp;
      lastFull = Date.now();
    }
  }
  const r = await post(body);
  if (r && r.ok) setBan(r.banned || null);
  if (r && r.ok && body.rank) {
    mine = { account: who.uuid, rank: r.rank || null, at: Date.now() };
    onRank(rank());
  }
  if (r && r.wantInstances && !body.instances && !offline) { lastFingerprint = null; }
  return r;
}

// ---- bans (set by the owner in the admin panel). Kept on disk, so they also hold without internet.
function banned() { return identity().ban || null; }
function setBan(ban) {
  const id = identity();
  const next = ban ? { reason: String(ban.reason || '').slice(0, 200) } : null;
  if (JSON.stringify(id.ban || null) === JSON.stringify(next)) return;
  if (next) id.ban = next; else delete id.ban;
  writeJson(FILE, id);
  onBan(next);
}
/** Before a game starts: ask the server once more (waits at most 4 seconds), then stop a banned player. */
async function checkBan() {
  if (timer) await Promise.race([safeReport(), new Promise((r) => setTimeout(r, 4000))]);
  const b = banned();
  if (b) throw new Error(`You are banned from Epic Client.${b.reason ? ` Reason: ${b.reason}` : ''}`);
}

function safeReport(opts) { return report(opts).catch(() => {}); }

/** Start or stop sharing to match the setting. */
function configure(enabled) {
  if (enabled && !timer) {
    lastFingerprint = null;
    safeReport({ forceFull: true });
    timer = setInterval(() => safeReport(), HEARTBEAT_MS);
    serverTimer = setInterval(checkServers, SERVER_CHECK_MS);
  } else if (!enabled && timer) {
    clearInterval(timer);
    clearInterval(serverTimer);
    timer = null;
  }
}

/** Tells the panel soon after a player joins or leaves a server, instead of at the next minute. */
function checkServers() {
  const now = mayShareServer() ? JSON.stringify(getRunning().map(({ id }) => [id, currentServer.get(id)])) : '';
  if (now === lastServers) return;
  lastServers = now;
  safeReport();
}

/** For the account box of the launcher. */
function rank() { return { account: mine.account, rank: mine.rank }; }

function init(enabled, runningGetter, banListener, serverAllowed, rankListener) {
  mayShareServer = serverAllowed;
  onBan = banListener;
  onRank = rankListener;
  getRunning = runningGetter;
  configure(enabled);
}

/** Something changed right now (game started/stopped, account switched): tell the panel quickly. */
function nudge() { if (timer) safeReport(); }

/** Launcher is closing: mark the player offline (best effort, short timeout). */
function goingOffline() { if (timer) { clearInterval(timer); clearInterval(serverTimer); timer = null; return report({ offline: true }).catch(() => {}); } return Promise.resolve(); }

/** The player bought, won or picked a rank: ask for it again now. */
function rankChanged() { mine.at = 0; nudge(); }

module.exports = { init, rankChanged, identity, configure, nudge, goingOffline, banned, checkBan, rank };
