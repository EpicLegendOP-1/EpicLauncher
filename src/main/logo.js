// The Epic Client logo next to names. The in-game mod (mod/src/shared, EpicLogo.java) asks through the bridge which
// players of its server also use Epic Client, and every few minutes says that its own player does.
// Nothing is sent before the player accepted the notice that explains this (settings.activityNotice 2).
const { net } = require('electron');
const { P, readJson } = require('./paths');

const API = process.env.EPIC_LOGO_API || 'https://epicstudios.vercel.app/api/launcher/logo';
const NOTICE = 2;

async function ask(body) {
  if (!((readJson(P.settings, {}) || {}).activityNotice >= NOTICE)) throw new Error('The privacy notice is not accepted yet.');
  const send = { ask: Array.isArray(body.ask) ? body.ask.slice(0, 200).map(String) : [] };
  if (body.me) send.me = String(body.me);
  // net.fetch = Chromium networking: follows the PC's proxy and certificate settings
  const r = await net.fetch(API, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(send), signal: AbortSignal.timeout(10000) });
  if (!r.ok) throw new Error(`The logo server answered ${r.status}.`);
  const { users } = await r.json();
  return { users: Array.isArray(users) ? users : [] };
}

module.exports = { ask };
