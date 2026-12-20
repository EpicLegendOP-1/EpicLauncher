/* Epic Launcher renderer */
const api = window.epic;
const $ = (s, el = document) => el.querySelector(s);
const $$ = (s, el = document) => [...el.querySelectorAll(s)];
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

// ---------- icons (lucide-style paths) ----------
const ICONS = {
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
  image: '<rect x="3" y="3" width="18" height="18" rx="2"/><circle cx="9" cy="9" r="2"/><path d="M21 15l-5-5L5 21"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>',
  upload: '<path d="M12 21V9M7 14l5-5 5 5M5 3h14"/>',
};
const ic = (n, cls = '') => `<svg class="i ${cls}" viewBox="0 0 24 24">${ICONS[n] || ''}</svg>`;

// ---------- helpers ----------
function toast(msg, kind = '') {
  const el = document.createElement('div');
  el.className = `toast card ${kind}`;
  el.textContent = msg;
  $('#toasts').appendChild(el);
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
const loaderName = (l) => ({ vanilla: 'Vanilla', fabric: 'Fabric', quilt: 'Quilt' }[l] || l);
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
};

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
  const nav = { home: ['home', 'Home'], discover: ['compass', 'Discover content'], settings: ['gear', 'Settings'] };
  for (const b of $$('[data-nav]')) {
    const [i, t] = nav[b.dataset.nav];
    b.innerHTML = ic(i) + `<span class="tip">${t}</span>`;
    b.onclick = () => go({ page: b.dataset.nav });
  }
  $('#sideNew').innerHTML = ic('plus') + '<span class="tip">Create new instance</span>';
  $('#sideNew').onclick = () => newInstanceModal();
}

function renderSidebar() {
  for (const b of $$('[data-nav]')) b.classList.toggle('active', S.route.page === b.dataset.nav && !S.route.inst);
  $('#sideInstances').innerHTML = S.instances.slice(0, 6).map((i) => `
    <button class="sbtn ${S.route.page === 'instance' && S.route.id === i.id ? 'active' : ''}" data-inst="${esc(i.id)}">
      ${i.icon ? `<img src="${esc(i.icon)}" alt="">` : ic('box')}<span class="tip">${esc(i.name)}</span></button>`).join('');
  for (const b of $$('[data-inst]', $('#sideInstances'))) b.onclick = () => go({ page: 'instance', id: b.dataset.inst, tab: 'content' });
}

function renderCrumbs() {
  const r = S.route;
  const inst = r.id || r.inst ? S.instances.find((i) => i.id === (r.id || r.inst)) : null;
  let parts = [];
  if (r.page === 'home') parts = [['Home']];
  if (r.page === 'settings') parts = [['Settings']];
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
  $('#runningPill').classList.toggle('on', n > 0);
  $('#runningText').textContent = n === 0 ? 'No instances running' : n === 1 ? `${(S.instances.find((i) => S.running.has(i.id)) || {}).name || '1 instance'} running` : `${n} instances running`;
}

