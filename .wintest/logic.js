require('./electron');
const fs = require('fs'), os = require('os'), path = require('path'), { spawn, execFileSync } = require('child_process');
const quiet = require('../src/main/quiet');
const wait = (s) => new Promise((r) => setTimeout(r, s * 1000)), level = (p) => { try { return os.getPriority(p); } catch (e) { return 'gone'; } };
let bad = 0;
const check = (name, got, want) => { const ok = JSON.stringify(got) === JSON.stringify(want); if (!ok) bad++; console.log(ok ? 'ok  ' : 'BAD ', name, ok ? '' : `got ${JSON.stringify(got)}, wanted ${JSON.stringify(want)}`); };
(async () => {
  const dir = path.join(process.env.RUNNER_TEMP, 'apps'); fs.mkdirSync(dir, { recursive: true });
  const exe = (n) => { const f = path.join(dir, n + '.exe'); fs.copyFileSync(process.execPath, f); return f; };
  const run = (n, ...a) => spawn(exe(n), [path.join(__dirname, 'busy.js'), ...a], { stdio: ['ignore', 'pipe', 'inherit'] });
  const browser = run('browser', '5', 'child'), discord = run('Discord', '5'), nice = run('nice', '5'), game = run('javaw', '5'); quiet.watch(() => [game.pid]);
  let child = 0; browser.stdout.on('data', (d) => { child = +String(d).split(' ')[1]; });
  await wait(1); os.setPriority(nice.pid, 10);
  let t = Date.now(); const all = await quiet.programs();
  console.log(`list of ${all.length} programs took ${Date.now() - t} ms`);
  for (const p of all) console.log(quiet.mayTouch(p) ? '  slowed ' : '  left   ', p.name, '|', p.path, '|', level(p.pid));
  const log = (l) => console.log('LOG', l), FILE = path.join(require('../src/main/paths').P.root, 'quiet.json');
  quiet.start({ quiet: false }, log); await wait(4); check('off: nothing changes', level(browser.pid), 0);
  t = Date.now(); quiet.start({ quiet: true, quietClose: [] }, log);
  while (level(browser.pid) === 0 && Date.now() - t < 30000) await wait(0.1);
  console.log(`slowed after ${Date.now() - t} ms`); await wait(1);
  check('browser slowed', level(browser.pid), 10); check('Discord goes up', level(discord.pid), -7); check('game goes up', level(game.pid), -7); check('own process left alone', level(process.pid), 0);
  check('remembered', fs.existsSync(FILE), true);
  while (!child) await wait(1);
  await wait(1); check('child of the browser is slow too', level(child), 10);
  await quiet.stop();
  check('browser back', level(browser.pid), 0); check('its child back', level(child), 0); check('Discord back', level(discord.pid), 0); check('game back', level(game.pid), 0); check('own low priority kept', level(nice.pid), 10); check('forgotten', fs.existsSync(FILE), false);
  // the launcher is stopped hard while a game runs, and starts again without the game
  const other = spawn(process.execPath, ['-e', `require(${JSON.stringify(path.join(__dirname, 'electron.js'))});require(${JSON.stringify(path.join(__dirname, '../src/main/quiet.js'))}).start({quiet:true},console.log);setInterval(()=>{},1000)`], { stdio: 'inherit' });
  await wait(12); check('slowed by the other launcher', level(browser.pid), 10);
  other.kill(); await wait(1); check('still slow after it was killed', level(browser.pid), 10);
  quiet.resume(false, { quiet: true }); check('back right at the next start', [browser, discord].map((p) => level(p.pid)), [0, 0]); await quiet.stop();
  // an update restart: the game goes on
  quiet.start({ quiet: true }, log); await wait(8); check('slowed', level(browser.pid), 10);
  quiet.resume(true, { quiet: true }); await wait(6); check('still slowed after an update restart', level(browser.pid), 10); await quiet.stop(); check('and back', level(browser.pid), 0);
  // closing what the player picked
  const paint = path.join(dir, 'mapviewer.exe'); fs.copyFileSync('C:\\Windows\\System32\\charmap.exe', paint);
  const win = spawn(paint, [], { stdio: 'ignore' }); await wait(5);
  console.log('choices', JSON.stringify(await quiet.choices()));
  quiet.start({ quiet: true, quietClose: ['mapviewer', 'explorer', 'Discord'] }, log); await wait(10);
  check('picked window closed', win.exitCode !== null, true); check('Discord not closed', level(discord.pid), -7);
  await quiet.stop();
  for (const p of [browser, discord, nice, game]) p.kill();
  console.log(bad ? `${bad} BAD` : 'ALL OK'); process.exit(bad ? 1 : 0);
})();
