// Epyc and the shop: the launcher's Shop page and the game's Epic Capes menu (mod/src/shared, Epyc.java, through the
// bridge) both ask here. The server decides about every balance and purchase (api/launcher/shop.js in the EpicStudios repo).
// Its last answer stays in epyc.json, so bought capes also show without internet. The game reads that file too. Changing it
// only changes what this PC shows: other players get a cape from the server, which knows who bought it.
const path = require('path');
const { net, shell } = require('electron');
const { P, readJson, writeJson } = require('./paths');
const activity = require('./activity');

const API = process.env.EPIC_SHOP_API || 'https://epicstudios.vercel.app/api/launcher/shop';
const FILE = path.join(P.root, 'epyc.json');
const NOTICE = 2;
let onChange = () => {};

const last = () => readJson(FILE, null);

/** body: { op: "state" | "buy" | "daily" | "crate" | "show" | "task", item?, task?, n?, kind?, rank? }. A task also opens its page in the browser. */
async function ask(body) {
  if (!(((readJson(P.settings, {}) || {}).activityNotice || 0) >= NOTICE)) throw new Error('Accept the privacy notice in Epic Client first.');
  const { installId, secret } = activity.identity();
  const send = { installId, secret, op: String(body.op || 'state') };
  for (const k of ['item', 'task', 'n', 'kind', 'rank']) if (body[k] != null) send[k] = String(body[k]);
  let r;
  try {
    // net.fetch = Chromium networking: follows the PC's proxy and certificate settings
    r = await net.fetch(API, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(send), signal: AbortSignal.timeout(20000) });
  } catch { throw new Error('Could not reach the shop. Check your internet.'); }
  const j = await r.json().catch(() => ({}));
  if (!r.ok || !j.prices) throw new Error(j.error || `The shop answered ${r.status}.`);
  const { code, url, won, ...state } = j, before = last();
  if (before && JSON.stringify(before.ranks) !== JSON.stringify(state.ranks)) activity.rankChanged();
  writeJson(FILE, state);
  onChange(state);
  if (url && /^https:\/\/(discord\.gg|epicstudios\.vercel\.app)\//.test(url)) shell.openExternal(url);
  return j;
}

module.exports = { ask, last, listen: (f) => { onChange = f; } };
