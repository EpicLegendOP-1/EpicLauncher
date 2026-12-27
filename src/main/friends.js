/*
 * Friends, chat and invites to a player's own world. This file talks to the server (EpicStudios repo,
 * api/launcher/friends.js) and keeps the state that the Friends page of the launcher and of the game show.
 * The game itself never goes through that server: friends connect to each other directly (see friends-link.js).
 *
 * The in-game mod reports about once a second through the bridge which Minecraft version it is and whether its world
 * is open to LAN (game()), and gets the state back. When a join is ready, the game with the right version connects to
 * a port on this PC, where friends-link.js carries the connection to the friend.
 *
 * A world that is open to LAN can be joined by friends without an invite, unless the player turned that off. The game
 * lists such worlds in its own Multiplayer screen, like worlds in the home network. Each has a port on this PC (a
 * "door"); the way to the friend is only made when Minecraft connects there.
 *
 * Nothing is sent before the player accepted the notice that explains this (settings.activityNotice 3; being on the
 * public list of who is online came with 4,
 * being found by the players of the same server, and letting friends in without an invite, with 5).
 */
const path = require('path');
const crypto = require('crypto');
const nodeNet = require('net');
const { net } = require('electron');
const { P, readJson, writeJson } = require('./paths');
const auth = require('./auth');
const activity = require('./activity');
const link = require('./friends-link');

const API = process.env.EPIC_FRIENDS_API || 'https://epicstudios.vercel.app/api/launcher/friends';
const MOJANG = process.env.EPIC_SESSION_SERVER || 'https://sessionserver.mojang.com';
const NOTICE = 3, SHOWN_NOTICE = 4, NEAR_NOTICE = 5;
const FILE = path.join(P.root, 'friends.json');
const KEEP_CHAT = 200, KEEP_NOTES = 20, INVITE_MS = 2 * 3600 * 1000, GAME_GONE_MS = 60000;
// How often to ask for news, in ms. Asking costs the server something, so it is only quick when it matters.
const FAST = 1500, OPEN = 4000, HOSTING = 5000, WAITING = 8000, FRIENDS = 20000, ALONE = 60000;
// How often to say that this player is on the public list (the server forgets them after 5.5 minutes), and to read it.
const SHOW = 150000, ONLINE = 30000;
// How often to say which player of a server this is (the server forgets it after 7 minutes), and to ask about the others.
const STAND = 5 * 60000, NEAR = 15000;
const PROVE_AGAIN = [30000, 2 * 60000, 10 * 60000, 30 * 60000];

let token = null, me = null, signedInAs = '', problem = null;
let lists = { friends: [], requests: [], sent: [], blocked: [] };
let store = { ack: null, chats: {}, unread: {} };
const invites = new Map(); // friend code -> { version, world, at }
const games = new Map(); // process id -> { version, lan, world, at }
let near = [], nearAt = 0, nearOf = '', standAt = 0, standAs = '';
let online = [], onlineAt = 0, showAt = 0, showWas = null, proveAt = 0, proveTries = 0;
// Only for the maker of Epic Client; the server checks that with Mojang's word (mustBeMaker there).
let maker = false, players = { list: [], problem: null, at: 0, busy: false };
const PLAYERS = 5000;
let host = null; // { pid, version, world, port, open: friends may come without an invite, invited: Set, kicked: Set, guests: Map(code -> { sid, state, ping, relay }) }
let join = null; // { from, version, state: 'game' | 'connecting' | 'ready' | 'failed', port, sid, error, answer, door, way: the port behind the door }
const doors = new Map(); // friend code -> { server, port, version }
const notes = []; let noteId = 0;
let timer = null, stopped = true, busyUntil = 0, lookingUntil = 0, talkUntil = 0, listAt = 0, hereAt = 0, hereWas = '';
let onChange = () => {}, launch = async () => {};
let running = Promise.resolve();

