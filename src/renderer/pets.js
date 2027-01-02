// The pets, drawn without a graphics card. The game moves them the same way (mod/src/shared, PetArt.java), so change both.
// pets.json comes from mod/tools/make_pets.py, which also says what is in it.
window.Pets = (() => {
  const RAD = Math.PI / 180, { sin, cos, abs, max, min } = Math;
  let ALL = [];
  /** Turns around x, then y, then z, and the place of the joint: 3 rows of 4. */
  const matrix = (x, y, z, at) => {
    const a = cos(x), b = sin(x), c = cos(y), d = sin(y), e = cos(z), f = sin(z);
    return [e * c, e * d * b - f * a, e * d * a + f * b, at[0], f * c, f * d * b + e * a, f * d * a - e * b, at[1], -d, c * b, c * a, at[2]];
  };
  const times = (m, n) => {
    const o = [];
    for (let r = 0; r < 12; r += 4) for (let k = 0; k < 4; k++) o.push(m[r] * n[k] + m[r + 1] * n[4 + k] + m[r + 2] * n[8 + k] + (k === 3 ? m[r + 3] : 0));
    return o;
  };
  /** How a part turns. t: seconds, walk: 0 to 1, step: how far its walk is, air: 0 to 1 while it hops, yaw and pitch: where it looks. */
  function turn(move, { t, walk = 0, step = 0, air = 0, yaw = 0, pitch = 0 }) {
    const fast = t * 7 + step * 0.4;
    switch (move) {
      case 'step': return [sin(step) * 0.75 * walk, 0, 0];
      case 'pets': return [-sin(step) * 0.75 * walk, 0, 0];
      case 'kick': return [0.9 * air, 0, 0];
      case 'head': return [pitch + 0.05 * sin(t * 1.7), yaw, 0.04 * sin(t * 0.9)];
      case 'ear': return [0, 0, -0.05 - 0.05 * sin(t * 2.1) - 0.25 * air];
      case 'rae': return [0, 0, 0.05 + 0.05 * sin(t * 2.1 + 0.6) + 0.25 * air];
      case 'wag': return [0, 0.4 * sin(t * 6), 0];
      case 'tail': return [0.1 * sin(t * 1.6), 0.18 * sin(t * 2), 0];
      case 'sway': return [0, 0, 0.1 * sin(step) * walk + 0.03 * sin(t * 1.5)];
      case 'flap': return [0, 0, 0.1 + 0.1 * sin(t * 2) + 0.5 * walk * abs(sin(step))];
      case 'palf': return [0, 0, -0.1 - 0.1 * sin(t * 2) - 0.5 * walk * abs(sin(step))];
      case 'wing': return [0, 0, 0.2 + 0.55 * sin(fast)];
      case 'gniw': return [0, 0, -0.2 - 0.55 * sin(fast)];
      case 'wing2': return [0, 0, -0.1 + 0.5 * sin(fast - 0.9)];
      case '2gniw': return [0, 0, 0.1 - 0.5 * sin(fast - 0.9)];
      case 'flick': return [0.09 * sin(t * 5.3), 0, 0.09 * sin(t * 4.1)];
      case 'dangle': return [0.3 + 0.15 * sin(t * 2.3), 0, 0];
      case 'orbit': return [0, t * 1.3, 0];
      default: return [0, 0, 0];
    }
  }
  /** The sides of a box: how its corners lie (from the one at the top left of the picture: along the row, then down), the normal, and the picture's place. */
  const SIDES = (x, y, z, X, Y, Z, w, h, d, u, v) => [
    [[x, Y, Z], [X, Y, Z], [x, y, Z], [0, 0, 1], u + d, v + d, w, h], [[X, Y, z], [x, Y, z], [X, y, z], [0, 0, -1], u + 2 * d + w, v + d, w, h],
    [[x, Y, z], [x, Y, Z], [x, y, z], [-1, 0, 0], u, v + d, d, h], [[X, Y, Z], [X, Y, z], [X, y, Z], [1, 0, 0], u + d + w, v + d, d, h],
    [[x, Y, z], [X, Y, z], [x, Y, Z], [0, 1, 0], u + d, v, w, d], [[x, y, Z], [X, y, Z], [x, y, z], [0, -1, 0], u + d + w, v, w, d]];

  async function load() {
    if (!ALL.length) ALL.push(...await (await fetch('pets.json')).json());
    return ALL;
  }
  function picture(pet) {
    if (pet.bytes) return;
    const b = atob(pet.pixels);
    pet.bytes = Uint8Array.from(b, (c) => c.charCodeAt(0));
    pet.rgb = Array.from({ length: pet.colors.length / 6 }, (_, i) => [0, 2, 4].map((k) => parseInt(pet.colors.slice(i * 6 + k, i * 6 + k + 2), 16)));
  }
  /** How many of its pixels a pet needs around its middle: to the sides, up, and the lowest place. */
  function size(pet) {
    if (pet.size) return pet.size;
    let wide = 0, high = 0;
    const all = [];
    for (const p of pet.parts) {
      const m = times(matrix(p.turn[0] * RAD, p.turn[1] * RAD, p.turn[2] * RAD, p.at), matrix(...turn(p.move, { t: 0 }), [0, 0, 0])), a = p.on < 0 ? m : times(all[p.on], m);
      all.push(a);
      for (const [x, y, z, w, h, d] of p.boxes) for (let i = 0; i < 8; i++) {
        const X = x + (i & 1 ? w : 0), Y = y + (i & 2 ? h : 0), Z = z + (i & 4 ? d : 0);
        // what lies behind counts less, because it is seen from the front
        wide = max(wide, abs(a[0] * X + a[1] * Y + a[2] * Z + a[3]) + 0.35 * abs(a[8] * X + a[9] * Y + a[10] * Z + a[11]));
        high = max(high, a[4] * X + a[5] * Y + a[6] * Z + a[7] + 2);
      }
    }
    return pet.size = { wide, high: high + (pet.fly ? 2 : 0) };
  }
  /** Draws a pet into a canvas. o: like for turn(), and side: how far it is turned to the side, zoom: pixels of the canvas for one of the pet (fits by itself), low: where its feet are (0 to 1). */
  function draw(canvas, pet, o) {
    picture(pet);
    const W = canvas.width, H = canvas.height, g = canvas.getContext('2d'), img = g.createImageData(W, H), px = new Uint32Array(img.data.buffer), depth = new Float32Array(W * H).fill(-1e9);
    const room = size(pet), zoom = o.zoom || min(W / 2.1 / room.wide, H * 0.84 / room.high, H / 24), side = o.side == null ? -0.55 : o.side, up = pet.fly ? 2 + 1.1 * sin(o.t * 2.2) : pet.hop ? 5 * (o.air || 0) : 0;
    const view = times(matrix(o.tilt == null ? 0.3 : o.tilt, 0, 0, [0, 0, 0]), matrix(0, side, 0, [0, up, 0])), all = [];
    for (const p of pet.parts) {
      const at = matrix(p.turn[0] * RAD, p.turn[1] * RAD, p.turn[2] * RAD, p.at), m = times(at, matrix(...turn(p.move, o), [0, 0, 0]));
      all.push(times(p.on < 0 ? view : all[p.on], m));
    }
    const cx = W / 2, cy = H * (o.low || 0.9);
    pet.parts.forEach((p, n) => {
      const m = all[n], see = ([x, y, z]) => [cx + zoom * (m[0] * x + m[1] * y + m[2] * z + m[3]), cy - zoom * (m[4] * x + m[5] * y + m[6] * z + m[7]), m[8] * x + m[9] * y + m[10] * z + m[11]];
      for (const [x, y, z, w, h, d, u, v, glow, grow] of p.boxes) for (const [a, b, c, no, u0, v0, pw, ph] of SIDES(x - grow, y - grow, z - grow, x + w + grow, y + h + grow, z + d + grow, w, h, d, u, v)) {
        const nz = m[8] * no[0] + m[9] * no[1] + m[10] * no[2];
        if (nz < 0.01) continue;
        const nx = m[0] * no[0] + m[1] * no[1] + m[2] * no[2], ny = m[4] * no[0] + m[5] * no[1] + m[6] * no[2];
        const light = glow ? 0.88 + 0.12 * max(0, ny * 0.6 + nz * 0.5) : 0.66 + 0.42 * max(0, min(1, -0.35 * nx + 0.72 * ny + 0.56 * nz));
        const A = see(a), B = see(b), C = see(c), ex = B[0] - A[0], ey = B[1] - A[1], fx = C[0] - A[0], fy = C[1] - A[1], det = ex * fy - ey * fx;
        if (abs(det) < 1e-6) continue;
        const Dx = B[0] + fx, Dy = B[1] + fy, x0 = max(0, Math.floor(min(A[0], B[0], C[0], Dx))), x1 = min(W - 1, Math.ceil(max(A[0], B[0], C[0], Dx))), y0 = max(0, Math.floor(min(A[1], B[1], C[1], Dy))), y1 = min(H - 1, Math.ceil(max(A[1], B[1], C[1], Dy)));
        for (let Y = y0; Y <= y1; Y++) for (let X = x0; X <= x1; X++) {
          const qx = X + 0.5 - A[0], qy = Y + 0.5 - A[1], s = (qx * fy - qy * fx) / det, r = (ex * qy - ey * qx) / det;
          if (s < 0 || r < 0 || s >= 1 || r >= 1) continue;
          const far = A[2] + (B[2] - A[2]) * s + (C[2] - A[2]) * r, i = Y * W + X;
          if (far <= depth[i]) continue;
          depth[i] = far;
          const k = pet.rgb[pet.bytes[(v0 + Math.floor(r * ph)) * pet.w + u0 + Math.floor(s * pw)]];
          px[i] = 0xff000000 | min(255, k[2] * light) << 16 | min(255, k[1] * light) << 8 | min(255, k[0] * light);
        }
      }
    });
    g.putImageData(img, 0, 0);
  }
  /** A pet that stands, looks around and now and then walks or hops a little, for the shop. */
  function show(canvas, pet, t, more = {}) {
    const k = t % 9, go = max(0, min(1, (k - 5) * 2, (8.4 - k) * 2)), hop = pet.hop && go > 0 ? max(0, sin(t * 7)) * go : 0;
    draw(canvas, pet, { t, walk: pet.hop ? 0 : go, step: t * 9, air: hop, yaw: 0.35 * sin(t * 0.8) * (1 - go), pitch: 0.06 * sin(t * 1.3), side: -0.5 + 0.25 * sin(t * 0.45), ...more });
  }
  return { ALL, load, draw, show, turn };
})();
