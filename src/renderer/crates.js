// The crates of the shop as pictures. mod/tools/make_ui.js makes the pictures of the game from the same drawing.
window.Crates = (() => {
  // light, base and dark of the panels, the light inside, and the sign on the lock
  const LOOK = {
    daily: { c: ['#b79cff', '#7c4dff', '#2f1473'], glow: '#c9a9ff', sign: '<path d="M80 92l10 5.8v11.6L80 115.200l-10-5.800V97.800z" fill="none" stroke-width="3.2"/><path d="M84.5 100.500h-7.500v8h7.500M77 104.500h6" fill="none" stroke-width="2.6"/>' },
    basic: { c: ['#8fd0ff', '#2f8fff', '#0d2f70'], glow: '#9fdcff', sign: '<path d="M80 91.500l11.5 12-11.5 12-11.5-12z" fill="none" stroke-width="3.2"/><path d="M80 98l5.2 5.5-5.2 5.5-5.2-5.500z" stroke="none"/>' },
    friday: { c: ['#8df5c4', '#12b886', '#063f34'], glow: '#a8ffd9', sign: '<path d="M80 91l3.7 8.3 9 .9-6.8 6 2 8.8-7.9-4.6-7.9 4.6 2-8.8-6.8-6 9-.9z" stroke="none"/>' },
    emote: { c: ['#ff9db0', '#ff3355', '#6b0a26'], glow: '#ffb3c4', sign: '<circle cx="80" cy="94.5" r="3.7" stroke="none"/><path d="M80 99v8M80 101l-8-5M80 101l7.5-1 2.5-6.500M80 107l-9 3.500M80 107l3 8.5" fill="none" stroke-width="3.2"/>' },
    pet: { c: ['#ffd59a', '#ff8a1f', '#6b2a04'], glow: '#ffe3b8', sign: '<path d="M80 101.500c5 0 9.500 4.800 9.500 8.700 0 3-2.300 4.300-4.700 3.700-2-.5-3.200-.8-4.800-.8s-2.800.3-4.800.8c-2.400.6-4.700-.7-4.700-3.700 0-3.900 4.500-8.700 9.500-8.700z" stroke="none"/><ellipse cx="70.300" cy="101" rx="2.700" ry="3.700" stroke="none" transform="rotate(-24 70.300 101)"/><ellipse cx="76.300" cy="95.500" rx="2.800" ry="4" stroke="none"/><ellipse cx="83.700" cy="95.500" rx="2.800" ry="4" stroke="none"/><ellipse cx="89.700" cy="101" rx="2.700" ry="3.700" stroke="none" transform="rotate(24 89.700 101)"/>' },
  };
  const rivets = (...at) => at.map(([x, y]) => `<circle cx="${x}" cy="${y}" r="1.7" fill="#fff3cf"/><circle cx="${x + 0.5}" cy="${y + 0.6}" r="1.1" fill="#8a4a10"/>`).join('');
  /** part: "body" or "lid" draws only that. open: the lid is gone, so one sees the light inside. */
  function art(kind, { part, id = kind } = {}) {
    const { c: [light, base, dark], glow, sign } = LOOK[kind] || LOOK.daily, u = (n) => `cr${n}-${id}`;
    const body = `<g class="cr-body">
      <path d="M18 70h124l-7 66H25z" fill="url(#${u('b')})"/>
      <path d="M18 70h124l-1.1 10H19.100z" fill="#0a0613"/><path d="M26 71h108l-1 7H27z" fill="url(#${u('i')})"/>
      <path d="M41 84h28l-1 42H44z M91 84h28l-3 42H92z" fill="#000" opacity=".2"/><path d="M41 84h28l-.1 2.200H41.200z M91 84h28l-.2 2.200H91z" fill="#000" opacity=".35"/><path d="M44 126h24l.1-2.200H43.900z M92 126h24l.1-2.200H92z" fill="#fff" opacity=".22"/>
      <path d="M48 104l17-16M50 118l17-16M95 104l17-16M96 118l17-16" stroke="${light}" stroke-width="3" opacity=".28"/>
      <path d="M18 70h16l3.5 66H25zM142 70h-16l-3.5 66H135z" fill="url(#${u('g')})"/><path d="M18 70h3l6.3 66H25zM126 70h2.200l-3.4 66h-2.300z" fill="#fff0bd" opacity=".75"/>
      <path d="M24.1 127h111.800l-.9 9H25z" fill="url(#${u('g')})"/><path d="M24.1 127h111.800l-.2 2H24.300z" fill="#fff0bd"/>
      ${rivets([27, 86], [29, 112], [133, 86], [131, 112], [32, 132], [128, 132])}
      <path d="M31 136h13v5H32zM116 136h13l-1 5h-12z" fill="#3b1d08"/></g>`;
    const lid = `<g class="cr-lid">
      <path d="M31 34h98l15 20H16z" fill="url(#${u('t')})"/><path d="M31 34h98l1.5 2H29.500z" fill="#fff" opacity=".7"/>
      <path d="M38 38.500h37l-3 11.500H29zM85 38.500h37l9 11.500H88z" fill="#fff" opacity=".13"/>
      <path d="M31 34h13L33 54H16zM129 34h-13l11 20h17z" fill="url(#${u('g')})"/><path d="M31 34h4L20.5 54H16z" fill="#fff0bd" opacity=".8"/>
      <path d="M14 54h132v18H14z" fill="url(#${u('l')})"/><path d="M14 54h132v2.200H14z" fill="#fff" opacity=".6"/><path d="M14 69h132v3H14z" fill="#000" opacity=".25"/>
      <path d="M14 54h20v18H14zM126 54h20v18h-20z" fill="url(#${u('g')})"/><path d="M14 54h20v2H14zM126 54h20v2h-20z" fill="#fff0bd"/>${rivets([20, 63], [28, 63], [132, 63], [140, 63])}
      <path d="M72 34h16l4 20H68z" fill="url(#${u('g')})"/><path d="M72 34h16l.4 2H71.600z" fill="#fff0bd"/><path d="M68 54h24v32H68z" fill="url(#${u('g')})"/><path d="M68 54h24v2H68z" fill="#fff0bd"/>
      <path d="M80 80l20.8 12v23L80 127l-20.8-12V92z" fill="#8a4a10"/><path d="M80 78l20.8 12v23L80 125l-20.8-12V90z" fill="url(#${u('g')})"/><path d="M80 78l20.8 12v2L80 80 59.2 92v-2z" fill="#fff3cf"/>
      <path d="M80 84l15.6 9v20L80 122l-15.6-9V93z" fill="#120a1f"/><path d="M80 84l15.6 9v20L80 122l-15.6-9V93z" fill="url(#${u('s')})"/>
      <g stroke="${glow}" fill="${glow}" stroke-linejoin="round" stroke-linecap="round" filter="url(#${u('f')})">${sign}</g></g>`;
    const line = (n, x1, y1, x2, y2, ...stops) => `<linearGradient id="${u(n)}" x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}">${stops.map(([at, c]) => `<stop offset="${at}" stop-color="${c}"/>`).join('')}</linearGradient>`;
    return `<svg class="cr-crate" viewBox="0 0 160 160" aria-hidden="true"><defs>${line('b', 0, 0, 0.3, 1, [0, base], [0.55, base], [1, dark])}${line('t', 0, 0, 0, 1, [0, light], [1, base])}${line('l', 0, 0, 0, 1, [0, light], [0.5, base], [1, dark])}
      ${line('g', 0, 0, 1, 1, [0, '#ffe08a'], [0.45, '#ffac2f'], [0.75, '#e2761b'], [1, '#a4480f'])}${line('i', 0, 0, 1, 0, [0, base], [0.5, '#fff'], [1, base])}
      <radialGradient id="${u('s')}"><stop stop-color="${base}" stop-opacity=".75"/><stop offset="1" stop-color="${base}" stop-opacity="0"/></radialGradient>
      <filter id="${u('f')}" x="-60%" y="-60%" width="220%" height="220%"><feGaussianBlur stdDeviation="2.2" result="a"/><feMerge><feMergeNode in="a"/><feMergeNode in="SourceGraphic"/></feMerge></filter></defs>
      ${part === 'lid' ? '' : `${part ? '' : '<ellipse class="cr-shade" cx="80" cy="142" rx="62" ry="7" fill="#000" opacity=".38"/>'}${body}`}${part === 'body' ? '' : lid}</svg>`;
  }
  return { LOOK, art };
})();
