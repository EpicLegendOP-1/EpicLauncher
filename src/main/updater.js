const { app } = require('electron');
const { UA } = require('./net');

const REPO = 'EpicLegendOP-1/EpicLauncher';
const fs = require('fs');
const path = require('path');
const isPortable = !!process.env.PORTABLE_EXECUTABLE_FILE;
// The .deb build ships resources/package-type = "deb", so the launcher can download and install updates itself.
const isDeb = (() => { try { return process.platform === 'linux' && fs.readFileSync(path.join(process.resourcesPath, 'package-type'), 'utf8').trim() === 'deb'; } catch { return false; } })();

function newer(a, b) {
  const pa = a.replace(/^v/, '').split('.').map(Number), pb = b.replace(/^v/, '').split('.').map(Number);
  for (let i = 0; i < 3; i++) { if ((pa[i] || 0) > (pb[i] || 0)) return true; if ((pa[i] || 0) < (pb[i] || 0)) return false; }
  return false;
}

/** send(event) where event = {state:'available'|'downloading'|'ready'|'none'|'error', version, url, percent} */
function init(send) {
  if (!app.isPackaged) return { check: async () => ({ state: 'none', dev: true }), install: () => {} };

  if (isPortable || (process.platform !== 'win32' && !isDeb)) {
    const check = async () => {
      try {
        const r = await fetch(`https://api.github.com/repos/${REPO}/releases/latest`, { headers: { 'User-Agent': UA, Accept: 'application/vnd.github+json' } });
        if (!r.ok) return { state: 'none' };
        const rel = await r.json();
        if (newer(rel.tag_name, app.getVersion())) {
          const want = process.platform === 'linux' ? /\.deb$/i : /portable\.exe$/i;
          const asset = (rel.assets || []).find((a) => want.test(a.name));
          const ev = { state: 'available', version: rel.tag_name.replace(/^v/, ''), url: asset ? asset.browser_download_url : rel.html_url, portable: true };
          send(ev);
          return ev;
        }
      } catch {}
      return { state: 'none' };
    };
    setTimeout(check, 4000);
    setInterval(check, 2 * 60 * 1000);
    return { check, install: () => {} };
  }

  const { autoUpdater } = require('electron-updater');
  autoUpdater.autoDownload = true;
  // On Linux the install asks for a password, so only install when the player presses Restart to update.
  autoUpdater.autoInstallOnAppQuit = !isDeb;
  let last = { state: 'none' };
  const emit = (e) => { last = e; send(e); };
  autoUpdater.on('update-available', (i) => emit({ state: 'downloading', version: i.version, percent: 0 }));
  autoUpdater.on('download-progress', (p) => emit({ state: 'downloading', version: last.version, percent: Math.round(p.percent) }));
  autoUpdater.on('update-downloaded', (i) => emit({ state: 'ready', version: i.version }));
  autoUpdater.on('error', (e) => {
    console.warn('updater', e && e.message);
    if (last.state === 'installing') emit({ state: 'ready', version: last.version, error: (e && e.message) || 'Update failed' });
  });
  const check = async () => {
    if (['downloading', 'ready', 'installing'].includes(last.state)) return last;
    try { await autoUpdater.checkForUpdates(); } catch {}
    return last;
  };
  setTimeout(check, 4000);
  setInterval(check, 2 * 60 * 1000);
  return { check, install: () => {
    // Not silent: Windows shows the "Installing Epic Launcher" window, then reopens the launcher.
    // On Linux this asks for the password, installs the new .deb and relaunches.
    emit({ state: 'installing', version: last.version });
    setTimeout(() => autoUpdater.quitAndInstall(false, true), 400);
  } };
}

module.exports = { init };
