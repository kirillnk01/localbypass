'use strict';
const path = require('node:path');

/**
 * Пути к файлам. В разработке — относительно корня проекта, в установленной программе — в resources.
 * Получает уже готовые значения, поэтому легко тестируется.
 */
function makePaths({ isPackaged, resourcesPath, rootDir, userData, platform }) {
  const binDir = isPackaged ? path.join(resourcesPath, 'bin') : path.join(rootDir, 'bin');
  const tgwsDir = isPackaged ? path.join(resourcesPath, 'tg-ws-proxy') : path.join(rootDir, 'resources', 'tg-ws-proxy');
  const exe = (name) => (platform === 'win32' ? `${name}.exe` : name);
  return {
    userData,
    binDir,
    tgwsDir,
    byedpi: path.join(binDir, exe('ciadpi')),
    settingsFile: path.join(userData, 'settings.json'),
    sessionsFile: path.join(userData, 'sessions.jsonl'),
    logFile: path.join(userData, 'app.log'),
    downloadsDir: path.join(userData, 'updates'),
    pythonDir: path.join(userData, 'python'),
    pythonManifest: isPackaged ? path.join(resourcesPath, 'python-manifest.json') : path.join(rootDir, 'resources', 'python-manifest.json'),
  };
}

module.exports = { makePaths };
