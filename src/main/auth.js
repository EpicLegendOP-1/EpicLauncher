const crypto = require('crypto');
const { BrowserWindow, safeStorage } = require('electron');
const { P, readJson, writeJson } = require('./paths');
const { UA } = require('./net');

const CLIENT_ID = '00000000402b5328';
const REDIRECT = 'https://login.live.com/oauth20_desktop.srf';
const SCOPE = 'service::user.auth.xboxlive.com::MBI_SSL';

// ---------- storage ----------
function enc(s) {
  if (!s) return s;
  try { if (safeStorage.isEncryptionAvailable()) return 'enc:' + safeStorage.encryptString(s).toString('base64'); } catch {}
  return s;
}
function dec(s) {
  if (!s || !s.startsWith('enc:')) return s;
  try { return safeStorage.decryptString(Buffer.from(s.slice(4), 'base64')); } catch { return null; }
}
function load() { return readJson(P.accounts, { selected: null, accounts: [] }); }
function save(data) { writeJson(P.accounts, data); }

function publicList() {
  const d = load();
  return {
    selected: d.selected,
    accounts: d.accounts.map((a) => ({ id: a.id, name: a.name, type: a.type })),
  };
}

// ---------- Microsoft flow ----------
function interactiveLogin(parent, { onTop = false } = {}) {
  return new Promise((resolve, reject) => {
    const url = `https://login.live.com/oauth20_authorize.srf?client_id=${CLIENT_ID}&response_type=code` +
      `&scope=${encodeURIComponent(SCOPE)}&redirect_uri=${encodeURIComponent(REDIRECT)}&prompt=select_account`;
    const win = new BrowserWindow({
      width: 520, height: 680, parent, modal: !!parent, title: 'Sign in to Microsoft',
      autoHideMenuBar: true, backgroundColor: '#ffffff',
      webPreferences: { partition: 'msauth-' + Date.now(), nodeIntegration: false, contextIsolation: true },
    });
    let finished = false;
    const check = (u) => {
      if (finished || !u.startsWith(REDIRECT)) return;
      finished = true;
      const q = new URL(u).searchParams;
      win.close();
      if (q.get('code')) resolve(q.get('code'));
      else reject(new Error(q.get('error_description') || q.get('error') || 'Sign in was cancelled'));
    };
    win.webContents.on('will-redirect', (_e, u) => check(u));
    win.webContents.on('did-navigate', (_e, u) => check(u));
    win.webContents.on('will-navigate', (_e, u) => check(u));
    win.on('closed', () => { if (!finished) { finished = true; reject(new Error('Sign in was cancelled')); } });
    if (onTop) { // opened from inside Minecraft: show it above the game
      win.setAlwaysOnTop(true, 'screen-saver');
      win.once('ready-to-show', () => { win.show(); win.focus(); });
      win.webContents.once('did-finish-load', () => { win.show(); win.focus(); });
    }
    win.loadURL(url);
  });
}

async function postForm(url, body) {
  const res = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded', 'User-Agent': UA },
    body: new URLSearchParams(body).toString(),
  });
  const j = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(j.error_description || `Microsoft login failed (${res.status})`);
  return j;
}

async function postJson(url, body, headers = {}) {
  const res = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'User-Agent': UA, ...headers },
    body: JSON.stringify(body),
  });
  const text = await res.text();
  let j = {};
  try { j = JSON.parse(text); } catch {}
  return { ok: res.ok, status: res.status, json: j };
}

const XERR = {
  2148916233: 'This Microsoft account has no Xbox profile. Sign in once at minecraft.net to create one.',
  2148916235: 'Xbox Live is not available in your country.',
  2148916236: 'This account needs adult verification on xbox.com.',
  2148916237: 'This account needs adult verification on xbox.com.',
  2148916238: 'This is a child account. An adult must add it to a Microsoft family first.',
};

