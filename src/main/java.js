const fs = require('fs');
const path = require('path');
const { P } = require('./paths');
const { getJson, downloadMany } = require('./net');

const RUNTIME_INDEX =
  'https://piston-meta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json';

function platformKey() {
  const arch = process.arch;
  if (process.platform === 'win32') return arch === 'arm64' ? 'windows-arm64' : arch === 'ia32' ? 'windows-x86' : 'windows-x64';
  if (process.platform === 'darwin') return arch === 'arm64' ? 'mac-os-arm64' : 'mac-os';
  return arch === 'ia32' ? 'linux-i386' : 'linux';
}

function javaExe(dir) {
  if (process.platform === 'win32') return path.join(dir, 'bin', 'javaw.exe');
  if (process.platform === 'darwin') return path.join(dir, 'jre.bundle', 'Contents', 'Home', 'bin', 'java');
  return path.join(dir, 'bin', 'java');
}

/**
 * Make sure the Mojang Java runtime `component` (e.g. java-runtime-delta, jre-legacy)
 * is installed. Returns the path to the java executable.
 */
async function ensureJava(component, onProgress) {
  component = component || 'jre-legacy';
  const dir = path.join(P.java, component);
  const exe = javaExe(dir);
  const marker = path.join(dir, '.complete');
  if (fs.existsSync(exe) && fs.existsSync(marker)) return exe;

  const index = await getJson(RUNTIME_INDEX);
  const plat = index[platformKey()] || {};
  const entries = plat[component];
  if (!entries || !entries.length) throw new Error(`No Java runtime "${component}" available for ${platformKey()}`);
  const manifest = await getJson(entries[0].manifest.url);

  const jobs = [];
  const execs = [];
  for (const [rel, f] of Object.entries(manifest.files)) {
    const target = path.join(dir, rel);
    if (f.type === 'directory') fs.mkdirSync(target, { recursive: true });
    else if (f.type === 'file') {
      const raw = f.downloads.raw;
      jobs.push({ url: raw.url, path: target, sha1: raw.sha1, size: raw.size });
      if (f.executable) execs.push(target);
    }
  }
  await downloadMany(jobs, (d, t, b) => onProgress && onProgress(`Downloading Java (${component})`, d, t, b), 16);
  // symlinks (mac/linux only)
  for (const [rel, f] of Object.entries(manifest.files)) {
    if (f.type === 'link') {
      const target = path.join(dir, rel);
      try { fs.rmSync(target, { force: true }); fs.symlinkSync(f.target, target); } catch {}
    }
  }
  if (process.platform !== 'win32') for (const e of execs) { try { fs.chmodSync(e, 0o755); } catch {} }
  fs.writeFileSync(marker, entries[0].version.name || 'ok');
  return exe;
}

module.exports = { ensureJava };
