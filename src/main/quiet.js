// "Give Minecraft more of my PC": while a game runs, the other programs of this Windows user get a lower priority, so
// they only work when Minecraft leaves something over. Nothing is paused or forced to close. When the last game ends,
// everything gets its old priority back, also when the launcher was closed in between (see quiet.json).
const fs = require('fs');
const os = require('os');
const path = require('path');
const { execFile } = require('child_process');
const { P, readJson, writeJson } = require('./paths');

const FILE = path.join(P.root, 'quiet.json');
const NORMAL = os.constants.priority.PRIORITY_NORMAL, LOWER = os.constants.priority.PRIORITY_BELOW_NORMAL, HIGHER = os.constants.priority.PRIORITY_ABOVE_NORMAL;
/** Programs that start later, and new tabs of a browser, are found this often. */
const AGAIN = 3 * 60 * 1000;

const named = (names) => new RegExp('^(' + names.map((n) => n.replace(/[.+-]/g, '\\$&')).join('|') + ')', 'i');
/** Voice chat, recording and sound. They go up together with the game, so that voices and streams don't stutter next to it. */
const LIVE = [
  'discord', 'teamspeak', 'ts3client', 'mumble', 'ventrilo', 'guilded', 'skype', 'zoom', 'teams', 'ms-teams', 'msteams', 'slack', 'element', 'telegram', 'whatsapp', 'signal', 'viber', 'facetime', 'curseforge voice',
  'obs', 'streamlabs', 'xsplit', 'medal', 'outplayed', 'overwolf', 'bandicam', 'bdcam', 'fraps', 'action', 'sharex', 'elgato', 'streamdeck', 'touchportal', 'camtasia',
  'spotify', 'itunes', 'applemusic', 'deezer', 'tidal', 'vlc', 'foobar', 'aimp', 'winamp', 'musicbee', 'voicemeeter', 'voicemod', 'krisp', 'sonar', 'nahimic', 'equalizer', 'fxsound', 'dolby', 'waves', 'rtk', 'ravcpl', 'audio',
];
const LIVE_NAMES = named(LIVE);
/** Left alone by name: voice chat, recording, sound, connection, input devices, screen readers, antivirus, drivers, and Java (other games and servers). */
const KEEP_NAMES = named([
  ...LIVE, 'steam', 'gameoverlayui',
  'exitlag', 'wtfast', 'noping', 'gearup', 'wireguard', 'openvpn', 'nordvpn', 'protonvpn', 'expressvpn', 'surfshark', 'mullvad', 'cloudflare', 'warp', 'tailscale', 'zerotier', 'hamachi', 'radmin', 'playit', 'ngrok', 'e4mc',
  'logi', 'lghub', 'lcore', 'razer', 'icue', 'corsair', 'steelseries', 'synapse', 'hyperx', 'ngenuity', 'glorious', 'wooting', 'roccat', 'armoury', 'autohotkey', 'syn', 'etd', 'elan', 'ds4windows', 'x360ce', 'rewasd', 'joytokey', 'mouse', 'xmouse', 'touchpad',
  'nvda', 'jfw', 'jaws', 'zoomtext',
  'nv', 'amd', 'radeon', 'cncmd', 'atie', 'igfx', 'igcc', 'intel', 'msiafterburner', 'rtss', 'rivatuner', 'fancontrol', 'throttlestop', 'hwinfo', 'lenovo', 'dell', 'hpsystem', 'acer', 'nitrosense', 'predatorsense', 'dragoncenter', 'msi',
  'avast', 'avg', 'avira', 'avp', 'kaspersky', 'mbam', 'malwarebytes', 'bitdefender', 'bdagent', 'eset', 'egui', 'norton', 'mcafee', 'mc-', 'sophos', 'panda', 'trend', 'fsecure', 'comodo', 'webroot', 'msmpeng', 'mpdefender', 'security', 'defender',
  'java', 'javaw', 'epic client', 'epiclauncher', 'electron',
]);
const KEEP_PATHS = /\\(nvidia( corporation)?|amd|intel|realtek|synaptics|elantech|windows defender|windowsapps\\(microsoft\.(windows|sechealth|gaming)|nvidia|advancedmicro|appup\.intel|realtek))/i;

