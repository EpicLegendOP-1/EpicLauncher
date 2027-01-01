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
  if (process.platform !== 'win32' || !java) return false;
  if (await reg(['query', KEY, '/v', java])) return false;
  return reg(['add', KEY, '/v', java, '/t', 'REG_SZ', '/d', 'GpuPreference=2;', '/f']);
}

/**
 * On hybrid-GPU Linux laptops, pick the non-boot discrete graphics card unless the user already set GPU offload env vars.
 * Never throws; returns an object of extra env vars to merge into the game process.
 */
function linuxGpuEnv(env = process.env, { platform = process.platform, drmDir = '/sys/class/drm', nvidiaProc = '/proc/driver/nvidia' } = {}) {
  if (platform !== 'linux') return {};
  if (env.DRI_PRIME || env.__NV_PRIME_RENDER_OFFLOAD || env.__GLX_VENDOR_LIBRARY_NAME) return {};
  let cards;
  try {
    cards = fs.readdirSync(drmDir).filter((n) => /^card\d+$/.test(n));
  } catch {
    return {};
  }
  if (cards.length < 2) return {};
  let bootFound = false;
  const discrete = [];
  for (const card of cards) {
    const dev = path.join(drmDir, card, 'device');
    try {
      const boot = fs.readFileSync(path.join(dev, 'boot_vga'), 'utf8').trim();
      const vendor = fs.readFileSync(path.join(dev, 'vendor'), 'utf8').trim().toLowerCase();
      if (boot === '1') bootFound = true;
      else if (boot === '0') discrete.push(vendor);
    } catch {}
  }
  if (!bootFound || !discrete.length) return {};
  if (discrete.includes('0x10de')) {
    // Proprietary NVIDIA driver exposes /proc/driver/nvidia; open-source Nouveau uses DRI_PRIME.
    if (fs.existsSync(nvidiaProc)) {
      return {
        __NV_PRIME_RENDER_OFFLOAD: '1',
        __GLX_VENDOR_LIBRARY_NAME: 'nvidia',
        __VK_LAYER_NV_optimus: 'NVIDIA_only',
      };
    }
    return { DRI_PRIME: '1' };
  }
  if (discrete.includes('0x1002') || discrete.includes('0x8086')) return { DRI_PRIME: '1' };
  return {};
}

module.exports = { preferFast, linuxGpuEnv };
