/*
 * Laptops with two graphics cards: Windows chooses which one a program gets and often gives Java the slow one that
 * saves power. This makes the same entry as Windows' own Settings > Display > Graphics > High performance, for the Java
 * the launcher downloaded and for this Windows user only. An entry that is already there was made by the player and stays.
 */
const { execFile } = require('child_process');
const path = require('path');

const KEY = 'HKCU\\Software\\Microsoft\\DirectX\\UserGpuPreferences';

const reg = (args) => new Promise((done) => {
  execFile(path.join(process.env.SystemRoot || 'C:\\Windows', 'System32', 'reg.exe'), args, { windowsHide: true, timeout: 3000 }, (e) => done(!e));
});

/** Never fails: without it the game starts as before. */
async function preferFast(java) {
  if (process.platform !== 'win32') return false;
  if (await reg(['query', KEY, '/v', java])) return false;
  return reg(['add', KEY, '/v', java, '/t', 'REG_SZ', '/d', 'GpuPreference=2;', '/f']);
}

module.exports = { preferFast };
