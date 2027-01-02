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
 * "door"). The way to the friend is made as soon as the player looks at that screen or at the Friends page, so joining is
 * instant (see wayTo and warmUp); until Minecraft uses it, the host sees nobody in their world.
 *
 * Nothing is sent before the player accepted the notice that explains this (settings.activityNotice 3; being on the
 * public list of who is online came with 4,
 * being found by the players of the same server, and letting friends in without an invite, with 5; friends seeing the
 * server the player is on with 7).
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
const NOTICE = 3, SHOWN_NOTICE = 4, NEAR_NOTICE = 5, SERVER_NOTICE = 7;
const FILE = path.join(P.root, 'friends.json');
const RELAY = API.replace(/^http/, 'ws').replace(/friends$/, 'relay');
const KEEP_CHAT = 200, KEEP_NOTES = 20, INVITE_MS = 2 * 3600 * 1000, GAME_GONE_MS = 60000;
// How often to ask for news, in ms. Asking costs the server something, so it is only quick when it matters.
const FAST = 1500, OPEN = 4000, HOSTING = 5000, WAITING = 8000, FRIENDS = 20000, ALONE = 60000;
// While two players find each other. This only asks for that, which costs the server a single command.
const DIALING = 800, KNOCKS = 3000;
// Ways to friends that wait for the player to press Join: how many, how long after the last look, and when to try again.
const WARM = 3, WARM_MS = 2 * 60000, AGAIN_MS = 60000, ICE_MS = 20 * 60000;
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
let join = null; // { from, version, state: 'game' | 'connecting' | 'ready' | 'failed', port, error, door, way }
const ways = new Map(); // friend code -> { code, version, state: 'connecting' | 'ready' | 'failed', sid, port, ping, relay, error, at, done, answer }
let visit = null; // { from, address, version, at }: a server that a game which is starting has to go to
const doors = new Map(); // friend code -> { server, port, version }
const notes = []; let noteId = 0;
let timer = null, stopped = true, busyUntil = 0, lookingUntil = 0, talkUntil = 0, listAt = 0, hereAt = 0, hereWas = '';
let ice = null, iceAt = 0, relay = null; // relay: what the server says about it, only for the maker
let fullAt = 0, onlyKnocks = false, placeWas = '';
let onChange = () => {}, launch = async () => {}, place = () => null;
let running = Promise.resolve();

const settings = () => readJson(P.settings, {}) || {};
const allowed = () => settings().activityNotice >= NOTICE;
const showing = () => { const s = settings(); return s.activityNotice >= SHOWN_NOTICE && s.friendsHidden !== true; };
/** The same switch: off means that nobody finds this player without the friend code or the name. */
const nearby = () => { const s = settings(); return s.activityNotice >= NEAR_NOTICE && s.friendsHidden !== true; };
/** Friends may join a world that is open to LAN without an invite. */
const welcome = () => { const s = settings(); return s.activityNotice >= NEAR_NOTICE && s.friendsJoin !== false; };
/** The server the player is on, when their friends may see it: { address, version } */
const myPlace = () => { const s = settings(); return s.activityNotice >= SERVER_NOTICE && s.friendsServer !== false ? place() : null; };
/** Two launchers may connect while the friend only looks at the open world. */
const mayWarm = () => settings().activityNotice >= SERVER_NOTICE;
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
  for (const code of [...ways.keys()]) if (!known(code)) dropWay(code);
}