const settings = () => readJson(P.settings, {}) || {};
const allowed = () => settings().activityNotice >= NOTICE;
const showing = () => { const s = settings(); return s.activityNotice >= SHOWN_NOTICE && s.friendsHidden !== true; };
/** The same switch: off means that nobody finds this player without the friend code or the name. */
const nearby = () => { const s = settings(); return s.activityNotice >= NEAR_NOTICE && s.friendsHidden !== true; };
/** Friends may join a world that is open to LAN without an invite. */
const welcome = () => { const s = settings(); return s.activityNotice >= NEAR_NOTICE && s.friendsJoin !== false; };
const known = (code) => lists.friends.find((f) => f.code === code);
const nameOf = (code) => (known(code) || lists.requests.find((f) => f.code === code) || { name: 'A player' }).name;
function save() { try { writeJson(FILE, store); } catch (e) { console.warn('friends file', e.message); } }
function changed() { onChange(state()); }
function note(kind, from, text) {
  notes.push({ n: ++noteId, kind, from, name: nameOf(from), text });
  if (notes.length > KEEP_NOTES) notes.shift();
}

// ---- the server
async function post(body) {
  // net.fetch = Chromium networking: follows the PC's proxy and certificate settings
  let r;
  try {
    r = await net.fetch(API, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body), signal: AbortSignal.timeout(15000) });
  } catch { throw new Error('Could not reach Epic Studios. Check your internet.'); }
  const j = await r.json().catch(() => ({}));
  if (!r.ok) throw Object.assign(new Error(j.error || `The friends server answered ${r.status}.`), { status: r.status });
  return j;
}

function selected() {
  const l = auth.publicList();
  return l.accounts.find((a) => a.id === l.selected) || null;
}

async function signIn() {
  if (!allowed()) throw new Error('Accept the privacy notice in Epic Client first.');
  const a = selected();
  if (!a) throw new Error('Add an account first.');
  const { installId, secret } = activity.identity();
  const h = await post({ op: 'hello', installId, secret, account: { name: a.name, uuid: a.id, type: a.type } });
  token = h.token;
  signedInAs = a.id;
  me = { code: h.code, name: a.name, type: a.type, proved: a.type === 'msa' && !h.prove, why: null };
  showAt = 0;
  proveTries = 0;
  if (h.prove) confirm();
}
/** Until Mojang confirmed the account, nobody finds this player by name. Tried again later when it fails. */
async function confirm() {
  const a = selected(), mine = me;
  if (!a || a.type !== 'msa' || a.id !== signedInAs) return;
  proveAt = Infinity;
  const why = await prove(a);
  if (me !== mine) return; // another account by now
  me = { ...me, proved: !why, why };
  proveAt = why ? Date.now() + PROVE_AGAIN[Math.min(proveTries++, PROVE_AGAIN.length - 1)] : 0;
  if (!why) schedule(0);
  changed();
}
/** Shows Mojang, like joining a server does, that this Microsoft account is ours, so friends can find it by name.
 * Returns what went wrong, or null. */
async function prove(a) {
  try {
    const { serverId } = await post({ op: 'prove', token });
    const full = await auth.getLaunchAccount();
    if (full.type !== 'msa' || full.name !== a.name) return 'Sign in to your Microsoft account again.';
    const r = await net.fetch(`${MOJANG}/session/minecraft/join`, { method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ accessToken: full.accessToken, selectedProfile: full.uuid.replace(/-/g, ''), serverId }), signal: AbortSignal.timeout(10000) });
    if (!r.ok) throw new Error(`Mojang answered ${r.status}.`);
    const done = await post({ op: 'proved', token, name: a.name });
    if (done.token && a.id === signedInAs) token = done.token; // this one may be on the public list
    return null;
  } catch (e) { console.warn('friends: account not confirmed,', e.message); return e.message; }
}

async function call(op, body = {}) {
  const a = selected();
  if (!token || (a && a.id !== signedInAs)) await signIn();
  try { return await post({ ...body, op, token }); } catch (e) {
    if (e.status !== 401) throw e;
    await signIn();
    return post({ ...body, op, token });
  }
}

