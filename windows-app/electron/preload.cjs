const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('desktopAPI', {
  minimize: () => ipcRenderer.invoke('window:minimize'),
  toggleMaximize: () => ipcRenderer.invoke('window:toggle-maximize'),
  close: () => ipcRenderer.invoke('window:close'),
  isMaximized: () => ipcRenderer.invoke('window:is-maximized'),
  onMaximizedChanged: (cb) => {
    const fn = (_evt, val) => cb(val);
    ipcRenderer.on('window:maximized-changed', fn);
    return () => ipcRenderer.removeListener('window:maximized-changed', fn);
  },
  getAppInfo: () => ipcRenderer.invoke('app:info'),
  readStore: () => ipcRenderer.invoke('store:read'),
  writeStore: (data) => ipcRenderer.invoke('store:write', data),
  readClipboardImage: () => ipcRenderer.invoke('clipboard:read-image'),
  pickImageFile: () => ipcRenderer.invoke('dialog:pick-image'),
  exportPdf: (payload) => ipcRenderer.invoke('export:pdf', payload),
  checkUpdate: () => ipcRenderer.invoke('updater:check'),
  downloadUpdate: () => ipcRenderer.invoke('updater:download'),
  installUpdate: () => ipcRenderer.invoke('updater:install'),
  onUpdaterStatus: (cb) => {
    const fn = (_evt, payload) => cb(payload);
    ipcRenderer.on('updater:status', fn);
    return () => ipcRenderer.removeListener('updater:status', fn);
  },
  openExternal: (url) => ipcRenderer.invoke('shell:open-external', url),
});
