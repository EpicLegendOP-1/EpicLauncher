// Microsoft -> Xbox -> Minecraft sign in for the admin panel (same flow as Epic Launcher).
const { BrowserWindow } = require('electron');

const CLIENT_ID = '00000000402b5328';
const REDIRECT = 'https://login.live.com/oauth20_desktop.srf';
const SCOPE = 'service::user.auth.xboxlive.com::MBI_SSL';
const UA = 'EpicAdminPanel/1.0';

function interactiveLogin(parent) {
  return new Promise((resolve, reject) => {
    const url = `https://login.live.com/oauth20_authorize.srf?client_id=${CLIENT_ID}&response_type=code` +
      `&scope=${encodeURIComponent(SCOPE)}&redirect_uri=${encodeURIComponent(REDIRECT)}&prompt=select_account`;
    const win = new BrowserWindow({
      width: 520, height: 680, parent, modal: !!parent, title: 'Sign in to Microsoft', autoHideMenuBar: true, backgroundColor: '#ffffff',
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
    win.loadURL(url);
  });
}

async function postForm(url, body) {
  const res = await fetch(url, { method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded', 'User-Agent': UA }, body: new URLSearchParams(body).toString() });
  const j = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(j.error_description || `Microsoft sign in failed (${res.status})`);
  return j;
}
async function postJson(url, body) {
  const res = await fetch(url, { method: 'POST', headers: { 'Content-Type': 'application/json', Accept: 'application/json', 'User-Agent': UA }, body: JSON.stringify(body) });
  const j = await res.json().catch(() => ({}));
  return { ok: res.ok, status: res.status, json: j };
}

async function msToMinecraftToken(msAccessToken) {
  const xbl = await postJson('https://user.auth.xboxlive.com/user/authenticate', {
    Properties: { AuthMethod: 'RPS', SiteName: 'user.auth.xboxlive.com', RpsTicket: msAccessToken }, RelyingParty: 'http://auth.xboxlive.com', TokenType: 'JWT',
  });
  if (!xbl.ok) throw new Error(`Xbox Live sign in failed (${xbl.status})`);
  const uhs = xbl.json.DisplayClaims.xui[0].uhs;
  const xsts = await postJson('https://xsts.auth.xboxlive.com/xsts/authorize', {
    Properties: { SandboxId: 'RETAIL', UserTokens: [xbl.json.Token] }, RelyingParty: 'rp://api.minecraftservices.com/', TokenType: 'JWT',
  });
  if (!xsts.ok) throw new Error(`Xbox security token failed (${xsts.status})`);
  const mc = await postJson('https://api.minecraftservices.com/authentication/login_with_xbox', { identityToken: `XBL3.0 x=${uhs};${xsts.json.Token}` });
  if (!mc.ok) throw new Error(`Minecraft sign in failed (${mc.status})`);
  return mc.json.access_token;
}

/** Interactive sign in. Returns { refreshToken, minecraftToken }. */
async function signIn(parent) {
  const code = await interactiveLogin(parent);
  const tok = await postForm('https://login.live.com/oauth20_token.srf', { client_id: CLIENT_ID, code, grant_type: 'authorization_code', redirect_uri: REDIRECT, scope: SCOPE });
  return { refreshToken: tok.refresh_token, minecraftToken: await msToMinecraftToken(tok.access_token) };
}

/** Silent sign in with a saved refresh token. */
async function refresh(refreshToken) {
  const tok = await postForm('https://login.live.com/oauth20_token.srf', { client_id: CLIENT_ID, refresh_token: refreshToken, grant_type: 'refresh_token', redirect_uri: REDIRECT, scope: SCOPE });
  return { refreshToken: tok.refresh_token || refreshToken, minecraftToken: await msToMinecraftToken(tok.access_token) };
}

module.exports = { signIn, refresh };
