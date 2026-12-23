/*
 * Where Epic Rewind saves videos: Videos\Captures on this PC, or a folder the player picked.
 * One choice for every instance. Only this file changes it, through a real folder window, so a
 * request to the local bridge can never point the video writer at some other place.
 */
const fs = require('fs');
const path = require('path');
const { app, dialog, BrowserWindow } = require('electron');
const { P, readJson, writeJson } = require('./paths');

let picking = false;

const standard = () => path.join(app.getPath('videos'), 'Captures');

function chosen() {
  const f = readJson(P.settings, {}).videoFolder;
  return typeof f === 'string' && path.isAbsolute(f) ? f : null;
}

function writable(dir) {
  try { fs.mkdirSync(dir, { recursive: true }); fs.accessSync(dir, fs.constants.W_OK); return true; } catch { return false; }
}

/** The folder new videos go to. A picked folder that is gone (an unplugged drive) falls back to the standard one. */
function current() {
  const f = chosen();
  return f && writable(f) ? f : standard();
}

function save(folder) {
  const s = readJson(P.settings, {});
  if (folder) s.videoFolder = folder; else delete s.videoFolder;
  writeJson(P.settings, s);
}

const info = () => ({ folder: current(), standard: !chosen() || current() === standard(), picking });

/** Opens the folder window. With "above" it shows on top of the game. */
async function pick(parent, above = false) {
  if (picking) return info();
  picking = true;
  let host = null;
  try {
    if (above) {
      host = new BrowserWindow({ width: 1, height: 1, frame: false, transparent: true, skipTaskbar: true, alwaysOnTop: true, center: true });
      host.setAlwaysOnTop(true, 'screen-saver');
      host.focus();
    }
    const dir = current();
    writable(dir);
    const r = await dialog.showOpenDialog(host || parent, { title: 'Where should Epic Rewind save your videos?', defaultPath: dir, buttonLabel: 'Save videos here', properties: ['openDirectory', 'createDirectory'] });
    const f = !r.canceled && r.filePaths[0];
    if (f) {
      if (!writable(f)) throw new Error('Epic Client can\'t save files in that folder. Pick another one.');
      save(path.resolve(f) === path.resolve(standard()) ? null : f);
    }
  } finally {
    picking = false;
    if (host && !host.isDestroyed()) host.destroy();
  }
  return info();
}

function reset() {
  save(null);
  return info();
}

module.exports = { info, current, pick, reset, writable };
