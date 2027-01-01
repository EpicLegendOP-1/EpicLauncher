const fs = require('fs');
const path = require('path');
const os = require('os');
const { spawn, execFileSync } = require('child_process');
const AdmZip = require('adm-zip');
const { P, readJson } = require('./paths');
const { download, downloadMany } = require('./net');
const { resolveProfile, getVanillaJson } = require('./versions');
const { ensureForge } = require('./forge');
const { ensureJava } = require('./java');
const { fitMemory, javaSettings } = require('./java-args');
const { preferFast, linuxGpuEnv } = require('./graphics-card');

const OS_NAME = process.platform === 'win32' ? 'windows' : process.platform === 'darwin' ? 'osx' : 'linux';
const ARCH = process.arch === 'ia32' ? 'x86' : process.arch;
const SEP = process.platform === 'win32' ? ';' : ':';

function ruleAllows(rules, features = {}) {
  if (!rules || !rules.length) return true;
  let allowed = false;
  for (const r of rules) {
    let match = true;
    if (r.os) {
      if (r.os.name && r.os.name !== OS_NAME) match = false;
      if (r.os.arch && r.os.arch !== ARCH) match = false;
      if (r.os.version) {
        try { if (!new RegExp(r.os.version).test(os.release())) match = false; } catch {}
      }
    }
    if (r.features) {
      for (const [k, v] of Object.entries(r.features)) if (!!features[k] !== v) match = false;
    }
    if (match) allowed = r.action === 'allow';
  }
  return allowed;
}

function mavenPath(name) {
  let [coords, ext] = name.split('@');
  ext = ext || 'jar';
  const [group, artifact, version, classifier] = coords.split(':');
  const file = `${artifact}-${version}${classifier ? '-' + classifier : ''}.${ext}`;
  return [...group.split('.'), artifact, version, file].join('/');
}

/** Collect classpath entries, native jars and download jobs for the libraries. */
function planLibraries(libraries) {
  const classpath = [];
  const nativeJars = [];
  const jobs = [];
  for (const lib of libraries) {
    if (!ruleAllows(lib.rules)) continue;
    const dl = lib.downloads || {};
    // Regular artifact
    if (dl.artifact && dl.artifact.path) {
      const p = path.join(P.libraries, dl.artifact.path);
      if (dl.artifact.url) jobs.push({ url: dl.artifact.url, path: p, sha1: dl.artifact.sha1, size: dl.artifact.size });
      classpath.push(p);
      const m = /:natives-([a-z]+)(?:-([a-z0-9_]+))?$/.exec(lib.name);
      if (m) {
        // e.g. natives-windows, natives-windows-arm64, natives-windows-x86, natives-macos-arm64
        const want = { x64: [undefined, 'x64', 'x86_64'], ia32: ['x86'], arm64: ['arm64', 'aarch_64'] }[process.arch] || [undefined];
        if (want.includes(m[2])) nativeJars.push({ path: p, exclude: (lib.extract || {}).exclude });
      }
    } else if (!dl.artifact && !lib.natives && lib.name) {
      // Maven-style (Fabric / Quilt)
      const rel = mavenPath(lib.name);
      const base = (lib.url || 'https://libraries.minecraft.net/').replace(/\/?$/, '/');
      const p = path.join(P.libraries, rel);
      jobs.push({ url: base + rel, path: p, sha1: lib.sha1, size: lib.size });
      classpath.push(p);
    }
    // Old-style natives
    if (lib.natives && lib.natives[OS_NAME]) {
      const key = lib.natives[OS_NAME].replace('${arch}', process.arch === 'ia32' ? '32' : '64');
      const c = (dl.classifiers || {})[key];
      if (c) {
        const p = path.join(P.libraries, c.path);
        jobs.push({ url: c.url, path: p, sha1: c.sha1, size: c.size });
        nativeJars.push({ path: p, exclude: (lib.extract || {}).exclude });
      } else if (!dl.classifiers && lib.name) {
        // Maven-style natives (Legacy Fabric's LWJGL 2, old Forge)
        const [g, a, v] = lib.name.split(':');
        const rel = mavenPath(`${g}:${a}:${v}:${key}`);
        const base = (lib.url || 'https://libraries.minecraft.net/').replace(/\/?$/, '/');
        const p = path.join(P.libraries, rel);
        jobs.push({ url: base + rel, path: p });
        nativeJars.push({ path: p, exclude: (lib.extract || {}).exclude });
      }
    }
  }
  return { classpath: [...new Set(classpath)], nativeJars, jobs };
}

