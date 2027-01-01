// The launcher, the mod and the prices must agree on how rare a cape is.
const test = require('node:test'), assert = require('node:assert'), fs = require('fs'), path = require('path');
const read = (f) => fs.readFileSync(path.join(__dirname, '..', f), 'utf8');

test('every cape has the same rarity in the launcher and in the game', () => {
  const capes = JSON.parse(read('src/renderer/capes/capes.json'));
  const mod = 'mod/src/shared/java/com/epicstudios/epiclauncher/client/mods/';
  const legendary = / LEGENDARY = "(.*?)"/.exec(read(mod + 'CapeArt.java'))[1].trim().split(' ');
  const rare = / RARE = "(.*?)"/.exec(read(mod + 'CapeArt.java'))[1].trim().split(' ');
  const prices = Object.fromEntries([.../const PRICES = \{(.*?)\}/s.exec(read('src/renderer/app.js'))[1].matchAll(/(\w+): (\d+)/g)].map((m) => [m[1], +m[2]]));
  const game = [...read(mod + 'EpicCapes.java').matchAll(/new CapeArt\("(\w+)", "[^"]+"/g)];
  assert.deepEqual(game.map((m) => m[1]).sort(), capes.map((c) => c.id).sort());
  for (const [, id] of game) {
    const c = capes.find((x) => x.id === id);
    assert.equal(c.rarity, legendary.includes(id) ? 2 : rare.includes(id) ? 1 : 0, id);
    assert.equal(c.rarity === 2, (prices[id] || 0) >= 150, id + ' costs ' + prices[id]);
  }
});