// ---- news
function interval() {
  const now = Date.now();
  if (now < busyUntil) return FAST;
  if (now < lookingUntil || now < talkUntil) return OPEN;
  if (hears()) return FRIENDS; // whoever knocks is heard in between
  if (host && (host.invited.size || host.guests.size)) return HOSTING;
  if (host && host.open && lists.friends.length) return WAITING; // someone can knock at any time
  return lists.friends.length || lists.sent.length ? FRIENDS : ALONE;
}
/** Friends who are online can come into this world. */
const hears = () => !!host && (host.invited.size > 0 || (host.open && lists.friends.some((f) => f.online)));
/** Someone may want to reach this player, or the other way round: how often to look for that in between, or 0. */
function knocks() {
  if ([...ways.values()].some((w) => w.state === 'connecting')) return DIALING;
  return hears() ? KNOCKS : 0;
}
function schedule(ms) {
  clearTimeout(timer);
  onlyKnocks = false;
  if (ms === undefined) {
    ms = Math.max(0, fullAt + interval() - Date.now());
    const k = knocks();
    if (k && k < ms) { ms = k; onlyKnocks = true; }
  }
  if (!stopped) timer = setTimeout(tick, ms);
}
/** Ask right away and stay quick for a while. */
function hurry(ms = 30000) { busyUntil = Math.max(busyUntil, Date.now() + ms); schedule(0); }

function tick() {
  const quick = onlyKnocks;
  running = running.then(() => work(quick), () => work(quick));
  return running;
}
function hear(signals) { for (const s of signals) signal(s).catch((e) => console.warn('friends: signal', e.message)); }
async function work(quick) {
  try {
    if (!allowed() || !selected()) return;
    const now = Date.now();
    if (quick && token && (selected() || {}).id === signedInAs) return hear((await call('poll', { quick: true })).signals);
    fullAt = now;
    for (const [pid, g] of games) if (now - g.at > GAME_GONE_MS) { games.delete(pid); if (host && host.pid === pid) endHost(); }
    tidyWays();
    const at0 = games.size ? myPlace() : null;
    const here = { version: (at0 && at0.version) || ([...games.values()][0] || {}).version || null, open: !!host, ...(host && mayWarm() ? { early: true } : {}), ...(host && host.open ? { join: true, world: host.world } : {}), ...(at0 ? { server: at0.address } : {}) };
    const body = { ack: store.ack, signals: !!(host || knocks()) };
    if (now - hereAt > 60000 || JSON.stringify(here) !== hereWas) { body.here = here; hereAt = now; hereWas = JSON.stringify(here); }
    const show = showing() && !!me && me.proved;
    if (show ? now - showAt > SHOW : showWas) body.show = show;
    const at = nearby() ? ([...games.values()].find((g) => g.self) || {}).self : null;
    if (at && (at !== standAs || now - standAt > STAND)) body.at = at;
    if (standAs && at !== standAs) body.left = standAs;
    const r = await call('poll', body);
    if (body.at || body.left) { standAs = at || ''; standAt = now; }
    if (body.show !== undefined) { showWas = body.show; showAt = now; }
    if (listAt) hear(r.signals); // nobody waits longer than needed
    const first = !listAt;
    let stale = now - listAt > (now < lookingUntil ? 10000 : host ? 2 * 60000 : 5 * 60000);
    for (const e of r.events) { if (event(e)) stale = true; store.ack = e.id; }
    if (r.events.length) save();
    if (stale) await refresh();
    if (now < lookingUntil && now - onlineAt > ONLINE) { online = (await call('online')).online; onlineAt = now; }
    if (me && me.type === 'msa' && !me.proved && now > proveAt) confirm();
    await lookAround(now);
    // names of new requests are only known after the refresh
    for (const e of r.events) announce(e);
    if (first) hear(r.signals);
    warmUp();
    problem = null;
    changed();
  } catch (e) {
    if (problem !== e.message) { problem = e.message; changed(); }
  } finally { schedule(problem ? Math.max(interval(), 15000) : undefined); }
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
  if (d.kind === 'offer' || d.kind === 'tunnel') {
    if (!host || !known(from) || !(host.invited.has(from) || (host.open && !host.kicked.has(from)))) return call('signal', { to: from, data: { kind: 'no', sid: d.sid } });
    const h = host, old = h.guests.get(from);
    if (old) link.close(old.sid); // they try again
    const g = { sid: d.sid, state: 'connecting', ping: null, relay: false, early: d.early === true, playing: false };
    h.guests.set(from, g);
    changed();
    const listen = (s) => {
      if (h.guests.get(from) !== g) return;
      if (s.state === 'closed') h.guests.delete(from); else Object.assign(g, s);
      changed();
    };
    if (d.kind === 'tunnel') {
      const own = half(), key = own.meet(d.key, d.sid);
      const { ticket } = await call('tunnel', { to: from, sid: d.sid });
      if (host !== h || h.guests.get(from) !== g) return;
      await link.tunnel(d.sid, { url: RELAY, ticket, key, port: h.port }, listen);
      return call('signal', { to: from, data: { kind: 'answer', sid: d.sid, key: own.key } });
    }
    const iceServers = await iceFor(from);
    const sdp = await link.answer(d.sid, iceServers, d.sdp, h.port, listen);
    if (host !== h) return link.close(d.sid);
    return call('signal', { to: from, data: { kind: 'answer', sid: d.sid, sdp, tunnel: true } });
  }
  const w = ways.get(from);
  if (!w || w.sid !== d.sid) return;
  if (d.kind === 'answer') w.answer(d);
  if (d.kind === 'no') { invites.delete(from); endWay(w, `${nameOf(from)}'s world isn't open to you any more. Ask for an invite.`); }
}

