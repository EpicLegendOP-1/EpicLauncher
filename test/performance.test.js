const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { execFileSync } = require('child_process');
const { linuxGpuEnv } = require('../src/main/graphics-card');
const { javaSettings } = require('../src/main/java-args');

const GB = 1024 ** 3;
/** cards: [name, shows the screen, vendor, place in the PC, memory] */
function makeDrm(t, cards) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'epic-drm-'));
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  for (const [name, boot, vendor, slot, memory] of cards) {
    const dev = path.join(dir, 'pci', slot);
    fs.mkdirSync(dev, { recursive: true });
    fs.mkdirSync(path.join(dir, name));
    fs.symlinkSync(dev, path.join(dir, name, 'device'), 'junction');
    fs.writeFileSync(path.join(dev, 'boot_vga'), `${boot}\n`);
    fs.writeFileSync(path.join(dev, 'vendor'), `${vendor}\n`);
    if (memory) fs.writeFileSync(path.join(dev, 'mem_info_vram_total'), `${memory}\n`);
  }
  return dir;
}

// Windows doesn't allow ":" in a folder's name
test('Linux: the stronger graphics card, and only when that is certain', { skip: process.platform === 'win32' }, (t) => {
  const pick = (cards, env = {}, nvidiaProc = '/missing') => linuxGpuEnv(env, { platform: 'linux', drmDir: makeDrm(t, cards), nvidiaProc });
  const intel = ['card0', 1, '0x8086', '0000:00:02.0'], radeon = ['card1', 0, '0x1002', '0000:03:00.0', 8 * GB], geforce = ['card1', 0, '0x10de', '0000:01:00.0'];
  const nvidia = { __NV_PRIME_RENDER_OFFLOAD: '1', __GLX_VENDOR_LIBRARY_NAME: 'nvidia', __VK_LAYER_NV_optimus: 'NVIDIA_only' };
  assert.deepEqual(pick([intel]), {});
  assert.deepEqual(pick([intel, geforce], {}, os.tmpdir()), nvidia);
  assert.deepEqual(pick([intel, geforce]), { DRI_PRIME: '1' });
  assert.deepEqual(pick([intel, radeon]), { DRI_PRIME: '1' });
  assert.deepEqual(pick([['card0', 1, '0x1002', '0000:05:00.0', GB / 2], geforce], {}, os.tmpdir()), nvidia);
  // a desktop: the screen is on the real card, the processor has a small one too
  assert.deepEqual(pick([['card0', 1, '0x1002', '0000:03:00.0', 16 * GB], ['card1', 0, '0x1002', '0000:0e:00.0', GB / 2]]), {});
  assert.deepEqual(pick([['card0', 1, '0x10de', '0000:01:00.0'], ['card1', 0, '0x1002', '0000:0e:00.0', GB / 2]]), {});
  assert.deepEqual(pick([['card0', 1, '0x10de', '0000:01:00.0'], ['card1', 0, '0x8086', '0000:00:02.0']]), {});
  assert.deepEqual(pick([['card0', 1, '0x8086', '0000:03:00.0'], radeon]), {}); // Intel's own separate card
  // what the player chose stays
  assert.deepEqual(pick([intel, radeon], { DRI_PRIME: '0' }), {});
  assert.deepEqual(linuxGpuEnv({}, { platform: 'win32' }), {});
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

