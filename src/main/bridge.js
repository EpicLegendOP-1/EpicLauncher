/*
 * Local bridge for the in-game account switcher. Listens on 127.0.0.1 only, on a random
 * port, and needs a random token. Both are written to bridge.json in the launcher folder
 * each time the launcher starts; the game finds that file through EPIC_BRIDGE_FILE, so it
 * keeps working after an update restart. Accounts and their rules stay in auth.js
 * (local accounts can be added on their own, no Microsoft account needed).
 * The Epic Logo mod asks through here who else uses Epic Client (see logo.js).
 * Messages from the maker of Epic Client, and /admin answers, go through here too (see messages.js).
 * So do Epyc and purchases in its Epic Capes menu (see shop.js).
 * Its editor can ask for the mod Iris, which shader packs need.
 * After F2 the game has screenshots copied or uploaded through here (see screenshots.js).
 * The Friends page of the game reports and asks through here (see friends.js).
 * Epic Rewind also sends the frames of a video export through here (see video.js).
 */
const http = require('http');
const path = require('path');
const crypto = require('crypto');
const { P, writeJson } = require('./paths');
const auth = require('./auth');
const logo = require('./logo');
const messages = require('./messages');
const shop = require('./shop');
const screenshots = require('./screenshots');
const video = require('./video');
const friends = require('./friends');
const instances = require('./instances');
const modrinth = require('./modrinth');
const iris = require('./iris');
const videoFolder = require('./video-folder');

const FILE = path.join(P.root, 'bridge.json');

function readBody(req) {
  return new Promise((resolve, reject) => {
    let size = 0; const chunks = [];
    req.on('data', (c) => { size += c.length; if (size > 65536) { reject(new Error('too large')); req.destroy(); } else chunks.push(c); });
    req.on('end', () => { try { resolve(chunks.length ? JSON.parse(Buffer.concat(chunks).toString('utf8')) : {}); } catch { resolve({}); } });
    req.on('error', reject);
  });
}

/** Adds Iris to the instance the game was started from. It works after the next start. */
async function addIris(dir) {
  const same = (a, b) => path.relative(a, b) === '';
  const i = instances.list().find((x) => same(x.dir, String(dir || '')));
  if (!i) throw new Error('Epic Client does not know this version. Add Iris from Discover.');
  if (!iris.find(path.join(i.dir, instances.FOLDERS.mod)).iris) await modrinth.install(i.id, { projectId: iris.IRIS });
  return { added: true };
}

function readBytes(req, max) {
  return new Promise((resolve, reject) => {
    let size = 0; const chunks = [];
    req.on('data', (c) => { size += c.length; if (size > max) { reject(new Error('too large')); req.destroy(); } else chunks.push(c); });
    req.on('end', () => resolve(Buffer.concat(chunks)));
    req.on('error', reject);
  });
}

