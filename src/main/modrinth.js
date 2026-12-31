const fs = require('fs');
const path = require('path');
const AdmZip = require('adm-zip');
const { P, readJson, writeJson } = require('./paths');
const { getJson, fetchText, download, downloadMany, sha1File } = require('./net');
const inst = require('./instances');
const iris = require('./iris');

const API = 'https://api.modrinth.com/v2';

function kindFromType(t) {
  return t === 'resourcepack' ? 'resourcepack' : t === 'shader' ? 'shader' : t === 'datapack' ? 'datapack' : 'mod';
}

function loaderList(i, kind) {
  if (kind !== 'mod') return null;
  if (i.loader === 'quilt') return ['quilt', 'fabric'];
  if (i.loader === 'fabric') return ['fabric'];
  if (i.loader === 'legacyfabric') return ['legacy-fabric'];
  if (i.loader === 'forge') return ['forge'];
  if (i.loader === 'neoforge') return ['neoforge'];
  return null;
}

async function search({ query = '', type = 'mod', gameVersion, loader, offset = 0, limit = 20, index = 'relevance', categories = [] }) {
  const facets = [[`project_type:${type}`]];
  if (gameVersion) facets.push([`versions:${gameVersion}`]);
  if (type === 'mod' && loader && loader !== 'vanilla') {
    const tag = loader === 'legacyfabric' ? 'legacy-fabric' : loader;
    facets.push(loader === 'quilt' ? ['categories:quilt', 'categories:fabric'] : [`categories:${tag}`]);
  }
  for (const c of categories) facets.push([`categories:${c}`]);
  const q = new URLSearchParams({ query, facets: JSON.stringify(facets), offset: String(offset), limit: String(limit), index });
  return getJson(`${API}/search?${q}`);
}

const getProject = (id) => getJson(`${API}/project/${encodeURIComponent(id)}`);

async function getVersions(projectId, { loaders, gameVersions } = {}) {
  const q = new URLSearchParams();
  if (loaders) q.set('loaders', JSON.stringify(loaders));
  if (gameVersions) q.set('game_versions', JSON.stringify(gameVersions));
  return getJson(`${API}/project/${encodeURIComponent(projectId)}/version?${q}`);
}

const getVersion = (id) => getJson(`${API}/version/${encodeURIComponent(id)}`);

// What Modrinth said about files the launcher didn't install itself: sha1 -> { projectId, versionId }, or null when it doesn't know the file
const knownFile = path.join(P.cache, 'modrinth-files.json');
const UNKNOWN_FOR = 7 * 24 * 3600 * 1000; // a file Modrinth doesn't know is asked about again after a week
const hashes = new Map();
let known = null;

async function hashOf(file) {
  const st = fs.statSync(file);
  const key = `${file}:${st.mtimeMs}:${st.size}`;
  if (!hashes.has(key)) hashes.set(key, await sha1File(file));
  return hashes.get(key);
}

/** Finds files on Modrinth by their content. Without a connection the answer only has what was found before. */
async function identify(files) {
  known = known || readJson(knownFile, {});
  const byFile = {};
  for (const f of files) { try { byFile[f] = await hashOf(f); } catch {} } // gone or locked by the game
  const ask = [...new Set(Object.values(byFile))].filter((h) => !known[h] || (!known[h].projectId && Date.now() - known[h].asked > UNKNOWN_FOR));
  if (ask.length) {
    try {
      const res = await fetchText(`${API}/version_files`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ hashes: ask, algorithm: 'sha1' }),
      }, 1);
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = JSON.parse(res.text);
      for (const h of ask) known[h] = data[h] ? { projectId: data[h].project_id, versionId: data[h].id } : { asked: Date.now() };
      writeJson(knownFile, known);
    } catch (e) { console.warn('could not look up files on Modrinth', e.message); }
  }
  const out = {};
  for (const [f, h] of Object.entries(byFile)) if (known[h] && known[h].projectId) out[f] = known[h];
  return out;
}

/**
 * The Modrinth projects an instance has, also those the player or a modpack put there.
 * projects: project id -> { kind, file, versionId }. names: mod ids of files Modrinth doesn't know (like those from
 * CurseForge), which are nearly always the same as the name in the project's address.
 */
async function installedProjects(instanceId) {
  const projects = {}, names = [], loose = {};
  for (const kind of ['mod', 'resourcepack', 'shader']) {
    for (const c of inst.listContent(instanceId, kind)) {
      if (c.projectId) projects[c.projectId] = { kind, file: c.file, versionId: c.versionId };
      else if (!c.folder) loose[inst.contentPath(instanceId, kind, c.enabled ? c.file : c.file + '.disabled')] = { kind, c };
    }
  }
  const found = await identify(Object.keys(loose));
  for (const [full, { kind, c }] of Object.entries(loose)) {
    const f = found[full];
    if (f) projects[f.projectId] = projects[f.projectId] || { kind, file: c.file, versionId: f.versionId };
    else if (kind === 'mod' && c.modId) names.push(c.modId);
  }
  return { projects, names };
}

