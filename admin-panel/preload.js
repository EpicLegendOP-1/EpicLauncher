const { contextBridge, ipcRenderer } = require('electron');
contextBridge.exposeInMainWorld('admin', {
  call: async (ch, ...a) => { const r = await ipcRenderer.invoke(ch, ...a); if (!r.ok) throw Object.assign(new Error(r.error), { status: r.status }); return r.data; },
});
