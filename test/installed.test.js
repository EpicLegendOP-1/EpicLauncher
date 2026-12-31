// Run with: node --test test/installed.test.js
const test = require('node:test');
const assert = require('node:assert');
const Module = require('module');
const fs = require('fs');
const os = require('os');
const path = require('path');
const AdmZip = require('adm-zip');

const home = fs.mkdtempSync(path.join(os.tmpdir(), 'epic-installed-'));
const load = Module._load;
Module._load = (name, ...rest) => (name === 'electron' ? { app: { getPath: () => home } } : load(name, ...rest));
const net = require('../src/main/net');
let online = true, asked = [];
net.fetchText = async (url, opts) => {
  if (!online) throw new Error('offline');
  const { hashes } = JSON.parse(opts.body);
  asked.push(hashes.length);
  return { ok: true, status: 200, text: JSON.stringify(Object.fromEntries(hashes.filter((h) => h === knownHash).map((h) => [h, { id: 'v1', project_id: 'SODIUMEX' }]))) };
};
const inst = require('../src/main/instances');
const modrinth = require('../src/main/modrinth');
let knownHash;
test.after(() => fs.rmSync(home, { recursive: true, force: true }));

function jar(file, id) {
  const zip = new AdmZip();
  zip.addFile('fabric.mod.json', Buffer.from(JSON.stringify({ id, name: id, version: '1' })));
  zip.writeZip(file);
}

test('finds mods that the launcher did not install itself', async () => {
  const i = inst.create({ name: 'Test', gameVersion: '1.21.1', loader: 'fabric' });
  const mods = path.join(i.dir, 'mods');
  jar(path.join(mods, 'renamed.jar'), 'sodium-extra');
  jar(path.join(mods, 'other.jar.disabled'), 'modmenu');
  jar(path.join(mods, 'tracked.jar'), 'lithium');
  inst.recordContent(i.id, 'mod', 'tracked.jar', { projectId: 'LITHIUM', versionId: 'v9' });
  knownHash = await net.sha1File(path.join(mods, 'renamed.jar'));

  online = false;
  let have = await modrinth.installedProjects(i.id);
  assert.deepEqual(Object.keys(have.projects), ['LITHIUM']);
  assert.deepEqual(have.names.sort(), ['modmenu', 'sodium-extra']);

  online = true;
  for (let n = 0; n < 2; n++) {
    have = await modrinth.installedProjects(i.id);
    assert.deepEqual(have.projects.SODIUMEX, { kind: 'mod', file: 'renamed.jar', versionId: 'v1' });
    assert.deepEqual(have.names, ['modmenu']);
  }
  assert.deepEqual(asked, [2]); // the answers are kept

  inst.deleteContent(i.id, 'mod', 'renamed.jar');
  have = await modrinth.installedProjects(i.id);
  assert.deepEqual(Object.keys(have.projects), ['LITHIUM']);
});
