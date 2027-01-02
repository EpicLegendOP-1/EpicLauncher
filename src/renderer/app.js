/* Epic Client renderer */
const api = window.epic;
const $ = (s, el = document) => el.querySelector(s);
const $$ = (s, el = document) => [...el.querySelectorAll(s)];
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

// ---------- icons (lucide-style paths) ----------
const ICONS = {
  paw: '<ellipse cx="5.500" cy="11" rx="2" ry="2.600"/><ellipse cx="9.500" cy="6" rx="2" ry="2.800"/><ellipse cx="14.500" cy="6" rx="2" ry="2.800"/><ellipse cx="18.500" cy="11" rx="2" ry="2.600"/><path d="M12 11.500c3 0 5.500 3.200 5.500 5.600 0 2-1.500 2.900-3.100 2.500-1.800-.5-3-.5-4.800 0-1.600.4-3.100-.5-3.100-2.500 0-2.400 2.500-5.600 5.500-5.600z"/>',
  crown: '<path d="M3 7l4.5 4L12 4l4.5 7L21 7l-2 12H5z"/>',
  epyc: '<path d="M12 2.5l8.2 4.7v9.6L12 21.5l-8.2-4.7V7.2z"/><path d="M15.5 8.5h-6v7h6M9.5 12h5"/>',
  play: '<path d="M6 4l14 8-14 8z"/>',
  stop: '<rect x="6" y="6" width="12" height="12" rx="2"/>',
  home: '<path d="M3 11l9-8 9 8"/><path d="M5 10v10h14V10"/>',
  compass: '<circle cx="12" cy="12" r="10"/><path d="M16 8l-2 6-6 2 2-6z"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  gear: '<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z"/>',
  left: '<path d="M15 18l-6-6 6-6"/>',
  right: '<path d="M9 18l6-6-6-6"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="M21 21l-4.3-4.3"/>',
  dots: '<circle cx="12" cy="5" r="1.5"/><circle cx="12" cy="12" r="1.5"/><circle cx="12" cy="19" r="1.5"/>',
  trash: '<path d="M3 6h18M8 6V4h8v2M6 6l1 14h10l1-14"/>',
  folder: '<path d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/>',
  download: '<path d="M12 3v12M7 10l5 5 5-5M5 21h14"/>',
  heart: '<path d="M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1-1.1a5.5 5.5 0 0 0-7.8 7.8L12 21l8.8-8.6a5.5 5.5 0 0 0 0-7.8z"/>',
  anvil: '<path d="M4 7h13a3 3 0 0 0 3-3h1v4a4 4 0 0 1-4 4h-2v3h-6v-3H7a3 3 0 0 1-3-3z"/><path d="M7 20h10M9 15l-1 5M15 15l1 5"/>',
  hammer: '<path d="M14 6l4 4M3 21l9-9M13 3l8 8-3 3-8-8z"/>',
  hourglass: '<path d="M6 3h12M6 21h12M7 3c0 5 10 7 10 9s-10 4-10 9M17 3c0 5-10 7-10 9s10 4 10 9"/>',
  clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  tag: '<path d="M20 12l-8 8-9-9V3h8z"/><circle cx="7.5" cy="7.5" r="1.5"/>',
  timer: '<circle cx="12" cy="13" r="8"/><path d="M12 9v4M9 2h6"/>',
  box: '<path d="M21 8l-9-5-9 5v8l9 5 9-5z"/><path d="M3 8l9 5 9-5M12 13v8"/>',
  copy: '<rect x="8" y="8" width="13" height="13" rx="2"/><path d="M4 16V4h12"/>',
  file: '<path d="M14 3H6v18h12V7z"/><path d="M14 3v4h4"/>',
  refresh: '<path d="M21 12a9 9 0 1 1-3-6.7L21 8"/><path d="M21 3v5h-5"/>',
  x: '<path d="M18 6L6 18M6 6l12 12"/>',
  user: '<circle cx="12" cy="8" r="4"/><path d="M4 21a8 8 0 0 1 16 0"/>',
  chevron: '<path d="M6 9l6 6 6-6"/>',
  check: '<path d="M20 6L9 17l-5-5"/>',
  log: '<path d="M4 6h16M4 12h16M4 18h10"/>',
  ext: '<path d="M14 4h6v6M10 14L20 4M19 13v6a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1h6"/>',
  pack: '<path d="M4 7h16v13H4z"/><path d="M8 7V4h8v3"/>',
  link: '<path d="M10 14a5 5 0 0 0 7 0l3-3a5 5 0 0 0-7-7l-1 1M14 10a5 5 0 0 0-7 0l-3 3a5 5 0 0 0 7 7l1-1"/>',
  image: '<rect x="3" y="3" width="18" height="18" rx="2"/><circle cx="9" cy="9" r="2"/><path d="M21 15l-5-5L5 21"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>',
  upload: '<path d="M12 21V9M7 14l5-5 5 5M5 3h14"/>',
  shirt: '<path d="M8 3l-5 3 2 5 3-1v11h8V10l3 1 2-5-5-3a4 4 0 0 1-8 0z"/>',
  globe: '<circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18"/>',
  camera: '<path d="M4 7h3l2-3h6l2 3h3v13H4z"/><circle cx="12" cy="13" r="4"/>',
  palette: '<circle cx="12" cy="12" r="9"/><circle cx="8" cy="10" r="1.2"/><circle cx="12" cy="7.5" r="1.2"/><circle cx="16" cy="10" r="1.2"/><path d="M12 21a3 3 0 0 1 0-6h2"/>',
  volume: '<path d="M4 9v6h4l5 4V5L8 9z"/><path d="M16 9a4 4 0 0 1 0 6M19 6a8 8 0 0 1 0 12"/>',
  sparkles: '<path d="M12 3l2 5 5 2-5 2-2 5-2-5-5-2 5-2zM19 15l1 2 2 1-2 1-1 2-1-2-2-1 2-1z"/>',
  info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5M12 8h.01"/>',
  sliders: '<path d="M4 6h10M18 6h2M4 12h4M12 12h8M4 18h12M20 18h0"/><circle cx="16" cy="6" r="2"/><circle cx="10" cy="12" r="2"/><circle cx="18" cy="18" r="2"/>',
  cpu: '<rect x="6" y="6" width="12" height="12" rx="2"/><path d="M9 2v4M15 2v4M9 18v4M15 18v4M2 9h4M2 15h4M18 9h4M18 15h4"/>',
  minus: '<path d="M5 12h14"/>',
  rocket: '<path d="M5 15c-1.5 1.5-2 5-2 5s3.5-.5 5-2M14 4c3-1 6-1 6-1s0 3-1 6l-7 7-5-5z"/><circle cx="15" cy="9" r="1.5"/>',
  layout: '<rect x="3" y="3" width="18" height="18" rx="2"/><path d="M9 3v18"/>',
  monitor: '<rect x="3" y="4" width="18" height="12" rx="2"/><path d="M8 20h8M12 16v4"/>',
  shield: '<path d="M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z"/>',
  users: '<circle cx="9" cy="8" r="4"/><path d="M2 21a7 7 0 0 1 14 0M16 4.2a4 4 0 0 1 0 7.6M18.5 14.5A7 7 0 0 1 22 21"/>',
  github: '<path d="M9 19c-4 1.5-4-2-6-2.5M15 21v-3.5a3 3 0 0 0-1-2.5c3 0 6-1.5 6-6.5a5 5 0 0 0-1.5-3.5 4.5 4.5 0 0 0 0-3.5S17 1.5 15 3a12 12 0 0 0-6 0C7 1.5 6 1.5 6 1.5a4.5 4.5 0 0 0 0 3.5A5 5 0 0 0 4.5 8.5c0 5 3 6.5 6 6.5a3 3 0 0 0-1 2.5V21"/>',
};
const ic = (n, cls = '') => `<svg class="i ${cls}" viewBox="0 0 24 24">${ICONS[n] || ''}</svg>`;

// ---------- helpers ----------
function toast(msg, kind = '') {
  const el = document.createElement('div');
  el.className = `toast card ${kind}`;
  el.textContent = msg;
  $('#toasts').appendChild(el);
  sfx.play(kind === 'err' ? 'error' : kind === 'ok' ? 'success' : 'open');
  setTimeout(() => el.remove(), kind === 'err' ? 7000 : 4000);
}
async function call(ch, ...args) {
  try { return await api.call(ch, ...args); } catch (e) { toast(e.message, 'err'); throw e; }
}
const fmtNum = (n) => n >= 1e6 ? (n / 1e6).toFixed(2) + 'M' : n >= 1e3 ? (n / 1e3).toFixed(1) + 'K' : String(n);
function ago(t) {
  if (!t) return 'Never played';
  const s = (Date.now() - new Date(t).getTime()) / 1000;
  if (s < 60) return 'just now';
  const u = [[31536000, 'year'], [2592000, 'month'], [86400, 'day'], [3600, 'hour'], [60, 'minute']];
  for (const [sec, name] of u) if (s >= sec) { const v = Math.floor(s / sec); return `${v} ${name}${v > 1 ? 's' : ''} ago`; }
}
const fmtTime = (sec) => { sec = sec || 0; const h = Math.floor(sec / 3600), m = Math.floor((sec % 3600) / 60); return h ? `${h}h ${m}m` : `${m} minutes`; };
const loaderName = (l) => ({ vanilla: 'Vanilla', fabric: 'Fabric', quilt: 'Quilt', forge: 'Forge', neoforge: 'NeoForge', legacyfabric: 'Legacy Fabric' }[l] || l);
const ALL_LOADERS = ['vanilla', 'fabric', 'quilt', 'forge', 'neoforge', 'legacyfabric'];
function instIcon(i, size = 48) {
  if (i && i.icon) return `<img class="icon-img" src="${esc(i.icon)}" style="width:${size}px;height:${size}px" alt="">`;
  return `<div class="icon-ph" style="width:${size}px;height:${size}px">${ic('box')}</div>`;
}
function projIcon(url, size = 48) {
  return url ? `<img class="icon-img" src="${esc(url)}" style="width:${size}px;height:${size}px" loading="lazy" alt="">`
    : `<div class="icon-ph" style="width:${size}px;height:${size}px">${ic('box')}</div>`;
}
const avatar = (a) => a && a.type === 'msa' ? `https://mc-heads.net/avatar/${a.id}/64` : `https://mc-heads.net/avatar/MHF_Steve/64`;

// ---------- state ----------
const S = {
  route: { page: 'home' },
  back: [], fwd: [],
  instances: [],
  accounts: { accounts: [], selected: null },
  running: new Set(),
  tasks: new Map(),
  acctOpen: false,
  logs: new Map(),
  settings: {},
  update: null,
  launch: null,
};

// ---------- appearance & sounds ----------
function applySettings(st) {
  S.settings = st;
  const b = document.body;
  b.dataset.theme = st.theme || 'dark';
  b.dataset.font = st.font || 'jakarta';
  b.dataset.anim = st.animations || 'full';
  b.dataset.effects = st.effects === false ? 'off' : 'on';
  const acc = st.accent || '#8b5cf6';
  document.documentElement.style.setProperty('--accent', acc);
  document.documentElement.style.setProperty('--accent-soft', acc + '29');
  sfx.configure({ on: st.sounds !== false, volume: (st.volume ?? 60) / 100, hover: st.hoverSounds !== false });
  $('#navSkins').classList.toggle('hidden', st.sidebarSkins === false);
}
/**
 * Lets the window rest so it costs no CPU next to the game. `calm` stops the decorations, `away` also stops
 * everything else that redraws; game output that arrives while away is shown when the player comes back.
 */
let away = false;
const missedLogs = [];
function updateRest() {
  away = document.hidden || !document.hasFocus();
  document.body.classList.toggle('away', away);
  document.body.classList.toggle('calm', away || S.running.size > 0);
  if (skinViewer) skinViewer.renderPaused = away;
  if (away || S.running.size > 0) disposeThumbViewer();
  syncClock();
  if (away) return;
  if (missedLogs.length) addLogLines(missedLogs.splice(0));
  tickClock();
}
for (const e of ['focus', 'blur']) window.addEventListener(e, updateRest);
document.addEventListener('visibilitychange', updateRest);

async function saveSetting(patch) {
  try { applySettings(await api.call('settings:set', patch)); } catch (e) { toast(e.message, 'err'); }
}

// global feel: click sounds, hover ticks, ripples, card tilt
document.addEventListener('pointerdown', (e) => {
  const b = e.target.closest('button, .inst-card, .result, .skin-card, [data-open]');
  if (!b || b.disabled) return;
  if (!b.dataset.sfx) sfx.play('click');
  if (b.classList.contains('btn')) {
    const r = b.getBoundingClientRect(), d = Math.max(r.width, r.height);
    const rp = document.createElement('span');
    rp.className = 'ripple';
    rp.style.cssText = `width:${d}px;height:${d}px;left:${e.clientX - r.left - d / 2}px;top:${e.clientY - r.top - d / 2}px`;
    b.appendChild(rp);
    setTimeout(() => rp.remove(), 600);
  }
}, true);
document.addEventListener('pointerover', (e) => {
  const b = e.target.closest('.btn, .sbtn, .inst-card, .result, .skin-card, .tabs button, .theme-card');
  if (b && !b.contains(e.relatedTarget)) sfx.play('hover');
});
document.addEventListener('pointermove', (e) => {
  if (away || document.body.dataset.anim !== 'full') return;
  const c = e.target.closest('.inst-card');
  if (!c) return;
  const r = c.getBoundingClientRect();
  const x = (e.clientX - r.left) / r.width - 0.5, y = (e.clientY - r.top) / r.height - 0.5;
  c.style.transform = `perspective(700px) rotateY(${x * 10}deg) rotateX(${-y * 10}deg) translateY(-4px)`;
});
document.addEventListener('pointerout', (e) => {
  const c = e.target.closest('.inst-card');
  if (c && !c.contains(e.relatedTarget)) c.style.transform = '';
});
function stagger(root = document) {
  for (const list of $$('.grid, .results, .jump, .skin-grid, .worlds, .shots, tbody, .vlist', root)) {
    list.classList.add('stagger');
    [...list.children].forEach((c, i) => c.style.setProperty('--i', Math.min(i, 16)));
  }
}

function go(route, push = true) {
  if (push) { S.back.push(S.route); S.fwd = []; }
  S.route = route;
  render();
}

// ---------- chrome ----------
function setupChrome() {
  $('#backBtn').innerHTML = ic('left');
  $('#fwdBtn').innerHTML = ic('right');
  $('#backBtn').onclick = () => { if (S.back.length) { S.fwd.push(S.route); S.route = S.back.pop(); render(); } };
  $('#fwdBtn').onclick = () => { if (S.fwd.length) { S.back.push(S.route); S.route = S.fwd.pop(); render(); } };
  const nav = { home: ['home', 'Home'], client: ['rocket', 'In-game mods'], friends: ['users', 'Friends'], discover: ['compass', 'Discover'], skins: ['shirt', 'Skins & Cosmetics'], shop: ['epyc', 'Shop'], settings: ['gear', 'Settings'] };
  for (const b of $$('[data-nav]')) {
    const [i, t] = nav[b.dataset.nav];
    b.innerHTML = ic(i) + `<span class="lbl">${t}</span>${b.dataset.nav === 'friends' ? '<span class="fr-n hidden" id="friendsBadge"></span>' : ''}`;
    b.onclick = () => go({ page: b.dataset.nav });
  }
  $('#sideNew').innerHTML = ic('plus') + '<span>New instance</span>';
  $('#sideNew').onclick = () => newInstanceModal();
  $('#runningPill').onclick = () => {
    if (S.launch) { S.launch.hidden = !S.launch.hidden; S.launch.min = false; sfx.play(S.launch.hidden ? 'close' : 'open'); renderLaunchPanel(); }
    else if (S.running.size) { const id = [...S.running][0]; S.launch = { ...launchState(id), status: 'playing', step: 'window', started: Date.now(), hidden: false }; renderLaunchPanel(); }
  };
}

function renderSidebar() {
  for (const b of $$('[data-nav]')) b.classList.toggle('active', S.route.page === b.dataset.nav && !S.route.inst);
  $('#sideInstances').innerHTML = S.instances.slice(0, S.settings.sidebarRecent ?? 5).map((i) => `
    <button class="side-inst ${S.route.page === 'instance' && S.route.id === i.id ? 'active' : ''}" data-inst="${esc(i.id)}" title="${esc(i.name)}">
      ${instIcon(i, 34)}<span class="nm"><b>${esc(i.name)}</b><small>${loaderName(i.loader)} ${esc(i.gameVersion)}</small></span>
      ${S.running.has(i.id) ? '<span class="live"></span>' : ''}</button>`).join('') || '<div class="muted small" style="padding:6px 12px">No instances yet</div>';
  for (const b of $$('[data-inst]', $('#sideInstances'))) b.onclick = () => go({ page: 'instance', id: b.dataset.inst, tab: 'content' });
}

function renderCrumbs() {
  const r = S.route;
  const inst = r.id || r.inst ? S.instances.find((i) => i.id === (r.id || r.inst)) : null;
  let parts = [];
  if (r.page === 'home') parts = [['Home']];
  if (r.page === 'settings') parts = [['Settings']];
  if (r.page === 'shop') parts = [['Shop']];
  if (r.page === 'skins') parts = [['Skins & Cosmetics']];
  if (r.page === 'friends') parts = [['Friends']];
  if (r.page === 'client') parts = [['In-game mods']];
  if (r.page === 'instance' && inst) parts = [[inst.name]];
  if (r.page === 'discover') parts = inst ? [[inst.name, { page: 'instance', id: inst.id, tab: 'content' }], ['Discover content']] : [['Discover content']];
  $('#crumbs').innerHTML = parts.map((p, i) => (i ? `<span class="sep">${ic('right')}</span>` : '') +
    (p[1] ? `<button data-c="${i}">${esc(p[0])}</button>` : `<span>${esc(p[0])}</span>`)).join('');
  for (const b of $$('[data-c]', $('#crumbs'))) b.onclick = () => go(parts[+b.dataset.c][1]);
  $('#backBtn').disabled = !S.back.length;
  $('#fwdBtn').disabled = !S.fwd.length;
}

function renderRunningPill() {
  const n = S.running.size;
  const busy = S.launch && S.launch.status === 'launching' && !S.launch.error;
  $('#runningPill').classList.toggle('busy', !!busy);
  if (busy) { $('#runningPill').classList.add('on'); $('#runningText').textContent = `Launching ${S.launch.name}…`; return; }
  $('#runningPill').classList.toggle('on', n > 0);
  $('#runningText').textContent = n === 0 ? 'No instances running' : n === 1 ? `${(S.instances.find((i) => S.running.has(i.id)) || {}).name || '1 instance'} running` : `${n} instances running`;
}

// ---------- update button in the top bar ----------
// It lives in the title bar because that is the one place no window size or open panel can push off the screen.
function renderUpdate() {
  const U = S.update, el = $('#updPill');
  const on = !!U && ['ready', 'available', 'downloading', 'installing'].includes(U.state);
  el.classList.toggle('hidden', !on);
  if (!on) return;
  const v = esc(U.version || '');
  const pct = Math.round(U.percent || 0);
  const busy = U.state === 'downloading' || U.state === 'installing';
  el.disabled = busy;
  el.classList.toggle('busy', busy);
  el.style.setProperty('--p', (U.state === 'downloading' ? pct : 100) + '%');
  el.innerHTML = U.state === 'downloading' ? `${ic('download')}<span>Downloading ${v} · ${pct}%</span>`
    : U.state === 'installing' ? `${ic('refresh')}<span>Installing ${v}…</span>`
    : U.state === 'ready' ? `${ic('refresh')}<span>Restart to update to ${v}</span>`
    : `${ic('download')}<span>Download update ${v}</span>`;
  el.title = U.state === 'ready' ? `Epic Client ${U.version} is ready.${S.running.size ? ' Minecraft keeps running while the launcher updates.' : ''}` : '';
  el.onclick = () => (U.state === 'ready' ? api.call('update:install') : api.call('shell:openRelease', U.url));
}

// ---------- right panel ----------
function renderRight() {
  renderUpdate();
  const a = S.accounts.accounts.find((x) => x.id === S.accounts.selected);
  const tasks = [...S.tasks.entries()].filter(([k]) => !k.startsWith('launch:'));
  const runningInst = S.instances.filter((i) => S.running.has(i.id));
  $('#rightPanel').innerHTML = `
    ${tasks.length ? `<div><div class="rp-title">Downloads</div><div style="display:grid;gap:8px">${tasks.map(([, t]) => `
      <div class="card task"><div class="l"><span>${esc(t.label)}</span><span class="muted">${t.total > 1 ? `${t.done}/${t.total}` : ''}</span></div>
      <div class="bar ${t.total > 1 ? '' : 'indet'}"><div style="width:${t.total ? (100 * t.done / t.total).toFixed(1) : 0}%"></div></div></div>`).join('')}</div></div>` : ''}
    ${runningInst.length ? `<div><div class="rp-title">Running</div>${runningInst.map((i) => `
      <div class="card run-item">${instIcon(i, 32)}<div class="run-name" title="${esc(i.name)}">${esc(i.name)}</div>
      <button class="iconbtn" data-logs="${i.id}" title="Logs">${ic('log')}</button><button class="iconbtn" data-stop="${i.id}" title="Stop">${ic('stop')}</button></div>`).join('')}</div>` : ''}
    ${!a ? `<div class="tipbox small"><b>Welcome!</b> Sign in below, create an instance, then add mods from Discover.</div>` : ''}
    <div>
      
      <div class="card acct" id="acctBox">
        ${a ? `<img src="${avatar(a)}" alt=""><div style="flex:1"><div class="n">${esc(a.name)}</div>${rankLine(a)}</div>`
          : `<div class="icon-ph" style="width:36px;height:36px">${ic('user')}</div><div style="flex:1"><div class="n">Sign in</div><div class="muted small">Add a Minecraft account</div></div>`}
        ${ic('chevron')}
      </div>
      ${S.acctOpen ? `<div class="card acct-menu">
        ${S.accounts.accounts.map((x) => `<button data-sel="${x.id}"><img src="${avatar(x)}" alt=""><span style="flex:1">${esc(x.name)} <span class="muted small">${x.type === 'msa' ? '' : '(local)'}</span></span>${x.id === S.accounts.selected ? ic('check') : ''}<span class="iconbtn" data-rm="${x.id}" title="Remove">${ic('trash')}</span></button>`).join('')}
        <button id="addMs">${ic('plus')} Add Microsoft account</button>
        <button id="addOff">${ic('user')} Add local account</button>
      </div>` : ''}
    </div>
  `;
  $('#acctBox').onclick = () => { S.acctOpen = !S.acctOpen; renderRight(); };
  const am = $('#addMs');
  if (am) am.onclick = async () => {
    am.disabled = true;
    try { S.accounts = await call('accounts:addMicrosoft'); toast('Signed in!', 'ok'); S.acctOpen = false; } catch {}
    renderRight();
  };
  const ao = $('#addOff');
  if (ao) ao.onclick = () => offlineModal();
  for (const b of $$('[data-sel]')) b.onclick = async (e) => {
    if (e.target.closest('[data-rm]')) return;
    S.accounts = await call('accounts:select', b.dataset.sel); S.acctOpen = false; renderRight();
  };
  for (const b of $$('[data-rm]')) b.onclick = async (e) => {
    e.stopPropagation();
    if (!confirmBox) return;
    if (await confirmBox('Remove this account from Epic Client?')) { S.accounts = await call('accounts:remove', b.dataset.rm); renderRight(); }
  };
  for (const b of $$('[data-stop]')) b.onclick = () => call('game:stop', b.dataset.stop);
  for (const b of $$('[data-logs]')) b.onclick = () => go({ page: 'instance', id: b.dataset.logs, tab: 'logs' });
}

/** Under the name in the account box: the rank from Epic Studios, if there is one, and the kind of account. */
function rankLine(a) {
  const kind = a.type === 'msa' ? 'Microsoft account' : 'Local account', r = S.rank && S.rank.account === a.id && S.rank.rank;
  if (!r) return `<div class="muted small">${kind}</div>`;
  return `<div class="muted small rank-line" title="Your rank from Epic Studios"><b class="${r.glint ? 'glint' : ''}" style="--c:${esc(r.color)};--g:${esc(r.glint || r.color)}">${esc(r.name)}</b> · ${kind.split(' ')[0]}</div>`;
}

// ---------- modal ----------
// ---------- activity sharing (Epic Studios control panel) ----------
const SHARE_LIST = `<div class="small"><b>What Epic Client sends</b>
  <ul style="margin:6px 0 10px;padding-left:18px;line-height:1.7">
    <li>The Minecraft name and UUID of the account you have selected, and whether it is a Microsoft or local account. Accounts you used before stay on the list</li>
    <li>Whether the launcher is open, and which instance you are playing right now</li>
    <li>The address of the server you are on right now. It is deleted a few minutes after you stop playing, and no list of your servers is kept. Singleplayer and LAN worlds are shared only as "singleplayer" or "LAN"</li>
    <li>Your instances: name, Minecraft version, mod loader and play time</li>
    <li>The mods in each instance (name and version)</li>
    <li>Your Epic Client version and operating system</li></ul>
  <div style="margin-bottom:10px">Epic Studios can ban players who break the rules. A banned player can't start Minecraft from Epic Client.</div>
  <div style="margin-bottom:10px"><b>Ranks:</b> Epic Studios can give players a rank, such as Media or Mod. Other Epic Client players see it next to your name.</div>
  <div style="margin-bottom:10px"><b>Epic Client logo:</b> while you play on a server, your player ID is shared so other Epic Client players see the logo next to your name and see you first in the player list.
  This also works in versions without the Epic Client menu and with Forge. The IDs of the players on your server are checked for the same reason and are not kept.
  You can turn this off with the Epic Logo mod (Right Shift) or in Settings, Privacy.</div>
  <div style="margin-bottom:10px"><b>Epic Capes and pets:</b> when you wear a cape or a pet follows you, its name is shared together with your player ID so other Epic Client players see it. It is deleted a few minutes after you stop playing. Wear no cape and turn your pet off to share nothing.</div>
  <div style="margin-bottom:10px"><b>Epyc:</b> your balance, finished tasks, purchases and crate prizes are kept on our server. When you open a crate, a scrambled form of your internet address is kept for one day, so that nobody opens crates without end. If you do the Discord task, your Discord account's ID is kept too, so that it counts only once.</div>
  <div style="margin-bottom:10px"><b>Friends:</b> your friend code, friends, requests and blocked players are kept on our server. Your friends see your name, whether you are online,
  your Minecraft version, the address of the server you are playing on, and whether your world is open. They can join you there. You can hide your server from them on the Friends page. Messages and invites wait on our server until your friend's Epic Client has them, at most 14 days, and are then deleted there. They are not end-to-end encrypted.
  When you open one of your worlds to LAN, your friends see its name and can join without an invite. You can turn that off on the Friends page.
  When you invite a friend to your world, or join theirs, your two PCs connect to each other. So that joining is quick, this already happens when a friend whose game can join your open world looks at their Multiplayer screen or Friends page. For that, both get to know each other's IP address, so only add people you trust.
  The addresses pass through our server and are deleted after 2 minutes. The game itself goes directly between you, or through a relay (ours or Cloudflare's) when your routers don't allow that, and is always encrypted. While you play with a friend, Epic Client may ask your router to let the friend's PC in on one port, and closes it again afterwards.</div>
  <div style="margin-bottom:10px"><b>Online players:</b> with a Microsoft account, your Minecraft name is on a list that every Epic Client player can see while your Epic Client is open. It doesn't show what or where you play.
  Local accounts are never on it. <b>Players on your server:</b> while you play on a server, or in a friend's world, your player ID there and your friend code are kept on our server for 7 minutes, so that Epic Client players who are there too can see that you use it and add you. This includes local accounts.
  Both can send you a friend request, and can only write to you after you accept. One switch on the Friends page takes you off both lists.</div>
  <div style="margin-bottom:10px"><b>Messages from Epic Studios:</b> while you are on a server, Epic Client asks whether there is an announcement or a message for you, and tells us when you have seen it.
  What you write after /admin goes to the Epic Studios developer with your Minecraft name, not to the server you play on. These messages are deleted after 30 days.
  Epic Studios can also disconnect you from the server you are on. Your game then tells you so, and you can join again.</div>
  <div style="margin-bottom:10px"><b>Screenshots:</b> they stay on your PC. Only when you press Upload on one, that picture goes to our server and you get a link. Everyone who has the link can see it. It is deleted after 7 days, or when you press Delete link. So that nobody uploads without end, a scrambled form of your internet address is kept for one day.</div>
  <b>Never sent:</b> passwords or sign-in tokens, your files, worlds, screenshots you don't upload, Minecraft's chat (only what you write after /admin) or anything else on your PC.
  Only the Epic Studios developer can see this list. Apart from your friends, other Epic Client players can only see that you use Epic Client, your rank, your name if they have your friend code, and your name on the lists of online players and of players on your server unless you turn that off. Sharing is required to use Epic Client. If you don't agree, please uninstall Epic Client.</div>`;