/** Pick the best version of a project for an instance. */
async function bestVersion(i, projectId, kind) {
  const loaders = loaderList(i, kind);
  let versions = await getVersions(projectId, { loaders: loaders || undefined, gameVersions: [i.gameVersion] });
  if (!versions.length) throw new Error(`No version available for Minecraft ${i.gameVersion}${loaders ? ' / ' + loaders[0] : ''}`);
  const rank = { release: 0, beta: 1, alpha: 2 };
  versions.sort((a, b) => (rank[a.version_type] - rank[b.version_type]) || (new Date(b.date_published) - new Date(a.date_published)));
  return versions[0];
}

/**
 * Install a project (or specific version) into an instance, with required dependencies.
 * Returns list of installed titles.
 */
async function install(instanceId, { projectId, versionId }, onProgress, _visited = new Set()) {
  const i = inst.get(instanceId);
  const project = await getProject(projectId || (await getVersion(versionId)).project_id);
  if (_visited.has(project.id)) return [];
  _visited.add(project.id);
  const kind = kindFromType(project.project_type);
  if (project.project_type === 'modpack') throw new Error('This is a modpack. Use "Install modpack" to create a new instance from it.');
  if (kind === 'datapack') throw new Error('Data packs are installed per world. Download it from Modrinth and put it in your world\'s datapacks folder.');
  if (kind === 'mod' && i.loader === 'vanilla') throw new Error('This instance is vanilla. Create a Fabric, Quilt, Forge, NeoForge or Legacy Fabric instance to use mods.');

  const version = versionId ? await getVersion(versionId) : await bestVersion(i, project.id, kind);
  const file = version.files.find((f) => f.primary) || version.files[0];
  onProgress && onProgress(`Installing ${project.title}`, 0, 1);

  // remove previously installed version of the same project
  const existing = (await installedProjects(instanceId)).projects[project.id];
  if (existing && existing.file !== file.filename) inst.deleteContent(instanceId, existing.kind, existing.file);

  const dest = inst.contentPath(instanceId, kind, file.filename);
  await download(file.url, dest, { sha1: file.hashes && file.hashes.sha1, size: file.size });
  inst.recordContent(instanceId, kind, file.filename, {
    projectId: project.id, versionId: version.id, title: project.title, iconUrl: project.icon_url,
    versionNumber: version.version_number, author: null,
  });
  const installed = [project.title];

  for (const dep of version.dependencies || []) {
    if (dep.dependency_type !== 'required') continue;
    const depProject = dep.project_id || (dep.version_id && (await getVersion(dep.version_id)).project_id);
    if (!depProject || (await installedProjects(instanceId)).projects[depProject] || _visited.has(depProject)) continue;
    try {
      installed.push(...(await install(instanceId, { projectId: depProject, versionId: dep.version_id || undefined }, onProgress, _visited)));
    } catch (e) { console.warn('dependency install failed', depProject, e.message); }
  }
  if (project.id === iris.IRIS || project.id === iris.SODIUM) {
    try { await fitSodium(instanceId, onProgress); } catch (e) { console.warn('could not match Sodium to Iris', e.message); }
  }
  return installed;
}

/** The Sodium version that the installed Iris names on Modrinth, or null. */
async function irisSodium(i, irisFile) {
  const known = (i.content || {})[`${inst.FOLDERS.mod}/${irisFile}`];
  const version = known && known.versionId ? await getVersion(known.versionId)
    : await getJson(`${API}/version_file/${await sha1File(inst.contentPath(i.id, 'mod', irisFile))}?algorithm=sha1`);
  const dep = (version.dependencies || []).find((d) => d.project_id === iris.SODIUM && d.version_id);
  return dep ? dep.version_id : null;
}

/** Swaps Sodium for the version Iris wants, only when the two would stop the game. Returns true when it did. */
async function fitSodium(instanceId, onProgress) {
  const i = inst.get(instanceId);
  const have = iris.find(path.join(i.dir, inst.FOLDERS.mod));
  if (!have.iris || !have.sodium || iris.fits(have.iris, have.sodium)) return false;
  const versionId = await irisSodium(i, have.iris.file);
  const known = (i.content || {})[`${inst.FOLDERS.mod}/${have.sodium.file}`];
  if (!known || !versionId || known.versionId === versionId) return false; // a Sodium the player added by hand is theirs
  if (!(await getVersion(versionId)).game_versions.includes(i.gameVersion)) return false;
  await install(instanceId, { projectId: iris.SODIUM, versionId }, onProgress);
  return true;
}

