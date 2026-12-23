/*
 * The start ticket. The in-game mod only turns on when Epic Client started the game (mod/src/lock):
 * every start gets a new ticket in EPIC_TICKET, and the mod checks it before it changes anything.
 *
 *   v1.<milliseconds since 1970>.<32 random hex digits>.<HMAC-SHA256 of everything before the last dot, in hex>
 *
 * A ticket works for a few minutes, so one copied into another launcher's settings soon stops working.
 * The Android app makes the same tickets. The key is in this file and in the mod, so this keeps players from
 * moving the mod to other launchers; it can't stop someone who changes the code.
 */
const crypto = require('crypto');

const KEY = 'epic-client/start-ticket/6f1d0c52b98e4b7f9a3e';

function create(now = Date.now(), nonce = crypto.randomBytes(16).toString('hex')) {
  const body = `v1.${now}.${nonce}`;
  return `${body}.${crypto.createHmac('sha256', KEY).update(body).digest('hex')}`;
}

module.exports = { create };