function banNotice(ban) {
  if (!ban) return toast('Your Epic Client ban was lifted. You can play again.', 'ok');
  modal(`<h3><span style="display:flex;align-items:center;gap:10px">${ic('shield')} You are banned from Epic Client</span></h3>
    ${ban.reason ? `<div class="card" style="padding:14px"><b>Reason:</b> ${esc(ban.reason)}</div>` : ''}
    <div style="margin-top:10px">You can't start Minecraft from Epic Client while you are banned. If you think this is a mistake, contact Epic Studios.</div>
    <div class="actions"><button class="btn primary" data-close>OK</button></div>`);
}
const NOTICE = 8; // goes up when Epic Client sends something new; main.js and the game wait for it
function privacyNotice(then = () => {}) {
  const again = S.settings.activityNoticeSeen;
  const m = modal(`<h3><span style="display:flex;align-items:center;gap:10px">${ic('shield')} ${again ? 'What Epic Client shares has changed' : 'Epic Client anti-cheat'}</span></h3>
    <div>${again ? '<b>New:</b> your friends see the address of the server you are playing on and can join you there, unless you turn that off on the Friends page. Your PC may connect to a friend\'s as soon as they look at your open world, so that joining is quick. Other Epic Client players see the Epic Cape you wear and the pet that follows you. Players who are on the same Minecraft server as you and also use Epic Client can send you a friend request, also when you use a local account. Microsoft accounts are on the list of who is online too. One switch on the Friends page turns both off. Friends can join worlds you open to LAN, unless you turn that off. Players also see your rank, if Epic Studios gave you one. Epic Studios can disconnect you from a server. Here is the full list.' : 'To help catch players who use hacked clients, Epic Client shares your activity with the Epic Studios developer.'}</div>
    <div class="card" style="padding:14px;margin-top:10px">${SHARE_LIST}</div>
    <div class="actions"><button class="btn primary" id="shareOk">OK</button></div>`);
  $('#modalRoot').onclick = null; // read it and press OK; clicking outside doesn't close it
  $('#shareOk', m.el).onclick = () => { m.close(); saveSetting({ activityNoticeSeen: true, activityNotice: NOTICE }); then(); };
}
function modal(html, { wide = false } = {}) {
  const root = $('#modalRoot');
  root.innerHTML = `<div class="modal card ${wide ? 'wide' : ''}">${html}</div>`;
  root.classList.remove('hidden');
  sfx.play('open');
  const close = () => { if (root.classList.contains('hidden')) return; sfx.play('close'); root.classList.add('hidden'); root.innerHTML = ''; };
  root.onclick = (e) => { if (e.target === root) close(); };
  for (const b of $$('[data-close]', root)) b.onclick = close;
  return { el: $('.modal', root), close };
}
function confirmBox(text, okLabel = 'Delete') {
  return new Promise((resolve) => {
    const m = modal(`<h3>Are you sure?</h3><div>${esc(text)}</div>
      <div class="actions"><button class="btn" data-close>Cancel</button><button class="btn primary" id="okBtn" style="background:var(--red)">${esc(okLabel)}</button></div>`);
    $('#okBtn', m.el).onclick = () => { m.close(); resolve(true); };
    for (const b of $$('[data-close]', m.el)) b.addEventListener('click', () => resolve(false));
  });
}
function offlineModal() {
  const m = modal(`<h3>Add local account <button class="iconbtn" data-close>${ic('x')}</button></h3>
    <div class="form"><label>Player name <input id="offName" maxlength="16" placeholder="Steve"></label>
    <div class="muted small">Local accounts work in singleplayer and on offline-mode servers. No Microsoft account needed.</div></div>
    <div class="actions"><button class="btn" data-close>Cancel</button><button class="btn primary" id="offOk">Add</button></div>`);
  $('#offOk', m.el).onclick = async () => {
    try { S.accounts = await call('accounts:addOffline', $('#offName', m.el).value); m.close(); S.acctOpen = false; renderRight(); } catch {}
  };
}
function popMenu(anchor, items) {
  document.querySelectorAll('.menu').forEach((x) => x.remove());
  const el = document.createElement('div');
  el.className = 'menu card';
  el.innerHTML = items.map((it, i) => `<button data-i="${i}" class="${it.danger ? 'danger' : ''}">${ic(it.icon)} ${esc(it.label)}</button>`).join('');
  document.body.appendChild(el);
  const r = anchor.getBoundingClientRect();
  el.style.top = Math.min(r.bottom + 6, innerHeight - el.offsetHeight - 10) + 'px';
  el.style.left = Math.min(r.left, innerWidth - el.offsetWidth - 10) + 'px';
  for (const b of $$('button', el)) b.onclick = () => { el.remove(); items[+b.dataset.i].run(); };
  setTimeout(() => document.addEventListener('click', () => el.remove(), { once: true }), 0);
}

// ---------- new instance ----------
/** Does this loader exist for this Minecraft version? Unknown (no internet yet) counts as yes. */
const loaderWorks = (support, loader, ver) => loader === 'vanilla' || !ver || !support[loader] || support[loader].includes(ver);
/** The loader to use when the chosen one doesn't exist for a version. */
const loaderFor = (support, ver) => ['fabric', 'legacyfabric', 'forge', 'neoforge', 'quilt'].find((l) => support[l] && support[l].includes(ver)) || 'vanilla';

async function newInstanceModal() {
  const st = { loader: 'fabric', icon: null, customIcon: false, seed: 0, snaps: false, versions: [], ver: null, lv: null, lvs: [], vq: '', nameTouched: false, best: [], support: {}, loaderPicked: false };
  const LOADERS = [
    ['vanilla', 'Vanilla', 'The pure game, no mods.', 'box'],
    ['fabric', 'Fabric', 'Light and fast. Most popular for mods like Sodium and Iris.', 'sparkles'],
    ['quilt', 'Quilt', 'Fabric-compatible, with extra features.', 'layout'],
    ['forge', 'Forge', 'The classic mod loader, from 1.7.10 to today, including 1.8.9 and 1.12.2.', 'anvil'],
    ['neoforge', 'NeoForge', 'The modern Forge, for 1.20.2 and newer.', 'hammer'],
    ['legacyfabric', 'Legacy Fabric', 'Fabric for old versions, 1.7.10 to 1.13.2 (great for 1.8.9 PvP).', 'hourglass'],
  ];
  const m = modal(`
    <div class="ni-head"><div><div class="ni-kicker">New instance</div><h3 style="margin:0">Create your world</h3></div><button class="iconbtn" data-close>${ic('x')}</button></div>
    <div class="ni">
      <div class="ni-preview card">
        <div class="ni-icon" id="niIconBox"></div>
        <div class="ni-name" id="niPrevName"></div>
        <div class="muted" id="niPrevSub"></div>
        <div class="row" style="justify-content:center;gap:8px;margin-top:6px">
          <button class="btn sm" id="niShuffle" title="New random picture">${ic('refresh')} Shuffle</button>
          <button class="btn sm" id="niUpload" title="Use your own image">${ic('image')} Upload</button>
        </div>
      </div>
      <div class="ni-form">
        <label class="ni-lbl">Name</label>
        <input id="niName" placeholder="My Fabric world" maxlength="40">
        <div class="row" style="justify-content:space-between;margin-top:6px"><label class="ni-lbl" style="margin:0">Minecraft version</label>
          <label class="row small muted" style="gap:6px;cursor:pointer"><input type="checkbox" id="niSnaps" style="width:auto"> Snapshots</label></div>
        <div class="small muted">Recommended versions have Epic Client and Epic Rewind.</div>
        <div class="search">${ic('search')}<input id="niVq" placeholder="Search versions…"></div>
        <div class="ni-vers" id="niVers"><div class="muted">Loading versions…</div></div>
        <label class="ni-lbl">Mod loader</label>
        <div class="ni-loaders">${LOADERS.map(([k, n, d, i]) => `<button class="ni-loader ${k === st.loader ? 'active' : ''}" data-l="${k}">
          <span class="ni-li">${ic(i)}</span><b>${n}</b><small data-d="${esc(d)}">${d}</small></button>`).join('')}</div>
        <details class="ni-adv" id="niAdv"><summary>${ic('sliders')} Advanced: loader version</summary>
          <select id="niLv"><option>Loading…</option></select></details>
      </div>
    </div>
    <div class="actions" style="justify-content:space-between">
      <button class="btn ghost" id="niImport">${ic('upload')} Import .mrpack modpack</button>
      <div class="row"><button class="btn" data-close>Cancel</button><button class="btn primary" id="niCreate">${ic('rocket')} Create instance</button></div>
    </div>`, { wide: true });
  const el = m.el;
  const defaultName = () => `${loaderName(st.loader)} ${st.ver || ''}`.trim();
  function preview() {
    const name = $('#niName', el).value.trim() || defaultName();
    if (!st.customIcon) st.icon = autoIcon(name, st.loader, st.seed);
    $('#niIconBox', el).innerHTML = `<img src="${st.icon}" alt="">`;
    $('#niPrevName', el).textContent = name || 'New instance';
    $('#niPrevSub', el).textContent = `${loaderName(st.loader)} ${st.ver || ''}${st.lv && st.loader !== 'vanilla' ? ' · loader ' + st.lv : ''}`;
    $('#niName', el).placeholder = defaultName();
  }
  function drawVersions() {
    const q = st.vq.toLowerCase();
    // versions with Epic Client come first
    const best = (v) => st.best.includes(v.id);
    const found = st.versions.filter((v) => v.id.toLowerCase().includes(q));
    const list = [...found.filter(best), ...found.filter((v) => !best(v))].slice(0, 60);
    const latest = st.versions.find((v) => v.type === 'release');
    $('#niVers', el).innerHTML = list.map((v) => `<button class="ni-ver ${v.id === st.ver ? 'active' : ''}" data-v="${esc(v.id)}">${esc(v.id)}
      ${latest && v.id === latest.id ? '<span class="badge release">Latest</span>' : v.type !== 'release' ? `<span class="badge beta">${esc(v.type)}</span>` : ''}
      ${best(v) ? '<span class="badge best" title="Has Epic Client and Epic Rewind">Recommended</span>' : ''}</button>`).join('') || '<div class="muted">No versions match.</div>';
    for (const b of $$('[data-v]', el)) b.onclick = () => {
      st.ver = b.dataset.v;
      if (!st.loaderPicked) setLoader(st.best.includes(st.ver) ? clientLoader(st.ver) : loaderFor(st.support, st.ver));
      drawVersions(); limitLoaders(); loadLoaders(); preview();
    };
  }
  function setLoader(loader) {
    st.loader = loader;
    $$('[data-l]', el).forEach((x) => x.classList.toggle('active', x.dataset.l === loader));
  }
  /** Only the loaders that work with the chosen version can be picked. */
  function limitLoaders() {
    if (!loaderWorks(st.support, st.loader, st.ver)) { setLoader(loaderFor(st.support, st.ver)); st.loaderPicked = false; }
    for (const b of $$('[data-l]', el)) {
      const ok = loaderWorks(st.support, b.dataset.l, st.ver), note = $('small', b);
      b.disabled = !ok;
      b.classList.toggle('off', !ok);
      note.textContent = ok ? note.dataset.d : `Doesn't work with ${st.ver}.`;
    }
  }
  async function loadVersions() {
    try {
      if (!st.best.length) st.best = await api.call('client:info').then((i) => i.versions, () => []);
      const v = await api.call('versions:game', st.snaps);
      st.versions = v.versions;
      if (!st.ver || !st.versions.some((x) => x.id === st.ver)) st.ver = (st.versions.find((x) => x.type === 'release') || st.versions[0] || {}).id;
      drawVersions(); limitLoaders(); await loadLoaders(); preview();
      if (!Object.keys(st.support).length) {
        st.support = await api.call('versions:support').catch(() => ({}));
        const was = st.loader;
        limitLoaders();
        if (st.loader !== was) await loadLoaders();
      }
    } catch (e) { $('#niVers', el).innerHTML = `<div class="muted">Couldn't load versions: ${esc(e.message)}</div>`; }
  }
  async function loadLoaders() {
    $('#niAdv', el).classList.toggle('hidden', st.loader === 'vanilla');
    if (st.loader === 'vanilla') { st.lv = null; preview(); return; }
    const sel = $('#niLv', el);
    sel.innerHTML = '<option>Loading…</option>';
    try {
      st.lvs = await api.call('versions:loader', st.loader, st.ver);
      sel.innerHTML = st.lvs.map((x) => `<option value="${esc(x.version)}">${esc(x.version)}${x.recommended ? ' (recommended)' : x.stable ? '' : ' (beta)'}</option>`).join('') || `<option value="">Not available for ${esc(st.ver)}</option>`;
      const s1 = st.lvs.find((x) => x.stable) || st.lvs[0];
      st.lv = s1 ? s1.version : null;
      if (st.lv) sel.value = st.lv;
    } catch { sel.innerHTML = '<option value="">Could not load</option>'; st.lv = null; }
    preview();
  }
  for (const b of $$('[data-l]', el)) b.onclick = () => {
    st.loaderPicked = true;
    setLoader(b.dataset.l);
    loadLoaders(); preview();
  };
  $('#niLv', el).onchange = (e) => { st.lv = e.target.value; preview(); };
  $('#niVq', el).oninput = (e) => { st.vq = e.target.value; drawVersions(); };
  $('#niSnaps', el).onchange = (e) => { st.snaps = e.target.checked; loadVersions(); };
  $('#niName', el).oninput = preview;
  $('#niShuffle', el).onclick = () => { st.customIcon = false; st.seed++; preview(); };
  $('#niUpload', el).onclick = async () => {
    const icon = await call('instances:pickIcon', null);
    if (icon) { st.icon = icon; st.customIcon = true; preview(); }
  };
  $('#niImport', el).onclick = async () => { m.close(); await importMrpack(); };
  $('#niCreate', el).onclick = async () => {
    if (!st.ver) return toast('Pick a Minecraft version', 'err');
    if (st.loader !== 'vanilla' && !st.lv) return toast(`${loaderName(st.loader)} isn't available for ${st.ver}`, 'err');
    const name = $('#niName', el).value.trim() || defaultName();
    const btn = $('#niCreate', el);
    btn.disabled = true;
    try {
      const inst = await call('instances:create', { name, gameVersion: st.ver, loader: st.loader, loaderVersion: st.loader === 'vanilla' ? null : st.lv, icon: st.icon });
      if (st.customIcon) await api.call('instances:update', inst.id, { iconCustom: true }).catch(() => {});
      m.close();
      await refreshInstances();
      toast(`Created ${inst.name}`, 'ok');
      go({ page: 'instance', id: inst.id, tab: 'content' });
    } catch { btn.disabled = false; }
  };
  preview();
  loadVersions();
  setTimeout(() => $('#niName', el).focus(), 50);
}

async function importMrpack() {
  try {
    const inst = await call('mr:importMrpack');
    if (inst) { await refreshInstances(); toast(`Imported ${inst.name}`, 'ok'); go({ page: 'instance', id: inst.id, tab: 'content' }); }
  } catch {}
}

// ---------- launching + control panel ----------
const LSTEPS = [
  ['auth', 'Signing in', /^Signing in/],
  ['version', 'Fetching game info', /^Fetching version/],
  ['mods', 'Setting up Epic Client', /^Adding /],
  ['java', 'Getting Java', /^Downloading Java/],
  ['client', 'Downloading Minecraft', /^(Downloading Minecraft|(Downloading|Installing) (Neo)?Forge)/],
  ['libs', 'Downloading libraries', /^Downloading libraries/],
  ['assets', 'Downloading assets', /^Downloading assets/],
  ['natives', 'Preparing natives', /^Extracting natives/],
  ['start', 'Starting Minecraft', /^Starting Minecraft/],
  ['window', 'Opening game window', null],
];
const READY_RE = /Backend library|Sound engine started|OpenAL initialized|Created: \d+x\d+|Reloading ResourceManager/;

function launchState(id) {
  const i = S.instances.find((x) => x.id === id) || { name: 'Minecraft' };
  return { id, name: i.name, icon: i.icon, step: 'auth', counts: {}, error: null, status: 'launching', started: null, lastLog: '', min: false, hidden: !S.settings.launchPanel && S.settings.launchPanel !== undefined };
}

/** "410/411 · 47 / 101 MB": one big file can be most of a download, so the files alone can look stuck. */
const lpCount = ([done, total, b]) => [
  total > 1 ? `${done}/${total}` : '',
  b && b.size > 5e6 ? `${Math.floor(b.got / 1e6)} / ${Math.ceil(b.size / 1e6)} MB` : '',
].filter(Boolean).join(' · ');

function lpSetStep(key, done, total, bytes) {
  const L = S.launch; if (!L) return;
  const idx = LSTEPS.findIndex((x) => x[0] === key), cur = LSTEPS.findIndex((x) => x[0] === L.step);
  if (idx >= cur) L.step = key;
  if (total > 1 || bytes) L.counts[key] = [done, total, bytes];
  // Only the numbers changed: leave the panel in place, so its spinner and buttons aren't rebuilt many times a second.
  const cnt = idx === cur && $('#launchPanel .lp-step.active .cnt');
  if (cnt && L.counts[key]) cnt.textContent = lpCount(L.counts[key]);
  else renderLaunchPanel();
}

function renderLaunchPanel() {
  const el = $('#launchPanel');
  const L = S.launch;
  if (!L || L.hidden) { el.classList.add('hidden'); renderRunningPill(); return; }
  el.classList.remove('hidden');
  el.classList.toggle('min', !!L.min);
  const cur = LSTEPS.findIndex((x) => x[0] === L.step);
  const pct = L.status === 'playing' || L.status === 'closed' ? 100 : Math.round((cur / LSTEPS.length) * 100);
  const title = L.error ? 'Launch failed' : L.status === 'playing' ? 'Playing' : L.status === 'closed' ? 'Game closed' : `Launching… ${pct}%`;
  const elapsed = L.started ? fmtClock((Date.now() - L.started) / 1000) : '';
  el.innerHTML = `
    <div class="lp-head" id="lpHead">${instIcon(L, 32)}
      <div style="flex:1;min-width:0"><div class="t">${esc(L.name)}</div><div class="muted small">${title}${L.status === 'playing' ? ' · ' + elapsed : ''}</div></div>
      <button class="iconbtn" id="lpMin" title="${L.min ? 'Expand' : 'Minimize'}">${ic(L.min ? 'chevron' : 'minus')}</button>
      <button class="iconbtn" id="lpClose" title="Hide (click the status pill at the top to reopen)">${ic('x')}</button>
    </div>
    <div class="lp-mini-bar"><div style="width:${pct}%"></div></div>
    <div class="lp-body">
      ${LSTEPS.map(([k, label], i) => {
        const st = L.error && i === cur ? 'err' : i < cur || (i === cur && (L.status === 'playing' || L.status === 'closed')) ? 'done' : i === cur ? 'active' : '';
        const c = L.counts[k];
        return `<div class="lp-step ${st}"><span class="ico">${st === 'done' ? ic('check') : st === 'err' ? ic('x') : ''}</span>${label}
          ${st === 'active' && c ? `<span class="cnt">${lpCount(c)}</span>` : ''}</div>`;
      }).join('')}
      ${L.error ? `<div class="lp-log" style="white-space:normal;color:var(--red)">${esc(L.error)}</div>` : L.lastLog ? `<div class="lp-log" title="${esc(L.lastLog)}">${esc(L.lastLog)}</div>` : ''}
      <div class="lp-actions">
        ${L.error || L.status === 'closed' ? `<button class="btn sm play" id="lpRetry">${ic('play')} ${L.error ? 'Try again' : 'Play again'}</button>`
          : `<button class="btn sm stop" id="lpStop" ${L.status === 'launching' && cur < 7 ? 'disabled' : ''}>${ic('stop')} Stop</button>`}
        <button class="btn sm" id="lpLogs">${ic('log')} Logs</button>
      </div>
    </div>`;
  $('#lpMin').onclick = (e) => { e.stopPropagation(); L.min = !L.min; renderLaunchPanel(); };
  $('#lpHead').onclick = () => { L.min = !L.min; renderLaunchPanel(); };
  $('#lpClose').onclick = (e) => { e.stopPropagation(); L.hidden = true; sfx.play('close'); renderLaunchPanel(); };
  if ($('#lpStop')) $('#lpStop').onclick = () => call('game:stop', L.id);
  if ($('#lpRetry')) $('#lpRetry').onclick = () => playToggle(L.id);
  $('#lpLogs').onclick = () => go({ page: 'instance', id: L.id, tab: 'logs' });
  renderRunningPill();
  syncClock();
}
const fmtClock = (s) => { s = Math.floor(s); const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), x = s % 60; return (h ? h + ':' + String(m).padStart(2, '0') : m) + ':' + String(x).padStart(2, '0'); };
let clockTimer = 0;
function clockNeeded() { return !away && !!(S.launch && S.launch.status === 'playing' && !S.launch.hidden && !S.launch.min); }
function tickClock() { if (clockNeeded()) { const sm = $('#lpHead .small'); if (sm) sm.textContent = 'Playing · ' + fmtClock((Date.now() - S.launch.started) / 1000); } }
function syncClock() {
  if (clockNeeded()) { if (!clockTimer) clockTimer = setInterval(tickClock, 1000); }
  else if (clockTimer) { clearInterval(clockTimer); clockTimer = 0; }
}

async function playToggle(id) {
  if (S.running.has(id)) return call('game:stop', id);
  if (S.launch && S.launch.id === id && S.launch.status === 'launching' && !S.launch.error) { S.launch.hidden = false; S.launch.min = false; return renderLaunchPanel(); }
  if (!S.accounts.selected) { S.acctOpen = true; renderRight(); return toast('Add an account first (top right).', 'err'); }
  sfx.play('launch');
  S.launch = launchState(id);
  renderLaunchPanel();
  try { await api.call('game:launch', id); }
  catch (e) {
    if (S.launch && S.launch.id === id) { S.launch.error = e.message; S.launch.hidden = false; S.launch.min = false; renderLaunchPanel(); }
    toast(e.message, 'err');
  } finally { S.tasks.delete('launch:' + id); renderRight(); }
}

// ---------- Epic Client ----------
const CLIENT_SHOTS = [
  ['client-menu', 'The mods menu', 'Every mod on a card. Search, switch mods on and open their settings.'],
  ['client-hud', 'Your HUD, your way', 'Right Shift opens the HUD editor: drag, resize and color everything. The button in the middle opens the mods.'],
  ['client-rewind', 'Epic Rewind', 'Split, trim, delete, speed up, add text and move the camera anywhere. Add shader packs and resource packs, then export an MP4 with sound.'],
  ['client-title', 'A light main menu', 'Fast to load, with nothing to sell you. Epic Rewind is one click away.'],
];
const CLIENT_MODS = [
  ['monitor', 'HUD', 'FPS, ping, CPS, keystrokes, coordinates, armor, potions, inventory, block and mob info, combo, clock and more'],
  ['image', 'Visuals', 'Zoom, freelook, fullbright, low fire, low shield, motion blur, glint colors, nametags, your own crosshair, hit color, hit marker, color filter, TNT timer, time and weather'],
  ['sliders', 'Utility', 'Toggle sprint and sneak, waypoints, auto text, streamer mode, death waypoint, and alerts for food, armor and arrows'],
  ['cpu', 'Performance', 'FPS Boost, FPS Upscaler (26.2 and newer), Dynamic FPS, adaptive distance and memory saver, plus free performance mods added for you'],
];
/** Old versions with Epic Client; they run on Legacy Fabric. */
const CLIENT_OLD = ['1.12.2', '1.8.9', '1.7.10'];
const isClient = (i) => CLIENT_OLD.includes(i.gameVersion) ? i.loader === 'legacyfabric' : ['fabric', 'quilt'].includes(i.loader) && (['1.21.11', '1.21.1', '1.16.5'].includes(i.gameVersion) || /^26\./.test(i.gameVersion));

/** The version whose news the Home banner shows, until it is hidden or the page is opened. */
const CLIENT_NEWS = '1.7.0';
const clientLoader = (ver) => CLIENT_OLD.includes(ver) ? 'legacyfabric' : 'fabric';

async function pageClient() {
  const main = $('#main');
  const info = await call('client:info');
  if (S.route.page !== 'client') return;
  const mine = S.instances.filter(isClient);
  if (S.settings.seenClient !== CLIENT_NEWS) saveSetting({ seenClient: CLIENT_NEWS });
  const mb = (n) => `${(n / 1048576).toFixed(1)} MB`;
  main.innerHTML = `
    <div class="cl-hero">
      <div class="cl-hero-t"><span class="mega-tag">1.6.4 · On 10 Minecraft versions</span>
        <h1><b>Epic</b> Client</h1>
        <p>More than 120 mods, built into Minecraft. Press <kbd>Right Shift</kbd> in the game to open it.</p>
        <div class="row" style="flex-wrap:wrap"><select id="clVer" title="Minecraft version">${info.versions.map((v) => `<option>${v}</option>`).join('')}</select>
          <button class="btn play" id="clPlay">${ic('play')} Play</button></div>
        <div class="muted small" id="clNote"></div></div>
      <img src="img/client-menu.jpg" alt="">
    </div>
    <div class="cl-mods">${CLIENT_MODS.map(([i, t, d]) => `<div class="card">${ic(i)}<b>${t}</b><span>${d}</span></div>`).join('')}</div>
    <h2>Look around</h2>
    <div class="cl-shots">${CLIENT_SHOTS.map(([f, t, d]) => `<figure class="card" data-shot="${f}"><img src="img/${f}.jpg" alt="${esc(t)}"><figcaption><b>${t}</b><span>${d}</span></figcaption></figure>`).join('')}</div>
    <h2>More FPS</h2>
    <div class="card cl-perf">
      ${row('Add performance mods for me', 'Installs these free Modrinth mods once in every Epic Client instance (1.16.5 and newer) when you press Play. A mod you remove or turn off stays that way.', tog('perfMods', S.settings.perfMods !== false))}
      <div class="cl-pack">${info.pack.map((p) => `<div><b>${esc(p.name)}</b><span>${esc(p.what)}</span></div>`).join('')}</div>
    </div>
    <h2>Epic Rewind videos</h2>
    <div class="card" style="margin-bottom:12px">${row('Where videos are saved', esc(info.folder.folder), `<div class="row"><button class="btn sm" id="vfOpen">${ic('folder')} Open</button><button class="btn sm" id="vfPick">Change folder</button>${info.folder.standard ? '' : '<button class="btn sm" id="vfReset">Use Captures</button>'}</div>`)}</div>
    ${info.videos.length ? `<div class="worlds">${info.videos.map((v, i) => `<div class="card world"><div class="icon-ph">${ic('camera')}</div>
        <div style="flex:1;min-width:0"><div class="t" style="font-weight:700">${esc(v.name)}</div><div class="muted small">${esc(v.instance)} · ${mb(v.size)} · ${ago(v.time)}</div></div>
        <button class="btn sm" data-vplay="${i}">${ic('play')} Watch</button><button class="btn sm" data-vshow="${i}">${ic('folder')} Show file</button></div>`).join('')}</div>`
      : `<div class="empty card">${ic('camera')}<div style="font-size:16px;font-weight:700;color:var(--text)">No videos yet</div>
         <div>In the game, press F9 to record or F8 to keep the last 30 seconds. Then open Epic Rewind on Minecraft's main menu to edit and export.</div></div>`}`;
  const sel = $('#clVer');
  const target = () => mine.find((i) => i.gameVersion === sel.value);
  if (mine.length && info.versions.includes(mine[0].gameVersion)) sel.value = mine[0].gameVersion;
  const note = () => {
    const i = target();
    $('#clNote').textContent = i ? `Plays your instance "${i.name}".` : `Makes a new ${loaderName(clientLoader(sel.value))} instance for this version, then starts it.`;
    const on = i && S.running.has(i.id);
    $('#clPlay').className = 'btn ' + (on ? 'stop' : 'play');
    $('#clPlay').innerHTML = on ? `${ic('stop')} Stop` : `${ic('play')} Play`;
  };
  sel.onchange = note;
  note();
  $('#clPlay').onclick = async () => {
    const btn = $('#clPlay'), ver = sel.value;
    let i = target();
    if (!i) {
      if (!S.accounts.selected) { S.acctOpen = true; renderRight(); return toast('Add an account first.', 'err'); }
      btn.disabled = true;
      try {
        const loader = clientLoader(ver), all = await call('versions:loader', loader, ver), lv = all.find((v) => v.stable !== false) || all[0];
        if (!lv) return toast(`${loaderName(loader)} isn't available for ${ver} yet`, 'err');
        const name = `Epic Client ${ver}`;
        i = await call('instances:create', { name, gameVersion: ver, loader, loaderVersion: lv.version, icon: autoIcon(name, loader) });
        await refreshInstances();
        renderSidebar();
      } catch { return; } finally { btn.disabled = false; }
    }
    await playToggle(i.id);
  };
  for (const b of $$('[data-set]', main)) b.onclick = () => { const on = !b.classList.contains('on'); b.classList.toggle('on', on); sfx.play(on ? 'toggleOn' : 'toggleOff'); saveSetting({ [b.dataset.set]: on }); };
  $('#vfOpen').onclick = () => call('client:openFolder');
  $('#vfPick').onclick = async () => { const f = await call('client:pickFolder'); if (f && f.folder !== info.folder.folder) toast('New videos will be saved there.'); pageClient(); };
  if ($('#vfReset')) $('#vfReset').onclick = async () => { await call('client:resetFolder'); pageClient(); };
  for (const b of $$('[data-vplay]', main)) b.onclick = () => call('shell:openPath', info.videos[+b.dataset.vplay].path);
  for (const b of $$('[data-vshow]', main)) b.onclick = () => call('shell:showItem', info.videos[+b.dataset.vshow].path);
  for (const f of $$('[data-shot]', main)) f.onclick = () => {
    const d = document.createElement('div');
    d.className = 'lightbox';
    d.innerHTML = `<img src="img/${f.dataset.shot}.jpg" alt="">`;
    d.onclick = () => d.remove();
    document.body.appendChild(d);
  };
}