/** Like call(), for what only the maker may do. The server wants Mojang's word from the last 24 hours for that. */
async function makerCall(op, body) {
  try { return await call(op, body); } catch (e) {
    if (e.status !== 428) throw e;
    await confirm();
    return call(op, body);
  }
}
/** Who is on a server right now, while the maker's Kick page is open. */
async function lookAtPlayers() {
  if (!maker || players.busy || Date.now() - players.at < PLAYERS) return;
  players.busy = true;
  try {
    const mine = activity.identity().installId;
    players.list = (await makerCall('players')).players.filter((p) => p.id !== mine);
    players.problem = null;
  } catch (e) { players.problem = e.message; }
  players.at = Date.now();
  players.busy = false;
}

async function refresh() {
  const l = await call('list');
  lists = { friends: l.friends, requests: l.requests, sent: l.sent, blocked: l.blocked };
  maker = !!(l.me && l.me.maker);
  // the game asks at its start, maybe before the first answer (see main.js)
  if ((store.maker || null) !== (maker ? signedInAs : null)) { store.maker = maker ? signedInAs : null; save(); }
  listAt = Date.now();
  // someone who is no friend any more loses the way into this world
  if (host) for (const code of new Set([...host.invited, ...host.guests.keys()])) if (!known(code)) dropGuest(code);
  for (const code of [...invites.keys()]) if (!known(code)) invites.delete(code);
  if (join && !known(join.from)) endJoin();
}

// ---- news
function interval() {
  const now = Date.now();
  if (now < busyUntil) return FAST;
  if (now < lookingUntil || now < talkUntil) return OPEN;
  if (host && (host.invited.size || host.guests.size)) return HOSTING;
  if (host && host.open && lists.friends.length) return WAITING; // someone can knock at any time
  return lists.friends.length || lists.sent.length ? FRIENDS : ALONE;
}
function schedule(ms = interval()) {
  clearTimeout(timer);
  if (!stopped) timer = setTimeout(tick, ms);
}
/** Ask right away and stay quick for a while. */
function hurry(ms = 30000) { busyUntil = Math.max(busyUntil, Date.now() + ms); schedule(0); }

function tick() {
  running = running.then(work, work);
  return running;
}
async function work() {
  try {
    if (!allowed() || !selected()) return;
    const now = Date.now();
    for (const [pid, g] of games) if (now - g.at > GAME_GONE_MS) { games.delete(pid); if (host && host.pid === pid) endHost(); }
    const here = { version: ([...games.values()][0] || {}).version || null, open: !!host, ...(host && host.open ? { join: true, world: host.world } : {}) };
    const body = { ack: store.ack, signals: !!(host || (join && join.state === 'connecting')) };
    if (now - hereAt > 60000 || JSON.stringify(here) !== hereWas) { body.here = here; hereAt = now; hereWas = JSON.stringify(here); }
    const show = showing() && !!me && me.proved;
    if (show ? now - showAt > SHOW : showWas) body.show = show;
    const at = nearby() ? ([...games.values()].find((g) => g.self) || {}).self : null;
    if (at && (at !== standAs || now - standAt > STAND)) body.at = at;
    if (standAs && at !== standAs) body.left = standAs;
    const r = await call('poll', body);
    if (body.at || body.left) { standAs = at || ''; standAt = now; }
    if (body.show !== undefined) { showWas = body.show; showAt = now; }
    let stale = now - listAt > (now < lookingUntil ? 15000 : 5 * 60000);
    for (const e of r.events) { if (event(e)) stale = true; store.ack = e.id; }
    if (r.events.length) save();
    if (stale) await refresh();
    if (now < lookingUntil && now - onlineAt > ONLINE) { online = (await call('online')).online; onlineAt = now; }
    if (me && me.type === 'msa' && !me.proved && now > proveAt) confirm();
    await lookAround(now);
    // names of new requests are only known after the refresh
    for (const e of r.events) announce(e);
    for (const s of r.signals) signal(s).catch((e) => console.warn('friends: signal', e.message));
    problem = null;
    changed();
  } catch (e) {
    if (problem !== e.message) { problem = e.message; changed(); }
  } finally { schedule(problem ? Math.max(interval(), 15000) : interval()); }
}

