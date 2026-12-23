const fs = require('fs');
const path = require('path');
const { P, readJson, writeJson } = require('./paths');
const { getJson, download } = require('./net');

const MANIFEST_URL = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json';
const FABRIC_META = 'https://meta.fabricmc.net/v2';
const QUILT_META = 'https://meta.quiltmc.org/v3';
const LEGACY_FABRIC_META = 'https://meta.legacyfabric.net/v2';
const forge = require('./forge');

/** Loaders that use a Fabric-style meta server. */
const FABRIC_LIKE = { fabric: FABRIC_META, quilt: QUILT_META, legacyfabric: LEGACY_FABRIC_META };

let manifestCache = null;

async function getManifest() {
  if (manifestCache && Date.now() - manifestCache.at < 10 * 60 * 1000) return manifestCache.data;
  const cacheFile = path.join(P.cache, 'version_manifest_v2.json');
  try {
    const data = await getJson(MANIFEST_URL);
    writeJson(cacheFile, data);
    manifestCache = { at: Date.now(), data };
    return data;
  } catch (e) {
    const cached = readJson(cacheFile, null);
    if (cached) return cached;
    throw e;
  }
}

let legacyFabricGames = null;
/** Minecraft versions Legacy Fabric supports (1.3 - 1.13.2). */
async function legacyFabricGameVersions() {
  if (!legacyFabricGames) legacyFabricGames = (await getJson(`${LEGACY_FABRIC_META}/versions/game`)).map((v) => v.version);
  return legacyFabricGames;
}

/** Older versions than this aren't offered for new instances (instances that already exist still start). */
const OLDEST = '1.7.10';

async function listGameVersions(includeSnapshots = false) {
  const m = await getManifest();
  const oldest = (m.versions.find((v) => v.id === OLDEST) || {}).releaseTime;
  return {
    latest: m.latest,
    versions: m.versions
      .filter((v) => (includeSnapshots || v.type === 'release') && (!oldest || Date.parse(v.releaseTime) >= Date.parse(oldest)))
      .map((v) => ({ id: v.id, type: v.type, releaseTime: v.releaseTime })),
  };
}

let support = null;
/**
 * Which Minecraft versions each mod loader works with: { fabric: ['26.4.1', ...], ... }.
 * A loader whose list can't be loaded is left out, which means "not known" and not "none".
 */
async function loaderSupport() {
  if (support && Date.now() - support.at < 30 * 60 * 1000) return support.loaders;
  const cacheFile = path.join(P.cache, 'loader-support.json');
  const old = readJson(cacheFile, {});
  const ids = async (url) => (await getJson(url)).map((v) => v.version);
  const sources = {
    fabric: () => ids(`${FABRIC_META}/versions/game`),
    quilt: () => ids(`${QUILT_META}/versions/game`),
    legacyfabric: legacyFabricGameVersions,
    forge: forge.forgeGameVersions,
    neoforge: forge.neoForgeGameVersions,
  };
  const loaders = {};
  let complete = true;
  await Promise.all(Object.entries(sources).map(async ([name, get]) => {
    try { loaders[name] = await get(); } catch { complete = false; if (old[name]) loaders[name] = old[name]; }
  }));
  // Quilt supports nothing that Fabric doesn't, so Fabric's list is the next best answer
  if (!loaders.quilt && loaders.fabric) loaders.quilt = loaders.fabric;
  if (complete) support = { at: Date.now(), loaders };
  writeJson(cacheFile, loaders);
  return loaders;
}

/** Throws when a loader doesn't exist for a Minecraft version, so a broken instance is never saved. */
async function checkLoader(loader, mcVersion) {
  if (!loader || loader === 'vanilla') return;
  const list = (await loaderSupport())[loader];
  if (list && !list.includes(mcVersion)) throw new Error(`This mod loader doesn't work with Minecraft ${mcVersion}. Pick another loader.`);
}

