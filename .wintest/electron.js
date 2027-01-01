// stands in for Electron, so launcher files run in plain Node
const Mo = require('module'), load = Mo._load, path = require('path'), dir = path.join(process.env.RUNNER_TEMP || '/tmp', 'el');
const el = { app: { getPath: (n) => path.join(dir, n), getVersion: () => '0', isPackaged: false } };
Mo._load = function (r, ...a) { return r === 'electron' ? el : load.call(this, r, ...a); };
// the test machine gives everything a low priority; the player's PC doesn't
if (process.platform === 'win32') require('os').setPriority(0, 0);
