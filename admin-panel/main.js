// Epic Admin Panel - see Epic Launcher players (online status, instances, mods).
// Local owner login (username, password, two security answers), checked on the server.
const { app, BrowserWindow, ipcMain, safeStorage, shell, Menu, net } = require('electron');
const path = require('path');
const fs = require('fs');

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
  // Chromium networking (net.fetch) uses Windows' proxy settings and certificate store, so it also works
  // behind antivirus HTTPS scanning or a proxy, where Node's fetch fails with "fetch failed".
  let r;
  try {
    r = await net.fetch(url, { method, headers, body: body ? JSON.stringify(body) : undefined, signal: AbortSignal.timeout(20000) });
  } catch (e) {
    const why = (e && e.cause && (e.cause.code || e.cause.message)) || (e && e.message) || 'network error';
    throw new Error(`Can't reach the Epic Studios server (${why}). Check your internet connection and try again.`);
  }
  const j = await r.json().catch(() => ({}));
  if (!r.ok) throw Object.assign(new Error(j.error || `Server error (${r.status})`), { status: r.status });
  return j;
}

async function serverLogin(creds) {
  const j = await apiCall('login', { method: 'POST', body: creds });
  session = { token: j.session, name: j.name, expires: Date.now() + j.expiresIn * 1000 - 60000 };
  save({ session: enc(JSON.stringify(session)) }); // only the 12-hour session is kept, never the password
  return { name: session.name };
}

/** Use the saved session if it is still valid. */
async function resume() {
  const d = load();
  if (!session && d.session) { try { session = JSON.parse(dec(d.session)); } catch {} }
  if (session && session.expires > Date.now()) return { name: session.name };
  session = null;
  return null;
}

async function authed(action, opts = {}) {
  if (!session) await resume();
  if (!session) throw Object.assign(new Error('Sign in again.'), { status: 401 });
  try { return await apiCall(action, { ...opts, token: session.token }); } catch (e) {
    if (e.status === 401) { session = null; save({}); }
    throw e;
  }
}

function handle(name, fn) {
  ipcMain.handle(name, async (_e, ...a) => { try { return { ok: true, data: await fn(...a) }; } catch (e) { return { ok: false, error: e.message, status: e.status }; } });
}
handle('resume', () => resume().catch(() => null));
handle('signIn', (creds) => serverLogin(creds));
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