/** True for a program that may be slowed down or closed. p: { name, path } */
function mayTouch(p, windows = process.env.SystemRoot || 'C:\\Windows', own = process.execPath) {
  if (!p.path) return false; // Windows doesn't let us look at it, so it is not one of the player's normal programs
  const at = p.path.toLowerCase();
  return !at.startsWith(windows.toLowerCase().replace(/\\*$/, '\\')) && at !== own.toLowerCase() && !KEEP_NAMES.test(p.name) && !KEEP_PATHS.test(p.path);
}

// Only this user's programs on this screen. Services, and with them most of an antivirus, are in another session.
const LIST = '$ErrorActionPreference="SilentlyContinue";[Console]::OutputEncoding=[Text.Encoding]::UTF8;$s=(Get-Process -Id $PID).SessionId;'
  + 'Get-Process|Where-Object{$_.SessionId -eq $s}|ForEach-Object{"$($_.Id)`t$($_.ProcessName)`t$($_.Path)`t$($_.WorkingSet64)`t$($_.MainWindowHandle)`t$($_.Description)"}';
function programs(priority = os.constants.priority.PRIORITY_HIGH) {
  return new Promise((done) => {
    const list = execFile(path.join(process.env.SystemRoot || 'C:\\Windows', 'System32', 'WindowsPowerShell', 'v1.0', 'powershell.exe'),
      ['-NoProfile', '-NonInteractive', '-Command', LIST], { windowsHide: true, timeout: 60000, maxBuffer: 8 << 20 }, (e, out) => {
        done(String(out || '').split(/\r?\n/).map((l) => l.split('\t')).filter((f) => f.length >= 6 && +f[0] > 0)
          .map(([pid, name, file, memory, window, title]) => ({ pid: +pid, name, path: file, memory: +memory || 0, window: window !== '0', title: title.trim() })));
      });
    // On a busy PC the list would otherwise take minutes. Later looks during the game stay at normal: by then the
    // other programs wait, and the list should not push the game aside.
    if (list.pid && priority !== NORMAL) set(list.pid, priority);
  });
}

const get = (pid) => { try { return os.getPriority(pid); } catch { return null; } };
const set = (pid, to) => { try { os.setPriority(pid, to); return true; } catch { return false; } }; // refused for programs run as administrator

let state = null; // { pids: [slowed by us], paths: [their files], raised: [the games and live programs] } while a game runs
let before = new Set(); // programs that already had a low priority of their own
let timer = null, busy = Promise.resolve();

function remember() {
  try { if (state) writeJson(FILE, state); else fs.rmSync(FILE, { force: true }); } catch {}
}

let games = () => []; // the process ids of the running games
/** Puts normal programs a little above normal. What already has a priority of its own keeps it. */
function raise(pids, now) {
  let n = 0;
  for (const pid of pids) if (!now.raised.includes(pid) && get(pid) === NORMAL && set(pid, HIGHER)) { now.raised.push(pid); n++; }
  return n;
}

async function slowDown(scanPriority) {
  const all = await programs(scanPriority), now = state;
  if (!now) return 0; // the game ended while Windows was making the list
  const up = raise(all.filter((p) => LIVE_NAMES.test(p.name)).map((p) => p.pid), now) + raise(games(), now); // the game last
  const ours = new Set(now.pids);
  let changed = 0;
  for (const p of all) {
    if (ours.has(p.pid) || !mayTouch(p)) continue;
    const level = get(p.pid);
    // a program that one of ours started has its lower priority too
    if (level === LOWER ? now.paths.includes(p.path) && !before.has(p.pid) : level === NORMAL && set(p.pid, LOWER)) {
      now.pids.push(p.pid);
      if (!now.paths.includes(p.path)) now.paths.push(p.path);
      changed++;
    } else if (level !== null && level > NORMAL) before.add(p.pid);
  }
  if (changed || up) remember();
  return changed;
}

