/* Epic Admin Panel renderer */
const $ = (s, el = document) => el.querySelector(s);
const $$ = (s, el = document) => [...el.querySelectorAll(s)];
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const call = (...a) => window.admin.call(...a);

const S = { me: null, players: [], filter: 'all', q: '', sel: null, detail: null, lastLoad: 0, now: Date.now() };

function toast(msg) {
  const t = $('#toast'); t.textContent = msg; t.classList.add('show');
  clearTimeout(toast.t); toast.t = setTimeout(() => t.classList.remove('show'), 3000);
}
function ago(t) {
  if (!t) return 'never';
  const s = Math.max(0, Math.round((S.now - t) / 1000));
  if (s < 60) return 'just now';
  const m = Math.round(s / 60); if (m < 60) return `${m} min ago`;
  const h = Math.round(m / 60); if (h < 48) return `${h} h ago`;
  return `${Math.round(h / 24)} days ago`;
}
function dur(sec) {
  sec = sec || 0;
  const h = Math.floor(sec / 3600), m = Math.round((sec % 3600) / 60);
  return h ? `${h} h ${m} min` : `${m} min`;
}
const head = (a, size = 40) => `https://mc-heads.net/avatar/${encodeURIComponent((a && (a.type === 'msa' ? a.uuid : a.name)) || 'MHF_Steve')}/${size}`;
const typeBadge = (a) => a ? `<span class="badge ${a.type === 'msa' ? 'msa' : 'off'}">${a.type === 'msa' ? 'Microsoft' : 'Offline account'}</span>` : '';
const playLabel = (g) => `${esc(g.instance)} <span class="muted">(${esc(g.gameVersion)} ${esc(g.loader)})</span>`;
function hl(text) {
  const t = esc(text);
  if (!S.q) return t;
  const i = t.toLowerCase().indexOf(esc(S.q).toLowerCase());
  return i < 0 ? t : `${t.slice(0, i)}<mark>${t.slice(i, i + esc(S.q).length)}</mark>${t.slice(i + esc(S.q).length)}`;
}

const fmtUuid = (u) => (/^[a-f0-9]{32}$/i.test(u || '') ? u.replace(/^(.{8})(.{4})(.{4})(.{4})(.{12})$/, '$1-$2-$3-$4-$5') : u);
// player heads come from mc-heads.net; show the Epic logo if one can't load
document.addEventListener('error', (e) => { const t = e.target; if (t.tagName === 'IMG' && !t.dataset.fb) { t.dataset.fb = '1'; t.src = 'icon.png'; } }, true);

// ---------- sign in ----------
async function signIn() {
  $('#loginErr').textContent = '';
  $('#signIn').disabled = true; $('#signIn').textContent = 'Signing in…';
  try {
    S.me = await call('signIn', { username: $('#lUser').value, password: $('#lPass').value, creation: $('#lCreation').value, mouseName: $('#lMouseName').value, mouseModel: $('#lMouseModel').value });
    $('#lPass').value = '';
    enter();
  } catch (e) { $('#loginErr').textContent = e.message; }
  $('#signIn').disabled = false; $('#signIn').textContent = 'Sign in';
}
function enter() {
  $('#login').classList.add('hidden');
  $('#app').classList.remove('hidden');
  $('#me').innerHTML = `<img src="https://mc-heads.net/avatar/${esc(S.me.name)}/26" alt="">${esc(S.me.name)}`;
  load();
}
function toLogin(msg) {
  S.me = null;
  $('#app').classList.add('hidden');
  $('#login').classList.remove('hidden');
  $('#loginErr').textContent = msg || '';
}

// ---------- data ----------
async function load() {
  try {
    const r = await call('players');
    S.players = r.players; S.now = r.now; S.lastLoad = Date.now();
    renderStats(); renderList();
    if (S.sel) loadDetail(S.sel, true);
  } catch (e) {
    if (e.status === 401) return toLogin('Your sign in expired. Sign in again.');
    toast(e.message);
  }
}
async function loadDetail(id, quiet) {
  S.sel = id;
  renderList();
  if (!quiet) $('#detail').innerHTML = '<div class="empty">Loading…</div>';
  try { S.detail = await call('player', id); renderDetail(); } catch (e) {
    if (e.status === 404) { S.sel = null; $('#detail').innerHTML = '<div class="empty">This player was removed.</div>'; return; }
    if (!quiet) $('#detail').innerHTML = `<div class="empty">${esc(e.message)}</div>`;
  }
}

