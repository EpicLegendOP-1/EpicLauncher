// Run with: node --test test/net.test.js
const test = require('node:test');
const assert = require('node:assert');
const http = require('http');
const fs = require('fs');
const os = require('os');
const path = require('path');
const crypto = require('crypto');
const net = require('../src/main/net');

net.STALL_MS = 300;
net.PATIENCE = 0.02;
const body = crypto.randomBytes(1000000);
const sha1 = crypto.createHash('sha1').update(body).digest('hex');

async function serve(t, handler) {
  const hits = [];
  const server = http.createServer((req, res) => { hits.push(req.headers.range || ''); handler(req, res, hits.length); });
  await new Promise((r) => server.listen(0, '127.0.0.1', r));
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'epic-net-'));
  t.after(() => { server.closeAllConnections(); server.close(); fs.rmSync(dir, { recursive: true, force: true }); });
  return { url: `http://127.0.0.1:${server.address().port}/modules`, dest: path.join(dir, 'modules'), hits };
}
const from = (req) => Number((/bytes=(\d+)-/.exec(req.headers.range || '') || [0, 0])[1]);
/** Sends `n` bytes from where the client asked, then goes silent (or ends when that was the rest). */
function part(req, res, n, ranges = true) {
  const at = ranges ? from(req) : 0;
  res.writeHead(at ? 206 : 200, { 'content-length': body.length - at, ...(at ? { 'content-range': `bytes ${at}-${body.length - 1}/${body.length}` } : {}) });
  res.write(body.subarray(at, at + n));
  if (at + n >= body.length) res.end();
}

test('a download that freezes continues where it stopped', async (t) => {
  const s = await serve(t, (req, res) => part(req, res, 150000));
  await net.download(s.url, s.dest, { sha1, size: body.length });
  assert.ok(fs.readFileSync(s.dest).equals(body));
  assert.strictEqual(s.hits.length, 7); // as many connections as it takes, because each one brought something
  assert.strictEqual(s.hits[1], 'bytes=150000-');
});

test('a server that cannot continue sends the whole file again', async (t) => {
  const s = await serve(t, (req, res, n) => part(req, res, n === 1 ? 150000 : body.length, false));
  await net.download(s.url, s.dest, { sha1, size: body.length });
  assert.ok(fs.readFileSync(s.dest).equals(body));
});

test('a part left by an earlier launch is used, a wrong one is thrown away', async (t) => {
  const s = await serve(t, (req, res) => part(req, res, body.length));
  fs.writeFileSync(s.dest + '.part', body.subarray(0, 400000));
  await net.download(s.url, s.dest, { sha1, size: body.length });
  assert.deepStrictEqual(s.hits, ['bytes=400000-']);
  fs.rmSync(s.dest);
  fs.writeFileSync(s.dest + '.part', Buffer.alloc(400000));
  await net.download(s.url, s.dest, { sha1, size: body.length });
  assert.ok(fs.readFileSync(s.dest).equals(body));
});

test('a server that never answers ends in a clear error', async (t) => {
  const s = await serve(t, () => {});
  await assert.rejects(net.download(s.url, s.dest, { sha1, size: body.length }), /Could not finish downloading modules: the connection to 127\.0\.0\.1.*keeps breaking/);
});

test('a missing file fails at once', async (t) => {
  const s = await serve(t, (req, res) => { res.writeHead(404); res.end(); });
  await assert.rejects(net.download(s.url, s.dest, { sha1 }), /HTTP 404/);
  assert.strictEqual(s.hits.length, 1);
});

test('two launches share one download', async (t) => {
  const s = await serve(t, (req, res) => part(req, res, body.length));
  await Promise.all([net.download(s.url, s.dest, { sha1 }), net.download(s.url, s.dest, { sha1 })]);
  assert.strictEqual(s.hits.length, 1);
});

test('progress has the bytes of a file that is still downloading', async (t) => {
  const s = await serve(t, (req, res) => part(req, res, 400000));
  const seen = [];
  await net.downloadMany([{ url: s.url, path: s.dest, sha1, size: body.length }], (d, n, b) => seen.push([d, b.got]));
  assert.ok(seen.some(([d, got]) => d === 0 && got > 0));
  assert.deepStrictEqual(seen.at(-1), [1, body.length]);
  for (let i = 1; i < seen.length; i++) assert.ok(seen[i][1] >= seen[i - 1][1]);
});

test('JSON that freezes is asked for again', async (t) => {
  const s = await serve(t, (req, res, n) => { res.write('{"a":'); if (n > 1) res.end('1}'); });
  assert.deepStrictEqual(await net.getJson(s.url), { a: 1 });
});

test('a connection that is cut again and again still brings the file in', async (t) => {
  const s = await serve(t, (req, res) => {
    const at = from(req);
    part(req, res, 150000);
    if (at + 150000 < body.length) setTimeout(() => res.destroy(), 50);
  });
  await net.download(s.url, s.dest, { sha1, size: body.length });
  assert.ok(fs.readFileSync(s.dest).equals(body));
  assert.strictEqual(s.hits.length, 7);
});

test('a file without a checksum continues only while the server has the same file', async (t) => {
  const other = Buffer.from(body).reverse();
  const s = await serve(t, (req, res, n) => {
    const now = n < 4 ? body : other, tag = n < 4 ? '"a"' : '"b"'; // the file on the server changes at the 4th connection
    const at = req.headers['if-range'] === tag ? from(req) : 0;
    res.writeHead(at ? 206 : 200, { etag: tag, 'content-length': now.length - at, ...(at ? { 'content-range': `bytes ${at}-${now.length - 1}/${now.length}` } : {}) });
    res.write(now.subarray(at, at + 200000));
    if (at + 200000 >= now.length) res.end(); else setTimeout(() => res.destroy(), 30);
  });
  await net.download(s.url, s.dest);
  assert.ok(fs.readFileSync(s.dest).equals(other));
});

test('a broken connection never shows "terminated" or "fetch failed"', async (t) => {
  const s = await serve(t, (req, res) => { res.write('{"a":'); setTimeout(() => res.destroy(), 20); });
  await assert.rejects(net.getJson(s.url), (e) => /keeps breaking/.test(e.message) && !/terminated|fetch failed/.test(e.message));
  await assert.rejects(net.download(s.url, s.dest), (e) => /keeps breaking/.test(e.message) && !/terminated|fetch failed/.test(e.message));
});
