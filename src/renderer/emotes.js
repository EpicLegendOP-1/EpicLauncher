// The emotes of the shop as small moving figures. The same moves as in the game: mod/src/shared, client/mods/Emote.java.
// Numbers of Minecraft's player model: y points down, the player looks to -z, and the right arm is at -x.
window.Emotes = (() => {
  const ALL = [
    { id: 'l', name: 'The L', color: '#ff4b4b' },
    { id: 'meditate', name: 'Meditate', color: '#a24bff' },
    { id: 'cheer', name: 'Cheer', color: '#ffd23f' },
    { id: 'groove', name: 'Groove', color: '#ff5ad0' },
    { id: 'dab', name: 'Dab', color: '#5aa8ff' },
    { id: 'sword', name: 'Hero Sword', color: '#5af0ff' },
    { id: 'power', name: 'Power Up', color: '#ffd21f' },
    { id: 'guitar', name: 'Air Guitar', color: '#ff5a3c' },
    { id: 'flip', name: 'Backflip', color: '#ff5ae0' },
    { id: 'headspin', name: 'Headspin', color: '#4bffb0' },
    { id: 'kick', name: 'Kick Dance', color: '#ff9a3f' },
    { id: 'robot', name: 'Robot', color: '#8ac4ff' },
    { id: 'laugh', name: 'Laugh', color: '#ffe45a' },
    { id: 'clap', name: 'Clap', color: '#ffb02a' },
    { id: 'wave', name: 'Wave', color: '#5aff8a' },
  ];
  /** How long each one goes on in the game, in seconds. */
  const SECONDS = { l: 7, meditate: 12, cheer: 7, groove: 9, dab: 7, sword: 9, power: 8, guitar: 8, flip: 6, headspin: 6.5, kick: 7, robot: 8, laugh: 6, clap: 6, wave: 5 };
  /** These need room above the head. */
  const TALL = ['sword', 'power', 'flip'];
  const { sin, cos, abs, max, min, PI } = Math, RAD = PI / 180;
  const beat = (t) => max(-1, min(1, 1.6 * sin(t * 2 * PI)));
  const matrix = (x, y, z) => {
    const a = cos(x), b = sin(x), c = cos(y), d = sin(y), e = cos(z), f = sin(z);
    return [e * c, e * d * b - f * a, e * d * a + f * b, f * c, f * d * b + e * a, f * d * a - e * b, -d, c * b, c * a];
  };
  const mul2 = (a, b) => a.map((_, i) => a[i - i % 3] * b[i % 3] + a[i - i % 3 + 1] * b[i % 3 + 3] + a[i - i % 3 + 2] * b[i % 3 + 6]);
  const mul = (m, [x, y, z]) => [m[0] * x + m[1] * y + m[2] * z, m[3] * x + m[4] * y + m[5] * z, m[6] * x + m[7] * y + m[8] * z];

  /** From 0 to 1 while x goes from a to b, softly. */
  const ease = (a, b, x) => { const f = max(0, min(1, (x - a) / (b - a))); return f * f * (3 - 2 * f); };
  const mix = (a, b, f) => a.map((v, i) => v + (b[i] - v) * f);

  /** Every part with its joint and the direction it points in, and where the face looks. */
  function pose(id, t) {
    // bow, twist and lean turn the upper body; tip, spin turn all of it around the middle; hands: places the arms reach for
    let up = 0, side = 0, lean = 0, bow = 0, twist = 0, tip = 0, spin = 0, rh = null, lh = null, sword = null, head = [0, 0, 0], ra = [0, 1, 0], la = [0, 1, 0], rl = [0, 1, 0], ll = [0, 1, 0];
    if (id === 'l') {
      const b = beat(t * 1.25);
      up = 2.2 * abs(sin(t * 1.25 * 2 * PI)); side = 1.2 * b; lean = -5 * b; head = [4, 0, 7 * b];
      ra = [0.40, -0.78, -0.48]; la = [0.75, 0.55 + 0.2 * b, -0.25];
      rl = [-0.55 * max(0, b), 1, -0.25 * max(0, b)]; ll = [0.55 * max(0, -b), 1, -0.25 * max(0, -b)];
    } else if (id === 'meditate') {
      up = 5 + 1.5 * sin(t * 1.8); head = [10 + 3 * sin(t * 1.8), 0, 0];
      ra = [-0.35, 0.8, -0.5]; la = [0.35, 0.8, -0.5]; rl = [0.55, 0.32, -0.8]; ll = [-0.55, 0.22, -0.8];
    } else if (id === 'cheer') {
      const j = abs(sin(t * 1.25 * PI)), w = 0.22 * sin(t * 5 * PI);
      up = 7 * j; head = [-14, 0, 0];
      ra = [-0.45 - w, -1, 0]; la = [0.45 + w, -1, 0]; rl = [-0.35 * j, 1, 0.3 * j]; ll = [0.35 * j, 1, -0.2 * j];
    } else if (id === 'groove') {
      const b = beat(t / 1.2), f = abs(sin(t / 0.6 * PI));
      up = -0.8 * f; side = 1.8 * b; lean = 10 * b; twist = 16 * b; head = [10 * f, -14 * b, -8 * b];
      ra = [-0.35, 0.1 - 0.65 * b, -0.8]; la = [0.35, 0.1 + 0.65 * b, -0.8];
      rl = [-0.18 - 0.12 * b, 1, -0.25 * max(0, b)]; ll = [0.18 - 0.12 * b, 1, -0.25 * max(0, -b)];
    } else if (id === 'sword') { // a sword falls into the ground; the player pulls it out and lifts it up
      const reach = ease(1.0, 1.5, t), heave = t > 1.5 && t < 3 ? abs(sin((t - 1.5) * 2 * PI)) : 0, free = ease(3.0, 3.45, t), jolt = t > 0.35 ? Math.exp(-(t - 0.35) * 9) : 0;
      const shake = t > 1.5 && t < 3 ? 0.35 * sin(t * 70) : 0;
      bow = (18 * reach - 9 * heave) * (1 - free) - 5 * free; head = [22 * (1 - free) - 24 * free, 0, 0];
      up = 1.6 * jolt - 1.5 * reach * (1 - free) + 5 * sin(PI * ease(3.0, 3.6, t)); side = shake;
      rl = [-0.22 - 0.1 * free, 1, -0.3 * reach * (1 - free)]; ll = [0.22 + 0.1 * free, 1, 0.3 * reach * (1 - free)];
      const fall = min(1, t / 0.35);
      const stuck = [shake, 5.5 - 75 * (1 - fall * fall) - 1.6 * heave - 1.2 * ease(1.5, 3, t), -8];
      const at = mix(stuck, [-5 + 0.4 * sin(t * 1.5), -8 - up, -1.5], free);
      const way = mix([0, 1, 0.12 * heave], [0.12 + 0.05 * sin(t * 1.5), -1, 0], free);
      if (free > 0 && free < 1) way[2] -= 1.6 * sin(PI * free);
      sword = { p: at, d: way };
      const grip = [at[0] - side, at[1] + 1.5 * (1 - free) + up, at[2]];
      rh = mix([-6, 12, 0], [grip[0] - 0.6 * (1 - free), grip[1], grip[2]], reach); lh = mix(mix([6, 12, 0], [grip[0] + 0.6, grip[1] + 1.2, grip[2]], reach), [6.5, 11, -1.5], free);
    } else if (id === 'power') { // gathers strength, then lets it out and floats
      const load = ease(0, 0.6, t), out = ease(2.6, 2.85, t), down = ease(7.3, 7.9, t), shake = (1 - out) * load * (0.15 + 0.2 * t) * sin(t * 80);
      up = -2.6 * load * (1 - out) + (11 + 1.2 * sin(t * 2.4)) * ease(2.6, 3.3, t) * (1 - down); side = shake; bow = 16 * load * (1 - out) - 8 * out * (1 - down);
      head = [18 * load * (1 - out) - 26 * out * (1 - down), 0, 0];
      ra = mix([-0.45, 0.9, 0.35], [-1, -0.42 + 0.08 * sin(t * 2.4), 0.12], out * (1 - down)); la = [-ra[0], ra[1], ra[2]];
      rl = mix([-0.35 * load, 1, 0], [-0.22, 1, 0.12], out); ll = mix([0.35 * load, 1, 0], [0.08, 0.9, -0.45], out * (1 - down));
      spin = 360 * ease(3.2, 7.2, t);
    } else if (id === 'guitar') { // plays a guitar that isn't there, with a big swing of the arm now and then
      const b = sin(t * 2.5 * PI), bar = t % 3.2, big = bar > 2.2 ? sin(PI * (bar - 2.2)) : 0, jump = abs(sin(t * 2.5 * PI));
      bow = -9 + 3 * b; lean = 6 * sin(t * 1.25 * PI); up = 0.5 * jump + 6 * big; head = [16 * jump - 8, 12, 8 * b];
      lh = [9.5 - 1.5 * abs(sin(t * 1.7)), 3.5, -6]; rh = [-1.5, 9.5 + 2.4 * sin(t * 10 * PI), -5.5];
      if (bar > 2.2) { const a = (bar - 2.2) * 4 * PI; ra = [-0.9 * abs(cos(a)) - 0.2, -sin(a), -0.45]; rh = null; }
      rl = [-0.42, 1, 0.15 + 0.5 * big]; ll = [0.42, 1, -0.15 - 0.6 * big];
    } else if (id === 'flip') { // a backward somersault, and arms up for the applause
      const c = t % 2, low = ease(0, 0.3, c) * (1 - ease(0.3, 0.42, c)) + 0.8 * ease(0.98, 1.05, c) * (1 - ease(1.05, 1.35, c)), f = max(0, min(1, (c - 0.36) / 0.66)), air = sin(PI * f), show = ease(1.15, 1.4, c) * (1 - ease(1.85, 2, c));
      up = -3.4 * low + 21 * air; tip = -360 * ease(0.4, 1.0, c); bow = 22 * low; head = [-16 * show, 0, 0];
      const tuck = ease(0.05, 0.35, f) * (1 - ease(0.65, 0.95, f));
      ra = mix(mix([-0.15, 1, 0.75 * low], [-0.1, 0.5, -0.9], tuck), [-0.6, -1, 0], show); la = [-ra[0], ra[1], ra[2]];
      rl = [-0.12 - 0.12 * show, 1 - 0.75 * tuck, -1.0 * tuck - 0.45 * low]; ll = [0.12 + 0.12 * show, 1 - 0.75 * tuck, -1.0 * tuck + 0.45 * low];
    } else if (id === 'headspin') { // turns on the head, legs in the air
      const on = ease(0.1, 0.7, t) * (1 - ease(5.7, 6.3, t)), w = sin(t * 2.5 * PI);
      tip = 180 * on; spin = 360 * 6 * ease(0.5, 6.0, t); up = 8 * on + 5 * sin(PI * on);
      ra = mix([-0.2, 1, 0], [-0.8, -0.95, -0.2], on); la = mix([0.2, 1, 0], [0.8, -0.95, 0.2], on);
      rl = [-0.1 - on * (0.65 + 0.3 * w), 1, 0.55 * w * on]; ll = [0.1 + on * (0.65 - 0.3 * w), 1, -0.55 * w * on];
    } else if (id === 'kick') { // squats with crossed arms, and the legs kick forward in turns
      const b = sin(t * 2.5 * PI), r = max(0, min(1, 1.8 * b)), l = max(0, min(1, -1.8 * b)), low = ease(0, 0.4, t);
      up = (-5.5 + 2.6 * abs(cos(t * 2.5 * PI))) * low; bow = 6; lean = 3 * b; head = [-6, 0, -4 * b];
      rh = [3.4, 5.5, -5.2]; lh = [-3.4, 7, -6];
      rl = mix([-0.35, 0.62, 0.75 * low], [-0.12, 0.42, -1], r * low); ll = mix([0.35, 0.62, 0.75 * low], [0.12, 0.42, -1], l * low);
    } else if (id === 'robot') { // stops hard after every move
      const M = [[0, [0, 0, -1], [0, 1, 0]], [22, [0, 0, -1], [0, 0, -1]], [22, [-1, 0, 0], [0, 0, -1]], [-22, [-1, 0, 0], [1, 0, 0]], [-22, [-0.25, -1, 0], [0.25, 1, 0]], [0, [-0.25, 1, 0], [0.25, -1, 0]], [0, [-1, -0.05, 0], [1, 0.05, 0]], [0, [0, 1, 0], [0, 0, -1]]];
      const k = Math.floor(t * 2.5), f = ease(0, 0.3, t * 2.5 - k), a = M[(k + 7) % 8], b = M[k % 8];
      twist = a[0] + (b[0] - a[0]) * f; ra = mix(mix(a[1], b[1], f), [-0.02, 0.02, 0], 1e-3); la = mix(mix(a[2], b[2], f), [0.02, 0.02, 0], 1e-3);
      const n = (k % 2 ? 1 : -1) * (2 * f - 1); head = [0, 26 * n, 0]; up = -0.5 * (1 - f); rl = [-0.1, 1, -0.22 * max(0, n)]; ll = [0.1, 1, -0.22 * max(0, -n)];
    } else if (id === 'laugh') { // holds the belly, points, and slaps the knee
      const ha = sin(t / 0.15 * PI), low = ease(2.4, 2.9, t) * (1 - ease(4.6, 5.1, t));
      bow = -13 * (1 - low) + 30 * low + 3.5 * ha; up = 0.5 * abs(ha) - 0.6 * low; head = [-14 * (1 - low) + 10 * low + 5 * ha, 0, 5 * sin(t * 3)];
      lh = [1.5, 9, -4.6]; rh = mix([-6, 1.5 + 0.7 * ha, -11], [-3.4, 13.5 + 2.2 * max(0, ha), -6.5], low);
      rl = [-0.16, 1, -0.28 * low]; ll = [0.16, 1, 0.12 * low];
    } else if (id === 'clap') { // claps over the head at the end of every bar
      const o = 0.5 + 0.5 * cos(t * 5 * PI), high = ease(3.0, 3.4, t) * (1 - ease(5.4, 5.8, t));
      const y = 6.5 * (1 - high) - 7 * high, z = -8 * (1 - high) - 2 * high; up = (0.4 + 2.2 * high) * abs(sin(t * 2.5 * PI)); head = [6 * (1 - o) - 16 * high, 0, 4 * sin(t * 2.5 * PI)];
      lean = 3 * sin(t * 2.5 * PI); rh = [-0.9 - 5 * o, y, z]; lh = [0.9 + 5 * o, y, z]; rl = [-0.14, 1, 0]; ll = [0.14, 1, 0];
    } else if (id === 'wave') { // says hello
      const w = sin(t / 0.3 * PI);
      ra = [-0.62 - 0.42 * w, -1, -0.12]; la = [0.22, 1, 0]; lean = -4; twist = 5 * sin(t / 0.6 * PI); head = [-3, 0, 9 + 2 * w]; up = 0.7 * abs(sin(t / 0.6 * PI)); rl = [-0.1, 1, 0]; ll = [0.12, 1, 0];
    } else {
      const b = beat(t / 2.4), s = b > 0 ? 1 : -1, m = abs(b), out = [0.86 * s, -0.55, 0.05], into = [0.72 * s, -0.42, -0.62];
      const dab = (v) => [v[0] * m, 1 - m + v[1] * m, v[2] * m - 0.6 * (1 - m) * m];
      lean = 9 * b; up = -0.7 * m; head = [34 * m, 28 * b, 0];
      ra = dab(b > 0 ? into : out); la = dab(b > 0 ? out : into); rl = [-0.2, 1, 0]; ll = [0.2, 1, 0];
    }
    const upper = matrix(bow * RAD, twist * RAD, lean * RAD), still = matrix(0, 0, 0), h = matrix(head[0] * RAD, head[1] * RAD, head[2] * RAD);
    const all = mul2(matrix(0, spin * RAD, 0), matrix(tip * RAD, 0, 0));
    /** Turns the whole player around the middle. */
    const whole = ([x, y, z]) => { const r = mul(all, [x, y - 12, z]); return [r[0] + side, r[1] + 12 - up, r[2]]; };
    const part = (m, x, y, d, to) => {
      let j = mul(m, [x, y - 12, 0]);
      j[1] += 12;
      let q = to ? to.map((v, i) => v - j[i]) : mul(m, d);
      const n = Math.hypot(q[0], q[1], q[2]);
      j = whole(j);
      return { x: j[0], y: j[1], d: mul(all, q.map((v) => v / n)) };
    };
    const p = {
      head: { ...part(upper, 0, 0, mul(h, [0, -1, 0])), face: mul(all, mul(upper, mul(h, [0, 0, -1]))) }, body: part(upper, 0, 0, [0, 1, 0]),
      ra: part(upper, -5, 2, ra, rh), la: part(upper, 5, 2, la, lh), rl: part(still, -1.9, 12, rl), ll: part(still, 1.9, 12, ll),
    };
    if (sword) { const n = Math.hypot(...sword.d); p.sword = { x: sword.p[0], y: sword.p[1], d: sword.d.map((v) => v / n) }; }
    return p;
  }

  /** Draws the figure from the front: the player looks at us, so their right arm is on our left. */
  function draw(canvas, e, t) {
    const g = canvas.getContext('2d'), k = canvas.height / (TALL.includes(e.id) ? 62 : 44), p = pose(e.id, t % SECONDS[e.id]);
    g.setTransform(1, 0, 0, 1, 0, 0);
    g.clearRect(0, 0, canvas.width, canvas.height);
    g.setTransform(k, 0, 0, k, canvas.width / 2, canvas.height * 0.932 - 24 * k);
    const limb = (q, from, to, wide, color) => {
      g.strokeStyle = color;
      g.lineWidth = wide;
      g.beginPath();
      g.moveTo(q.x + q.d[0] * from, q.y + q.d[1] * from);
      g.lineTo(q.x + q.d[0] * to, q.y + q.d[1] * to);
      g.stroke();
    };
    const dark = (f) => 'color-mix(in srgb, ' + e.color + ' ' + f + '%, #14161c)', skin = '#e0ac84';
    for (const q of [p.rl, p.ll]) limb(q, -0.5, 12, 3.8, dark(40));
    limb(p.body, 0, 12, 8, e.color);
    limb(p.head, 0, 8, 8, skin);
    const f = p.head, x = f.x + f.d[0] * 4 + f.face[0] * 4, y = f.y + f.d[1] * 4 + f.face[1] * 4;
    g.fillStyle = '#1b1d24';
    for (const s of [-2, 2]) g.fillRect(x + s - 0.7, y - 0.7, 1.4, 1.4);
    for (const q of [p.ra, p.la]) {
      limb(q, -1.5, 7, 3.6, dark(75));
      limb(q, 7, 10, 3.6, skin);
    }
    if (p.sword) {
      g.save();
      g.beginPath();
      g.rect(-99, -99, 198, 99 + 24); // what is in the ground can't be seen
      g.clip();
      limb(p.sword, 6, 23, 3, '#5af0ff');
      limb(p.sword, 6, 22, 1, '#d8fdff');
      limb(p.sword, 4.5, 6.5, 8, '#2a8fa3');
      limb(p.sword, 0, 5, 2, '#7a4b24');
      g.restore();
    }
  }
  return { ALL, SECONDS, pose, draw };
})();