async function listLoaderVersions(loader, mcVersion) {
  if (loader === 'fabric') {
    const list = await getJson(`${FABRIC_META}/versions/loader/${encodeURIComponent(mcVersion)}`);
    return list.map((x) => ({ version: x.loader.version, stable: x.loader.stable !== false }));
  }
  if (loader === 'legacyfabric') {
    const list = await getJson(`${LEGACY_FABRIC_META}/versions/loader/${encodeURIComponent(mcVersion)}`);
    return list.map((x) => ({ version: x.loader.version, stable: x.loader.stable !== false }));
  }
  if (loader === 'forge') return forge.listForge(mcVersion);
  if (loader === 'neoforge') return forge.listNeoForge(mcVersion);
  if (loader === 'quilt') {
    const list = await getJson(`${QUILT_META}/versions/loader/${encodeURIComponent(mcVersion)}`);
    return list.map((x) => ({ version: x.loader.version, stable: !/beta|pre|rc/i.test(x.loader.version) }));
  }
  return [];
}

/** Download (or read cached) vanilla version json. */
async function getVanillaJson(id) {
  const file = path.join(P.versions, id, `${id}.json`);
  const cached = readJson(file, null);
  if (cached) return cached;
  const m = await getManifest();
  const entry = m.versions.find((v) => v.id === id);
  if (!entry) throw new Error(`Unknown Minecraft version ${id}`);
  await download(entry.url, file, { sha1: entry.sha1 });
  return readJson(file);
}

async function getLoaderProfile(loader, mcVersion, loaderVersion) {
  const id = `${loader}-${mcVersion}-${loaderVersion}`;
  const file = path.join(P.versions, id, `${id}.json`);
  const cached = readJson(file, null);
  if (cached) return cached;
  const base = FABRIC_LIKE[loader];
  const url = `${base}/versions/loader/${encodeURIComponent(mcVersion)}/${encodeURIComponent(loaderVersion)}/profile/json`;
  const data = await getJson(url);
  writeJson(file, data);
  return data;
}

function libKey(name) {
  // group:artifact[:version][:classifier]  -> key without version
  const parts = name.split(':');
  return [parts[0], parts[1], parts[3] || ''].join(':');
}

/** Merge child (loader) profile on top of parent (vanilla). */
function mergeProfiles(parent, child) {
  const merged = { ...parent };
  merged.id = child.id || parent.id;
  merged.mainClass = child.mainClass || parent.mainClass;
  const childKeys = new Set((child.libraries || []).map((l) => libKey(l.name)));
  merged.libraries = [
    ...(child.libraries || []),
    ...(parent.libraries || []).filter((l) => !childKeys.has(libKey(l.name))),
  ];
  if (child.arguments || parent.arguments) {
    merged.arguments = {
      game: [...((parent.arguments || {}).game || []), ...((child.arguments || {}).game || [])],
      jvm: [...((parent.arguments || {}).jvm || []), ...((child.arguments || {}).jvm || [])],
    };
  }
  if (child.minecraftArguments) merged.minecraftArguments = child.minecraftArguments;
  return merged;
}

/** Resolve the full launch profile for an instance. */
async function resolveProfile(inst) {
  const vanilla = await getVanillaJson(inst.gameVersion);
  if (inst.loader === 'forge' || inst.loader === 'neoforge') {
    const child = forge.readInstalled(inst.loader, inst.gameVersion, inst.loaderVersion);
    if (!child) throw new Error(`${inst.loader} ${inst.loaderVersion} is not installed yet`);
    return { profile: mergeProfiles(vanilla, child), vanilla };
  }
  if (FABRIC_LIKE[inst.loader]) {
    const child = await getLoaderProfile(inst.loader, inst.gameVersion, inst.loaderVersion);
    return { profile: mergeProfiles(vanilla, child), vanilla };
  }
  return { profile: vanilla, vanilla };
}

module.exports = { loaderSupport, checkLoader, legacyFabricGameVersions, getManifest, listGameVersions, listLoaderVersions, resolveProfile, getVanillaJson };
