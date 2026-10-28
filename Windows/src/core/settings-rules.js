'use strict';
const V = require('./validate');

const isBool = (v) => typeof v === 'boolean';
const oneOf = (list) => (v) => list.includes(v);

/** Правила для настроек, которые можно менять из интерфейса. Всё остальное отклоняется. */
const RULES = {
  theme: oneOf(['system', 'light', 'dark', 'amoled', 'schedule']),
  palette: oneOf(['lavender', 'coral', 'mint', 'ocean', 'sunset', 'rose', 'forest', 'sand', 'aurora', 'graphite', 'midnight']),
  season: oneOf(['auto', 'autumn', 'winter', 'default']),
  effects: oneOf(['off', 'low', 'mid', 'high']),
  batterySaver: isBool,
  powerShape: oneOf(['cookie', 'circle', 'squircle', 'flower']),
  cornerStyle: oneOf([0, 1, 2]),
  textScale: oneOf([0.9, 1, 1.15]),
  compact: oneOf(['auto', 'always', 'never']),
  showUptime: isBool,
  showLabels: isBool,
  easter: (v) => Array.isArray(v) && v.every((x) => typeof x === 'string' && x.length <= 32) && v.length <= 16,
  showLabels: isBool,
  bgShape: oneOf(['cookie', 'flower', 'squircle', 'circle', 'none']),
  bgOpacity: oneOf([0, 1, 2]),
  bgAnimate: isBool,
  reduceMotion: isBool,
  autoOffMinutes: oneOf([0, 30, 60, 120]),
  confirmStop: isBool,
  notifyErrors: isBool,
  probeAfterStart: isBool,
  testHost: (v) => typeof v === 'string' && V.isHostname(v),
  autoReconnect: isBool,
  systemProxy: isBool,
  vantaPort: (v) => V.isPort(v),
  aetherPort: (v) => V.isPort(v),
  vantaOnLaunch: isBool,
  autostart: isBool,
  pythonPath: (v) => typeof v === 'string' && v.length > 0 && v.length <= 260 && !/[\n\r]/.test(v),
  autoUpdate: isBool,
  betaUpdates: isBool,
  rememberTab: isBool,
  onboarded: isBool,
  lastTab: oneOf(['aether', 'vanta', 'stats', 'settings', 'about']),
};

/** null — значение допустимо; иначе текст ошибки. */
function checkSetting(key, value) {
  if (!Object.prototype.hasOwnProperty.call(RULES, key)) return `Настройка «${key}» не редактируется.`;
  return RULES[key](value) ? null : `Недопустимое значение для «${key}».`;
}

module.exports = { RULES, checkSetting };