// ---------- pages ----------
async function pageHome() {
  const main = $('#main');
  const recent = S.instances.filter((i) => i.lastPlayed).slice(0, 3);
  const q = S.route.q || '';
  const sort = S.route.sort || 'played';
  let lib = S.instances.filter((i) => i.name.toLowerCase().includes(q.toLowerCase()));
  if (sort === 'name') lib.sort((a, b) => a.name.localeCompare(b.name));
  if (sort === 'created') lib.sort((a, b) => (b.created || 0) - (a.created || 0));
  const acct = S.accounts.accounts.find((x) => x.id === S.accounts.selected);
  const hour = new Date().getHours();
  const greet = hour < 12 ? 'Good morning' : hour < 18 ? 'Good afternoon' : 'Good evening';
  main.innerHTML = `
    <div class="home-hero">
      <img src="icon.png" class="hero-logo" alt="">
      <div style="flex:1;min-width:0">
        <div class="hero-kicker">${greet}${acct ? ', ' + esc(acct.name) : ''}</div>
        <div class="hero-title"><b>Epic</b> Client</div>
        <div class="muted">${S.instances.length} instance${S.instances.length === 1 ? '' : 's'} · ${S.running.size ? S.running.size + ' running' : 'ready to play'}</div>
      </div>
      <button class="btn primary" id="heroNew">${ic('plus')} New instance</button>
    </div>
    ${S.settings.seenClient === CLIENT_NEWS ? '' : `<div class="mega card" id="mega">
      <div class="mega-t"><span class="mega-tag">1.7.0 · New update</span>
        <h2>The Pet Update</h2>
        <p>15 pets that follow you everywhere, into every fight too. Other Epic Client players see yours. Buy the one you like, or open the new Pet Crate for 250 Epyc.</p>
        <div class="row"><button class="btn primary" id="megaGo">${ic('epyc')} Open the Shop</button><button class="btn ghost" id="megaX">Hide</button></div></div>
      <img src="img/client-menu.jpg" alt="The Epic Client menu in Minecraft"></div>`}
    ${recent.length ? `<h1>Jump in</h1><div class="jump">${recent.map((i) => `
      <div class="card"> ${instIcon(i, 56)}
        <div style="flex:1;cursor:pointer" data-open="${i.id}"><div class="t">${esc(i.name)}</div><div class="muted">${loaderName(i.loader)} ${esc(i.gameVersion)} · ${ago(i.lastPlayed)}</div></div>
        <button class="btn ${S.running.has(i.id) ? 'stop' : 'play'}" data-play="${i.id}">${ic(S.running.has(i.id) ? 'stop' : 'play')} ${S.running.has(i.id) ? 'Stop' : 'Play'}</button>
      </div>`).join('')}</div>` : ''}
    <h2 class="row">${ic('sparkles')} News</h2>
    <div class="news" id="newsRow"><div class="muted">Loading news…</div></div>
    <h2>Library</h2>
    <div class="toolbar">
      <div class="search">${ic('search')}<input id="libSearch" placeholder="Search ${S.instances.length} instances..." value="${esc(q)}"></div>
      <select id="libSort"><option value="played">Last played</option><option value="name">Name</option><option value="created">Date created</option></select>
      <button class="btn" id="impBtn">${ic('upload')} Import modpack</button>
      <button class="btn primary" id="newBtn">${ic('plus')} New instance</button>
    </div>
    ${lib.length ? `<div class="grid">${lib.map((i) => `
      <div class="card inst-card" data-open="${i.id}">
        ${i.icon ? `<img class="art icon-img" src="${esc(i.icon)}" alt="">` : `<div class="art icon-ph">${ic('box')}</div>`}
        <div class="t">${esc(i.name)}</div><div class="muted small">${loaderName(i.loader)} ${esc(i.gameVersion)}</div>
        <button class="playfab ${S.running.has(i.id) ? 'running' : ''}" data-play="${i.id}">${ic(S.running.has(i.id) ? 'stop' : 'play')}</button>
      </div>`).join('')}</div>`
      : `<div class="empty card">${ic('box')}<div style="font-size:16px;font-weight:700;color:var(--text)">No instances yet</div><div>Create one to start playing with mods.</div>
         <button class="btn primary" style="margin-top:14px" id="newBtn2">${ic('plus')} Create your first instance</button></div>`}`;
  $('#libSort').value = sort;
  $('#libSearch').oninput = (e) => { S.route.q = e.target.value; pageHome().then(() => { const s = $('#libSearch'); s.focus(); s.setSelectionRange(s.value.length, s.value.length); }); };
  $('#libSort').onchange = (e) => { S.route.sort = e.target.value; pageHome(); };
  $('#newBtn').onclick = newInstanceModal;
  $('#heroNew').onclick = newInstanceModal;
  if ($('#mega')) {
    $('#megaGo').onclick = () => { saveSetting({ seenClient: CLIENT_NEWS }); go({ page: 'shop' }); };
    $('#megaX').onclick = () => { saveSetting({ seenClient: CLIENT_NEWS }); $('#mega').remove(); };
  }
  renderNews();
  if ($('#newBtn2')) $('#newBtn2').onclick = newInstanceModal;
  $('#impBtn').onclick = importMrpack;
  for (const el of $$('[data-open]')) el.onclick = (e) => { if (!e.target.closest('[data-play]')) go({ page: 'instance', id: el.dataset.open, tab: 'content' }); };
  for (const b of $$('[data-play]')) b.onclick = (e) => { e.stopPropagation(); playToggle(b.dataset.play); };
}

async function renderNews() {
  if (!S.news) { try { S.news = await api.call('news:get'); } catch { S.news = []; } }
  const row = $('#newsRow');
  if (!row) return;
  if (!S.news.length) { row.innerHTML = '<div class="muted">No news right now. Check your internet connection.</div>'; return; }
  row.innerHTML = S.news.slice(0, 8).map((n, i) => `<div class="card news-card ${n.source}" data-news="${i}">
    ${n.image ? `<div class="nimg" style="background-image:url('${esc(n.image)}')"></div>` : `<div class="nimg epic"><img src="icon.png" alt=""></div>`}
    <div class="nb"><span class="chip ${n.source === 'epic' ? 'loader' : ''}">${esc(n.tag)}</span>
      <div class="nt">${esc(n.title)}</div><div class="nx">${esc(n.text)}</div><div class="muted small">${n.date ? ago(n.date) : ''}</div></div></div>`).join('');
  for (const c of $$('[data-news]', row)) c.onclick = () => api.call('shell:openNews', S.news[+c.dataset.news].url);
  stagger(row.parentElement);
}

const KIND_TABS = [['mod', 'Mods'], ['resourcepack', 'Resource Packs'], ['shader', 'Shaders']];
const KIND_TO_TYPE = { mod: 'mod', resourcepack: 'resourcepack', shader: 'shader' };

async function pageInstance() {
  const r = S.route;
  let inst;
  try { inst = await api.call('instances:get', r.id); } catch { return go({ page: 'home' }, false); }
  const running = S.running.has(inst.id);
  const tab = r.tab || 'content';
  const main = $('#main');
  main.innerHTML = `
    <div class="inst-head hero" ${inst.icon ? `style="--hero:url('${esc(inst.icon)}')"` : ''}>
      ${instIcon(inst, 88)}
      <div style="flex:1;min-width:0"><div class="t">${esc(inst.name)}</div>
        <div class="meta"><span>${ic('tag')} ${loaderName(inst.loader)} ${esc(inst.gameVersion)}${inst.loaderVersion ? ` <span class="muted small">(${esc(inst.loaderVersion)})</span>` : ''}</span>
        <span>${ic('timer')} ${fmtTime(inst.playTime)}</span><span>${ic('clock')} ${inst.lastPlayed ? 'Last played ' + ago(inst.lastPlayed) : 'Never played'}</span></div></div>
      <button class="btn ${running ? 'stop' : 'play'}" id="playBtn" style="padding:12px 22px;font-size:16px">${ic(running ? 'stop' : 'play')} ${running ? 'Stop' : 'Play'}</button>
      <button class="iconbtn" id="setBtn" title="Instance settings" style="border:1px solid var(--line);width:44px;height:44px">${ic('gear')}</button>
      <button class="iconbtn" id="moreBtn" title="More">${ic('dots')}</button>
    </div>
    <div class="tabs" id="instTabs">
      <button data-tab="content">${ic('box')} Content</button>
      <button data-tab="worlds">${ic('globe')} Worlds</button>
      <button data-tab="screenshots">${ic('camera')} Screenshots</button>
      <button data-tab="logs">${ic('log')} Logs</button>
      <button data-tab="settings">${ic('gear')} Settings</button>
    </div>
    <div id="instBody"></div>`;
  $$('#instTabs button').forEach((b) => { b.classList.toggle('active', b.dataset.tab === tab); b.onclick = () => go({ ...r, tab: b.dataset.tab }, false); });
  $('#playBtn').onclick = () => playToggle(inst.id);
  $('#setBtn').onclick = () => go({ ...r, tab: 'settings' }, false);
  $('#moreBtn').onclick = (e) => popMenu(e.currentTarget, [
    { icon: 'folder', label: 'Open folder', run: () => call('instances:openFolder', inst.id) },
    { icon: 'compass', label: 'Add content', run: () => go({ page: 'discover', inst: inst.id, type: 'mod' }) },
    { icon: 'copy', label: 'Duplicate', run: async () => { const d = await call('instances:duplicate', inst.id); await refreshInstances(); go({ page: 'instance', id: d.id, tab: 'content' }); } },
    { icon: 'trash', label: 'Delete instance', danger: true, run: () => deleteInstance(inst) },
  ]);
  if (tab === 'content') renderContentTab(inst);
  if (tab === 'logs') renderLogsTab(inst);
  if (tab === 'worlds') renderWorldsTab(inst);
  if (tab === 'screenshots') renderShotsTab(inst);
  if (tab === 'settings') renderInstSettings(inst);
}

async function deleteInstance(inst) {
  if (!(await confirmBox(`Delete "${inst.name}"? All its worlds, mods and settings will be removed permanently.`))) return;
  await call('instances:remove', inst.id);
  await refreshInstances();
  toast('Instance deleted', 'ok');
  go({ page: 'home' });
}

async function renderContentTab(inst) {
  const r = S.route;
  const kind = r.kind || 'mod';
  const body = $('#instBody');
  body.innerHTML = `
    <div class="toolbar">
      <div class="tabs" id="kindTabs">${KIND_TABS.map(([k, n]) => `<button data-k="${k}" class="${k === kind ? 'active' : ''}">${n}</button>`).join('')}</div>
      <span class="spacer"></span>
      <button class="btn ghost" id="updBtn" style="color:var(--green)">${ic('download')} Check updates</button>
      <button class="btn" id="addFiles">${ic('file')} Add files</button>
      <button class="btn primary" id="addContent">${ic('plus')} Add content</button>
    </div>
    <div class="toolbar">
      <div class="search">${ic('search')}<input id="cSearch" placeholder="Search..." value="${esc(r.cq || '')}"></div>
      <button class="iconbtn" id="openKindFolder" title="Open folder">${ic('folder')}</button>
      <button class="iconbtn" id="refreshC" title="Refresh">${ic('refresh')}</button>
    </div>
    <div class="card" id="cTable"><div class="empty">Loading...</div></div>`;
  $$('#kindTabs button').forEach((b) => (b.onclick = () => { S.route = { ...r, kind: b.dataset.k }; renderContentTab(inst); }));
  $('#addContent').onclick = () => go({ page: 'discover', inst: inst.id, type: KIND_TO_TYPE[kind] });
  $('#addFiles').onclick = async () => { const a = await call('content:addFiles', inst.id, kind, null); if (a.length) { toast(`Added ${a.length} file(s)`, 'ok'); renderContentTab(inst); } };
  $('#openKindFolder').onclick = () => call('instances:openFolder', inst.id, { mod: 'mods', resourcepack: 'resourcepacks', shader: 'shaderpacks' }[kind]);
  $('#refreshC').onclick = () => renderContentTab(inst);
  $('#cSearch').oninput = (e) => { S.route.cq = e.target.value; drawTable(); };

  let items = [];
  let updates = S.route.updates && S.route.updatesFor === inst.id + kind ? S.route.updates : [];
  try { items = await api.call('content:list', inst.id, kind); } catch (e) { toast(e.message, 'err'); }

  function drawTable() {
    const q = (S.route.cq || '').toLowerCase();
    const list = items.filter((x) => x.title.toLowerCase().includes(q) || x.file.toLowerCase().includes(q));
    const upMap = Object.fromEntries(updates.map((u) => [u.file, u]));
    if (!items.length) {
      $('#cTable').innerHTML = `<div class="empty">${ic('box')}<div style="font-weight:700;color:var(--text);font-size:16px">Nothing here yet</div>
        <div>Click <b>Add content</b> to browse Modrinth, or drag and drop files here.</div></div>`;
      return;
    }
    $('#cTable').innerHTML = `<table class="content"><thead><tr><th>Project</th><th>Version</th><th style="text-align:right">Actions</th></tr></thead><tbody>
      ${list.map((x, idx) => `<tr class="${x.enabled ? '' : 'disabled'}">
        <td><div class="proj">${projIcon(x.icon, 40)}<div><div class="t">${esc(x.title)}</div><div class="muted small">${esc(x.author || (x.projectId ? 'Modrinth' : 'Added manually'))}</div></div></div></td>
        <td class="ver"><div class="t">${esc(x.version || '-')}</div><div class="f">${esc(x.file)}</div></td>
        <td><div class="row" style="justify-content:flex-end">
          ${upMap[x.file] ? `<button class="iconbtn update-dot" data-up="${idx}" title="Update to ${esc(upMap[x.file].versionNumber)}">${ic('download')}</button>` : ''}
          <button data-sfx="1" class="toggle ${x.enabled ? 'on' : ''}" data-tog="${idx}" title="${x.enabled ? 'Disable' : 'Enable'}"></button>
          <button class="iconbtn" data-del="${idx}" title="Remove">${ic('trash')}</button>
          ${x.projectId ? `<button class="iconbtn" data-proj="${idx}" title="View project">${ic('ext')}</button>` : ''}
        </div></td></tr>`).join('')}</tbody></table>`;
    for (const b of $$('[data-tog]')) b.onclick = async () => {
      const x = list[+b.dataset.tog];
      sfx.play(x.enabled ? 'toggleOff' : 'toggleOn');
      await call('content:toggle', inst.id, kind, x.file, !x.enabled);
      x.enabled = !x.enabled; drawTable();
    };
    for (const b of $$('[data-del]')) b.onclick = async () => {
      const x = list[+b.dataset.del];
      await call('content:delete', inst.id, kind, x.file);
      items = items.filter((y) => y !== x); drawTable();
    };
    for (const b of $$('[data-up]')) b.onclick = async () => {
      const u = upMap[list[+b.dataset.up].file];
      b.disabled = true;
      try { await call('mr:install', inst.id, { projectId: u.projectId, versionId: u.versionId }); updates = updates.filter((z) => z !== u); S.route.updates = updates; toast(`Updated ${u.title}`, 'ok'); renderContentTab(inst); } catch { b.disabled = false; }
    };
    for (const b of $$('[data-proj]')) b.onclick = () => projectModal(list[+b.dataset.proj].projectId, inst.id);
  }
  drawTable();

  $('#updBtn').onclick = async () => {
    const btn = $('#updBtn');
    if (updates.length) {
      btn.disabled = true;
      for (const u of updates) { try { await call('mr:install', inst.id, { projectId: u.projectId, versionId: u.versionId }); } catch {} }
      toast(`Updated ${updates.length} project(s)`, 'ok');
      S.route.updates = []; renderContentTab(inst); return;
    }
    btn.disabled = true; btn.innerHTML = `${ic('refresh')} Checking...`;
    try {
      updates = await api.call('mr:updates', inst.id, kind);
      S.route.updates = updates; S.route.updatesFor = inst.id + kind;
      toast(updates.length ? `${updates.length} update(s) available` : 'Everything is up to date', updates.length ? '' : 'ok');
    } catch (e) { toast(e.message, 'err'); }
    btn.disabled = false;
    btn.innerHTML = updates.length ? `${ic('download')} Update all (${updates.length})` : `${ic('download')} Check updates`;
    drawTable();
  };
  if (updates.length) $('#updBtn').innerHTML = `${ic('download')} Update all (${updates.length})`;
}

const fileUrl = (p) => 'epic-file://local/' + encodeURIComponent(p) + '?t=' + Date.now();
async function renderWorldsTab(inst) {
  const body = $('#instBody');
  const worlds = await api.call('worlds:list', inst.id).catch(() => []);
  body.innerHTML = `<div class="toolbar"><span class="muted">${worlds.length} world${worlds.length === 1 ? '' : 's'}</span><span class="spacer"></span>
    <button class="btn sm" id="openSaves">${ic('folder')} Open saves folder</button></div>
    ${worlds.length ? `<div class="worlds">${worlds.map((w, i) => `<div class="card world">
      ${w.icon ? `<img src="${fileUrl(w.icon)}" alt="">` : `<div class="icon-ph">${ic('globe')}</div>`}
      <div style="flex:1;min-width:0"><div style="font-weight:700">${esc(w.name)}</div><div class="muted small">Last played ${ago(w.played)}</div></div>
      <button class="iconbtn" data-wopen="${i}" title="Open folder">${ic('folder')}</button>
      <button class="iconbtn" data-wdel="${i}" title="Delete world">${ic('trash')}</button></div>`).join('')}</div>`
      : `<div class="empty card">${ic('globe')}<div style="font-weight:700;color:var(--text);font-size:16px">No worlds yet</div><div>Play the game and create a world. It shows up here.</div></div>`}`;
  $('#openSaves').onclick = () => call('instances:openFolder', inst.id, 'saves');
  for (const b of $$('[data-wopen]')) b.onclick = () => call('shell:openPath', worlds[+b.dataset.wopen].path);
  for (const b of $$('[data-wdel]')) b.onclick = async () => {
    const w = worlds[+b.dataset.wdel];
    if (await confirmBox(`Delete the world "${w.name}"? This can't be undone.`)) { await call('inst:deleteInside', inst.id, 'saves', w.name); renderWorldsTab(inst); }
  };
  stagger(body);
}
async function renderShotsTab(inst) {
  const body = $('#instBody');
  const shots = await api.call('screens:list', inst.id).catch(() => []);
  body.innerHTML = `<div class="toolbar"><span class="muted">${shots.length} screenshot${shots.length === 1 ? '' : 's'} · press F2 in game to take one</span><span class="spacer"></span>
    <button class="btn sm" id="openShots">${ic('folder')} Open folder</button></div>
    ${shots.length ? `<div class="shots">${shots.map((x, i) => `<div class="shot" data-sh="${i}"><img loading="lazy" src="${fileUrl(x.path)}" alt="">
      ${x.link ? `<button class="tag" data-shx="${i}" title="Deletes the picture from the internet. It stays on your PC.">${ic('link')} Shared · Delete link</button>` : ''}
      <div class="acts"><button data-shc="${i}" title="Copy the picture">${ic('copy')}</button><button data-shu="${i}" title="${x.link ? 'Copy the link' : 'Upload and get a link'}">${ic(x.link ? 'link' : 'upload')}</button><button data-shf="${i}" title="Show in folder">${ic('folder')}</button><button data-shd="${i}" title="Delete">${ic('trash')}</button></div></div>`).join('')}</div>`
      : `<div class="empty card">${ic('camera')}<div style="font-weight:700;color:var(--text);font-size:16px">No screenshots yet</div><div>Press F2 while playing.</div></div>`}`;
  $('#openShots').onclick = () => call('instances:openFolder', inst.id, 'screenshots');
  for (const el of $$('[data-sh]')) el.onclick = (e) => {
    if (e.target.closest('button')) return;
    const lb = document.createElement('div');
    lb.className = 'lightbox';
    lb.innerHTML = `<img src="${fileUrl(shots[+el.dataset.sh].path)}" alt="">`;
    lb.onclick = () => lb.remove();
    document.body.appendChild(lb);
    sfx.play('open');
  };
  for (const b of $$('[data-shf]')) b.onclick = () => call('shell:showItem', shots[+b.dataset.shf].path);
  for (const b of $$('[data-shc]')) b.onclick = async () => { await call('screens:do', { op: 'copy', file: shots[+b.dataset.shc].path }); toast('Copied. Paste it anywhere with Ctrl + V.', 'ok'); };
  for (const b of $$('[data-shu]')) b.onclick = async () => {
    const x = shots[+b.dataset.shu];
    if (!x.link && !await confirmBox('Upload this screenshot? Everyone who has the link can see it. It is deleted after 7 days.', 'Upload')) return;
    b.disabled = true;
    try { await call('screens:do', { op: 'upload', file: x.path }); toast('Link copied. Send it to anyone.', 'ok'); } catch { b.disabled = false; return; }
    if (b.isConnected) renderShotsTab(inst);
  };
  for (const b of $$('[data-shx]')) b.onclick = async () => { await call('screens:do', { op: 'remove', id: shots[+b.dataset.shx].link.id }); toast('The link stops working within 10 minutes.', 'ok'); if (b.isConnected) renderShotsTab(inst); };
  for (const b of $$('[data-shd]')) b.onclick = async () => { const { link } = shots[+b.dataset.shd]; if (link) await call('screens:do', { op: 'remove', id: link.id }); await call('inst:deleteInside', inst.id, 'screenshots', shots[+b.dataset.shd].name); renderShotsTab(inst); };
  stagger(body);
}

function logClass(l) { return /\[Epic (Client|Launcher)\]/.test(l) ? 'epic' : /ERROR|Exception|FATAL/.test(l) ? 'err' : /WARN/.test(l) ? 'warn' : ''; }

async function renderLogsTab(inst) {
  const body = $('#instBody');
  body.innerHTML = `<div class="toolbar"><span class="muted">Live output from the game. Useful when a mod crashes.</span><span class="spacer"></span>
    <button class="btn sm" id="copyLog">${ic('copy')} Copy</button><button class="btn sm" id="openLogs">${ic('folder')} Logs folder</button>
    <button class="btn sm" id="openCrash">${ic('folder')} Crash reports</button></div><div id="logBox"></div>`;
  const lines = await api.call('game:logs', inst.id).catch(() => []);
  missedLogs.length = 0; // the whole log was just loaded
  const box = $('#logBox');
  box.innerHTML = lines.length ? lines.map((l) => `<div class="${logClass(l)}">${esc(l)}</div>`).join('') : '<div class="muted">No logs yet. Press Play to start the game.</div>';
  box.scrollTop = box.scrollHeight;
  $('#copyLog').onclick = () => { navigator.clipboard.writeText(lines.join('\n')); toast('Copied logs', 'ok'); };
  $('#openLogs').onclick = () => call('instances:openFolder', inst.id, 'logs');
  $('#openCrash').onclick = () => call('instances:openFolder', inst.id, 'crash-reports');
}

async function renderInstSettings(inst) {
  const g = await api.call('settings:get');
  const body = $('#instBody');
  body.innerHTML = `<div class="form" style="margin-top:16px">
    <div class="row"><button id="isIcon" title="Change icon">${instIcon(inst, 72)}</button>
      <label style="flex:1">Name <input id="isName" value="${esc(inst.name)}"></label></div>
    <label>Memory (RAM) <span class="muted" id="isMemLbl"></span>
      <input type="range" id="isMem" min="1024" max="${Math.max(4096, g.totalMem || 16384)}" step="256" value="${inst.memory || g.memory}">
      <span class="muted small">Leave on the default unless you run big modpacks. Default: ${g.fitMemory || g.memory} MB.</span></label>
    <label class="switchrow" style="font-weight:400"><span>Use the default memory from launcher settings</span><input type="checkbox" id="isMemDef" style="width:auto" ${inst.memory ? '' : 'checked'}></label>
    ${['fabric', 'quilt', 'legacyfabric'].includes(inst.loader) ? `<label class="switchrow" style="font-weight:400"><span>Epic Client in this instance (in-game mods, Epic Rewind, accounts)</span><input type="checkbox" id="isEpic" style="width:auto" ${inst.epicMod === false ? '' : 'checked'}></label>` : ''}
    <label>Extra Java arguments <input id="isJvm" placeholder="${esc(g.jvmArgs || 'e.g. -XX:+UseG1GC')}" value="${esc(inst.jvmArgs || '')}"></label>
    <label>Custom Java path <input id="isJava" placeholder="Automatic (Epic Client downloads the right Java)" value="${esc(inst.javaPath || '')}"></label>
    <div class="row"><label style="flex:1">Window width <input id="isW" type="number" value="${inst.width || ''}" placeholder="${g.width}"></label>
      <label style="flex:1">Window height <input id="isH" type="number" value="${inst.height || ''}" placeholder="${g.height}"></label></div>
    <div class="card" style="padding:14px"><div style="font-weight:700;margin-bottom:6px">Version</div>
      <div class="muted">${loaderName(inst.loader)} ${esc(inst.gameVersion)}${inst.loaderVersion ? ' · loader ' + esc(inst.loaderVersion) : ''}</div>
      <button class="btn sm" id="isChangeVer" style="margin-top:10px">${ic('refresh')} Change version</button></div>
    <div class="row"><button class="btn primary" id="isSave">${ic('check')} Save</button><span class="spacer"></span>
      <button class="btn danger" id="isDel">${ic('trash')} Delete instance</button></div>
  </div>`;
  const lbl = () => { $('#isMemLbl').textContent = $('#isMemDef').checked ? `(default, ${g.fitMemory || g.memory} MB)` : `${$('#isMem').value} MB`; $('#isMem').disabled = $('#isMemDef').checked; };
  $('#isMem').oninput = lbl; $('#isMemDef').onchange = lbl; lbl();
  let icon = inst.icon;
  let iconCustom = !!inst.iconCustom;
  $('#isIcon').onclick = async () => { const i = await call('instances:pickIcon', null); if (i) { icon = i; iconCustom = true; $('#isIcon').innerHTML = instIcon({ icon }, 72); } };
  $('#isDel').onclick = () => deleteInstance(inst);
  $('#isChangeVer').onclick = () => changeVersionModal(inst);
  $('#isSave').onclick = async () => {
    await call('instances:update', inst.id, {
      name: $('#isName').value.trim() || inst.name, icon, iconCustom,
      memory: $('#isMemDef').checked ? null : +$('#isMem').value,
      ...($('#isEpic') ? { epicMod: $('#isEpic').checked } : {}),
      jvmArgs: $('#isJvm').value.trim(), javaPath: $('#isJava').value.trim() || null,
      width: +$('#isW').value || null, height: +$('#isH').value || null,
    });
    await refreshInstances();
    toast('Saved', 'ok');
    render();
  };
}

async function changeVersionModal(inst) {
  const st = { loader: inst.loader };
  const m = modal(`<h3>Change version <button class="iconbtn" data-close>${ic('x')}</button></h3>
    <div class="form"><div class="muted">Mods may stop working if they don't support the new version. Use Check updates afterwards.</div>
      <label>Loader <div class="seg">${ALL_LOADERS.map((l) => `<button data-l="${l}" class="${l === inst.loader ? 'active' : ''}">${loaderName(l)}</button>`).join('')}</div></label>
      <label>Game version <select id="cvVer"></select></label>
      <label id="cvLvW">Loader version <select id="cvLv"></select></label></div>
    <div class="actions"><button class="btn" data-close>Cancel</button><button class="btn primary" id="cvOk">Save</button></div>`);
  const el = m.el;
  const v = await call('versions:game', false);
  $('#cvVer', el).innerHTML = v.versions.map((x) => `<option>${esc(x.id)}</option>`).join('');
  if (!v.versions.some((x) => x.id === inst.gameVersion)) $('#cvVer', el).insertAdjacentHTML('afterbegin', `<option>${esc(inst.gameVersion)}</option>`);
  $('#cvVer', el).value = inst.gameVersion;
  let support = {};
  function limit() {
    const ver = $('#cvVer', el).value;
    if (!loaderWorks(support, st.loader, ver)) st.loader = loaderFor(support, ver);
    for (const b of $$('[data-l]', el)) {
      b.disabled = !loaderWorks(support, b.dataset.l, ver);
      b.title = b.disabled ? `Doesn't work with ${ver}` : '';
      b.classList.toggle('active', b.dataset.l === st.loader);
    }
    lv();
  }
  async function lv() {
    $('#cvLvW', el).classList.toggle('hidden', st.loader === 'vanilla');
    if (st.loader === 'vanilla') return;
    const l = await api.call('versions:loader', st.loader, $('#cvVer', el).value).catch(() => []);
    $('#cvLv', el).innerHTML = l.map((x) => `<option>${esc(x.version)}</option>`).join('') || '<option value="">Not available</option>';
    const s = l.find((x) => x.stable); if (s) $('#cvLv', el).value = s.version;
  }
  for (const b of $$('[data-l]', el)) b.onclick = () => { st.loader = b.dataset.l; $$('[data-l]', el).forEach((x) => x.classList.toggle('active', x === b)); lv(); };
  $('#cvVer', el).onchange = limit;
  limit();
  api.call('versions:support').then((s) => { support = s; limit(); }, () => {});
  $('#cvOk', el).onclick = async () => {
    const loaderVersion = st.loader === 'vanilla' ? null : $('#cvLv', el).value;
    if (st.loader !== 'vanilla' && !loaderVersion) return toast('Loader not available for that version', 'err');
    await call('instances:update', inst.id, { gameVersion: $('#cvVer', el).value, loader: st.loader, loaderVersion });
    m.close(); await refreshInstances(); render();
  };
}

// ---------- discover ----------
const TYPES = [['mod', 'Mods'], ['modpack', 'Modpacks'], ['resourcepack', 'Resource Packs'], ['shader', 'Shaders']];
const NONE = { projects: {}, names: [] };
const plain = (s) => String(s || '').toLowerCase().replace(/[-_ ]/g, '');
/** Is this Modrinth project in the answer of mr:installed? Files Modrinth doesn't know are compared by the mod's own id. */
const hasProject = (have, id, slug, type) => !!have.projects[id] || (type === 'mod' && have.names.some((n) => plain(n) === plain(slug)));
const installedOf = (instId) => api.call('mr:installed', instId).catch(() => NONE);

