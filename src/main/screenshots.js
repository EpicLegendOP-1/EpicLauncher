// Screenshots: copies the picture itself, so it can be pasted anywhere, and uploads it for a link when the player asks for
// that. Used by the game after F2 (mod/src/shared, Screenshots.java, through the bridge) and by the Screenshots tab.
// A shared picture stays on our server for 7 days (api/launcher/shot.js in the EpicStudios repo). shots.json remembers the
// links made here, so the same picture isn't uploaded twice and can be deleted again.
const fs = require('fs');
const path = require('path');
const { net, clipboard, ClipboardItem, nativeImage, shell } = require('electron');
const { P, readJson, writeJson } = require('./paths');
const activity = require('./activity');
const instances = require('./instances');

const API = process.env.EPIC_SHOT_API || 'https://epicstudios.vercel.app/api/launcher/shot';
const FILE = path.join(P.root, 'shots.json');
const WIDTH = 1920, HEIGHT = 1200, BYTES = 700 * 1024;

/** Only pictures in the screenshots folder of an instance, whoever asks. */
function check(file) {
  let real;
  try { real = fs.realpathSync(String(file || '')); } catch { throw new Error('That screenshot is gone.'); }
  const folder = path.dirname(real);
  const ok = /\.(png|jpe?g)$/i.test(real) && instances.list().some((i) => {
    try { return path.relative(fs.realpathSync(path.join(i.dir, 'screenshots')), folder) === ''; } catch { return false; }
  });
  if (!ok) throw new Error('That is not one of your screenshots.');
  return real;
}

function picture(file) {
  const img = nativeImage.createFromPath(file);
  if (img.isEmpty()) throw new Error('This picture can\'t be read.');
  return img;
}

async function copy(given) {
  const file = check(given), png = /\.png$/i.test(file) ? fs.readFileSync(file) : picture(file).toPNG();
  await clipboard.write([new ClipboardItem({ 'image/png': new Blob([png], { type: 'image/png' }) })]);
  return { copied: true };
}

async function open(file) {
  const problem = await shell.openPath(check(file));
  if (problem) throw new Error(problem);
  return { opened: true };
}

/** A JPEG that is small enough to send. Screenshots have a lot of detail, so the size depends on the picture. */
function shrink(img) {
  const { width, height } = img.getSize(), fit = Math.min(1, WIDTH / width, HEIGHT / height);
  let jpeg;
  for (const [scale, quality] of [[1, 88], [1, 78], [1, 66], [0.75, 70], [0.5, 70]]) {
    const w = Math.max(1, Math.round(width * fit * scale));
    jpeg = (w === width ? img : img.resize({ width: w, quality: 'best' })).toJPEG(quality);
    if (jpeg.length <= BYTES) break;
  }
  return jpeg;
}

async function send(body) {
  if (!((readJson(P.settings, {}) || {}).activityNotice >= 1)) throw new Error('Accept the privacy notice in Epic Client first.');
  const { installId, secret } = activity.identity();
  let r;
  try {
    // net.fetch = Chromium networking: follows the PC's proxy and certificate settings
    r = await net.fetch(API, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ installId, secret, ...body }), signal: AbortSignal.timeout(45000) });
  } catch { throw new Error('Could not reach Epic Studios. Check your internet.'); }
  const j = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error(j.error || `Epic Studios answered ${r.status}.`);
  return j;
}

/** The links that still work: [{ id, url, until, file }]. */
const links = () => (readJson(FILE, []) || []).filter((s) => s.until > Date.now());

const busy = new Map();
/** Returns { id, url, until } and puts the link into the clipboard. */
async function upload(given) {
  const file = check(given);
  if (!busy.has(file)) busy.set(file, (async () => {
    const there = links().find((s) => s.file === file);
    if (there) return there;
    const { id, url, until } = await send({ image: shrink(picture(file)).toString('base64') });
    const mine = { id, url, until, file };
    writeJson(FILE, [...links(), mine]);
    return mine;
  })().finally(() => busy.delete(file)));
  const { id, url, until } = await busy.get(file);
  await clipboard.writeText(url);
  return { id, url, until };
}

async function remove(id) {
  if (links().some((s) => s.id === id)) {
    await send({ remove: String(id) });
    writeJson(FILE, links().filter((s) => s.id !== id));
  }
  return { removed: true };
}

const ask = (b) => {
  if (b.op === 'copy') return copy(b.file);
  if (b.op === 'open') return open(b.file);
  if (b.op === 'upload') return upload(b.file);
  if (b.op === 'remove') return remove(b.id);
  throw new Error('Unknown request');
};

/** The screenshots of an instance, with the link of the shared ones. */
function list(id) {
  const shared = links();
  return instances.listScreenshots(id).map((x) => {
    let real = x.path;
    try { real = fs.realpathSync(x.path); } catch {}
    const s = shared.find((y) => y.file === real);
    return s ? { ...x, link: { id: s.id, url: s.url, until: s.until } } : x;
  });
}

module.exports = { ask, list };