/** Gives back what is known right now, so it also works while the launcher closes. */
function giveBack(s) {
  for (const pid of s.pids) if (get(pid) === LOWER) set(pid, NORMAL);
  for (const pid of s.raised) if (get(pid) === HIGHER) set(pid, NORMAL);
}
/** Then what those programs started since the last look. */
async function giveBackRest(s, own) {
  if (!s.paths.length) return;
  for (const p of await programs()) if (!state && s.paths.includes(p.path) && !own.has(p.pid) && get(p.pid) === LOWER) set(p.pid, NORMAL);
}

/** Asks the programs the player picked to close, like their X does. They may ask to save first, or stay open. */
async function close(names) {
  const want = new Set((names || []).map((n) => n.toLowerCase()));
  if (!want.size) return [];
  const list = (await programs()).filter((p) => p.window && want.has(p.name.toLowerCase()) && mayTouch(p));
  await Promise.all(list.map((p) => new Promise((r) => execFile('taskkill', ['/PID', String(p.pid)], { windowsHide: true, timeout: 10000 }, r))));
  return list.map((p) => p.title || p.name);
}

/** A game started. settings: { quiet, quietClose }; log gets a line for the game's log. */
function start(settings, log = () => {}) {
  if (process.platform !== 'win32' || !settings.quiet) return;
  if (!state) { state = { pids: [], paths: [], raised: [] }; before = new Set(); }
  busy = busy.then(async () => {
    const closed = await close(settings.quietClose);
    if (closed.length) log(`[Epic Client] Asked these programs to close: ${closed.join(', ')}`);
    const n = await slowDown();
    if (n) log(`[Epic Client] ${n} other processes now wait for Minecraft. They go back to normal when you stop playing.`);
  }).catch((e) => log(`[Epic Client] Could not slow other programs down: ${e.message}`));
  if (!timer) { timer = setInterval(() => { busy = busy.then(() => slowDown(NORMAL)).catch(() => {}); }, AGAIN); timer.unref?.(); }
}

/** The last game ended, or the player switched this off. */
function stop() {
  clearInterval(timer);
  timer = null;
  const s = state, own = before;
  if (!s) return busy;
  state = null;
  giveBack(s);
  remember();
  busy = busy.then(() => giveBackRest(s, own)).catch(() => {});
  return busy;
}

/** When the launcher starts: goes on while a game still runs, otherwise cleans up after a launcher that was stopped hard. */
function resume(playing, settings) {
  if (process.platform !== 'win32') return;
  const old = readJson(FILE, null);
  if (old && Array.isArray(old.pids) && Array.isArray(old.paths)) state = { ...old, raised: old.raised || [] }; // 1.6.5 and older wrote no raised
  if (playing && settings.quiet) start({ quiet: true }); // nothing is closed a second time
  else stop();
}

/** For the settings page: the open programs a player may pick, biggest first. */
async function choices() {
  if (process.platform !== 'win32') return [];
  const byName = new Map();
  for (const p of await programs()) {
    if (!mayTouch(p)) continue;
    const c = byName.get(p.name.toLowerCase()) || { name: p.name, title: p.title || p.name, memory: 0, window: false };
    c.memory += p.memory;
    c.window = c.window || p.window;
    byName.set(p.name.toLowerCase(), c);
  }
  return [...byName.values()].filter((c) => c.window).sort((a, b) => b.memory - a.memory).slice(0, 30);
}

/** Tells how to find the process ids of the running games. */
const watch = (find) => { games = find; };

module.exports = { watch, start, stop, resume, choices, mayTouch, programs };