// ---------- right panel ----------
function renderRight() {
  const a = S.accounts.accounts.find((x) => x.id === S.accounts.selected);
  const tasks = [...S.tasks.entries()];
  const runningInst = S.instances.filter((i) => S.running.has(i.id));
  $('#rightPanel').innerHTML = `
    <div>
      <div class="rp-title">Playing as</div>
      <div class="card acct" id="acctBox">
        ${a ? `<img src="${avatar(a)}" alt=""><div style="flex:1"><div class="n">${esc(a.name)}</div><div class="muted small">${a.type === 'msa' ? 'Microsoft account' : 'Offline account'}</div></div>`
          : `<div class="icon-ph" style="width:36px;height:36px">${ic('user')}</div><div style="flex:1"><div class="n">Sign in</div><div class="muted small">Add a Minecraft account</div></div>`}
        ${ic('chevron')}
      </div>
      ${S.acctOpen ? `<div class="card acct-menu">
        ${S.accounts.accounts.map((x) => `<button data-sel="${x.id}"><img src="${avatar(x)}" alt=""><span style="flex:1">${esc(x.name)} <span class="muted small">${x.type === 'msa' ? '' : '(offline)'}</span></span>${x.id === S.accounts.selected ? ic('check') : ''}<span class="iconbtn" data-rm="${x.id}" title="Remove">${ic('trash')}</span></button>`).join('')}
        <button id="addMs">${ic('plus')} Add Microsoft account</button>
        <button id="addOff">${ic('user')} Add offline account</button>
      </div>` : ''}
    </div>
    ${tasks.length ? `<div><div class="rp-title">Downloads</div><div style="display:grid;gap:8px">${tasks.map(([, t]) => `
      <div class="card task"><div class="l"><span>${esc(t.label)}</span><span class="muted">${t.total > 1 ? `${t.done}/${t.total}` : ''}</span></div>
      <div class="bar ${t.total > 1 ? '' : 'indet'}"><div style="width:${t.total ? (100 * t.done / t.total).toFixed(1) : 0}%"></div></div></div>`).join('')}</div></div>` : ''}
    ${runningInst.length ? `<div><div class="rp-title">Running</div>${runningInst.map((i) => `
      <div class="card run-item">${instIcon(i, 32)}<div style="flex:1;font-weight:700">${esc(i.name)}</div>
      <button class="iconbtn" data-logs="${i.id}" title="Logs">${ic('log')}</button><button class="iconbtn" data-stop="${i.id}" title="Stop">${ic('stop')}</button></div>`).join('')}</div>` : ''}
    ${!a ? `<div class="tipbox"><b>Welcome to Epic Launcher!</b><div class="muted" style="margin-top:6px">1. Add your Microsoft account above.<br>2. Create an instance with the + button.<br>3. Add mods from Discover and hit Play.</div></div>` : ''}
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
    if (await confirmBox('Remove this account from Epic Launcher?')) { S.accounts = await call('accounts:remove', b.dataset.rm); renderRight(); }
  };
  for (const b of $$('[data-stop]')) b.onclick = () => call('game:stop', b.dataset.stop);
  for (const b of $$('[data-logs]')) b.onclick = () => go({ page: 'instance', id: b.dataset.logs, tab: 'logs' });
}

// ---------- modal ----------
function modal(html, { wide = false } = {}) {
  const root = $('#modalRoot');
  root.innerHTML = `<div class="modal card ${wide ? 'wide' : ''}">${html}</div>`;
  root.classList.remove('hidden');
  const close = () => { root.classList.add('hidden'); root.innerHTML = ''; };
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
  const m = modal(`<h3>Add offline account <button class="iconbtn" data-close>${ic('x')}</button></h3>
    <div class="form"><label>Player name <input id="offName" maxlength="16" placeholder="Steve"></label>
    <div class="muted small">Offline accounts work in singleplayer and on offline-mode servers. You need a Microsoft account that owns Minecraft added first.</div></div>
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
async function newInstanceModal() {
  const st = { loader: 'fabric', icon: null, snaps: false };
  const m = modal(`<h3>Create new instance <button class="iconbtn" data-close>${ic('x')}</button></h3>
    <div class="form">
      <div class="row"><button id="niIcon" title="Choose icon">${instIcon(null, 72)}</button>
        <label style="flex:1">Name <input id="niName" placeholder="My Fabric world"></label></div>
      <label>Loader <div class="seg" id="niLoader">
        <button data-l="vanilla">Vanilla</button><button data-l="fabric" class="active">Fabric</button><button data-l="quilt">Quilt</button></div></label>
      <label>Game version <select id="niVer"><option>Loading...</option></select></label>
      <label class="switchrow" style="font-weight:400"><span>Show snapshots</span><input type="checkbox" id="niSnaps" style="width:auto"></label>
      <label id="niLvWrap">Loader version <select id="niLv"><option>Loading...</option></select></label>
      <div class="row"><span class="spacer"></span><button class="btn ghost sm" id="niImport">${ic('upload')} Import .mrpack modpack</button></div>
    </div>
    <div class="actions"><button class="btn" data-close>Cancel</button><button class="btn primary" id="niCreate">${ic('plus')} Create</button></div>`);
  const el = m.el;
  async function loadVersions() {
    try {
      const v = await api.call('versions:game', st.snaps);
      $('#niVer', el).innerHTML = v.versions.map((x) => `<option value="${esc(x.id)}">${esc(x.id)}${x.type !== 'release' ? ' (' + x.type + ')' : ''}</option>`).join('');
      await loadLoaders();
    } catch (e) { $('#niVer', el).innerHTML = `<option>Could not load versions</option>`; toast(e.message, 'err'); }
  }
  async function loadLoaders() {
    $('#niLvWrap', el).classList.toggle('hidden', st.loader === 'vanilla');
    if (st.loader === 'vanilla') return;
    const sel = $('#niLv', el);
    sel.innerHTML = '<option>Loading...</option>';
    try {
      const l = await api.call('versions:loader', st.loader, $('#niVer', el).value);
      sel.innerHTML = l.length ? l.map((x, i) => `<option value="${esc(x.version)}">${esc(x.version)}${i === 0 || x.stable ? '' : ' (beta)'}</option>`).join('')
        : `<option value="">${loaderName(st.loader)} is not available for this version</option>`;
      const firstStable = l.find((x) => x.stable);
      if (firstStable) sel.value = firstStable.version;
    } catch (e) { sel.innerHTML = '<option value="">Could not load</option>'; }
  }
  for (const b of $$('[data-l]', el)) b.onclick = () => {
    st.loader = b.dataset.l;
    $$('[data-l]', el).forEach((x) => x.classList.toggle('active', x === b));
    loadLoaders();
  };
  $('#niVer', el).onchange = loadLoaders;
  $('#niSnaps', el).onchange = (e) => { st.snaps = e.target.checked; loadVersions(); };
  $('#niIcon', el).onclick = async () => {
    const icon = await call('instances:pickIcon', null);
    if (icon) { st.icon = icon; $('#niIcon', el).innerHTML = instIcon({ icon }, 72); }
  };
  $('#niImport', el).onclick = async () => { m.close(); await importMrpack(); };
  $('#niCreate', el).onclick = async () => {
    const gameVersion = $('#niVer', el).value;
    const loaderVersion = st.loader === 'vanilla' ? null : $('#niLv', el).value;
    if (st.loader !== 'vanilla' && !loaderVersion) return toast(`${loaderName(st.loader)} isn't available for ${gameVersion}`, 'err');
    const name = $('#niName', el).value.trim() || `${loaderName(st.loader)} ${gameVersion}`;
    try {
      const inst = await call('instances:create', { name, gameVersion, loader: st.loader, loaderVersion, icon: st.icon });
      m.close();
      await refreshInstances();
      toast(`Created ${inst.name}`, 'ok');
      go({ page: 'instance', id: inst.id, tab: 'content' });
    } catch {}
  };
  loadVersions();
}

async function importMrpack() {
  try {
    const inst = await call('mr:importMrpack');
    if (inst) { await refreshInstances(); toast(`Imported ${inst.name}`, 'ok'); go({ page: 'instance', id: inst.id, tab: 'content' }); }
  } catch {}
}

// ---------- launching ----------
async function playToggle(id) {
  if (S.running.has(id)) return call('game:stop', id);
  if (!S.accounts.selected) { S.acctOpen = true; renderRight(); return toast('Add an account first (top right).', 'err'); }
  S.tasks.set('launch:' + id, { label: 'Preparing launch', done: 0, total: 0 });
  renderRight();
  try { await call('game:launch', id); } catch {} finally { S.tasks.delete('launch:' + id); renderRight(); }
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
  main.innerHTML = `
    ${recent.length ? `<h1>Jump in</h1><div class="jump">${recent.map((i) => `
      <div class="card"> ${instIcon(i, 56)}
        <div style="flex:1;cursor:pointer" data-open="${i.id}"><div class="t">${esc(i.name)}</div><div class="muted">${loaderName(i.loader)} ${esc(i.gameVersion)} · ${ago(i.lastPlayed)}</div></div>
        <button class="btn ${S.running.has(i.id) ? 'stop' : 'play'}" data-play="${i.id}">${ic(S.running.has(i.id) ? 'stop' : 'play')} ${S.running.has(i.id) ? 'Stop' : 'Play'}</button>
      </div>`).join('')}</div>` : ''}
    <h2 style="${recent.length ? '' : 'margin-top:0'}">Library</h2>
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
  if ($('#newBtn2')) $('#newBtn2').onclick = newInstanceModal;
  $('#impBtn').onclick = importMrpack;
  for (const el of $$('[data-open]')) el.onclick = (e) => { if (!e.target.closest('[data-play]')) go({ page: 'instance', id: el.dataset.open, tab: 'content' }); };
  for (const b of $$('[data-play]')) b.onclick = (e) => { e.stopPropagation(); playToggle(b.dataset.play); };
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
    <div class="inst-head">
      ${instIcon(inst, 72)}
      <div style="flex:1;min-width:0"><div class="t">${esc(inst.name)}</div>
        <div class="meta"><span>${ic('tag')} ${loaderName(inst.loader)} ${esc(inst.gameVersion)}${inst.loaderVersion ? ` <span class="muted small">(${esc(inst.loaderVersion)})</span>` : ''}</span>
        <span>${ic('timer')} ${fmtTime(inst.playTime)}</span><span>${ic('clock')} ${inst.lastPlayed ? 'Last played ' + ago(inst.lastPlayed) : 'Never played'}</span></div></div>
      <button class="btn ${running ? 'stop' : 'play'}" id="playBtn" style="padding:12px 22px;font-size:16px">${ic(running ? 'stop' : 'play')} ${running ? 'Stop' : 'Play'}</button>
      <button class="iconbtn" id="setBtn" title="Instance settings" style="border:1px solid var(--line);width:44px;height:44px">${ic('gear')}</button>
      <button class="iconbtn" id="moreBtn" title="More">${ic('dots')}</button>
    </div>
    <div class="tabs" id="instTabs">
      <button data-tab="content">${ic('box')} Content</button>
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
          <button class="toggle ${x.enabled ? 'on' : ''}" data-tog="${idx}" title="${x.enabled ? 'Disable' : 'Enable'}"></button>
          <button class="iconbtn" data-del="${idx}" title="Remove">${ic('trash')}</button>
          ${x.projectId ? `<button class="iconbtn" data-proj="${idx}" title="View project">${ic('ext')}</button>` : ''}
        </div></td></tr>`).join('')}</tbody></table>`;
    for (const b of $$('[data-tog]')) b.onclick = async () => {
      const x = list[+b.dataset.tog];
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

function logClass(l) { return /\[Epic Launcher\]/.test(l) ? 'epic' : /ERROR|Exception|FATAL/.test(l) ? 'err' : /WARN/.test(l) ? 'warn' : ''; }

async function renderLogsTab(inst) {
  const body = $('#instBody');
  body.innerHTML = `<div class="toolbar"><span class="muted">Live output from the game. Useful when a mod crashes.</span><span class="spacer"></span>
    <button class="btn sm" id="copyLog">${ic('copy')} Copy</button><button class="btn sm" id="openLogs">${ic('folder')} Logs folder</button>
    <button class="btn sm" id="openCrash">${ic('folder')} Crash reports</button></div><div id="logBox"></div>`;
  const lines = await api.call('game:logs', inst.id).catch(() => []);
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
      <span class="muted small">Leave on the default unless you run big modpacks. Default: ${g.memory} MB.</span></label>
    <label class="switchrow" style="font-weight:400"><span>Use the default memory from launcher settings</span><input type="checkbox" id="isMemDef" style="width:auto" ${inst.memory ? '' : 'checked'}></label>
    <label>Extra Java arguments <input id="isJvm" placeholder="${esc(g.jvmArgs || 'e.g. -XX:+UseG1GC')}" value="${esc(inst.jvmArgs || '')}"></label>
    <label>Custom Java path <input id="isJava" placeholder="Automatic (Epic Launcher downloads the right Java)" value="${esc(inst.javaPath || '')}"></label>
    <div class="row"><label style="flex:1">Window width <input id="isW" type="number" value="${inst.width || ''}" placeholder="${g.width}"></label>
      <label style="flex:1">Window height <input id="isH" type="number" value="${inst.height || ''}" placeholder="${g.height}"></label></div>
    <div class="card" style="padding:14px"><div style="font-weight:700;margin-bottom:6px">Version</div>
      <div class="muted">${loaderName(inst.loader)} ${esc(inst.gameVersion)}${inst.loaderVersion ? ' · loader ' + esc(inst.loaderVersion) : ''}</div>
      <button class="btn sm" id="isChangeVer" style="margin-top:10px">${ic('refresh')} Change version</button></div>
    <div class="row"><button class="btn primary" id="isSave">${ic('check')} Save</button><span class="spacer"></span>
      <button class="btn danger" id="isDel">${ic('trash')} Delete instance</button></div>
  </div>`;
  const lbl = () => { $('#isMemLbl').textContent = $('#isMemDef').checked ? `(default, ${g.memory} MB)` : `${$('#isMem').value} MB`; $('#isMem').disabled = $('#isMemDef').checked; };
  $('#isMem').oninput = lbl; $('#isMemDef').onchange = lbl; lbl();
  let icon = inst.icon;
  $('#isIcon').onclick = async () => { const i = await call('instances:pickIcon', null); if (i) { icon = i; $('#isIcon').innerHTML = instIcon({ icon }, 72); } };
  $('#isDel').onclick = () => deleteInstance(inst);
  $('#isChangeVer').onclick = () => changeVersionModal(inst);
  $('#isSave').onclick = async () => {
    await call('instances:update', inst.id, {
      name: $('#isName').value.trim() || inst.name, icon,
      memory: $('#isMemDef').checked ? null : +$('#isMem').value,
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
      <label>Loader <div class="seg">${['vanilla', 'fabric', 'quilt'].map((l) => `<button data-l="${l}" class="${l === inst.loader ? 'active' : ''}">${loaderName(l)}</button>`).join('')}</div></label>
      <label>Game version <select id="cvVer"></select></label>
      <label id="cvLvW">Loader version <select id="cvLv"></select></label></div>
    <div class="actions"><button class="btn" data-close>Cancel</button><button class="btn primary" id="cvOk">Save</button></div>`);
  const el = m.el;
  const v = await call('versions:game', false);
  $('#cvVer', el).innerHTML = v.versions.map((x) => `<option>${esc(x.id)}</option>`).join('');
  if (!v.versions.some((x) => x.id === inst.gameVersion)) $('#cvVer', el).insertAdjacentHTML('afterbegin', `<option>${esc(inst.gameVersion)}</option>`);
  $('#cvVer', el).value = inst.gameVersion;
  async function lv() {
    $('#cvLvW', el).classList.toggle('hidden', st.loader === 'vanilla');
    if (st.loader === 'vanilla') return;
    const l = await api.call('versions:loader', st.loader, $('#cvVer', el).value).catch(() => []);
    $('#cvLv', el).innerHTML = l.map((x) => `<option>${esc(x.version)}</option>`).join('') || '<option value="">Not available</option>';
    const s = l.find((x) => x.stable); if (s) $('#cvLv', el).value = s.version;
  }
  for (const b of $$('[data-l]', el)) b.onclick = () => { st.loader = b.dataset.l; $$('[data-l]', el).forEach((x) => x.classList.toggle('active', x === b)); lv(); };
  $('#cvVer', el).onchange = lv;
  lv();
  $('#cvOk', el).onclick = async () => {
    const loaderVersion = st.loader === 'vanilla' ? null : $('#cvLv', el).value;
    if (st.loader !== 'vanilla' && !loaderVersion) return toast('Loader not available for that version', 'err');
    await call('instances:update', inst.id, { gameVersion: $('#cvVer', el).value, loader: st.loader, loaderVersion });
    m.close(); await refreshInstances(); render();
  };
}

// ---------- discover ----------
const TYPES = [['mod', 'Mods'], ['modpack', 'Modpacks'], ['resourcepack', 'Resource Packs'], ['shader', 'Shaders']];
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
          ${r.type === 'mod' || r.type === 'modpack' ? `<div><div class="lbl">Loader</div><select id="fLoader" style="width:100%"><option value="">Any loader</option><option value="fabric">Fabric</option><option value="quilt">Quilt</option></select></div>` : ''}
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
    let res, installed = {};
    try {
      [res, installed] = await Promise.all([
        api.call('mr:search', { query: r.q || '', type: r.type, gameVersion: curGv || undefined, loader: curLoader || undefined, offset: (r.page_ - 1) * limit, limit, index: r.index }),
        inst ? api.call('mr:installed', inst.id) : Promise.resolve({}),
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
          <div class="row" style="flex-wrap:wrap;gap:6px">${(h.display_categories || h.categories || []).slice(0, 5).map((c) => `<span class="chip ${['fabric', 'quilt', 'forge', 'neoforge'].includes(c) ? 'loader' : ''}">${esc(c)}</span>`).join('')}</div></div>
        <div class="side">
          ${installed[h.project_id] ? `<button class="btn sm installed-btn" disabled>${ic('check')} Installed</button>`
            : `<button class="btn sm primary" data-inst-btn="${i}">${ic('download')} ${r.type === 'modpack' ? 'Install modpack' : 'Install'}</button>`}
          <div style="text-align:right"><div class="stat">${ic('download')} ${fmtNum(h.downloads)}</div><div class="stat">${ic('heart')} ${fmtNum(h.follows)}</div>
          <div class="muted small">${ago(h.date_modified)}</div></div>
        </div>
      </div>`).join('') : `<div class="empty card">No results. Try another search${inst ? ' or unlock the filters' : ''}.</div>`;
    for (const el of $$('[data-h]')) el.onclick = (e) => { if (!e.target.closest('button')) projectModal(hits[+el.dataset.h].project_id, inst && inst.id); };
    for (const b of $$('[data-inst-btn]')) b.onclick = (e) => { e.stopPropagation(); quickInstall(hits[+b.dataset.instBtn], inst, b); };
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

async function quickInstall(hit, inst, btn) {
  if (hit.project_type === 'modpack') return installModpack(hit.project_id, null, hit.title, btn);
  if (!inst) return pickInstanceAndInstall(hit.project_id, hit.title);
  await doInstall(inst.id, { projectId: hit.project_id }, hit.title, btn);
}

async function doInstall(instId, ref, title, btn) {
  if (btn) { btn.disabled = true; btn.innerHTML = `${ic('refresh')} Installing...`; }
  S.tasks.set('install', { label: `Installing ${title}`, done: 0, total: 0 });
  renderRight();
  try {
    const list = await call('mr:install', instId, ref);
    toast(list.length > 1 ? `Installed ${list[0]} + ${list.length - 1} dependenc${list.length > 2 ? 'ies' : 'y'}` : `Installed ${title}`, 'ok');
    if (btn) { btn.className = 'btn sm installed-btn'; btn.innerHTML = `${ic('check')} Installed`; }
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

function pickInstanceAndInstall(projectId, title, versionId) {
  const m = modal(`<h3>Install ${esc(title)} to... <button class="iconbtn" data-close>${ic('x')}</button></h3>
    ${S.instances.length ? `<div class="vlist">${S.instances.map((i) => `<div class="vitem">${instIcon(i, 36)}<div style="flex:1"><div class="t">${esc(i.name)}</div><div class="muted small">${loaderName(i.loader)} ${esc(i.gameVersion)}</div></div>
      <button class="btn sm primary" data-pi="${esc(i.id)}">Install</button></div>`).join('')}</div>`
      : `<div class="empty">You have no instances yet.<br><button class="btn primary" style="margin-top:10px" id="pkNew">${ic('plus')} Create one</button></div>`}`);
  if ($('#pkNew', m.el)) $('#pkNew', m.el).onclick = () => { m.close(); newInstanceModal(); };
  for (const b of $$('[data-pi]', m.el)) b.onclick = () => doInstall(b.dataset.pi, { projectId, versionId }, title, b);
}

async function projectModal(projectId, instId) {
  const m = modal(`<div class="empty">Loading...</div>`, { wide: true });
  try {
    const inst = instId ? S.instances.find((i) => i.id === instId) : null;
    const p = await api.call('mr:project', projectId);
    const opts = inst ? { gameVersions: [inst.gameVersion], loaders: p.project_type === 'mod' && inst.loader !== 'vanilla' ? (inst.loader === 'quilt' ? ['quilt', 'fabric'] : [inst.loader]) : undefined } : {};
    const versions = await api.call('mr:versions', projectId, opts);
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
      else { m.close(); pickInstanceAndInstall(p.id, p.title, v.id); }
    };
  } catch (e) { m.el.innerHTML = `<div class="empty">Could not load project.<br>${esc(e.message)}</div><div class="actions"><button class="btn" data-close>Close</button></div>`; $('[data-close]', m.el).onclick = m.close; }
}

// ---------- settings ----------
async function pageSettings() {
  const s = await api.call('settings:get');
  const info = await api.call('app:info');
  $('#main').innerHTML = `<h1>Settings</h1>
    <div class="form">
      <div class="card" style="padding:16px;display:grid;gap:16px">
        <div style="font-weight:800;font-size:16px">Java and memory</div>
        <label>Default memory: <span id="memLbl"></span><input type="range" id="sMem" min="1024" max="${Math.max(4096, info.totalMem || 16384)}" step="256" value="${s.memory}">
          <span class="muted small">4096 MB is good for most mod setups. Don't use more than half your PC's RAM.</span></label>
        <label>Extra Java arguments <input id="sJvm" value="${esc(s.jvmArgs)}" placeholder="e.g. -XX:+UseG1GC"></label>
        <label>Custom Java path <input id="sJava" value="${esc(s.javaPath)}" placeholder="Automatic (recommended)"><span class="muted small">Leave empty and Epic Launcher downloads the right Java for each Minecraft version.</span></label>
      </div>
      <div class="card" style="padding:16px;display:grid;gap:16px">
        <div style="font-weight:800;font-size:16px">Game window</div>
        <div class="row"><label style="flex:1">Width <input id="sW" type="number" value="${s.width}"></label><label style="flex:1">Height <input id="sH" type="number" value="${s.height}"></label></div>
        <label class="switchrow" style="font-weight:400"><span>Hide the launcher while playing</span><input type="checkbox" id="sClose" style="width:auto" ${s.closeOnLaunch ? 'checked' : ''}></label>
      </div>
      <div class="row"><button class="btn primary" id="sSave">${ic('check')} Save settings</button></div>
      <div class="card" style="padding:16px"><div style="font-weight:800;font-size:16px;margin-bottom:8px">About</div>
        <div class="muted">Epic Launcher v${esc(info.version)}. Mods and packs come from Modrinth. Not affiliated with Mojang or Microsoft.</div>
        <div class="muted small" style="margin-top:6px">Data folder: ${esc(info.dataDir)}</div>
        <button class="btn sm" id="sData" style="margin-top:10px">${ic('folder')} Open data folder</button></div>
    </div>`;
  const lbl = () => ($('#memLbl').textContent = `${$('#sMem').value} MB`);
  $('#sMem').oninput = lbl; lbl();
  $('#sData').onclick = () => call('shell:openData');
  $('#sSave').onclick = async () => {
    await call('settings:set', { memory: +$('#sMem').value, jvmArgs: $('#sJvm').value.trim(), javaPath: $('#sJava').value.trim(), width: +$('#sW').value || 854, height: +$('#sH').value || 480, closeOnLaunch: $('#sClose').checked });
    toast('Settings saved', 'ok');
  };
}

// ---------- render / events ----------
async function refreshInstances() {
  try { S.instances = await api.call('instances:list'); } catch {}
  renderSidebar();
}

async function render() {
  renderSidebar();
  renderCrumbs();
  renderRunningPill();
  const p = S.route.page;
  $('#main').scrollTop = 0;
  if (p === 'home') await pageHome();
  else if (p === 'instance') await pageInstance();
  else if (p === 'discover') await pageDiscover();
  else if (p === 'settings') await pageSettings();
  renderCrumbs();
}

api.onProgress((p) => {
  if (p.done === true) S.tasks.delete(p.task);
  else S.tasks.set(p.task, { label: p.label, done: p.done, total: p.total });
  renderRight();
});
api.onLog(({ id, line }) => {
  if (S.route.page === 'instance' && S.route.id === id && (S.route.tab || 'content') === 'logs') {
    const box = $('#logBox');
    if (!box) return;
    if (box.firstChild && box.firstChild.classList && box.firstChild.classList.contains('muted')) box.innerHTML = '';
    const stick = box.scrollTop + box.clientHeight >= box.scrollHeight - 30;
    const d = document.createElement('div');
    d.className = logClass(line); d.textContent = line; box.appendChild(d);
    if (stick) box.scrollTop = box.scrollHeight;
  }
});
api.onGameState(async ({ id, running, code }) => {
  if (running) S.running.add(id); else S.running.delete(id);
  if (!running && code && code !== 0 && code !== 143 && code !== 1) toast('The game crashed. Check the Logs tab for details.', 'err');
  await refreshInstances();
  renderRunningPill();
  renderRight();
  if (S.route.page === 'home' || (S.route.page === 'instance' && S.route.id === id && S.route.tab !== 'logs')) render();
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
  if (S.route.page !== 'instance') return toast('Open an instance first, then drop mods on it.', 'err');
  const kind = S.route.kind || 'mod';
  const ok = files.filter((f) => (kind === 'mod' ? /\.jar$/i : /\.zip$/i).test(f));
  if (!ok.length) return toast(kind === 'mod' ? 'Mods must be .jar files' : 'Packs must be .zip files', 'err');
  const added = await call('content:addFiles', S.route.id, kind, ok);
  toast(`Added ${added.length} file(s)`, 'ok');
  render();
});

(async function init() {
  setupChrome();
  try { S.accounts = await api.call('accounts:list'); } catch {}
  try { (await api.call('game:running')).forEach((id) => S.running.add(id)); } catch {}
  await refreshInstances();
  renderRight();
  render();
})();
