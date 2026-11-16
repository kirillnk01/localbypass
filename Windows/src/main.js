'use strict';
const { app, BrowserWindow, Tray, Menu, ipcMain, shell, Notification, nativeImage, dialog } = require('electron');
const fs = require('node:fs');
const path = require('node:path');
const QRCode = require('qrcode');
const { makePaths } = require('./core/paths');
const { Store } = require('./core/store');
const { Sessions } = require('./core/sessions');
const { Log } = require('./core/log');
const { SysProxy } = require('./core/sysproxy');
const { Aether } = require('./core/aether');
const { Vanta } = require('./core/vanta');
const P = require('./core/presets');
const V = require('./core/validate');
const { checkSetting } = require('./core/settings-rules');
const { aggregate, toCsv } = require('./core/stats');
const { randomSecret, tgLink } = require('./core/link');
const { checkRelease, downloadRelease } = require('./core/updates');
const { fetchAnnouncement } = require('./core/announce');
const { buildDiagnostics } = require('./core/diagnostics');
const { fetchWhatsNew } = require('./core/announce');
const { buildZip, readZipEntry } = require('./core/zip');
const { toAndroidMedia, fromAndroidMedia } = require('./core/backup-media');
let uiLang = 'ru';
const tr = (ru, en) => (uiLang === 'en' ? en : ru);
const { probeSocks } = require('./core/probe');
const pyinstall = require('./core/pyinstall');
const autostart = require('./core/autostart');
const { stageBinary } = require('./core/binstage');
const { portOwner, killOwner } = require('./core/portowner');
const { portOpen, run, waitPort, directEnv } = require('./core/proc');
const { autopick } = require('./core/autopick');
const pyboot = require('./core/pybootstrap');

app.setName('LocalBypass');

const VERSION = app.getVersion();
const DC_IP = '149.154.167.220';
const UPDATE_REPO = 'kirillnk01/localbypass';
const CHANNELS = [
  'state:get', 'aether:toggle', 'aether:next', 'config:set', 'config:save', 'config:delete',
  'config:favorite', 'vanta:toggle', 'vanta:link', 'vanta:regenerate', 'vanta:telegram',
  'setting:set', 'stats:get', 'stats:csv', 'history:get', 'history:clear', 'logs:get', 'logs:clear',
  'diag:get', 'backup:export', 'backup:import', 'settings:reset', 'update:check', 'update:install',
  'probe:run', 'app:about', 'shell:open',
];

let paths, store, sessions, log, sysproxy, aether, vanta, win, tray;
let manifest = null;
let linuxPython = null;
let autopickBusy = false;
let autopickCancel = false;
let autoOffTimer = null;
let autoOffAt = 0;
let latestUpdate = null;
let announcement = null;
let quitting = false;

const cleanSettings = () => {
  const { vantaSecret, ...rest } = store.data;
  return rest;
};

function snapshot() {
  const preset = P.resolve(store.get('aetherPreset'), store.get('customConfigs'));
  return {
    version: VERSION,
    platform: process.platform,
    aether: aether.snapshot(),
    vanta: vanta.snapshot(),
    autoOffAt,
    settings: cleanSettings(),
    builtins: P.listFor(process.platform),
    tags: P.TAGS,
    preset,
    binFound: fs.existsSync(paths.byedpi),
    tgwsFound: fs.existsSync(path.join(paths.tgwsDir, 'proxy')),
    update: latestUpdate,
    maxCustom: P.MAX_CUSTOM,
    python: pythonInfo(),
    announcement,
  };
}

/** Какой Python используется: встроенный (Windows, если установлен) или из настроек. */
function pythonFor() {
  if (pyinstall.status(paths.pythonDir, manifest) === 'ready') return pyinstall.pythonExe(paths.pythonDir);
  return store.get('pythonPath');
}

/** Автозапуск: Windows — реестр через Electron, Linux — файл .desktop. */
function applyAutostart(on) {
  if (process.platform === 'win32') app.setLoginItemSettings({ openAtLogin: !!on });
  else if (process.platform === 'linux') autostart.setAutostart(!!on, process.env.APPIMAGE || process.execPath);
}

