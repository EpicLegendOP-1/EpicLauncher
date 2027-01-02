const { app, BrowserWindow, ipcMain, dialog, shell, Menu, protocol, net, screen } = require('electron');
const { pathToFileURL } = require('url');
protocol.registerSchemesAsPrivileged([{ scheme: 'epic-file', privileges: { standard: true, secure: true, supportFetchAPI: true } }]);
const path = require('path');
const fs = require('fs');

// Epic Client was called Epic Launcher until 1.4.0. Electron finds its own files, the lock that stops a
// second copy and the key that decrypts saved Microsoft sign-ins by the app's name, so it keeps the old
// name internally. Changing it signs every player out.
app.setName('Epic Launcher');
// friends in the same home connect inside it, which needs the PC's own address instead of a made-up name
app.commandLine.appendSwitch('disable-features', 'WebRtcHideLocalIpsWithMdns');
app.setPath('userData', path.join(app.getPath('appData'), 'Epic Launcher'));

if (!app.requestSingleInstanceLock()) { app.quit(); process.exit(0); }

const { P, readJson, writeJson } = require('./paths');
const versions = require('./versions');
const instances = require('./instances');
const modrinth = require('./modrinth');
const auth = require('./auth');
const { prepareLaunch, startProcess, attachProcess, killProcess, isJava } = require('./launch');
const { fitMemory } = require('./java-args');
const skins = require('./skins');
const news = require('./news');
const updaterMod = require('./updater');
const ingame = require('./ingame');
const ticket = require('./ticket');
const epicClient = require('./client');
const bridge = require('./bridge');
const videoFolder = require('./video-folder');
const activity = require('./activity');
const currentServer = require('./current-server');
const friends = require('./friends');
const quiet = require('./quiet');
const shop = require('./shop');
const screenshots = require('./screenshots');
let accountBridge = null;
let updater = null;

let win;
let winResting = false;
const running = new Map(); // instanceId -> { proc: {pid, logFile}, started, mod, ready }
quiet.watch(() => [...running.values()].map((r) => r.proc.pid));
const logs = new Map(); // instanceId -> string[]
const pendingLogs = []; // queued while the launcher window rests next to a running game
const READY_RE = /Backend library|Sound engine started|OpenAL initialized|Created: \d+x\d+|Reloading ResourceManager/;

function flushPendingLogs() {
  if (!pendingLogs.length || !win || win.isDestroyed()) return;
  send('game:logs-batch', pendingLogs.splice(0));
}

const DEFAULT_SETTINGS = {
  memory: 4096, javaPath: '', jvmArgs: '', width: 854, height: 480, onLaunch: 'keep', launchPanel: true, openLogsOnCrash: true, perfMods: true, quiet: false, quietClose: [],
  theme: 'dark', accent: '#8b5cf6', font: 'jakarta', animations: 'full', effects: true, sounds: true, volume: 60, hoverSounds: true,
  sidebarSkins: true, sidebarRecent: 5, autoUpdate: true,
};
const getSettings = () => ({ ...DEFAULT_SETTINGS, ...readJson(P.settings, {}) });

function send(channel, payload) {
  if (win && !win.isDestroyed()) win.webContents.send(channel, payload);
}

function progress(task) {
  return (label, done, total, bytes) => send('progress', { task, label, done, total, bytes });
}

