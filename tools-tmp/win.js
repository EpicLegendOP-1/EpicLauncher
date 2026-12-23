// temporary check: the locked mod on Windows, with the launcher's own code and spaces in the data path
const path = require('path'), fs = require('fs'), Module = require('module'), cp = require('child_process');
const [, , ver, mode] = process.argv; const T = process.env.RUNNER_TEMP;
const data = path.join(T, 'Epic Test Player', 'App Data'); fs.mkdirSync(data, { recursive: true });
const load = Module._load;
Module._load = function (r, ...a) { return r === 'electron' ? { app: { getPath: () => data, getVersion: () => '1.4.4' }, net: { fetch } } : load.call(this, r, ...a); };
const S = '../src/main/';
const launch = require(S + 'launch'), versions = require(S + 'versions'), instances = require(S + 'instances'), ingame = require(S + 'ingame'), modrinth = require(S + 'modrinth'), ticket = require(S + 'ticket'), { P } = require(S + 'paths');
const wait = (ms) => new Promise((r) => setTimeout(r, ms));
const ps = (s) => { try { return cp.execFileSync('powershell', ['-NoProfile', '-Command', s], { maxBuffer: 1e8 }).toString().trim(); } catch (e) { return 'ERR ' + e.message; } };
(async () => {
  const loader = ver === '26.2' ? 'fabric' : 'legacyfabric', run = path.join(P.root, '.run');
  let inst = instances.create({ name: 'my test', gameVersion: ver, loader, loaderVersion: (await versions.listLoaderVersions(loader, ver))[0].version });
  const mods = path.join(inst.dir, 'mods');
  fs.writeFileSync(path.join(inst.dir, 'options.txt'), 'onboardAccessibility:false\nnarrator:0\npauseOnLostFocus:false\n');
  fs.copyFileSync(ingame.pickJar(ver), path.join(mods, 'epiclauncher-mod.jar')); // 1.4.3 left this, or a player copied it
  let mod = null, env = { GALLIUM_DRIVER: 'llvmpipe' };
  if (mode === 'epic') {
    ingame.tidy([]);
    mod = await ingame.prepareMod(inst, modrinth, console.log);
    Object.assign(env, { EPIC_BRIDGE_FILE: path.join(P.root, 'bridge.json'), EPIC_TICKET: ticket.create() });
  } else if (loader === 'fabric') await modrinth.install(inst.id, { projectId: 'P7dR8mSH' });
  const plan = await launch.prepareLaunch(inst, { name: 'EpicTester', uuid: 'aea88c65-bc79-3abc-8692-c48e4ad9a010', accessToken: '0', type: 'offline' }, { memory: 2048 }, () => {});
  plan.args = ingame.javaArgs(plan.args, mod);
  const dll = path.join(T, 'mesa', 'x64'); for (const f of fs.readdirSync(dll)) if (/\.dll$/.test(f)) fs.copyFileSync(path.join(dll, f), path.join(path.dirname(plan.javaPath), f));
  console.log('mods folder:', fs.readdirSync(mods), '\nargs:', plan.args.filter((a) => /addMods/.test(a)));
  let code = 'running'; const lines = [];
  const p = launch.startProcess(plan, (l) => lines.push(l), (c) => { code = c; ingame.release(mod); }, env);
  const want = mode === 'epic' ? /Epic Client loaded with \d+ mods/ : /Created: .*(gui|textures).*atlas/;
  for (let i = 0; i < 100 && code === 'running' && !lines.some((l) => want.test(l)); i++) await wait(1000);
  await wait(35000);
  console.log('exit =', code, '| folder attributes:', fs.existsSync(run) ? cp.execFileSync('attrib', [run]).toString().trim() : 'no .run', '| copies while playing:', fs.existsSync(run) ? fs.readdirSync(run).length : 0);
  const jpg = path.join(T, 's.jpg');
  ps(`Add-Type -AssemblyName System.Windows.Forms,System.Drawing; $b=[System.Windows.Forms.Screen]::PrimaryScreen.Bounds; $i=New-Object System.Drawing.Bitmap $b.Width,$b.Height; [System.Drawing.Graphics]::FromImage($i).CopyFromScreen(0,0,0,0,$i.Size); $i.Save('${jpg}',[System.Drawing.Imaging.ImageFormat]::Jpeg)`);
  const loaded = lines.some((l) => /Epic Client loaded with/.test(l));
  console.log(lines.filter((l) => /Epic Client|epiclauncher|provided mod path|FATAL|Exception/.test(l)).slice(0, 25).join('\n'));
  if (code !== 'running') console.log(lines.slice(-40).join('\n'));
  if (fs.existsSync(jpg)) console.log('IMG' + fs.readFileSync(jpg).toString('base64').replace(/.{1,3000}/g, '\nB64:$&') + '\nEND');
  const alive = code === 'running';
  launch.killProcess(p.pid); await wait(5000);
  const left = fs.existsSync(run) ? fs.readdirSync(run).length : 0;
  const ok = alive && loaded === (mode === 'epic') && left === 0;
  console.log(`RESULT ${ver} ${mode}: loaded=${loaded} stayed open=${alive} copies left after closing=${left} -> ${ok ? 'PASS' : 'FAIL'}`);
  process.exit(ok ? 0 : 1);
})().catch((e) => { console.log('RESULT ERROR', e.stack); process.exit(1); });
