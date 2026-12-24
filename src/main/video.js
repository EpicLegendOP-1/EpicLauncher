/*
 * Video encoder for Epic Rewind. The game draws every frame of an export and sends it here through
 * the local bridge; a hidden page encodes it with the browser's own H.264 encoder (on the graphics
 * card when it can) and the MP4 is written to the player's video folder. Nothing leaves the computer.
 */
const fs = require('fs');
const path = require('path');
const { BrowserWindow, ipcMain } = require('electron');
const videoFolder = require('./video-folder');

const jobs = new Map();
let nextId = 1;

/** Only videos in the player's video folder, or in a Minecraft folder's epic-rewind/videos, are written. */
function checkFile(file) {
  const f = path.resolve(String(file || ''));
  const dir = path.dirname(f);
  const inGame = path.basename(dir) === 'videos' && path.basename(path.dirname(dir)) === 'epic-rewind';
  if (!/^Epic Rewind .+\.mp4$/.test(path.basename(f)) || (!inGame && dir !== path.resolve(videoFolder.current()))) throw new Error('That is not an Epic Rewind video.');
  if (!videoFolder.writable(dir)) throw new Error('Videos can\'t be saved in that folder. Pick another one.');
  return f;
}

const int = (v, min, max, what) => {
  const n = Number(v);
  if (!Number.isInteger(n) || n < min || n > max) throw new Error(`Bad ${what}`);
  return n;
};

class Job {
  constructor(o) {
    this.file = checkFile(o.file);
    this.width = int(o.width, 16, 4096, 'width') & ~1;
    this.height = int(o.height, 16, 4096, 'height') & ~1;
    this.fps = int(o.fps, 1, 240, 'frame rate');
    this.quality = int(o.quality, 0, 2, 'quality');
    this.wantsSound = o.sound === true;
    this.id = String(nextId++);
    this.frames = 0;
    this.waiting = new Map();
    this.nextCall = 1;
  }

  async open() {
    this.fd = fs.openSync(this.file, 'wx'); // never over a file that is already there
    this.win = new BrowserWindow({
      show: false,
      webPreferences: { preload: path.join(__dirname, 'video-preload.js'), backgroundThrottling: false, contextIsolation: true, sandbox: true },
    });
    this.win.webContents.on('render-process-gone', () => this.fail(new Error('The video encoder stopped.')));
    await this.win.loadFile(path.join(__dirname, '..', 'renderer', 'video.html'));
    const { width, height, fps, quality, wantsSound } = this;
    this.sound = (await this.call('start', { width, height, fps, quality, sound: wantsSound })).sound;
    this.touch();
  }

  /** Asks the page to do something and waits for its answer. */
  call(what, data) {
    return new Promise((resolve, reject) => {
      if (!this.win || this.win.isDestroyed()) return reject(new Error('The video encoder stopped.'));
      const n = this.nextCall++;
      this.waiting.set(n, { resolve, reject });
      this.win.webContents.send('video', n, what, data);
    });
  }

  answer(n, error, value) {
    const w = this.waiting.get(n);
    this.waiting.delete(n);
    if (w) error ? w.reject(new Error(error)) : w.resolve(value);
  }

  write(data, position) {
    fs.writeSync(this.fd, data, 0, data.length, position);
  }

  /** An export the game gave up on (or crashed in) is cleaned up after two quiet minutes. */
  touch() {
    clearTimeout(this.timer);
    this.timer = setTimeout(() => this.close(true), 120000);
  }

  fail(e) {
    for (const w of this.waiting.values()) w.reject(e);
    this.waiting.clear();
  }

  close(remove) {
    clearTimeout(this.timer);
    jobs.delete(this.id);
    this.fail(new Error('The export was cancelled.'));
    if (this.win && !this.win.isDestroyed()) this.win.destroy();
    this.win = null;
    const ours = this.fd !== undefined;
    if (ours) { try { fs.closeSync(this.fd); } catch { /* already closed */ } this.fd = undefined; }
    if (remove && ours)fs.rm(this.file, { force: true }, () => {});
  }
}

const jobOf = (e) => [...jobs.values()].find((j) => j.win && !j.win.isDestroyed() && j.win.webContents === e.sender);

function register() {
  ipcMain.on('video:answer', (e, n, error, value) => jobOf(e)?.answer(n, error, value));
  ipcMain.on('video:write', (e, data, position) => {
    const j = jobOf(e);
    if (!j) return;
    try { j.write(data, position); } catch (err) { j.error = err.code === 'ENOSPC' ? 'The disk is full.' : `The video could not be saved (${err.code || err.message}).`; }
  });
}

const get = (id) => {
  const j = jobs.get(id);
  if (!j) throw new Error('That export is not running any more.');
  if (j.error) throw new Error(j.error);
  j.touch();
  return j;
};

async function start(o) {
  const j = new Job(o);
  jobs.set(j.id, j);
  try { await j.open(); } catch (e) { j.close(true); throw e; }
  return { id: j.id, sound: j.sound };
}

async function frame(id, data) {
  const j = get(id);
  if (data.length !== j.width * j.height * 3 / 2) throw new Error('Wrong picture size');
  await j.call('frame', data);
  j.frames++;
  return {};
}

/** One second of sound, see SoundTrack.java. */
async function sound(id, data) {
  const j = get(id);
  if (j.sound) await j.call('sound', data);
  return {};
}

async function end(id) {
  const j = get(id);
  await j.call('end');
  if (j.error) { const m = j.error; j.close(true); throw new Error(m); }
  j.close(false);
  return {};
}

function cancel(id) {
  jobs.get(id)?.close(true);
  return {};
}

const MAX_FRAME = 4096 * 4096 * 3 / 2;

module.exports = { register, start, frame, sound, end, cancel, MAX_FRAME };
