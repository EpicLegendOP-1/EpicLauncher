// Minecraft with and without the setting, while other programs work
require('./electron');
const fs = require('fs'), os = require('os'), path = require('path'), { spawn } = require('child_process');
const quiet = require('../src/main/quiet'), T = process.env.EPIC_TEST_DIR, wait = (s) => new Promise((r) => setTimeout(r, s * 1000));
const cmd = async (...l) => { fs.rmSync(path.join(T, 'out'), { force: true }); fs.writeFileSync(path.join(T, 'c.tmp'), l.join('\n')); fs.renameSync(path.join(T, 'c.tmp'), path.join(T, 'cmd')); for (let i = 0; i < 100; i++) { await wait(0.2); try { const o = fs.readFileSync(path.join(T, 'out'), 'utf8'); if (o.trim().split('\n').length >= l.length) return o; } catch {} } return '(no answer)'; };
const lines = () => { try { return fs.readFileSync(path.join(T, 'fps'), 'utf8').trim().split('\n').map((l) => l.split(' ').map(Number)); } catch { return []; } };
(async () => {
  for (let i = 0; i < 400; i++) { if (/screen=.*Title/.test(await cmd('state'))) break; await wait(2); }
  for (const c of ['newworld', 'cheats', 'flat', 'create']) { console.log(await cmd(c)); await wait(4); }
  for (let i = 0; i < 60 && !/level=true screen=null/.test(await cmd('state')); i++) await wait(2);
  console.log(await cmd('chat gamemode creative', 'chat time set noon', ...Array.from({ length: 30 }, (_, i) => `chat summon mannequin ${(i % 6) * 2 - 5} ~ ${4 + Math.floor(i / 6) * 3} {immovable:1b,equipment:{mainhand:{id:"diamond_sword"},chest:{id:"diamond_chestplate"},head:{id:"iron_helmet"}}}`), 'chat tp @s 0 ~ 0 0 5'));
  const java = require('child_process').execFileSync('tasklist', ['/FI', 'IMAGENAME eq java.exe', '/FO', 'CSV', '/NH']).toString().match(/"\d+"(?=,")/g).map((x) => +x.slice(1, -1));
  for (const p of java) { try { console.log('java', p, os.getPriority(p)); os.setPriority(p, 0); console.log('now', os.getPriority(p)); } catch (e) { console.log(p, e.code); } }
  await wait(60);
  console.log(await cmd('state'), os.cpus().length, 'processors');
  const dir = path.join(process.env.RUNNER_TEMP, 'apps'); fs.mkdirSync(dir, { recursive: true });
  const exe = path.join(dir, 'avgui.exe'), dc = path.join(dir, 'Discord.exe'); fs.copyFileSync(process.execPath, exe); fs.copyFileSync(process.execPath, dc);
  const game = java.find((p) => { try { return os.getPriority(p) === 0; } catch { return false; } }) && java;
  const part = async (name) => { const n = lines().length; await wait(26); const l = lines().slice(n + 1); const f = l.map((x) => x[1]).sort((a, b) => a - b); console.log(`RESULT ${name.padEnd(34)} average ${Math.round(f.reduce((a, b) => a + b, 0) / f.length)} FPS, lowest 5 seconds ${f[0]}`); };
  await part('nothing else open');
  const c = os.cpus().length;
  for (const [what, n] of [['antivirus on half the processors', c / 2], ['antivirus on all processors', c]]) {
    const load = Array.from({ length: n }, () => spawn(exe, [path.join(__dirname, 'busy.js'), '100'], { stdio: 'ignore' }));
    const voice = spawn(dc, [path.join(__dirname, 'voice.js')], { stdio: ['pipe', 'pipe', 'inherit'] }); let late = ''; voice.stdout.on('data', (d) => { late += d; }); await wait(3);
    for (const mode of ['off', 'on', 'game only', 'off', 'on', 'game only']) {
      quiet.watch(() => game);
      if (mode !== 'off') { quiet.start({ quiet: true }, console.log); for (let i = 0; i < 120 && os.getPriority(voice.pid) !== -7; i++) await wait(0.5); if (mode === 'game only') os.setPriority(voice.pid, 0); }
      late = ''; voice.stdin.write('r\n'); console.log('levels', game.map((p) => os.getPriority(p)), 'voice', os.getPriority(voice.pid));
      await part(`${what}, ${mode}`); late = ''; voice.stdin.write('r\n'); await wait(0.5); console.log(`RESULT    voice ${late.trim()}`);
      if (mode === 'game only') os.setPriority(voice.pid, -7); await quiet.stop();
      console.log('back to', game.map((p) => os.getPriority(p)), os.getPriority(voice.pid));
    }
    load.forEach((p) => p.kill()); voice.kill(); await wait(2);
  }
  await part('nothing else open again');
  await cmd('quit'); process.exit(0);
})();
