/*
 * Forge and NeoForge support.
 *
 * Both loaders ship an "installer" jar. We read it the same way other launchers do:
 *  - Old Forge (1.12.2 and older, e.g. 1.8.9): install_profile.json has `versionInfo`
 *    (the version json) and the universal jar sits inside the installer.
 *  - New Forge (1.13+) and NeoForge: install_profile.json + version.json, a maven/ folder
 *    with bundled libraries, and "processors" (small Java tools) that patch the client jar.
 * The result is a version json in versions/<id>/<id>.json that merges onto vanilla.
 */
const fs = require('fs');
const path = require('path');
const os = require('os');
const { execFile } = require('child_process');
const AdmZip = require('adm-zip');
const { P, readJson, writeJson } = require('./paths');
const { getJson, fetchRetry, download, downloadMany, sha1File } = require('./net');

const FORGE_MAVEN = 'https://maven.minecraftforge.net/';
const NEO_MAVEN = 'https://maven.neoforged.net/releases/';
const SEP = process.platform === 'win32' ? ';' : ':';

function mavenPath(name) {
  let [coords, ext] = name.split('@');
  ext = ext || 'jar';
  const [group, artifact, version, classifier] = coords.split(':');
  const file = `${artifact}-${version}${classifier ? '-' + classifier : ''}.${ext}`;
  return [...group.split('.'), artifact, version, file].join('/');
}