async function pageDiscover() {
  const r = S.route;
  r.type = r.type || 'mod';
  r.page_ = r.page_ || 1;
  r.index = r.index || 'relevance';
  const inst = r.inst ? await api.call('instances:get', r.inst).catch(() => null) : null;
  const types = inst ? TYPES.filter(([t]) => t !== 'modpack') : TYPES;
  const gv = inst && !r.unlockVer ? inst.gameVersion : r.gv || '';
  const loader = inst && !r.unlockLoader ? inst.loader : r.loader || '';
  const main = $('#main');
  main.innerHTML = `
    ${inst ? `<div class="inst-head" style="padding-bottom:14px">${instIcon(inst, 56)}<div style="flex:1"><div class="t" style="font-size:20px">${esc(inst.name)}</div>
      <div class="meta"><span>${ic('tag')} ${loaderName(inst.loader)} ${esc(inst.gameVersion)}</span><span>Installing content</span></div></div>
      <button class="btn" id="backInst">${ic('left')} Back to instance</button></div>` : '<h1>Discover content</h1>'}
    <div class="tabs" id="typeTabs">${types.map(([t, n]) => `<button data-t="${t}" class="${t === r.type ? 'active' : ''}">${n}</button>`).join('')}</div>
    <div class="discover" style="margin-top:14px">
      <div>
        <div class="toolbar" style="margin-top:0">
          <div class="search">${ic('search')}<input id="dq" placeholder="Search ${TYPES.find((t) => t[0] === r.type)[1].toLowerCase()}..." value="${esc(r.q || '')}"></div>
          <select id="dIndex"><option value="relevance">Relevance</option><option value="downloads">Downloads</option><option value="follows">Follows</option><option value="newest">Newest</option><option value="updated">Updated</option></select>
        </div>
        <div class="results" id="results"><div class="empty">Searching Modrinth...</div></div>
        <div class="row" style="justify-content:center;margin-top:16px" id="pager"></div>
      </div>
      <div class="filters"><div class="card">
        ${inst ? `
          <div><div class="lbl">Game version</div><div class="row"><span class="chip">${esc(gv || 'Any')}</span>
            <button class="btn sm ghost" id="unlockV">${r.unlockVer ? 'Lock' : 'Unlock'}</button></div></div>
          ${r.type === 'mod' ? `<div><div class="lbl">Loader</div><div class="row"><span class="chip loader">${esc(loaderName(loader) || 'Any')}</span>
            <button class="btn sm ghost" id="unlockL">${r.unlockLoader ? 'Lock' : 'Unlock'}</button></div></div>` : ''}
          <div class="muted small">Filters are locked to this instance so everything you install is compatible.</div>`
        : `<div><div class="lbl">Game version</div><select id="fGv" style="width:100%"><option value="">Any version</option></select></div>
          ${r.type === 'mod' || r.type === 'modpack' ? `<div><div class="lbl">Loader</div><select id="fLoader" style="width:100%"><option value="">Any loader</option><option value="fabric">Fabric</option><option value="quilt">Quilt</option><option value="forge">Forge</option><option value="neoforge">NeoForge</option><option value="legacyfabric">Legacy Fabric</option></select></div>` : ''}
          <div class="muted small">Tip: open an instance and click <b>Add content</b> to install straight into it.</div>`}
      </div></div>
    </div>`;
  $('#dIndex').value = r.index;
  if ($('#backInst')) $('#backInst').onclick = () => go({ page: 'instance', id: inst.id, tab: 'content', kind: r.type === 'mod' ? 'mod' : r.type });
  $$('#typeTabs button').forEach((b) => (b.onclick = () => go({ ...r, type: b.dataset.t, page_: 1, q: '' }, false)));
  let t;
  $('#dq').oninput = (e) => { clearTimeout(t); t = setTimeout(() => { r.q = e.target.value; r.page_ = 1; load(); }, 300); };
  $('#dIndex').onchange = (e) => { r.index = e.target.value; r.page_ = 1; load(); };
  if ($('#unlockV')) $('#unlockV').onclick = () => { r.unlockVer = !r.unlockVer; pageDiscover(); };
  if ($('#unlockL')) $('#unlockL').onclick = () => { r.unlockLoader = !r.unlockLoader; pageDiscover(); };
  if ($('#fGv')) {
    api.call('versions:game', false).then((v) => {
      $('#fGv').insertAdjacentHTML('beforeend', v.versions.map((x) => `<option>${esc(x.id)}</option>`).join(''));
      $('#fGv').value = r.gv || '';
    }).catch(() => {});
    $('#fGv').onchange = (e) => { r.gv = e.target.value; r.page_ = 1; load(); };
  }
  if ($('#fLoader')) { $('#fLoader').value = r.loader || ''; $('#fLoader').onchange = (e) => { r.loader = e.target.value; r.page_ = 1; load(); }; }

  async function load() {
    const myRoute = S.route;
    const limit = 20;
    const curGv = inst && !r.unlockVer ? inst.gameVersion : r.gv || '';
    const curLoader = inst && !r.unlockLoader ? inst.loader : r.loader || '';
    let res, installed = NONE;
    try {
      [res, installed] = await Promise.all([
        api.call('mr:search', { query: r.q || '', type: r.type, gameVersion: curGv || undefined, loader: curLoader || undefined, offset: (r.page_ - 1) * limit, limit, index: r.index }),
        inst ? installedOf(inst.id) : NONE,
      ]);
    } catch (e) {
      if (S.route === myRoute) $('#results').innerHTML = `<div class="empty card">Could not reach Modrinth.<br><span class="small">${esc(e.message)}</span></div>`;
      return;
    }
    if (S.route !== myRoute) return;
    const hits = res.hits || [];
    $('#results').innerHTML = hits.length ? hits.map((h, i) => `
      <div class="card result" data-h="${i}">
        ${projIcon(h.icon_url, 80)}
        <div class="body"><div class="t">${esc(h.title)} <span class="by">by ${esc(h.author)}</span></div>
          <div class="desc">${esc(h.description)}</div>
          <div class="row" style="flex-wrap:wrap;gap:6px">${(h.display_categories || h.categories || []).slice(0, 5).map((c) => `<span class="chip ${['fabric', 'quilt', 'forge', 'neoforge', 'legacy-fabric'].includes(c) ? 'loader' : ''}">${esc(c)}</span>`).join('')}</div></div>
        <div class="side">
          <button class="btn sm primary" data-inst-btn="${i}">${ic('download')} ${r.type === 'modpack' ? 'Install modpack' : 'Install'}</button>
          <div class="muted small" style="text-align:right" data-have="${i}" hidden></div>
          <div style="text-align:right"><div class="stat">${ic('download')} ${fmtNum(h.downloads)}</div><div class="stat">${ic('heart')} ${fmtNum(h.follows)}</div>
          <div class="muted small">${ago(h.date_modified)}</div></div>
        </div>
      </div>`).join('') : `<div class="empty card">No results. Try another search${inst ? ' or unlock the filters' : ''}.</div>`;
    for (const el of $$('[data-h]')) el.onclick = (e) => { if (!e.target.closest('button')) projectModal(hits[+el.dataset.h].project_id, inst && inst.id); };
    for (const b of $$('[data-inst-btn]')) b.onclick = (e) => { e.stopPropagation(); quickInstall(hits[+b.dataset.instBtn], inst, b); };
    const markOne = (have) => {
      for (const b of $$('[data-inst-btn]')) {
        const h = hits[+b.dataset.instBtn];
        if (h && hasProject(have, h.project_id, h.slug, r.type)) showInstalled(b);
      }
    };
    const thisList = $('#results').firstElementChild;
    const still = () => S.route === myRoute && thisList.isConnected;
    // Without a chosen instance the button stays, since the mod may be wanted in another one, but the page says where it already is
    const markAll = async () => {
      if (r.type === 'modpack') return;
      const where = await Promise.all(S.instances.map(async (i) => [i.name, await installedOf(i.id)]));
      if (!still()) return;
      for (const el of $$('[data-have]')) {
        const h = hits[+el.dataset.have];
        const names = where.filter(([, have]) => hasProject(have, h.project_id, h.slug, r.type)).map(([n]) => n);
        el.textContent = names.length ? `Already in ${names.length > 1 ? `${names.length} instances` : names[0]}` : '';
        el.title = names.join(', ');
        el.hidden = !names.length;
      }
    };
    if (inst) markOne(installed); else markAll();
    // an install can bring other mods with it, which may be in this list too
    afterInstall = async (instId) => {
      if (!still()) return;
      if (!inst) return markAll();
      const have = instId === inst.id ? await installedOf(instId) : null;
      if (have && still()) markOne(have);
    };
    const pages = Math.ceil((res.total_hits || 0) / limit);
    const p = r.page_;
    const nums = [...new Set([1, p - 1, p, p + 1, pages].filter((x) => x >= 1 && x <= pages))];
    $('#pager').innerHTML = pages > 1 ? `<div class="pager"><button data-p="${p - 1}" ${p === 1 ? 'disabled' : ''}>${ic('left')}</button>${nums.map((n, i) =>
      (i && n - nums[i - 1] > 1 ? '<span class="muted">…</span>' : '') + `<button data-p="${n}" class="${n === p ? 'active' : ''}">${n}</button>`).join('')}
      <button data-p="${p + 1}" ${p === pages ? 'disabled' : ''}>${ic('right')}</button></div>` : '';
    for (const b of $$('[data-p]', $('#pager'))) b.onclick = () => { r.page_ = +b.dataset.p; $('#main').scrollTop = 0; load(); };
  }
  load();
}

let afterInstall = () => {};
function showInstalled(btn) {
  btn.disabled = true;
  btn.className = 'btn sm installed-btn';
  btn.innerHTML = `${ic('check')} Installed`;
}

async function quickInstall(hit, inst, btn) {
  if (hit.project_type === 'modpack') return installModpack(hit.project_id, null, hit.title, btn);
  if (!inst) return pickInstanceAndInstall(hit, hit.title);
  await doInstall(inst.id, { projectId: hit.project_id }, hit.title, btn);
}

async function doInstall(instId, ref, title, btn) {
  if (btn) { btn.disabled = true; btn.innerHTML = `${ic('refresh')} Installing...`; }
  S.tasks.set('install', { label: `Installing ${title}`, done: 0, total: 0 });
  renderRight();
  try {
    const list = await call('mr:install', instId, ref);
    toast(list.length > 1 ? `Installed ${list[0]} + ${list.length - 1} dependenc${list.length > 2 ? 'ies' : 'y'}` : `Installed ${title}`, 'ok');
    if (btn) showInstalled(btn);
    afterInstall(instId);
  } catch { if (btn) { btn.disabled = false; btn.innerHTML = `${ic('download')} Install`; } }
  finally { S.tasks.delete('install'); renderRight(); }
}

async function installModpack(projectId, versionId, title, btn) {
  if (btn) { btn.disabled = true; btn.innerHTML = `${ic('refresh')} Installing...`; }
  S.tasks.set('modpack', { label: `Installing ${title}`, done: 0, total: 0 });
  renderRight();
  try {
    const inst = await call('mr:installModpack', projectId, versionId);
    await refreshInstances();
    toast(`${title} is ready to play!`, 'ok');
    go({ page: 'instance', id: inst.id, tab: 'content' });
  } catch { if (btn) { btn.disabled = false; btn.innerHTML = `${ic('download')} Install modpack`; } }
  finally { S.tasks.delete('modpack'); renderRight(); }
}

function pickInstanceAndInstall({ project_id: projectId, slug, project_type: type }, title, versionId) {
  const m = modal(`<h3>Install ${esc(title)} to... <button class="iconbtn" data-close>${ic('x')}</button></h3>
    ${S.instances.length ? `<div class="vlist">${S.instances.map((i) => `<div class="vitem">${instIcon(i, 36)}<div style="flex:1"><div class="t">${esc(i.name)}</div><div class="muted small">${loaderName(i.loader)} ${esc(i.gameVersion)}</div></div>
      <button class="btn sm primary" data-pi="${esc(i.id)}">Install</button></div>`).join('')}</div>`
      : `<div class="empty">You have no instances yet.<br><button class="btn primary" style="margin-top:10px" id="pkNew">${ic('plus')} Create one</button></div>`}`);
  if ($('#pkNew', m.el)) $('#pkNew', m.el).onclick = () => { m.close(); newInstanceModal(); };
  for (const b of $$('[data-pi]', m.el)) b.onclick = () => doInstall(b.dataset.pi, { projectId, versionId }, title, b);
  // a chosen version may be meant to replace the one that is there
  if (!versionId) for (const b of $$('[data-pi]', m.el)) installedOf(b.dataset.pi).then((have) => { if (!b.disabled && hasProject(have, projectId, slug, type)) showInstalled(b); });
}

async function projectModal(projectId, instId) {
  const m = modal(`<div class="empty">Loading...</div>`, { wide: true });
  try {
    const inst = instId ? S.instances.find((i) => i.id === instId) : null;
    const p = await api.call('mr:project', projectId);
    const opts = inst ? { gameVersions: [inst.gameVersion], loaders: p.project_type === 'mod' && inst.loader !== 'vanilla' ? (inst.loader === 'quilt' ? ['quilt', 'fabric'] : inst.loader === 'legacyfabric' ? ['legacy-fabric'] : [inst.loader]) : undefined } : {};
    const [versions, have] = await Promise.all([api.call('mr:versions', projectId, opts), inst ? installedOf(inst.id) : NONE]);
    const mine = have.projects[p.id];
    m.el.innerHTML = `
      <h3><span class="row">${projIcon(p.icon_url, 56)}<span><div>${esc(p.title)}</div><div class="muted small" style="font-weight:400">${esc(p.description)}</div></span></span>
        <button class="iconbtn" data-close>${ic('x')}</button></h3>
      <div class="row" style="flex-wrap:wrap;gap:8px"><span class="stat">${ic('download')} ${fmtNum(p.downloads)}</span><span class="stat">${ic('heart')} ${fmtNum(p.followers)}</span>
        ${(p.loaders || []).map((l) => `<span class="chip loader">${esc(l)}</span>`).join('')}
        <span class="chip">Client: ${esc(p.client_side)}</span><span class="spacer"></span>
        <button class="btn sm" id="pmWeb">${ic('ext')} View on Modrinth</button></div>
      ${(p.gallery || []).length ? `<div class="gallery">${p.gallery.slice(0, 8).map((g) => `<img src="${esc(g.url)}" loading="lazy" alt="">`).join('')}</div>` : ''}
      <h2 style="font-size:16px">Versions ${inst ? `for ${esc(inst.name)}` : ''} <span class="muted small">(${versions.length})</span></h2>
      <div class="vlist">${versions.slice(0, 60).map((v, i) => `<div class="vitem"><span class="badge ${v.version_type}">${v.version_type}</span>
        <div style="flex:1;min-width:0"><div class="t">${esc(v.version_number)}</div><div class="muted small">${esc((v.loaders || []).join(', '))} · ${esc((v.game_versions || []).slice(-4).join(', '))} · ${ago(v.date_published)}</div></div>
        <button class="btn sm primary" data-v="${i}">${ic('download')} Install</button></div>`).join('') || '<div class="empty">No compatible versions.</div>'}</div>`;
    for (const b of $$('[data-close]', m.el)) b.onclick = m.close;
    $('#pmWeb', m.el).onclick = () => api.call('shell:open', `https://modrinth.com/${p.project_type}/${p.slug}`);
    for (const b of $$('[data-v]', m.el)) b.onclick = () => {
      const v = versions[+b.dataset.v];
      if (p.project_type === 'modpack') { m.close(); return installModpack(p.id, v.id, p.title); }
      if (inst) doInstall(inst.id, { projectId: p.id, versionId: v.id }, p.title, b);
      else { m.close(); pickInstanceAndInstall({ project_id: p.id, slug: p.slug, project_type: p.project_type }, p.title, v.id); }
    };
    if (mine) for (const b of $$('[data-v]', m.el)) if (versions[+b.dataset.v].id === mine.versionId) showInstalled(b);
  } catch (e) { m.el.innerHTML = `<div class="empty">Could not load project.<br>${esc(e.message)}</div><div class="actions"><button class="btn" data-close>Close</button></div>`; $('[data-close]', m.el).onclick = m.close; }
}

// ---------- friends ----------
const F = { state: null, chat: null, lastNote: null, timer: null, draft: '', invite: null };
const codeText = (c) => c ? `${c.slice(0, 4)}-${c.slice(4)}` : '';
const face = (f, size = 40) => `<img src="${f.type === 'msa' && f.uuid ? `https://mc-heads.net/avatar/${esc(f.uuid)}/64` : 'https://mc-heads.net/avatar/MHF_Steve/64'}" width="${size}" height="${size}" alt="">`;
async function friendsDo(name, body) {
  try { showFriends(await api.call('friends:do', name, body)); return true; } catch (e) { toast(e.message, 'err'); return false; }
}

/** New state from the launcher, or from a button. */
function showFriends(st) {
  const chat = st.chat || (F.state && F.state.chat && F.state.chat.with === F.chat ? F.state.chat : null);
  F.state = { ...st, chat };
  const n = st.requests.length + st.friends.filter((f) => f.unread || f.invite).length;
  $('#friendsBadge').textContent = n || '';
  $('#friendsBadge').classList.toggle('hidden', !n);
  // what is new since the last time; nothing on the first one
  const first = F.lastNote === null;
  for (const x of st.notes) {
    if (!first && x.n > F.lastNote && !(x.kind === 'chat' && S.route.page === 'friends' && F.chat === x.from && !away)) friendNote(x);
  }
  F.lastNote = Math.max(F.lastNote || 0, ...st.notes.map((x) => x.n));
  if (S.route.page === 'friends') drawFriends();
  // answered inside the game, or the invite is gone
  const i = F.invite, from = i && st.friends.find((f) => f.code === i.code);
  if (i && ((st.join && st.join.from === i.code) || !from || !from.invite)) { F.invite = null; i.close(); }
}
function friendNote(x) {
  if (x.kind === 'left' || x.kind === 'ready') return;
  // behind other windows; a running game shows it by itself
  if (away && !S.running.size && x.kind !== 'failed') new Notification(x.name, { body: x.text, icon: 'icon.png' }).onclick = () => { window.focus(); go({ page: 'friends' }); };
  toast(x.kind === 'failed' ? x.text : `${x.name}${x.kind === 'chat' ? ':' : ''} ${x.text}`, x.kind === 'failed' ? 'err' : 'ok');
  if (x.kind === 'invite') inviteModal(x.from);
}
function inviteModal(code) {
  const f = F.state.friends.find((y) => y.code === code);
  if (!f || !f.invite || !$('#modalRoot').classList.contains('hidden')) return;
  const m = modal(`<div class="fr-invite">${face(f, 64)}<h3>${esc(f.name)} invites you to play</h3>
    <div class="muted">${f.invite.world ? `World: ${esc(f.invite.world)}. ` : ''}Minecraft ${esc(f.invite.version)}</div>
    <div class="actions"><button class="btn" data-close>Not now</button><button class="btn play" id="invJoin">${ic('play')} Join</button></div></div>`);
  F.invite = { code, close: () => { if ($('#invJoin')) m.close(); } };
  $('#invJoin', m.el).onclick = () => { m.close(); joinFriend(code); };
}
function joinFriend(code, how = 'join') {
  if (!S.accounts.selected) { S.acctOpen = true; renderRight(); return toast('Add an account first.', 'err'); }
  friendsDo(how, { to: code });
}

async function pageFriends() {
  const main = $('#main');
  if (!(S.settings.activityNotice >= NOTICE)) {
    main.innerHTML = `<div><h1>Friends</h1><div class="card" style="padding:20px">Read what Epic Client shares first.<div style="margin-top:12px"><button class="btn primary" id="frNotice">Show the notice</button></div></div></div>`;
    $('#frNotice').onclick = () => privacyNotice(() => setTimeout(render, 300));
    return;
  }
  main.innerHTML = `<div class="friends">
    <h1>Friends</h1>
    <div class="fr-top">
      <div class="card fr-me"><div><div class="muted small">Your friend code</div><b id="frCode">…</b></div><button class="btn sm" id="frCopy">${ic('copy')} Copy</button></div>
      <form class="card fr-add" id="frAdd"><input id="frWho" maxlength="20" placeholder="Friend code, or name of a Microsoft account" aria-label="Friend code or name"><button class="btn primary">${ic('plus')} Add friend</button></form>
    </div>
    <div id="frBar"></div>
    <div class="fr-cols"><div id="frList"></div><div class="card" id="frChat"></div></div></div>`;
  $('#frCopy').onclick = () => { navigator.clipboard.writeText(codeText(F.state && F.state.me && F.state.me.code)); toast('Copied. Send it to your friend.', 'ok'); };
  $('#frAdd').onsubmit = async (e) => {
    e.preventDefault();
    const i = $('#frWho');
    if (!i.value.trim()) return;
    if (await addFriend(i.value)) i.value = '';
  };
  F.drawn = null;
  await look();
  clearInterval(F.timer);
  F.timer = setInterval(() => { if (S.route.page !== 'friends') return clearInterval(F.timer); if (!away) look(); }, 3000);
}
async function addFriend(who) {
  try {
    const st = await api.call('friends:do', 'add', { who });
    showFriends(st);
    toast(st.later ? `${st.later} isn't in Friends yet. They get your request when they open Epic Client 1.5 or newer with that Microsoft account.` : st.friendsNow ? 'You are friends now' : 'Friend request sent', 'ok');
    return true;
  } catch (e) { toast(e.message, 'err'); return false; }
}
async function look() { try { showFriends(await api.call('friends:state', F.chat)); } catch {} }

function drawFriends() {
  const st = F.state;
  if (!st || !$('#frList')) return;
  if (F.chat && !st.friends.some((f) => f.code === F.chat)) F.chat = null;
  const cur = st.friends.find((f) => f.code === F.chat);
  if (cur && cur.unread && !away) { cur.unread = 0; api.call('friends:do', 'read', { to: cur.code }).catch(() => {}); }
  // only when something changed, so nothing flickers and no click gets lost
  const key = JSON.stringify([st.me, st.problem, st.friends, st.requests, st.sent, st.blocked, st.online, st.showing, st.host, st.maker, st.join, st.sharesServer, st.relay, F.chat, st.chat]);
  if (key === F.drawn) return;
  F.drawn = key;
  $('#frCode').textContent = st.me ? codeText(st.me.code) : '…';

  const j = st.join;
  $('#frBar').innerHTML = [
    st.problem ? `<div class="tipbox small">${esc(st.problem)}</div>` : '',
    st.me && st.me.type === 'msa' && st.me.why ? `<div class="card fr-state failed">${ic('x')}<span>Friends can't find you by name yet, because Mojang hasn't confirmed your account. ${esc(st.me.why)} Your friend code works.</span><button class="btn sm" id="frProve">Try again</button></div>` : '',
    j ? `<div class="card fr-state ${j.state}">${j.state === 'failed' ? ic('x') : '<span class="dot"></span>'}<span>${j.state === 'failed' ? esc(j.error)
      : j.state === 'ready' ? `You are in ${esc(j.name)}'s world${j.ping != null ? ` · ${j.ping} ms${j.relay ? ' through a relay' : ', direct'}` : ''}`
        : j.state === 'connecting' ? `Connecting to ${esc(j.name)}…` : `Starting Minecraft ${esc(j.version)} to join ${esc(j.name)}…`}</span><button class="btn sm" id="frLeave">${j.state === 'failed' ? 'OK' : j.state === 'ready' ? 'Leave' : 'Cancel'}</button></div>` : '',
    st.host ? `<div class="card fr-state ready"><span class="dot"></span><span>Your world ${st.host.world ? `"${esc(st.host.world)}" ` : ''}is open. ${st.host.open ? 'Friends can join it' : 'Only friends you invite can join'}.</span><button class="toggle ${st.host.open ? 'on' : ''}" id="frOpen" aria-label="Friends can join without an invite"></button></div>` : '',
    st.maker ? `<div class="card fr-state"><span>${esc(st.maker.name)}, the maker of Epic Client, gets operator (/op) in worlds of yours that they join.</span><button class="toggle ${st.maker.op ? 'on' : ''}" id="frOp" aria-label="Operator for ${esc(st.maker.name)}"></button></div>` : '',
    // only on the maker's own PC
    st.playersKnown !== undefined && st.relay && st.relay !== 'on' ? `<form class="card fr-relay" id="frRelay"><b>The relay is off (${esc(st.relay)})</b><span class="muted small">You don't need it: friends without a direct way join through our own server. Cloudflare's relay carries more and is often faster. To use it, open Realtime, TURN Server in Cloudflare, create a TURN key and paste its two values here. Only you see this.</span>
      <div><input name="key" placeholder="Turn Token ID" aria-label="Turn Token ID" autocomplete="off"><input name="token" type="password" placeholder="API Token" aria-label="API Token" autocomplete="off"><button class="btn primary sm">Turn on</button></div></form>` : '',
  ].join('');
  if ($('#frRelay')) $('#frRelay').onsubmit = async (e) => {
    e.preventDefault();
    const b = $('#frRelay button'), v = { key: $('#frRelay [name=key]').value, token: $('#frRelay [name=token]').value };
    if (!v.key.trim() || !v.token.trim()) return toast('Paste both values.', 'err');
    b.disabled = true;
    if (await friendsDo('relay', v)) toast('The relay is on', 'ok'); else if (b.isConnected) b.disabled = false;
  };
  if (st.playersKnown !== undefined && !F.askedRelay) { F.askedRelay = true; api.call('friends:do', 'relay', {}).then(showFriends).catch(() => { F.askedRelay = false; }); }
  if ($('#frProve')) $('#frProve').onclick = (e) => { e.target.disabled = true; friendsDo('prove').then(() => { F.drawn = null; drawFriends(); }); };
  if ($('#frLeave')) $('#frLeave').onclick = () => friendsDo('leave');
  if ($('#frOpen')) $('#frOpen').onclick = () => friendsDo('open', { on: !st.host.open });
  if ($('#frOp')) $('#frOp').onclick = () => friendsDo('operator', { on: !st.maker.op });

  const rank = (f) => (f.invite ? 0 : f.open ? 1 : f.playing ? 2 : f.online ? 3 : 4);
  const about = (f) => f.guest ? (f.guest.state === 'connecting' ? 'Joining your world…' : `In your world${f.guest.ping != null ? ` · ${f.guest.ping} ms${f.guest.relay ? ' through a relay' : ''}` : ''}`)
    : f.invite ? `Invites you · Minecraft ${esc(f.invite.version)}` : f.lan ? `World open${f.lan.name ? `: ${esc(f.lan.name)}` : ''} · Minecraft ${esc(f.lan.version)}` : f.server ? `On ${esc(f.server.address)} · Minecraft ${esc(f.server.version)}` : f.playing ? `Playing Minecraft ${esc(f.playing)}` : f.online ? 'Online' : 'Offline';
  const person = (f, right) => `<div class="fr-row card ${F.chat === f.code ? 'active' : ''}" data-f="${f.code}">${face(f)}<div class="who"><b>${esc(f.name)}</b><small>${f.type === 'msa' ? '' : 'Local account · '}${right.about}</small></div>${right.html}</div>`;
  $('#frList').innerHTML = [
    st.requests.length ? `<div class="rp-title">Requests</div>` + st.requests.map((f) => person(f, { about: codeText(f.code), html: `<button class="btn sm primary" data-act="accept">Accept</button><button class="btn sm" data-act="remove">Decline</button><button class="iconbtn" data-act="block" title="Block">${ic('shield')}</button>` })).join('') : '',
    `<div class="rp-title fr-on"><span>Friends (${st.friends.length})</span><span class="small" title="Your friends see the address of the server you are playing on and can join you there">Friends see my server</span><button class="toggle ${st.sharesServer ? 'on' : ''}" id="frPlace" aria-label="Friends see which server I am on"></button></div>`,
    st.friends.length ? [...st.friends].sort((a, b) => rank(a) - rank(b) || a.name.localeCompare(b.name)).map((f) => person(f, { about: `<i class="on ${f.online ? 'yes' : ''}"></i>${about(f)}`,
      html: `${f.unread ? `<span class="fr-n">${f.unread}</span>` : ''}${f.invite || (f.lan && !st.host) ? `<button class="btn sm play" data-act="join">${ic('play')} Join</button>` : f.server && !f.server.here && !f.guest ? `<button class="btn sm play" data-act="visit" title="Join ${esc(f.name)} on ${esc(f.server.address)}">${ic('play')} Join</button>` : ''}${st.host && !f.guest ? `<button class="btn sm primary" data-act="invite">${f.invited ? 'Invite again' : 'Invite'}</button>` : ''}<button class="iconbtn" data-act="menu" title="More">${ic('dots')}</button>` })).join('')
      : `<div class="card muted" style="padding:18px">No friends yet. Send your code to a friend, or add theirs above.</div>`,
    st.sent.length ? `<div class="rp-title">Sent requests</div>` + st.sent.map((f) => person(f, { about: 'Waiting for an answer', html: '<button class="btn sm" data-act="remove">Take back</button>' })).join('') : '',
    `<div class="rp-title fr-on"><span>Online in Epic Client (${st.online.length})</span><span class="small" title="On this list with a Microsoft account, and for Epic Client players on the same Minecraft server">Let players find me</span><button class="toggle ${st.showing ? 'on' : ''}" id="frShow" aria-label="Let players find me"></button></div>`,
    st.online.length ? st.online.map((f) => person(f, { about: '<i class="on yes"></i>Online', html: `<button class="btn sm" data-act="add">${ic('plus')} Add</button>` })).join('')
      : `<div class="card muted small" style="padding:14px 18px">Nobody else right now. Players with a Microsoft account show up here while Epic Client 1.5.1 or newer is open. Players with a local account can be added in the game when you are on the same server (Right Shift, then Friends), or with their friend code.</div>`,
    st.blocked.length ? `<div class="rp-title">Blocked</div>` + st.blocked.map((f) => person(f, { about: 'Can\'t send you requests', html: '<button class="btn sm" data-act="unblock">Unblock</button>' })).join('') : '',
  ].join('');
  $('#frPlace').onclick = () => friendsDo('place', { on: !st.sharesServer });
  $('#frShow').onclick = () => friendsDo('show', { on: !st.showing });
  for (const r of $$('.fr-row')) {
    const to = r.dataset.f, f = st.friends.find((x) => x.code === to);
    r.onclick = (e) => {
      const b = e.target.closest('[data-act]');
      if (!b) { if (f) { F.chat = to; F.draft = ''; F.drawn = null; look(); } return; }
      const act = b.dataset.act;
      if (act === 'join') return joinFriend(to);
      if (act === 'visit') return joinFriend(to, 'visit');
      if (act === 'add') { b.disabled = true; return addFriend(to).then((ok) => { if (!ok) b.disabled = false; }); }
      if (act === 'invite') return friendsDo('invite', { to: [to] }).then((ok) => ok && toast('Invite sent', 'ok'));
      if (act === 'menu') return popMenu(b, [
        ...(f.guest || f.invited ? [{ icon: 'x', label: 'Remove from my world', run: () => friendsDo('kick', { to }) }] : []),
        { icon: 'trash', label: 'Remove friend', danger: true, run: async () => { if (await confirmBox(`Remove ${f.name} from your friends? Your chat is deleted on this PC.`, 'Remove')) friendsDo('remove', { to }); } },
        { icon: 'shield', label: 'Block', danger: true, run: async () => { if (await confirmBox(`Block ${f.name}? They can't write to you or send you requests.`, 'Block')) friendsDo('block', { to }); } },
      ]);
      friendsDo(act, { to });
    };
  }
  drawChat(cur);
}
function drawChat(f) {
  const box = $('#frChat');
  if (!f) { box.innerHTML = `<div class="fr-empty muted">${ic('users')}<div>Choose a friend to chat.</div></div>`; box.dataset.with = ''; return; }
  if (box.dataset.with !== f.code) {
    box.dataset.with = f.code;
    box.innerHTML = `<div class="fr-head">${face(f, 32)}<b>${esc(f.name)}</b></div><div class="fr-msgs" id="frMsgs"></div>
      <form class="fr-write" id="frWrite"><input id="frText" maxlength="300" placeholder="Message ${esc(f.name)}" aria-label="Message"><button class="btn primary">Send</button></form>`;
    $('#frWrite').onsubmit = async (e) => {
      e.preventDefault();
      const i = $('#frText'), text = i.value.trim();
      if (!text) return;
      i.value = '';
      if (!(await friendsDo('chat', { to: f.code, text })) && !i.value) i.value = text;
    };
    $('#frText').focus();
  }
  const m = $('#frMsgs'), list = F.state.chat && F.state.chat.with === f.code ? F.state.chat.messages : [];
  m.innerHTML = list.map((x) => `<div class="fr-msg ${x.me ? 'me' : ''}"><span>${esc(x.text)}</span><small>${ago(x.at)}</small></div>`).join('') || '<div class="muted small" style="margin:auto">Say hi!</div>';
  m.scrollTop = m.scrollHeight;
}

