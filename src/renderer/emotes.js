// The emotes of the shop as small moving figures. The same moves as in the game: mod/src/shared, client/mods/Emote.java.
// Numbers of Minecraft's player model: y points down, the player looks to -z, and the right arm is at -x.
window.Emotes = (() => {
  // rarity: 2 legendary (red), 1 rare (blue), 0 common (green). The server has the same three groups (api/launcher/_epyc.js)
  const ALL = [['l', 'Take The L', 2], ['sword', 'Hero Sword', 2], ['orb', 'Star Orb', 2], ['power', 'Power Up', 2],
    ['guitar', 'Air Guitar', 1], ['flip', 'Backflip', 1], ['headspin', 'Headspin', 1], ['brush', 'Shoulder Brush', 1], ['moonwalk', 'Moonwalk', 1], ['meditate', 'Meditate', 1], ['groove', 'Groove', 1],
    ['dab', 'Dab', 0], ['cheer', 'Cheer', 0], ['kick', 'Kick Dance', 0], ['robot', 'Robot', 0], ['laugh', 'Laugh', 0], ['clap', 'Clap', 0], ['wave', 'Wave', 0], ['shiver', 'Shivering', 0], ['sneak', 'Snooper', 0], ['salute', 'Salute', 0],
  ].map(([id, name, rarity]) => ({ id, name, rarity }));
  const RARITY = ['Common', 'Rare', 'Legendary'];
  /** How long each one goes on in the game, in seconds. */
  const SECONDS = { l: 7, meditate: 12, cheer: 7, groove: 9, dab: 7, sword: 9, power: 8, guitar: 8, flip: 6, headspin: 6.5, kick: 7, robot: 8, laugh: 6, clap: 6, wave: 5, orb: 8, brush: 6, moonwalk: 8, shiver: 6, sneak: 7, salute: 4.5 };
  /** These need room above the head. */
  const TALL = ['sword', 'power', 'flip', 'orb'];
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

  /** The ball of light of Star Orb: how far its middle is above the ground and how big it is, in sixteenths of a block. */
  function orb(t) {
    if (t < 1.1 || t > 6.15) return null;
    const r = 8 * ease(0.9, 4.6, t) + 0.5 * sin(t * 12), fly = max(0, t - 5.55);
    return { r: max(0.5, r), y: 38 + r * 0.8 + 90 * fly * fly + 24 * fly, spin: t };
  }

  /** How to turn an arm or a leg so that it points in this direction. */
  const aim = ([x, y, z]) => matrix(-Math.acos(y / Math.hypot(x, y, z)), x * x + z * z < 1e-6 ? 0 : Math.atan2(-x, -z), 0);

  /** Every part: m, how it is turned, and x, y, z of its joint. */
  function pose(id, t) {
    // bow, twist and lean turn the upper body; tip, spin turn all of it around the middle; hands: places the arms reach for
    let up = 0, side = 0, lean = 0, bow = 0, twist = 0, tip = 0, spin = 0, rh = null, lh = null, sword = null, head = [0, 0, 0], ra = [0, 1, 0], la = [0, 1, 0], rl = [0, 1, 0], ll = [0, 1, 0];
    if (id === 'l') {
      // the hand stays at the forehead, and the legs kick out to the sides in turns
      const b = beat(t * 1.25), r = max(0, b), l = max(0, -b), a = 13 * b * RAD;
      up = 3.2 * abs(sin(t * 1.25 * 2 * PI)); side = -1.6 * b; lean = 13 * b; bow = -4; head = [6, 10, -6 * b];
      rh = [-3.2 + 19 * sin(a), 12 - 19 * cos(a), -4.5]; la = [0.45 + 0.35 * r, 0.7 - 0.5 * r, -0.65];
      rl = mix([-0.12, 1, 0], [-1, 0.16, -0.25], r); ll = mix([0.12, 1, 0], [1, 0.16, -0.25], l);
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
    } else if (id === 'orb') { // lifts a ball of light over the head until it flies up and bursts
      const on = ease(0.2, 1.1, t), go = ease(5.5, 5.7, t), down = ease(6.9, 7.6, t), shake = on * (1 - go) * ease(1, 5, t) * 0.5 * sin(t * 60);
      const o = orb(t);
      up = -2.5 * ease(5.1, 5.45, t) * (1 - go) + (3 + sin(t * 3)) * on * (1 - ease(5.0, 5.4, t)) + 6 * sin(PI * ease(5.5, 6.2, t)); side = shake; bow = -6 * on * (1 - down); head = [-24 * on * (1 - down), 0, 0];
      const w = 0.3 + 0.045 * (o ? o.r : 7);
      ra = mix([-0.15, 1, 0], [-w, -1, -0.05], on * (1 - down)); la = [-ra[0], ra[1], ra[2]];
      rl = [-0.16 - 0.1 * on, 1, 0.12 * on]; ll = [0.12, 1, -0.2 * on * (1 - go)];
    } else if (id === 'brush') { // dusts off one shoulder, then the other
      const n = Math.floor(t / 1.5), c = t / 1.5 - n, s = n % 2 ? -1 : 1, on = ease(0.05, 0.25, c) * (1 - ease(0.82, 0.98, c)), w = sin(c * 1.5 * 5 * PI) * on;
      const hand = [s * (5.2 + 2.2 * w), 0.2 - 0.7 * abs(w), -4.2], rest = [-s * 6.5, 11, -1];
      twist = -8 * s * on; lean = -5 * s * on; head = [10 * on, -38 * s * on, 0]; up = 0.5 * abs(w);
      if (s > 0) { rh = mix(rest, hand, on); la = [0.35, 1, 0.1]; } else { lh = mix(rest, hand, on); ra = [-0.35, 1, 0.1]; }
      rl = [-0.2, 1, 0]; ll = [0.2, 1, 0];
    } else if (id === 'moonwalk') { // glides backwards without moving, a hand at the hat
      const b = sin(t * 1.25 * PI * 2), c = cos(t * 1.25 * PI * 2);
      bow = 9; side = 1.6 * sin(t * 1.25 * PI); up = -0.9 * abs(b); head = [14, 8 * sin(t * 1.25 * PI), 0]; twist = 7 * b;
      rh = [-2.6, -5.5, -7.5]; la = [0.3, 1, 0.55 * b];
      rl = [-0.06, 1, 0.62 * b - 0.05]; ll = [0.06, 1, -0.62 * b - 0.05];
      if (c > 0) rl[1] -= 0.22 * c; else ll[1] += 0.22 * c;
    } else if (id === 'shiver') { // so cold
      const z = sin(t * 52), big = 0.5 + 0.5 * sin(t * 2.2);
      side = 0.28 * z * (0.6 + big); bow = 13 + 4 * big; twist = 2.5 * z; head = [16 + 3 * big, 5 * z, 0]; up = -0.7;
      rh = [3.6, 5.4 + 0.5 * z, -5]; lh = [-3.6, 7.6 - 0.5 * z, -5.6];
      rl = [0.1, 1, -0.1 + 0.05 * z]; ll = [-0.1, 1, -0.1 - 0.05 * z];
    } else if (id === 'sneak') { // on tiptoe, looking around
      const q = t * 1.1 * PI, r = max(0, sin(q)), l = max(0, -sin(q)), look = sin(t * 1.9);
      bow = 24; up = 0.9 * abs(sin(q)) - 1; side = 1.3 * sin(q); head = [-16, 38 * look, 4 * look];
      rh = [-2.6, 5 - 1.2 * r, -9]; lh = [2.6, 5 - 1.2 * l, -9];
      rl = [-0.1, 1 - 0.35 * r, -0.9 * r + 0.18 * l]; ll = [0.1, 1 - 0.35 * l, -0.9 * l + 0.18 * r];
    } else if (id === 'salute') { // stamps a foot, then the hand goes to the forehead
      const stamp = sin(PI * ease(0, 0.45, t)), on = ease(0.55, 0.75, t) * (1 - ease(3.9, 4.2, t));
      head = [-5 * on, 0, 0]; up = 0.3 * on;
      rh = mix([-6, 12, 0], [-4.2, -5.6, -4.2], on); la = [0.06, 1, 0];
      rl = [-0.06, 1 - 0.45 * stamp, -0.9 * stamp]; ll = [0.06, 1, 0];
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
    const part = (m, x, y, own, to) => {
      const j = mul(m, [x, y - 12, 0]);
      j[1] += 12;
      const turned = mul2(all, to ? aim(to.map((v, i) => v - j[i])) : mul2(m, own)), at = whole(j);
      return { m: turned, x: at[0], y: at[1], z: at[2] };
    };
    const p = {
      head: part(upper, 0, 0, h), body: part(upper, 0, 0, still), ra: part(upper, -5, 2, aim(ra), rh), la: part(upper, 5, 2, aim(la), lh),
      rl: part(still, -1.9, 12, aim(rl)), ll: part(still, 1.9, 12, aim(ll)),
    };
    if (sword) { const n = Math.hypot(...sword.d); p.sword = { at: sword.p, d: sword.d.map((v) => v / n) }; }
    if (id === 'orb') p.orb = orb(t);
    return p;
  }

  /** The boxes of the body from their joints: part, from and to. */
  const BOXES = [['rl', -2, 0, -2, 2, 12, 2], ['ll', -2, 0, -2, 2, 12, 2], ['body', -4, 0, -2, 4, 12, 2], ['head', -4, -8, -4, 4, 0, 4], ['ra', -3, -2, -2, 1, 10, 2], ['la', -1, -2, -2, 3, 10, 2]];
  /** The sides of a box: the corners (bits: x, y, z) and where the side looks. */
  const SIDES = [[[0, 1, 3, 2], [0, 0, -1]], [[5, 4, 6, 7], [0, 0, 1]], [[4, 0, 2, 6], [-1, 0, 0]], [[1, 5, 7, 3], [1, 0, 0]], [[4, 5, 1, 0], [0, -1, 0]], [[2, 3, 7, 6], [0, 1, 0]]];
  /** We look at the player a little from the side and from above. */
  const VIEW = mul2(matrix(-0.17, 0, 0), matrix(0, 0.42, 0)), LIGHT = [-0.38, -0.72, -0.58];

  /** Draws the figure from the front: the player looks at us, so their right arm is on our left. t: seconds. */
  function draw(canvas, e, t) {
    const g = canvas.getContext('2d'), k = canvas.height / (e.id === 'orb' ? 68 : TALL.includes(e.id) ? 62 : 46), p = pose(e.id, t % SECONDS[e.id]);
    g.setTransform(1, 0, 0, 1, 0, 0);
    g.clearRect(0, 0, canvas.width, canvas.height);
    g.setTransform(k, 0, 0, k, canvas.width / 2, canvas.height * 0.91 - 24 * k);
    g.lineJoin = 'round';
    // around the middle of the feet
    const see = ([x, y, z]) => { const v = mul(VIEW, [x, y - 24, z]); return [v[0], v[1] + 24, v[2]]; };
    g.fillStyle = 'rgba(0,0,0,.28)';
    g.beginPath(); g.ellipse(0, 24.4, 8.5, 2.6, 0, 0, 7); g.fill();
    const ball = () => {
      const o = p.orb, [x, y] = see([0, 24 - o.y, 0]), light = g.createRadialGradient(x, y, 0, x, y, o.r * 1.7);
      for (const [at, c] of [[0, '#fff'], [0.3, '#ffd9ff'], [0.52, '#ff4de1'], [0.62, 'rgba(162,75,255,.55)'], [1, 'rgba(162,75,255,0)']]) light.addColorStop(at, c);
      g.fillStyle = light; g.beginPath(); g.arc(x, y, o.r * 1.7, 0, 7); g.fill();
      g.strokeStyle = '#c9f6ff'; g.lineWidth = 0.5;
      for (const a of [0.5, -0.6]) { g.beginPath(); g.ellipse(x, y, o.r * 1.35, o.r * 0.4, a + o.spin * 0.6, 0, 7); g.stroke(); }
    };
    const box = (q, [x0, y0, z0, x1, y1, z1], face) => {
      const at = (x, y, z) => { const v = mul(q.m, [x, y, z]); return see([v[0] + q.x, v[1] + q.y, v[2] + q.z]); };
      const c = Array.from({ length: 8 }, (_, i) => at(i & 1 ? x1 : x0, i & 2 ? y1 : y0, i & 4 ? z1 : z0));
      const side = (corners, color) => { g.fillStyle = g.strokeStyle = color; g.lineWidth = 0.25; g.beginPath(); corners.forEach((v, i) => g[i ? 'lineTo' : 'moveTo'](v[0], v[1])); g.closePath(); g.fill(); g.stroke(); };
      for (const [corners, way] of SIDES) {
        const n = mul(VIEW, mul(q.m, way));
        if (n[2] > -0.01) continue;
        const l = 0.50 + 0.5 * max(0, n[0] * LIGHT[0] + n[1] * LIGHT[1] + n[2] * LIGHT[2]);
        side(corners.map((i) => c[i]), `rgb(${[226, 229, 250].map((v) => Math.round(v * l)).join()})`);
        if (!face || way[2] !== -1) continue;
        for (const [a, b, w, h] of [[-2.3, -5, 1, 1.6], [1.3, -5, 1, 1.6], [-1.6, -2.3, 3.2, 0.6], [-2.2, -2.8, 0.7, 0.7], [1.5, -2.8, 0.7, 0.7]])
          side([at(a, b, z0), at(a + w, b, z0), at(a + w, b + h, z0), at(a, b + h, z0)], '#31344c');
      }
    };
    const depth = (q, b) => { const v = mul(q.m, [(b[0] + b[3]) / 2, (b[1] + b[4]) / 2, (b[2] + b[5]) / 2]); return see([v[0] + q.x, v[1] + q.y, v[2] + q.z])[2]; };
    if (p.orb) ball();
    BOXES.map(([id, ...b]) => ({ q: p[id], b, face: id === 'head', z: depth(p[id], b) })).sort((a, b) => b.z - a.z).forEach((x) => box(x.q, x.b, x.face));
    if (p.sword) {
      const { at, d } = p.sword, line = (from, to, wide, color) => {
        // what is in the ground can't be seen
        const end = at[1] + d[1] * to > 24 ? max(from, (24 - at[1]) / d[1]) : to, a = see(at.map((v, i) => v + d[i] * from)), b = see(at.map((v, i) => v + d[i] * end));
        g.strokeStyle = color; g.lineWidth = wide; g.beginPath(); g.moveTo(a[0], a[1]); g.lineTo(b[0], b[1]); g.stroke();
      };
      for (const l of [[6, 23, 3, '#5af0ff'], [6, 22, 1, '#d8fdff'], [4.5, 6.5, 8, '#2a8fa3'], [0, 5, 2, '#7a4b24']]) line(...l);
    }
  }
  return { ALL, RARITY, SECONDS, pose, draw };
})();
