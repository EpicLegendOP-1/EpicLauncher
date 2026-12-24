/*
 * The sound of an Epic Rewind export. The game sends which of its sound files play in each second and
 * how loud they are on both sides for every frame (SoundTrack.java); this mixes and encodes them.
 */
const RATE = 48000;
/** Samples per step of the limiter: 5 milliseconds. */
const STEP = 240;

class SoundMixer { // eslint-disable-line no-unused-vars
  /** AAC plays everywhere. Windows can encode it; where it's missing, Opus is built in. Null when neither works. */
  static async config() {
    for (const c of [{ codec: 'mp4a.40.2', bitrate: 192000 }, { codec: 'opus', bitrate: 160000 }]) {
      const cfg = { ...c, sampleRate: RATE, numberOfChannels: 2 };
      try {
        if (!(await AudioEncoder.isConfigSupported(cfg)).supported) continue;
        let bad = false, chunks = 0;
        const e = new AudioEncoder({ output: () => { chunks++; }, error: () => { bad = true; } });
        e.configure(cfg);
        e.encode(SoundMixer.samples(new Float32Array(RATE), RATE / 2, 0));
        await e.flush();
        e.close();
        if (!bad && chunks > 0) return cfg;
      } catch { /* the next one */ }
    }
    return null;
  }

  /** "data" is the whole left side, then the whole right side. */
  static samples(data, length, at) {
    return new AudioData({ format: 'f32-planar', sampleRate: RATE, numberOfFrames: length, numberOfChannels: 2, timestamp: Math.round(at * 1e6 / RATE), data });
  }

  constructor(cfg, fps, output, error) {
    this.fps = fps;
    this.frame = 0;
    this.clips = new Map();
    this.voices = new Map();
    this.gain = 1;
    this.decoder = new OfflineAudioContext(2, 1, RATE);
    this.encoder = new AudioEncoder({ output, error });
    this.encoder.configure(cfg);
  }

  async second(bytes) {
    const d = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
    let o = 0;
    const int = () => { o += 4; return d.getInt32(o - 4); };
    for (let n = int(); n > 0; n--) {
      const id = int(), size = int();
      const file = bytes.slice(o, o + size);
      o += size;
      try {
        const a = await this.decoder.decodeAudioData(file.buffer);
        const left = a.getChannelData(0);
        this.clips.set(id, [left, a.numberOfChannels > 1 ? a.getChannelData(1) : left]);
      } catch { /* a broken file in a resource pack stays silent */ }
    }
    const frames = int();
    const at = (f) => Math.round(f * RATE / this.fps);
    const start = at(this.frame), length = at(this.frame + frames) - start;
    const mix = new Float32Array(length * 2), left = mix.subarray(0, length), right = mix.subarray(length);
    const heard = new Map();
    for (let n = int(); n > 0; n--) {
      const id = int(), clip = this.clips.get(int()), loop = int() === 1, first = int(), count = int();
      let v = this.voices.get(id);
      for (let f = 0; f < count; f++) {
        const l = d.getFloat32(o), r = d.getFloat32(o + 4), pitch = d.getFloat32(o + 8);
        o += 12;
        if (!clip) continue;
        if (!v) v = { pos: 0, l, r }; // starts at full loudness, or the hit of a hit would be lost
        const from = at(this.frame + first + f) - start, to = at(this.frame + first + f + 1) - start;
        SoundMixer.add(v, clip, loop, l, r, pitch, left, right, from, to);
      }
      if (v) heard.set(id, v);
    }
    this.voices = heard;
    this.limit(left, right);
    this.encoder.encode(SoundMixer.samples(mix, length, start));
    this.frame += frames;
    while (this.encoder.encodeQueueSize > 3 && this.encoder.state === 'configured') await new Promise((r) => { setTimeout(r, 5); });
  }

  /** Adds one voice during one frame; its loudness glides to the new value. */
  static add(v, [a, b], loop, l, r, pitch, left, right, from, to) {
    const size = a.length, dl = (l - v.l) / (to - from), dr = (r - v.r) / (to - from);
    let { pos, l: gl, r: gr } = v;
    for (let i = from; i < to; i++) {
      if (pos >= size) {
        if (!loop) break;
        pos %= size;
      }
      const k = Math.floor(pos), t = pos - k, next = k + 1 < size ? k + 1 : loop ? 0 : k;
      gl += dl;
      gr += dr;
      left[i] += (a[k] + (a[next] - a[k]) * t) * gl;
      right[i] += (b[k] + (b[next] - b[k]) * t) * gr;
      pos += pitch;
    }
    v.pos = pos;
    v.l = l;
    v.r = r;
  }

  /** Many loud sounds at once are turned down together, because cutting off the peaks would crackle. */
  limit(left, right) {
    const steps = Math.ceil(left.length / STEP), most = new Float32Array(steps + 1).fill(1);
    for (let s = 0; s < steps; s++) {
      let peak = 0;
      for (let i = s * STEP, e = Math.min(left.length, i + STEP); i < e; i++) peak = Math.max(peak, Math.abs(left[i]), Math.abs(right[i]));
      if (peak > 0.95) most[s] = 0.95 / peak;
    }
    for (let s = 0; s < steps; s++) {
      const before = Math.min(this.gain, most[s]);
      this.gain = Math.min(most[s], most[s + 1], before + 0.02);
      for (let i = 0, k = s * STEP; i < STEP && k < left.length; i++, k++) {
        const g = before + (this.gain - before) * i / STEP;
        left[k] *= g;
        right[k] *= g;
      }
    }
  }

  async end() {
    await this.encoder.flush();
    this.encoder.close();
  }
}
