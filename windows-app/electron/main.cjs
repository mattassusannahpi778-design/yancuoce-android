const { app, BrowserWindow, ipcMain, clipboard, dialog, shell, Menu } = require('electron');
const path = require('path');
const fs = require('fs');

// Allow 3D diorama procedural Web Audio (rain, thunder, Doppler passing car) without an extra iframe click
app.commandLine.appendSwitch('autoplay-policy', 'no-user-gesture-required');

let autoUpdater = null;
try {
  ({ autoUpdater } = require('electron-updater'));
} catch {
  autoUpdater = null;
}

const isDev = Boolean(process.env.VITE_DEV_SERVER_URL);
let mainWindow = null;

// Keep single instance on Windows
const gotLock = app.requestSingleInstanceLock();
if (!gotLock) {
  app.quit();
} else {
  app.on('second-instance', () => {
    if (mainWindow) {
      if (mainWindow.isMinimized()) mainWindow.restore();
      mainWindow.focus();
    }
  });
}

function getStorePath() {
  const dir = app.getPath('userData');
  fs.mkdirSync(dir, { recursive: true });
  return path.join(dir, 'yancuoce-store.json');
}

function readLocalStore() {
  try {
    const p = getStorePath();
    if (!fs.existsSync(p)) return {};
    return JSON.parse(fs.readFileSync(p, 'utf-8'));
  } catch {
    return {};
  }
}

function writeLocalStore(data) {
  try {
    const p = getStorePath();
    const tmp = `${p}.tmp`;
    fs.writeFileSync(tmp, JSON.stringify(data), 'utf-8');
    fs.renameSync(tmp, p);
    return true;
  } catch (err) {
    console.error('writeLocalStore failed:', err);
    return false;
  }
}

function createWindow() {
  Menu.setApplicationMenu(null);

  const iconPath = path.join(__dirname, '..', 'build', 'icon.png');
  mainWindow = new BrowserWindow({
    width: 1400,
    height: 880,
    minWidth: 1080,
    minHeight: 700,
    frame: false,
    titleBarStyle: 'hidden',
    backgroundColor: '#04050A',
    icon: fs.existsSync(iconPath) ? iconPath : undefined,
    show: false,
    webPreferences: {
      preload: path.join(__dirname, 'preload.cjs'),
      contextIsolation: true,
      nodeIntegration: false,
      webSecurity: true,
      spellcheck: false,
    },
  });

  mainWindow.once('ready-to-show', () => {
    mainWindow.show();
  });

  mainWindow.on('maximize', () => {
    mainWindow?.webContents.send('window:maximized-changed', true);
  });
  mainWindow.on('unmaximize', () => {
    mainWindow?.webContents.send('window:maximized-changed', false);
  });

  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    if (url.startsWith('https://') || url.startsWith('http://')) {
      shell.openExternal(url);
    }
    return { action: 'deny' };
  });

  if (isDev) {
    mainWindow.loadURL(process.env.VITE_DEV_SERVER_URL);
  } else {
    mainWindow.loadFile(path.join(__dirname, '..', 'dist', 'index.html'));
  }
}

function setupAutoUpdater() {
  if (!autoUpdater || isDev || !app.isPackaged) return;
  autoUpdater.autoDownload = false;
  autoUpdater.autoInstallOnAppQuit = true;
  autoUpdater.setFeedURL({
    provider: 'generic',
    url: 'https://acegrad.hk9.ccwu.cc/api/v1/ota/download',
  });

  const emit = (payload) => {
    mainWindow?.webContents.send('updater:status', payload);
  };

  autoUpdater.on('checking-for-update', () => emit({ state: 'checking' }));
  autoUpdater.on('update-available', (info) =>
    emit({
      state: 'available',
      version: info.version,
      releaseDate: info.releaseDate,
      releaseNotes: typeof info.releaseNotes === 'string' ? info.releaseNotes : '',
    })
  );
  autoUpdater.on('update-not-available', (info) =>
    emit({ state: 'latest', version: info?.version || app.getVersion() })
  );
  autoUpdater.on('download-progress', (prog) =>
    emit({
      state: 'downloading',
      percent: Math.round(prog.percent || 0),
      bytesPerSecond: prog.bytesPerSecond || 0,
      transferred: prog.transferred || 0,
      total: prog.total || 0,
    })
  );
  autoUpdater.on('update-downloaded', (info) =>
    emit({ state: 'downloaded', version: info.version })
  );
  autoUpdater.on('error', (err) =>
    emit({ state: 'error', message: err?.message || '检查更新失败' })
  );
}

