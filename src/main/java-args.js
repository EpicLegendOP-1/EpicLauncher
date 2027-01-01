/*
 * How Java is started for the game: how much memory it gets, and settings that give more FPS and shorter pauses. The
 * player's own Java arguments always win.
 */
const DEFAULT_MEMORY = 4096;

/*
 * The memory slider starts at 4096 MB. That is too much for a PC with 4 or 6 GB: Windows then moves parts of the game
 * to the disk, which is far slower than a smaller game. Any other value was chosen by the player and stays.
 */
function fitMemory(memory, totalMb) {
  if (memory !== DEFAULT_MEMORY || !totalMb || totalMb >= 7000) return memory;
  return Math.max(1536, Math.min(DEFAULT_MEMORY, Math.floor(totalMb / 2 / 256) * 256));
}

/**
 * major: the Java version the game asks for. own: the player's arguments, as a list. custom: Java wasn't downloaded by
 * the launcher, so it may be one that doesn't know every option here.
 */
function javaSettings({ major, memory, totalMb, own = [], custom = false }) {
  const heap = own.findLast((a) => /^-Xmx\d/i.test(a));
  const hasFlag = (name) => own.some((a) => new RegExp(`^-XX:(?:[+-])?${name}(?:=|$)`).test(a));
  // more to start with means fewer pauses in the first minutes, where there is enough of it
  const start = Math.min(totalMb >= 12000 ? 2048 : 1024, memory);
  const out = [`-Xmx${memory}M`];
  if (!heap) out.push(`-Xms${start}M`); // Java doesn't start when this is more than the player's own limit
  // Java first runs the game slowly and prepares the fast code of a method after it was used some thousand times. On
  // PCs with few cores that kept FPS low for minutes after a start; at 0.2 it happens after a fifth of the uses.
  // Java 8 doesn't know this option and wouldn't start with it.
  if (major >= 17 && !hasFlag('CompileThresholdScaling')) out.push('-XX:CompileThresholdScaling=0.2');
  // Every object gets 4 to 8 bytes smaller, so more of the game fits in the processor's own memory.
  if (major >= 25 && !hasFlag('UseCompactObjectHeaders')) out.push('-XX:+UseCompactObjectHeaders');
  // Fewer and shorter pauses for cleaning up memory, also on Java 8 (1.7.10 - 1.16.5) where HotSpot otherwise uses
  // ParallelGC with long stop-the-world pauses. Two collectors at once would keep Java from starting.
  if (!own.some((a) => /^-XX:[+-]Use\w*GC$/.test(a))) {
    const region = memory < 2048 ? '8M' : '16M';
    out.push('-XX:+UnlockExperimentalVMOptions', '-XX:+UseG1GC');
    if (!hasFlag('G1NewSizePercent')) out.push('-XX:G1NewSizePercent=20');
    if (!hasFlag('G1ReservePercent')) out.push('-XX:G1ReservePercent=20');
    if (!hasFlag('MaxGCPauseMillis')) out.push('-XX:MaxGCPauseMillis=50');
    if (!hasFlag('G1HeapRegionSize')) out.push(`-XX:G1HeapRegionSize=${region}`);
    if (!hasFlag('ParallelRefProcEnabled')) out.push('-XX:+ParallelRefProcEnabled');
    if (!hasFlag('ExplicitGCInvokesConcurrent')) out.push('-XX:+ExplicitGCInvokesConcurrent');
  }
  // Stops HotSpot from flushing hsperfdata to disk at GC safepoints, which causes frame-time spikes on busy disks.
  if (!hasFlag('PerfDisableSharedMem')) out.push('-XX:+PerfDisableSharedMem');
  if (custom) out.unshift('-XX:+IgnoreUnrecognizedVMOptions');
  return [...out, ...own];
}

module.exports = { fitMemory, javaSettings };