/** While the game's Friends page is open on a server: who there uses Epic Client. */
async function lookAround(now) {
  const g = [...games.values()].find((x) => x.here && x.here.length);
  if (!g || !nearby()) { near = []; nearOf = ''; return; }
  const of = g.here.join();
  if (now - nearAt < (of === nearOf ? NEAR : 4000)) return;
  nearAt = now;
  nearOf = of;
  near = (await call('near', { ids: g.here })).near;
}

/** Takes in one event; true when the lists have to be read again. */
function event(e) {
  if (e.t === 'chat') {
    addChat(e.from, { me: false, at: e.at, text: String(e.text) });
    talkUntil = Date.now() + 3 * 60000; // the next message often comes soon
    store.unread[e.from] = (store.unread[e.from] || 0) + 1;
    return !known(e.from);
  }
  if (e.t === 'invite') {
    if (Date.now() - e.at < INVITE_MS) invites.set(e.from, { version: e.version, world: e.world, at: e.at });
    return !known(e.from);
  }
  return true;
}
function announce(e) {
  if (e.t === 'request' && lists.requests.some((x) => x.code === e.from)) note('request', e.from, 'wants to be your friend');
  if (e.t === 'accepted' && known(e.from)) note('accepted', e.from, 'is now your friend');
  if (e.t === 'chat' && known(e.from)) note('chat', e.from, e.text);
  if (e.t === 'invite' && known(e.from) && invites.has(e.from)) note('invite', e.from, `invites you to their world (Minecraft ${e.version})`);
}
function addChat(code, m) {
  const l = (store.chats[code] = store.chats[code] || []);
  l.push(m);
  if (l.length > KEEP_CHAT) l.splice(0, l.length - KEEP_CHAT);
}

// ---- a world that is open to friends
function endHost() {
  if (!host) return;
  for (const g of host.guests.values()) link.close(g.sid);
  host = null;
  hereAt = 0;
}
function dropGuest(code) {
  host.invited.delete(code);
  host.kicked.add(code);
  const g = host.guests.get(code);
  if (g) { link.close(g.sid); host.guests.delete(code); }
}

async function signal({ from, data }) {
  const d = JSON.parse(data);
  if (!d || typeof d.sid !== 'string') return;
  if (d.kind === 'offer') {
    if (!host || !known(from) || !(host.invited.has(from) || (host.open && !host.kicked.has(from)))) return call('signal', { to: from, data: { kind: 'no', sid: d.sid } });
    const h = host, old = h.guests.get(from);
    if (old) link.close(old.sid); // they try again
    const g = { sid: d.sid, state: 'connecting', ping: null, relay: false };
    h.guests.set(from, g);
    changed();
    const { iceServers } = await call('ice', { to: from });
    const sdp = await link.answer(d.sid, iceServers, d.sdp, h.port, (s) => {
      if (h.guests.get(from) !== g) return;
      if (s.state === 'closed') h.guests.delete(from); else Object.assign(g, s);
      changed();
    });
    if (host !== h) return link.close(d.sid);
    return call('signal', { to: from, data: { kind: 'answer', sid: d.sid, sdp } });
  }
  if (!join || join.sid !== d.sid) return;
  if (d.kind === 'answer') join.answer(d.sdp);
  if (d.kind === 'no') failJoin(`${nameOf(from)}'s world isn't open to you any more. Ask for an invite.`, from);
}

// ---- going to a friend's world
function endJoin() {
  if (join && join.sid) link.close(join.sid);
  join = null;
}
function failJoin(error, forget) {
  if (!join) return;
  if (join.sid) link.close(join.sid);
  join = { from: join.from, version: join.version, state: 'failed', error };
  if (forget) invites.delete(forget);
  note('failed', join.from, error);
  changed();
}
/** What the addresses that WebRTC found say about someone's internet. A strict router uses another port for everyone it talks to. */
function way(sdp) {
  const seen = [...String(sdp).matchAll(/^a=candidate:.* (\S+) (\d+) typ srflx raddr (\S+) rport (\d+)/gm)];
  if (!seen.length) return / typ relay /.test(sdp) ? 'relay only' : /^a=candidate:.* [0-9a-f]*:[0-9a-f:]+ \d+ typ host/im.test(sdp) ? 'IPv6 only' : 'blocked';
  const ports = new Map();
  for (const [, , port, , own] of seen) ports.set(own, (ports.get(own) || new Set()).add(port));
  return [...ports.values()].some((x) => x.size > 1) ? 'strict router' : 'open';
}
const gameFor = (version) => [...games.values()].find((g) => g.version === version);