/** Old Forge json points at dead or plain-http hosts; send them to the live ones. */
function fixUrl(url) {
  if (!url) return url;
  return url
    .replace(/^http:\/\//, 'https://')
    .replace('https://files.minecraftforge.net/maven/', FORGE_MAVEN)
    .replace('https://repo.maven.apache.org/maven2/', 'https://repo1.maven.org/maven2/')
    .replace('https://central.maven.org/maven2/', 'https://repo1.maven.org/maven2/')
    .replace('https://repo1.maven.org/maven2', 'https://repo1.maven.org/maven2');
}

async function getText(url) {
  const res = await fetchRetry(url);
  if (!res.ok) throw new Error(`HTTP ${res.status} for ${url}`);
  return res.text();
}

function parseMavenVersions(xml) {
  return [...xml.matchAll(/<version>([^<]+)<\/version>/g)].map((m) => m[1]);
}

let forgeCache = null;
async function forgeVersionsAll() {
  if (forgeCache && Date.now() - forgeCache.at < 30 * 60 * 1000) return forgeCache;
  const cacheFile = path.join(P.cache, 'forge-versions.json');
  try {
    const [xml, promos] = await Promise.all([
      getText(`${FORGE_MAVEN}net/minecraftforge/forge/maven-metadata.xml`),
      getJson('https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json').catch(() => ({ promos: {} })),
    ]);
    forgeCache = { at: Date.now(), versions: parseMavenVersions(xml), promos: promos.promos || {} };
    writeJson(cacheFile, forgeCache);
  } catch (e) {
    const c = readJson(cacheFile, null);
    if (!c) throw e;
    forgeCache = c;
  }
  return forgeCache;
}

/** Forge builds for one Minecraft version, newest first, recommended marked stable. */
async function listForge(mc) {
  // Forge before 1.6 has no installer jar (it was patched into minecraft.jar by hand).
  const [maj, min] = mc.split('.').map((n) => parseInt(n, 10) || 0);
  if (maj === 1 && min < 6) return [];
  const { versions, promos } = await forgeVersionsAll();
  const rec = promos[`${mc}-recommended`];
  const list = versions
    .filter((v) => v.startsWith(mc + '-'))
    .map((full) => {
      const fv = full.slice(mc.length + 1);
      const recommended = !!rec && (fv === rec || fv.split('-')[0] === rec);
      return { version: fv, full, stable: true, recommended };
    });
  // Maven metadata is oldest-first for recent versions; sort by numeric build.
  const num = (v) => v.split(/[.-]/).map((x) => parseInt(x, 10) || 0);
  list.sort((a, b) => { const x = num(a.version), y = num(b.version); for (let i = 0; i < Math.max(x.length, y.length); i++) { if ((x[i] || 0) !== (y[i] || 0)) return (y[i] || 0) - (x[i] || 0); } return 0; });
  // Put the recommended build first so it is the default choice.
  list.sort((a, b) => (b.recommended ? 1 : 0) - (a.recommended ? 1 : 0));
  return list;
}

/** Every Minecraft version that has a Forge build the launcher can install (1.6 and newer). */
async function forgeGameVersions() {
  const { versions } = await forgeVersionsAll();
  return [...new Set(versions.map((v) => v.split('-')[0]))].filter((mc) => { const [maj, min] = mc.split('.').map(Number); return maj > 1 || min >= 6; });
}

/** "21.1.77" -> "1.21.1", "20.2.3-beta" -> "1.20.2", "26.4.1.3-beta" -> "26.4.1" */
function neoToMc(v) {
  const p = v.split('-')[0].split('.').map((x) => parseInt(x, 10));
  if (p[0] >= 26) return p[2] ? `${p[0]}.${p[1]}.${p[2]}` : `${p[0]}.${p[1]}`;
  return p[1] ? `1.${p[0]}.${p[1]}` : `1.${p[0]}`;
}

let neoCache = null;
async function neoVersionsAll() {
  if (!neoCache || Date.now() - neoCache.at > 30 * 60 * 1000) {
    const cacheFile = path.join(P.cache, 'neoforge-versions.json');
    try {
      const xml = await getText(`${NEO_MAVEN}net/neoforged/neoforge/maven-metadata.xml`);
      neoCache = { at: Date.now(), versions: parseMavenVersions(xml) };
      writeJson(cacheFile, neoCache);
    } catch (e) {
      neoCache = readJson(cacheFile, null);
      if (!neoCache) throw e;
    }
  }
  return neoCache.versions.filter((v) => !/^0\./.test(v));
}

async function neoForgeGameVersions() {
  return [...new Set((await neoVersionsAll()).map(neoToMc))];
}

async function listNeoForge(mc) {
  return (await neoVersionsAll())
    .filter((v) => neoToMc(v) === mc)
    .reverse()
    .map((v) => ({ version: v, stable: !/beta|alpha|rc/i.test(v) }));
}

function installerCoords(loader, mc, loaderVersion) {
  if (loader === 'neoforge') {
    return { base: NEO_MAVEN, rel: `net/neoforged/neoforge/${loaderVersion}/neoforge-${loaderVersion}-installer.jar` };
  }
  const full = `${mc}-${loaderVersion}`;
  return { base: FORGE_MAVEN, rel: `net/minecraftforge/forge/${full}/forge-${full}-installer.jar` };
}

function profileId(loader, mc, loaderVersion) {
  return `${loader}-${mc}-${loaderVersion}`;
}

/** Turn a legacy (versionInfo) library into one launch.js can plan. */
function legacyLib(lib) {
  if (lib.clientreq === false) return null;
  const out = { name: lib.name };
  if (lib.url) out.url = fixUrl(lib.url);
  if (lib.natives) { out.natives = lib.natives; out.extract = lib.extract; }
  if (lib.rules) out.rules = lib.rules;
  return out;
}

function runJava(java, args, cwd, log) {
  return new Promise((resolve, reject) => {
    execFile(java, args, { cwd, windowsHide: true, maxBuffer: 64 * 1024 * 1024 }, (err, stdout, stderr) => {
      if (log) { if (stdout) log(String(stdout)); if (stderr) log(String(stderr)); }
      if (err) reject(new Error(`Forge installer step failed: ${(String(stderr) || err.message).split('\n').slice(-6).join(' ')}`));
      else resolve();
    });
  });
}

function jarMainClass(jarPath) {
  const zip = new AdmZip(jarPath);
  const mf = zip.readAsText('META-INF/MANIFEST.MF');
  const m = /^Main-Class:\s*(.+)$/m.exec(mf);
  if (!m) throw new Error(`No Main-Class in ${path.basename(jarPath)}`);
  return m[1].trim();
}

/** Library download jobs for libraries that carry downloads.artifact. */
function artifactJobs(libs) {
  const jobs = [];
  for (const l of libs || []) {
    const a = l.downloads && l.downloads.artifact;
    if (a && a.url && a.path) jobs.push({ url: a.url, path: path.join(P.libraries, a.path), sha1: a.sha1, size: a.size });
    else if (!a && l.name && l.url !== undefined) {
      const rel = mavenPath(l.name);
      jobs.push({ url: fixUrl(l.url).replace(/\/?$/, '/') + rel, path: path.join(P.libraries, rel) });
    }
  }
  return jobs;
}

/**
 * Make sure the loader is installed and return its child version json.
 * ctx: { javaPath, clientJar, vanilla, onProgress, log }
 */
async function ensureForge(loader, mc, loaderVersion, ctx) {
  const id = profileId(loader, mc, loaderVersion);
  const file = path.join(P.versions, id, `${id}.json`);
  const done = path.join(P.versions, id, '.installed');
  const cached = readJson(file, null);
  if (cached && fs.existsSync(done)) return cached;

  const progress = ctx.onProgress || (() => {});
  const name = loader === 'neoforge' ? 'NeoForge' : 'Forge';
  progress(`Downloading ${name} installer`, 0, 1);
  const { base, rel } = installerCoords(loader, mc, loaderVersion);
  const installer = path.join(P.cache, 'installers', path.basename(rel));
  await download(base + rel, installer);
  const zip = new AdmZip(installer);
  const ip = JSON.parse(zip.readAsText('install_profile.json'));

  let child;
  if (ip.versionInfo) {
    // ---- Legacy Forge (1.5 - 1.12.2 early builds) ----
    const vi = ip.versionInfo;
    const libPath = path.join(P.libraries, mavenPath(ip.install.path));
    fs.mkdirSync(path.dirname(libPath), { recursive: true });
    const uni = zip.getEntry(ip.install.filePath);
    if (!uni) throw new Error('Forge installer is missing its universal jar');
    fs.writeFileSync(libPath, uni.getData());
    child = {
      id,
      inheritsFrom: mc,
      mainClass: vi.mainClass,
      minecraftArguments: vi.minecraftArguments,
      libraries: vi.libraries
        .map((l) => (l.name === ip.install.path ? { name: l.name, downloads: { artifact: { path: mavenPath(l.name), url: '' } } } : legacyLib(l)))
        .filter(Boolean),
    };
  } else {
    // ---- Modern Forge / NeoForge ----
    const vjson = JSON.parse(zip.readAsText((ip.json || '/version.json').replace(/^\//, '')));
    // Bundled maven/ files (the forge jar itself on many versions)
    for (const e of zip.getEntries()) {
      if (e.isDirectory || !e.entryName.startsWith('maven/')) continue;
      const out = path.join(P.libraries, e.entryName.slice('maven/'.length));
      if (!fs.existsSync(out)) { fs.mkdirSync(path.dirname(out), { recursive: true }); fs.writeFileSync(out, e.getData()); }
    }
    const allLibs = [...(ip.libraries || []), ...(vjson.libraries || [])];
    const jobs = artifactJobs(allLibs).filter((j) => !fs.existsSync(j.path) || j.sha1);
    await downloadMany(jobs, (d, t) => progress(`Downloading ${name} libraries`, d, t), 12);

    // Data values for processors
    const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'epic-forge-'));
    const data = {
      SIDE: 'client',
      MINECRAFT_JAR: ctx.clientJar,
      MINECRAFT_VERSION: mc,
      ROOT: P.root || path.dirname(P.libraries),
      INSTALLER: installer,
      LIBRARY_DIR: P.libraries,
    };
    for (const [k, v] of Object.entries(ip.data || {})) {
      const val = v.client;
      if (val == null) continue;
      if (val.startsWith('[') && val.endsWith(']')) data[k] = path.join(P.libraries, mavenPath(val.slice(1, -1)));
      else if (val.startsWith("'") && val.endsWith("'")) data[k] = val.slice(1, -1);
      else if (val.startsWith('/')) {
        const out = path.join(tmp, val.slice(1));
        fs.mkdirSync(path.dirname(out), { recursive: true });
        const ent = zip.getEntry(val.slice(1));
        if (ent) fs.writeFileSync(out, ent.getData());
        data[k] = out;
      } else data[k] = val;
    }
    const sub = (s) => {
      if (s.startsWith('[') && s.endsWith(']')) return path.join(P.libraries, mavenPath(s.slice(1, -1)));
      if (s.startsWith("'") && s.endsWith("'")) return s.slice(1, -1);
      return s.replace(/\{([A-Z_]+)\}/g, (m, k) => (k in data ? data[k] : m));
    };

    const procs = (ip.processors || []).filter((p) => !p.sides || p.sides.includes('client'));
    let i = 0;
    for (const p of procs) {
      progress(`Installing ${name}`, i++, procs.length);
      // Skip a step whose outputs already exist with the right hashes
      if (p.outputs) {
        let ok = true;
        for (const [k, v] of Object.entries(p.outputs)) {
          const f = sub(k);
          const want = sub(v);
          if (!fs.existsSync(f) || (await sha1File(f)) !== want) { ok = false; break; }
        }
        if (ok) continue;
      }
      const jar = path.join(P.libraries, mavenPath(p.jar));
      const cp = [jar, ...(p.classpath || []).map((c) => path.join(P.libraries, mavenPath(c)))].join(SEP);
      const args = ['-cp', cp, jarMainClass(jar), ...p.args.map(sub)];
      await runJava(ctx.javaPath, args, tmp, ctx.log);
      if (p.outputs) {
        for (const [k, v] of Object.entries(p.outputs)) {
          const f = sub(k);
          if (!fs.existsSync(f) || (await sha1File(f)) !== sub(v)) throw new Error(`${name} install check failed for ${path.basename(f)}`);
        }
      }
    }
    progress(`Installing ${name}`, procs.length, procs.length);
    try { fs.rmSync(tmp, { recursive: true, force: true }); } catch {}
    child = { ...vjson, id };
  }

  writeJson(file, child);
  fs.writeFileSync(done, new Date().toISOString());
  return child;
}

function readInstalled(loader, mc, loaderVersion) {
  const id = profileId(loader, mc, loaderVersion);
  return readJson(path.join(P.versions, id, `${id}.json`), null);
}

module.exports = { listForge, listNeoForge, forgeGameVersions, neoForgeGameVersions, ensureForge, readInstalled, neoToMc, fixUrl, mavenPath };
