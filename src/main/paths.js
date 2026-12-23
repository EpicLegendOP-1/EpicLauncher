const path = require('path');
const fs = require('fs');
const { app } = require('electron');

// The folder keeps the launcher's first name, so accounts and instances from before the rename stay in place.
const ROOT = path.join(app.getPath('appData'), 'EpicLauncher');

const P = {
  root: ROOT,
  meta: path.join(ROOT, 'meta'),
  versions: path.join(ROOT, 'meta', 'versions'),
  libraries: path.join(ROOT, 'meta', 'libraries'),
  assets: path.join(ROOT, 'meta', 'assets'),
  natives: path.join(ROOT, 'meta', 'natives'),
  java: path.join(ROOT, 'java'),
  instances: path.join(ROOT, 'instances'),
  cache: path.join(ROOT, 'cache'),
  settings: path.join(ROOT, 'settings.json'),
  accounts: path.join(ROOT, 'accounts.json'),
};

for (const k of Object.keys(P)) {
  if (!path.extname(P[k])) fs.mkdirSync(P[k], { recursive: true });
}

function readJson(file, fallback) {
  try { return JSON.parse(fs.readFileSync(file, 'utf8')); } catch { return fallback; }
}

function writeJson(file, data) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  const tmp = file + '.tmp';
  fs.writeFileSync(tmp, JSON.stringify(data, null, 2));
  fs.renameSync(tmp, file);
}

module.exports = { P, readJson, writeJson };