// ---------- render ----------
function renderStats() {
  const P = S.players;
  const online = P.filter((p) => p.online).length;
  const playing = P.filter((p) => p.playing.length).length;
  const mods = P.reduce((n, p) => n + p.modCount, 0);
  $('#stats').innerHTML = [
    ['Players', P.length, ''], ['Online now', online, 'on'], ['Playing now', playing, 'play'], ['Mods installed', mods, ''],
  ].map(([l, n, c]) => `<div class="stat ${c}"><div class="n">${n}</div><div class="l">${l}</div></div>`).join('');
}
function visible() {
  const q = S.q.toLowerCase();
  return S.players.filter((p) => {
    if (S.filter === 'online' && !p.online) return false;
    if (S.filter === 'offline' && p.online) return false;
    if (S.filter === 'playing' && !p.playing.length) return false;
    if (!q) return true;
    return ((p.account && p.account.name) || '').toLowerCase().includes(q) || (p.search || '').includes(q) || (p.os || '').toLowerCase().includes(q);
  });
}
function renderList() {
  const list = visible();
  $('#list').innerHTML = list.length ? list.map((p) => {
    const a = p.account;
    const sub = p.playing.length ? `<span class="playing">Playing</span> ${playLabel(p.playing[0])}`
      : p.online ? 'Online in the launcher' : `Last seen ${ago(p.lastSeen)}`;
    return `<div class="prow ${S.sel === p.id ? 'sel' : ''}" data-id="${p.id}">
      <div class="avwrap"><img class="av" src="${head(a)}" alt=""><span class="dot ${p.online ? 'on' : ''}"></span></div>
      <div style="min-width:0"><div class="pname">${hl(a ? a.name : 'No account')} ${typeBadge(a)}</div><div class="psub">${sub}</div></div>
      <div class="pright"><b>${p.instanceCount}</b> instances · <b>${p.modCount}</b> mods<br>v${esc(p.launcherVersion)} · ${esc((p.os || '').split(' ')[0])}</div>
    </div>`;
  }).join('') : `<div class="empty">${S.players.length ? 'No players match.' : 'No players yet. They show up here once they open Epic Launcher 1.3.12 or newer.'}</div>`;
  for (const r of $$('.prow')) r.onclick = () => loadDetail(r.dataset.id);
}
function renderDetail() {
  const p = S.detail, a = p.account;
  const open = new Set($$('.inst[open]').map((d) => d.dataset.k));
  const live = new Set(p.playing.map((g) => g.instance));
  const q = S.q.toLowerCase();
  const inst = [...p.instances].sort((x, y) => (live.has(y.name) - live.has(x.name)) || ((y.lastPlayed || 0) - (x.lastPlayed || 0)));
  $('#detail').innerHTML = `
    <div class="dhead"><img src="${head(a, 64)}" alt="">
      <div style="flex:1"><h2>${esc(a ? a.name : 'No account')} ${typeBadge(a)}</h2>
        <div class="status"><span class="dot ${p.online ? 'on' : ''}"></span>${p.playing.length ? `Playing ${playLabel(p.playing[0])} for ${dur((S.now - p.playing[0].since) / 1000)}` : p.online ? 'Online in the launcher' : `Offline · last seen ${ago(p.lastSeen)}`}</div></div>
      <button class="btn sm danger" id="forget" title="Delete everything stored about this player">Remove</button></div>
    <div class="kv">
      <div><span>Minecraft UUID</span><b>${esc(a ? fmtUuid(a.uuid) : '-')}</b></div>
      <div><span>Launcher</span><b>Epic Launcher ${esc(p.launcherVersion)}</b></div>
      <div><span>System</span><b>${esc(p.os)}</b></div>
      <div><span>First seen</span><b>${new Date(p.firstSeen).toLocaleString()}</b></div>
      <div><span>Last seen</span><b>${new Date(p.lastSeen).toLocaleString()}</b></div>
      <div><span>Total play time</span><b>${dur(p.instances.reduce((n, i) => n + (i.playTime || 0), 0))}</b></div>
    </div>
    <div class="sec"><h3><span>Instances (${p.instances.length}) · ${p.modCount} mods</span><span class="small" style="text-transform:none;letter-spacing:0">${p.instancesAt ? 'updated ' + ago(p.instancesAt) : ''}</span></h3>
      ${inst.length ? inst.map((i, n) => {
        const k = i.name + '|' + n;
        const mods = [...i.mods].sort((x, y) => String(x.title).localeCompare(String(y.title)));
        const hit = q && mods.some((m) => String(m.title).toLowerCase().includes(q));
        return `<details class="inst ${live.has(i.name) ? 'live' : ''}" data-k="${esc(k)}" ${open.has(k) || hit ? 'open' : ''}>
          <summary><div><div class="iname">${hl(i.name)} ${live.has(i.name) ? '<span class="badge msa" style="color:#86efac;border-color:#14532d">Playing</span>' : ''}</div>
            <div class="imeta">Minecraft ${esc(i.gameVersion)} · played ${dur(i.playTime)}${i.lastPlayed ? ' · last ' + ago(i.lastPlayed) : ''}</div></div>
            <div style="text-align:right"><span class="loader">${esc(i.loader)}${i.loaderVersion ? ' ' + esc(i.loaderVersion) : ''}</span><div class="imeta">${mods.length} mods</div></div></summary>
          <div class="mods">${mods.length ? mods.map((m) => `<div class="mod ${m.enabled ? '' : 'dis'}"><span class="t">${hl(m.title)}</span><span class="v">${esc(m.version)}</span></div>`).join('') : '<div class="nomods">No mods</div>'}</div>
        </details>`;
      }).join('') : '<div class="muted">No instances yet.</div>'}
    </div>`;
  $('#forget').onclick = async () => {
    if (!confirm(`Remove ${a ? a.name : 'this player'} from the panel? If their launcher is still sharing, they'll show up again next time it's open.`)) return;
    try { await call('forget', p.id); S.sel = null; S.detail = null; $('#detail').innerHTML = '<div class="empty">Removed.</div>'; load(); } catch (e) { toast(e.message); }
  };
}

// ---------- wiring ----------
$('#loginForm').onsubmit = (e) => { e.preventDefault(); signIn(); };
$('#signOut').onclick = async () => { await call('signOut'); toLogin(); };
$('#refreshBtn').onclick = () => { load(); toast('Refreshed'); };
$('#search').oninput = (e) => { S.q = e.target.value.trim(); renderList(); if (S.detail) renderDetail(); };
for (const b of $$('#filter button')) b.onclick = () => { $$('#filter button').forEach((x) => x.classList.toggle('on', x === b)); S.filter = b.dataset.f; renderList(); };
setInterval(() => { if (S.me) load(); }, 15000);
setInterval(() => { if (S.me && S.lastLoad) $('#refreshInfo').textContent = `Live · updated ${Math.round((Date.now() - S.lastLoad) / 1000)}s ago`; }, 1000);

(async () => {
  try { S.me = await call('resume'); } catch {}
  if (S.me) enter();
})();