async function msTokenToMinecraft(msAccessToken) {
  const xbl = await postJson('https://user.auth.xboxlive.com/user/authenticate', {
    Properties: { AuthMethod: 'RPS', SiteName: 'user.auth.xboxlive.com', RpsTicket: msAccessToken },
    RelyingParty: 'http://auth.xboxlive.com', TokenType: 'JWT',
  });
  if (!xbl.ok) throw new Error(`Xbox Live sign in failed (${xbl.status})`);
  const uhs = xbl.json.DisplayClaims.xui[0].uhs;

  const xsts = await postJson('https://xsts.auth.xboxlive.com/xsts/authorize', {
    Properties: { SandboxId: 'RETAIL', UserTokens: [xbl.json.Token] },
    RelyingParty: 'rp://api.minecraftservices.com/', TokenType: 'JWT',
  });
  if (!xsts.ok) throw new Error(XERR[xsts.json.XErr] || `Xbox security token failed (${xsts.status})`);

  const mc = await postJson('https://api.minecraftservices.com/authentication/login_with_xbox', {
    identityToken: `XBL3.0 x=${uhs};${xsts.json.Token}`,
  });
  if (!mc.ok) throw new Error(`Minecraft sign in failed (${mc.status})`);

  const pr = await fetch('https://api.minecraftservices.com/minecraft/profile', {
    headers: { Authorization: `Bearer ${mc.json.access_token}`, 'User-Agent': UA },
  });
  if (pr.status === 404) throw new Error('This Microsoft account does not own Minecraft: Java Edition.');
  if (!pr.ok) throw new Error(`Could not load Minecraft profile (${pr.status})`);
  const profile = await pr.json();
  return {
    accessToken: mc.json.access_token,
    expiresAt: Date.now() + (mc.json.expires_in || 86400) * 1000 - 60000,
    uuid: profile.id,
    name: profile.name,
    xuid: '0',
  };
}

async function addMicrosoft(parentWin, opts) {
  const code = await interactiveLogin(parentWin, opts);
  const tok = await postForm('https://login.live.com/oauth20_token.srf', {
    client_id: CLIENT_ID, code, grant_type: 'authorization_code', redirect_uri: REDIRECT, scope: SCOPE,
  });
  const mc = await msTokenToMinecraft(tok.access_token);
  const d = load();
  d.accounts = d.accounts.filter((a) => a.id !== mc.uuid);
  d.accounts.push({
    id: mc.uuid, name: mc.name, type: 'msa',
    msRefresh: enc(tok.refresh_token), mcToken: enc(mc.accessToken), mcExpires: mc.expiresAt,
  });
  d.selected = mc.uuid;
  save(d);
  return publicList();
}

function offlineUuid(name) {
  const h = crypto.createHash('md5').update('OfflinePlayer:' + name).digest();
  h[6] = (h[6] & 0x0f) | 0x30;
  h[8] = (h[8] & 0x3f) | 0x80;
  return h.toString('hex');
}

function addOffline(name) {
  name = String(name || '').trim();
  if (!/^[A-Za-z0-9_]{3,16}$/.test(name)) throw new Error('Name must be 3-16 letters, numbers or underscores.');
  const d = load();
  if (!d.accounts.some((a) => a.type === 'msa')) {
    throw new Error('Add a Microsoft account that owns Minecraft first. Offline mode is for playing without internet.');
  }
  const id = offlineUuid(name);
  d.accounts = d.accounts.filter((a) => a.id !== id);
  d.accounts.push({ id, name, type: 'offline' });
  d.selected = id;
  save(d);
  return publicList();
}

function remove(id) {
  const d = load();
  d.accounts = d.accounts.filter((a) => a.id !== id);
  if (d.selected === id) d.selected = d.accounts[0] ? d.accounts[0].id : null;
  save(d);
  return publicList();
}

function select(id) {
  const d = load();
  if (d.accounts.some((a) => a.id === id)) d.selected = id;
  save(d);
  return publicList();
}

/** Returns launch credentials for the selected account, refreshing tokens if needed. */
async function getLaunchAccount() {
  const d = load();
  const a = d.accounts.find((x) => x.id === d.selected);
  if (!a) throw new Error('Add an account first (click the account box at the top right).');
  if (a.type === 'offline') return { name: a.name, uuid: a.id, accessToken: '0', type: 'offline' };
  if (a.mcToken && a.mcExpires > Date.now()) {
    const t = dec(a.mcToken);
    if (t) return { name: a.name, uuid: a.id, accessToken: t, type: 'msa' };
  }
  const refresh = dec(a.msRefresh);
  if (!refresh) throw new Error('Your Microsoft sign in expired. Remove the account and sign in again.');
  const tok = await postForm('https://login.live.com/oauth20_token.srf', {
    client_id: CLIENT_ID, refresh_token: refresh, grant_type: 'refresh_token', redirect_uri: REDIRECT, scope: SCOPE,
  });
  const mc = await msTokenToMinecraft(tok.access_token);
  a.name = mc.name;
  a.msRefresh = enc(tok.refresh_token || refresh);
  a.mcToken = enc(mc.accessToken);
  a.mcExpires = mc.expiresAt;
  save(d);
  return { name: mc.name, uuid: a.id, accessToken: mc.accessToken, type: 'msa' };
}

module.exports = { publicList, addMicrosoft, addOffline, remove, select, getLaunchAccount, offlineUuid };
