require('./electron');
const fs = require('fs'), path = require('path'), { spawn, execFileSync } = require('child_process');
const quiet = require('../src/main/quiet'), wait = (s) => new Promise((r) => setTimeout(r, s * 1000));
(async () => {
  const dir = path.join(process.env.RUNNER_TEMP, 'apps'); fs.mkdirSync(dir, { recursive: true });
  const make = (name, more) => { const exe = path.join(dir, name + '.exe');
    fs.writeFileSync(path.join(dir, name + '.ps1'), `Add-Type -OutputAssembly '${exe}' -OutputType WindowsApplication -ReferencedAssemblies System.Windows.Forms -TypeDefinition 'using System.Windows.Forms; public class A { [System.STAThread] public static void Main() { var f = new Form(); f.Text = "${name} window"; ${more} Application.Run(f); } }'`);
    execFileSync('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(dir, name + '.ps1')], { stdio: 'inherit' }); return spawn(exe, [], { stdio: 'ignore' }); };
  const plain = make('editor', ''), asks = make('unsaved', 'f.FormClosing += (s, e) => { e.Cancel = true; };'), other = make('notpicked', '');
  await wait(8);
  console.log('choices', JSON.stringify(await quiet.choices()));
  quiet.start({ quiet: true, quietClose: ['Editor', 'unsaved'] }, (l) => console.log('LOG', l)); await wait(15);
  const r = { 'picked one is closed': plain.exitCode !== null, 'one that asks first stays open': asks.exitCode === null, 'not picked stays open': other.exitCode === null };
  console.log(JSON.stringify(r)); await quiet.stop(); asks.kill(); other.kill();
  const ok = Object.values(r).every(Boolean); console.log(ok ? 'ALL OK' : 'BAD'); process.exit(ok ? 0 : 1);
})();
