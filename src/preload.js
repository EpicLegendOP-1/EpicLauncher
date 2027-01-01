const { contextBridge, ipcRenderer, webUtils } = require('electron');

async function call(ch, ...args) {
  const r = await ipcRenderer.invoke(ch, ...args);
  if (!r.ok) throw new Error(r.error);
  return r.data;
}

const on = (ch) => (cb) => {
  const fn = (_e, p) => cb(p);
  ipcRenderer.on(ch, fn);
  return () => ipcRenderer.removeListener(ch, fn);
};

contextBridge.exposeInMainWorld('epic', {
  call,
  onProgress: on('progress'),
  onLog: on('game:log'),
  onLogBatch: on('game:logs-batch'),
  onGameState: on('game:state'),
  onBan: on('ban'),
  onRank: on('rank'),
  onUpdate: on('update'),
  onAccounts: on('accounts:changed'),
  onShop: on('shop'),
  onFriends: on('friends'),
  onInstances: on('instances:changed'),
  onLaunching: on('game:launching'),
  filePath: (file) => webUtils.getPathForFile(file),
});
