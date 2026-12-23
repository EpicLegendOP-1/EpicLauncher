/*
 * Epic Client's in-game mod (theme, watermark, account switcher).
 * The jars are built from mod/ (see mod/build-all.sh) and shipped in src/main/mod-jars.
 * When a Fabric, Quilt or Legacy Fabric instance starts, the jar whose fabric.mod.json covers the
 * instance's Minecraft version (1.7.10 - 26.x) is handed to the mod loader with a Java argument, and
 * Fabric API is installed from Modrinth if that build needs it and it is missing.
 *
 * The mod is part of Epic Client, so it is never in the instance's mods folder or in a list of mods: every
 * start gets its own copy in a hidden folder, which is deleted when the game closes. Versions before 1.4.4
 * put it into the mods folder as epiclauncher-mod.jar; tidy() removes those. An instance can still turn the
 * mod off with "epicMod" in its settings.
 */
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const AdmZip = require('adm-zip');
const { execFile } = require('child_process');
const { P } = require('./paths');
const instances = require('./instances');

const JAR_DIR = path.join(__dirname, 'mod-jars');
const OLD_FILE = 'epiclauncher-mod.jar'; // in the mods folder, before 1.4.4
const RUN_DIR = path.join(P.root, '.run');
const FABRIC_API = 'P7dR8mSH'; // Modrinth project id of Fabric API

/** Compares dotted release versions numerically (1.8.9 < 1.12.2 < 26.1). */
function cmpVer(a, b) {
  const x = String(a).split('.').map((n) => parseInt(n, 10) || 0);
  const y = String(b).split('.').map((n) => parseInt(n, 10) || 0);
  for (let i = 0; i < Math.max(x.length, y.length); i++) {
    if ((x[i] || 0) !== (y[i] || 0)) return (x[i] || 0) - (y[i] || 0);
  }
  return 0;
}

/** Does a fabric.mod.json "minecraft" range like ">=1.16 <1.17" or "1.21.11" include this version? */
function inRange(range, v) {
  if (!/^\d+(\.\d+)*$/.test(v)) return false; // snapshots and pre-releases are not covered
  return String(range).trim().split(/\s+/).every((part) => {
    const m = /^(>=|<=|>|<|=)?(.+)$/.exec(part);
    const op = m[1] || '=';
    const c = cmpVer(v, m[2]);
    return op === '>=' ? c >= 0 : op === '<=' ? c <= 0 : op === '>' ? c > 0 : op === '<' ? c < 0 : c === 0;
  });
}

let jarInfo = null;
/** Reads every bundled jar's Minecraft range and whether it needs Fabric API. */
function bundledJars() {
  if (jarInfo) return jarInfo;
  let files = [];
  try { files = fs.readdirSync(JAR_DIR).filter((f) => f.endsWith('.jar')); } catch {}
  jarInfo = [];
  for (const f of files) {
    try {
      const j = JSON.parse(new AdmZip(path.join(JAR_DIR, f)).readAsText('fabric.mod.json'));
      const deps = j.depends || {};
      jarInfo.push({ file: path.join(JAR_DIR, f), range: deps.minecraft || '', fabricApi: 'fabric-api' in deps });
    } catch {}
  }
  return jarInfo;
}

/**
 * The in-game mod build for a Minecraft version (1.7.10 - 26.x). Each jar declares the versions it
 * supports in its fabric.mod.json, so new builds need no launcher change.
 */
function pickJar(gameVersion) {
  const hit = bundledJars().find((j) => j.range && inRange(j.range, gameVersion));
  return hit ? hit.file : null;
}

function jarNeedsFabricApi(file) {
  const j = bundledJars().find((x) => x.file === file);
  return !j || j.fabricApi;
}

function hasFabricApi(modsDir) {
  let files = [];
  try { files = fs.readdirSync(modsDir).filter((f) => f.endsWith('.jar')); } catch { return false; }
  for (const f of files) {
    if (/fabric-api/i.test(f)) return true;
    try {
      const e = new AdmZip(path.join(modsDir, f)).getEntry('fabric.mod.json');
      if (e && JSON.parse(e.getData().toString('utf8')).id === 'fabric-api') return true;
    } catch {}
  }
  return false;
}

/** Takes the mod out of a mods folder. One that the player had turned off there stays off. */
function removeOld(inst) {
  const file = path.join(inst.dir, 'mods', OLD_FILE);
  try {
    if (fs.existsSync(file + '.disabled')) {
      instances.update(inst.id, { epicMod: false });
      fs.rmSync(file + '.disabled', { force: true });
    }
    fs.rmSync(file, { force: true });
  } catch {} // Windows keeps the file while that game runs; the next start tries again
}

/** Runs when the launcher starts. inUse: copies that belong to games that are still running. */
function tidy(inUse = []) {
  for (const inst of instances.list()) removeOld(inst);
  let files = [];
  try { files = fs.readdirSync(RUN_DIR); } catch {}
  for (const f of files) if (!inUse.includes(path.join(RUN_DIR, f))) release(path.join(RUN_DIR, f));
}

/** Deletes the copy of a game that has closed. */
function release(file) {
  if (file) try { fs.rmSync(file, { force: true }); } catch {}
}

function makeCopy(jar) {
  const fresh = !fs.existsSync(RUN_DIR);
  fs.mkdirSync(RUN_DIR, { recursive: true });
  if (fresh && process.platform === 'win32') execFile('attrib', ['+h', RUN_DIR], { windowsHide: true }, () => {});
  // Fabric skips a file that is hidden itself or doesn't end in .jar
  const file = path.join(RUN_DIR, crypto.randomBytes(12).toString('hex') + '.jar');
  fs.copyFileSync(jar, file);
  return file;
}

/**
 * Gets the in-game mod ready for one start of an instance and returns the file to give to the loader
 * (see javaArgs), or null. Never throws: the game still starts without the mod if anything here fails.
 */
async function prepareMod(inst, modrinth, log = () => {}) {
  // Fabric (1.14+), Quilt (runs Fabric mods) and Legacy Fabric (1.7.10 - 1.13.2) instances get the mod.
  if (!['fabric', 'quilt', 'legacyfabric'].includes(inst.loader)) return null;
  try {
    if (instances.get(inst.id).epicMod === false) return null; // the player turned it off
    const jar = pickJar(inst.gameVersion);
    if (!jar) {
      log(`[Epic Client] The in-game Epic UI isn't available for Minecraft ${inst.gameVersion} yet`);
      return null;
    }
    const modsDir = path.join(inst.dir, 'mods');
    fs.mkdirSync(modsDir, { recursive: true });
    if (jarNeedsFabricApi(jar) && inst.loader !== 'legacyfabric' && !hasFabricApi(modsDir)) {
      log('[Epic Client] Installing Fabric API (needed by the in-game Epic UI)');
      await modrinth.install(inst.id, { projectId: FABRIC_API });
    }
    return makeCopy(jar);
  } catch (e) {
    log(`[Epic Client] Could not set up the in-game Epic UI: ${e.message}`);
    return null;
  }
}

/** Adds the mod to a Java command line. Fabric and Quilt read different names; a player's own list is kept. */
function javaArgs(args, file) {
  if (!file) return args;
  const out = [...args];
  for (const key of ['-Dfabric.addMods=', '-Dloader.addMods=']) {
    const own = out.findLastIndex((a) => a.startsWith(key));
    if (own >= 0) out[own] += path.delimiter + file;
    else out.unshift(key + file);
  }
  return out;
}

module.exports = { prepareMod, removeOld, release, tidy, javaArgs, pickJar, inRange };