/** The world of a friend that needs no invite, or null. */
function openWorld(code) {
  const f = known(code);
  return f && f.open && f.join && f.playing ? { version: f.playing, name: f.world || '' } : null;
}

async function accept(from, instance) {
  const inv = invites.get(from) || openWorld(from);
  if (!inv || !known(from)) throw new Error('That world is closed. Ask for an invite.');
  if (join && ['game', 'connecting'].includes(join.state) && join.from === from) return state();
  endJoin();
  join = { from, version: inv.version, state: 'game' };
  changed();
  if (gameFor(inv.version)) connect();
  else {
    // starts Minecraft; its mod reports in when it is ready, and then the connection is made
    const j = join;
    try { await launch(inv.version, instance); } catch (e) { if (join === j) join = null; changed(); throw e; }
  }
  return state();
}

async function connect() {
  const j = join, from = j.from;
  j.state = 'connecting';
  changed();
  try {
    const { iceServers } = await call('ice', { to: from });
    for (let round = 0; ; round++) {
      if (join !== j) return;
      const sid = crypto.randomBytes(12).toString('hex');
      j.sid = sid;
      const answered = new Promise((res) => { j.answer = res; });
      const sdp = await link.offer(sid, iceServers, (s) => {
        if (join !== j || j.sid !== sid) return;
        if (s.state === 'closed' && j.state === 'ready') { join = null; note('left', from, 'The connection to their world has ended'); }
        else Object.assign(j, { ping: s.ping ?? j.ping, relay: s.relay ?? j.relay });
        changed();
      });
      await call('signal', { to: from, data: { kind: 'offer', sid, sdp } });
      hurry(40000);
      const got = await Promise.race([answered, new Promise((r) => setTimeout(r, 30000))]);
      if (join !== j) return;
      if (!got) return failJoin(`${nameOf(from)} did not answer. Is their world still open?`);
      const port = await link.finish(sid, got);
      if (join !== j) return link.close(sid);
      if (port) { Object.assign(j, { port: j.door || port, way: port, state: 'ready' }); note('ready', from, 'Joining their world'); return changed(); }
      link.close(sid);
      if (round) {
        console.warn('friends: no way to the friend', way(sdp), way(got), JSON.stringify(iceServers).includes('turn:') ? 'with relay' : 'no relay');
        return failJoin(`Your internet and ${nameOf(from)}'s can't connect directly (yours: ${way(sdp)}, theirs: ${way(got)}).`);
      }
    }
  } catch (e) { if (join === j) failJoin(e.message); }
}

// ---- friends' worlds in the Multiplayer screen
/** Keeps a door for every world that the running game can join, while that screen or the Friends page is open. */
function openDoors() {
  for (const [code, d] of doors) {
    const w = openWorld(code);
    if ((w && w.version === d.version && gameFor(d.version)) || (join && join.from === code && join.door)) continue;
    doors.delete(code);
    d.server.close();
  }
  if (Date.now() > lookingUntil) return;
  for (const { code } of lists.friends) {
    const w = openWorld(code);
    if (!w || doors.has(code) || !gameFor(w.version)) continue;
    const d = { server: nodeNet.createServer({ pauseOnConnect: true }, (s) => knock(code, d, s)), port: 0, version: w.version };
    doors.set(code, d);
    d.server.on('error', () => doors.delete(code));
    d.server.listen(0, '127.0.0.1', () => { d.port = d.server.address().port; });
  }
}
/** Minecraft connects to a friend's world. It waits up to 30 seconds for an answer. */
async function knock(code, d, socket) {
  socket.on('error', () => {});
  if (!(join && join.from === code && join.state === 'ready' && join.way)) {
    if (join && join.from === code && join.state === 'connecting') return socket.destroy();
    endJoin();
    join = { from: code, version: d.version, state: 'connecting', door: d.port };
    const j = join;
    await connect();
    if (join !== j || j.state !== 'ready') return socket.destroy();
  }
  const way = nodeNet.connect(join.way, '127.0.0.1');
  for (const s of [socket, way]) s.setNoDelay(true);
  way.on('error', () => {});
  way.on('close', () => socket.destroy());
  socket.on('close', () => way.destroy());
  socket.pipe(way).pipe(socket);
}