/** The servers that help two PCs find each other. They are the same for every friend. */
async function iceFor(code) {
  if (!ice || Date.now() - iceAt > ICE_MS) { ice = (await call('ice', { to: code })).iceServers; iceAt = Date.now(); }
  return ice;
}

/** One half of a key. Together with the friend's half, which comes through the server, both get a key that a server which only passes them on doesn't know. */
function half() {
  const { publicKey, privateKey } = crypto.generateKeyPairSync('x25519');
  return {
    key: publicKey.export({ type: 'spki', format: 'der' }).toString('base64'),
    meet(theirs, sid) {
      const publicKey = crypto.createPublicKey({ key: Buffer.from(String(theirs), 'base64'), type: 'spki', format: 'der' });
      return Buffer.from(crypto.hkdfSync('sha256', crypto.diffieHellman({ privateKey, publicKey }), sid, 'epic-tunnel', 32));
    },
  };
}
const FULL = 'No direct way was found, and our server has reached its limit for now. Try again tomorrow.';

// ---- ways to friends
function dropWay(code) {
  const w = ways.get(code);
  if (!w) return;
  ways.delete(code);
  link.close(w.sid);
}
function endWay(w, error) {
  if (ways.get(w.code) !== w || w.state !== 'connecting') return;
  link.close(w.sid);
  Object.assign(w, { state: 'failed', error, at: Date.now() });
  w.end();
}
/** The connection to a friend's world: the one that is there already, or a new one.
 * early: the host shows the player only once their game comes. wanted: the player pressed Join. */
