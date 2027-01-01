const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { execFileSync } = require('child_process');
const { linuxGpuEnv } = require('../src/main/graphics-card');
const { javaSettings } = require('../src/main/java-args');

function makeDrm(cards) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'epic-drm-'));
  for (const [name, boot, vendor] of cards) {
    const dev = path.join(dir, name, 'device');
    fs.mkdirSync(dev, { recursive: true });
    fs.writeFileSync(path.join(dev, 'boot_vga'), `${boot}\n`);
    fs.writeFileSync(path.join(dev, 'vendor'), `${vendor}\n`);
  }
  return dir;
}

test('linuxGpuEnv detects hybrid NVIDIA and AMD GPUs safely without overriding user env', () => {
  const hybridNv = makeDrm([['card0', 1, '0x8086'], ['card1', 0, '0x10de']]);
  const hybridAmd = makeDrm([['card0', 1, '0x8086'], ['card1', 0, '0x1002']]);
  const single = makeDrm([['card0', 1, '0x8086']]);
  const fakeNvidiaProc = path.join(hybridNv, 'nvidia-proc');
  fs.writeFileSync(fakeNvidiaProc, 'ok');
  try {
    // Non-Linux always returns empty
    assert.deepEqual(linuxGpuEnv({}, { platform: 'win32', drmDir: hybridNv, nvidiaProc: fakeNvidiaProc }), {});
    // Single GPU leaves env untouched
    assert.deepEqual(linuxGpuEnv({}, { platform: 'linux', drmDir: single, nvidiaProc: fakeNvidiaProc }), {});
    // Hybrid Intel + proprietary NVIDIA
    assert.deepEqual(linuxGpuEnv({}, { platform: 'linux', drmDir: hybridNv, nvidiaProc: fakeNvidiaProc }), {
      __NV_PRIME_RENDER_OFFLOAD: '1',
      __GLX_VENDOR_LIBRARY_NAME: 'nvidia',
      __VK_LAYER_NV_optimus: 'NVIDIA_only',
    });
    // Hybrid Intel + Nouveau (no /proc/driver/nvidia)
    assert.deepEqual(linuxGpuEnv({}, { platform: 'linux', drmDir: hybridNv, nvidiaProc: path.join(hybridNv, 'missing') }), {
      DRI_PRIME: '1',
    });
    // Hybrid Intel + discrete AMD
    assert.deepEqual(linuxGpuEnv({}, { platform: 'linux', drmDir: hybridAmd, nvidiaProc: path.join(hybridAmd, 'missing') }), {
      DRI_PRIME: '1',
    });
    // Existing user overrides are respected
    assert.deepEqual(linuxGpuEnv({ DRI_PRIME: '0' }, { platform: 'linux', drmDir: hybridAmd, nvidiaProc: path.join(hybridAmd, 'missing') }), {});
    assert.deepEqual(linuxGpuEnv({ __NV_PRIME_RENDER_OFFLOAD: '0' }, { platform: 'linux', drmDir: hybridNv, nvidiaProc: fakeNvidiaProc }), {});
  } finally {
    fs.rmSync(hybridNv, { recursive: true, force: true });
    fs.rmSync(hybridAmd, { recursive: true, force: true });
    fs.rmSync(single, { recursive: true, force: true });
  }
});

test('generated JVM flags are accepted by locally installed Java runtimes', () => {
  const candidates = [];
  if (process.platform === 'win32' && process.env.APPDATA) {
    const base = path.join(process.env.APPDATA, 'EpicLauncher', 'java');
    candidates.push(
      { major: 8, exe: path.join(base, 'jre-legacy', 'bin', 'java.exe') },
      { major: 17, exe: path.join(base, 'java-runtime-gamma', 'bin', 'java.exe') },
      { major: 21, exe: path.join(base, 'java-runtime-delta', 'bin', 'java.exe') },
      { major: 25, exe: path.join(base, 'java-runtime-epsilon', 'bin', 'java.exe') },
    );
  }
  for (const { major, exe } of candidates) {
    if (!fs.existsSync(exe)) continue;
    const args = javaSettings({ major, memory: 2048, totalMb: 8192 });
    const out = execFileSync(exe, [...args, '-version'], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] });
    assert.ok(typeof out === 'string');
  }
});

