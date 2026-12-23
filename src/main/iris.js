/*
 * Iris (shader packs) needs a fitting Sodium. The newest Sodium often refuses the newest Iris for some weeks,
 * and then Fabric stops the game with "Incompatible mods". Here the two jars are compared the way Fabric
 * does it, and when they don't fit, the Sodium version that Iris names on Modrinth is used.
 */
const fs = require('fs');
const path = require('path');
const AdmZip = require('adm-zip');

const SODIUM = 'AANobbMI';
const IRIS = 'YL57xq9U';

function parse(version) {
  const [main, pre] = String(version).split('+')[0].split(/-(.*)/s);
  return { n: main.split('.').map((x) => (/^\d+$/.test(x) ? Number(x) : NaN)), pre };
}

/** Below 0 when a is older than b. A version with "-beta" is older than the same one without. */
function compare(a, b) {
  const x = parse(a), y = parse(b);
  for (let i = 0; i < Math.max(x.n.length, y.n.length); i++) {
    const d = (x.n[i] || 0) - (y.n[i] || 0);
    if (d) return d;
  }
  if (x.pre === y.pre) return 0;
  if (x.pre === undefined) return 1;
  if (y.pre === undefined) return -1;
  return x.pre.localeCompare(y.pre, 'en', { numeric: true });
}

/** One rule of a fabric.mod.json: true, false, or null when it is written in a way not known here. */
function meets(version, rule) {
  let all = true;
  for (const part of String(rule).trim().split(/\s+/)) {
    if (part === '*') continue;
    const m = /^(<=|>=|<|>|=)?(\d[^\s]*)$/.exec(part);
    if (!m) return null;
    if (/^[\d.]+\.[xX*]$/.test(m[2]) && !m[1]) { all = all && parse(version).n.join('.').startsWith(m[2].slice(0, -1)); continue; }
    const d = compare(version, m[2]);
    all = all && (m[1] === '<=' ? d <= 0 : m[1] === '>=' ? d >= 0 : m[1] === '<' ? d < 0 : m[1] === '>' ? d > 0 : d === 0);
  }
  return all;
}

const list = (rules) => (rules === undefined ? [] : [].concat(rules));

function fits(iris, sodium) {
  if (list(sodium.breaks && sodium.breaks.iris).some((r) => meets(iris.version, r) === true)) return false;
  if (list(iris.breaks && iris.breaks.sodium).some((r) => meets(sodium.version, r) === true)) return false;
  const needs = list(iris.depends && iris.depends.sodium).map((r) => meets(sodium.version, r));
  return !needs.length || needs.some((r) => r !== false);
}

/** The Iris and Sodium jars that are turned on in a mods folder. */
function find(modsDir) {
  const out = {};
  let files = [];
  try { files = fs.readdirSync(modsDir).filter((f) => /(iris|sodium).*\.jar$/i.test(f)); } catch {}
  for (const file of files) {
    try {
      const info = JSON.parse(new AdmZip(path.join(modsDir, file)).readAsText('fabric.mod.json').replace(/[\u0000-\u001f]+/g, ' '));
      if (info.id === 'iris' || info.id === 'sodium') out[info.id] = { ...info, file };
    } catch {}
  }
  return out;
}

module.exports = { SODIUM, IRIS, compare, meets, fits, find };
