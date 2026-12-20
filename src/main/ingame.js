/*
 * Epic Launcher's in-game mod (theme, watermark, account switcher).
 * The jars are built from mod/ (see mod/build-all.sh) and shipped in src/main/mod-jars.
 * Before a Fabric, Quilt or Legacy Fabric instance starts, the jar whose fabric.mod.json covers the
 * instance's Minecraft version (1.8.9 - 26.x) is copied into its mods folder as epiclauncher-mod.jar,
 * and Fabric API is installed from Modrinth if that build needs it and it is missing.
 * Turning the mod off in the instance's Mods list (epiclauncher-mod.jar.disabled) is respected.
 */
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const AdmZip = require('adm-zip');

const JAR_DIR = path.join(__dirname, 'mod-jars');
const FILE = 'epiclauncher-mod.jar';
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
 * The in-game mod build for a Minecraft version (1.8.9 - 26.x). Each jar declares the versions it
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

const sha1 = (buf) => crypto.createHash('sha1').update(buf).digest('hex');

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

/**
 * Puts the right in-game mod into a Fabric instance. Never throws: the game still
 * starts without the mod if anything here fails.
 */
async function ensureMod(inst, modrinth, log = () => {}) {
  // Fabric (1.14+), Quilt (runs Fabric mods) and Legacy Fabric (1.8.9 - 1.13.2) instances get the mod.
  if (!['fabric', 'quilt', 'legacyfabric'].includes(inst.loader)) return;
  const modsDir = path.join(inst.dir, 'mods');
  const dest = path.join(modsDir, FILE);
  try {
    if (fs.existsSync(dest + '.disabled')) return; // the player turned it off
    const jar = pickJar(inst.gameVersion);
    if (!jar) {
      if (fs.existsSync(dest)) fs.rmSync(dest, { force: true });
      log(`[Epic Launcher] The in-game Epic UI isn't available for Minecraft ${inst.gameVersion} yet`);
      return;
    }
    fs.mkdirSync(modsDir, { recursive: true });
    const data = fs.readFileSync(jar);
    let current = null;
    try { current = sha1(fs.readFileSync(dest)); } catch {}
    if (current !== sha1(data)) fs.writeFileSync(dest, data);
    if (jarNeedsFabricApi(jar) && inst.loader !== 'legacyfabric' && !hasFabricApi(modsDir)) {
      log('[Epic Launcher] Installing Fabric API (needed by the in-game Epic UI)');
      await modrinth.install(inst.id, { projectId: FABRIC_API });
    }
  } catch (e) {
    log(`[Epic Launcher] Could not set up the in-game Epic UI: ${e.message}`);
  }
}

module.exports = { ensureMod, pickJar, inRange };