// ---- what the pages ask for
const cleanCode = (c) => String(c || '');
const ACTIONS = {
  async add(b) { const r = await call('add', { who: b.who }); await refresh(); hurry(20000); return { ...state(), friendsNow: !!r.friends, later: r.later ? r.name : null }; },
  /** { on }: whether other players see this one on the list of who is online. */
  async show(b) { writeJson(P.settings, { ...settings(), friendsHidden: b.on !== true }); showAt = 0; onlineAt = 0; standAt = 0; schedule(0); changed(); return state(); },
  async prove() { await confirm(); return state(); },
  async accept(b) { await call('accept', { to: b.to }); await refresh(); return state(); },
  async remove(b) { await call('remove', { to: b.to }); forget(b.to); await refresh(); return state(); },
  async block(b) { await call('block', { to: b.to }); forget(b.to); await refresh(); return state(); },
  async unblock(b) { await call('unblock', { to: b.to }); await refresh(); return state(); },
  async chat(b) {
    const m = await call('chat', { to: b.to, text: b.text });
    addChat(b.to, { me: true, at: m.at, text: m.text });
    save();
    hurry(60000); // an answer often comes soon
    return state(b.to);
  },
  async read(b) { if (store.unread[b.to]) { delete store.unread[b.to]; save(); changed(); } return state(b.to); },
  /** { to: [codes] }: invites friends to the open world. */
  async invite(b) {
    if (!host) throw new Error('Open a world first.');
    const h = host;
    const r = await call('invite', { to: (b.to || []).map(cleanCode), version: h.version, world: h.world });
    for (const c of r.invited) { h.invited.add(c); h.kicked.delete(c); }
    hurry(120000);
    return state();
  },
  async join(b) { return accept(cleanCode(b.to), b.instance); },
  async leave() { endJoin(); changed(); return state(); },
  async kick(b) { if (host) dropGuest(b.to); changed(); return state(); },
  /** { on }: whether friends can join a world that is open to LAN without an invite. */
  async open(b) {
    writeJson(P.settings, { ...settings(), friendsJoin: b.on === true });
    if (host) { host.open = welcome(); schedule(0); }
    changed();
    return state();
  },
  /** { id, text }: only for the maker of Epic Client. That player's game leaves its server. */
  async kickout(b) { await makerCall('kickout', { id: String(b.id || ''), text: String(b.text || '').slice(0, 200) }); return state(); },
  async operator(b) { writeJson(P.settings, { ...settings(), friendsMakerOp: b.on === true }); changed(); return state(); },
};
function forget(code) { delete store.chats[code]; delete store.unread[code]; invites.delete(code); save(); }

const stranger = (p) => !['friends', 'requests', 'sent', 'blocked'].some((l) => lists[l].some((f) => f.code === p.code));