// ---------- settings ----------
const THEMES = [['dark', 'Dark', '#1b1e24', '#e8eaed'], ['light', 'Light', '#ffffff', '#15171c'], ['oled', 'OLED', '#000000', '#e8eaed'], ['midnight', 'Midnight', '#181433', '#e8e6ff']];
const ACCENTS = ['#8b5cf6', '#22c55e', '#3b82f6', '#ef4444', '#f59e0b', '#ec4899', '#06b6d4', '#14b8a6', '#f97316'];
const FONTS = [['jakarta', 'Jakarta', '"Plus Jakarta Sans"', 'Clean & modern'], ['grotesk', 'Grotesk', '"Space Grotesk"', 'Techy'], ['pixel', 'Pixel', '"Pixelify Sans"', 'Blocky Minecraft vibe'], ['system', 'System', '"Segoe UI"', 'Windows default']];
const SET_SECTIONS = [
  ['DISPLAY'], ['appearance', 'Appearance', 'palette'], ['sounds', 'Sounds', 'volume'], ['sidebar', 'Sidebar', 'layout'],
  ['LAUNCHER'], ['behavior', 'Behavior', 'sliders'], ['updates', 'Updates', 'refresh'], ['privacy', 'Privacy', 'shield'],
  ['INSTANCE DEFAULTS'], ['java', 'Java and memory', 'cpu'], ['window', 'Game window', 'monitor'],
  ['ABOUT'], ['about', 'About', 'info'],
];
const tog = (key, on) => `<button class="toggle ${on ? 'on' : ''}" data-sfx="1" data-set="${key}"></button>`;
const row = (title, desc, ctrl) => `<div class="set-row"><div class="l"><b>${title}</b>${desc ? `<span>${desc}</span>` : ''}</div>${ctrl}</div>`;

/** The programs that are open now, and the ones picked before. */
async function quietList() {
  const open = await call('quiet:choices').catch(() => []), box = $('#quietList');
  if (!box) return;
  const mb = (n) => `${Math.round(n / 1048576)} MB`;
  const picked = () => S.settings.quietClose || [], same = (a, b) => a.toLowerCase() === b.toLowerCase(), has = (n) => picked().some((p) => same(p, n));
  const all = [...open, ...picked().filter((n) => !open.some((o) => same(o.name, n))).map((name) => ({ name, title: name }))];
  box.innerHTML = all.map((p) => `<button class="btn sm ${has(p.name) ? 'primary' : ''}" data-sfx="1" data-quiet="${esc(p.name)}">${has(p.name) ? ic('check') : ''} ${esc(p.title)}${p.memory ? ` <small>${mb(p.memory)}</small>` : ''}</button>`).join('')
    || '<span class="muted small">Nothing is open that could be closed.</span>';
  for (const b of $$('[data-quiet]', box)) b.onclick = async () => {
    const n = b.dataset.quiet, on = !has(n);
    sfx.play(on ? 'toggleOn' : 'toggleOff');
    await saveSetting({ quietClose: on ? [...picked(), n] : picked().filter((p) => !same(p, n)) });
    quietList();
  };
}

async function pageSettings() {
  const sec = S.route.sec || 'appearance';
  const s = await api.call('settings:get');
  applySettings(s);
  const info = await api.call('app:info');
  let body = '';
  if (sec === 'appearance') body = `
    <div class="sec-title">Color theme</div>
    <div class="theme-grid">${THEMES.map(([k, n, bg, fg]) => `<div class="theme-card ${s.theme === k ? 'sel' : ''}" data-theme-pick="${k}">
      <div class="pv" style="background:${bg};color:${fg}"><i style="background:${s.accent}"></i><b></b></div>
      <div class="lb"><span class="toggle-dot">${s.theme === k ? ic('check') : ''}</span>${n}</div></div>`).join('')}</div>
    <div class="sec-title">Accent color</div>
    <div class="accents">${ACCENTS.map((c) => `<button data-acc="${c}" class="${s.accent === c ? 'sel' : ''}" style="background:${c}" title="${c}"></button>`).join('')}
      <label class="btn sm" style="cursor:pointer">${ic('palette')} Custom <input type="color" id="accCustom" value="${esc(s.accent)}" style="width:0;height:0;padding:0;border:0;opacity:0"></label></div>
    <div class="sec-title">Font</div>
    <div class="font-grid">${FONTS.map(([k, n, fam, d]) => `<button data-font-pick="${k}" class="${s.font === k ? 'sel' : ''}" style="font-family:${esc(fam)}">${n}<small>${d}</small></button>`).join('')}</div>
    <div class="sec-title">Motion and effects</div>
    ${row('Animations', 'Page transitions, card tilt, glowing Play button and more.', `<div class="tabs" id="animSeg">${['full', 'reduced', 'off'].map((a) => `<button data-anim-pick="${a}" class="${s.animations === a ? 'active' : ''}">${a[0].toUpperCase() + a.slice(1)}</button>`).join('')}</div>`)}
    ${row('Advanced effects', 'Glass blur and the animated glow background. Turn off on slow PCs.', tog('effects', s.effects !== false))}`;
  if (sec === 'sounds') body = `
    ${row('Interface sounds', 'Clicks, page swooshes, launch and success sounds.', tog('sounds', s.sounds !== false))}
    ${row('Hover sounds', 'A soft tick when you move over buttons and cards.', tog('hoverSounds', s.hoverSounds !== false))}
    ${row(`Volume <span class="muted" id="volLbl">${s.volume}%</span>`, '', `<input type="range" id="vol" min="0" max="100" value="${s.volume}" style="width:220px">`)}
    <div class="sec-title">Try them</div>
    <div class="row" style="flex-wrap:wrap">${[['click', 'Click'], ['toggleOn', 'Toggle'], ['page', 'Page'], ['install', 'Install'], ['success', 'Success'], ['error', 'Error'], ['launch', 'Launch']].map(([k, n]) => `<button class="btn sm" data-sfx="1" data-try="${k}">${ic('volume')} ${n}</button>`).join('')}</div>`;
  if (sec === 'sidebar') body = `
    ${row('Show Skins & Cosmetics button', 'Adds the Skins & Cosmetics page to the left sidebar.', tog('sidebarSkins', s.sidebarSkins !== false))}
    ${row('Recent instances in sidebar', 'How many instance shortcuts to show.', `<select id="sideRecent">${[0, 3, 5, 8, 10].map((n) => `<option ${s.sidebarRecent == n ? 'selected' : ''}>${n}</option>`).join('')}</select>`)}`;
  if (sec === 'behavior') body = `
    ${row('When the game starts', 'What the launcher window does while you play.', `<select id="onLaunch"><option value="keep">Keep it open</option><option value="minimize">Minimize it</option><option value="hide">Hide it</option></select>`)}
    ${row('Launch control panel', 'Shows each launch step, downloads and live logs. Click the status pill at the top to reopen it.', tog('launchPanel', s.launchPanel !== false))}
    ${row('Open logs when the game crashes', '', tog('openLogsOnCrash', s.openLogsOnCrash !== false))}
    ${row('Add performance mods for me', `Installs Sodium, Lithium, FerriteCore, ImmediatelyFast, EntityCulling, Better Block Entities${info.windows ? ', BadOptimizations and Ixeris' : ' and BadOptimizations'} once in every Epic Client instance (Fabric 1.21.11 and 26.1 or newer).`, tog('perfMods', s.perfMods !== false))}
    ${info.windows ? `<div class="sec-title">While you play</div>
    ${row('Give Minecraft more of my PC', 'Other programs, like your browser, only get the processor when Minecraft leaves something over. This helps when many things are open. They keep running and go back to normal when you stop playing. Windows, antivirus, drivers, voice chat, music and recording programs are left alone.', tog('quiet', !!s.quiet))}
    <div id="quietClose" class="${s.quiet ? '' : 'hidden'}">${row('Close these when the game starts', 'Pick what to close. Each one closes like with its X, so it can still ask you to save. Epic Client does not open them again.', '')}
      <div class="row quiet-list" id="quietList"><span class="muted small">Looking for open programs…</span></div></div>` : ''}`;
  if (sec === 'updates') body = `
    ${row(`Epic Client ${esc(info.version)}`, S.update && S.update.state !== 'none' ? `Version ${esc(S.update.version)} is available.` : 'Updates are checked when the launcher starts.',
      `<button class="btn sm" id="chkUpd">${ic('refresh')} Check now</button>`)}
    ${row('Release notes and downloads', 'All versions are on GitHub.', `<button class="btn sm" id="ghRel">${ic('github')} Open GitHub</button>`)}`;
  if (sec === 'privacy') body = `
    ${row('Anti-cheat activity sharing', 'Epic Client shares your online status, what you play and on which server, your instances and their mods with the Epic Studios developer to help catch cheaters. It is always on.', `<span class="muted small" style="white-space:nowrap">Always on</span>`)}
    ${row('Epic Client logo next to my name', 'For versions without the Epic Client menu, like 1.20.1, and for Forge. In the other versions, the Epic Logo mod (Right Shift) decides. If that mod is off, the logo is off here too.', tog('logoShown', s.logoShown !== false))}
    <div class="card" style="padding:16px;margin-top:12px">${SHARE_LIST}</div>`;
  if (sec === 'java') body = `
    ${row(`Default memory <span class="muted" id="memLbl">${s.memory} MB</span>`, `Your PC has ${Math.round((s.totalMem || 0) / 1024)} GB. ${s.fitMemory && s.fitMemory !== s.memory ? `4096 MB is too much for it, so Minecraft gets ${s.fitMemory} MB.` : '4096 MB suits most mod setups.'}`, `<input type="range" id="sMem" min="1024" max="${Math.max(4096, s.totalMem || 16384)}" step="256" value="${s.memory}" style="width:240px">`)}
    ${row('Extra Java arguments', '', `<input id="sJvm" value="${esc(s.jvmArgs)}" placeholder="-XX:+UseG1GC" style="width:260px">`)}
    ${row('Custom Java path', 'Leave empty and Epic Client downloads the right Java automatically.', `<input id="sJava" value="${esc(s.javaPath)}" placeholder="Automatic" style="width:260px">`)}`;
  if (sec === 'window') body = `
    ${row('Width', '', `<input id="sW" type="number" value="${s.width}" style="width:120px">`)}
    ${row('Height', '', `<input id="sH" type="number" value="${s.height}" style="width:120px">`)}`;
  if (sec === 'about') body = `
    <div class="card" style="padding:20px;display:flex;gap:16px;align-items:center"><img src="icon.png" style="width:72px;height:72px" alt="">
      <div><div style="font-family:var(--font-head);font-size:22px;font-weight:800">Epic Client ${esc(info.version)}</div>
      <div class="muted">Mods and packs from Modrinth. Not affiliated with Mojang or Microsoft.</div></div></div>
    ${row('Data folder', esc(info.dataDir), `<button class="btn sm" id="sData">${ic('folder')} Open</button>`)}`;

  $('#main').innerHTML = `<h1>Settings</h1><div class="settings">
    <nav class="set-nav">${SET_SECTIONS.map((x) => x.length === 1 ? `<div class="grp">${x[0]}</div>` : `<button data-sec="${x[0]}" class="${sec === x[0] ? 'active' : ''}">${ic(x[2])} ${x[1]}</button>`).join('')}</nav>
    <div class="set-body page-enter" id="setBody">${body}</div></div>`;

  for (const b of $$('[data-sec]')) b.onclick = () => { S.route.sec = b.dataset.sec; sfx.play('page'); pageSettings(); };
  for (const b of $$('[data-set]')) b.onclick = () => { const on = !b.classList.contains('on'); b.classList.toggle('on', on); sfx.play(on ? 'toggleOn' : 'toggleOff'); saveSetting({ [b.dataset.set]: on }); };
  if ($('#quietClose')) {
    const show = () => { const on = $('[data-set="quiet"]').classList.contains('on'); $('#quietClose').classList.toggle('hidden', !on); if (on) quietList(); };
    $('[data-set="quiet"]').addEventListener('click', show);
    if (s.quiet) quietList();
  }
  for (const b of $$('[data-theme-pick]')) b.onclick = async () => { await saveSetting({ theme: b.dataset.themePick }); pageSettings(); };
  for (const b of $$('[data-acc]')) b.onclick = async () => { await saveSetting({ accent: b.dataset.acc }); pageSettings(); };
  if ($('#accCustom')) $('#accCustom').onchange = async (e) => { await saveSetting({ accent: e.target.value }); pageSettings(); };
  for (const b of $$('[data-font-pick]')) b.onclick = async () => { await saveSetting({ font: b.dataset.fontPick }); pageSettings(); };
  for (const b of $$('[data-anim-pick]')) b.onclick = async () => { await saveSetting({ animations: b.dataset.animPick }); pageSettings(); };
  for (const b of $$('[data-try]')) b.onclick = () => { const was = S.settings.sounds; sfx.configure({ on: true }); sfx.play(b.dataset.try); sfx.configure({ on: was !== false }); };
  let t;
  const debounced = (patch) => { clearTimeout(t); t = setTimeout(() => saveSetting(patch), 350); };
  if ($('#vol')) $('#vol').oninput = (e) => { $('#volLbl').textContent = e.target.value + '%'; sfx.configure({ volume: e.target.value / 100 }); debounced({ volume: +e.target.value }); };
  if ($('#vol')) $('#vol').onchange = () => sfx.play('click');
  if ($('#sideRecent')) $('#sideRecent').onchange = async (e) => { await saveSetting({ sidebarRecent: +e.target.value }); renderSidebar(); };
  if ($('#onLaunch')) { $('#onLaunch').value = s.onLaunch || 'keep'; $('#onLaunch').onchange = (e) => saveSetting({ onLaunch: e.target.value }); }
  if ($('#chkUpd')) $('#chkUpd').onclick = async () => {
    const u = await api.call('update:check').catch(() => null);
    if (u && u.dev) toast('Updates only work in the installed app.', '');
    else if (u && u.state && u.state !== 'none') { S.update = u; renderRight(); toast(`Version ${u.version} found!`, 'ok'); }
    else toast("You're on the latest version.", 'ok');
  };
  if ($('#ghRel')) $('#ghRel').onclick = () => api.call('shell:openRelease', 'https://github.com/EpicLegendOP-1/EpicLauncher/releases');
  if ($('#sMem')) $('#sMem').oninput = (e) => { $('#memLbl').textContent = e.target.value + ' MB'; debounced({ memory: +e.target.value }); };
  for (const [id, key, num] of [['sJvm', 'jvmArgs'], ['sJava', 'javaPath'], ['sW', 'width', 1], ['sH', 'height', 1]]) {
    if ($('#' + id)) $('#' + id).oninput = (e) => debounced({ [key]: num ? (+e.target.value || (key === 'width' ? 854 : 480)) : e.target.value.trim() });
  }
  if ($('#sData')) $('#sData').onclick = () => call('shell:openData');
}

// ---------- skins ----------
function drawSkinFront(canvas, img, slim) {
  const c = canvas.getContext('2d');
  const S2 = 6;
  canvas.width = 16 * S2; canvas.height = 32 * S2;
  c.imageSmoothingEnabled = false;
  c.clearRect(0, 0, canvas.width, canvas.height);
  const legacy = img.height === 32;
  const aw = slim ? 3 : 4;
  const part = (sx, sy, w, h, dx, dy, flip) => {
    if (flip) { c.save(); c.translate((dx + w) * S2, dy * S2); c.scale(-1, 1); c.drawImage(img, sx, sy, w, h, 0, 0, w * S2, h * S2); c.restore(); }
    else c.drawImage(img, sx, sy, w, h, dx * S2, dy * S2, w * S2, h * S2);
  };
  const ax = 4 - aw;
  // base layer
  part(8, 8, 8, 8, 4, 0);                       // head
  part(20, 20, 8, 12, 4, 8);                    // body
  part(44, 20, aw, 12, ax, 8);                  // right arm (viewer left)
  if (legacy) part(44, 20, aw, 12, 12, 8, true); else part(36, 52, aw, 12, 12, 8); // left arm
  part(4, 20, 4, 12, 4, 20);                    // right leg
  if (legacy) part(4, 20, 4, 12, 8, 20, true); else part(20, 52, 4, 12, 8, 20); // left leg
  // overlays
  part(40, 8, 8, 8, 4, 0);
  if (!legacy) {
    part(20, 36, 8, 12, 4, 8); part(44, 36, aw, 12, ax, 8); part(52, 52, aw, 12, 12, 8);
    part(4, 36, 4, 12, 4, 20); part(4, 52, 4, 12, 8, 20);
  }
}
let thumbViewer = null, thumbFailed = false, thumbQueue = Promise.resolve(), thumbIdle = 0;
/** After the thumbnails that are still being drawn: taking the viewer from them would look like a PC without WebGL. */
function disposeThumbViewer() {
  clearTimeout(thumbIdle); thumbIdle = 0;
  if (thumbViewer) thumbQueue = thumbQueue.then(dropThumbViewer);
}
function dropThumbViewer() {
  if (!thumbViewer) return;
  try { thumbViewer.dispose(); } catch {}
  thumbViewer = null;
}
function skinThumb(data, slim, cape) {
  clearTimeout(thumbIdle);
  thumbQueue = thumbQueue.then(async () => {
    try {
      if (thumbFailed) throw new Error('no webgl');
      if (!thumbViewer) {
        thumbViewer = new skinview3d.SkinViewer({ width: 180, height: 240, preserveDrawingBuffer: true, renderPaused: true });
        thumbViewer.zoom = 0.82;
        thumbViewer.playerWrapper.rotation.y = 0.55;
        thumbViewer.playerObject.skin.leftArm.rotation.x = 0.25;
        thumbViewer.playerObject.skin.rightArm.rotation.x = -0.25;
      }
      await thumbViewer.loadSkin(data, { model: slim ? 'slim' : 'default' });
      if (cape) await thumbViewer.loadCape(cape); else thumbViewer.loadCape(null);
      thumbViewer.render();
      return thumbViewer.canvas.toDataURL('image/png');
    } catch (e) {
      thumbFailed = true;
      dropThumbViewer();
      // no WebGL: flat but correctly proportioned 2D front view
      const c = document.createElement('canvas');
      drawSkinFront(c, await loadImg(data), slim);
      return c.toDataURL('image/png');
    } finally {
      // Release the offscreen WebGL context once thumbnails finish so it does not hold GPU memory during gameplay.
      clearTimeout(thumbIdle);
      thumbIdle = setTimeout(disposeThumbViewer, 2000);
    }
  });
  return thumbQueue;
}
let CAPES = null;
async function epicCapes() {
  if (!CAPES) { try { CAPES = await (await fetch('capes/capes.json')).json(); } catch { CAPES = []; } }
  return CAPES;
}

/** Reads a .cape file (mod/tools/make_capes.py): { frames: [canvas of 40 x 64], ms }. */
const capeFiles = new Map();
function capeFile(id) {
  if (!capeFiles.has(id)) capeFiles.set(id, (async () => {
    const packed = (await fetch(`capes/${id}.cape`)).body.pipeThrough(new DecompressionStream('gzip'));
    const b = new Uint8Array(await new Response(packed).arrayBuffer());
    const w = 40, h = 64, frames = [];
    for (let f = 0; f < b[3]; f++) {
      const c = document.createElement('canvas'); c.width = w; c.height = h;
      const g = c.getContext('2d'), img = g.createImageData(w, h);
      for (let i = 0; i < w * h; i++) {
        const p = 6 + 3 * b[6 + 768 + f * w * h + i];
        img.data.set([b[p], b[p + 1], b[p + 2], 255], i * 4);
      }
      g.putImageData(img, 0, 0);
      frames.push(c);
    }
    return { frames, ms: b[4] << 8 | b[5] };
  })());
  return capeFiles.get(id);
}
/** Paints a frame the way Minecraft's cape model wants it: the outside, a darker inside, and the edges. */
function paintCape(c, face) {
  c.width = 256; c.height = 128;
  const g = c.getContext('2d');
  g.imageSmoothingEnabled = false;
  g.drawImage(face, 0, 0, 1, 64, 0, 4, 4, 64); g.drawImage(face, 39, 0, 1, 64, 44, 4, 4, 64);
  g.drawImage(face, 0, 0, 40, 1, 4, 0, 40, 4); g.drawImage(face, 0, 63, 40, 1, 44, 0, 40, 4);
  g.save(); g.translate(88, 4); g.scale(-1, 1); g.drawImage(face, 0, 0); g.restore();
  g.globalCompositeOperation = 'source-atop'; g.fillStyle = 'rgba(0,0,0,.38)'; g.fillRect(0, 0, 256, 128);
  g.globalCompositeOperation = 'source-over'; g.drawImage(face, 4, 4);
  return c;
}
let capeTimer = 0;
/** Moves the capes on the Skins page. worn: the one on the 3D player. It rests while the launcher isn't in front. */
function moveCapes(shown, worn) {
  clearInterval(capeTimer);
  const big = document.createElement('canvas'), last = new Map();
  let on = null;
  const step = () => {
    if (!['skins', 'shop'].includes(S.route.page) || !document.contains(shown[0] && shown[0].canvas)) return clearInterval(capeTimer);
    const now = Date.now();
    for (const s of shown) {
      if (!s.file) continue;
      const i = Math.floor(now / s.file.ms) % s.file.frames.length;
      if (last.get(s) !== i) { s.canvas.getContext('2d').drawImage(s.file.frames[i], 0, 0); last.set(s, i); }
      if (!skinViewer || s.id !== worn()) continue;
      const fresh = !on || !on.startsWith(s.id + ':') || skinViewer.capeCanvas.width !== big.width || !skinViewer.capeTexture;
      if (!fresh && on === s.id + ':' + i) continue;
      paintCape(big, s.file.frames[i]);
      if (fresh) skinViewer.loadCape(big);
      else { skinViewer.capeCanvas.getContext('2d').drawImage(big, 0, 0); skinViewer.capeTexture.needsUpdate = true; }
      on = s.id + ':' + i;
    }
    if (!worn()) on = null;
  };
  Promise.all(shown.map(async (s) => { s.file = await capeFile(s.id).catch(() => null); })).then(step);
  capeTimer = setInterval(() => { if (!away) step(); }, 45);
  return step;
}

async function toDataUrl(url) {
  const b = await (await fetch(url)).blob();
  return new Promise((res) => { const fr = new FileReader(); fr.onload = () => res(fr.result); fr.readAsDataURL(b); });
}
function loadImg(src) { return new Promise((res, rej) => { const i = new Image(); i.onload = () => res(i); i.onerror = rej; i.src = src; }); }

// ---------- Epyc and the shop ----------
/** state: what the server said last (src/main/shop.js). codes: the tasks started since the launcher opened. */
const E = { state: null, codes: {}, timer: 0, until: 0 };
const TASK_TEXT = {
  discord: ['users', 'Join the Epic Client Discord server', 'Open Discord'],
  sarhad: ['download', 'Download Sarhad Siege', 'Open the download page'],
};
const fmtEpyc = (n) => `${Number(n || 0).toLocaleString('en-US')} Epyc`;
/** The same prices as on the server, for when it never answered. */
const PRICES = { coderain: 150, magma: 150, blackhole: 150, storm: 150, epicflow: 100, nebula: 100, wildfire: 100, aurora: 100, ocean: 100, sakura: 100, snow: 100, synthwave: 100, koi: 100, city: 100, lavalamp: 100, fireworks: 100, moonsea: 100, waterfall: 100, volcano: 100, jellyfish: 100, autumn: 100, ufo: 100, circuit: 100, butterfly: 100, lighthouse: 100, torii: 100, meteor: 100, fireflies: 100, saturn: 100, equalizer: 100, desert: 100, hourglass: 100,
  dragon: 150, blade: 150, creeperboom: 150, pearl: 100, train: 100, candy: 100, windmill: 100, robotcore: 100, whale: 100, lantern: 100,
  arcane: 167, angel: 160, phoenix: 155, dragoneye: 150, rift: 145, prism: 140, frostfire: 135, soul: 130, plasma: 125, solar: 120, crystal: 115, portal: 112, spiral: 110, heart: 105, toxic: 100 };
const capePrice = (id) => (E.state ? E.state.prices[id] : PRICES[id]) || 0;
const RANK_NAMES = { elite: 'Elite', media: 'Media', epyc: 'Epyc', mod: 'Mod' };
const ownsCape = (id) => !capePrice(id) || !!(E.state && E.state.owned.includes(id));
async function shopDo(body) { E.state = await api.call('shop:do', body); return E.state; }

const emoteOf = (id) => Emotes.ALL.find((e) => e.id === id) || { id, name: id, rarity: 0 };
const capeOf = (id) => E.capes.find((c) => c.id === id) || { id, name: id, rarity: 0 };
const petOf = (id) => Pets.ALL.find((p) => p.id === id) || { id, name: id, rarity: 0 };
/** 2 legendary, 1 rare, 0 common. null for prizes that are no cape, emote or pet. */
const rarityOf = (p) => (p.pet ? petOf(p.pet).rarity : p.emote ? emoteOf(p.emote).rarity : p.cape ? capeOf(p.cape).rarity : null);
const crateName = (p) => p.nothing ? 'Nothing' : p.double ? 'Daily Epyc x2' : p.rank ? `${RANK_NAMES[p.rank] || p.rank} rank` : p.cape ? capeOf(p.cape).name : p.emote ? emoteOf(p.emote).name : p.pet ? petOf(p.pet).name : fmtEpyc(p.epyc);
const crateTile = (p, more = '') => `<div class="cr-tile ${p.rank ? `rank-${p.rank}` : p.nothing ? 'none' : p.emote || p.cape || p.pet ? `rar rar-${rarityOf(p)}` : ''}">${p.cape ? `<canvas width="40" height="64" data-cape-id="${p.cape}"></canvas>` : p.emote ? `<canvas class="em" width="150" height="160" data-emote-id="${p.emote}"></canvas>` : p.pet ? `<canvas class="em" width="150" height="160" data-pet-id="${p.pet}"></canvas>` : `<div class="cr-pic">${p.double ? '<span class="cr-x2">x2</span>' : ic(p.nothing ? 'x' : p.rank ? 'crown' : 'epyc')}</div>`}<b>${esc(crateName(p))}</b>${more}</div>`;
/** Moves the capes, the emotes and the pets that the Shop and an open crate show. */
function moveShop() {
  moveCapes($$('#shop canvas[data-cape-id], #modalRoot canvas[data-cape-id]').map((canvas) => ({ canvas, id: canvas.dataset.capeId })), () => null);
  moveEmotes();
}
const samePrize = (a, b) => ['rank', 'cape', 'emote', 'pet', 'double', 'nothing'].every((k) => a[k] === b[k]) && (!!(b.rank || b.cape || b.emote || b.pet || b.double) || a.epyc === b.epyc);
const wonText = (w) => (w.nothing ? 'nothing this time' : w.double && !w.again ? 'twice the daily Epyc, every day from now on' : w.again ? `${fmtEpyc(w.epyc)}, because you already have ${w.double ? 'twice the daily Epyc' : w.rank ? 'a rank' : w.emote || w.pet ? crateName(w) : `the ${crateName(w)} cape`}` : w.rank ? `the ${crateName(w)}` : w.cape ? `${crateName(w)}, a ${Emotes.RARITY[rarityOf(w)].toLowerCase()} cape` : w.emote ? `${crateName(w)}, a ${Emotes.RARITY[emoteOf(w.emote).rarity].toLowerCase()} emote` : w.pet ? `${crateName(w)}, a ${Emotes.RARITY[rarityOf(w)].toLowerCase()} pet` : fmtEpyc(w.epyc));
const CRATE_MS = { shake: 1100, open: 700, spin: 10000 };
const CRATE_KINDS = { daily: 'Daily Crate', basic: 'Basic Crate', friday: 'Friday Crate', emote: 'Emote Skin Crate', pet: 'Pet Crate' };
const crateOf = (s, kind) => (kind === 'daily' ? s.crate : s.crates && s.crates[kind]);
const RARITY_COLORS = ['#58e02e', '#2fc8ff', '#ff2b2b']; // the same as in the game (Emote.java)
const prizeColor = (w) => (w.nothing ? '#8b8799' : w.double ? '#2ee6c5' : w.rank ? { elite: '#ffb52e', epyc: '#a3ff12' }[w.rank] : w.cape || w.emote || w.pet ? RARITY_COLORS[rarityOf(w)] : 'var(--accent)');
/** Opens n crates (kind: one of CRATE_KINDS) at the same time: they shake, light comes out, and the prizes spin for 10 seconds.
 *  The server has decided before anything moves; the prizes only stop at what it said. */