function extractNatives(nativeJars, dir) {
  fs.mkdirSync(dir, { recursive: true });
  for (const nj of nativeJars) {
    try {
      const zip = new AdmZip(nj.path);
      for (const e of zip.getEntries()) {
        if (e.isDirectory) continue;
        const name = e.entryName;
        if ((nj.exclude || ['META-INF/']).some((x) => name.startsWith(x))) continue;
        if (!/\.(dll|so|dylib|jnilib)$/i.test(name)) continue;
        const out = path.join(dir, path.basename(name));
        if (!fs.existsSync(out)) fs.writeFileSync(out, e.getData());
      }
    } catch (err) { console.warn('native extract failed', nj.path, err.message); }
  }
}

async function prepareAssets(vanilla, gameDir, onProgress) {
  const ai = vanilla.assetIndex;
  const indexFile = path.join(P.assets, 'indexes', `${ai.id}.json`);
  await download(ai.url, indexFile, { sha1: ai.sha1 });
  const index = readJson(indexFile, { objects: {} });
  const jobs = [];
  for (const obj of Object.values(index.objects)) {
    const h = obj.hash;
    jobs.push({
      url: `https://resources.download.minecraft.net/${h.slice(0, 2)}/${h}`,
      path: path.join(P.assets, 'objects', h.slice(0, 2), h),
      sha1: h,
      size: obj.size,
    });
  }
  // fast pre-check: only hash files whose size differs or are missing
  const missing = jobs.filter((j) => { try { return fs.statSync(j.path).size !== j.size; } catch { return true; } });
  await downloadMany(missing, (d, t, b) => onProgress('Downloading assets', d, t, b), 24);

  let gameAssets = P.assets;
  if (index.virtual || index.map_to_resources) {
    const target = index.map_to_resources ? path.join(gameDir, 'resources') : path.join(P.assets, 'virtual', ai.id);
    for (const [name, obj] of Object.entries(index.objects)) {
      const dest = path.join(target, name);
      if (!fs.existsSync(dest)) {
        fs.mkdirSync(path.dirname(dest), { recursive: true });
        fs.copyFileSync(path.join(P.assets, 'objects', obj.hash.slice(0, 2), obj.hash), dest);
      }
    }
    gameAssets = target;
  }
  return { assetIndexId: ai.id, gameAssets };
}

function substitute(str, vars) {
  return str.replace(/\$\{([a-zA-Z0-9_]+)\}/g, (m, k) => (k in vars ? vars[k] : m));
}

function buildArgs(list, vars, features) {
  const out = [];
  for (const a of list || []) {
    if (typeof a === 'string') out.push(substitute(a, vars));
    else if (a && ruleAllows(a.rules, features)) {
      const vals = Array.isArray(a.value) ? a.value : [a.value];
      for (const v of vals) out.push(substitute(v, vars));
    }
  }
  return out;
}

/**
 * Download everything needed and build the java command line.
 * inst: { id, dir, gameVersion, loader, loaderVersion, memory, jvmArgs, width, height }
 * account: { name, uuid, accessToken, type: 'msa'|'offline', xuid }
 */