/** Check updates for Modrinth-tracked content. */
async function checkUpdates(instanceId, kind = 'mod') {
  const i = inst.get(instanceId);
  const items = inst.listContent(instanceId, kind).filter((c) => c.projectId);
  if (!items.length) return [];
  const byHash = {};
  for (const it of items) {
    const p = inst.contentPath(instanceId, kind, it.file);
    const real = fs.existsSync(p) ? p : p + '.disabled';
    byHash[await sha1File(real)] = it;
  }
  const body = { hashes: Object.keys(byHash), algorithm: 'sha1', game_versions: [i.gameVersion] };
  const loaders = loaderList(i, kind);
  if (loaders) body.loaders = loaders;
  const res = await fetchText(`${API}/version_files/update`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body),
  });
  if (!res.ok) throw new Error(`Update check failed (${res.status})`);
  const data = JSON.parse(res.text);
  const updates = [];
  // a newer Sodium than Iris asks for may not start with it, so that update waits for Iris
  const on = kind === 'mod' ? iris.find(path.join(i.dir, inst.FOLDERS.mod)) : {};
  const wanted = on.iris && on.sodium ? await irisSodium(i, on.iris.file).catch(() => null) : null;
  for (const [hash, v] of Object.entries(data)) {
    const it = byHash[hash];
    if (it && it.projectId === iris.SODIUM && wanted && it.versionId === wanted) continue;
    if (it && v.id !== it.versionId) updates.push({ file: it.file, title: it.title, projectId: it.projectId, versionId: v.id, versionNumber: v.version_number });
  }
  return updates;
}

// ---------- modpacks ----------
async function installMrpack(mrpackPath, { name, icon } = {}, onProgress) {
  const zip = new AdmZip(mrpackPath);
  const idx = JSON.parse(zip.readAsText('modrinth.index.json'));
  const deps = idx.dependencies || {};
  let loader = deps['fabric-loader'] ? 'fabric' : deps['quilt-loader'] ? 'quilt' : deps.neoforge ? 'neoforge' : deps.forge ? 'forge' : 'vanilla';
  let forgeVersion = deps.forge || null;
  // Old Forge builds carry the Minecraft version as a suffix (e.g. 11.15.1.2318-1.8.9)
  if (loader === 'forge' && deps.minecraft && /^1\.([0-9]|1[0-2])(\.|$)/.test(deps.minecraft)) {
    const list = await require('./forge').listForge(deps.minecraft);
    const hit = list.find((v) => v.version === forgeVersion || v.version.startsWith(forgeVersion + '-'));
    if (hit) forgeVersion = hit.version;
  }
  const created = inst.create({
    name: name || idx.name || 'Modpack', gameVersion: deps.minecraft, loader,
    loaderVersion: deps['fabric-loader'] || deps['quilt-loader'] || deps.neoforge || forgeVersion || null, icon: icon || null,
  });
  const root = path.resolve(created.dir);
  const safe = (rel) => {
    const p = path.resolve(root, rel);
    if (!p.startsWith(root + path.sep)) throw new Error('Unsafe path in modpack: ' + rel);
    return p;
  };
  const jobs = [];
  for (const f of idx.files || []) {
    if (f.env && f.env.client === 'unsupported') continue;
    jobs.push({ url: f.downloads[0], path: safe(f.path), sha1: f.hashes && f.hashes.sha1, size: f.fileSize });
  }
  await downloadMany(jobs, (d, t) => onProgress && onProgress('Downloading modpack files', d, t), 8);
  for (const e of zip.getEntries()) {
    if (e.isDirectory) continue;
    const m = /^(client-overrides|overrides)\/(.+)$/.exec(e.entryName);
    if (!m) continue;
    const dest = safe(m[2]);
    fs.mkdirSync(path.dirname(dest), { recursive: true });
    fs.writeFileSync(dest, e.getData());
  }
  return inst.get(created.id);
}

async function installModpackFromModrinth(projectId, versionId, onProgress) {
  const project = await getProject(projectId);
  const version = versionId ? await getVersion(versionId) : (await getVersions(projectId))[0];
  if (!version) throw new Error('No versions found for this modpack');
  const file = version.files.find((f) => f.primary) || version.files[0];
  const tmp = path.join(P.cache, `${project.id}-${version.id}.mrpack`);
  onProgress && onProgress(`Downloading ${project.title}`, 0, 1);
  await download(file.url, tmp, { sha1: file.hashes && file.hashes.sha1 });
  return installMrpack(tmp, { name: project.title, icon: project.icon_url }, onProgress);
}

async function categories() {
  return getJson(`${API}/tag/category`);
}

module.exports = {
  search, getProject, getVersions, install, installedProjects, checkUpdates, fitSodium,
  installMrpack, installModpackFromModrinth, categories,
};
