// node drive.js <port> seed|check : talks to the app's main process through --inspect
const [port, mode] = process.argv.slice(2);
const SEED = `(async()=>{const e=require('electron'),fs=require('fs'),path=require('path');
const root=path.join(e.app.getPath('appData'),'EpicLauncher');
fs.mkdirSync(path.join(root,'instances','keepme'),{recursive:true});fs.writeFileSync(path.join(root,'instances','keepme','marker.txt'),'hi');
const t='enc:'+e.safeStorage.encryptString('secret-token').toString('base64');
fs.writeFileSync(path.join(root,'accounts.json'),JSON.stringify({selected:'a1',accounts:[{id:'a1',name:'Tester',type:'msa',refresh:t}]}));
fs.writeFileSync(path.join(root,'settings.json'),JSON.stringify({accent:'#22c55e',theme:'oled'}));
const w=e.BrowserWindow.getAllWindows()[0];await w.webContents.executeJavaScript("localStorage.setItem('epicLastVersion','1.4.0');localStorage.setItem('probe','kept')");
await w.webContents.session.flushStorageData();
return JSON.stringify({name:e.app.getName(),v:e.app.getVersion(),ud:e.app.getPath('userData'),enc:e.safeStorage.isEncryptionAvailable(),backend:e.safeStorage.getSelectedStorageBackend?e.safeStorage.getSelectedStorageBackend():''})})()`;
const CHECK = `(async()=>{const e=require('electron'),fs=require('fs'),path=require('path');
const root=path.join(e.app.getPath('appData'),'EpicLauncher');
const a=JSON.parse(fs.readFileSync(path.join(root,'accounts.json')));let token;try{token=e.safeStorage.decryptString(Buffer.from(a.accounts[0].refresh.slice(4),'base64'))}catch(x){token='DECRYPT FAILED '+x.message}
const w=e.BrowserWindow.getAllWindows()[0];
return JSON.stringify({name:e.app.getName(),v:e.app.getVersion(),exe:process.execPath,ud:e.app.getPath('userData'),token,accent:JSON.parse(fs.readFileSync(path.join(root,'settings.json'))).accent,marker:fs.existsSync(path.join(root,'instances','keepme','marker.txt')),probe:await w.webContents.executeJavaScript("localStorage.getItem('probe')"),title:w.getTitle(),account:await w.webContents.executeJavaScript("document.body.innerText.includes('Tester')")})})()`;
const EXPR = { seed: SEED, check: CHECK, relaunch: "require('electron').app.relaunch();setTimeout(()=>require('electron').app.quit(),300);'ok'" };
(async () => {
  let t; for (let i = 0; i < 40 && !t; i++) { try { t = (await (await fetch(`http://127.0.0.1:${port}/json`)).json())[0]; } catch { await new Promise((r) => setTimeout(r, 500)); } }
  if (!t) throw new Error('no inspector');
  await new Promise((r) => setTimeout(r, 6000));
  const ws = new WebSocket(t.webSocketDebuggerUrl);
  await new Promise((r) => { ws.onopen = r; });
  ws.onmessage = (m) => { const r = JSON.parse(m.data).result; console.log(r.exceptionDetails ? 'ERROR ' + JSON.stringify(r.exceptionDetails.exception) : r.result.value); process.exit(r.exceptionDetails ? 1 : 0); };
  ws.send(JSON.stringify({ id: 1, method: 'Runtime.evaluate', params: { expression: EXPR[mode], awaitPromise: true, returnByValue: true, includeCommandLineAPI: true } }));
})();