async function prepareLaunch(inst, account, settings, onProgress) {
  const gameDir = inst.dir;
  onProgress('Fetching version info', 0, 1);
  const vanillaFirst = await getVanillaJson(inst.gameVersion);

  // Java
  const component = (vanillaFirst.javaVersion && vanillaFirst.javaVersion.component) || 'jre-legacy';
  let javaPath = inst.javaPath || settings.javaPath;
  if (!javaPath) javaPath = await ensureJava(component, onProgress);
  await preferFast(javaPath);

  // Client jar
  const vanillaJar = path.join(P.versions, vanillaFirst.id, `${vanillaFirst.id}.jar`);
  const c = vanillaFirst.downloads.client;
  onProgress('Downloading Minecraft', 0, 1);
  await downloadMany([{ url: c.url, path: vanillaJar, sha1: c.sha1, size: c.size }], (d, t, b) => onProgress('Downloading Minecraft', d, t, b));

  // Forge / NeoForge: run the installer once (needs Java and the client jar)
  const isForge = inst.loader === 'forge' || inst.loader === 'neoforge';
  if (isForge) {
    await ensureForge(inst.loader, inst.gameVersion, inst.loaderVersion, {
      javaPath, clientJar: vanillaJar, vanilla: vanillaFirst, onProgress,
      log: (t) => console.log('[forge]', t.slice(-2000)),
    });
  }
  const { profile, vanilla } = await resolveProfile(inst);

  // Modern Forge ignores "${version_name}.jar" on its module path, like the official
  // launcher's layout, so the client jar has to carry the profile's name.
  let clientJar = vanillaJar;
  if (isForge && profile.id !== vanilla.id) {
    clientJar = path.join(P.versions, profile.id, `${profile.id}.jar`);
    if (!fs.existsSync(clientJar) || fs.statSync(clientJar).size !== fs.statSync(vanillaJar).size) {
      fs.mkdirSync(path.dirname(clientJar), { recursive: true });
      fs.copyFileSync(vanillaJar, clientJar);
    }
  }

  // Libraries
  const plan = planLibraries(profile.libraries || []);
  await downloadMany(plan.jobs, (d, t, b) => onProgress('Downloading libraries', d, t, b), 12);

  // Logging config
  let loggingArg = null;
  const lc = vanilla.logging && vanilla.logging.client;
  if (lc && lc.file) {
    const lf = path.join(P.assets, 'log_configs', lc.file.id);
    await download(lc.file.url, lf, { sha1: lc.file.sha1 });
    loggingArg = lc.argument.replace('${path}', lf);
  }

  // Assets
  const { assetIndexId, gameAssets } = await prepareAssets(vanilla, gameDir, onProgress);

  // Natives
  onProgress('Extracting natives', 0, 1);
  const nativesDir = path.join(P.natives, profile.id);
  extractNatives(plan.nativeJars, nativesDir);

  const classpath = [...plan.classpath, clientJar].join(SEP);
  const width = inst.width || settings.width || 854;
  const height = inst.height || settings.height || 480;
  const vars = {
    auth_player_name: account.name,
    version_name: profile.id,
    game_directory: gameDir,
    assets_root: P.assets,
    game_assets: gameAssets,
    assets_index_name: assetIndexId,
    auth_uuid: account.uuid.replace(/-/g, ''),
    auth_access_token: account.accessToken || '0',
    auth_session: account.accessToken || '0',
    auth_xuid: account.xuid || '0',
    clientid: account.clientId || '0',
    user_type: account.type === 'msa' ? 'msa' : 'legacy',
    user_properties: '{}',
    version_type: 'Epic Client',
    resolution_width: String(width),
    resolution_height: String(height),
    natives_directory: nativesDir,
    launcher_name: 'EpicClient',
    launcher_version: '1.0.0',
    classpath,
    classpath_separator: SEP,
    library_directory: P.libraries,
  };
  const features = { has_custom_resolution: true };

  const totalMb = Math.round(os.totalmem() / 1048576);
  const jvm = javaSettings({
    major: (profile.javaVersion || {}).majorVersion || 8,
    memory: inst.memory || fitMemory(settings.memory || 4096, totalMb),
    totalMb,
    own: (inst.jvmArgs || settings.jvmArgs || '').trim().split(/\s+/).filter(Boolean),
    custom: !!(inst.javaPath || settings.javaPath),
  });
  if (loggingArg) jvm.push(loggingArg);

  let jvmArgs, gameArgs;
  if (profile.arguments) {
    jvmArgs = buildArgs(profile.arguments.jvm, vars, features);
    gameArgs = buildArgs(profile.arguments.game, vars, features);
  } else {
    jvmArgs = [`-Djava.library.path=${nativesDir}`, '-cp', classpath];
    gameArgs = profile.minecraftArguments.split(' ').map((a) => substitute(a, vars));
    gameArgs.push('--width', String(width), '--height', String(height));
  }
  if (!jvmArgs.includes('-cp')) jvmArgs.push('-cp', classpath);

  return { javaPath, args: [...jvm, ...jvmArgs, profile.mainClass, ...gameArgs], gameDir };
}