function linuxOsId() {
  try {
    const m = /^ID=["']?([^"'\n]+)/m.exec(fs.readFileSync('/etc/os-release', 'utf8'));
    return m ? m[1] : '';
  } catch (_) {
    return '';
  }
}

function pythonInfo() {
  if (!paths) return { platform: process.platform, status: 'missing', message: '' };
  const st = pyinstall.status(paths.pythonDir, manifest);
  if (st === 'ready') return { platform: process.platform, status: 'ready', message: tr('Встроенный Python готов', 'Bundled Python is ready') };
  const text = {
    missing: tr('Python для Vanta не установлен', 'Python for Vanta is not installed'),
    broken: tr('Python для Vanta повреждён или устарел', 'Python for Vanta is damaged or outdated'),
  };
  return { platform: process.platform, status: st, message: text[st] };
}

function broadcast() {
  if (win && !win.isDestroyed()) win.webContents.send('state:changed', snapshot());
  buildTray();
}

/** Системное уведомление: само пропадает через 6 секунд. */
function notify(title, body) {
  if (!Notification.isSupported()) return;
  const n = new Notification({ title, body, silent: true, timeoutType: 'default' });
  n.show();
  setTimeout(() => n.close(), 6000);
}

function setAutoOff(minutes) {
  clearTimeout(autoOffTimer);
  autoOffTimer = null;
  autoOffAt = 0;
  if (minutes > 0) {
    autoOffAt = Date.now() + minutes * 60000;
    autoOffTimer = setTimeout(async () => {
      log.info('AutoOff', `автоотключение через ${minutes} мин`);
      await aether.stop();
      autoOffAt = 0;
      broadcast();
    }, minutes * 60000);
  }
}

async function toggleAether() {
  const s = aether.status;
  if (s === 'ON' || s === 'STARTING') {
    setAutoOff(0);
    await aether.stop();
  } else {
    const preset = P.resolve(store.get('aetherPreset'), store.get('customConfigs'));
    await aether.start(preset.args);
    if (aether.status === 'ON') {
      store.set('usage', { ...store.get('usage'), [preset.id]: (store.get('usage')[preset.id] || 0) + 1 });
      setAutoOff(store.get('autoOffMinutes'));
    }
  }
  broadcast();
}

async function toggleVanta() {
  const s = vanta.status;
  if (s === 'ON' || s === 'STARTING') {
    await vanta.stop();
  } else {
    if (!store.get('vantaSecret')) store.set('vantaSecret', randomSecret());
    await vanta.start({ port: store.get('vantaPort'), secret: store.get('vantaSecret'), dcIp: DC_IP });
  }
  broadcast();
}

function buildTray() {
  if (!tray) return;
  const menu = Menu.buildFromTemplate([
    { label: tr('Открыть LocalBypass', 'Open LocalBypass'), click: () => showWindow() },
    { type: 'separator' },
    { label: aether.status === 'ON' ? tr('Aether: выключить', 'Aether: turn off') : tr('Aether: включить', 'Aether: turn on'), click: () => toggleAether() },
    { label: vanta.status === 'ON' ? tr('Vanta: выключить', 'Vanta: turn off') : tr('Vanta: включить', 'Vanta: turn on'), click: () => toggleVanta() },
    { type: 'separator' },
    { label: tr('Выход', 'Quit'), click: () => { quitting = true; app.quit(); } },
  ]);
  tray.setContextMenu(menu);
  tray.setToolTip(`LocalBypass · Aether: ${aether.status} · Vanta: ${vanta.status}`);
}

function showWindow() {
  if (!win) return createWindow();
  if (win.isMinimized()) win.restore();
  win.show();
  win.focus();
}

function createWindow() {
  win = new BrowserWindow({
    width: 1180,
    height: 780,
    minWidth: 380,
    minHeight: 560,
    backgroundColor: '#141218',
    title: 'LocalBypass',
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: false,
    },
  });
  win.loadFile(path.join(__dirname, 'renderer', 'index.html'));
  win.on('close', (e) => {
    // В Windows закрытие прячет окно в трей. В Linux не все окружения показывают трей,
    // поэтому там закрытие просто завершает программу (Aether и Vanta выключатся).
    if (!quitting && process.platform === 'win32') {
      e.preventDefault();
      win.hide();
    }
  });
  win.on('closed', () => { win = null; });
}

function createTray() {
  const icon = nativeImage.createFromPath(path.join(__dirname, '..', 'resources', 'icon.png'));
  tray = new Tray(icon.isEmpty() ? nativeImage.createEmpty() : icon.resize({ width: 32, height: 32 }));
  tray.setToolTip('LocalBypass');
  tray.on('click', () => showWindow());
  buildTray();
}

