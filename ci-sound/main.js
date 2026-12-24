// Temporary: encodes a short video with a beep at every full second and reports where the beeps are in the MP4.
const { app, BrowserWindow } = require('electron');
const fs = require('fs'), path = require('path'), os = require('os');
const video = require('../src/main/video');
const say = (s) => console.log(`${process.env.GITHUB_ACTIONS ? '::notice::' : ''}${s}`);
app.on('window-all-closed', () => {});
app.whenReady().then(async () => {
  try {
    video.register();
    const dir = path.join(os.tmpdir(), 'epic-rewind', 'videos');
    fs.mkdirSync(dir, { recursive: true });
    const file = path.join(dir, `Epic Rewind test ${Date.now()}.mp4`), fps = 30, w = 640, h = 360, secs = 6;
    const j = await video.start({ file, width: w, height: h, fps, quality: 1, sound: true });
    say(`start ${JSON.stringify(j)}`);
    const ogg = fs.readFileSync(path.join(__dirname, 'beep.ogg'));
    for (let s = 0; s < secs; s++) {
      for (let f = 0; f < fps; f++) await video.frame(j.id, Buffer.alloc(w * h * 3 / 2, f === 0 ? 235 : 60));
      const ints = [], put = (...v) => { for (const x of v) { const b = Buffer.alloc(4); b.writeInt32BE(x); ints.push(b); } };
      const fl = (...v) => { for (const x of v) { const b = Buffer.alloc(4); b.writeFloatBE(x); ints.push(b); } };
      put(s === 0 ? 1 : 0);
      if (s === 0) { put(0, ogg.length); ints.push(ogg); }
      put(fps, 1, s, 0, 0, 0, 12);
      for (let k = 0; k < 12; k++) fl(1, 0.5, 1);
      await video.sound(j.id, Buffer.concat(ints));
    }
    await video.end(j.id);
    const bytes = fs.readFileSync(file);
    say(`size ${bytes.length} aac ${bytes.includes('mp4a')} opus ${bytes.includes('Opus')}`);
    const win = new BrowserWindow({ show: false });
    await win.loadURL('about:blank');
    say(await win.webContents.executeJavaScript(`(async () => {
      const b = Uint8Array.from(atob('${bytes.toString('base64')}'), (c) => c.charCodeAt(0));
      const a = await new OfflineAudioContext(2, 1, 48000).decodeAudioData(b.buffer.slice(0));
      const l = a.getChannelData(0), r = a.getChannelData(1), out = [];
      for (let i = 0; i < l.length; i++) if (Math.abs(l[i]) > 0.15) { let p = 0, q = 0; for (let k = i; k < i + 1000 && k < l.length; k++) { p = Math.max(p, Math.abs(l[k])); q = Math.max(q, Math.abs(r[k])); } out.push((i / 48).toFixed(1) + 'ms L' + p.toFixed(2) + ' R' + q.toFixed(2)); i += 24000; }
      const v = document.createElement('video'); v.muted = true; v.src = URL.createObjectURL(new Blob([b], { type: 'video/mp4' }));
      await new Promise((y, n) => { v.onloadeddata = y; v.onerror = () => n(new Error('video ' + v.error.message)); });
      return 'audio ' + a.duration.toFixed(3) + 's video ' + v.duration.toFixed(3) + 's beeps ' + out.join(', ');
    })()`));
    app.exit(0);
  } catch (e) { say(`FAILED ${e.stack}`.replace(/\n/g, ' | ')); app.exit(1); }
});
setTimeout(() => { say('FAILED timeout'); app.exit(1); }, 90000);
