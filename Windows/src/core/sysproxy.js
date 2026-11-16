'use strict';
const { execFile } = require('node:child_process');

function exec(cmd, args) {
  return new Promise((resolve, reject) => {
    execFile(cmd, args, { windowsHide: true }, (err, stdout) => {
      if (err) reject(err); else resolve(String(stdout));
    });
  });
}

const WIN_KEY = 'HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings';

/**
 * Системный SOCKS5-прокси. Windows: реестр WinINET (браузеры Chromium/Edge и часть приложений).
 * Linux: GNOME через gsettings. Другие окружения — настройте прокси вручную.
 */
class SysProxy {
  constructor(log, onOwn) {
    this.log = log;
    this.onOwn = onOwn || (() => {});
    this.saved = null;
  }

  async enableSocks(port) {
    if (process.platform === 'win32') {
      const enable = await this.winQuery('ProxyEnable');
      const server = await this.winQuery('ProxyServer');
      this.saved = { platform: 'win32', enable, server };
      await exec('reg', ['add', WIN_KEY, '/v', 'ProxyEnable', '/t', 'REG_DWORD', '/d', '1', '/f']);
      await exec('reg', ['add', WIN_KEY, '/v', 'ProxyServer', '/t', 'REG_SZ', '/d', `socks=127.0.0.1:${port}`, '/f']);
      this.log.info('Proxy', `системный SOCKS5 включён: 127.0.0.1:${port}`);
      this.onOwn(true);
      return true;
    }
    if (process.platform === 'linux') {
      const mode = (await exec('gsettings', ['get', 'org.gnome.system.proxy', 'mode'])).trim().replace(/'/g, '');
      this.saved = { platform: 'linux', mode };
      await exec('gsettings', ['set', 'org.gnome.system.proxy.socks', 'host', '127.0.0.1']);
      await exec('gsettings', ['set', 'org.gnome.system.proxy.socks', 'port', String(port)]);
      await exec('gsettings', ['set', 'org.gnome.system.proxy', 'mode', 'manual']);
      this.log.info('Proxy', `системный SOCKS5 включён (GNOME): 127.0.0.1:${port}`);
      return true;
    }
    this.log.info('Proxy', 'системный прокси на этой платформе не настраивается автоматически');
    return false;
  }

  async disable() {
    if (!this.saved) return;
    const s = this.saved;
    this.saved = null;
    try {
      if (s.platform === 'win32') {
        await exec('reg', ['add', WIN_KEY, '/v', 'ProxyEnable', '/t', 'REG_DWORD', '/d', s.enable ?? '0', '/f']);
        if (s.server) await exec('reg', ['add', WIN_KEY, '/v', 'ProxyServer', '/t', 'REG_SZ', '/d', s.server, '/f']);
      } else if (s.platform === 'linux') {
        await exec('gsettings', ['set', 'org.gnome.system.proxy', 'mode', s.mode || 'none']);
      }
      this.log.info('Proxy', 'системный прокси восстановлен');
      this.onOwn(false);
    } catch (e) {
      this.log.error('Proxy', `не удалось восстановить прокси: ${e.message}`);
    }
  }

  /** После аварии: если прошлый сеанс включил прокси и не выключил его, отключаем. */
  async restoreStale() {
    try {
      if (process.platform === 'win32') {
        await exec('reg', ['add', WIN_KEY, '/v', 'ProxyEnable', '/t', 'REG_DWORD', '/d', '0', '/f']);
      } else if (process.platform === 'linux') {
        await exec('gsettings', ['set', 'org.gnome.system.proxy', 'mode', 'none']);
      }
      this.log.info('Proxy', 'сброшен системный прокси, оставшийся после прошлого сеанса');
    } catch (e) {
      this.log.error('Proxy', `не удалось сбросить прокси: ${e.message}`);
    }
    this.onOwn(false);
  }

  /** Читает значение из реестра Windows: REG_DWORD 0x1 или строка. */
  async winQuery(name) {
    try {
      const out = await exec('reg', ['query', WIN_KEY, '/v', name]);
      const line = out.split(/\r?\n/).find((l) => l.includes(name));
      if (!line) return null;
      const parts = line.trim().split(/\s{2,}/);
      const value = parts[parts.length - 1];
      if (value.startsWith('0x')) return String(parseInt(value, 16));
      return value;
    } catch (_) {
      return null;
    }
  }
}

module.exports = { SysProxy };
