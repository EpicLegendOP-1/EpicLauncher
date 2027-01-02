// The Epic Client logo next to names. The in-game mod (mod/src/shared, EpicLogo.java) asks through the bridge which
// players of its server also use Epic Client, and every few minutes says that its own player does.
// "me" also carries this install's ID and secret (the server knows them from activity.js), because a rank that Epic Studios
// gave someone belongs to their install. Otherwise anyone could take it over with a local account of the same name.
// "cape" is the name of the Epic Cape the player wears (settings.activityNotice 6), so the others can draw it.
// "pet" is the pet that follows them (settings.activityNotice 8).
// Nothing is sent before the player accepted the notice that explains this (settings.activityNotice 2).
// That mod is only in the versions with the full Epic Client. For every other game (smaller builds, Forge, vanilla) the
// activity report says "logo: true" instead (settings.activityNotice 5), so others see the logo there too.
const path = require('path');
const { net } = require('electron');
const { P, readJson } = require('./paths');
const client = require('./client');
const ingame = require('./ingame');

const API = process.env.EPIC_LOGO_API || 'https://epicstudios.vercel.app/api/launcher/logo';
const NOTICE = 2, REPORT_NOTICE = 5, CAPE_NOTICE = 6, PET_NOTICE = 8;

async function ask(body) {
  const notice = (readJson(P.settings, {}) || {}).activityNotice;
  if (!(notice >= NOTICE)) throw new Error('The privacy notice is not accepted yet.');
  const send = { ask: Array.isArray(body.ask) ? body.ask.slice(0, 200).map(String) : [] };
  if (body.me) {
    const { installId, secret } = require('./activity').identity(); // activity.js needs this file too
    Object.assign(send, { me: String(body.me), installId, secret });
    if (body.cape && notice >= CAPE_NOTICE) send.cape = String(body.cape);
    if (body.pet && notice >= PET_NOTICE) send.pet = String(body.pet);
  }
  // net.fetch = Chromium networking: follows the PC's proxy and certificate settings
  const r = await net.fetch(API, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(send), signal: AbortSignal.timeout(10000) });
  if (!r.ok) throw new Error(`The logo server answered ${r.status}.`);
  const { users, ranks, capes, pets } = await r.json();
  return { users: Array.isArray(users) ? users : [], ranks: ranks && typeof ranks === 'object' ? ranks : {}, capes: capes && typeof capes === 'object' ? capes : {}, pets: pets && typeof pets === 'object' ? pets : {} };
}

/** Should the activity report ask for the logo, because this game can't? mod: the in-game mod it was started with. */
function wanted(inst, mod, server) {
  if (!server || server.kind === 'single') return false;
  const s = readJson(P.settings, {}) || {};
  if (!(s.activityNotice >= REPORT_NOTICE) || s.logoShown === false) return false;
  if (mod && client.hasClient(ingame.pickJar(inst.gameVersion))) return false;
  // Epic Logo turned off in the game counts everywhere: all versions share that file (mod: ClientConfig.java)
  const mods = (readJson(path.join(P.root, 'epic-client.json'), {}) || {}).mods || {};
  return !(mods.logo && mods.logo.on === false);
}

module.exports = { ask, wanted };
