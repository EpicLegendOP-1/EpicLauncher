/*
 * Epic Launcher's in-game mod (theme, watermark, account switcher).
 * The jars are built from mod/ (see mod/build-all.sh) and shipped in src/main/mod-jars.
 * Before a Fabric instance starts, the matching jar is copied into its mods folder
 * as epiclauncher-mod.jar, and Fabric API is installed from Modrinth if it is missing.
 * Turning the mod off in the instance's Mods list (epiclauncher-mod.jar.disabled) is respected.
 */
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const AdmZip = require('adm-zip');

const JAR_DIR = path.join(__dirname, 'mod-jars');
const FILE = 'epiclauncher-mod.jar';
const FABRIC_API = 'P7dR8mSH'; // Modrinth project id of Fabric API

/** Jar name suffix is +mc<version>.jar. 26.x jars cover their whole minor line (26.4.1 -> all 26.4.x). */
function pickJar(gameVersion) {
  let files = [];
  try { files = fs.readdirSync(JAR_DIR).filter((f) => f.endsWith('.jar')); } catch { return null; }
  const builtFor = (f) => (/\+mc(.+)\.jar$/.exec(f) || [])[1];
  const exact = files.find((f) => builtFor(f) === gameVersion);
  if (exact) return path.join(JAR_DIR, exact);
  const m = /^(\d{2,})\.(\d+)(?:\.\d+)?$/.exec(gameVersion); // year-based versions only
  if (!m) return null;
  const line = `${m[1]}.${m[2]}`;
  const same = files.find((f) => { const v = builtFor(f) || ''; return v === line || v.startsWith(line + '.'); });
  return same ? path.join(JAR_DIR, same) : null;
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
  if (inst.loader !== 'fabric') return;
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
    if (!hasFabricApi(modsDir)) {
      log('[Epic Launcher] Installing Fabric API (needed by the in-game Epic UI)');
      await modrinth.install(inst.id, { projectId: FABRIC_API });
    }
  } catch (e) {
    log(`[Epic Launcher] Could not set up the in-game Epic UI: ${e.message}`);
  }
}

module.exports = { ensureMod, pickJar };
