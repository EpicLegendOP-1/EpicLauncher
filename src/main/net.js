const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { Readable, Transform } = require('stream');
const { pipeline } = require('stream/promises');

const UA = 'EpicClient/1.0.0 (Minecraft launcher)';

// A connection that sends nothing for this long is dead; without a limit, a launch waits on it for many minutes.
const STALL_MS = 30000;

/** Aborts when `alive` isn't called for STALL_MS. */
function watchdog() {
  const ctl = new AbortController();
  let timer;
  const alive = () => {
    clearTimeout(timer);
    timer = setTimeout(() => ctl.abort(new Error('The connection stopped responding')), module.exports.STALL_MS);
  };
  alive();
  return { signal: ctl.signal, alive, stop: () => clearTimeout(timer) };
}

/** Node says "terminated" or "fetch failed" when a connection breaks. Players get this instead. */
function brokenConnection(what, url, err) {
  const why = (err.cause && (err.cause.code || err.cause.message)) || err.message;
  return new Error(`${what}: the connection to ${new URL(url).host} keeps breaking (${why}). Check your internet, or try another Wi-Fi, a phone hotspot or a VPN. An antivirus or firewall can also cause this.`);
}

/** Asks for a small answer and reads all of it, again when the connection breaks: { ok, status, text }. */
async function fetchText(url, opts = {}, tries = 4) {
  let lastErr;
  for (let i = 0; i < tries; i++) {
    if (i) await sleep(500 * 2 ** (i - 1));
    const dog = watchdog();
    try {
      const res = await fetch(url, { ...opts, signal: dog.signal, headers: { 'User-Agent': UA, ...(opts.headers || {}) } });
      dog.alive();
      const chunks = [];
      if (res.body) for await (const c of Readable.fromWeb(res.body, { signal: dog.signal })) { dog.alive(); chunks.push(c); }
      if ((res.status === 429 || res.status >= 500) && i < tries - 1) continue;
      return { ok: res.ok, status: res.status, text: Buffer.concat(chunks).toString('utf8') };
    } catch (e) {
      lastErr = dog.signal.aborted ? dog.signal.reason : e;
    } finally { dog.stop(); }
  }
  throw brokenConnection('Could not load what the launcher needs', url, lastErr);
}

async function getText(url, opts) {
  const res = await fetchText(url, opts);
  if (!res.ok) throw new Error(`HTTP ${res.status} for ${url} ${res.text.slice(0, 200)}`);
  return res.text;
}

const getJson = async (url, opts) => JSON.parse(await getText(url, opts));

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

function sha1File(file) {
  return new Promise((resolve, reject) => {
    const h = crypto.createHash('sha1');
    fs.createReadStream(file).on('data', (d) => h.update(d)).on('end', () => resolve(h.digest('hex'))).on('error', reject);
  });
}

async function fileOk(file, sha1, size) {
  try {
    const st = fs.statSync(file);
    if (size && st.size !== size) return false;
    if (sha1) return (await sha1File(file)) === sha1.toLowerCase();
    return st.size > 0;
  } catch { return false; }
}

const sizeOf = (file) => { try { return fs.statSync(file).size; } catch { return 0; } };

/** Antivirus programs on Windows often hold a new file open for a moment, and renaming it fails until they let go. */
async function moveIntoPlace(tmp, dest) {
  for (let i = 0; ; i++) {
    try { return fs.renameSync(tmp, dest); } catch (e) {
      if (i >= 20 || !['EPERM', 'EACCES', 'EBUSY'].includes(e.code)) throw Object.assign(e, { final: true });
      await sleep(500);
    }
  }
}

/**
 * One connection's worth of a download, added to the end of `tmp` when the server can continue there.
 * With `seen` (for a file without a checksum), it only continues while the server still has the same file.
 */
