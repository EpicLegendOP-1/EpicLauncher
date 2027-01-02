/*
 * The connection between two friends: a WebRTC data channel per Minecraft connection. WebRTC finds the shortest way by
 * itself (inside the home network, IPv6, or straight through both routers), is always encrypted, and only uses a relay
 * when the server names one and nothing else works. It lives in a hidden page, because that is where Electron has it.
 */
const path = require('path');
const { BrowserWindow, ipcMain } = require('electron');

const GONE_MS = 30000;
let win = null, opening = null, closing = null, nextCall = 1;
const calls = new Map(); // call number -> { resolve, reject }
const links = new Map(); // sid -> listener

ipcMain.on('link:reply', (e, { id, data, error }) => {
  if (!win || e.sender !== win.webContents || !calls.has(id)) return;
  const c = calls.get(id);
  calls.delete(id);
  if (error) c.reject(new Error(error)); else c.resolve(data);
});
ipcMain.on('link:state', (e, { sid, ...s }) => {
  if (!win || e.sender !== win.webContents) return;
  const l = links.get(sid);
  if (s.state === 'closed') forget(sid);
  if (l) l(s);
});

function gone() {
  win = null; opening = null;
  for (const c of calls.values()) c.reject(new Error('The connection stopped.'));
  calls.clear();
  const l = [...links.values()];
  links.clear();
  for (const f of l) f({ state: 'closed' });
}
function open() {
  clearTimeout(closing);
  if (!opening) {
    win = new BrowserWindow({
      show: false,
      // no page is loaded from anywhere; the preload script does everything and needs Node for the sockets
      webPreferences: { preload: path.join(__dirname, 'friends-page.js'), backgroundThrottling: false, contextIsolation: true, sandbox: false },
    });
    win.on('closed', gone);
    win.webContents.on('render-process-gone', () => { if (win) win.destroy(); });
    opening = win.loadFile(path.join(__dirname, '..', 'renderer', 'link.html'));
  }
  return opening;
}
function forget(sid) {
  links.delete(sid);
  clearTimeout(closing);
  if (!links.size) closing = setTimeout(() => { if (!links.size && win) win.destroy(); }, GONE_MS);
}

async function ask(what, data) {
  await open();
  return new Promise((resolve, reject) => {
    if (!win || win.isDestroyed()) return reject(new Error('The connection stopped.'));
    const id = nextCall++;
    calls.set(id, { resolve, reject });
    win.webContents.send('link:do', { id, what, data });
  });
}

/** Guest, step 1. Returns what the host needs to know. listen({ state, ping, relay }) hears about the connection. */
function offer(sid, iceServers, listen) { links.set(sid, listen); return ask('offer', { sid, iceServers }); }
/** Host: answers a guest and leads their connections to the world on this port. */
function answer(sid, iceServers, sdp, port, listen) { links.set(sid, listen); return ask('answer', { sid, iceServers, sdp, port }); }
/** Guest, step 2. Returns the port on this PC that leads to the friend's world, or 0 when there is no way to them. */
const finish = (sid, sdp) => ask('finish', { sid, sdp });
/** Both, when there is no direct way: through our server. o: { url, ticket, key, port: of the world, for the host }. The guest gets a port. */
function tunnel(sid, o, listen) { links.set(sid, listen); return ask('tunnel', { sid, ...o }); }
function close(sid) {
  if (!links.has(sid)) return;
  forget(sid);
  if (win) ask('close', { sid }).catch(() => {});
}

/** Someone may connect soon: starts the hidden page and looks for the router, which both take a moment. */
function prepare() {
  const idle = !links.size;
  ask('prepare', {}).catch(() => {});
  if (idle) { clearTimeout(closing); closing = setTimeout(() => { if (!links.size && win) win.destroy(); }, 3 * 60000); }
}

module.exports = { prepare, offer, answer, finish, tunnel, close };