async function openCrates(n, kind = 'daily') {
  const { won, ...state } = await api.call('shop:do', { op: 'crate', n, kind });
  const prizes = crateOf(state, kind).prizes, draw = () => { let r = Math.random() * 100; return prizes.find((p) => (r -= p.chance) < 0) || prizes[0]; };
  const STOP = 58;
  let still = matchMedia('(prefers-reduced-motion: reduce)').matches;
  const m = modal(`<h3>${won.length > 1 ? `${won.length} ${CRATE_KINDS[kind]}s` : CRATE_KINDS[kind]}</h3>
    <div class="cr-stage kind-${kind} ${won.length > 3 ? 'many' : ''}" style="--c:${Crates.LOOK[kind].c[1]}"><div class="cr-rays"></div><div class="cr-glow"></div><div class="cr-crates">${won.map((_, i) => Crates.art(kind, { id: `open${i}` })).join('')}</div>
      <div class="cr-reels">${won.map((w) => `<div class="cr-reel"><div class="cr-strip">${Array.from({ length: STOP + 6 }, (_, i) => crateTile(i === STOP ? prizes.find((p) => samePrize(p, w)) || w : draw())).join('')}</div></div>`).join('')}</div></div>
    <div class="cr-won"></div><div class="actions"><button class="btn" id="crSkip">Skip</button><button class="btn" data-close>Close</button></div>`, { wide: true });
  const el = (q) => $(q, m.el), stage = el('.cr-stage'), here = () => document.contains(m.el);
  // every step is an animation, so that Skip can end the one that runs and leave out the rest
  const move = (e, frames, ms, more = {}) => { const a = e.animate(frames, { duration: ms, fill: 'forwards', ...more }); if (still) a.finish(); return a.finished.catch(() => {}); };
  el('#crSkip').onclick = () => { still = true; for (const a of stage.getAnimations({ subtree: true })) if (a.effect.getTiming().iterations !== Infinity) a.finish(); };
  moveShop();
  const each = (q, f) => Promise.all($$(q, stage).map(f));
  const spark = (x, y, color, far) => {
    if (still) return;
    const s = document.createElement('i'), a = Math.random() * Math.PI * 2, d = far * (.35 + Math.random() * .65), size = 3 + Math.random() * 6;
    s.className = 'cr-spark';
    s.style.cssText = `left:${x}px;top:${y}px;width:${size}px;height:${size}px;background:${color}`;
    stage.append(s);
    move(s, [{ transform: 'none', opacity: 1 }, { transform: `translate(${Math.cos(a) * d}px,${Math.sin(a) * d - far * .3}px) rotate(200deg)`, opacity: 0 }], 700 + Math.random() * 900, { easing: 'cubic-bezier(.1,.7,.3,1)' }).then(() => s.remove());
  };
  const burst = (e, colors, count, far) => { const r = e.getBoundingClientRect(), b = stage.getBoundingClientRect(); for (let i = 0; i < count; i++) spark(r.left - b.left + r.width / 2, r.top - b.top + r.height / 2, colors[i % colors.length], far); };

  await each('.cr-crate', (c, i) => move(c, Array.from({ length: 23 }, (_, k) => ({ transform: `translateY(${k % 4 === 1 ? -k / 3 : 0}px) rotate(${(k % 2 ? 1 : -1) * k * .3 * (k < 22 ? 1 : 0)}deg)` })), CRATE_MS.shake, { delay: i * 60 }));
  if (here() && !still) {
    sfx.play('crate');
    stage.classList.add('lit');
    for (const c of $$('.cr-crate', stage)) burst(c, ['#fff', '#ffd08a', '#ff8a1f', '#c4b5fd', '#a3ff12'], 34, 210);
  }
  await Promise.all([
    each('.cr-lid', (l, i) => move(l, [{ transform: 'none', opacity: 1 }, { transform: `translate(${i % 2 ? -26 : 26}px,-74px) rotate(${i % 2 ? -38 : 38}deg)`, opacity: 0 }], CRATE_MS.open, { easing: 'cubic-bezier(.2,.8,.4,1)' })),
    move(el('.cr-glow'), [{ transform: 'scale(.1)', opacity: 0 }, { transform: 'scale(1.7)', opacity: 1, offset: .45 }, { transform: 'scale(1)', opacity: .55 }], CRATE_MS.open + 300),
  ]);
  stage.classList.add('lit', 'spin');
  // a quiet tick for every prize that passes the middle, slower and slower
  const first = el('.cr-strip');
  let passed = 0, ticked = 0;
  const tick = (t) => {
    if (!here() || stage.classList.contains('done')) return;
    const p = Math.floor(-new DOMMatrixReadOnly(getComputedStyle(first).transform).m41 / 114);
    if (p !== passed && t - ticked > 55 && !still) { sfx.play('tick'); ticked = t; }
    passed = p;
    requestAnimationFrame(tick);
  };
  requestAnimationFrame(tick);
  await each('.cr-strip', async (strip, i) => {
    const at = strip.children[STOP], x = at.offsetLeft + at.offsetWidth / 2 - strip.parentElement.clientWidth / 2;
    await move(strip, [{ transform: 'none' }, { transform: `translateX(${-x}px)` }], CRATE_MS.spin + i * 500, { easing: 'cubic-bezier(.14,.62,.22,1)' });
    strip.style.transform = `translateX(${-x}px)`;
    at.style.setProperty('--c', prizeColor(won[i]));
    at.classList.add('won');
    if (here()) burst(at, ['#fff', prizeColor(won[i])], 26, 150);
  });
  stage.classList.add('done');
  const best = won.find((w) => w.rank) || won.find((w) => w.double) || won.find((w) => w.cape || w.emote || w.pet) || won[0];
  stage.style.setProperty('--c', prizeColor(best));
  if (here()) el('#crSkip').remove();
  E.state = state;
  const cape = won.find((w) => w.cape && !w.again), pet = won.find((w) => w.pet && !w.again), rank = won.find((w) => w.rank && !w.again);
  const line = (w) => `You won ${wonText(w)}${w.nothing ? '.' : '!'}`;
  const count = {}; for (const w of won) count[line(w)] = (count[line(w)] || 0) + 1;
  const lines = Object.entries(count).map(([l, n]) => (n > 1 ? `${n} times: ${l}` : l)); // the same prize more than once is one line
  if (!here()) return toast(lines.join(' '), 'ok'); // closed before they stopped
  if (won.some((w) => !w.nothing)) sfx.play('success');
  $('.cr-won', m.el).innerHTML = `${lines.map((l) => `<b>${esc(l)}</b>`).join('')}${rank ? `<div>Others see your rank within a few minutes. You get ${state.crate.max} crates a day and ${fmtEpyc(state.daily ? state.daily.epyc : 0)} as your daily reward now.</div>` : ''}`;
  const price = crateOf(state, kind).price;
  if (price && state.balance >= price) {
    $('.actions', m.el).insertAdjacentHTML('beforeend', `<button class="btn" id="crMore">Open another for ${fmtEpyc(price)}</button>`);
    $('#crMore', m.el).onclick = () => { m.close(); openCrates(1, kind).catch((e) => toast(e.message, 'err')).finally(redrawShop); };
  }
  if (cape) {
    $('.actions', m.el).insertAdjacentHTML('beforeend', '<button class="btn primary" id="crWear">Wear the cape</button>');
    $('#crWear', m.el).onclick = async () => {
      try { await api.call('skins:wearEpicCape', cape.cape); E.worn = cape.cape; toast(`You wear the ${crateName(cape)} cape now!`, 'ok'); } catch (e) { toast(e.message, 'err'); }
      m.close(); drawShop();
    };
  }
  if (pet) {
    $('.actions', m.el).insertAdjacentHTML('beforeend', '<button class="btn primary" id="crPet">Take the pet with you</button>');
    $('#crPet', m.el).onclick = async () => { await takePet(pet.pet); m.close(); redrawShop(); };
  }
}
function redrawShop() { if (S.route.page === 'skins') return render(); if ($('#shop')) { $('#shop').dataset.shown = ''; drawShop(); } }
const chanceTiles = (c) => `<div class="cr-in">${c.prizes.map((p) => crateTile(p, `<span class="cr-ch">${p.chance}%</span>`)).join('')}</div>`;
/** What one crate can do right now: how many wait, its price, whether it can be opened, and a line about it. */
function crateInfo(s, kind) {
  const c = crateOf(s, kind), when = (t) => new Date(t).toLocaleString([], { weekday: 'short', hour: '2-digit', minute: '2-digit' });
  if (c.price) {
    const short = c.price - s.balance;
    return { c, can: short <= 0, left: 1, tag: `${ic('epyc')} ${c.price}`, button: 'Open Crate', why: short > 0 ? `You need ${fmtEpyc(short)} more.` : '', go: `Open for ${fmtEpyc(c.price)}`,
      text: kind === 'pet' ? 'Always a pet. Open as many as you like.' : kind === 'emote' ? 'Always an emote. Open as many as you like.' : 'Capes, Epyc, and a small chance of a rank.' };
  }
  const more = c.max > 1 ? `You get ${c.max} ${kind === 'daily' ? 'a day' : 'a week'} with your rank.` : kind === 'daily' ? `${s.perks.elite.crates} a day with Elite or Media, ${s.perks.epyc.crates} with Epyc.` : 'Everybody gets one every Friday.';
  return { c, can: c.left > 0, left: c.left, tag: c.left ? (c.left > 1 ? `${c.left} free` : 'Free') : 'Opened', button: c.left ? 'Open Crate' : `Next ${when(c.next)}`, why: c.left ? '' : `The next one comes ${when(c.next)}.`, go: 'Open', text: more };
}
/** A crate in the shop. Its chances stay hidden until somebody asks for them. */
function crateCard(s, kind) {
  const i = crateInfo(s, kind), on = E.chances === kind, free = !i.c.price;
  return `<div class="card cr-card kind-${kind} ${i.can || !free ? '' : 'gone'}" style="--k:${Crates.LOOK[kind].c[1]};--kl:${Crates.LOOK[kind].glow}">
    <span class="cr-tag ${free && i.can ? 'free' : ''}">${i.tag}</span><div class="cr-show">${Crates.art(kind)}</div>
    <b class="cr-name">${CRATE_KINDS[kind]}</b><div class="muted small cr-text">${i.text}</div>
    <button class="btn primary cr-open" data-crate="${kind}" ${free && !i.can ? 'disabled' : ''}>${i.button}</button>
    <button class="cr-toggle" data-chances="${kind}" aria-expanded="${on}">${ic('chevron')} ${on ? 'Hide chances' : 'Show chances'}</button></div>`;
}
const againText = (a, kind) => kind === 'pet' ? `Already have the pet? You get ${fmtEpyc(a.pet)} instead.`
  : kind === 'emote' ? `Already have the emote? You get ${fmtEpyc(a.emote)} instead.`
  : `Already have the cape? You get ${fmtEpyc(a.cape)} instead. Already have a rank? You get ${fmtEpyc(a.elite)} instead of Elite, and ${fmtEpyc(a.epyc)} instead of Epyc.${kind === 'friday' ? ` Already have Daily Epyc x2? You get ${fmtEpyc(a.double)}.` : ''} With Elite or Media you can still win the Epyc rank.`;
/** "Open Crate" asks first: look at the chances, or open it. */
function crateModal(kind) {
  const s = E.state, i = crateInfo(s, kind);
  const m = modal(`<div class="cr-ask kind-${kind}" style="--k:${Crates.LOOK[kind].c[1]};--kl:${Crates.LOOK[kind].glow}"><button class="iconbtn cr-x" data-close title="Close">${ic('x')}</button>
      <div class="cr-show">${Crates.art(kind, { id: 'ask' })}</div><b class="cr-name">${CRATE_KINDS[kind]}</b><div class="muted">${i.why || (i.c.price ? `You have ${fmtEpyc(s.balance)}.` : i.left > 1 ? `${i.left} to open. They cost nothing.` : 'It costs nothing.')}</div>
      <div class="cr-two"><button class="btn" id="crSee">See chances</button>${i.left > 1 ? '<button class="btn" data-open="1">Open one</button>' : ''}<button class="btn primary" data-open="${i.left}" ${i.can ? '' : 'disabled'}>${i.left > 1 ? `Open all ${i.left}` : i.go}</button></div>
      <div id="crSeen" class="hidden">${chanceTiles(i.c)}<div class="muted small cr-note">${againText(i.c.again, kind)}</div></div></div>`, { wide: true });
  $('#crSee', m.el).onclick = (e) => { const off = $('#crSeen', m.el).classList.toggle('hidden'); e.currentTarget.textContent = off ? 'See chances' : 'Hide chances'; if (!off) moveShop(); };
  for (const b of $$('[data-open]', m.el)) b.onclick = () => { m.close(); openCrates(+b.dataset.open, kind).catch((e) => toast(e.message, 'err')).finally(redrawShop); };
}
/** An emote in the Shop and on the Skins & Cosmetics page. */
const emoteCard = (s, e) => { const own = s.emotes.owned.includes(e.id); return `<div class="card sh-cape sh-emote rar rar-${e.rarity}"><canvas width="220" height="224" data-emote-id="${e.id}"></canvas><b>${esc(e.name)}</b>
      <button class="btn sm ${own ? '' : 'primary'}" data-emote="${e.id}" ${own ? 'disabled' : ''}>${own ? 'Yours' : `${ic('epyc')} ${s.emotes.prices[e.id]}`}</button></div>`; };
const emoteShelf = (s) => [2, 1, 0].map((r) => `<div class="rar-h rar-${r}"><b>${Emotes.RARITY[r]}</b><span class="muted small">${Emotes.ALL.filter((e) => e.rarity === r && s.emotes.owned.includes(e.id)).length} of ${Emotes.ALL.filter((e) => e.rarity === r).length} yours</span></div>
    <div class="sh-capes">${Emotes.ALL.filter((e) => e.rarity === r && s.emotes.prices[e.id]).sort((a, b) => s.emotes.prices[b.id] - s.emotes.prices[a.id]).map((e) => emoteCard(s, e)).join('')}</div>`).join('');
const emoteCrateLine = (s) => `<div class="card em-crate" style="--k:${Crates.LOOK.emote.c[1]}">${Crates.art('emote', { id: 'line' })}<div class="sh-t"><b>Emote Skin Crate</b><div class="muted small">Always an emote, also the legendary ones, for ${fmtEpyc(s.crates.emote.price)}.</div></div><button class="btn primary" data-crate="emote">Open Crate</button></div>`;
/** A pet in the Shop and on the Skins & Cosmetics page. */
const petCard = (s, p) => { const own = s.pets.owned.includes(p.id), on = own && E.pet === p.id; return `<div class="card sh-cape sh-emote rar rar-${p.rarity} ${on ? 'on' : ''}"><canvas width="220" height="224" data-pet-id="${p.id}"></canvas><b>${esc(p.name)}</b>
      <button class="btn sm ${own ? '' : 'primary'}" data-pet="${p.id}">${on ? 'Turn off' : own ? 'Take with you' : `${ic('epyc')} ${s.pets.prices[p.id]}`}</button></div>`; };
const petShelf = (s) => [2, 1, 0].map((r) => { const all = Pets.ALL.filter((p) => p.rarity === r && s.pets.prices[p.id]); return `<div class="rar-h rar-${r}"><b>${Emotes.RARITY[r]}</b><span class="muted small">${all.filter((p) => s.pets.owned.includes(p.id)).length} of ${all.length} yours</span></div>
    <div class="sh-capes">${all.map((p) => petCard(s, p)).join('')}</div>`; }).join('');
const petText = (s) => `${E.pet && s.pets.owned.includes(E.pet) ? `<b>${esc(petOf(E.pet).name)} is with you.</b> ` : ''}Your pet follows you in every world and every fight until you pick another one or turn it off. It only looks good: it doesn't attack, and nobody can hit it. Other Epic Client players see it too.`;
const petCrateLine = (s) => `<div class="card em-crate" style="--k:${Crates.LOOK.pet.c[1]}">${Crates.art('pet', { id: 'pline' })}<div class="sh-t"><b>Pet Crate</b><div class="muted small">Always a pet, also the legendary ones, for ${fmtEpyc(s.crates.pet.price)}.</div></div><button class="btn primary" data-crate="pet">Open Crate</button></div>`;
/** Lets this pet follow the player, or none (null). */
async function takePet(id) {
  try { await api.call('skins:takePet', id); E.pet = id; toast(id ? `${petOf(id).name} follows you now!` : 'No pet follows you now.', 'ok'); } catch (e) { toast(e.message, 'err'); }
}
/** Makes the buttons of emotes, pets and crates in this box work. then: after something was bought. */
function emoteButtons(box, then) {
  for (const b of $$('[data-emote]', box)) { const e = emoteOf(b.dataset.emote); b.onclick = () => buyModal(`emote:${e.id}`, e.name, E.state.emotes.prices[e.id], then); }
  for (const b of $$('[data-pet]', box)) {
    const p = petOf(b.dataset.pet);
    b.onclick = () => (E.state.pets.owned.includes(p.id) ? takePet(E.pet === p.id ? null : p.id).then(then) : buyModal(`pet:${p.id}`, p.name, E.state.pets.prices[p.id], then));
  }
  for (const b of $$('[data-crate]', box)) b.onclick = () => crateModal(b.dataset.crate);
}
/** What each rank brings, side by side. Ranks can't be bought. */
function rankTable(s) {
  const perks = { ...s.perks, media: s.media || { times: 2.5, crates: 2 }, mod: s.mod || {} }, of = (id) => perks[id] || { times: 1, crates: 1 }, base = (s.daily && s.daily.base) || 10;
  const has = (id) => s.ranks.mine.some((r) => r.id === id), IDS = ['', 'elite', 'media', 'epyc', ...(has('mod') && s.mod ? ['mod'] : [])], row = (name, f) => `<tr><td>${name}</td>${IDS.map((id) => `<td>${f(id, of(id))}</td>`).join('')}</tr>`;
  const get = (id) => !id ? '' : has(id) ? '<span class="chip">Yours</span>' : id === 'media' ? '<button class="btn sm primary" id="rkMedia">How to get it</button>' : '<span class="muted small">Win it in a crate</span>';
  return `<div class="card rk-box"><table class="rk-t"><thead><tr><th></th>${IDS.map((id) => `<th>${id ? `<span class="rk rank-${id}">${RANK_NAMES[id]}</span>` : '<span class="muted">No rank</span>'}</th>`).join('')}</tr></thead><tbody>
      ${row('Daily reward', (id, p) => fmtEpyc(base * p.times))}
      ${row('Daily Crates', (id, p) => p.crates)}
      ${row('Open all Daily Crates at once', (id, p) => (p.crates > 1 ? ic('check') : '–'))}
      ${row('Your name in Minecraft', (id) => ({ '': 'Plain', elite: 'Gold, with the rank', media: 'Red, with the rank', epyc: 'Lime, with a rank that glows', mod: 'In its color, with the rank' }[id]))}
      ${row('Place in the Tab list', (id) => ({ '': 'After all ranks', elite: 'After Media', media: 'After Epyc', epyc: 'After Mod', mod: 'After the Owner' }[id]))}
      ${row('Friday Crates a week', (id, p) => p.fridays || 1)}
      ${has('mod') && s.mod ? row('Prices', (id, p) => (p.pays ? 'Half' : 'Full')) : ''}
      ${row('', get)}</tbody></table>
    ${s.ranks.mine.length > 1 ? `<div class="rk-show"><span>Others see you as</span>${s.ranks.mine.map((r) => `<button class="btn sm ${r.id === s.ranks.shown ? 'on' : ''}" data-show="${esc(r.id)}" style="color:${esc(r.color)}" ${r.id === s.ranks.shown ? 'disabled' : ''}>${esc(r.name)}</button>`).join('')}<span class="muted small">You keep everything your highest rank brings.</span></div>` : ''}</div>`;
}
function mediaModal() {
  const m = modal(`<h3><span>Get the <span class="rk rank-media">Media</span> rank</span></h3>
    <ol class="md-steps"><li>Make a video about Epic Client and publish it.</li><li>Wait until it has enough views: <b>5,000 for a Short</b>, or <b>250 for a long video</b>.</li>
      <li>Open a ticket in our Discord server with <b>Get the Media rank</b> and add the link to your video. A Mod or the owner checks it and gives you the rank.</li></ol>
    <div class="actions"><button class="btn" data-close>Close</button><button class="btn primary" id="mdGo">${ic('users')} Open Discord</button></div>`);
  $('#mdGo', m.el).onclick = async (e) => { const b = e.currentTarget; b.disabled = true; try { await shopDo({ op: 'media' }); m.close(); } catch (x) { toast(x.message, 'err'); b.disabled = false; } };
}

async function buyModal(item, name, price, then) {
  if (!E.state) { try { await shopDo({ op: 'state' }); } catch (e) { return toast(e.message, 'err'); } }
  const have = E.state.balance, short = price - have;
  if (short > 0) {
    const m = modal(`<h3>${esc(name)}</h3><div>This costs <b>${fmtEpyc(price)}</b>. You have ${fmtEpyc(have)}, so you need ${fmtEpyc(short)} more.</div>
      <div class="actions"><button class="btn" data-close>Close</button>${S.route.page === 'shop' ? '' : `<button class="btn primary" id="buyGo">${ic('epyc')} Earn Epyc</button>`}</div>`);
    if ($('#buyGo', m.el)) $('#buyGo', m.el).onclick = () => { m.close(); go({ page: 'shop' }); };
    return;
  }
  const m = modal(`<h3>Buy ${esc(name)}?</h3><div>It costs <b>${fmtEpyc(price)}</b>. You have ${fmtEpyc(have)} and keep ${fmtEpyc(have - price)}.</div>
    <div class="actions"><button class="btn" data-close>Cancel</button><button class="btn primary" id="buyOk">${ic('epyc')} Buy</button></div>`);
  $('#buyOk', m.el).onclick = async () => {
    $('#buyOk', m.el).disabled = true;
    try {
      await shopDo({ op: 'buy', item });
      const emote = item.startsWith('emote:'), pet = item.startsWith('pet:') && item.slice(4);
      if (pet) { await api.call('skins:takePet', pet); E.pet = pet; } else if (!emote) await api.call('skins:wearEpicCape', item);
      toast(emote ? `${name} is yours! Press B in Minecraft to use it.` : pet ? `${name} is yours, and it follows you now!` : `The ${name} cape is yours, and you wear it now!`, 'ok');
    } catch (e) { toast(e.message, 'err'); }
    m.close();
    then();
  };
}

let emoteTimer = 0;
let emoteEyes = null;
/** Moves the figures of the emotes and the pets that are on the screen. Like the capes, they rest while the launcher isn't in front. */
function moveEmotes() {
  clearInterval(emoteTimer);
  if (emoteEyes) emoteEyes.disconnect();
  const all = $$('#main :is([data-emote-id], [data-pet-id]), #modalRoot :is([data-emote-id], [data-pet-id])'), seen = new Set();
  const draw = (canvas) => canvas.dataset.petId ? petOf(canvas.dataset.petId).parts && Pets.show(canvas, petOf(canvas.dataset.petId), performance.now() / 1000) : Emotes.draw(canvas, emoteOf(canvas.dataset.emoteId), performance.now() / 1000);
  for (const c of all) draw(c);
  if (!all.length || matchMedia('(prefers-reduced-motion: reduce)').matches) return;
  emoteEyes = new IntersectionObserver((list) => { for (const e of list) seen[e.isIntersecting ? 'add' : 'delete'](e.target); });
  for (const c of all) emoteEyes.observe(c);
  emoteTimer = setInterval(() => {
    if (!all.some((c) => c.isConnected)) { emoteEyes.disconnect(); return clearInterval(emoteTimer); }
    if (!away) for (const c of seen) draw(c);
  }, 45);
}

async function knowPets() {
  await Pets.load().catch(() => {});
  E.pet = await api.call('skins:pet').catch(() => null);
}
async function pageShop() {
  const main = $('#main');
  if (!(S.settings.activityNotice >= NOTICE)) {
    main.innerHTML = `<div><h1>Shop</h1><div class="card" style="padding:20px">Read what Epic Client shares first.<div style="margin-top:12px"><button class="btn primary" id="shNotice">Show the notice</button></div></div></div>`;
    $('#shNotice').onclick = () => privacyNotice(() => setTimeout(render, 300));
    return;
  }
  if (!E.state) E.state = await api.call('shop:last').catch(() => null);
  E.capes = await epicCapes();
  E.worn = await api.call('skins:epicCape').catch(() => null);
  await knowPets();
  if (S.route.page !== 'shop') return;
  main.innerHTML = '<div class="shop" id="shop"></div>';
  drawShop();
  refreshShop();
}
async function refreshShop() {
  const before = E.state ? E.state.balance : null;
  try { await shopDo({ op: 'state' }); E.problem = null; } catch (e) { E.problem = e.message; }
  for (const t of Object.keys(E.codes)) if (E.state && E.state.tasks[t].done) {
    delete E.codes[t];
    if (before != null && E.state.balance > before) toast(`You got ${fmtEpyc(E.state.balance - before)}!`, 'ok');
  }
  if (S.route.page === 'shop') drawShop();
}
/** While a task is open in the browser, looks every 5 seconds whether it is done, for at most 10 minutes. */
function watchTasks() {
  E.until = Date.now() + 600000;
  clearInterval(E.timer);
  E.timer = setInterval(() => {
    if (Date.now() > E.until || !Object.keys(E.codes).length) return clearInterval(E.timer);
    if (S.route.page === 'shop') refreshShop();
  }, 5000);
}
function drawShop() {
  const box = $('#shop'), s = E.state;
  if (!box) return;
  // the same picture again would only make the capes flicker
  const now = JSON.stringify([s, E.codes, E.problem, E.worn, E.pet, E.tab, E.chances]);
  if (box.dataset.shown === now) return;
  box.dataset.shown = now;
  if (!s) {
    box.innerHTML = `<h1>Shop</h1><div class="card" style="padding:20px">${E.problem ? `${esc(E.problem)}<div style="margin-top:12px"><button class="btn primary" id="shAgain">${ic('refresh')} Try again</button></div>` : 'Loading…'}</div>`;
    if (E.problem) $('#shAgain').onclick = () => { E.problem = null; drawShop(); refreshShop(); };
    return;
  }
  const task = ([id, t]) => {
    const [icon, title, open] = TASK_TEXT[id] || ['epyc', id, 'Start'], code = E.codes[id];
    return `<div class="card sh-task ${t.done ? 'done' : ''}">${ic(t.done ? 'check' : icon)}<div class="sh-t"><b>${title}</b>
      ${t.done ? '<div class="muted small">Done</div>' : !code ? '' : id === 'discord'
        ? `<div class="small">Join, type <kbd>/epyc</kbd> in any channel, and paste this code: <b class="sh-code">${esc(code)}</b> <button class="btn sm" data-copy="${esc(code)}">${ic('copy')} Copy</button></div>`
        : '<div class="small">Press a download button on the page that opened in your browser.</div>'}</div>
      <span class="sh-n">+${t.epyc}</span>${t.done ? '' : `<button class="btn ${code ? '' : 'primary'}" data-task="${id}">${code ? 'Open again' : open}</button>`}</div>`;
  };
  const d = s.daily, priced = E.capes.filter((c) => s.prices[c.id]);
  const cape = (c) => { const own = ownsCape(c.id), on = own && E.worn === c.id; return `<div class="card sh-cape rar rar-${c.rarity}"><canvas width="40" height="64" data-cape-id="${c.id}"></canvas><b>${esc(c.name)}</b>
    <button class="btn sm ${own ? '' : 'primary'}" data-buy="${c.id}" ${on ? 'disabled' : ''}>${on ? 'Wearing' : own ? 'Wear' : `${ic('epyc')} ${s.prices[c.id]}`}</button></div>`; };
  const when = (t) => new Date(t).toLocaleString([], { weekday: 'short', hour: '2-digit', minute: '2-digit' });
  const TABS = { crates: ['sparkles', 'Crates'], ...(s.pets ? { pets: ['paw', 'Pets'] } : {}), emotes: ['users', 'Emotes'], capes: ['shirt', 'Capes'], ranks: ['crown', 'Ranks'], earn: ['epyc', 'Earn Epyc'] };
  const tab = TABS[E.tab] ? E.tab : 'crates', kinds = Object.keys(CRATE_KINDS).filter((k) => crateOf(s, k)), open = kinds.includes(E.chances) ? E.chances : null;
  const daily = d ? `<div class="card sh-task sh-daily ${d.ready ? 'ready' : 'done'}">${ic(d.ready ? 'epyc' : 'check')}<div class="sh-t"><b>Daily reward</b><div class="muted small">${d.ready ? 'Ready to collect' : `Next one ${when(d.next)}`}</div></div>
        <span class="sh-n">+${d.epyc}</span>${d.ready ? '<button class="btn primary" id="shDaily">Get it</button>' : ''}</div>` : '';
  const body = {
    crates: () => `<div class="cr-grid">${kinds.map((k) => crateCard(s, k)).join('')}</div>
      ${open ? `<div class="card cr-chances" style="--k:${Crates.LOOK[open].c[1]}"><h3>${CRATE_KINDS[open]}: chances</h3>${chanceTiles(crateOf(s, open))}<div class="muted small cr-note">${againText(crateOf(s, open).again, open)}</div></div>` : ''}`,
    pets: () => `<div class="muted small sh-sub">${petText(s)}</div>${s.crates && s.crates.pet ? petCrateLine(s) : ''}${petShelf(s)}`,
    emotes: () => `<div class="muted small sh-sub">Press B in Minecraft and pick one on the wheel. You choose its 8 emotes in the game: Right Shift, Cosmetics, Emotes. Other Epic Client players see it too.</div>${s.crates && s.crates.emote ? emoteCrateLine(s) : ''}${emoteShelf(s)}`,
    capes: () => `<div class="muted small sh-sub">You see your cape in Minecraft when you press F5. Other Epic Client players see it too.</div>
      ${[2, 1, 0].map((r) => { const all = priced.filter((c) => c.rarity === r).sort((a, b) => s.prices[b.id] - s.prices[a.id]); return `<div class="rar-h rar-${r}"><b>${Emotes.RARITY[r]}</b><span class="muted small">${all.filter((c) => ownsCape(c.id)).length} of ${all.length} yours</span></div><div class="sh-capes">${all.map(cape).join('')}</div>`; }).join('')}`,
    ranks: () => (s.ranks ? rankTable(s) : ''),
    earn: () => `<div class="sh-tasks">${Object.entries(s.tasks).map(task).join('')}${d && !d.ready ? daily : ''}</div><div class="muted small sh-sub" style="margin-top:12px">Crates can bring Epyc too. Every task pays once.</div>`,
  };
  const at = $('#main').scrollTop;
  box.innerHTML = `<div class="sh-head"><div><h1>Shop</h1><div class="muted">${s.ranks && s.mod && s.ranks.mine.some((r) => r.id === 'mod') ? 'As a Mod you pay half price for everything.' : 'Earn Epyc, and spend it on crates, pets, emotes and capes.'}</div></div>
      <div class="card sh-bal">${ic('epyc')}<div><div class="muted small">You have</div><b>${fmtEpyc(s.balance)}</b></div></div></div>
    ${E.problem ? `<div class="card tipbox">${esc(E.problem)}</div>` : ''}${d && d.ready ? daily : ''}
    <div class="tabs sh-tabs">${Object.entries(TABS).map(([k, [i, n]]) => `<button data-tab="${k}" class="${k === tab ? 'active' : ''}">${ic(i)} ${n}</button>`).join('')}</div>
    <div class="sh-body">${body[tab]()}</div>`;
  $('#main').scrollTop = at;
  moveShop();
  for (const b of $$('[data-tab]', box)) b.onclick = () => { E.tab = b.dataset.tab; drawShop(); };
  for (const b of $$('[data-chances]', box)) b.onclick = () => { E.chances = E.chances === b.dataset.chances ? null : b.dataset.chances; drawShop(); if (E.chances) $('.cr-chances', box).scrollIntoView({ block: 'nearest', behavior: 'smooth' }); };
  emoteButtons(box, drawShop);
  const busy = (b, f) => async () => { b.disabled = true; try { await f(); } catch (e) { toast(e.message, 'err'); } box.dataset.shown = ''; drawShop(); };
  for (const b of $$('[data-task]', box)) b.onclick = busy(b, async () => {
    const r = await shopDo({ op: 'task', task: b.dataset.task });
    E.codes[b.dataset.task] = r.code;
    watchTasks();
  });
  for (const b of $$('[data-copy]', box)) b.onclick = () => { navigator.clipboard.writeText(b.dataset.copy); toast('Copied', 'ok'); };
  if ($('#shDaily')) $('#shDaily').onclick = busy($('#shDaily'), async () => { const n = s.daily.epyc; await shopDo({ op: 'daily' }); toast(`You got ${fmtEpyc(n)}!`, 'ok'); });
  if ($('#rkMedia')) $('#rkMedia').onclick = mediaModal;
  for (const b of $$('[data-show]', box)) b.onclick = busy(b, async () => { await shopDo({ op: 'show', rank: b.dataset.show }); toast('Changed. Others see it within a few minutes.', 'ok'); });
  for (const b of $$('[data-buy]', box)) b.onclick = async () => {
    const c = E.capes.find((x) => x.id === b.dataset.buy);
    const again = async () => { E.worn = await api.call('skins:epicCape').catch(() => null); drawShop(); };
    if (!ownsCape(c.id)) return buyModal(c.id, c.name, s.prices[c.id], again);
    try { await api.call('skins:wearEpicCape', c.id); toast(`You wear the ${c.name} cape now!`, 'ok'); } catch (e) { toast(e.message, 'err'); }
    again();
  };
}
window.addEventListener('focus', () => { if (S.route.page === 'shop' && Object.keys(E.codes).length) refreshShop(); });

