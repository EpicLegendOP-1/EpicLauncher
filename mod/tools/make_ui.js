#!/usr/bin/env node
// Makes the pictures of the crates, the pets and the emote wheel for the game: node make_ui.js   (needs Playwright, and Python with Pillow)
// They go to textures/icons, because Gfx.icon draws those in any color and as see-through as needed.
const path = require('path'), fs = require('fs');
const { chromium } = require('playwright');
const OUT = path.join(__dirname, '../src/shared/resources/assets/epiclauncher/textures/icons');

/** The wheel, 300 wide like the page in the game (EmotePage.java): eight slices with round corners. */
function wheel(only, size) {
  const c = document.createElement('canvas'), k = size / 300, g = c.getContext('2d');
  c.width = c.height = size;
  g.setTransform(k, 0, 0, k, size / 2, size / 2);
  const R = 148, IN = 30, GAP = 4, ROUND = 7;
  for (let i = 0; i < 8; i++) {
    if (only != null && i !== only) continue;
    g.save();
    g.rotate(i * Math.PI / 4);
    // the slice that looks up, made smaller by ROUND and drawn with a round line of that width
    const a = Math.PI / 8, r = R - ROUND, d = GAP + ROUND, at = (far) => a - Math.asin(d / far);
    const tip = Math.max(IN + ROUND, d / Math.sin(a) + 1);
    g.beginPath();
    g.arc(0, 0, r, -Math.PI / 2 - at(r), -Math.PI / 2 + at(r));
    g.lineTo(Math.sin(at(tip)) * tip, -Math.cos(at(tip)) * tip);
    g.lineTo(-Math.sin(at(tip)) * tip, -Math.cos(at(tip)) * tip);
    g.closePath();
    g.lineJoin = 'round'; g.lineWidth = ROUND * 2; g.fillStyle = g.strokeStyle = '#fff';
    g.fill(); g.stroke();
    g.restore();
  }
  if (only != null) { // brighter to the outside
    const light = g.createRadialGradient(0, 0, IN, 0, 0, R);
    light.addColorStop(0, 'rgba(0,0,0,.25)'); light.addColorStop(0.55, 'rgba(0,0,0,.62)'); light.addColorStop(1, '#000');
    g.globalCompositeOperation = 'destination-in'; g.fillStyle = light; g.fillRect(-150, -150, 300, 300);
  }
  return c.toDataURL('image/png');
}

(async () => {
  const browser = await chromium.launch(), page = await browser.newPage();
  await page.addScriptTag({ path: path.join(__dirname, '../../src/renderer/crates.js') });
  await page.addScriptTag({ path: path.join(__dirname, '../../src/renderer/pets.js') });
  const save = (name, url) => {
    fs.writeFileSync(path.join(OUT, name + '.png'), Buffer.from(url.split(',')[1], 'base64'));
    fs.writeFileSync(path.join(OUT, name + '.png.mcmeta'), '{"texture": {"blur": true, "clamp": true}}\n');
  };
  save('wheel', await page.evaluate(`(${wheel})(null, 512)`));
  for (let i = 0; i < 8; i++) save('wheel-' + i, await page.evaluate(`(${wheel})(${i}, 384)`));
  for (const kind of ['daily', 'basic', 'friday', 'emote', 'pet']) for (const part of ['body', 'lid']) save(`crate-${kind}-${part}`, await page.evaluate(async ([kind, part]) => {
    const img = new Image(), c = document.createElement('canvas');
    c.width = c.height = 256;
    img.src = 'data:image/svg+xml,' + encodeURIComponent(Crates.art(kind, { part }).replace('<svg ', '<svg xmlns="http://www.w3.org/2000/svg" width="256" height="256" '));
    await img.decode();
    c.getContext('2d').drawImage(img, 0, 0, 256, 256);
    return c.toDataURL('image/png');
  }, [kind, part]));
  for (const pet of JSON.parse(fs.readFileSync(path.join(__dirname, '../../src/renderer/pets.json')))) save('pet-' + pet.id, await page.evaluate((pet) => {
    const c = document.createElement('canvas');
    c.width = c.height = 256;
    Pets.show(c, pet, 1);
    const d = Object.assign(document.createElement('canvas'), { width: 128, height: 128 }), g = d.getContext('2d');
    g.imageSmoothingQuality = 'high';
    g.drawImage(c, 0, 0, 128, 128);
    return d.toDataURL('image/png');
  }, pet));
  await browser.close();
  // fewer colors make them a third as large
  require('child_process').execFileSync('python3', ['-c', `import glob
from PIL import Image
for f in glob.glob('${OUT}/crate-*.png') + glob.glob('${OUT}/pet-*.png'): Image.open(f).quantize(200, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE).save(f, optimize=True)
for f in glob.glob('${OUT}/wheel*.png'):
  a = Image.open(f).getchannel('A').point(lambda v: round(v / 255 * 51) * 5)
  Image.merge('LA', (Image.new('L', a.size, 255), a)).save(f, optimize=True)`]);
})();
