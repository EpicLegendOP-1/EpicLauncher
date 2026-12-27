const test = require('node:test');
const assert = require('node:assert');
const { fitMemory, javaSettings } = require('../src/main/java-args');

test('the default memory shrinks only on small PCs, a chosen value stays', () => {
  assert.equal(fitMemory(4096, 8067), 4096);
  assert.equal(fitMemory(4096, 32000), 4096);
  assert.equal(fitMemory(4096, 5900), 2816);
  assert.equal(fitMemory(4096, 3900), 1792);
  assert.equal(fitMemory(4096, 2000), 1536);
  assert.equal(fitMemory(3072, 3900), 3072);
  assert.equal(fitMemory(4096, 0), 4096);
});

test('old Java only gets options it knows', () => {
  assert.deepEqual(javaSettings({ major: 8, memory: 4096, totalMb: 8000 }), ['-Xmx4096M', '-Xms1024M']);
  assert.ok(!javaSettings({ major: 21, memory: 4096, totalMb: 8000 }).includes('-XX:+UseCompactObjectHeaders'));
  assert.ok(javaSettings({ major: 25, memory: 4096, totalMb: 8000 }).includes('-XX:+UseCompactObjectHeaders'));
});

test("the player's own arguments win", () => {
  const zgc = javaSettings({ major: 25, memory: 4096, totalMb: 16000, own: ['-XX:+UseZGC'] });
  assert.ok(!zgc.some((a) => a.includes('G1')));
  assert.equal(zgc.at(-1), '-XX:+UseZGC');
  const small = javaSettings({ major: 25, memory: 4096, totalMb: 16000, own: ['-Xmx1G'] });
  assert.ok(!small.some((a) => a.startsWith('-Xms')));
});
