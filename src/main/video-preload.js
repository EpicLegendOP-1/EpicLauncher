const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('job', {
  on: (fn) => ipcRenderer.on('video', (_e, n, what, data) => fn(n, what, data)),
  answer: (n, error, value) => ipcRenderer.send('video:answer', n, error, value),
  write: (data, position) => ipcRenderer.send('video:write', data, position),
});
