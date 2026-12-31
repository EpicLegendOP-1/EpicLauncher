/*
 * Epic Client (the in-game mods menu and Epic Rewind) on the launcher side: which Minecraft versions
 * have it, the performance mods that are installed next to it, and the list of Rewind videos.
 *
 * The performance mods are free mods from Modrinth. They are added once per instance: a mod the player
 * removes stays removed, one they turn off stays off, and one that is already there is left alone.
 */
const fs = require('fs');
const path = require('path');
const AdmZip = require('adm-zip');
const instances = require('./instances');
const videoFolder = require('./video-folder');
const { meets } = require('./iris');

/** Newest first; the jars themselves decide what else is covered (see hasClient). */
const VERSIONS = ['26.4.1', '26.3', '26.2', '26.1.2', '1.21.11', '1.21.1', '1.16.5', '1.12.2', '1.8.9', '1.7.10'];

const PACK = [
  { slug: 'sodium', mod: 'sodium', name: 'Sodium', what: 'Rewrites how the world is drawn. The biggest FPS boost.' },
  { slug: 'lithium', mod: 'lithium', name: 'Lithium', what: 'Faster game logic, so fewer stutters in singleplayer.' },
  { slug: 'ferrite-core', mod: 'ferritecore', name: 'FerriteCore', what: 'Uses less memory.' },
  { slug: 'immediatelyfast', mod: 'immediatelyfast', name: 'ImmediatelyFast', what: 'Draws entities, text and menus faster.' },
  { slug: 'entityculling', mod: 'entityculling', name: 'EntityCulling', what: 'Skips mobs and chests you can\'t see.' },
  { slug: 'better-block-entities', mod: 'betterblockentities', name: 'Better Block Entities', what: 'Draws chests, signs and beds as part of the world. Much faster in storage rooms.', picky: true },
  { slug: 'badoptimizations', mod: 'badoptimizations', name: 'BadOptimizations', what: 'Skips light and sky work that gives the same result again.', picky: true },
  { slug: 'ixeris', mod: 'ixeris', name: 'Ixeris', what: 'Keeps your FPS up while you move the mouse.', windows: true },
].filter((p) => !p.windows || process.platform === 'win32');
// picky: the mod refuses some versions of Sodium or Fabric Loader, and then the game doesn't start; see fitPack.
// windows: Windows hands over mouse movements one by one, which a mouse with 8000 Hz makes very slow. Linux has nearly no such cost.

/** Mods that replace the renderer themselves and don't work next to Sodium. */
const OTHER_RENDERERS = ['optifabric', 'canvas', 'vulkanmod'];

const jarCache = new Map();
/** Does this bundled in-game mod jar contain Epic Client (older versions have only the menus)? */
function hasClient(jar) {
  if (!jar) return false;
  if (!jarCache.has(jar)) {
    let ok = false;
    try { ok = !!new AdmZip(jar).getEntry('epicclient.mixins.json'); } catch {}
    jarCache.set(jar, ok);
  }
  return jarCache.get(jar);
}

/** The mods in a mods folder by id, including turned off ones: their fabric.mod.json, file name and if they are on. */
function readMods(modsDir) {
  const mods = new Map();
  let files = [];
  try { files = fs.readdirSync(modsDir).filter((f) => /\.jar(\.disabled)?$/.test(f)); } catch {}
  for (const f of files) {
    try {
      const e = new AdmZip(path.join(modsDir, f)).getEntry('fabric.mod.json');
      if (!e) continue;
      const info = JSON.parse(e.getData().toString('utf8').replace(/[\u0000-\u001f]+/g, ' '));
      const on = !f.endsWith('.disabled');
      if (on || !mods.has(info.id)) mods.set(info.id, { info, file: f.replace(/\.disabled$/, ''), on });
    } catch {}
  }
  return mods;
}