let skinViewer = null;
async function pageSkins() {
  const acct = S.accounts.accounts.find((x) => x.id === S.accounts.selected);
  const saved = await api.call('skins:list').catch(() => []);
  const st = S.skinState || (S.skinState = { sel: null, anim: 'idle', rotate: true });
  $('#main').innerHTML = `
    <div class="row" style="margin-bottom:14px"><h1 style="margin:0;flex:1">Skins &amp; Cosmetics</h1>
      <div class="tabs sk-jump"><button data-jump="#skCurrent">${ic('shirt')} Skins</button><button data-jump="#epicCapes">${ic('sparkles')} Capes</button><button data-jump="#skEmotes">${ic('users')} Emotes</button><button data-jump="#skPets">${ic('paw')} Pets</button></div>
      <button class="btn primary" id="addSkin">${ic('plus')} Add skin</button></div>
    <div class="skins">
      <div class="card skin-stage">
        <div class="nametag">${esc(acct ? acct.name : 'Steve')}</div>
        <canvas id="skin3d"></canvas>
        <div class="tabs" id="skAnim">${[['idle', 'Idle'], ['walk', 'Walk'], ['run', 'Run'], ['fly', 'Fly']].map(([k, n]) => `<button data-an="${k}" class="${st.anim === k ? 'active' : ''}">${n}</button>`).join('')}</div>
        <div class="row small muted">${ic('refresh')} Drag to rotate · scroll to zoom</div>
        <div id="skActions" class="row" style="flex-wrap:wrap;justify-content:center"></div>
      </div>
      <div>
        <div id="skCurrent"></div>
        <div class="sec-title">${ic('chevron')} Saved skins <span class="muted small">(${saved.length})</span></div>
        ${saved.length ? `<div class="skin-grid" id="savedGrid">${saved.map((x, i) => `<div class="card skin-card ${st.sel === x.id ? 'sel' : ''}" data-sk="${i}">
          <img class="prev" data-prev="${i}" alt=""><div class="n">${esc(x.name)}</div><span class="chip">${x.variant === 'slim' ? 'Slim arms' : 'Wide arms'}</span></div>`).join('')}</div>`
          : `<div class="empty card">${ic('shirt')}<div style="font-weight:700;color:var(--text);font-size:16px">No saved skins yet</div>
             <div>Click <b>Add skin</b> or drop a 64x64 skin PNG here.</div></div>`}
        <div id="defSkins"></div>
        <div id="skCapes"></div>
        <div id="epicCapes"></div>
        <div id="skEmotes"></div>
        <div id="skPets"></div>
      </div>
    </div>`;

  for (const b of $$('[data-jump]')) b.onclick = () => $(b.dataset.jump).scrollIntoView({ block: 'start', behavior: 'smooth' });

  // 3D viewer
  try {
    if (skinViewer) { skinViewer.dispose(); skinViewer = null; }
    skinViewer = new skinview3d.SkinViewer({ canvas: $('#skin3d'), width: 260, height: 380 });
    skinViewer.zoom = 0.85;
    skinViewer.autoRotate = st.rotate;
    skinViewer.autoRotateSpeed = 0.6;
    skinViewer.controls.enableZoom = true;
    setAnim(st.anim);
    updateRest();
  } catch (e) {
    console.warn('3D viewer failed, using 2D preview', e);
    skinViewer = null;
    const c = $('#skin3d'); c.style.width = '160px'; c.style.height = '320px'; c.style.imageRendering = 'pixelated'; c.dataset.flat = '1';
    $('#skAnim').classList.add('hidden');
  }
  function setAnim(a) {
    if (!skinViewer) return;
    st.anim = a;
    skinViewer.animation = a === 'walk' ? new skinview3d.WalkingAnimation() : a === 'run' ? new skinview3d.RunningAnimation() : a === 'fly' ? new skinview3d.FlyingAnimation() : new skinview3d.IdleAnimation();
  }
  for (const b of $$('[data-an]')) b.onclick = () => { setAnim(b.dataset.an); $$('[data-an]').forEach((x) => x.classList.toggle('active', x === b)); };

  // previews
  saved.forEach(async (x, i) => { try { const u = await skinThumb(x.data, x.variant === 'slim'); const im = $(`[data-prev="${i}"]`); if (im) im.src = u; } catch {} });

  let profile = null;
  function showSkin(data, variant) {
    if (skinViewer && data) skinViewer.loadSkin(data, { model: variant === 'slim' ? 'slim' : 'default' }).catch(() => {});
    else if (data && $('#skin3d') && $('#skin3d').dataset.flat) loadImg(data).then((im) => drawSkinFront($('#skin3d'), im, variant === 'slim')).catch(() => {});
  }
  function actions() {
    const x = saved.find((k) => k.id === st.sel);
    const a = $('#skActions');
    if (!x) { a.innerHTML = profile ? `<button class="btn sm" id="skReset">${ic('refresh')} Reset to default skin</button>` : ''; if ($('#skReset')) $('#skReset').onclick = resetSkin; return; }
    a.innerHTML = `<button class="btn sm play" id="skUse">${ic('check')} Use this skin</button>
      <button class="btn sm" id="skVar">${x.variant === 'slim' ? 'Make wide' : 'Make slim'}</button>
      <button class="btn sm" id="skRen">${ic('tag')} Rename</button>
      <button class="iconbtn" id="skDel" title="Delete">${ic('trash')}</button>`;
    $('#skUse').onclick = async () => {
      $('#skUse').disabled = true; $('#skUse').innerHTML = `${ic('refresh')} Applying…`;
      try { await api.call('skins:apply', x.id); toast(`Skin changed to ${x.name}! Rejoin worlds to see it.`, 'ok'); loadProfile(); }
      catch (e) { toast(e.message, 'err'); }
      actions();
    };
    $('#skVar').onclick = async () => { await call('skins:update', x.id, { variant: x.variant === 'slim' ? 'classic' : 'slim' }); pageSkins(); };
    $('#skRen').onclick = () => {
      const m = modal(`<h3>Rename skin</h3><div class="form"><input id="rn" value="${esc(x.name)}" maxlength="40"></div>
        <div class="actions"><button class="btn" data-close>Cancel</button><button class="btn primary" id="rnOk">Save</button></div>`);
      $('#rnOk', m.el).onclick = async () => { await call('skins:update', x.id, { name: $('#rn', m.el).value.trim() || x.name }); m.close(); pageSkins(); };
    };
    $('#skDel').onclick = async () => { if (await confirmBox(`Delete the saved skin "${x.name}"?`)) { st.sel = null; await call('skins:remove', x.id); pageSkins(); } };
  }
  async function resetSkin() {
    if (!(await confirmBox('Reset your Minecraft skin to the default (Steve or Alex)?', 'Reset'))) return;
    try { await api.call('skins:reset'); toast('Skin reset to default', 'ok'); loadProfile(); } catch (e) { toast(e.message, 'err'); }
  }
  for (const el of $$('[data-sk]')) el.onclick = () => {
    const x = saved[+el.dataset.sk];
    st.sel = st.sel === x.id ? null : x.id;
    $$('[data-sk]').forEach((k) => k.classList.toggle('sel', saved[+k.dataset.sk].id === st.sel));
    if (st.sel) showSkin(x.data, x.variant); else if (profile && profile.skin) showSkin(profile.skin.data, profile.skin.variant);
    actions();
  };
  $('#addSkin').onclick = () => addSkinModal();

  async function loadProfile() {
    if (!acct || acct.type !== 'msa') {
      $('#skCurrent').innerHTML = `<div class="card tipbox">${acct ? 'This is a local account.' : 'No account yet.'} You can preview skins here, but changing your real Minecraft skin needs a Microsoft account. Pick one at the top right.</div>`;
      return;
    }
    $('#skCurrent').innerHTML = `<div class="muted">Loading your current skin…</div>`;
    try {
      profile = await api.call('skins:profile');
      $('#skCurrent').innerHTML = `<div class="sec-title" style="margin-top:0">${ic('user')} Current skin <span class="muted small">on ${esc(profile.name)}</span></div>
        <div class="row"><div class="card skin-card" id="curCard" style="width:170px"><img class="prev" id="curPrev" alt=""><div class="n">Active now</div>
        <span class="chip">${profile.skin && profile.skin.variant === 'slim' ? 'Slim arms' : 'Wide arms'}</span><span class="badge-on">${ic('check')}</span></div>
        <div class="muted small" style="max-width:280px">Click a saved skin to preview it in 3D, then press <b>Use this skin</b> to change it in Minecraft.</div></div>`;
      if (profile.skin && profile.skin.data) {
        skinThumb(profile.skin.data, profile.skin.variant === 'slim').then((u) => { if ($('#curPrev')) $('#curPrev').src = u; });
        if (!st.sel) showSkin(profile.skin.data, profile.skin.variant);
        $('#curCard').onclick = () => { st.sel = null; $$('[data-sk]').forEach((k) => k.classList.remove('sel')); showSkin(profile.skin.data, profile.skin.variant); actions(); };
      }
      $('#skCapes').innerHTML = `<div class="sec-title">${ic('sparkles')} Minecraft capes <span class="muted small">on ${esc(profile.name)}</span></div>
        <div class="cape-row"><div class="cape ${profile.capes.some((c) => c.active) ? '' : 'sel'}" data-cape="">No cape</div>
        ${profile.capes.map((c, i) => `<div class="cape ${c.active ? 'sel' : ''}" data-cape="${esc(c.id)}" data-ci="${i}" title="${esc(c.alias)}"
          style="background-image:url('${c.data || ''}');background-size:409.6px 204.8px;background-position:-6.4px -6.4px"></div>`).join('')}</div>
        ${profile.capes.length ? '' : '<div class="muted small" style="margin-top:6px">This account has no Minecraft capes yet.</div>'}`;
      for (const cp of $$('[data-cape]')) cp.onclick = async () => {
        try {
          await api.call('skins:cape', cp.dataset.cape || null);
          $$('[data-cape]').forEach((x) => x.classList.toggle('sel', x === cp));
          const c = profile.capes[+cp.dataset.ci];
          if (skinViewer) { if (c && c.data) skinViewer.loadCape(c.data).catch(() => {}); else skinViewer.loadCape(null); }
          toast(c ? `Cape set to ${c.alias}` : 'Cape hidden', 'ok');
        } catch (e) { toast(e.message, 'err'); }
      };
      const active = profile.capes.find((c) => c.active);
      if (active && active.data && skinViewer) skinViewer.loadCape(active.data).catch(() => {});
      actions();
    } catch (e) { $('#skCurrent').innerHTML = `<div class="card tipbox">Couldn't load your skin: ${esc(e.message)}</div>`; }
  }
  const selX = saved.find((k) => k.id === st.sel);
  if (selX) showSkin(selX.data, selX.variant);

  // Default skins: Steve, Alex and the Epic Client skin
  const DEFS = [['epic', 'Epic Client', 'classic'], ['steve', 'Steve', 'classic'], ['alex', 'Alex', 'slim']];
  const defData = {};
  $('#defSkins').innerHTML = `<div class="sec-title">${ic('user')} Default skins</div>
    <div class="skin-grid">${DEFS.map(([k, n, v]) => `<div class="card skin-card" data-def="${k}"><img class="prev" data-defprev="${k}" alt="">
      <div class="n">${n}</div><span class="chip">${v === 'slim' ? 'Slim arms' : 'Wide arms'}</span></div>`).join('')}</div>`;
  for (const [k, , v] of DEFS) {
    (async () => {
      try {
        defData[k] = k === 'epic' ? await toDataUrl('capes/epic-skin.png') : await api.call('skins:default', k);
        const u = await skinThumb(defData[k], v === 'slim');
        const im = $(`[data-defprev="${k}"]`); if (im) im.src = u;
        // offline / no account: show Steve instead of an invisible player
        const offline = !acct || acct.type !== 'msa';
        if (offline && !st.sel && (k === (S.settings.offlineSkin || 'steve') || (k === 'epic' && !defData[S.settings.offlineSkin || 'steve']))) showSkin(defData[k], v);
      } catch {
        const card = $(`[data-def="${k}"]`); if (card) card.remove();
      }
    })();
  }
  for (const el of $$('[data-def]')) el.onclick = () => {
    const [k, n, v] = DEFS.find((d) => d[0] === el.dataset.def);
    if (!defData[k]) return;
    st.sel = null;
    $$('[data-sk],[data-def]').forEach((x) => x.classList.toggle('sel', x === el));
    showSkin(defData[k], v);
    const a2 = $('#skActions');
    const msa = acct && acct.type === 'msa';
    a2.innerHTML = `<button class="btn sm play" id="defUse">${ic('check')} ${msa ? 'Use this skin' : 'Use as local skin'}</button>`;
    $('#defUse').onclick = async () => {
      if (!msa) { await saveSetting({ offlineSkin: k }); return toast(`${n} is now your local skin in the launcher.`, 'ok'); }
      $('#defUse').disabled = true;
      try { await api.call('skins:applyData', defData[k], v); toast(`Skin changed to ${n}! Rejoin worlds to see it.`, 'ok'); }
      catch (e) { toast(e.message, 'err'); }
      $('#defUse').disabled = false;
    };
  };

  // Epic Capes
  const capes = E.capes = await epicCapes();
  if (!E.state) E.state = await api.call('shop:last').catch(() => null);
  let worn = await api.call('skins:epicCape').catch(() => null);
  if (worn && !ownsCape(worn)) worn = null; // from when all capes were free
  const card = (c) => `<div class="cape ecape rar rar-${c.rarity} ${worn === c.id ? 'sel' : ''}" data-ecape="${c.id}" title="${esc(c.name)} (${Emotes.RARITY[c.rarity]})"><canvas width="40" height="64"></canvas>${ownsCape(c.id) ? '' : `<span class="ecp">${ic('epyc')}${capePrice(c.id)}</span>`}<span class="ecn">${esc(c.name)}</span></div>`;
  $('#epicCapes').innerHTML = `<div class="sec-title">${ic('sparkles')} Epic Capes <button class="btn sm" id="skShop">${ic('epyc')} ${E.state ? fmtEpyc(E.state.balance) : 'Shop'}</button></div>
    <div class="muted small" style="margin:-4px 0 10px">Click one to wear it. Capes with a price cost Epyc, which you earn in the Shop. It goes over your Minecraft cape. You see it in Minecraft (press F5), and so do other Epic Client players on your server. You can also change it in the game with Right Shift, Cosmetics.</div>
    <div class="cape-sub">Animated</div>
    ${[2, 1, 0].map((r) => `<div class="rar-h rar-${r}"><b>${Emotes.RARITY[r]}</b></div><div class="cape-row">
      ${r === 2 ? `<div class="cape ecape ${!worn ? 'sel' : ''}" data-ecape="">None</div>` : ''}
      ${capes.filter((c) => c.animated && c.rarity === r).sort((a, b) => capePrice(b.id) - capePrice(a.id)).map(card).join('')}</div>`).join('')}
    <div class="cape-sub" style="margin-top:34px">Classic <span class="chip" style="color:var(--green);border-color:rgba(34,197,94,.4)">FREE</span></div>
    <div class="cape-row">${capes.filter((c) => !c.animated).map(card).join('')}</div><div style="height:34px"></div>`;
  $('#skShop').onclick = () => go({ page: 'shop' });
  $('#skEmotes').innerHTML = E.state && E.state.emotes ? `<div class="sec-title">${ic('users')} Emotes</div>
    <div class="muted small" style="margin:-4px 0 10px">Press B in Minecraft and pick one on the wheel. You choose its 8 emotes in the game: Right Shift, Cosmetics, Emotes. Players near you see it and hear its music.</div>
    ${E.state.crates && E.state.crates.emote ? emoteCrateLine(E.state) : ''}${emoteShelf(E.state)}<div style="height:34px"></div>` : '';
  emoteButtons($('#skEmotes'), () => render());
  await knowPets();
  if (!$('#skPets')) return;
  const drawPets = () => {
    const s = E.state, at = $('#main').scrollTop;
    $('#skPets').innerHTML = s && s.pets ? `<div class="sec-title">${ic('paw')} Pets</div>
      <div class="muted small" style="margin:-4px 0 10px">${petText(s)}</div>${s.crates && s.crates.pet ? petCrateLine(s) : ''}${petShelf(s)}<div style="height:34px"></div>` : '';
    $('#main').scrollTop = at;
    emoteButtons($('#skPets'), drawPets);
    moveEmotes();
  };
  drawPets();
  if (S.route.pets) $('#skPets').scrollIntoView({ block: 'start' });
  const knew = JSON.stringify(E.state);
  shopDo({ op: 'state' }).then((s) => { if (JSON.stringify(s) !== knew && S.route.page === 'skins' && document.contains($('#skShop'))) render(); }).catch(() => {});
  if (S.route.emotes) $('#skEmotes').scrollIntoView({ block: 'start' });
  if (S.route.capes) $('#epicCapes').scrollIntoView({ block: 'start' }); // from the news
  const move = moveCapes($$('#epicCapes canvas').map((canvas) => ({ canvas, id: canvas.parentElement.dataset.ecape })), () => worn);
  for (const cp of $$('[data-ecape]')) cp.onclick = async () => {
    const id = cp.dataset.ecape || null;
    if (id === worn) return;
    if (id && !ownsCape(id)) return buyModal(id, capes.find((c) => c.id === id).name, capePrice(id), () => render());
    worn = id;
    $$('[data-ecape]').forEach((x) => x.classList.toggle('sel', x === cp));
    if (skinViewer && !id) skinViewer.loadCape(null);
    move();
    try {
      await api.call('skins:wearEpicCape', id);
      toast(id ? `You wear the ${capes.find((c) => c.id === id).name} cape now!` : 'Cape removed', 'ok');
    } catch (e) { toast(e.message, 'err'); }
  };
  actions();
  loadProfile();
}

function addSkinModal(presetPath) {
  const st = { variant: 'classic' };
  const m = modal(`<h3>Add a skin <button class="iconbtn" data-close>${ic('x')}</button></h3>
    <div class="form"><div class="muted">Choose a 64x64 skin PNG, for example one you downloaded from a skin site or made in an editor.</div>
      <label>Arm style <div class="seg" style="grid-template-columns:1fr 1fr"><button data-v="classic" class="active">Wide (Steve)</button><button data-v="slim">Slim (Alex)</button></div></label></div>
    <div class="actions"><button class="btn" data-close>Cancel</button><button class="btn primary" id="pickSkin">${ic('upload')} ${presetPath ? 'Add skin' : 'Choose PNG…'}</button></div>`);
  for (const b of $$('[data-v]', m.el)) b.onclick = () => { st.variant = b.dataset.v; $$('[data-v]', m.el).forEach((x) => x.classList.toggle('active', x === b)); };
  $('#pickSkin', m.el).onclick = async () => {
    try {
      const r = presetPath ? await api.call('skins:addPath', presetPath, st.variant) : await api.call('skins:add', st.variant);
      if (r) { m.close(); toast('Skin saved!', 'ok'); S.skinState = { ...(S.skinState || {}), sel: r[0] && r[0].id }; pageSkins(); }
    } catch (e) { toast(e.message, 'err'); }
  };
}

// ---------- render / events ----------
async function refreshInstances() {
  try { S.instances = await api.call('instances:list'); } catch {}
  // give every instance without a picture an automatic one
  if (!S.settings.blockIcons) {
    for (const i of S.instances) if (i.icon && !i.iconCustom && (await isOldAutoIcon(i.icon))) i.icon = null;
    saveSetting({ blockIcons: true });
  }
  for (const i of S.instances) {
    if (!i.icon) {
      i.icon = autoIcon(i.name, i.loader);
      api.call('instances:update', i.id, { icon: i.icon }).catch(() => {});
    }
  }
  renderSidebar();
}

// ---------- automatic instance pictures ----------
const FONT5 = {
  A: '010101111101101', B: '110101110101110', C: '011100100100011', D: '110101101101110', E: '111100110100111', F: '111100110100100',
  G: '011100101101011', H: '101101111101101', I: '111010010010111', J: '001001001101010', K: '101101110101101', L: '100100100100111',
  M: '101111111101101', N: '110101101101101', O: '010101101101010', P: '110101110100100', Q: '010101101110011', R: '110101110101101',
  S: '011100010001110', T: '111010010010010', U: '101101101101111', V: '101101101101010', W: '101101111111101', X: '101101010101101',
  Y: '101101010010010', Z: '111001010100111', 0: '111101101101111', 1: '010110010010111', 2: '110001010100111', 3: '110001010001110',
  4: '101101111001001', 5: '111100110001110', 6: '011100110101010', 7: '111001010010010', 8: '010101010101010', 9: '010101011001110',
};
function hashStr(str) { let h = 2166136261; for (const ch of String(str)) { h ^= ch.charCodeAt(0); h = Math.imul(h, 16777619); } return h >>> 0; }
const BLOCKS = {
  tnt: { bg: ['#ff6a3d', '#7a1020'], draw(px, r) {
    for (let y = 0; y < 12; y++) for (let x = 0; x < 12; x++) px(x, y, y % 3 === 0 ? '#b3261e' : r() < 0.2 ? '#e0453a' : '#d23a2f');
    for (let y = 4; y < 8; y++) for (let x = 0; x < 12; x++) px(x, y, r() < 0.15 ? '#e8e2d8' : '#f6f1e8');
    for (const [x, y] of [[2,5],[3,5],[4,5],[3,6],[6,5],[6,6],[7,5],[8,6],[8,5],[10,5],[11,5],[10,6]]) px(x - 1, y, '#2a2a2a');
    for (let x = 0; x < 12; x++) { px(x, 0, '#7d1a14'); px(x, 11, '#7d1a14'); }
  } },
  furnace: { bg: ['#ffb547', '#3b2a1a'], draw(px, r) {
    for (let y = 0; y < 12; y++) for (let x = 0; x < 12; x++) px(x, y, ['#7d7d7d', '#8c8c8c', '#6e6e6e'][Math.floor(r() * 3)]);
    for (let x = 0; x < 12; x++) px(x, 0, '#5a5a5a');
    for (let y = 6; y < 11; y++) for (let x = 3; x < 9; x++) px(x, y, '#151515');
    for (let x = 3; x < 9; x++) { px(x, 10, r() < 0.5 ? '#ffb300' : '#ff6f00'); if (r() < 0.7) px(x, 9, '#ff8f00'); if (r() < 0.35) px(x, 8, '#ffd54f'); }
    for (let x = 2; x < 10; x++) px(x, 5, '#4a4a4a');
  } },
  chest: { bg: ['#ffd66b', '#6b3b12'], draw(px, r) {
    for (let y = 0; y < 12; y++) for (let x = 0; x < 12; x++) px(x, y, r() < 0.25 ? '#8a5a2b' : '#a0692f');
    for (let x = 0; x < 12; x++) { px(x, 0, '#5c3715'); px(x, 4, '#3d240e'); px(x, 11, '#5c3715'); }
    for (let y = 0; y < 12; y++) { px(0, y, '#5c3715'); px(11, y, '#5c3715'); }
    for (const [x, y] of [[5,3],[6,3],[5,4],[6,4],[5,5],[6,5]]) px(x, y, '#d9d9d9');
    px(5, 5, '#8f8f8f'); px(6, 5, '#8f8f8f');
  } },
  craft: { bg: ['#9ee37d', '#2f5d2a'], draw(px, r) {
    for (let y = 0; y < 12; y++) for (let x = 0; x < 12; x++) px(x, y, r() < 0.3 ? '#9c6b3c' : '#b07a45');
    for (let i = 0; i < 12; i++) { px(i, 0, '#5b3a1c'); px(i, 11, '#5b3a1c'); px(0, i, '#5b3a1c'); px(11, i, '#5b3a1c'); }
    for (let i = 1; i < 11; i++) { px(i, 4, '#6e4523'); px(4, i, '#6e4523'); px(i, 8, '#6e4523'); px(8, i, '#6e4523'); }
    for (const [x, y] of [[2,2],[3,1],[6,2],[6,1],[10,2],[9,3]]) px(x, y, '#c8c8c8');
  } },
  grass: { bg: ['#7fd3ff', '#2a5ea8'], draw(px, r) {
    for (let y = 0; y < 12; y++) for (let x = 0; x < 12; x++) px(x, y, ['#866043', '#79553a', '#96704f'][Math.floor(r() * 3)]);
    for (let x = 0; x < 12; x++) { const d = 2 + Math.floor(r() * 3); for (let y = 0; y < d; y++) px(x, y, r() < 0.3 ? '#5fae3a' : '#6cc644'); }
  } },
  ore: { bg: ['#6ff3ff', '#14425c'], draw(px, r) {
    for (let y = 0; y < 12; y++) for (let x = 0; x < 12; x++) px(x, y, ['#7a7a7a', '#878787', '#6c6c6c'][Math.floor(r() * 3)]);
    for (const [cx, cy] of [[2,2],[7,3],[4,7],[9,8]]) for (const [dx, dy] of [[0,0],[1,0],[0,1],[1,1]]) px(cx + dx, cy + dy, (dx + dy) % 2 ? '#3fe0e8' : '#9ff7ff');
  } },
  pumpkin: { bg: ['#ffcf5c', '#5a2a0a'], draw(px, r) {
    for (let y = 0; y < 12; y++) for (let x = 0; x < 12; x++) px(x, y, x % 3 === 0 ? '#d9771b' : r() < 0.2 ? '#f39a2e' : '#e8891f');
    for (const [x, y] of [[2,3],[3,3],[8,3],[9,3],[2,4],[9,4],[3,7],[4,8],[5,8],[6,8],[7,8],[8,7]]) px(x, y, '#3a1a05');
    for (const [x, y] of [[3,4],[8,4],[5,7],[6,7]]) px(x, y, '#ffd34d');
  } },
  slime: { bg: ['#c6ff8a', '#2d6b1e'], draw(px, r) {
    for (let y = 0; y < 12; y++) for (let x = 0; x < 12; x++) px(x, y, r() < 0.25 ? '#77c856' : '#83d863');
    for (let y = 2; y < 10; y++) for (let x = 2; x < 10; x++) px(x, y, '#6cb84f');
    for (const [x, y] of [[3,4],[4,4],[7,4],[8,4],[3,5],[8,5],[6,8]]) px(x, y, '#1f3d14');
  } },
  lava: { bg: ['#ffe066', '#7a1800'], draw(px, r) {
    for (let y = 0; y < 12; y++) for (let x = 0; x < 12; x++) { const v = Math.sin(x * 0.9 + y * 0.6) + r() * 0.8; px(x, y, v > 1 ? '#ffd23f' : v > 0.2 ? '#ff8c1a' : '#d9420b'); }
  } },
  ice: { bg: ['#e0f4ff', '#3b6fa8'], draw(px, r) {
    for (let y = 0; y < 12; y++) for (let x = 0; x < 12; x++) px(x, y, r() < 0.3 ? '#9cc8f2' : '#b5d8f7');
    for (let i = 0; i < 6; i++) { px(2 + i, 8 - i, '#ffffff'); px(5 + i, 10 - i, '#e8f5ff'); }
  } },
};
const BLOCK_KEYS = Object.keys(BLOCKS);
function autoIcon(name, loader, seed = 0) {
  const N = 16, P = 8;
  const c = document.createElement('canvas');
  c.width = c.height = N * P;
  const x = c.getContext('2d');
  let h = hashStr(name + ':' + seed) || 1;
  const r = () => { h ^= h << 13; h ^= h >>> 17; h ^= h << 5; return ((h >>> 0) % 10000) / 10000; };
  const key = BLOCK_KEYS[hashStr(name + '#' + seed) % BLOCK_KEYS.length];
  const blk = BLOCKS[key];
  const g = x.createLinearGradient(0, 0, N * P, N * P);
  g.addColorStop(0, blk.bg[0]); g.addColorStop(1, blk.bg[1]);
  x.fillStyle = g; x.fillRect(0, 0, N * P, N * P);
  // sparkles
  x.fillStyle = 'rgba(255,255,255,.35)';
  for (let i = 0; i < 6; i++) x.fillRect(Math.floor(r() * N) * P, Math.floor(r() * N) * P, P / 2, P / 2);
  // shadow under the block
  x.fillStyle = 'rgba(0,0,0,.30)'; x.fillRect(3 * P, 14 * P, 12 * P, P);
  x.fillRect(14 * P, 3 * P, P, 12 * P);
  const px = (bx, by, col) => { x.fillStyle = col; x.fillRect((2 + bx) * P, (2 + by) * P, P, P); };
  blk.draw(px, r);
  // bevel: light top-left, dark bottom-right
  x.fillStyle = 'rgba(255,255,255,.18)'; x.fillRect(2 * P, 2 * P, 12 * P, P / 2); x.fillRect(2 * P, 2 * P, P / 2, 12 * P);
  x.fillStyle = 'rgba(0,0,0,.18)'; x.fillRect(2 * P, 13.5 * P, 12 * P, P / 2); x.fillRect(13.5 * P, 2 * P, P / 2, 12 * P);
  return c.toDataURL('image/png');
}
// was this picture made by the old letter style auto icon? (128x128 pixel grid, solid 8x8 cells)
function isOldAutoIcon(dataUrl) {
  return new Promise((res) => {
    if (!/^data:image\/png/.test(dataUrl || '')) return res(false);
    const im = new Image();
    im.onload = () => {
      if (im.width !== 128 || im.height !== 128) return res(false);
      const c = document.createElement('canvas'); c.width = c.height = 128;
      const x = c.getContext('2d'); x.drawImage(im, 0, 0);
      const d = x.getImageData(0, 0, 128, 128).data;
      const at = (px, py) => d.slice((py * 128 + px) * 4, (py * 128 + px) * 4 + 3).join(',');
      // old style: top row is a light highlight band over the whole width and the cells are solid
      let solid = true;
      for (const [cx, cy] of [[1, 1], [5, 9], [9, 3], [12, 12]]) if (at(cx * 8, cy * 8) !== at(cx * 8 + 7, cy * 8 + 7)) solid = false;
      res(solid && at(0, 0) !== at(0, 127));
    };
    im.onerror = () => res(false);
    im.src = dataUrl;
  });
}

