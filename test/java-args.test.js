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
  assert.deepEqual(javaSettings({ major: 8, memory: 4096, totalMb: 8000 }), ['-Xmx4096M', '-Xms1024M', '-XX:MetaspaceSize=128M', '-XX:+PerfDisableSharedMem']);
  assert.equal(javaSettings({ major: 8, memory: 1536, totalMb: 4000, custom: true })[0], '-XX:+IgnoreUnrecognizedVMOptions');
  assert.ok(!javaSettings({ major: 8, memory: 4096, totalMb: 8000, own: ['-XX:MetaspaceSize=64M'] }).includes('-XX:MetaspaceSize=128M'));
  assert.ok(!javaSettings({ major: 17, memory: 4096, totalMb: 8000 }).some((a) => a.includes('MetaspaceSize')));

  const j21 = javaSettings({ major: 21, memory: 4096, totalMb: 8000 });
  assert.ok(j21.includes('-XX:CompileThresholdScaling=0.2'));
  assert.ok(!j21.includes('-XX:+UseCompactObjectHeaders'));

  const j25 = javaSettings({ major: 25, memory: 4096, totalMb: 8000 });
  assert.ok(j25.includes('-XX:+UseCompactObjectHeaders'));
});

test("the player's own arguments win", () => {
  const zgc = javaSettings({ major: 25, memory: 4096, totalMb: 16000, own: ['-XX:+UseZGC'] });
  assert.ok(!zgc.some((a) => a.includes('G1')));
  assert.equal(zgc.at(-1), '-XX:+UseZGC');
  const small = javaSettings({ major: 25, memory: 4096, totalMb: 16000, own: ['-Xmx1G'] });
  assert.ok(!small.some((a) => a.startsWith('-Xms')));
  const customFlags = javaSettings({
    major: 25, memory: 4096, totalMb: 16000,
    own: ['-XX:MaxGCPauseMillis=30', '-XX:-PerfDisableSharedMem', '-XX:G1HeapRegionSize=32M'],
  });
  assert.equal(customFlags.filter((a) => a.startsWith('-XX:MaxGCPauseMillis=')).length, 1);
  assert.equal(customFlags.filter((a) => a.includes('PerfDisableSharedMem')).length, 1);
  assert.equal(customFlags.filter((a) => a.startsWith('-XX:G1HeapRegionSize=')).length, 1);
});