function wayTo(code, version, early, wanted) {
  const old = ways.get(code);
  if (old && old.state !== 'failed') { old.wanted = old.wanted || wanted; return old; }
  const w = { code, version, wanted, blocked: (old && old.blocked) || null, state: 'connecting', sid: null, port: 0, ping: null, relay: false, error: null, at: Date.now(), early };
  w.done = new Promise((r) => { w.end = r; });
  ways.set(code, w);
  reach(w).catch((e) => endWay(w, e.message));
  return w;
}
async function reach(w) {
  const from = w.code, on = () => ways.get(from) === w && w.state === 'connecting';
  const begin = () => {
    const sid = w.sid = crypto.randomBytes(12).toString('hex');
    const answered = new Promise((res) => { w.answer = res; });
    const listen = (s) => {
      if (ways.get(from) !== w || w.sid !== sid) return;
      if (s.state === 'closed' && w.state === 'ready') {
        ways.delete(from);
        if (join && join.way === w) { join = null; note('left', from, s.full ? FULL : 'The connection to their world has ended'); }
      } else { if (s.full) w.full = true; w.ping = s.ping ?? w.ping; w.relay = s.relay ?? w.relay; }
      changed();
    };
    /** Sends this to the host and waits for the answer. */
    const say = async (data) => {
      await call('signal', { to: from, data: { ...data, sid, ...(w.early ? { early: true } : {}) } });
      schedule();
      const got = await Promise.race([answered, w.done, new Promise((r) => setTimeout(r, 30000))]);
      if (on() && !got) endWay(w, `${nameOf(from)} did not answer. Is their world still open?`);
      return got;
    };
    return { sid, listen, say };
  };
  const arrived = (port) => { Object.assign(w, { port, state: 'ready', at: Date.now() }); w.end(); changed(); };

  // directly, unless that failed a moment ago
  if (!w.blocked) {
    const iceServers = await iceFor(from);
    for (let round = 0; on(); round++) {
      const { sid, listen, say } = begin();
      const sdp = await link.offer(sid, iceServers, listen);
      if (!on()) return link.close(sid);
      const got = await say({ kind: 'offer', sdp });
      if (!on()) return;
      const port = await link.finish(sid, got.sdp);
      if (!on()) return link.close(sid);
      if (port) return arrived(port);
      link.close(sid);
      // while the player waits there is no second try when our server can carry it
      if (!round && !(got.tunnel && w.wanted)) continue;
      console.warn('friends: no way to the friend', way(sdp), way(got.sdp), JSON.stringify(iceServers).includes('turn:') ? 'with relay' : 'no relay');
      w.blocked = { why: noWay(nameOf(from), sdp, got.sdp), tunnel: got.tunnel === true };
      break;
    }
  }
  if (!on()) return;
  // our server only carries what is really played, so not before the player pressed Join
  if (!w.wanted) return endWay(w, w.blocked.why);
  if (!w.blocked.tunnel) return endWay(w, `No direct way to ${nameOf(from)} was found. It should work once they update Epic Client.`);
  const { sid, listen, say } = begin(), own = half();
  const [{ ticket }, got] = await Promise.all([call('tunnel', { to: from, sid }), say({ kind: 'tunnel', key: own.key })]);
  if (!on()) return;
  const port = await link.tunnel(sid, { url: RELAY, ticket, key: own.meet(got.key, sid) }, listen);
  if (!on()) return link.close(sid);
  if (port) return arrived(port);
  link.close(sid);
  endWay(w, w.full ? FULL : w.blocked.why);
}
/** Connects to the worlds this player can join right now, while they look at them. */
function warmUp() {
  if (Date.now() > lookingUntil || host || !mayWarm()) return;
  let n = [...ways.values()].filter((w) => w.state !== 'failed').length;
  for (const f of lists.friends) {
    const w = invites.get(f.code) || openWorld(f.code);
    if (n >= WARM || !w || !f.early || !f.open || ways.has(f.code) || !gameFor(w.version)) continue;
    n++;
    wayTo(f.code, w.version, true);
  }
}
/** Closes what nobody uses any more. */
function tidyWays() {
  const now = Date.now();
  for (const [code, w] of ways) {
    if (join && join.from === code && join.state !== 'failed') continue;
    if (w.state === 'failed' ? now - w.at > AGAIN_MS : now > lookingUntil + WARM_MS || !(invites.has(code) || openWorld(code))) dropWay(code);
  }
}

