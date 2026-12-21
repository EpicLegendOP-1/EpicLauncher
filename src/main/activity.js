// Activity sharing for the Epic Studios control panel.
// Runs only when the player chose "Share" in the privacy notice (settings.shareActivity === true).
// Sends: the selected account's name/UUID/type, launcher version, OS, which instances are running,
// and each instance's name, game version, loader, play time and mod list. Nothing else
// (no tokens, files, worlds, chat, IP-based tracking or hardware info).
const crypto = require('crypto');
const os = require('os');
const fs = require('fs');
const path = require('path');
const { app } = require('electron');
const { P, readJson, writeJson } = require('./paths');
const instances = require('./instances');
const auth = require('./auth');

const API = process.env.EPIC_ACTIVITY_API || 'https://epicstudios.vercel.app/api/launcher/report';
const FILE = path.join(P.root, 'activity.json');
const HEARTBEAT_MS = 60 * 1000;
const FULL_SYNC_MS = 30 * 60 * 1000;

let timer = null;
let getRunning = () => [];
let lastFingerprint = null;
let lastFull = 0;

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
  const r = await fetch(API, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body), signal: AbortSignal.timeout(15000) });
  return r.json().catch(() => ({}));
}

async function report({ offline = false, forceFull = false } = {}) {
  const id = identity();
  const body = { ...id, launcherVersion: app.getVersion(), os: osLabel(), account: account(), offline };
  if (!offline) {
    let list = [];
    try { list = instances.list(); } catch {}
    const byId = new Map(list.map((i) => [i.id, i]));
    body.playing = getRunning().map(({ id: iid, started }) => {
      const i = byId.get(iid);
      return i ? { instance: i.name, gameVersion: i.gameVersion, loader: i.loader, since: started } : null;
    }).filter(Boolean);
    const fp = fingerprint(list);
    if (forceFull || fp !== lastFingerprint || Date.now() - lastFull > FULL_SYNC_MS) {
      body.instances = inventory(list);
      lastFingerprint = fp;
      lastFull = Date.now();
    }
  }
  const r = await post(body);
  if (r && r.wantInstances && !body.instances && !offline) { lastFingerprint = null; }
  return r;
}

function safeReport(opts) { return report(opts).catch(() => {}); }

/** Start or stop sharing to match the setting. */
function configure(enabled) {
  if (enabled && !timer) {
    lastFingerprint = null;
    safeReport({ forceFull: true });
    timer = setInterval(() => safeReport(), HEARTBEAT_MS);
  } else if (!enabled && timer) {
    clearInterval(timer);
    timer = null;
  }
}

/** The player turned sharing off: stop, and ask the server to delete what it has for this PC. */
async function optOut() {
  configure(false);
  const id = readJson(FILE, null);
  if (id && id.installId) await post({ ...id, delete: true }).catch(() => {});
}

function init(enabled, runningGetter) {
  getRunning = runningGetter;
  configure(enabled);
}

/** Something changed right now (game started/stopped, account switched): tell the panel quickly. */
function nudge() { if (timer) safeReport(); }

/** Launcher is closing: mark the player offline (best effort, short timeout). */
function goingOffline() { if (timer) { clearInterval(timer); timer = null; return report({ offline: true }).catch(() => {}); } return Promise.resolve(); }

module.exports = { init, configure, optOut, nudge, goingOffline };
