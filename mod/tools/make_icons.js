// Turns the Lucide icons the client uses into small white pictures.
// Usage: node tools/make_icons.js <folder with lucide's svg files>
const fs = require('fs');
const path = require('path');
const { chromium } = require('playwright');

const from = process.argv[2];
const root = path.join(__dirname, '..', 'src', 'shared');
const out = path.join(root, 'resources', 'assets', 'epiclauncher', 'textures', 'icons');
const names = new Set();
const all = new Set(fs.readdirSync(from).filter((f) => f.endsWith('.svg')).map((f) => f.slice(0, -4)));
const unknown = new Set();
(function scan(dir) {
  for (const f of fs.readdirSync(dir, { withFileTypes: true })) {
    if (f.isDirectory()) scan(path.join(dir, f.name));
    else if (f.name.endsWith('.java')) {
      const text = fs.readFileSync(path.join(dir, f.name), 'utf8');
      // every string that is the name of an icon, plus the ones that look like one but aren't
      for (const m of text.matchAll(/"([a-z0-9]+(?:-[a-z0-9]+)*)"/g)) if (all.has(m[1])) names.add(m[1]); else if (m[1].includes('-')) unknown.add(m[1]);
    }
  }
})(path.join(__dirname, '..', 'src'));

(async () => {
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: 64, height: 64 } });
  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  const draw = async (name, svg) => {
    await page.setContent(`<body style="margin:0;color:#fff;background:transparent">${svg.replace(/width="24"/, 'width="64"').replace(/height="24"/, 'height="64"')}</body>`);
    await page.screenshot({ path: path.join(out, name + '.png'), omitBackground: true });
    fs.writeFileSync(path.join(out, name + '.png.mcmeta'), '{"texture": {"blur": true, "clamp": true}}\n');
  };
  for (const n of names) await draw(n, fs.readFileSync(path.join(from, n + '.svg'), 'utf8'));
  await draw('heart-full', fs.readFileSync(path.join(from, 'heart.svg'), 'utf8').replace('fill="none"', 'fill="currentColor"'));
  await browser.close();
  console.log(names.size + 1, 'icons; not found:', [...unknown].join(' ') || 'none');
})();