// ---- going to a friend's world
function endJoin() {
  if (!join) return;
  const w = ways.get(join.from);
  join = null;
  // a host before 1.6.3 sees whoever is connected as being in the world, so there it ends now
  if (w && !(known(w.code) || {}).early) dropWay(w.code);
}
function failJoin(error) {
  if (!join) return;
  join = { from: join.from, version: join.version, state: 'failed', error };
  note('failed', join.from, error);
  changed();
}
/** The ports that routers opened (see friends-page.js). They don't come from WebRTC and say nothing about the router. */
const ROUTERS = /^a=candidate:777[78] .*$/gm;
/** What the addresses that WebRTC found say about someone's internet. A strict router uses another port for everyone it talks to. */
function way(sdp) {
  const seen = [...String(sdp).replace(ROUTERS, '').matchAll(/^a=candidate:.* (\S+) (\d+) typ srflx raddr (\S+) rport (\d+)/gm)];
  if (!seen.length) return / typ relay /.test(sdp) ? 'relay only' : /^a=candidate:.* [0-9a-f]*:[0-9a-f:]+ \d+ typ host/im.test(sdp) ? 'IPv6 only' : 'blocked';
  const ports = new Map();
  for (const [, , port, , own] of seen) ports.set(own, (ports.get(own) || new Set()).add(port));
  return [...ports.values()].some((x) => x.size > 1) ? 'strict router' : 'open';
}
/** Why two PCs found no way to each other, for the player. */
function noWay(name, mine, theirs) {
  const outside = (sdp) => [...String(sdp).replace(ROUTERS, '').matchAll(/^a=candidate:\S+ \d+ \S+ \d+ (\S+) \d+ typ srflx/gm)].map((m) => m[1]);
  const shared = outside(mine);
  if (outside(theirs).some((a) => shared.includes(a))) return `You and ${name} share one internet address, which blocks a direct connection.`;
  const a = way(mine), b = way(theirs);
  if (a === 'open' && b === 'open') return `No direct way to ${name} was found. A firewall or your providers may block it.`;
  return `Your internet and ${name}'s can't connect directly (yours: ${a}, theirs: ${b}).`;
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
  const w = wayTo(from, inv.version, !!known(from).early, true);
  if (gameFor(inv.version)) {
    const c = connect();
    if (w.state === 'ready') await c;
  } else {
    // starts Minecraft; meanwhile the way to the friend is made, and its mod reports in when it is ready
    const j = join;
    try { await launch(inv.version, instance); } catch (e) { if (join === j) join = null; changed(); throw e; }
  }
  return state();
}

async function connect() {
  const j = join;
  j.state = 'connecting';
  j.way = wayTo(j.from, j.version, !!(known(j.from) || {}).early, true);
  changed();
  await j.way.done;
  if (join !== j) return;
  if (j.way.state !== 'ready') return failJoin(j.way.error || 'The connection stopped.');
  Object.assign(j, { port: j.door || j.way.port, state: 'ready' });
  note('ready', j.from, 'Joining their world');
  changed();
}

