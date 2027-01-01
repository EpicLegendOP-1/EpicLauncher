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
  // Fewer and shorter pauses for cleaning up memory; two collectors at once would keep Java from starting. Not for Java 8
  // (up to 1.16.5): on 1.8.9 with 2 GB this was measured to give 2 to 8% fewer FPS with many players around.
  if (major >= 17 && !own.some((a) => /^-XX:[+-]Use\w*GC$/.test(a))) {
    out.push('-XX:+UnlockExperimentalVMOptions', '-XX:+UseG1GC');
    const tuned = { G1NewSizePercent: 20, G1ReservePercent: 20, MaxGCPauseMillis: 50, G1HeapRegionSize: '16M' };
    for (const [name, value] of Object.entries(tuned)) if (!hasFlag(name)) out.push(`-XX:${name}=${value}`);
  }
  // Java 8 stops the game for a full clean-up each time its room for loaded code grows at the start. With more room from
  // the beginning that happens less often.
  if (major < 17 && !hasFlag('MetaspaceSize')) out.push('-XX:MetaspaceSize=128M');
  // Java keeps its own statistics in a file, and a busy disk can make the game wait for that.
  if (!hasFlag('PerfDisableSharedMem')) out.push('-XX:+PerfDisableSharedMem');
  if (custom) out.unshift('-XX:+IgnoreUnrecognizedVMOptions');
  return [...out, ...own];
}

module.exports = { fitMemory, javaSettings };
