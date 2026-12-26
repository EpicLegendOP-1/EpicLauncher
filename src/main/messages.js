// Announcements and private messages from the maker of Epic Client, and the player's /admin answers. The in-game mod
// (mod/src/shared, AdminMessages.java) asks through the bridge while its player is on a server.
// Nothing is sent before the player accepted the notice that explains this (settings.activityNotice 3).
const { net } = require('electron');
const { P, readJson } = require('./paths');
const activity = require('./activity');

const API = process.env.EPIC_MESSAGES_API || 'https://epicstudios.vercel.app/api/launcher/messages';
const NOTICE = 3;
/** From this notice on, players know that Epic Studios can disconnect them from a server. */
const KICK_NOTICE = 5;

async function send(body) {
  const notice = (readJson(P.settings, {}) || {}).activityNotice || 0;
  if (notice < NOTICE) throw new Error('Accept the privacy notice in Epic Client first.');
  const { installId, secret } = activity.identity();
  const ask = { installId, secret };
  if (body.ack) ask.ack = String(body.ack);
  if (Array.isArray(body.saw)) ask.saw = body.saw.slice(0, 20).map(String);
  if (body.kick === true && notice >= KICK_NOTICE) ask.kick = true;
  if (body.text != null) ask.text = String(body.text).slice(0, 300);
  let r;
  try {
    // net.fetch = Chromium networking: follows the PC's proxy and certificate settings
    r = await net.fetch(API, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(ask), signal: AbortSignal.timeout(10000) });
  } catch { throw new Error('Could not reach Epic Studios. Check your internet.'); }
  const j = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error(j.error || `Epic Studios answered ${r.status}.`);
  return j;
}

module.exports = { send };
