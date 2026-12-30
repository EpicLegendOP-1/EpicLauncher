// The emotes of the shop as small moving figures. The same moves as in the game: mod/src/shared, client/mods/Emote.java.
// Numbers of Minecraft's player model: y points down, the player looks to -z, and the right arm is at -x.
window.Emotes = (() => {
  const ALL = [
    { id: 'l', name: 'The L', color: '#ff4b4b' },
    { id: 'meditate', name: 'Meditate', color: '#a24bff' },
    { id: 'cheer', name: 'Cheer', color: '#ffd23f' },
    { id: 'groove', name: 'Groove', color: '#ff5ad0' },
    { id: 'dab', name: 'Dab', color: '#5aa8ff' },
  ];
  const { sin, cos, abs, max, min, PI } = Math, RAD = PI / 180;
  const beat = (t) => max(-1, min(1, 1.6 * sin(t * 2 * PI)));
  const matrix = (x, y, z) => {
    const a = cos(x), b = sin(x), c = cos(y), d = sin(y), e = cos(z), f = sin(z);
    return [e * c, e * d * b - f * a, e * d * a + f * b, f * c, f * d * b + e * a, f * d * a - e * b, -d, c * b, c * a];
  };
  const mul = (m, [x, y, z]) => [m[0] * x + m[1] * y + m[2] * z, m[3] * x + m[4] * y + m[5] * z, m[6] * x + m[7] * y + m[8] * z];

  /** Every part with its joint and the direction it points in, and where the face looks. */
  function pose(id, t) {
    let up = 0, side = 0, lean = 0, twist = 0, head = [0, 0, 0], ra = [0, 1, 0], la = [0, 1, 0], rl = [0, 1, 0], ll = [0, 1, 0];
    if (id === 'l') {
      const b = beat(t * 1.1);
      up = 2.2 * abs(sin(t * 1.1 * 2 * PI)); side = 1.2 * b; lean = -5 * b; head = [4, 0, 7 * b];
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
      const b = beat(t * 0.9), f = abs(sin(t * 1.8 * PI));
      up = -0.8 * f; side = 1.8 * b; lean = 10 * b; twist = 16 * b; head = [10 * f, -14 * b, -8 * b];
      ra = [-0.35, 0.1 - 0.65 * b, -0.8]; la = [0.35, 0.1 + 0.65 * b, -0.8];
      rl = [-0.18 - 0.12 * b, 1, -0.25 * max(0, b)]; ll = [0.18 - 0.12 * b, 1, -0.25 * max(0, -b)];
    } else {
      const b = beat(t * 0.45), s = b > 0 ? 1 : -1, m = abs(b), out = [0.86 * s, -0.55, 0.05], into = [0.72 * s, -0.42, -0.62];
      const mix = (v) => [v[0] * m, 1 - m + v[1] * m, v[2] * m - 0.6 * (1 - m) * m];
      lean = 9 * b; up = -0.7 * m; head = [34 * m, 28 * b, 0];
      ra = mix(b > 0 ? into : out); la = mix(b > 0 ? out : into); rl = [-0.2, 1, 0]; ll = [0.2, 1, 0];
    }
    const upper = matrix(0, twist * RAD, lean * RAD), still = matrix(0, 0, 0), h = matrix(head[0] * RAD, head[1] * RAD, head[2] * RAD);
    const part = (m, x, y, d) => {
      const n = Math.hypot(d[0], d[1], d[2]), j = mul(m, [x, y - 12, 0]);
      return { x: j[0] + side, y: j[1] + 12 - up, d: mul(m, d.map((v) => v / n)) };
    };
    return {
      head: { ...part(upper, 0, 0, mul(h, [0, -1, 0])), face: mul(upper, mul(h, [0, 0, -1])) }, body: part(upper, 0, 0, [0, 1, 0]),
      ra: part(upper, -5, 2, ra), la: part(upper, 5, 2, la), rl: part(still, -1.9, 12, rl), ll: part(still, 1.9, 12, ll),
    };
  }

  /** Draws the figure from the front: the player looks at us, so their right arm is on our left. */
  function draw(canvas, e, t) {
    const g = canvas.getContext('2d'), k = canvas.height / 44, p = pose(e.id, t);
    g.setTransform(1, 0, 0, 1, 0, 0);
    g.clearRect(0, 0, canvas.width, canvas.height);
    g.setTransform(k, 0, 0, k, canvas.width / 2, 17 * k);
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
  }
  return { ALL, draw };
})();
