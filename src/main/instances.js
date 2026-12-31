const fs = require('fs');
const path = require('path');
const AdmZip = require('adm-zip');
const { P, readJson, writeJson } = require('./paths');

const FOLDERS = { mod: 'mods', resourcepack: 'resourcepacks', shader: 'shaderpacks', datapack: 'datapacks' };

function slugify(name) {
  const base = String(name).toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '') || 'instance';
  let s = base, i = 2;
  while (fs.existsSync(path.join(P.instances, s))) s = `${base}-${i++}`;
  return s;
}

const metaFile = (id) => path.join(P.instances, id, 'instance.json');
const instDir = (id) => {
  const d = path.resolve(P.instances, id);
  if (!d.startsWith(path.resolve(P.instances) + path.sep)) throw new Error('Bad instance id');
  return d;
};

function get(id) {
  const m = readJson(metaFile(id), null);
  if (!m) throw new Error('Instance not found');
  return { ...m, id, dir: instDir(id) };
}

function list() {
  if (!fs.existsSync(P.instances)) return [];
  return fs.readdirSync(P.instances)
    .filter((d) => fs.existsSync(metaFile(d)))
    .map((d) => get(d))
    .sort((a, b) => (b.lastPlayed || b.created || 0) - (a.lastPlayed || a.created || 0));
}

function create({ name, gameVersion, loader, loaderVersion, icon }) {
  if (!name || !gameVersion) throw new Error('Name and game version are required');
  const id = slugify(name);
  const dir = path.join(P.instances, id);
  for (const f of ['mods', 'resourcepacks', 'shaderpacks', 'saves', 'config']) fs.mkdirSync(path.join(dir, f), { recursive: true });
  const meta = {
    name, gameVersion, loader: loader || 'vanilla', loaderVersion: loaderVersion || null,
    icon: icon || null, created: Date.now(), lastPlayed: null, playTime: 0, content: {},
  };
  writeJson(metaFile(id), meta);
  return get(id);
}

function update(id, patch) {
  const m = readJson(metaFile(id), null);
  if (!m) throw new Error('Instance not found');
  const allowed = ['name', 'icon', 'memory', 'jvmArgs', 'width', 'height', 'javaPath', 'gameVersion', 'loader', 'loaderVersion', 'lastPlayed', 'playTime', 'content', 'group', 'iconCustom', 'perfPack', 'perfHeld', 'epicMod'];
  for (const k of allowed) if (k in patch) m[k] = patch[k];
  writeJson(metaFile(id), m);
  return get(id);
}

function remove(id) {
  fs.rmSync(instDir(id), { recursive: true, force: true });
  return true;
}

function duplicate(id) {
  const src = get(id);
  const newId = slugify(src.name + ' copy');
  fs.cpSync(src.dir, path.join(P.instances, newId), { recursive: true });
  const m = readJson(metaFile(newId));
  m.name = src.name + ' (copy)';
  m.created = Date.now();
  m.lastPlayed = null;
  writeJson(metaFile(newId), m);
  return get(newId);
}

// ---------- content ----------
const jarInfoCache = new Map();

