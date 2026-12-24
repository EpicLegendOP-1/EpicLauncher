/* Hidden page that turns the frames of an Epic Rewind export into an MP4. See src/main/video.js. */
/* global job, Mp4Muxer, SoundMixer */
const COLOR = { primaries: 'bt709', transfer: 'bt709', matrix: 'bt709', fullRange: false };
let cfg, encoder, muxer, mixer = null, failed = null, count = 0;

const picture = (data, width, height, fps, n) => new VideoFrame(data, {
  format: 'I420', codedWidth: width, codedHeight: height,
  timestamp: Math.round(n * 1e6 / fps), duration: Math.round(1e6 / fps), colorSpace: COLOR,
});

function level(w, h, fps) {
  const rate = Math.ceil(w / 16) * Math.ceil(h / 16) * fps;
  return rate <= 245760 ? '28' : rate <= 522240 ? '2a' : rate <= 983040 ? '33' : '34';
}

/** Some graphics drivers say they can encode and then fail, so a few frames are tried first. */
async function works(config) {
  try {
    if (!(await VideoEncoder.isConfigSupported(config)).supported) return false;
    let bad = false, chunks = 0;
    const e = new VideoEncoder({ output: () => { chunks++; }, error: () => { bad = true; } });
    e.configure(config);
    const black = new Uint8Array(config.width * config.height * 3 / 2).fill(128);
    for (let i = 0; i < 3; i++) { const f = picture(black, config.width, config.height, config.framerate, i); e.encode(f); f.close(); }
    await e.flush();
    e.close();
    return !bad && chunks > 0;
  } catch { return false; }
}

// bits per pixel for each quality; the game shows the expected size with the same numbers (Exporter.java)
const BITS = [0.08, 0.15, 0.28];

async function start({ width, height, fps, quality, sound: wanted }) {
  const base = {
    width, height, framerate: fps,
    bitrate: Math.round(width * height * fps * BITS[quality]),
    bitrateMode: 'variable', latencyMode: 'quality', avc: { format: 'avc' },
  };
  cfg = null;
  for (const hardwareAcceleration of ['prefer-hardware', 'prefer-software']) {
    for (const profile of ['6400', '4d00', '4200']) {
      const c = { ...base, codec: `avc1.${profile}${level(width, height, fps)}`, hardwareAcceleration };
      if (await works(c)) { cfg = c; break; }
    }
    if (cfg) break;
  }
  if (!cfg) throw new Error('This PC can\'t encode video at that size. Try a smaller one.');
  const audio = wanted ? await SoundMixer.config() : null;
  muxer = new Mp4Muxer.Muxer({
    target: new Mp4Muxer.StreamTarget({ onData: (data, position) => job.write(data, position), chunked: true, chunkSize: 4 * 1024 * 1024 }),
    video: { codec: 'avc', width, height, frameRate: fps },
    ...(audio ? { audio: { codec: audio.codec === 'opus' ? 'opus' : 'aac', numberOfChannels: audio.numberOfChannels, sampleRate: audio.sampleRate } } : {}),
    fastStart: false,
  });
  encoder = new VideoEncoder({ output: (chunk, meta) => muxer.addVideoChunk(chunk, meta), error: (e) => { failed = e; } });
  encoder.configure(cfg);
  mixer = audio && new SoundMixer(audio, fps, (chunk, meta) => muxer.addAudioChunk(chunk, meta), (e) => { failed = e; });
  return { sound: !!mixer };
}

const check = () => { if (failed) throw new Error(`The video encoder stopped (${failed.message}).`); };

async function frame(data) {
  check();
  const f = picture(data, cfg.width, cfg.height, cfg.framerate, count);
  encoder.encode(f, { keyFrame: count % (cfg.framerate * 2) === 0 });
  f.close();
  count++;
  // answers once there is room for the next frame, so the game never sends faster than this can work
  while (encoder.encodeQueueSize > 3) { await new Promise((r) => encoder.addEventListener('dequeue', r, { once: true })); check(); }
}

async function sound(data) {
  check();
  await mixer.second(data);
  check();
}

async function end() {
  if (mixer) await mixer.end();
  await encoder.flush();
  check();
  encoder.close();
  muxer.finalize();
}

const actions = { start, frame, sound, end };
job.on((n, what, data) => actions[what](data).then((value) => job.answer(n, null, value), (e) => job.answer(n, e.message || String(e))));