async function render() {
  renderSidebar();
  renderCrumbs();
  renderRunningPill();
  const p = S.route.page;
  const main = $('#main');
  main.scrollTop = 0;
  if (p !== 'skins') {
    if (skinViewer) { try { skinViewer.dispose(); } catch {} skinViewer = null; }
    disposeThumbViewer();
  }
  if (S.lastPage !== JSON.stringify([p, S.route.id, S.route.tab])) {
    S.lastPage = JSON.stringify([p, S.route.id, S.route.tab]);
    main.classList.remove('page-enter'); void main.offsetWidth; main.classList.add('page-enter');
    sfx.play('page');
  }
  if (p === 'home') await pageHome();
  else if (p === 'instance') await pageInstance();
  else if (p === 'discover') await pageDiscover();
  else if (p === 'settings') await pageSettings();
  else if (p === 'skins') await pageSkins();
  else if (p === 'shop') await pageShop();
  else if (p === 'client') await pageClient();
  else if (p === 'friends') await pageFriends();
  stagger($('#main'));
  renderCrumbs();
}

// the game's Epic Capes menu buys things too
api.onShop((s) => { E.state = s; });

api.onProgress((p) => {
  if (p.task.startsWith('launch:') && S.launch && 'launch:' + S.launch.id === p.task) {
    if (p.done === true) return;
    const st = LSTEPS.find((x) => x[2] && x[2].test(p.label || ''));
    if (st) lpSetStep(st[0], p.done, p.total, p.bytes);
    return;
  }
  if (p.done === true) S.tasks.delete(p.task);
  else S.tasks.set(p.task, { label: p.label, done: p.done, total: p.total });
  renderRight();
});
function handleLogEntry({ id, line }, batch = false) {
  const L = S.launch;
  if (L && L.id === id) {
    const clean = line.replace(/<[^>]+>|<!\[CDATA\[|\]\]>/g, '').trim();
    if (clean && !/^\s*$/.test(clean)) L.lastLog = clean.slice(0, 200);
    const ready = L.status === 'launching' && READY_RE.test(line);
    if (ready) { L.status = 'playing'; L.step = 'window'; sfx.play('success'); if (S.settings.launchPanel !== false) L.min = true; }
    if (!batch) {
      if (ready) renderLaunchPanel();
      else if (!L.hidden && !L.min && !(away && L.status === 'playing')) { const lg = $('#launchPanel .lp-log'); if (lg) { lg.textContent = L.lastLog; } else renderLaunchPanel(); }
    }
  }
  if (!batch) {
    if (!away || !S.running.has(id)) return addLogLine({ id, line });
    missedLogs.push({ id, line });
    if (missedLogs.length > 5500) missedLogs.splice(0, missedLogs.length - 5000);
  }
}
api.onLog((entry) => handleLogEntry(entry, false));
if (api.onLogBatch) api.onLogBatch((entries) => {
  if (!entries || !entries.length) return;
  const before = S.launch && S.launch.status;
  for (const e of entries) handleLogEntry(e, true);
  if (S.launch && S.launch.status !== before) renderLaunchPanel();
  if (S.launch && !S.launch.hidden && !S.launch.min) {
    const lg = $('#launchPanel .lp-log');
    if (lg && S.launch.lastLog) lg.textContent = S.launch.lastLog;
  }
  if (!away) addLogLines(entries);
  else {
    missedLogs.push(...entries);
    if (missedLogs.length > 5500) missedLogs.splice(0, missedLogs.length - 5000);
  }
});
/** Adds one or many lines to the Logs tab in a single DOM commit, keeping memory bounded. */
function addLogLines(entries) {
  if (S.route.page !== 'instance' || (S.route.tab || 'content') !== 'logs') return;
  const box = $('#logBox');
  if (!box) return;
  const frag = document.createDocumentFragment();
  let added = 0;
  for (const { id, line } of entries) {
    if (id !== S.route.id) continue;
    const d = document.createElement('div');
    d.className = logClass(line); d.textContent = line;
    frag.appendChild(d);
    added++;
  }
  if (!added) return;
  if (box.firstChild && box.firstChild.classList && box.firstChild.classList.contains('muted')) box.innerHTML = '';
  const stick = box.scrollTop + box.clientHeight >= box.scrollHeight - 30;
  box.appendChild(frag);
  while (box.childElementCount > 5000) box.firstElementChild.remove();
  if (stick) box.scrollTop = box.scrollHeight;
}
function addLogLine(entry) { addLogLines([entry]); }
api.onGameState(async ({ id, running, code }) => {
  if (running) S.running.add(id); else S.running.delete(id);
  updateRest();
  const L = S.launch;
  if (L && L.id === id) {
    if (running) { L.step = 'window'; L.started = Date.now(); }
    else {
      const crashed = code && code !== 0 && code !== 143 && code !== 1 && code !== null;
      L.status = 'closed';
      if (crashed) { L.error = `The game crashed (exit code ${code}). Open Logs to see why.`; L.hidden = false; L.min = false; }
      setTimeout(() => { if (S.launch === L && !L.error) { S.launch = null; renderLaunchPanel(); } }, 8000);
    }
    renderLaunchPanel();
  }
  if (!running && code && code !== 0 && code !== 143 && code !== 1) {
    toast('The game crashed. Check the Logs tab for details.', 'err');
    if (S.settings.openLogsOnCrash !== false) go({ page: 'instance', id, tab: 'logs' });
  }
  await refreshInstances();
  renderRunningPill();
  renderRight();
  if (S.route.page === 'home' || S.route.page === 'client' || (S.route.page === 'instance' && S.route.id === id && S.route.tab !== 'logs')) render();
});

// drag & drop files
let dragDepth = 0;
document.addEventListener('dragenter', (e) => { e.preventDefault(); if (++dragDepth === 1) document.body.classList.add('dropzone-active'); });
document.addEventListener('dragleave', () => { if (--dragDepth <= 0) { dragDepth = 0; document.body.classList.remove('dropzone-active'); } });
document.addEventListener('dragover', (e) => e.preventDefault());
document.addEventListener('drop', async (e) => {
  e.preventDefault(); dragDepth = 0; document.body.classList.remove('dropzone-active');
  const files = [...e.dataTransfer.files].map((f) => api.filePath(f)).filter(Boolean);
  if (!files.length) return;
  if (S.route.page === 'skins') { const png = files.find((f) => /\.png$/i.test(f)); return png ? addSkinModal(png) : toast('Skins must be .png files', 'err'); }
  if (S.route.page !== 'instance') return toast('Open an instance first, then drop mods on it.', 'err');
  const kind = S.route.kind || 'mod';
  const ok = files.filter((f) => (kind === 'mod' ? /\.jar$/i : /\.zip$/i).test(f));
  if (!ok.length) return toast(kind === 'mod' ? 'Mods must be .jar files' : 'Packs must be .zip files', 'err');
  const added = await call('content:addFiles', S.route.id, kind, ok);
  toast(`Added ${added.length} file(s)`, 'ok');
  render();
});

api.onFriends(showFriends);
api.onInstances(async () => { await refreshInstances(); if (S.route.page === 'home') render(); });
api.onLaunching(({ id }) => { sfx.play('launch'); S.launch = launchState(id); renderLaunchPanel(); });
api.onUpdate((u) => { S.update = u; renderRight(); updateScreen(u); if (u.error) toast(`Update failed: ${u.error}`, 'err'); else if (u.state === 'ready') toast(`Update ${u.version} downloaded. Restart to install.`, 'ok'); });

// ---- full-screen "Updating Epic Client" screen (1.3.5)
let updTimer = null;
function updateScreen(u) {
  let el = $('#updScreen');
  if (!u || u.state !== 'installing') {
    if (el) { el.classList.add('out'); setTimeout(() => el.remove(), 600); }
    clearInterval(updTimer); updTimer = null;
    return;
  }
  const linux = u.platform === 'linux' || /Linux/i.test(navigator.userAgent);
  if (!el) {
    el = document.createElement('div');
    el.id = 'updScreen';
    el.innerHTML = `<div class="sp-glow"></div><img src="icon.png" class="sp-logo" alt="">
      <div class="sp-title">Updating <b>Epic</b> Client</div>
      <div class="upd-ver">to version ${esc(u.version || '')}</div>
      <div class="upd-steps"><span class="done" data-s="dl">✓ Downloaded</span><span data-s="install">Installing</span><span data-s="restart">Restarting</span></div>
      <div class="sp-bar"><div id="updBar"></div></div>
      <div class="sp-status" id="updStatus"></div>
      ${S.running.size ? '<div class="upd-note">Minecraft keeps running while the launcher updates.</div>' : ''}`;
    document.body.appendChild(el);
    sfx.play('open');
    const t0 = Date.now();
    clearInterval(updTimer);
    updTimer = setInterval(() => {
      const t = (Date.now() - t0) / 1000;
      const bar = $('#updBar'); if (!bar) return;
      const cur = S.update || {};
      const pct = cur.step === 'restart' ? 100 : Math.min(92, 6 + 86 * (1 - Math.exp(-t / (linux ? 12 : 4))));
      bar.style.width = pct.toFixed(1) + '%';
    }, 120);
  }
  const step = u.step || 'install';
  el.querySelectorAll('.upd-steps span').forEach((sp) => {
    const order = ['dl', 'install', 'restart'];
    const i = order.indexOf(sp.dataset.s), cur = order.indexOf(step);
    sp.className = i < cur ? 'done' : i === cur ? 'now' : '';
    if (i < cur && !sp.textContent.startsWith('✓')) sp.textContent = '✓ ' + sp.textContent;
  });
  $('#updStatus').textContent = step === 'restart' ? 'Installed! Restarting Epic Client…'
    : linux ? 'Installing the update. Enter your password if your computer asks for it.'
    : 'The launcher closes now and the Windows installer updates it. Epic Client opens again by itself when it is done.';
}

/** After the launcher reopens on a new version, celebrate it once. */
async function showUpdatedNote() {
  try {
    const info = await api.call('app:info');
    const prev = localStorage.getItem('epicLastVersion');
    localStorage.setItem('epicLastVersion', info.version);
    if (!prev || prev === info.version) return;
    if (info.version === CLIENT_NEWS) return newsModal();
    const item = (S.news || []).find((n) => n.source === 'epic' && n.tag === 'v' + info.version);
    const el = document.createElement('div');
    el.id = 'updDone';
    el.innerHTML = `<div class="card upd-done-card"><img src="icon.png" alt=""><div><b>Updated to Epic Client ${esc(info.version)}</b>
      <div class="muted small">${esc(item ? item.title + '. ' + item.text : 'You are on the newest version.')}</div></div>
      <button class="iconbtn" title="Close">✕</button></div>`;
    document.body.appendChild(el);
    sfx.play('success');
    const close = () => { el.classList.add('out'); setTimeout(() => el.remove(), 500); };
    el.querySelector('button').onclick = close;
    setTimeout(close, 12000);
  } catch {}
}

/** The "what's new" window of this version, shown once after updating to it. */
function newsModal() {
  sfx.play('success');
  const { el, close } = modal(`<div class="mm"><img src="img/client-rewind.jpg" alt="" style="height:225px;object-fit:cover">
    <span class="mega-tag">1.7.0 · New update</span><h3>The Pet Update</h3>
    <ul><li><b>New: 15 pets.</b> Your pet walks, hops or flies beside you, in every world and in every fight, and other Epic Client players see it. It can't be hit and doesn't fight itself. Three are Legendary (400 Epyc), five Rare (300) and seven Common (250).</li>
      <li><b>New: the Pet Crate.</b> Always a pet, for 250 Epyc.</li>
      <li><b>Take one along</b> in the Shop, on the Skins & Cosmetics page, or in the game with Right Shift under Pets. It stays with you until you pick another one or turn it off. Press F5 to see it best.</li>
      <li class="muted">And from 1.6.7:</li>
      <li><b>New: a second way into a friend's world.</b> When your PCs can't reach each other directly, the game goes through our server, encrypted. You don't have to set anything up, but both of you need 1.6.7. The ping is higher that way, and how much can go through it each day is limited.</li>
      <li><b>A join that fails says why.</b></li>
      <li><b>The sparks around players with a cape are gone.</b></li>
      <li class="muted">And from 1.6.6:</li>
      <li><b>New: share screenshots.</b> Press F2 and your screenshot is copied at once, so you can paste it anywhere with Ctrl + V. Press Upload in the chat to get a link that you can send to anyone. It works for 7 days, and you can delete it earlier. The Screenshots tab in the launcher can do the same.</li>
      <li><b>New: ranks in the chat.</b> When a player with a rank writes, you see the Epic Client logo, their rank and their name in its color in front of the message. You can turn it off in the Epic Logo mod.</li>
      <li><b>New: choose the 8 emotes on your wheel.</b> Press Right Shift, open Emotes and click the ones you want. The wheel has one page now.</li>
      <li><b>Capes have a rarity now,</b> like emotes: red is Legendary, blue is Rare, green is Common.</li>
      <li><b>Star Orb has a real star</b> that grows over your head, flies up and bursts.</li>
      <li class="muted">And from 1.6.5:</li>
      <li><b>New: Emote Skin Crate.</b> Always an emote, for 150 Epyc. Emotes have a rarity now: red is Legendary, blue is Rare, green is Common.</li>
      <li><b>New emote wheel.</b> Press B: every slice shows a player doing the move. Pick with the mouse, W, A, S and D, or the keys 1 to 8. The wheel only has emotes you own.</li>
      <li><b>New: 6 emotes.</b> Star Orb, Shoulder Brush, Moonwalk, Shivering, Snooper and Salute, all with their own music. Take The L looks like the real one now.</li>
      <li><b>New: 10 animated capes.</b> Fire Dragon, Crossed Swords and Creeper Boom cost 150 Epyc. Ender Pearl, Night Train, Candy Swirl, Windmill, Reactor Core, Sky Whale and Sky Lanterns cost 100.</li>
      <li><b>Skins &amp; Cosmetics.</b> The page has your emotes too, and you can buy them there.</li>
      <li><b>A new Shop.</b> Better crates, in the launcher and in the game. Chances are hidden until you press Show chances, and Open Crate lets you look at them first.</li>
      <li><b>The Elite rank is easier to win:</b> 1% in the Daily and the Basic Crate, 5% in the Friday Crate.</li>
      <li><b>Faster crystal and mace fights.</b> Explosion and smoke particles cost much less of your processor, and the fight looks the same. Battle Boost keeps every explosion and mace hit visible now.</li>
      <li><b>More FPS on Minecraft 1.8.9</b> with many armored players around you, most of all when they wear enchanted armor and stand further away.</li>
      <li><b>"Give Minecraft more of my PC"</b> now puts the game and voice chat first. Minecraft 1.16.5 and older waits less while it starts.</li>
      <li><b>Phones</b> get lighter video settings. What you chose yourself stays.</li>
      <li><b>Linux laptops with two graphics cards</b> use the stronger one now, and the launcher does less work in the background while you play.</li>
      <li><b>Quick Kick</b> lets you kick the same player again without waiting.</li>
      <li class="muted">And from 1.6.4:</li>
      <li><b>New: Basic Crate.</b> It costs 100 Epyc, and you can open as many as you like. Win one of 11 capes, 20 Epyc or the Epyc rank.</li>
      <li><b>New: Friday Crate.</b> Everybody gets one every Friday, whatever their rank. Win up to 1,000 Epyc, a cape, the Elite or Epyc rank, or twice the daily Epyc, every day from then on.</li>
      <li><b>Waypoints are easy to see now.</b> A beam of light marks the place, an arrow at the edge of the screen shows the way when you look elsewhere, and waypoints in friends' worlds are still there when you join again. Press N to add one.</li>
      <li><b>Two new performance mods.</b> Ixeris keeps your FPS up while you move the mouse on Windows, and Battle Boost keeps big fights smooth by showing fewer particles.</li>
      <li class="muted">And from 1.6.3:</li>
      <li><b>New: the emote wheel.</b> Press B, pick with the mouse or W, A, S and D, then press Enter, E or Esc.</li>
      <li><b>New: 10 emotes.</b> In Hero Sword you pull a sword out of the ground and lift it into the air, for 500 Epyc. Power Up costs 400, Air Guitar, Backflip and Headspin 350, and Kick Dance, Robot, Laugh, Clap and Wave 200.</li>
      <li><b>All emotes have music and sounds.</b> Players near you hear them too. You can turn them down in the Emotes mod.</li>
      <li><b>Join your friends.</b> See which server a friend plays on and join with one click. Friends see the server you are on too, and you can turn that off on the Friends page. Joining a friend's LAN world takes a moment now instead of many seconds.</li>
      <li><b>Discover shows Installed</b> for every mod you already have, also ones from a modpack or added by hand.</li>
      <li><b>New: the Media rank,</b> between Elite and Epyc, with 25 Epyc and two crates a day. Make a video about Epic Client, get 5,000 views on a Short or 250 on a long video, and open a ticket in our Discord server.</li>
      <li><b>Crates burst open.</b> They shake, light comes out, and the prizes spin for 10 seconds, in the launcher and in the game. You can skip it.</li>
      <li><b>Elite and Epyc come from crates only.</b> They can't be bought anymore. If you have one, you keep it.</li>
      <li><b>Every task pays 100 Epyc,</b> for everybody.</li>
      <li><b>Better capes.</b> The 9 free ones are redrawn, Thunderstorm has real lightning, and Lighthouse, Hourglass, Ringed Planet, Fireflies and Moonlit Sea got more life.</li>
      <li><b>The update button is at the top</b> of the launcher now, where it always fits. In small windows the sidebar scrolls.</li>
      <li><b>New: 5 emotes.</b> Press B in the game. Meditate, Cheer, Groove and Dab cost 200 Epyc, The L costs 250. Other Epic Client players see them.</li>
      <li><b>New: 35 animated capes.</b> 15 of them have an aura of light that moves around you, for 100 to 167 Epyc. The other 20, such as Volcano, UFO and Jellyfish, cost 100.</li>
      <li><b>New: a free crate every day.</b> Win Epyc, a cape, or even the Elite or Epyc rank. The Shop shows every prize and its chance.</li>
      <li><b>New: the Epyc rank.</b> Glowing lime, from crates. It brings 30 Epyc and three crates a day. Elite now brings 20 Epyc and two crates a day.</li>
      <li><b>Pick the rank others see,</b> if you have more than one. In the player list, Owner comes first, then Mod, Epyc, Media and Elite.</li>
      <li><b>Waypoints moved to N.</b> B opens the emotes now. You can change both keys in the menu.</li>
      <li><b>New: Epyc.</b> The currency of Epic Client. Get 100 for joining our Discord server, 100 for downloading Sarhad Siege, and 10 every day.</li>
      <li><b>New: the Shop.</b> Animated capes cost 100 Epyc. Code Rain, Magma, Black Hole and Thunderstorm cost 150.</li>
      <li><b>Animated capes were free before.</b> They cost Epyc now. The 9 classic capes stay free.</li>
      <li><b>Capes always move.</b> In the launcher they no longer stop while Minecraft runs, and in the game's Epic Capes menu all of them move.</li>
      <li><b>One click to wear a cape.</b> No Equip button anymore. In a running game it changes at once, and other players see it within about 20 seconds.</li>
      <li><b>New: 12 animated Epic Capes.</b> Nebula, Black Hole, Magma, Thunderstorm, Cherry Blossom and more.</li>
      <li><b>New: Epic Capes in Minecraft.</b> Until now they only showed in the launcher. Now you wear them in the game, on elytras too, and other Epic Client players on your server see yours.</li>
      <li><b>Pick one anywhere.</b> On the Skins &amp; Cosmetics page, or press Right Shift in the game and open Cosmetics. There you can also hide the capes of other players.</li>
      <li><b>Moving capes cost no more FPS than still ones.</b></li>
      <li><b>Smoother game.</b> Better Java settings give more FPS and fewer stutters on Minecraft 1.18 and newer.</li>
      <li><b>More FPS on laptops.</b> With Intel or AMD graphics in the processor, press "Get more FPS" on the title screen. New instances start with fast settings. With two graphics cards, Windows now uses the fast one.</li>
      <li><b>Slow with Vulkan?</b> On 26.2 and newer, the title screen tells you and offers OpenGL.</li>
      <li><b>New: glints.</b> A rank from Epic Studios can have a second color that moves through it, like on enchanted items. You see it above heads and in the player list.</li>
      <li><b>New: your rank in the launcher.</b> It shows next to your account, at the bottom left.</li>
      <li><b>The Owner comes first.</b> The maker of Epic Client is at the top of the player list.</li>
      <li><b>Better colors.</b> Ranks have their real color in Minecraft 1.7.10, 1.8.9 and 1.12.2 too, and a player's name has the color of their rank.</li>
      <li><b>New: the Nametags mod.</b> See your own name above your head in third person (F5). It can also hide the names of all other players.</li>
      <li><b>New: players on your server.</b> Press Right Shift in the game and open Friends. It lists who there uses Epic Client. Add them with one click, also with a local account.</li>
      <li><b>New: friends' worlds in Multiplayer.</b> When a friend opens their world to LAN, you see it in Minecraft's Multiplayer screen and can join, also from another home. The host can turn that off under Friends.</li>
      <li><b>Joining friends.</b> When two routers don't allow a direct connection, Epic Client says so instead of staying on "Connecting".</li>
      <li><b>More FPS.</b> New instances start with fast video settings, and the title screen offers "Get more FPS" when VSync or a long view distance holds your game back. Fights cost less on 26.2 and newer.</li>
      <li><b>New: Give Minecraft more of my PC.</b> A setting for Windows (Settings, Behavior): other programs wait while you play. It is off until you turn it on.</li>
      <li><b>New: the Epic Client logo for everyone.</b> Players with a local account have it too, and Epic Client players come first in the player list.</li>
      <li><b>New: ranks.</b> Players can get a rank from Epic Studios, such as Media, Elite or Mod. Everyone on Epic Client sees it next to their name.</li>
      <li><b>New: kicks from Epic Studios.</b> Epic Studios can disconnect a player from a server. Your game always tells you when that happens.</li>
      <li><b>Fixed: flickering items.</b> Enchanted items in the hotbar and Armor Status no longer flicker.</li>
      <li><b>Who is online.</b> The Friends page lists players with a Microsoft account who have Epic Client open.</li>
      <li><b>Friends.</b> See who is online and chat, in the launcher and in the game (press O).</li>
      <li><b>Invite them to your world.</b> You don't need a server. They press Join and Epic Client starts the right Minecraft version.</li>
      <li><b>Low ping.</b> Your PCs connect directly, also between different homes. Up to 8 players in a world.</li>
      <li><b>Fairer FPS Upscaler check.</b> It no longer turns off when it does help. For 26.2 and newer.</li>
      <li><b>Downloads that don't get stuck.</b> On slow internet they continue where they stopped, and you see the MB.</li>
      <li><b>Messages from the maker.</b> They show on your screen while you play on a server. Write back with /admin and your message.</li></ul>
    <div class="muted small">For Minecraft 1.7.10, 1.8.9, 1.12.2, 1.16.5, 1.21.1, 1.21.11 and 26.1 to 26.4.</div>
    <div class="actions"><button class="btn" data-x>Later</button><button class="btn primary" data-go>${ic('epyc')} Open the Shop</button></div></div>`);
  $('[data-x]', el).onclick = close;
  $('[data-go]', el).onclick = () => { close(); go({ page: 'shop' }); };
}

function splash(pct, text) {
  const b = $('#spBar'), t = $('#spStatus');
  if (b) b.style.width = pct + '%';
  if (t && text) t.textContent = text;
}
(async function init() {
  const t0 = Date.now();
  splash(10, 'Loading settings…');
  try { applySettings(await api.call('settings:get')); } catch {}
  setupChrome();
  splash(35, 'Signing you in…');
  try { S.accounts = await api.call('accounts:list'); } catch {}
  // accounts can also change from inside Minecraft (Epic Client's in-game account switcher)
  if (api.onRank) {
    api.onRank((r) => { if (JSON.stringify(r) !== JSON.stringify(S.rank)) { S.rank = r; renderRight(); } });
    try { S.rank = await api.call('rank:get'); } catch {}
  }
  if (api.onAccounts) api.onAccounts(async () => { try { S.accounts = await api.call('accounts:list'); renderRight(); } catch {} });
  try { (await api.call('game:running')).forEach((id) => S.running.add(id)); } catch {}
  updateRest();
  splash(60, 'Loading your instances…');
  await refreshInstances();
  splash(80, 'Getting the news…');
  try { S.news = await Promise.race([api.call('news:get'), new Promise((r) => setTimeout(() => r(null), 2500))]); } catch {}
  renderRight();
  await render();
  splash(100, 'Ready!');
  setTimeout(() => {
    const sp = $('#splash');
    sp.classList.add('out');
    sfx.play('success');
    setTimeout(() => sp.remove(), 700);
    // the notice comes first: both are windows, and the second one would replace the first
    if (S.settings.activityNotice >= NOTICE) showUpdatedNote();
    else setTimeout(() => privacyNotice(showUpdatedNote), 900);
    api.onBan(banNotice);
    look();
    api.call('ban:get').then((b) => { if (b) banNotice(b); });
  }, Math.max(350, 1400 - (Date.now() - t0)));
})();