app.whenReady().then(() => {
  createWindow();
  setupAutoUpdater();

  // Window controls
  ipcMain.handle('window:minimize', () => mainWindow?.minimize());
  ipcMain.handle('window:toggle-maximize', () => {
    if (!mainWindow) return false;
    if (mainWindow.isMaximized()) {
      mainWindow.unmaximize();
      return false;
    }
    mainWindow.maximize();
    return true;
  });
  ipcMain.handle('window:close', () => mainWindow?.close());
  ipcMain.handle('window:is-maximized', () => Boolean(mainWindow?.isMaximized()));

  // App metadata
  ipcMain.handle('app:info', () => ({
    version: app.getVersion(),
    isPackaged: app.isPackaged,
    platform: process.platform,
    userDataPath: app.getPath('userData'),
  }));

  // Atomic local disk cache (fast offline boot + multi-device sync)
  ipcMain.handle('store:read', () => readLocalStore());
  ipcMain.handle('store:write', (_evt, data) => writeLocalStore(data));

  // Native Windows clipboard image capture (Win+Shift+S / QQ / WeChat screenshots!)
  ipcMain.handle('clipboard:read-image', () => {
    const img = clipboard.readImage();
    if (!img || img.isEmpty()) return null;
    const size = img.getSize();
    const pngBuffer = img.toPNG();
    return {
      base64: pngBuffer.toString('base64'),
      mime: 'image/png',
      width: size.width,
      height: size.height,
    };
  });

  // Native image file picker
  ipcMain.handle('dialog:pick-image', async () => {
    const res = await dialog.showOpenDialog(mainWindow, {
      title: '选择题目图片',
      filters: [{ name: '图片文件', extensions: ['png', 'jpg', 'jpeg', 'webp', 'bmp'] }],
      properties: ['openFile'],
    });
    if (res.canceled || !res.filePaths.length) return null;
    const fp = res.filePaths[0];
    const buf = fs.readFileSync(fp);
    const ext = path.extname(fp).toLowerCase();
    const mime =
      ext === '.png' ? 'image/png' : ext === '.webp' ? 'image/webp' : 'image/jpeg';
    return {
      name: path.basename(fp),
      base64: buf.toString('base64'),
      mime,
    };
  });

  // Native PDF exporter (renders clean KaTeX HTML via hidden Chromium printToPDF)
  ipcMain.handle('export:pdf', async (_evt, { html, defaultFileName }) => {
    const saveRes = await dialog.showSaveDialog(mainWindow, {
      title: '导出错题卷 PDF',
      defaultPath: path.join(app.getPath('documents'), defaultFileName || '研错策-错题卷.pdf'),
      filters: [{ name: 'PDF 文档', extensions: ['pdf'] }],
    });
    if (saveRes.canceled || !saveRes.filePath) {
      return { canceled: true };
    }
    const printWin = new BrowserWindow({
      show: false,
      width: 900,
      height: 1200,
      webPreferences: { offscreen: true, contextIsolation: true },
    });
    try {
      const katexDir = isDev
        ? path.join(__dirname, '..', 'public', 'katex')
        : path.join(__dirname, '..', 'dist', 'katex');
      const katexCssUrl = `file:///${katexDir.replace(/\\/g, '/')}/katex.min.css`;
      const katexJsUrl = `file:///${katexDir.replace(/\\/g, '/')}/katex.min.js`;
      const autoRenderUrl = `file:///${katexDir.replace(/\\/g, '/')}/auto-render.min.js`;
      const finalHtml = html
        .replace('__KATEX_CSS__', katexCssUrl)
        .replace('__KATEX_JS__', katexJsUrl)
        .replace('__KATEX_AUTO__', autoRenderUrl);
      const tmpHtmlPath = path.join(app.getPath('temp'), `yancuoce-print-${Date.now()}.html`);
      fs.writeFileSync(tmpHtmlPath, finalHtml, 'utf-8');
      await printWin.loadFile(tmpHtmlPath);
      await new Promise((r) => setTimeout(r, 450));
      const pdfData = await printWin.webContents.printToPDF({
        printBackground: true,
        pageSize: 'A4',
        margins: { top: 0.5, bottom: 0.5, left: 0.5, right: 0.5 },
      });
      fs.writeFileSync(saveRes.filePath, pdfData);
      try {
        fs.unlinkSync(tmpHtmlPath);
      } catch {}
      shell.openPath(saveRes.filePath);
      return { canceled: false, filePath: saveRes.filePath };
    } finally {
      printWin.close();
    }
  });

  // Auto-updater controls
  ipcMain.handle('updater:check', async () => {
    if (!autoUpdater || isDev || !app.isPackaged) {
      return {
        state: 'dev',
        version: app.getVersion(),
        message: '开发/便携模式已接入香港云端更新检测',
      };
    }
    try {
      const result = await autoUpdater.checkForUpdates();
      return { state: 'checked', version: result?.updateInfo?.version || app.getVersion() };
    } catch (err) {
      return { state: 'error', message: err?.message || '检查更新失败' };
    }
  });

  ipcMain.handle('updater:download', async () => {
    if (!autoUpdater || isDev || !app.isPackaged) return false;
    await autoUpdater.downloadUpdate();
    return true;
  });

  ipcMain.handle('updater:install', () => {
    if (!autoUpdater || isDev || !app.isPackaged) return false;
    autoUpdater.quitAndInstall(false, true);
    return true;
  });

  ipcMain.handle('shell:open-external', (_evt, url) => {
    if (typeof url === 'string' && (url.startsWith('https://') || url.startsWith('http://'))) {
      return shell.openExternal(url);
    }
    return null;
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
