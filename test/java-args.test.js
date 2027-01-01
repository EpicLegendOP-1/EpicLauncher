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
  const j8 = javaSettings({ major: 8, memory: 4096, totalMb: 8000 });
  assert.ok(j8.includes('-Xmx4096M'));
  assert.ok(j8.includes('-Xms1024M'));
  assert.ok(j8.includes('-XX:+UseG1GC'));
  assert.ok(j8.includes('-XX:+ParallelRefProcEnabled'));
  assert.ok(j8.includes('-XX:+ExplicitGCInvokesConcurrent'));
  assert.ok(j8.includes('-XX:+PerfDisableSharedMem'));
  assert.ok(j8.includes('-XX:G1HeapRegionSize=16M'));
  assert.ok(!j8.includes('-XX:CompileThresholdScaling=0.2'));
  assert.ok(!j8.includes('-XX:+UseCompactObjectHeaders'));

  const j8Small = javaSettings({ major: 8, memory: 1536, totalMb: 4000, custom: true });
  assert.equal(j8Small[0], '-XX:+IgnoreUnrecognizedVMOptions');
  assert.ok(j8Small.includes('-XX:G1HeapRegionSize=8M'));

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
