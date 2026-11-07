'use strict';
const fs = require('node:fs');
const path = require('node:path');

/** Значения по умолчанию. Только эти ключи можно читать и менять из интерфейса. */
// Ключи, которые входят в общий формат резервной копии (совпадают с Android)
const CANONICAL = ['palette', 'theme', 'powerShape', 'cornerStyle', 'textScale', 'bgShape', 'bgOpacity',
  'showLabels', 'reduceMotion', 'autoOffMinutes', 'vantaOnLaunch', 'rememberTab', 'confirmStop',
  'probeAfterStart', 'showUptime', 'notifyErrors', 'season', 'effects', 'batterySaver'];

const DEFAULTS = {
  theme: 'system',            // system | light | dark | amoled | schedule
  palette: 'lavender',
  season: 'auto',
  effects: 'mid',
  batterySaver: true,        // lavender | coral | mint | ocean | sunset
  powerShape: 'cookie',       // cookie | circle | squircle | flower
  cornerStyle: 1,             // 0 мягкое, 1 выразительное, 2 максимум
  textScale: 1,               // 0.9 | 1 | 1.15
  compact: 'auto',            // auto | always | never
  showUptime: true,
  showLabels: true,
  bgShape: 'cookie',          // cookie | flower | squircle | circle | none
  bgOpacity: 1,               // 0 слабая, 1 средняя, 2 сильная
  bgAnimate: false,
  reduceMotion: false,
  autoOffMinutes: 0,          // 0 | 30 | 60 | 120
  confirmStop: false,
  notifyErrors: true,
  probeAfterStart: false,
  testHost: 'www.google.com',
  autoReconnect: true,
  aetherPreset: process.platform === 'win32' ? 'w1' : 'l1',
  customConfigs: [],          // [{ name, args }]
  favorites: [],              // ['b1', 'custom:Имя', ...]
  usage: {},
  easter: [],                 // найденные пасхалки                  // { idКонфигурации: сколько раз запускалась }
  aetherPort: 1080,           // порт ByeDPI (SOCKS5)
  proxyOwned: false,          // программа включила системный прокси и ещё не выключила
  systemProxy: true,          // выставлять системный SOCKS5-прокси при включении Aether
  vantaPort: 1443,
  vantaSecret: '',
  vantaOnLaunch: false,
  autostart: false,
  pythonPath: process.platform === 'win32' ? 'py' : 'python3',
  autoUpdate: true,
  betaUpdates: false,
  lastUpdateCheck: 0,
  dismissedUpdate: '',
  lastSeenVersion: '',
  onboarded: false,
  rememberTab: true,
  lastTab: 'aether',
};

class Store {
  constructor(file) {
    this.file = file;
    this.data = { ...DEFAULTS, customConfigs: [], favorites: [], usage: {} };
  }

  load() {
    try {
      const raw = JSON.parse(fs.readFileSync(this.file, 'utf8'));
      for (const key of Object.keys(DEFAULTS)) {
        if (raw[key] !== undefined) this.data[key] = raw[key];
      }
    } catch (_) {
      // Файла ещё нет или он повреждён: работаем с настройками по умолчанию
    }
    return this;
  }

  save() {
    fs.mkdirSync(path.dirname(this.file), { recursive: true });
    const tmp = `${this.file}.tmp`;
    fs.writeFileSync(tmp, JSON.stringify(this.data, null, 2), 'utf8');
    fs.renameSync(tmp, this.file);
  }

  get(key) {
    return this.data[key];
  }

  set(key, value) {
    if (!(key in DEFAULTS)) throw new Error(`Неизвестная настройка: ${key}`);
    this.data[key] = value;
    this.save();
  }

  /** Все настройки для резервной копии: без секрета Vanta. */
  exportable() {
    const { vantaSecret, ...rest } = this.data;
    return rest;
  }

  /** Резервная копия в общем формате (читается и на Android). */
  exportBackup() {
    const settings = {};
    for (const key of CANONICAL) if (this.data[key] !== undefined) settings[key] = this.data[key];
    return { format: 'localbypass-backup', version: 1, platform: 'desktop', settings, customConfigs: this.data.customConfigs || [] };
  }

  /** Импорт: общий формат и старый формат ПК. Возвращает число применённых значений. */
  importBackup(obj) {
    if (!obj || typeof obj !== 'object') return 0;
    if (obj.format !== 'localbypass-backup') return this.importObject(obj);
    let applied = 0;
    const s = obj.settings || {};
    for (const key of CANONICAL) {
      if (s[key] !== undefined && typeof s[key] === typeof DEFAULTS[key]) {
        this.data[key] = s[key];
        applied++;
      }
    }
    if (Array.isArray(obj.customConfigs)) {
      const valid = obj.customConfigs
        .filter((c) => c && typeof c.name === 'string' && typeof c.args === 'string' && c.name.length <= 32 && c.args.length <= 300)
        .slice(0, 10);
      this.data.customConfigs = valid;
      applied += valid.length;
    }
    this.save();
    return applied;
  }

  /** Импорт из резервной копии: только известные ключи. Возвращает число применённых. */
  importObject(obj) {
    let applied = 0;
    for (const key of Object.keys(DEFAULTS)) {
      if (key === 'vantaSecret') continue;
      if (obj[key] !== undefined && typeof obj[key] === typeof DEFAULTS[key]) {
        this.data[key] = obj[key];
        applied++;
      }
    }
    this.save();
    return applied;
  }

  /** Сброс настроек. Секрет, свои конфигурации и избранное сохраняются. */
  reset() {
    const keep = { vantaSecret: this.data.vantaSecret, customConfigs: this.data.customConfigs, onboarded: true };
    this.data = { ...DEFAULTS, ...keep };
    this.save();
  }
}

module.exports = { Store, DEFAULTS };
