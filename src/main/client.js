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

/** Newest first; the jars themselves decide what else is covered (see hasClient). */
const VERSIONS = ['26.4.1', '26.3', '26.2', '26.1.2', '1.21.11', '1.21.1', '1.16.5', '1.12.2', '1.8.9', '1.7.10'];

const PACK = [
  { slug: 'sodium', mod: 'sodium', name: 'Sodium', what: 'Rewrites how the world is drawn. The biggest FPS boost.' },
  { slug: 'lithium', mod: 'lithium', name: 'Lithium', what: 'Faster game logic, so fewer stutters in singleplayer.' },
  { slug: 'ferrite-core', mod: 'ferritecore', name: 'FerriteCore', what: 'Uses less memory.' },
  { slug: 'immediatelyfast', mod: 'immediatelyfast', name: 'ImmediatelyFast', what: 'Draws entities, text and menus faster.' },
  { slug: 'entityculling', mod: 'entityculling', name: 'EntityCulling', what: 'Skips mobs and chests you can\'t see.' },
];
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

/** Ids of the mods in a mods folder, including turned off ones. */
function modIds(modsDir) {
  const ids = new Set();
  let files = [];
  try { files = fs.readdirSync(modsDir).filter((f) => /\.jar(\.disabled)?$/.test(f)); } catch {}
  for (const f of files) {
    try {
      const e = new AdmZip(path.join(modsDir, f)).getEntry('fabric.mod.json');
      if (e) ids.add(JSON.parse(e.getData().toString('utf8').replace(/[\u0000-\u001f]+/g, ' ')).id);
    } catch {}
  }
  return ids;
}

/** Adds the performance mods an instance hasn't had yet. Never throws: the game starts without them. */
async function ensurePerformance(inst, modrinth, log = () => {}, onProgress = () => {}) {
  if (!['fabric', 'quilt'].includes(inst.loader)) return;
  const done = new Set(inst.perfPack || []);
  let todo = PACK.filter((p) => !done.has(p.slug));
  if (!todo.length) return;
  const have = modIds(path.join(inst.dir, 'mods'));
  if (OTHER_RENDERERS.some((id) => have.has(id))) return;
  for (const p of todo) {
    if (!have.has(p.mod)) {
      onProgress(p.name);
      try {
        await modrinth.install(inst.id, { projectId: p.slug });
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

module.exports = { VERSIONS, PACK, hasClient, ensurePerformance, videos };
