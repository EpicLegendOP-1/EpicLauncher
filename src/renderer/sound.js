/* Epic Client UI sounds: synthesized with WebAudio (no audio files needed). */
(function () {
  let ctx = null;
  let master = null;
  const cfg = { on: true, volume: 0.6, hover: true };
  let lastHover = 0;

  let quiet = null;

  function ac() {
    if (!ctx) {
      ctx = new (window.AudioContext || window.webkitAudioContext)();
      master = ctx.createGain();
      master.connect(ctx.destination);
    }
    if (ctx.state === 'suspended') ctx.resume();
    // an open audio context keeps playing silence, which costs CPU, so close it down after the last sound
    clearTimeout(quiet);
    quiet = setTimeout(() => ctx.suspend(), 3000);
    master.gain.value = cfg.volume * 0.5;
    return ctx;
  }

  function tone({ freq = 440, to = null, type = 'sine', dur = 0.08, vol = 0.3, delay = 0, attack = 0.004 }) {
    const c = ac();
    const t = c.currentTime + delay;
    const o = c.createOscillator();
    const g = c.createGain();
    o.type = type;
    o.frequency.setValueAtTime(freq, t);
    if (to) o.frequency.exponentialRampToValueAtTime(to, t + dur);
    g.gain.setValueAtTime(0.0001, t);
    g.gain.exponentialRampToValueAtTime(vol, t + attack);
    g.gain.exponentialRampToValueAtTime(0.0001, t + dur);
    o.connect(g); g.connect(master);
    o.start(t); o.stop(t + dur + 0.02);
  }

  function noise({ dur = 0.15, vol = 0.12, from = 800, to = 3000, delay = 0 }) {
    const c = ac();
    const t = c.currentTime + delay;
    const len = Math.floor(c.sampleRate * dur);
    const buf = c.createBuffer(1, len, c.sampleRate);
    const d = buf.getChannelData(0);
    for (let i = 0; i < len; i++) d[i] = Math.random() * 2 - 1;
    const src = c.createBufferSource();
    src.buffer = buf;
    const f = c.createBiquadFilter();
    f.type = 'bandpass'; f.Q.value = 1.2;
    f.frequency.setValueAtTime(from, t);
    f.frequency.exponentialRampToValueAtTime(to, t + dur);
    const g = c.createGain();
    g.gain.setValueAtTime(0.0001, t);
    g.gain.exponentialRampToValueAtTime(vol, t + dur * 0.3);
    g.gain.exponentialRampToValueAtTime(0.0001, t + dur);
    src.connect(f); f.connect(g); g.connect(master);
    src.start(t); src.stop(t + dur);
  }

  const S = {
    click: () => { tone({ freq: 620, to: 420, type: 'triangle', dur: 0.06, vol: 0.35 }); },
    hover: () => {
      const n = performance.now();
      if (!cfg.hover || n - lastHover < 45) return;
      lastHover = n;
      tone({ freq: 1500, type: 'sine', dur: 0.025, vol: 0.06 });
    },
    toggleOn: () => { tone({ freq: 520, type: 'triangle', dur: 0.05, vol: 0.3 }); tone({ freq: 780, type: 'triangle', dur: 0.07, vol: 0.3, delay: 0.05 }); },
    toggleOff: () => { tone({ freq: 700, type: 'triangle', dur: 0.05, vol: 0.3 }); tone({ freq: 460, type: 'triangle', dur: 0.07, vol: 0.3, delay: 0.05 }); },
    page: () => { noise({ dur: 0.16, vol: 0.06, from: 600, to: 2600 }); },
    open: () => { tone({ freq: 380, to: 760, type: 'sine', dur: 0.12, vol: 0.22 }); },
    close: () => { tone({ freq: 700, to: 350, type: 'sine', dur: 0.1, vol: 0.2 }); },
    success: () => { [523, 659, 784].forEach((f, i) => tone({ freq: f, type: 'triangle', dur: 0.16, vol: 0.28, delay: i * 0.07 })); },
    error: () => { tone({ freq: 220, type: 'square', dur: 0.12, vol: 0.12 }); tone({ freq: 160, type: 'square', dur: 0.18, vol: 0.12, delay: 0.11 }); },
    launch: () => {
      tone({ freq: 180, to: 900, type: 'sawtooth', dur: 0.45, vol: 0.1 });
      noise({ dur: 0.5, vol: 0.07, from: 300, to: 5000 });
      [659, 880, 1046].forEach((f, i) => tone({ freq: f, type: 'triangle', dur: 0.2, vol: 0.22, delay: 0.35 + i * 0.08 }));
    },
    tick: () => { tone({ freq: 980, to: 700, type: 'triangle', dur: 0.03, vol: 0.13 }); },
    crate: () => { tone({ freq: 120, to: 60, type: 'triangle', dur: 0.25, vol: 0.4 }); noise({ dur: 0.6, vol: 0.1, from: 400, to: 6000 }); [784, 988, 1175, 1568].forEach((f, i) => tone({ freq: f, type: 'sine', dur: 0.35, vol: 0.16, delay: 0.08 + i * 0.07 })); },
    install: () => { tone({ freq: 880, type: 'sine', dur: 0.08, vol: 0.25 }); tone({ freq: 1320, type: 'sine', dur: 0.14, vol: 0.22, delay: 0.07 }); },
  };

  window.sfx = {
    configure(o) { Object.assign(cfg, o); },
    play(name) { if (!cfg.on) return; try { (S[name] || S.click)(); } catch {} },
  };
})();
