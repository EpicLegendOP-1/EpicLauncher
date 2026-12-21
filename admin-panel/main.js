// Epic Admin Panel - see Epic Launcher players (online status, instances, mods).
// Only the Minecraft account EpicLegendOP gets in; the server checks this with Mojang.
const { app, BrowserWindow, ipcMain, safeStorage, shell, Menu } = require('electron');
const path = require('path');
const fs = require('fs');
const auth = require('./auth');

const API = process.env.EPIC_ADMIN_API || 'https://epicstudios.vercel.app/api/launcher/admin';
app.setName('Epic Admin Panel');
const STORE = () => path.join(app.getPath('userData'), 'admin.json');

const enc = (s) => (s && safeStorage.isEncryptionAvailable() ? 'enc:' + safeStorage.encryptString(s).toString('base64') : s);
const dec = (s) => { if (!s || !s.startsWith('enc:')) return s; try { return safeStorage.decryptString(Buffer.from(s.slice(4), 'base64')); } catch { return null; } };
function load() { try { return JSON.parse(fs.readFileSync(STORE(), 'utf8')); } catch { return {}; } }
function save(d) { fs.mkdirSync(path.dirname(STORE()), { recursive: true }); fs.writeFileSync(STORE(), JSON.stringify(d)); }

let win;
let session = null; // { token, name, uuid, expires }

async function apiCall(action, { method = 'GET', id, body, token } = {}) {
  const url = `${API}?action=${encodeURIComponent(action)}${id ? '&id=' + encodeURIComponent(id) : ''}`;
  const headers = { 'Content-Type': 'application/json' };
  if (token) headers.Authorization = 'Bearer ' + token;
  const r = await fetch(url, { method, headers, body: body ? JSON.stringify(body) : undefined, signal: AbortSignal.timeout(20000) });
  const j = await r.json().catch(() => ({}));
  if (!r.ok) throw Object.assign(new Error(j.error || `Server error (${r.status})`), { status: r.status });
  return j;
}

async function serverLogin(minecraftToken, refreshToken) {
  const j = await apiCall('login', { method: 'POST', body: { minecraftToken } });
  session = { token: j.session, name: j.name, uuid: j.uuid, expires: Date.now() + j.expiresIn * 1000 - 60000 };
  save({ msRefresh: enc(refreshToken), session: enc(JSON.stringify(session)) });
  return { name: session.name, uuid: session.uuid };
}

/** Use the saved session, or sign in again silently with the saved Microsoft refresh token. */
async function resume() {
  const d = load();
  if (!session && d.session) { try { session = JSON.parse(dec(d.session)); } catch {} }
  if (session && session.expires > Date.now()) return { name: session.name, uuid: session.uuid };
  session = null;
  const rt = dec(d.msRefresh);
  if (!rt) return null;
  const t = await auth.refresh(rt);
  return serverLogin(t.minecraftToken, t.refreshToken);
}

async function authed(action, opts = {}) {
  if (!session) await resume();
  if (!session) throw Object.assign(new Error('Sign in again.'), { status: 401 });
  try { return await apiCall(action, { ...opts, token: session.token }); } catch (e) {
    if (e.status !== 401) throw e;
    session = null;
    const d = load(); delete d.session; save(d);
    if (!(await resume())) throw e;
    return apiCall(action, { ...opts, token: session.token });
  }
}

function handle(name, fn) {
  ipcMain.handle(name, async (_e, ...a) => { try { return { ok: true, data: await fn(...a) }; } catch (e) { return { ok: false, error: e.message, status: e.status }; } });
}
handle('resume', () => resume().catch(() => null));
handle('signIn', async () => { const t = await auth.signIn(win); return serverLogin(t.minecraftToken, t.refreshToken); });
handle('signOut', async () => { if (session) await apiCall('logout', { method: 'POST', token: session.token }).catch(() => {}); session = null; save({}); return true; });
handle('players', () => authed('players'));
handle('player', (id) => authed('player', { id }));
handle('forget', (id) => authed('forget', { method: 'POST', id }));
handle('version', () => app.getVersion());

app.whenReady().then(() => {
  Menu.setApplicationMenu(null);
  win = new BrowserWindow({
    width: 1320, height: 840, minWidth: 980, minHeight: 600, title: 'Epic Admin Panel', backgroundColor: '#0f1115',
    icon: path.join(__dirname, 'icon.png'),
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, nodeIntegration: false },
  });
  win.webContents.setWindowOpenHandler(({ url }) => { if (/^https:\/\//.test(url)) shell.openExternal(url); return { action: 'deny' }; });
  win.loadFile(path.join(__dirname, 'index.html'));
});
app.on('window-all-closed', () => app.quit());
