const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { P, readJson, writeJson } = require('./paths');
const { UA } = require('./net');
const auth = require('./auth');

const DIR = path.join(P.root, 'skins');
const DB = path.join(DIR, 'skins.json');
fs.mkdirSync(DIR, { recursive: true });

const MC = 'https://api.minecraftservices.com/minecraft/profile';

function list() {
  const items = readJson(DB, []);
  return items.filter((s) => fs.existsSync(path.join(DIR, s.file))).map((s) => ({
    ...s, data: 'data:image/png;base64,' + fs.readFileSync(path.join(DIR, s.file)).toString('base64'),
  }));
}

function validatePng(buf) {
  if (buf.length < 24 || buf.readUInt32BE(0) !== 0x89504e47) throw new Error('Skins must be PNG images');
  const w = buf.readUInt32BE(16), h = buf.readUInt32BE(20);
  if (!(w === 64 && (h === 64 || h === 32))) throw new Error(`Skin must be 64x64 or 64x32 pixels (this one is ${w}x${h})`);
}

function add(filePath, name, variant) {
  const buf = fs.readFileSync(filePath);
  validatePng(buf);
  const id = crypto.createHash('sha1').update(buf).digest('hex').slice(0, 16);
  const items = readJson(DB, []).filter((s) => s.id !== id);
  fs.writeFileSync(path.join(DIR, id + '.png'), buf);
  items.unshift({ id, name: name || path.basename(filePath, '.png'), variant: variant === 'slim' ? 'slim' : 'classic', file: id + '.png', added: Date.now() });
  writeJson(DB, items);
  return list();
}

function addFromData(dataUrl, name, variant) {
  const buf = Buffer.from(dataUrl.split(',')[1], 'base64');
  const tmp = path.join(P.cache, 'skin-upload.png');
  fs.writeFileSync(tmp, buf);
  return add(tmp, name, variant);
}

function update(id, patch) {
  const items = readJson(DB, []);
  const s = items.find((x) => x.id === id);
  if (s) { if (patch.name) s.name = patch.name; if (patch.variant) s.variant = patch.variant === 'slim' ? 'slim' : 'classic'; }
  writeJson(DB, items);
  return list();
}

function remove(id) {
  const items = readJson(DB, []);
  const s = items.find((x) => x.id === id);
  if (s) fs.rmSync(path.join(DIR, s.file), { force: true });
  writeJson(DB, items.filter((x) => x.id !== id));
  return list();
}

async function msToken() {
  const a = await auth.getLaunchAccount();
  if (a.type !== 'msa') throw new Error('Skins can only be changed on a Microsoft account. Switch accounts at the top right.');
  return a.accessToken;
}

async function profile() {
  const token = await msToken();
  const r = await fetch(MC, { headers: { Authorization: `Bearer ${token}`, 'User-Agent': UA } });
  if (!r.ok) throw new Error(`Could not load your Minecraft profile (${r.status})`);
  const p = await r.json();
  const skin = (p.skins || []).find((s) => s.state === 'ACTIVE') || (p.skins || [])[0] || null;
  // fetch the active skin image so the renderer doesn't depend on textures host CSP
  let skinData = null;
  if (skin && skin.url) {
    try {
      const img = await fetch(skin.url.replace(/^http:/, 'https:'));
      if (img.ok) skinData = 'data:image/png;base64,' + Buffer.from(await img.arrayBuffer()).toString('base64');
    } catch {}
  }
  const capes = [];
  for (const c of p.capes || []) {
    let data = null;
    try { const im = await fetch(c.url.replace(/^http:/, 'https:')); if (im.ok) data = 'data:image/png;base64,' + Buffer.from(await im.arrayBuffer()).toString('base64'); } catch {}
    capes.push({ id: c.id, alias: c.alias, active: c.state === 'ACTIVE', data });
  }
  return { name: p.name, id: p.id, skin: skin && { variant: (skin.variant || 'CLASSIC').toLowerCase(), data: skinData }, capes };
}

async function apply(id) {
  const items = readJson(DB, []);
  const s = items.find((x) => x.id === id);
  if (!s) throw new Error('Skin not found');
  const token = await msToken();
  const fd = new FormData();
  fd.append('variant', s.variant);
  fd.append('file', new Blob([fs.readFileSync(path.join(DIR, s.file))], { type: 'image/png' }), 'skin.png');
  const r = await fetch(MC + '/skins', { method: 'POST', headers: { Authorization: `Bearer ${token}`, 'User-Agent': UA }, body: fd });
  if (!r.ok) throw new Error(r.status === 429 ? 'Too many skin changes, wait a minute and try again.' : `Could not change skin (${r.status})`);
  return true;
}

async function resetDefault() {
  const token = await msToken();
  const r = await fetch(MC + '/skins/active', { method: 'DELETE', headers: { Authorization: `Bearer ${token}`, 'User-Agent': UA } });
  if (!r.ok) throw new Error(`Could not reset skin (${r.status})`);
  return true;
}

async function setCape(capeId) {
  const token = await msToken();
  const r = capeId
    ? await fetch(MC + '/capes/active', { method: 'PUT', headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json', 'User-Agent': UA }, body: JSON.stringify({ capeId }) })
    : await fetch(MC + '/capes/active', { method: 'DELETE', headers: { Authorization: `Bearer ${token}`, 'User-Agent': UA } });
  if (!r.ok) throw new Error(`Could not change cape (${r.status})`);
  return true;
}

// Which Epic Cape the player wears. The game reads and writes this file too, also while it runs (mod: EpicCapes.java).
const EPIC_CAPE = path.join(P.root, 'epic-cape.json');

function epicCape() {
  if (!fs.existsSync(EPIC_CAPE)) return (readJson(P.settings, {}) || {}).epicCape || null; // where versions before the capes in the game kept it
  return (readJson(EPIC_CAPE, {}) || {}).cape || null;
}

function wearEpicCape(id) {
  writeJson(EPIC_CAPE, id ? { cape: String(id) } : {});
  return true;
}

// Which pet follows the player. The game reads and writes this file too (mod: Pets.java).
const EPIC_PET = path.join(P.root, 'epic-pet.json');
const pet = () => (readJson(EPIC_PET, {}) || {}).pet || null;
function takePet(id) {
  writeJson(EPIC_PET, id ? { pet: String(id) } : {});
  return true;
}

module.exports = { list, add, addFromData, update, remove, profile, apply, resetDefault, setCape, epicCape, wearEpicCape, pet, takePet };