function registerIpc() {
  const handle = (name, fn) => ipcMain.handle(name, async (_e, payload) => fn(payload));
  handle('state:get', () => snapshot());
  handle('aether:toggle', async () => { await toggleAether(); return snapshot(); });
  handle('aether:next', async () => {
    store.set('aetherPreset', P.nextBuiltinId(store.get('aetherPreset')));
    if (aether.status === 'ON' || aether.status === 'STARTING') {
      await toggleAether();
      await toggleAether();
    }
    broadcast();
    return snapshot();
  });
  handle('config:set', async (id) => {
    if (typeof id !== 'string') throw new Error(tr('Неверная конфигурация', 'Invalid configuration'));
    store.set('aetherPreset', id);
    if (aether.status === 'ON' || aether.status === 'STARTING') {
      await toggleAether(); // выключаем
      await toggleAether(); // включаем с новой конфигурацией
    }
    broadcast();
    return snapshot();
  });
  handle('config:save', ({ name, args }) => {
    const list = store.get('customConfigs');
    const parsed = V.parseArgs(args);
    if (!V.isConfigName(name)) throw new Error(tr('Имя от 1 до 32 символов, без табов', 'Name must be 1 to 32 characters, no tabs'));
    if (!parsed || parsed.length === 0) throw new Error(tr('Параметры некорректны или пусты', 'Parameters are invalid or empty'));
    const idx = list.findIndex((c) => c.name === name.trim());
    if (idx < 0 && list.length >= P.MAX_CUSTOM) throw new Error(tr(`Можно сохранить не больше ${P.MAX_CUSTOM} своих конфигураций`, `You can save up to ${P.MAX_CUSTOM} custom configurations`));
    const next = [...list];
    if (idx >= 0) next[idx] = { name: name.trim(), args: args.trim() }; else next.push({ name: name.trim(), args: args.trim() });
    store.set('customConfigs', next);
    broadcast();
    return snapshot();
  });
  handle('config:delete', (name) => {
    store.set('customConfigs', store.get('customConfigs').filter((c) => c.name !== name));
    const id = P.CUSTOM_PREFIX + name;
    if (store.get('aetherPreset') === id) store.set('aetherPreset', P.DEFAULT_ID);
    store.set('favorites', store.get('favorites').filter((f) => f !== id));
    broadcast();
    return snapshot();
  });
  handle('config:favorite', (id) => {
    const fav = store.get('favorites');
    store.set('favorites', fav.includes(id) ? fav.filter((f) => f !== id) : [...fav, id]);
    broadcast();
    return snapshot();
  });
  handle('vanta:toggle', async () => { await toggleVanta(); return snapshot(); });
  handle('vanta:link', async () => {
    if (!store.get('vantaSecret')) store.set('vantaSecret', randomSecret());
    const link = tgLink(store.get('vantaPort'), store.get('vantaSecret'));
    const qr = await QRCode.toDataURL(link, { margin: 1, width: 240, color: { dark: '#2A0A4A', light: '#FFFFFF' } });
    return { link, qr };
  });
  handle('vanta:regenerate', () => {
    if (vanta.status !== 'OFF') throw new Error(tr('Сначала выключите Vanta', 'Turn off Vanta first'));
    store.set('vantaSecret', randomSecret());
    broadcast();
    return snapshot();
  });
  handle('vanta:telegram', async () => {
    if (!store.get('vantaSecret')) store.set('vantaSecret', randomSecret());
    await shell.openExternal(tgLink(store.get('vantaPort'), store.get('vantaSecret')));
    return true;
  });
  handle('setting:set', async ({ key, value }) => {
    const err = checkSetting(key, value);
    if (err) throw new Error(err);
    if (key === 'aetherPort') {
      if (aether.status !== 'OFF' && aether.status !== 'ERROR') throw new Error(tr('Сначала выключите Aether', 'Turn off Aether first'));
      aether.port = value;
    }
    store.set(key, value);
    if (key === 'autostart') applyAutostart(value);
    if (key === 'autoOffMinutes' && aether.status === 'ON') setAutoOff(value);
    broadcast();
    return snapshot();
  });
  handle('today:get', () => {
    const start = new Date();
    start.setHours(0, 0, 0, 0);
    const today = sessions.all().filter((s) => s.kind === 'aether' && s.end >= start.getTime());
    const last = today.reduce((m, s) => Math.max(m, s.end), 0);
    const totalSec = Math.round(today.reduce((a, s) => a + (s.end - s.start), 0) / 1000);
    const rx = today.reduce((a, s) => a + (s.rx || 0), 0);
    const tx = today.reduce((a, s) => a + (s.tx || 0), 0);
    return { count: today.length, last, totalSec, rx, tx };
  });
  handle('stats:get', ({ days = 7 } = {}) => {
    const d = days === 30 ? 30 : 7;
    const agg = aggregate(sessions.all(), d);
    return { ...agg, days: d, usage: store.get('usage') };
  });
  handle('stats:csv', async () => {
    const r = await dialog.showSaveDialog(win, { defaultPath: 'localbypass-stats.csv', filters: [{ name: 'CSV', extensions: ['csv'] }] });
    if (r.canceled || !r.filePath) return false;
    fs.writeFileSync(r.filePath, toCsv(sessions.all()), 'utf8');
    return true;
  });
  handle('history:get', () => sessions.all().slice(-50).reverse());
  handle('history:clear', () => { sessions.clear(); return true; });
  handle('logs:get', () => log.lines(400));
  handle('logs:clear', () => { log.clear(); return true; });
  handle('lang:set', (l) => { uiLang = l === 'en' ? 'en' : 'ru'; buildTray(); });
  handle('whatsnew:get', () => fetchWhatsNew());
  handle('diag:get', () => buildDiagnostics({
    version: VERSION, platform: process.platform, aether: aether.snapshot(), vanta: vanta.snapshot(),
    preset: P.resolve(store.get('aetherPreset'), store.get('customConfigs')), logLines: log.lines(40), store,
  }));
  handle('backup:export', async (extra) => {
    const r = await dialog.showSaveDialog(win, { defaultPath: 'localbypass-backup.zip', filters: [{ name: 'ZIP', extensions: ['zip'] }, { name: 'JSON', extensions: ['json'] }] });
    if (r.canceled || !r.filePath) return false;
    const payload = { ...store.exportBackup(), ...toAndroidMedia(extra), extra: extra || null };
    const json = Buffer.from(JSON.stringify(payload, null, 2), 'utf8');
    // ZIP: обои и стикеры внутри архива вместе с настройками; .json — прежний формат
    fs.writeFileSync(r.filePath, r.filePath.toLowerCase().endsWith('.json') ? json : buildZip([{ name: 'backup.json', data: json }]));
    return true;
  });
  handle('backup:import', async () => {
    const r = await dialog.showOpenDialog(win, { filters: [{ name: 'Резервная копия', extensions: ['zip', 'json'] }], properties: ['openFile'] });
    if (r.canceled || !r.filePaths[0]) return null;
    const raw = fs.readFileSync(r.filePaths[0]);
    const isZip = raw[0] === 0x50 && raw[1] === 0x4b; // сигнатура PK
    const obj = JSON.parse((isZip ? readZipEntry(raw, 'backup.json') : raw).toString('utf8'));
    const applied = store.importBackup(obj);
    broadcast();
    // Обои и стикеры: из формата Android (images) или из данных интерфейса (extra)
    const media = fromAndroidMedia(obj);
    // Язык: из копии ПК (extra.language) или из копии Android (android.language)
    const lang = (obj.extra && obj.extra.language) || (obj.android && obj.android.language) || null;
    return { applied, extra: { ...(media || obj.extra || {}), language: lang } };
  });
  handle('settings:reset', () => {
    store.reset();
    broadcast();
    return snapshot();
  });
  handle('update:check', ({ beta = false } = {}) => runUpdateCheck(!!beta, true));
  handle('update:download', async () => {
    if (!latestUpdate) throw new Error(tr('Сначала проверьте обновления', 'Check for updates first'));
    await downloadNow(latestUpdate);
    return snapshot();
  });
  handle('update:install', async () => {
    if (!latestUpdate || !latestUpdate.file) throw new Error(tr('Сначала скачайте обновление', 'Download the update first'));
    if (process.platform === 'linux') {
      // AppImage нельзя «установить»: делаем исполняемым и показываем в папке
      fs.chmodSync(latestUpdate.file, 0o755);
      shell.showItemInFolder(latestUpdate.file);
      return tr(`AppImage скачан: ${latestUpdate.file}. Запустите его двойным щелчком или из терминала.`, `AppImage downloaded: ${latestUpdate.file}. Run it by double-clicking or from a terminal.`);
    }
    const err = await shell.openPath(latestUpdate.file);
    if (err) throw new Error(tr(`Не удалось открыть установщик: ${err}`, `Could not open the installer: ${err}`));
    return true;
  });
  handle('probe:run', async ({ host } = {}) => {
    const h = host || store.get('testHost');
    const ms = await probeSocks(h, 443, store.get('aetherPort'));
    return { host: h, ms };
  });
  handle('py:status', () => pythonInfo());
  handle('py:install', async () => {
    if (!manifest) throw new Error(tr('Не найден resources/python-manifest.json', 'resources/python-manifest.json not found'));
    const progress = (text) => { if (win && !win.isDestroyed()) win.webContents.send('py:progress', text); };
    try {
      await pyinstall.install({ dir: paths.pythonDir, manifest, tgwsDir: paths.tgwsDir, log, progress });
    } catch (e) {
      log.error('Python', e.message);
      broadcast();
      throw e;
    }
    broadcast();
    return pythonInfo();
  });
  handle('links:get', async () => {
    const androidLink = 'https://gitlab.com/kirillnk/localbypass/-/raw/main/releases/LocalBypass.apk';
    const androidQr = await QRCode.toDataURL(androidLink, { margin: 1, width: 240, color: { dark: '#2A0A4A', light: '#FFFFFF' } });
    return { androidLink, androidQr };
  });
  // Порт занят: завершить процесс, сменить порт или отменить
  handle('port:resolve', async ({ action }) => {
    if (action === 'cancel') { aether.clearPortBusy(); broadcast(); return snapshot(); }
    const busy = aether.snapshot().portBusy;
    if (!busy) throw new Error(tr('Порт уже свободен', 'Port is already free'));
    if (action === 'kill') {
      if (!busy.owner) throw new Error(tr('Не удалось определить процесс на порту', 'Could not identify the process on the port'));
      await killOwner(busy.owner);
      if (await portOpen(busy.port)) throw new Error(tr(`Не удалось завершить «${busy.owner.name}». Завершите его вручную.`, `Could not stop “${busy.owner.name}”. Stop it manually.`));
    } else if (action === 'switch') {
      let p = busy.port + 1;
      while (p < busy.port + 50 && await portOpen(p)) p++;
      if (await portOpen(p)) throw new Error(tr('Рядом не нашлось свободного порта', 'No free port nearby'));
      store.set('aetherPort', p);
      aether.port = p;
    } else {
      throw new Error(tr('Неизвестное действие', 'Unknown action'));
    }
    aether.clearPortBusy();
    await toggleAether();
    return snapshot();
  });
  // Автоподбор: проверяем каждую конфигурацию на отдельном порту и выбираем самую быструю рабочую
  handle('autopick:run', async () => {
    if (aether.status === 'ON' || aether.status === 'STARTING') throw new Error(tr('Сначала выключите Aether', 'Turn off Aether first'));
    if (autopickBusy) throw new Error(tr('Подбор уже идёт', 'Picking is already running'));
    autopickBusy = true;
    autopickCancel = false;
    const basePort = store.get('aetherPort');
    let port = basePort + 10;
    while (port < basePort + 60 && await portOpen(port)) port++;
    const send = (p) => { if (win && !win.isDestroyed()) win.webContents.send('autopick:progress', p); };
    try {
      const r = await autopick({
        presets: P.listFor(process.platform),
        testHost: store.get('testHost'),
        port,
        startOne: async (p, pt) => {
          const child = run(aether.bin, ['--ip', '127.0.0.1', '--port', String(pt), ...p.args.split(/\s+/).filter(Boolean)], { env: directEnv() });
          if (!(await waitPort(pt, 4000))) {
            try { child.kill(); } catch (_) { /* уже завершён */ }
            return null;
          }
          return {
            stop: () => new Promise((resolve) => {
              try { child.kill(); } catch (_) { /* уже завершён */ }
              setTimeout(resolve, 300);
            }),
          };
        },
        probe: (h, t, sp) => probeSocks(h, t, sp, 8000),
        onProgress: send,
        isCancelled: () => autopickCancel,
      });
      if (r.best) store.set('aetherPreset', r.best.id);
      broadcast();
      return r;
    } finally {
      autopickBusy = false;
    }
  });
  handle('autopick:cancel', () => { autopickCancel = true; return true; });
  handle('app:about', () => ({ version: VERSION, platform: process.platform, repo: UPDATE_REPO }));
  handle('shell:open', (url) => {
    if (typeof url !== 'string' || !/^https:\/\//.test(url)) throw new Error(tr('Разрешены только https-ссылки', 'Only https links are allowed'));
    return shell.openExternal(url);
  });
}

/** Проверка обновлений. Стабильный релиз скачивается сам (если включено), бета — только по кнопке. */
async function runUpdateCheck(beta, manual) {
  const r = await checkRelease({ beta, currentVersion: VERSION, platform: process.platform });
  store.set('lastUpdateCheck', Date.now());
  latestUpdate = r.status === 'available' ? { ...r.release, file: null, message: r.message } : null;
  if (r.status === 'available' && !beta && store.get('autoUpdate')) {
    try {
      await downloadNow(latestUpdate);
    } catch (e) {
      log.error('Update', e.message);
      latestUpdate = { ...latestUpdate, file: null, message: tr(`Не удалось скачать: ${e.message}`, `Download failed: ${e.message}`) };
    }
  }
  if (!manual && r.status === 'error') log.error('Update', r.message);
  broadcast();
  return { status: r.status, message: r.message, update: latestUpdate, source: r.source || null };
}

/** Скачивание выбранного релиза с отправкой прогресса в окно. */
async function downloadNow(release) {
  const onProgress = (p) => { if (win && !win.isDestroyed()) win.webContents.send('update:progress', { ...p, version: release.version }); };
  const file = await downloadRelease({ release, dir: paths.downloadsDir, onProgress });
  latestUpdate = { ...release, file, message: tr(`Версия ${release.version} скачана. Нажмите «Установить».`, `Version ${release.version} downloaded. Click “Install”.`) };
  notify(tr('Доступно обновление', 'Update available'), latestUpdate.message);
  broadcast();
  return file;
}

async function refreshAnnouncement() {
  const next = await fetchAnnouncement();
  if (next !== announcement) {
    announcement = next;
    broadcast();
  }
}

async function startup() {
  const userData = app.getPath('userData');
  paths = makePaths({
    isPackaged: app.isPackaged,
    resourcesPath: process.resourcesPath,
    rootDir: path.join(__dirname, '..'),
    userData,
    platform: process.platform,
  });
  try { manifest = JSON.parse(fs.readFileSync(paths.pythonManifest, 'utf8')); } catch (e) { manifest = null; }
  store = new Store(paths.settingsFile).load();
  if (!store.get('vantaSecret')) store.set('vantaSecret', randomSecret());
  sessions = new Sessions(paths.sessionsFile);
  log = new Log(paths.logFile);
  sysproxy = new SysProxy(log, (owned) => store.set('proxyOwned', owned));
  if (store.get('proxyOwned')) sysproxy.restoreStale();
  const notifier = (t, b) => notify(t, b);
  // На Linux бинарник запускаем из папки данных: в AppImage права на выполнение могут потеряться
  const byedpiBin = process.platform === 'linux' ? stageBinary(paths.byedpi, path.join(paths.userData, 'bin')) : paths.byedpi;
  aether = new Aether({ bin: byedpiBin, port: store.get('aetherPort'), log, sessions, sysproxy, store, notify: notifier });
  vanta = new Vanta({ tgwsDir: paths.tgwsDir, log, sessions, store, notify: notifier, getPython: pythonFor });
  aether.on('change', broadcast);
  vanta.on('change', broadcast);
  log.info('App', `LocalBypass ${VERSION} запущен`);
  registerIpc();
  applyAutostart(store.get('autostart'));
  createWindow();
  createTray();
  if (store.get('vantaOnLaunch')) await toggleVanta();
  refreshAnnouncement();
  setInterval(refreshAnnouncement, 10 * 60 * 1000);
  if (store.get('autoUpdate') && Date.now() - store.get('lastUpdateCheck') > 12 * 3600 * 1000) {
    runUpdateCheck(false, false).catch((e) => log.error('Update', e.message));
  }
}

const gotLock = app.requestSingleInstanceLock();
if (!gotLock) {
  app.quit();
} else {
  app.on('second-instance', () => showWindow());
  app.whenReady().then(startup);
  app.on('window-all-closed', () => { /* остаёмся в трее */ });
  app.on('before-quit', async () => {
    quitting = true;
    clearTimeout(autoOffTimer);
    if (aether) await aether.stop();
    if (vanta) await vanta.stop();
  });
  app.on('activate', () => showWindow());
}