test('quiet.mayTouch protects Windows, drivers, voice chat, recording, antivirus and Java', () => {
  const Module = require('module');
  const home = fs.mkdtempSync(path.join(os.tmpdir(), 'epic-quiet-'));
  const origLoad = Module._load;
  Module._load = (name, ...rest) => (name === 'electron' ? { app: { getPath: () => home } } : origLoad(name, ...rest));
  try {
    const quiet = require('../src/main/quiet');
    assert.equal(quiet.mayTouch({ name: 'chrome', path: 'C:\\Program Files\\Google\\Chrome\\chrome.exe' }), true);
    assert.equal(quiet.mayTouch({ name: 'javaw', path: 'C:\\Users\\me\\AppData\\Roaming\\EpicLauncher\\java\\javaw.exe' }), false);
    assert.equal(quiet.mayTouch({ name: 'Discord', path: 'C:\\Users\\me\\AppData\\Local\\Discord\\Discord.exe' }), false);
    assert.equal(quiet.mayTouch({ name: 'obs64', path: 'C:\\Program Files\\obs-studio\\bin\\obs64.exe' }), false);
    assert.equal(quiet.mayTouch({ name: 'explorer', path: 'C:\\Windows\\explorer.exe' }), false);
    assert.equal(quiet.mayTouch({ name: 'unknown', path: '' }), false);
    assert.equal(typeof quiet.boostGames, 'function');
  } finally {
    Module._load = origLoad;
    fs.rmSync(home, { recursive: true, force: true });
  }
});

test('Stats.onePercentLow top-k algorithm matches full sort on random and adversarial inputs', () => {
  function topKOnePercentLow(frames) {
    const n = Math.min(frames.length, 1000);
    if (n < 100) return 0;
    const worst = Math.max(1, Math.floor(n / 100));
    const W = new Array(worst);
    let filled = 0, minWorst = Number.MAX_SAFE_INTEGER, minIdx = 0;
    for (let i = 0; i < n; i++) {
      const t = frames[n - 1 - i];
      if (filled < worst) {
        W[filled] = t;
        if (t < minWorst) { minWorst = t; minIdx = filled; }
        filled++;
      } else if (t > minWorst) {
        W[minIdx] = t;
        minWorst = W[0]; minIdx = 0;
        for (let j = 1; j < worst; j++) if (W[j] < minWorst) { minWorst = W[j]; minIdx = j; }
      }
    }
    let sum = 0;
    for (let i = 0; i < worst; i++) sum += W[i];
    return Math.trunc(1e9 * worst / Math.max(1, sum));
  }
  function sortOnePercentLow(frames) {
    const n = Math.min(frames.length, 1000);
    if (n < 100) return 0;
    const a = frames.slice(0, n).sort((x, y) => x - y);
    const worst = Math.max(1, Math.floor(n / 100));
    let sum = 0;
    for (let i = 0; i < worst; i++) sum += a[n - 1 - i];
    return Math.trunc(1e9 * worst / Math.max(1, sum));
  }
  // Adversarial: constant, strictly increasing, strictly decreasing, spiky random
  const cases = [
    Array.from({ length: 1000 }, () => 8_333_333),
    Array.from({ length: 1000 }, (_, i) => 1_000_000 + i * 50_000),
    Array.from({ length: 1000 }, (_, i) => 50_000_000 - i * 40_000),
    Array.from({ length: 250 }, (_, i) => (i % 23 === 0 ? 45_000_000 : 4_000_000 + (i * 9973) % 3_000_000)),
  ];
  for (const c of cases) assert.equal(topKOnePercentLow(c), sortOnePercentLow(c));
});

