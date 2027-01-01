// busy.js <percent> [child]: works that much of the time; "child" starts one more of the same program after 25 s
const { spawn } = require('child_process');
const share = +process.argv[2] / 100;
if (process.argv[3] === 'child') setTimeout(() => console.log('child', spawn(process.execPath, [__filename, '1']).pid), 25000);
setInterval(() => { const end = performance.now() + 20 * share; while (performance.now() < end); }, share >= 1 ? 0 : 20);
