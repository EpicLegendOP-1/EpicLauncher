/*
 * Laptops with two graphics cards: Windows and Linux often give Java the slow integrated GPU that saves power.
 * On Windows this makes the same entry as Settings > Display > Graphics > High performance for this Windows user only.
 * On Linux this sets PRIME / NVIDIA render offload environment variables when a second discrete GPU is present.
 * Anything the player already configured stays as it is.
 */
const { execFile } = require('child_process');
const fs = require('fs');
const path = require('path');

const KEY = 'HKCU\\Software\\Microsoft\\DirectX\\UserGpuPreferences';

const reg = (args) => new Promise((done) => {
  execFile(path.join(process.env.SystemRoot || 'C:\\Windows', 'System32', 'reg.exe'), args, { windowsHide: true, timeout: 3000 }, (e) => done(!e));
});

/** Never fails: without it the game starts as before. */
async function preferFast(java) {
  if (process.platform !== 'win32' || !java || !path.isAbsolute(java)) return false;
  if (await reg(['query', KEY, '/v', java])) return false;
  return reg(['add', KEY, '/v', java, '/t', 'REG_SZ', '/d', 'GpuPreference=2;', '/f']);
}

const read = (...at) => { try { return fs.readFileSync(path.join(...at), 'utf8').trim().toLowerCase(); } catch { return ''; } };
const NVIDIA = '0x10de', AMD = '0x1002', INTEL = '0x8086', GB = 1024 ** 3;

/**
 * Linux: what the game needs in its environment to run on the stronger of two graphics cards. The card that shows the
 * screen is the weak one only when it sits inside the processor. On many desktops it is the other way round (the screen
 * is on the real card and the processor has a small one too), so without being sure this changes nothing.
 */
function linuxGpuEnv(env = process.env, { platform = process.platform, drmDir = '/sys/class/drm', nvidiaProc = '/proc/driver/nvidia' } = {}) {
  if (platform !== 'linux') return {};
  if ('DRI_PRIME' in env || '__NV_PRIME_RENDER_OFFLOAD' in env || '__GLX_VENDOR_LIBRARY_NAME' in env) return {};
  let cards;
  try {
    cards = fs.readdirSync(drmDir).filter((n) => /^card\d+$/.test(n)).map((n) => {
      const dev = path.join(drmDir, n, 'device');
      return { boot: read(dev, 'boot_vga'), vendor: read(dev, 'vendor'), memory: +read(dev, 'mem_info_vram_total') || 0, slot: path.basename(fs.realpathSync(dev)) };
    });
  } catch {
    return {};
  }
  const screen = cards.find((c) => c.boot === '1'), others = cards.filter((c) => c.boot === '0');
  if (!screen || others.length !== 1) return {};
  const [other] = others;
  // Intel's own graphics are always at 00:02.0, its separate cards are not. AMD's have little memory of their own.
  const inside = screen.vendor === INTEL ? /^0000:00:/.test(screen.slot) : screen.vendor === AMD && screen.memory > 0 && screen.memory <= 2 * GB;
  if (!inside) return {};
  if (other.vendor === NVIDIA) {
    // NVIDIA's own driver; the free one (Nouveau) listens to DRI_PRIME
    if (fs.existsSync(nvidiaProc)) return { __NV_PRIME_RENDER_OFFLOAD: '1', __GLX_VENDOR_LIBRARY_NAME: 'nvidia', __VK_LAYER_NV_optimus: 'NVIDIA_only' };
    return { DRI_PRIME: '1' };
  }
  return other.vendor === AMD && other.memory > 2 * GB ? { DRI_PRIME: '1' } : {};
}

module.exports = { preferFast, linuxGpuEnv };