/** Everything a Friends page shows; `chat` is the friend whose messages it needs. */
function state(chat) {
  const now = Date.now();
  for (const [c, i] of invites) if (now - i.at > INVITE_MS) invites.delete(c);
  const boss = lists.friends.find((f) => f.owner);
  return {
    allowed: allowed(), problem, me,
    friends: lists.friends.map((f) => ({
      ...f, unread: store.unread[f.code] || 0, invite: invites.get(f.code) || null,
      lan: openWorld(f.code) && { ...openWorld(f.code), port: (doors.get(f.code) || {}).port || 0 },
      invited: !!host && host.invited.has(f.code), guest: (host && host.guests.get(f.code)) || null,
    })),
    online: online.filter(stranger), near: near.filter(stranger), nearby: nearby(),
    showing: showing(),
    requests: lists.requests, sent: lists.sent, blocked: lists.blocked,
    host: host ? { version: host.version, world: host.world, open: host.open } : null,
    maker: boss ? { name: boss.name, uuid: boss.uuid, op: settings().friendsMakerOp !== false } : null,
    ...(maker ? { players: players.list, playersProblem: players.problem, playersKnown: players.at > 0 } : {}),
    join: join ? { from: join.from, name: nameOf(join.from), version: join.version, state: join.state, port: join.port || null, door: !!join.door, ping: join.ping ?? null, relay: !!join.relay, error: join.error || null } : null,
    notes, chat: chat ? { with: chat, messages: (store.chats[chat] || []).slice(-60) } : null,
  };
}

async function action(name, body) {
  if (!Object.hasOwn(ACTIONS, name)) throw new Error('Unknown request');
  if (!allowed()) throw new Error('Accept the privacy notice in Epic Client first.');
  const r = await ACTIONS[name](body || {});
  changed();
  return r;
}

/** A Friends page is open. */
function looking(chat) {
  const first = Date.now() > lookingUntil;
  lookingUntil = Date.now() + 10000;
  if (first) { listAt = 0; schedule(0); }
  return state(chat);
}

/** The mod's report, about once a second: { pid, version, lan: port of its open world or 0, world, private: it was opened
 * by inviting someone, looking, chat, self and here: see nearby players }. */
function game(b) {
  const pid = +b.pid, version = String(b.version || ''), port = +b.lan || 0;
  const fresh = !games.has(pid);
  const uuid = (v) => typeof v === 'string' && /^[0-9a-f-]{32,36}$/i.test(v);
  const was = games.get(pid) || {};
  const here = Array.isArray(b.here) ? b.here.filter(uuid).slice(0, 200).sort() : null;
  games.set(pid, { version, at: Date.now(), self: uuid(b.self) ? b.self : null, here });
  if ((here && !was.here) || (uuid(b.self) ? b.self : null) !== (was.self || null)) schedule(0);
  if (host && host.pid === pid && host.port !== port) endHost();
  // another game opens its world while the one before is silent: that one hangs or is gone
  if (port && host && host.pid !== pid && Date.now() - (games.get(host.pid) || { at: 0 }).at > 5000) endHost();
  if (port > 0 && port < 65536 && !host) {
    host = { pid, version, world: String(b.world || '').slice(0, 60), port, open: b.private !== true && welcome(), invited: new Set(), kicked: new Set(), guests: new Map() };
    schedule(0);
  }
  if (fresh) schedule(0);
  if (join && join.state === 'game' && join.version === version) connect();
  if (b.looking) looking();
  if (b.kicking) lookAtPlayers();
  openDoors();
  if (b.chat && store.unread[b.chat]) { delete store.unread[b.chat]; save(); changed(); }
  return { ...state(b.chat ? String(b.chat) : null), hosting: !!host && host.pid === pid };
}
/** A game has closed. */
function gameClosed(pid) {
  const known = games.delete(pid);
  if (host && host.pid === pid) endHost();
  // it was starting for an invite and never got that far
  if (!known && join && join.state === 'game') return failJoin('Minecraft closed before it was ready.');
  changed();
}

function start(o) {
  ({ onChange, launch } = o);
  store = { ack: null, chats: {}, unread: {}, ...(readJson(FILE, {}) || {}) };
  stopped = false;
  schedule(2000);
}
/** The account or the notice changed. */
function again() { token = null; maker = false; players = { list: [], problem: null, at: 0, busy: false }; listAt = 0; hereAt = 0; if (!stopped) schedule(0); }
async function stop() {
  stopped = true;
  clearTimeout(timer);
  endHost();
  endJoin();
  for (const d of doors.values()) d.server.close();
  doors.clear();
  if (token) await post({ op: 'poll', token, away: true }).catch(() => {});
}

module.exports = { isMaker: () => !!store.maker && store.maker === (selected() || {}).id, start, stop, again, state, action, looking, game, gameClosed };