/*
 * Minecraft runs as its own detached process with its output going to a log file.
 * A normal (attached) child on Windows sits in Node's job object, which Windows kills
 * the moment the launcher exits, so an update restart used to take the game down.
 * Detached, the game survives a launcher restart; the launcher kills it on purpose
 * when the player closes the launcher themselves (see killProcess / main.js).
 */
function tailFile(file, from, onLog) {
  let pos = from, buf = '', busy = false, stopped = false, timer = null, delay = 300;
  const read = () => {
    if (busy || stopped) return false;
    busy = true;
    let got = false;
    try {
      const size = fs.statSync(file).size;
      if (size < pos) pos = 0;
      if (size > pos) {
        got = true;
        const fd = fs.openSync(file, 'r');
        try {
          const chunk = Buffer.alloc(Math.min(size - pos, 4 * 1024 * 1024));
          const n = fs.readSync(fd, chunk, 0, chunk.length, pos);
          pos += n;
          buf += chunk.slice(0, n).toString();
        } finally { fs.closeSync(fd); }
        const lines = buf.split(/\r?\n/);
        buf = lines.pop();
        for (const l of lines) onLog(l);
      }
    } catch {}
    busy = false;
    return got;
  };
  // Poll quickly while startup output streams, then back off to 1 s while quiet so the launcher barely wakes during play.
  const poll = () => {
    if (stopped) return;
    delay = read() ? 300 : Math.min(1000, delay + 150);
    timer = setTimeout(poll, delay);
    timer.unref?.();
  };
  timer = setTimeout(poll, delay);
  timer.unref?.();
  return { flush: () => { read(); if (buf) { onLog(buf); buf = ''; } }, stop: () => { read(); stopped = true; clearTimeout(timer); } };
}

function startProcess({ javaPath, args, gameDir }, onLog, onExit, env = {}) {
  const logDir = path.join(gameDir, 'logs');
  fs.mkdirSync(logDir, { recursive: true });
  const logFile = path.join(logDir, 'epic-client-output.log');
  const fd = fs.openSync(logFile, 'w');
  let child;
  try {
    // No windowsHide here: Minecraft 1.12.2 and older (LWJGL 2) would open its window hidden on Windows.
    // javaw.exe has no console window that would need hiding.
    child = spawn(javaPath, args, { cwd: gameDir, detached: true, stdio: ['ignore', fd, fd], env: { ...process.env, ...linuxGpuEnv(process.env), ...env } });
  } finally { fs.closeSync(fd); }
  const tail = tailFile(logFile, 0, onLog);
  let done = false;
  const finish = (code) => { if (done) return; done = true; tail.stop(); tail.flush(); onExit(code); };
  child.on('error', (e) => { onLog(`[Epic Client] Failed to start Java: ${e.message}`); finish(-1); });
  child.on('exit', (code) => finish(code));
  child.unref();
  return { pid: child.pid, logFile };
}

function isAlive(pid) { try { process.kill(pid, 0); return true; } catch (e) { return e.code === 'EPERM'; } }

/** True only if pid is alive and is a Java process, so a reused pid is never touched. */
function isJava(pid) {
  if (!pid || !isAlive(pid)) return false;
  try {
    if (process.platform === 'win32') {
      const out = execFileSync('tasklist', ['/FI', `PID eq ${pid}`, '/FO', 'CSV', '/NH'], { windowsHide: true }).toString();
      return /"javaw?\.exe"/i.test(out);
    }
    return /java/i.test(fs.readFileSync(`/proc/${pid}/cmdline`, 'utf8'));
  } catch { return false; }
}

/** Re-attach to a game that kept running while the launcher restarted. */
function attachProcess({ pid, logFile }, onLog, onExit) {
  let from = 0;
  try { from = fs.statSync(logFile).size; } catch {}
  const tail = tailFile(logFile, from, onLog);
  const timer = setInterval(() => {
    if (!isAlive(pid)) { clearInterval(timer); tail.stop(); tail.flush(); onExit(null); }
  }, 1000);
  return { pid, logFile };
}

function killProcess(pid) {
  if (!pid) return;
  try {
    if (process.platform === 'win32') execFileSync('taskkill', ['/PID', String(pid), '/T', '/F'], { windowsHide: true, stdio: 'ignore' });
    else process.kill(pid, 'SIGTERM');
  } catch {}
}

module.exports = { prepareLaunch, startProcess, attachProcess, killProcess, isJava, ruleAllows, mavenPath, planLibraries };