function createWindow() {
  Menu.setApplicationMenu(null);
  // Never open bigger than the screen: with Windows display scaling a laptop can have less than 620 px of height.
  const area = screen.getPrimaryDisplay().workAreaSize;
  win = new BrowserWindow({
    width: Math.min(1280, area.width), height: Math.min(800, area.height),
    minWidth: Math.min(980, area.width), minHeight: Math.min(480, area.height),
    title: 'Epic Client', backgroundColor: '#111317', show: false,
    icon: path.join(__dirname, '..', 'renderer', 'icon.png'),
    titleBarStyle: 'hidden',
    titleBarOverlay: { color: '#15171c', symbolColor: '#e8eaed', height: 48 },
    webPreferences: { preload: path.join(__dirname, '..', 'preload.js'), contextIsolation: true, nodeIntegration: false, sandbox: false },
  });
  win.loadFile(path.join(__dirname, '..', 'renderer', 'index.html'));
  win.once('ready-to-show', () => win.show());
  const wake = () => { winResting = false; flushPendingLogs(); };
  const rest = () => { winResting = true; };
  // look for updates whenever the launcher window comes back into focus (at most once a minute)
  let lastFocusCheck = 0;
  win.on('focus', () => {
    wake();
    if (updater && Date.now() - lastFocusCheck > 30 * 1000) { lastFocusCheck = Date.now(); updater.check(); }
  });
  win.on('show', () => { if (win && !win.isMinimized() && win.isFocused()) wake(); });
  win.on('restore', () => { if (win && win.isFocused()) wake(); });
  win.on('blur', rest);
  win.on('minimize', rest);
  win.on('hide', rest);
  win.webContents.setWindowOpenHandler(({ url }) => {
    if (/^https?:\/\//.test(url)) shell.openExternal(url);
    return { action: 'deny' };
  });
}

app.on('second-instance', () => { if (win) { if (win.isMinimized()) win.restore(); win.focus(); } });
app.whenReady().then(() => {
  // epic-file://local/<encoded absolute path> -> only files inside the launcher data folder
  protocol.handle('epic-file', (req) => {
    const u = new URL(req.url);
    const file = path.resolve(decodeURIComponent(u.pathname.slice(1)));
    if (!file.startsWith(path.resolve(P.root) + path.sep)) return new Response('Forbidden', { status: 403 });
    return net.fetch(pathToFileURL(file).toString());
  });
  reattachGames();
  createWindow();
  // lets the in-game account switcher (Epic Client mod) use the launcher's accounts
  accountBridge = bridge.start({ onChange: () => { send('accounts:changed'); accountChanged(); } });
  shop.listen((s) => send('shop', s));
  friends.start({ onChange: (s) => send('friends', s), launch: launchForFriend, place: () => {
    for (const id of running.keys()) {
      const at = currentServer.get(id), i = at && at.kind === 'server' && at.sure && instances.get(id);
      if (i) return { address: at.address, version: i.gameVersion };
    }
    return null;
  } });
  updater = updaterMod.init((e) => { if (e.error) updating = false; send('update', e); });
  // Epic Studios control panel: only if the player said yes in the privacy notice
  activity.init(getSettings().activityNoticeSeen === true, () => [...running].map(([id, r]) => ({ id, started: r.started, mod: r.mod })), (b) => send('ban', b), noticeSeen, (r) => send('rank', r));
});
app.on('window-all-closed', () => app.quit());

/** Register an IPC handler that returns {ok,data}|{error} so errors reach the UI cleanly. */
function handle(name, fn) {
  ipcMain.handle(name, async (_e, ...args) => {
    try { return { ok: true, data: await fn(...args) }; } catch (err) {
      console.error(name, err);
      return { ok: false, error: err && err.message ? err.message : String(err) };
    }
  });
}

// ---- meta
handle('versions:game', (snap) => versions.listGameVersions(snap));
handle('versions:support', () => versions.loaderSupport());
handle('versions:loader', (loader, mc) => versions.listLoaderVersions(loader, mc));

// ---- settings
handle('settings:get', () => {
  const s = getSettings(), totalMem = Math.floor(require('os').totalmem() / 1048576);
  return { ...s, totalMem, fitMemory: fitMemory(s.memory, totalMem) };
});
handle('settings:set', (s) => {
  const n = { ...getSettings(), ...s }; delete n.totalMem; delete n.fitMemory; writeJson(P.settings, n);
  if (n.activityNoticeSeen === true) activity.configure(true); // starts only after the player has seen the anti-cheat notice
  if (s.activityNotice) friends.again();
  if ('quiet' in s && running.size) { if (n.quiet) quiet.start({ quiet: true }); else quiet.stop(); }
  return n;
});
handle('app:info', () => ({ version: app.getVersion(), dataDir: P.root, totalMem: Math.floor(require('os').totalmem() / 1048576), windows: process.platform === 'win32' }));
handle('quiet:choices', () => quiet.choices());

// ---- instances
const withRunning = (i) => ({ ...i, running: running.has(i.id) });
handle('instances:list', () => instances.list().map(withRunning));
handle('instances:get', (id) => withRunning(instances.get(id)));
handle('instances:create', async (opts) => {
  await versions.checkLoader(opts.loader, opts.gameVersion);
  return instances.create(opts);
});
handle('instances:update', async (id, patch) => {
  if (patch.loader || patch.gameVersion) {
    const now = instances.get(id);
    await versions.checkLoader(patch.loader || now.loader, patch.gameVersion || now.gameVersion);
  }
  return instances.update(id, patch);
});
handle('instances:remove', (id) => { if (running.has(id)) throw new Error('Stop the game first'); return instances.remove(id); });
handle('instances:duplicate', (id) => instances.duplicate(id));
handle('instances:openFolder', (id, sub) => {
  const dir = path.join(instances.get(id).dir, sub || '');
  fs.mkdirSync(dir, { recursive: true });
  return shell.openPath(dir);
});
handle('instances:pickIcon', async (id) => {
  const r = await dialog.showOpenDialog(win, { filters: [{ name: 'Images', extensions: ['png', 'jpg', 'jpeg', 'gif', 'webp'] }], properties: ['openFile'] });
  if (r.canceled || !r.filePaths[0]) return null;
  const buf = fs.readFileSync(r.filePaths[0]);
  if (buf.length > 2_000_000) throw new Error('Image is too big (max 2 MB)');
  const ext = path.extname(r.filePaths[0]).slice(1).replace('jpg', 'jpeg');
  const icon = `data:image/${ext};base64,${buf.toString('base64')}`;
  if (id) instances.update(id, { icon, iconCustom: true });
  return icon;
});

// ---- content
handle('content:list', (id, kind) => instances.listContent(id, kind));
handle('content:toggle', (id, kind, file, en) => instances.toggleContent(id, kind, file, en));
handle('content:delete', (id, kind, file) => instances.deleteContent(id, kind, file));
handle('content:addFiles', async (id, kind, paths) => {
  if (!paths || !paths.length) {
    const ext = kind === 'mod' ? ['jar'] : ['zip'];
    const r = await dialog.showOpenDialog(win, { title: 'Add files', filters: [{ name: 'Files', extensions: ext }], properties: ['openFile', 'multiSelections'] });
    if (r.canceled) return [];
    paths = r.filePaths;
  }
  return instances.addLocalFiles(id, kind, paths);
});

// ---- modrinth
handle('mr:search', (opts) => modrinth.search(opts));
handle('mr:project', (id) => modrinth.getProject(id));
handle('mr:versions', (id, opts) => modrinth.getVersions(id, opts));
handle('mr:installed', (instId) => modrinth.installedProjects(instId));
handle('mr:install', (instId, ref) => modrinth.install(instId, ref, progress('install')));
handle('mr:updates', (instId, kind) => modrinth.checkUpdates(instId, kind));
handle('mr:installModpack', (projectId, versionId) => modrinth.installModpackFromModrinth(projectId, versionId, progress('modpack')));
handle('mr:importMrpack', async () => {
  const r = await dialog.showOpenDialog(win, { title: 'Import modpack', filters: [{ name: 'Modrinth modpack', extensions: ['mrpack'] }], properties: ['openFile'] });
  if (r.canceled || !r.filePaths[0]) return null;
  return modrinth.installMrpack(r.filePaths[0], {}, progress('modpack'));
});

// ---- accounts
/** Friends see the account that is selected, and so does the control panel. */
function accountChanged() { activity.nudge(); friends.again(); }
handle('accounts:list', () => auth.publicList());
handle('accounts:addMicrosoft', async () => { const r = await auth.addMicrosoft(win); accountChanged(); return r; });
handle('accounts:addOffline', (name) => { const r = auth.addOffline(name); accountChanged(); return r; });
handle('accounts:remove', (id) => { const r = auth.remove(id); accountChanged(); return r; });
handle('accounts:select', (id) => { const r = auth.select(id); accountChanged(); return r; });

// ---- launch
/** Has the player seen the notice of 1.4.5 or newer (current server, logo next to names)? */
const noticeSeen = () => getSettings().activityNotice >= 2;
const RUNNING_FILE = path.join(P.root, 'running.json');
let updating = false; // true only while the launcher restarts itself to install an update
function saveRunning() {
  try { writeJson(RUNNING_FILE, [...running].map(([id, r]) => ({ id, pid: r.proc.pid, logFile: r.proc.logFile, started: r.started, mod: r.mod }))); } catch {}
}
function gameLogger(id) {
  return (line) => {
    currentServer.fromLog(id, line);
    const l = logs.get(id) || []; logs.set(id, l);
    l.push(line);
    if (l.length > 5500) l.splice(0, l.length - 5000);
    const r = running.get(id), wasReady = r && r.ready;
    if (r && !wasReady && READY_RE.test(line)) r.ready = true; // this line itself still goes out: the launch panel waits for it
    // Once the game window is up and the launcher is in the background, avoid waking the renderer over IPC per line.
    if (winResting && wasReady) {
      pendingLogs.push({ id, line });
      if (pendingLogs.length > 5500) pendingLogs.splice(0, pendingLogs.length - 5000);
      return;
    }
    send('game:log', { id, line });
  };
}
function gameExit(id, started) {
  return (code) => {
    const old = running.get(id);
    if (old) { ingame.release(old.mod); friends.gameClosed(old.proc.pid); }
    running.delete(id);
    if (!running.size) quiet.stop();
    currentServer.clear(id);
    saveRunning();
    const played = Math.round((Date.now() - started) / 1000);
    try { const cur = instances.get(id); instances.update(id, { playTime: (cur.playTime || 0) + played }); } catch {}
    flushPendingLogs();
    send('game:log', { id, line: code == null ? '[Epic Client] Game closed' : `[Epic Client] Game exited with code ${code}` });
    send('game:state', { id, running: false, code });
    activity.nudge();
    if (win && (!win.isVisible() || win.isMinimized())) { win.show(); win.restore(); }
  };
}
/** After an update restart, pick up games that kept running. */
function reattachGames() {
  let list = [];
  try { list = readJson(RUNNING_FILE, []) || []; } catch {}
  for (const g of list) {
    if (!g || !g.id || running.has(g.id) || !isJava(g.pid)) continue;
    logs.set(g.id, ['[Epic Client] Reconnected to the running game after the launcher update']);
    const proc = attachProcess({ pid: g.pid, logFile: g.logFile }, gameLogger(g.id), gameExit(g.id, g.started || Date.now()));
    running.set(g.id, { proc, started: g.started || Date.now(), mod: g.mod, ready: true });
  }
  ingame.tidy([...running.values()].map((r) => r.mod));
  saveRunning();
  quiet.resume(running.size > 0, getSettings());
}
// The player closing the launcher closes their games too. An update restart leaves them running.
app.on('before-quit', () => {
  if (updating) return;
  for (const r of running.values()) { killProcess(r.proc.pid); ingame.release(r.mod); }
  running.clear();
  saveRunning();
});
// Tell the control panel this player went offline (waits at most 3 seconds).
let offlineSent = false;
app.on('before-quit', (e) => {
  if (updating || offlineSent) return;
  offlineSent = true;
  e.preventDefault();
  Promise.race([Promise.all([activity.goingOffline(), friends.stop(), quiet.stop()]), new Promise((r) => setTimeout(r, 3000))]).finally(() => app.quit());
});

const launching = new Map(); // instanceId -> promise: pressing Play again joins the launch that is already going
handle('game:launch', launch);
function launch(id) {
  if (running.has(id)) throw new Error('This instance is already running');
  if (!launching.has(id)) launching.set(id, launchGame(id).finally(() => launching.delete(id)));
  return launching.get(id);
}
async function launchGame(id) {
  const inst = instances.get(id);
  const settings = getSettings();
  const prog = progress('launch:' + id);
  prog('Signing in', 0, 1);
  await activity.checkBan();
  const account = await auth.getLaunchAccount();
  const setupLog = [];
  let mod = null;
  ingame.removeOld(inst);
  if (settings.ingameMod !== false) {
    prog('Adding the Epic in-game UI', 0, 1);
    mod = await ingame.prepareMod(inst, modrinth, (l) => setupLog.push(l));
    if (settings.perfMods !== false && epicClient.hasClient(ingame.pickJar(inst.gameVersion))) {
      await epicClient.ensurePerformance(inst, modrinth, (l) => setupLog.push(l), (n) => prog(`Adding ${n} for better FPS`, 0, 1));
    }
  }
  try {
    if (await modrinth.fitSodium(inst.id)) setupLog.push('[Epic Client] Changed Sodium to the version that works with Iris');
  } catch (e) { setupLog.push(`[Epic Client] Could not match Sodium to Iris: ${e.message}`); }
  try { epicClient.fitPack(instances.get(id), (l) => setupLog.push(l)); } catch (e) { setupLog.push(`[Epic Client] Could not check the performance mods: ${e.message}`); }
  let prepared;
  try { prepared = await prepareLaunch(inst, account, settings, prog); } catch (e) { ingame.release(mod); throw e; }
  prepared.args = ingame.javaArgs(prepared.args, mod);
  prog('Starting Minecraft', 1, 1);
  logs.set(id, [`[Epic Client] Launching ${inst.name} (${inst.gameVersion} ${inst.loader}) as ${account.name}`, ...setupLog]);
  const started = Date.now();
  const serverFile = currentServer.start(id);
  const proc = startProcess(prepared, gameLogger(id), gameExit(id, started), { EPIC_BRIDGE_FILE: bridge.FILE, EPIC_TICKET: ticket.create(), ...(friends.isMaker() ? { EPIC_MAKER: '1' } : {}), ...(noticeSeen() ? { EPIC_SERVER_FILE: serverFile } : {}) });
  running.set(id, { proc, started, mod, ready: false });
  saveRunning();
  quiet.start(settings, gameLogger(id));
  instances.update(id, { lastPlayed: Date.now() });
  send('game:state', { id, running: true });
  activity.nudge();
  send('progress', { task: 'launch:' + id, done: true });
  if (win && settings.onLaunch === 'hide') win.hide();
  if (win && settings.onLaunch === 'minimize') win.minimize();
  return true;
}

// ---- friends
/** The instances that can join a friend's world: the same Minecraft version, with Epic Client in the game. */
const instancesFor = (version) => instances.list().filter((i) => i.gameVersion === version && i.epicMod !== false && ['fabric', 'quilt', 'legacyfabric'].includes(i.loader) && epicClient.hasClient(ingame.pickJar(version)))
  .sort((a, b) => (b.lastPlayed || 0) - (a.lastPlayed || 0));
/** Starts the game for an invite: the instance the player chose, the one played last, or a new one. */
async function launchForFriend(version, id) {
  if (!epicClient.hasClient(ingame.pickJar(version))) throw new Error(`Epic Client's friends menu isn't available in Minecraft ${version}.`);
  let inst = id ? instances.get(id) : instancesFor(version)[0];
  if (!inst) {
    const loader = ['1.7.10', '1.8.9', '1.12.2'].includes(version) ? 'legacyfabric' : 'fabric';
    await versions.checkLoader(loader, version);
    const all = await versions.listLoaderVersions(loader, version), lv = all.find((v) => v.stable !== false) || all[0];
    if (!lv) throw new Error(`Minecraft ${version} can't be set up right now. Try again later.`);
    inst = await instances.create({ name: `Friends ${version}`, gameVersion: version, loader, loaderVersion: lv.version });
    send('instances:changed');
  }
  if (running.has(inst.id)) return; // it is still starting
  if (!launching.has(inst.id)) send('game:launching', { id: inst.id, name: inst.name });
  await launch(inst.id);
}
handle('friends:state', (chat) => friends.looking(chat));
handle('friends:do', (name, body) => friends.action(name, body));

handle('ban:get', () => activity.banned());
handle('rank:get', () => activity.rank());
handle('game:stop', (id) => { const r = running.get(id); if (r) killProcess(r.proc.pid); return true; });
handle('game:logs', (id) => logs.get(id) || []);
handle('game:running', () => [...running.keys()]);
handle('shell:open', (url) => { if (/^https:\/\//.test(url)) shell.openExternal(url); return true; });
handle('shell:openData', () => shell.openPath(P.root));

// ---- Epic Client & Epic Rewind
handle('client:info', () => ({ versions: epicClient.VERSIONS, pack: epicClient.PACK, videos: epicClient.videos(), folder: videoFolder.info() }));
handle('client:pickFolder', () => videoFolder.pick(win));
handle('client:resetFolder', () => videoFolder.reset());
handle('client:openFolder', () => { const d = videoFolder.current(); videoFolder.writable(d); return shell.openPath(d); });

// ---- worlds & screenshots
handle('worlds:list', (id) => instances.listWorlds(id));
handle('screens:list', (id) => screenshots.list(id));
handle('screens:do', (ask) => screenshots.ask(ask));
handle('inst:deleteInside', (id, sub, name) => { if (!['saves', 'screenshots'].includes(sub)) throw new Error('nope'); return instances.deleteInside(id, sub, name); });
handle('shell:showItem', (p) => { if (path.resolve(p).startsWith(path.resolve(P.root) + path.sep)) shell.showItemInFolder(p); return true; });
handle('shell:openPath', (p) => { if (path.resolve(p).startsWith(path.resolve(P.root) + path.sep)) shell.openPath(p); return true; });

// ---- skins
handle('skins:list', () => skins.list());
handle('skins:add', async (variant) => {
  const r = await dialog.showOpenDialog(win, { title: 'Add skin', filters: [{ name: 'Skin PNG', extensions: ['png'] }], properties: ['openFile'] });
  if (r.canceled || !r.filePaths[0]) return null;
  return skins.add(r.filePaths[0], null, variant);
});
handle('skins:addPath', (p, variant) => skins.add(p, null, variant));
handle('skins:addData', (data, name, variant) => skins.addFromData(data, name, variant));
handle('skins:update', (id, patch) => skins.update(id, patch));
handle('skins:remove', (id) => skins.remove(id));
handle('skins:profile', () => skins.profile());
handle('skins:apply', (id) => skins.apply(id));
handle('skins:reset', () => skins.resetDefault());
handle('skins:cape', (id) => skins.setCape(id));
handle('skins:epicCape', () => skins.epicCape());
handle('skins:wearEpicCape', (id) => skins.wearEpicCape(id));
handle('skins:pet', () => skins.pet());
handle('skins:takePet', (id) => skins.takePet(id));

// ---- shop
handle('shop:last', () => shop.last());
handle('shop:do', (body) => shop.ask(body || {}));

// ---- updates
handle('update:check', () => (updater ? updater.check() : { state: 'none' }));
// Minecraft keeps running through an update restart, so installing never has to wait for the game.
handle('update:install', () => {
  if (!updater) return { installed: false };
  updating = true;
  saveRunning();
  updater.install();
  return { installed: true };
});
handle('shell:openRelease', (url) => { if (/^https:\/\/github\.com\/EpicLegendOP-1\/EpicLauncher\//i.test(url)) shell.openExternal(url); return true; });

handle('news:get', () => news.getNews());
handle('shell:openNews', (url) => { if (/^https:\/\/(www\.minecraft\.net|github\.com\/EpicLegendOP-1\/EpicLauncher)\//.test(url)) shell.openExternal(url); return true; });

// default skins (Steve / Alex), fetched at runtime and cached
const defaultSkinCache = {};
handle('skins:default', async (k) => {
  if (!['steve', 'alex'].includes(k)) throw new Error('unknown');
  if (defaultSkinCache[k]) return defaultSkinCache[k];
  const r = await fetch(`https://mc-heads.net/skin/MHF_${k === 'steve' ? 'Steve' : 'Alex'}`);
  if (!r.ok) throw new Error('Could not load default skin');
  defaultSkinCache[k] = 'data:image/png;base64,' + Buffer.from(await r.arrayBuffer()).toString('base64');
  return defaultSkinCache[k];
});
handle('skins:applyData', async (data, variant) => {
  const list = skins.addFromData(data, null, variant);
  return skins.apply(list[0].id);
});
