// temporary check: starts old Minecraft versions on Windows the way the launcher does
const path = require('path'), fs = require('fs'), Module = require('module'), cp = require('child_process');
const data = path.join(process.env.RUNNER_TEMP, 'data');
fs.mkdirSync(data, { recursive: true });
const load = Module._load;
Module._load = function (r, ...a) { return r === 'electron' ? { app: { getPath: () => data, getVersion: () => '1.4.1' } } : load.call(this, r, ...a); };
const hide = cp.spawn; let flag = true;
cp.spawn = (c, a, o) => hide(c, a, { ...o, windowsHide: flag });
const launch = require('../src/main/launch.js');
const versions = require('../src/main/versions.js');
const out = path.join(process.env.RUNNER_TEMP, 'out'); fs.mkdirSync(out, { recursive: true });
const wait = (ms) => new Promise((r) => setTimeout(r, ms));
const ps = (s) => { try { return cp.execFileSync('powershell', ['-NoProfile', '-Command', s]).toString().trim(); } catch (e) { return 'ERR ' + e.message; } };
(async () => {
  const CASES = [['1.8.9', 'vanilla', true, null], ['1.8.9', 'vanilla', false, null], ['1.8.9', 'legacyfabric', true, 'old'], ['1.8.9', 'legacyfabric', false, 'old'], ['1.8.9', 'legacyfabric', false, 'new'], ['1.7.10', 'vanilla', true, null], ['1.7.10', 'vanilla', false, null]];
  for (const [ver, loader, hidden, jar] of CASES) {
    const id = `${ver}-${loader}-${hidden ? 'hide' : 'show'}-${jar || 'none'}`;
    try {
      const dir = path.join(data, 'inst', id); fs.mkdirSync(path.join(dir, 'mods'), { recursive: true });
      if (jar) fs.copyFileSync(path.join(process.env.RUNNER_TEMP, jar + '.jar'), path.join(dir, 'mods', 'epic.jar'));
      let lv = null;
      if (loader !== 'vanilla') lv = (await versions.listLoaderVersions(loader, ver))[0].version;
      const inst = { id, dir, gameVersion: ver, loader, loaderVersion: lv };
      const acc = { name: 'EpicTester', uuid: 'aea88c65-bc79-3abc-8692-c48e4ad9a010', accessToken: '0', type: 'offline' };
      const plan = await launch.prepareLaunch(inst, acc, { memory: 2048 }, () => {});
      const bin = path.dirname(plan.javaPath);
      for (const f of fs.readdirSync(path.join(process.env.RUNNER_TEMP, 'mesa', 'x64'))) if (/\.dll$/.test(f)) fs.copyFileSync(path.join(process.env.RUNNER_TEMP, 'mesa', 'x64', f), path.join(bin, f));
      flag = hidden; let code = 'running'; const lines = [];
      const p = launch.startProcess(plan, (l) => lines.push(l), (c) => { code = c; }, { GALLIUM_DRIVER: 'llvmpipe' });
      await wait(50000);
      const win = ps(`Get-Process -Id ${p.pid} | % { "handle=" + $_.MainWindowHandle + " title=" + $_.MainWindowTitle }`);
      ps(`Add-Type -AssemblyName System.Windows.Forms,System.Drawing; $b=[System.Windows.Forms.Screen]::PrimaryScreen.Bounds; $i=New-Object System.Drawing.Bitmap $b.Width,$b.Height; [System.Drawing.Graphics]::FromImage($i).CopyFromScreen(0,0,0,0,$i.Size); $i.Save('${path.join(out, id + '.png')}')`);
      console.log(`== ${id} loader=${lv} exit=${code} window: ${win}`);
      fs.writeFileSync(path.join(out, id + '.log'), lines.join('\n'));
      console.log(lines.slice(-12).join('\n'));
      launch.killProcess(p.pid); await wait(2000);
    } catch (e) { console.log(`== ${id} FAILED ${e.stack}`); }
  }
  process.exit(0);
})();