/** What keeps the game from starting with this mod, or null. */
function misfit(mod, inst, mods) {
  const refuses = (id, version) => {
    const rules = [].concat((mod.info.depends || {})[id] || []);
    return rules.length > 0 && rules.every((r) => meets(version, r) === false);
  };
  const sodium = mods.get('sodium');
  if ((mod.info.depends || {}).sodium && (!sodium || !sodium.on)) return 'it needs Sodium';
  if (sodium && refuses('sodium', sodium.info.version)) return `it needs a newer Sodium than ${sodium.info.version}`;
  if (inst.loaderVersion && refuses('fabricloader', inst.loaderVersion)) return `it needs a newer Fabric Loader than ${inst.loaderVersion}`;
  // "breaks" can stand in either mod; the newest Sodium names old versions of Better Block Entities there
  const breaks = (a, b) => [].concat((a.info.breaks || {})[b.info.id] || []).some((r) => meets(b.info.version, r) === true);
  for (const other of mods.values()) {
    if (other !== mod && other.on && (breaks(other, mod) || breaks(mod, other))) return `it doesn't work with ${other.info.name || other.info.id} ${other.info.version}`;
  }
  return null;
}

/**
 * Before each start: turns off a performance mod from us that would stop the game, for example because Iris
 * needs an older Sodium, and turns it on again once it fits. Mods the player turned off stay off.
 */
function fitPack(inst, log = () => {}) {
  if (inst.loader !== 'fabric') return;
  const added = new Set(inst.perfPack || []);
  const held = new Set(inst.perfHeld || []);
  const picky = PACK.filter((p) => p.picky && added.has(p.slug));
  if (!picky.length) return;
  const mods = readMods(path.join(inst.dir, 'mods'));
  for (const p of picky) {
    const m = mods.get(p.mod);
    if (!m) { held.delete(p.slug); continue; }
    const why = misfit(m, inst, mods);
    if (m.on && why) {
      instances.toggleContent(inst.id, 'mod', m.file, false);
      held.add(p.slug);
      log(`[Epic Client] Turned off ${p.name} for now: ${why}`);
    } else if (m.on) held.delete(p.slug);
    else if (!why && held.has(p.slug)) {
      instances.toggleContent(inst.id, 'mod', m.file, true);
      held.delete(p.slug);
      log(`[Epic Client] Turned on ${p.name} again`);
    }
  }
  instances.update(inst.id, { perfHeld: [...held] });
}

/** Adds the performance mods an instance hasn't had yet. Never throws: the game starts without them. */
async function ensurePerformance(inst, modrinth, log = () => {}, onProgress = () => {}) {
  if (!['fabric', 'quilt'].includes(inst.loader)) return;
  const done = new Set(inst.perfPack || []);
  const todo = PACK.filter((p) => !done.has(p.slug) && (!p.picky || inst.loader === 'fabric'));
  if (!todo.length) return;
  const have = readMods(path.join(inst.dir, 'mods'));
  if (OTHER_RENDERERS.some((id) => have.has(id))) return;
  const added = new Set();
  for (const p of todo) {
    // without Sodium the player took it out, and this mod would bring it back
    if (p.mod === 'betterblockentities' && !have.has('sodium') && !added.has('sodium')) continue;
    if (!have.has(p.mod)) {
      onProgress(p.name);
      try {
        await modrinth.install(inst.id, { projectId: p.slug });
        added.add(p.slug);
        log(`[Epic Client] Added ${p.name} for better FPS`);
      } catch (e) {
        log(`[Epic Client] Could not add ${p.name}: ${e.message}`);
        if (/^No version/.test(e.message)) continue; // may come out later
        break; // most likely offline: don't hold up the game
      }
    }
    done.add(p.slug);
    instances.update(inst.id, { perfPack: [...done] });
  }
}

/** The newest Epic Rewind videos: the video folder, and what older versions saved inside each instance. */
function videos() {
  const out = [];
  const folders = [{ dir: videoFolder.current(), from: 'Video folder' }, ...instances.list().map((i) => ({ dir: path.join(i.dir, 'epic-rewind', 'videos'), from: i.name }))];
  for (const { dir, from } of folders) {
    let files = [];
    try { files = fs.readdirSync(dir).filter((f) => /^Epic Rewind .+\.mp4$/.test(f)); } catch {}
    for (const f of files) {
      try {
        const st = fs.statSync(path.join(dir, f));
        if (st.size) out.push({ path: path.join(dir, f), name: f.replace(/\.mp4$/, ''), size: st.size, time: st.mtimeMs, instance: from });
      } catch {}
    }
  }
  return out.sort((a, b) => b.time - a.time).slice(0, 24);
}

module.exports = { VERSIONS, PACK, hasClient, ensurePerformance, fitPack, videos };
