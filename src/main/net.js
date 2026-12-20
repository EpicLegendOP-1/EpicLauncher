const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { Readable } = require('stream');
const { pipeline } = require('stream/promises');

const UA = 'EpicLauncher/1.0.0 (Minecraft launcher)';

async function fetchRetry(url, opts = {}, tries = 3) {
  let lastErr;
  for (let i = 0; i < tries; i++) {
    try {
      const res = await fetch(url, { ...opts, headers: { 'User-Agent': UA, ...(opts.headers || {}) } });
      if (res.status === 429 || res.status >= 500) {
        lastErr = new Error(`HTTP ${res.status} for ${url}`);
        await sleep(800 * (i + 1));
        continue;
      }
      return res;
    } catch (e) {
      lastErr = e;
      await sleep(500 * (i + 1));
    }
  }
  throw lastErr;
}

async function getJson(url, opts) {
  const res = await fetchRetry(url, opts);
  if (!res.ok) {
    const body = await res.text().catch(() => '');
    throw new Error(`HTTP ${res.status} for ${url} ${body.slice(0, 200)}`);
  }
  return res.json();
}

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

/** Download url -> dest. Skips if dest already matches sha1/size. */
async function download(url, dest, { sha1, size, force } = {}) {
  if (!force && (await fileOk(dest, sha1, size))) return false;
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  let lastErr;
  for (let i = 0; i < 3; i++) {
    try {
      const res = await fetchRetry(url);
      if (!res.ok) throw new Error(`HTTP ${res.status} downloading ${url}`);
      const tmp = dest + '.part';
      await pipeline(Readable.fromWeb(res.body), fs.createWriteStream(tmp));
      if (sha1 && (await sha1File(tmp)) !== sha1.toLowerCase()) throw new Error(`Checksum mismatch for ${url}`);
      fs.renameSync(tmp, dest);
      return true;
    } catch (e) { lastErr = e; await sleep(600 * (i + 1)); }
  }
  throw lastErr;
}

/** Run download jobs with limited concurrency, reporting progress. */
async function downloadMany(jobs, onProgress, concurrency = 12) {
  let done = 0;
  let idx = 0;
  const total = jobs.length;
  onProgress && onProgress(0, total);
  async function worker() {
    while (idx < jobs.length) {
      const job = jobs[idx++];
      await download(job.url, job.path, job);
      done++;
      onProgress && onProgress(done, total);
    }
  }
  await Promise.all(Array.from({ length: Math.min(concurrency, jobs.length || 1) }, worker));
}

module.exports = { UA, fetchRetry, getJson, download, downloadMany, sha1File, fileOk, sleep };