// ---- friends on a server
/** Goes to the server a friend is on, with a running game of that version or a new one. */
async function goTo(from, instance) {
  const f = known(from);
  if (!f || !f.server || !f.playing) throw new Error('Your friend is not on a server any more.');
  const v = visit = { from, address: f.server, version: f.playing, at: Date.now() };
  if (gameFor(v.version)) return state(); // its next report takes it along
  try { await launch(v.version, instance); } catch (e) { if (visit === v) visit = null; throw e; }
  return state();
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
  if (!(join && join.from === code && join.state === 'ready')) {
    if (join && join.from !== code) endJoin();
    join = { from: code, version: d.version, state: 'connecting', door: d.port };
    const j = join;
    await connect();
    if (join !== j || j.state !== 'ready') return socket.destroy();
  }
  const way = nodeNet.connect(join.way.port, '127.0.0.1');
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
  /** { to }: to the server a friend is on. */
  async visit(b) { return goTo(cleanCode(b.to), b.instance); },
  /** { on }: whether friends see which server this player is on. */
  async place(b) { writeJson(P.settings, { ...settings(), friendsServer: b.on === true }); schedule(0); return state(); },
  /** Only for the maker of Epic Client: how the relay is, or { key, token } to set it up. */
  async relay(b) {
    relay = (await makerCall('relay', b.key || b.token ? { turnId: String(b.key || ''), turnToken: String(b.token || '') } : {})).relay;
    ice = null;
    return state();
  },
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

/** A friend in this world. Someone who is only ready to join isn't there yet. */
function guestOf(code) {
  const g = host && host.guests.get(code);
  return g && (g.playing || !g.early) ? { state: g.playing ? 'connected' : g.state, ping: g.ping, relay: g.relay } : null;
}

/** Everything a Friends page shows; `chat` is the friend whose messages it needs. */
function state(chat) {
  const now = Date.now();
  for (const [c, i] of invites) if (now - i.at > INVITE_MS) invites.delete(c);
  const boss = lists.friends.find((f) => f.owner);
  const mine = String((games.size && (place() || {}).address) || '').toLowerCase().replace(/\.?(:25565)?$/, '');
  return {
    allowed: allowed(), problem, me,
    friends: lists.friends.map((f) => ({
      ...f, unread: store.unread[f.code] || 0, invite: invites.get(f.code) || null,
      lan: openWorld(f.code) && { ...openWorld(f.code), port: (doors.get(f.code) || {}).port || 0 },
      server: f.server && f.playing ? { address: f.server, version: f.playing, here: f.server === mine } : null,
      invited: !!host && host.invited.has(f.code), guest: guestOf(f.code),
    })),
    sharesServer: settings().activityNotice >= SERVER_NOTICE && settings().friendsServer !== false,
    online: online.filter(stranger), near: near.filter(stranger), nearby: nearby(),
    showing: showing(),
    requests: lists.requests, sent: lists.sent, blocked: lists.blocked,
    host: host ? { version: host.version, world: host.world, open: host.open } : null,
    maker: boss ? { name: boss.name, uuid: boss.uuid, op: settings().friendsMakerOp !== false } : null,
    ...(maker ? { players: players.list, playersProblem: players.problem, playersKnown: players.at > 0, relay } : {}),
    join: join ? { from: join.from, name: nameOf(join.from), version: join.version, state: join.state, port: join.port || null, door: !!join.door, ping: join.way ? join.way.ping : null, relay: !!(join.way && join.way.relay), error: join.error || null } : null,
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
    if (lists.friends.length) { link.prepare(); iceFor(lists.friends[0].code).catch(() => {}); }
  }
  if (fresh) schedule(0);
  if (join && join.state === 'game' && join.version === version) connect();
  const now = JSON.stringify(myPlace());
  if (now !== placeWas) { placeWas = now; schedule(0); }
  let go = null;
  if (visit && Date.now() - visit.at > 10 * 60000) visit = null;
  if (visit && visit.version === version) { go = { address: visit.address, name: nameOf(visit.from) }; visit = null; }
  if (b.looking) looking();
  if (b.kicking) lookAtPlayers();
  openDoors();
  warmUp();
  if (b.chat && store.unread[b.chat]) { delete store.unread[b.chat]; save(); changed(); }
  return { ...state(b.chat ? String(b.chat) : null), hosting: !!host && host.pid === pid, visit: go };
}
/** A game has closed. */
function gameClosed(pid) {
  const known = games.delete(pid);
  if (host && host.pid === pid) endHost();
  if (!known) visit = null;
  // it was starting for an invite and never got that far
  if (!known && join && join.state === 'game') return failJoin('Minecraft closed before it was ready.');
  changed();
}

function start(o) {
  ({ onChange, launch } = o);
  if (o.place) place = o.place;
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
  for (const code of [...ways.keys()]) dropWay(code);
  for (const d of doors.values()) d.server.close();
  doors.clear();
  if (token) await post({ op: 'poll', token, away: true }).catch(() => {});
}

module.exports = { isMaker: () => !!store.maker && store.maker === (selected() || {}).id, start, stop, again, state, action, looking, game, gameClosed };
