// works like voice chat: a little work every 20 ms; on a line of input it tells how late it was since the last one
let late = [], next = performance.now() + 20;
(function tick() { const now = performance.now(); if (now >= next) { late.push(now - next); next = Math.max(next + 20, now); const end = now + 1; while (performance.now() < end); } setTimeout(tick, Math.max(0, next - performance.now())); })();
process.stdin.on('data', () => { const l = late.sort((a, b) => a - b); late = []; if (l.length) console.log(`${l.length} ticks, late: middle ${l[l.length >> 1].toFixed(1)} ms, 99% ${l[Math.floor(l.length * 0.99)].toFixed(1)}, over 40 ms: ${l.filter((x) => x > 40).length}`); });