async function fetchInto(url, tmp, onBytes, seen) {
  const have = sizeOf(tmp);
  const dog = watchdog();
  try {
    const res = await fetch(url, { signal: dog.signal, headers: { 'User-Agent': UA, ...(have ? { Range: `bytes=${have}-`, ...(seen ? { 'If-Range': seen.version } : {}) } : {}) } });
    if (res.status === 416) { fs.rmSync(tmp, { force: true }); throw new Error(`HTTP 416 downloading ${url}`); }
    if (!res.ok) {
      const retry = res.status === 408 || res.status === 429 || res.status >= 500;
      throw Object.assign(new Error(`HTTP ${res.status} downloading ${url}`), { final: !retry });
    }
    const range = /^bytes (\d+)-/.exec(res.headers.get('content-range') || '');
    const resumed = res.status === 206 && range && Number(range[1]) === have;
    if (res.status === 206 && !resumed) { fs.rmSync(tmp, { force: true }); throw new Error(`Wrong part of ${url}`); }
    let got = resumed ? have : 0;
    if (seen && !resumed) {
      const etag = res.headers.get('etag');
      seen.version = etag && !etag.startsWith('W/') ? etag : res.headers.get('last-modified');
    }
    const count = new Transform({
      transform(chunk, enc, cb) { dog.alive(); got += chunk.length; onBytes && onBytes(got); cb(null, chunk); },
    });
    await pipeline(Readable.fromWeb(res.body), count, fs.createWriteStream(tmp, { flags: resumed ? 'a' : 'w' }), { signal: dog.signal });
  } catch (e) {
    if (dog.signal.aborted) throw dog.signal.reason;
    if (e.code === 'ENOSPC') throw Object.assign(new Error('Your disk is full. Free some space and try again.'), { final: true });
    throw e;
  } finally { dog.stop(); }
}

async function downloadFile(url, dest, { sha1, size }, onBytes) {
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  const tmp = dest + '.part';
  // Only a checksum can prove that the part of an earlier launch belongs to this file.
  if (!sha1) fs.rmSync(tmp, { force: true });
  const seen = sha1 ? null : { version: null };
  let best = sizeOf(tmp), fails = 0, lastErr;
  // Gives up after 8 tries in a row that brought nothing new (about a minute without internet).
  // A bad connection that keeps moving gets to the end.
  while (fails < 8) {
    try {
      if (!(sha1 && size && sizeOf(tmp) === size)) await fetchInto(url, tmp, onBytes, seen);
      if (sha1 && (await sha1File(tmp)) !== sha1.toLowerCase()) {
        fs.rmSync(tmp, { force: true });
        throw new Error('the file arrived damaged');
      }
      if (!sha1 && size && sizeOf(tmp) !== size) { fs.rmSync(tmp, { force: true }); throw new Error('the file arrived damaged'); }
      await moveIntoPlace(tmp, dest);
      return true;
    } catch (e) {
      if (e.final) throw e;
      lastErr = e;
      const now = sizeOf(tmp);
      if (now > best) { best = now; fails = 0; } else fails++;
      if (seen && !seen.version) fs.rmSync(tmp, { force: true });
      await sleep(Math.min(10000, 600 * 2 ** fails) * module.exports.PATIENCE);
    }
  }
  throw brokenConnection(`Could not finish downloading ${path.basename(dest)}`, url, lastErr);
}

const active = new Map(); // dest -> { promise, listeners }: two launches must not write the same file at once

/** Download url -> dest. Skips if dest already matches sha1/size. onBytes gets the bytes of this file so far. */
async function download(url, dest, { sha1, size, force, onBytes } = {}) {
  let a = active.get(dest);
  if (!a) {
    const listeners = new Set();
    a = { listeners };
    a.promise = (async () => {
      if (!force && (await fileOk(dest, sha1, size))) return false;
      return downloadFile(url, dest, { sha1, size }, (n) => { for (const l of listeners) l(n); });
    })().finally(() => active.delete(dest));
    active.set(dest, a);
  }
  if (onBytes) a.listeners.add(onBytes);
  return a.promise;
}

/**
 * Run download jobs with limited concurrency, reporting progress as (files done, files, { got, size }).
 * The bytes only count files whose size is known.
 */
async function downloadMany(jobs, onProgress, concurrency = 12) {
  let done = 0, idx = 0, failed = false, got = 0, last = 0;
  const total = jobs.length;
  const size = jobs.reduce((n, j) => n + (j.size || 0), 0);
  const report = () => { last = Date.now(); onProgress && onProgress(done, total, size ? { got, size } : undefined); };
  report();
  async function worker() {
    while (idx < jobs.length && !failed) {
      const job = jobs[idx++];
      let mine = 0;
      const onBytes = (n) => { if (!job.size) return; got += n - mine; mine = n; if (!failed && Date.now() - last > 250) report(); };
      try { await download(job.url, job.path, { ...job, onBytes }); } catch (e) { failed = true; throw e; }
      if (failed) return;
      if (job.size) { got += job.size - mine; mine = job.size; }
      done++;
      report();
    }
  }
  await Promise.all(Array.from({ length: Math.min(concurrency, jobs.length || 1) }, worker));
}

module.exports = { UA, STALL_MS, PATIENCE: 1, fetchText, getText, getJson, download, downloadMany, sha1File, fileOk, sleep };