function readJarInfo(file) {
  const st = fs.statSync(file);
  const key = file + ':' + st.mtimeMs + ':' + st.size;
  if (jarInfoCache.has(key)) return jarInfoCache.get(key);
  const info = { modId: null, title: null, version: null, author: null, icon: null };
  try {
    const zip = new AdmZip(file);
    let iconPath = null;
    const fm = zip.getEntry('fabric.mod.json');
    const qm = zip.getEntry('quilt.mod.json');
    const tm = zip.getEntry('META-INF/neoforge.mods.toml') || zip.getEntry('META-INF/mods.toml');
    const pm = zip.getEntry('pack.mcmeta');
    const mi = zip.getEntry('mcmod.info');
    if (fm) {
      const j = JSON.parse(fm.getData().toString('utf8').replace(/^\uFEFF/, '').replace(/[\u0000-\u001f]+/g, ' '));
      info.modId = j.id; info.title = j.name || j.id; info.version = j.version;
      info.author = Array.isArray(j.authors) && j.authors[0] ? (j.authors[0].name || j.authors[0]) : null;
      iconPath = typeof j.icon === 'string' ? j.icon : j.icon && Object.values(j.icon).pop();
    } else if (qm) {
      const j = JSON.parse(qm.getData().toString('utf8')).quilt_loader || {};
      const md = j.metadata || {};
      info.modId = j.id; info.title = md.name || j.id; info.version = j.version;
      iconPath = typeof md.icon === 'string' ? md.icon : md.icon && Object.values(md.icon).pop();
    } else if (tm) {
      const t = tm.getData().toString('utf8');
      const g = (k) => { const m = new RegExp(`^\\s*${k}\\s*=\\s*"([^"]*)"`, 'm').exec(t); return m && m[1]; };
      info.modId = g('modId'); info.title = g('displayName'); info.version = g('version'); info.author = g('authors');
      iconPath = g('logoFile');
    } else if (mi) {
      try {
        let j = JSON.parse(mi.getData().toString('utf8').replace(/^\uFEFF/, '').replace(/[\u0000-\u001f]+/g, ' '));
        if (!Array.isArray(j)) j = j.modList || j.modlist || [];
        const m = j[0] || {};
        info.modId = m.modid; info.title = m.name || m.modid; info.version = m.version;
        info.author = Array.isArray(m.authorList) ? m.authorList[0] : (Array.isArray(m.authors) ? m.authors[0] : null);
        iconPath = m.logoFile || null;
      } catch {}
    } else if (pm) {
      iconPath = 'pack.png';
    }
    if (iconPath) {
      const ie = zip.getEntry(iconPath.replace(/^\//, ''));
      if (ie && ie.header.size < 300000) info.icon = 'data:image/png;base64,' + ie.getData().toString('base64');
    }
  } catch {}
  jarInfoCache.set(key, info);
  return info;
}

function listContent(id, kind) {
  const inst = get(id);
  const folder = FOLDERS[kind];
  const dir = path.join(inst.dir, folder);
  if (!fs.existsSync(dir)) return [];
  const out = [];
  for (const f of fs.readdirSync(dir)) {
    const full = path.join(dir, f);
    let st;
    try { st = fs.statSync(full); } catch { continue; }
    const enabled = !f.endsWith('.disabled');
    const base = enabled ? f : f.slice(0, -'.disabled'.length);
    if (st.isDirectory() && kind === 'mod') continue;
    if (!st.isDirectory() && !/\.(jar|zip)$/i.test(base)) continue;
    const meta = (inst.content || {})[`${folder}/${base}`] || {};
    const local = !st.isDirectory() ? readJarInfo(full) : {};
    out.push({
      file: base,
      enabled,
      size: st.size,
      title: meta.title || local.title || base.replace(/\.(jar|zip)$/i, ''),
      version: meta.versionNumber || local.version || '',
      author: meta.author || local.author || '',
      icon: meta.iconUrl || local.icon || null,
      projectId: meta.projectId || null,
      versionId: meta.versionId || null,
      modId: local.modId || null,
      folder: st.isDirectory(),
    });
  }
  return out.sort((a, b) => a.title.localeCompare(b.title));
}

function contentPath(id, kind, file) {
  const dir = path.join(get(id).dir, FOLDERS[kind]);
  const full = path.resolve(dir, file);
  if (!full.startsWith(path.resolve(dir) + path.sep)) throw new Error('Bad file name');
  return full;
}

function toggleContent(id, kind, file, enabled) {
  const p = contentPath(id, kind, file);
  if (enabled && fs.existsSync(p + '.disabled')) fs.renameSync(p + '.disabled', p);
  if (!enabled && fs.existsSync(p)) fs.renameSync(p, p + '.disabled');
  return true;
}

function deleteContent(id, kind, file) {
  const p = contentPath(id, kind, file);
  fs.rmSync(p, { force: true, recursive: true });
  fs.rmSync(p + '.disabled', { force: true });
  const m = readJson(metaFile(id));
  if (m.content) delete m.content[`${FOLDERS[kind]}/${file}`];
  writeJson(metaFile(id), m);
  return true;
}

function addLocalFiles(id, kind, files) {
  const added = [];
  for (const src of files) {
    const name = path.basename(src);
    const dest = contentPath(id, kind, name);
    fs.mkdirSync(path.dirname(dest), { recursive: true });
    fs.copyFileSync(src, dest);
    added.push(name);
  }
  return added;
}

function recordContent(id, kind, file, meta) {
  const m = readJson(metaFile(id));
  m.content = m.content || {};
  m.content[`${FOLDERS[kind]}/${file}`] = meta;
  writeJson(metaFile(id), m);
}

function listWorlds(id) {
  const dir = path.join(get(id).dir, 'saves');
  if (!fs.existsSync(dir)) return [];
  return fs.readdirSync(dir).filter((d) => fs.existsSync(path.join(dir, d, 'level.dat'))).map((d) => {
    const full = path.join(dir, d);
    const st = fs.statSync(path.join(full, 'level.dat'));
    const icon = path.join(full, 'icon.png');
    return { name: d, played: st.mtimeMs, icon: fs.existsSync(icon) ? icon : null, path: full };
  }).sort((a, b) => b.played - a.played);
}

function listScreenshots(id) {
  const dir = path.join(get(id).dir, 'screenshots');
  if (!fs.existsSync(dir)) return [];
  return fs.readdirSync(dir).filter((f) => /\.(png|jpe?g)$/i.test(f)).map((f) => {
    const full = path.join(dir, f);
    return { name: f, path: full, time: fs.statSync(full).mtimeMs };
  }).sort((a, b) => b.time - a.time);
}

function deleteInside(id, sub, name) {
  const base = path.resolve(get(id).dir, sub);
  const full = path.resolve(base, name);
  if (!full.startsWith(base + path.sep)) throw new Error('Bad name');
  fs.rmSync(full, { recursive: true, force: true });
  return true;
}

module.exports = {
  listWorlds, listScreenshots, deleteInside,
  FOLDERS, list, get, create, update, remove, duplicate,
  listContent, toggleContent, deleteContent, addLocalFiles, recordContent, contentPath,
};