/** onChange is called after the account list changes, so the launcher window can refresh. */
function start({ onChange = () => {} } = {}) {
  const token = crypto.randomBytes(24).toString('hex');
  let msLoginRunning = false;

  const routes = {
    'GET /accounts': async () => auth.publicList(),
    'POST /accounts/microsoft': async () => {
      if (msLoginRunning) throw new Error('A Microsoft sign-in window is already open.');
      msLoginRunning = true;
      try { return await auth.addMicrosoft(null, { onTop: true }); } finally { msLoginRunning = false; }
    },
    'POST /accounts/offline': async (b) => auth.addOffline(b.name),
    'POST /accounts/remove': async (b) => auth.remove(String(b.id || '')),
    'POST /accounts/use': async (b) => {
      const id = String(b.id || '');
      if (!auth.publicList().accounts.some((a) => a.id === id)) throw new Error('That account is not in Epic Client any more.');
      auth.select(id);
      const a = await auth.getLaunchAccount();
      return { name: a.name, uuid: a.uuid, accessToken: a.accessToken || '0', type: a.type };
    },
  };

  let folderError = null;
  const folder = {
    'GET /video/folder': () => videoFolder.info(),
    // answers right away; the game asks again until the player is done with the window
    'POST /video/folder/pick': () => {
      folderError = null;
      videoFolder.pick(null, true).catch((e) => { folderError = e.message; });
      return videoFolder.info();
    },
    'POST /video/folder/reset': () => { folderError = null; return videoFolder.reset(); },
  };

  video.register();
  const server = http.createServer(async (req, res) => {
    const reply = (status, obj) => { res.writeHead(status, { 'Content-Type': 'application/json' }); res.end(JSON.stringify(obj)); };
    const given = String(req.headers.authorization || '').replace(/^Bearer /, '');
    if (given.length !== token.length || !crypto.timingSafeEqual(Buffer.from(given), Buffer.from(token))) return reply(403, { error: 'Not allowed' });
    const v = req.method === 'POST' && req.url.match(/^\/video\/(start|frame|sound|end|cancel)(?:\/(\d+))?$/);
    if (v) {
      try {
        if (v[1] === 'start') return reply(200, { data: await video.start(await readBody(req)) });
        const bytes = await readBytes(req, video.MAX_FRAME);
        return reply(200, { data: await video[v[1]](v[2], bytes) });
      } catch (e) {
        return reply(200, { error: e.message || 'Something went wrong' });
      }
    }
    const f = folder[`${req.method} ${req.url}`];
    if (f) {
      req.resume();
      try { return reply(200, { data: { ...f(), problem: folderError } }); } catch (e) { return reply(200, { error: e.message || 'Something went wrong' }); }
    }
    if (req.method === 'POST' && req.url === '/iris') {
      try { return reply(200, { data: await addIris((await readBody(req)).dir) }); } catch (e) { return reply(200, { error: e.message || 'Something went wrong' }); }
    }
    if (req.method === 'POST' && req.url === '/logo') {
      try { return reply(200, { data: await logo.ask(await readBody(req)) }); } catch (e) { return reply(200, { error: e.message || 'Something went wrong' }); }
    }
    if (req.method === 'POST' && req.url === '/messages') {
      try { return reply(200, { data: await messages.send(await readBody(req)) }); } catch (e) { return reply(200, { error: e.message || 'Something went wrong' }); }
    }
    if (req.method === 'POST' && req.url === '/shop') {
      try { return reply(200, { data: await shop.ask(await readBody(req)) }); } catch (e) { return reply(200, { error: e.message || 'Something went wrong' }); }
    }
    if (req.method === 'POST' && req.url === '/screenshot') {
      try { return reply(200, { data: await screenshots.ask(await readBody(req)) }); } catch (e) { return reply(200, { error: e.message || 'Something went wrong' }); }
    }
    const fr = req.method === 'POST' && req.url.match(/^\/friends\/(\w+)$/);
    if (fr) {
      try {
        const body = await readBody(req);
        return reply(200, { data: fr[1] === 'game' ? friends.game(body) : await friends.action(fr[1], body) });
      } catch (e) { return reply(200, { error: e.message || 'Something went wrong' }); }
    }
    const route = routes[`${req.method} ${req.url}`];
    if (!route) return reply(404, { error: 'Unknown request' });
    try {
      const body = req.method === 'POST' ? await readBody(req) : {};
      const data = await route(body);
      if (req.method === 'POST') onChange();
      reply(200, { data });
    } catch (e) {
      reply(200, { error: e.message || 'Something went wrong' });
    }
  });
  server.listen(0, '127.0.0.1', () => {
    try { writeJson(FILE, { port: server.address().port, token }); } catch (e) { console.warn('bridge file', e.message); }
  });
  server.on('error', (e) => console.warn('account bridge', e.message));
  return { file: FILE, close: () => server.close() };
}

module.exports = { start, FILE };
