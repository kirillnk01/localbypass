'use strict';
// Чистая часть установки Python: проверка хешей, файл ._pth, аргументы pip, подсказки для Linux.
const crypto = require('node:crypto');

const HEX64 = /^[0-9a-f]{64}$/i;

/** Проверка манифеста. Возвращает список ошибок (пустой — всё в порядке). */
function validateManifest(m) {
  const errors = [];
  if (!m || typeof m !== 'object') return ['манифест пуст или повреждён'];
  const py = m.python || {};
  const pip = m.pip || {};
  if (!/^3\.(9|1[0-9])\.\d+$/.test(py.version || '')) errors.push('версия Python должна быть 3.9–3.19');
  if (!/^https:\/\//.test(py.url || '')) errors.push('ссылка на Python должна начинаться с https://');
  if (!/^https:\/\//.test(pip.url || '')) errors.push('ссылка на pip должна начинаться с https://');
  if (!HEX64.test(pip.sha256 || '')) errors.push('не задан sha256 для pip');
  if (!Array.isArray(m.requirements) || m.requirements.length === 0) errors.push('не задан список зависимостей');
  return errors;
}

/** Хеш архива Python пока не указан: установку нельзя начинать без проверки. */
function pythonHashMissing(m) {
  return !HEX64.test((m && m.python && m.python.sha256) || '');
}

function sha256(buffer) {
  return crypto.createHash('sha256').update(buffer).digest('hex');
}

/** Сравнивает хеш файла с ожидаемым. Бросает ошибку при расхождении. */
function verifyHash(buffer, expected) {
  if (!HEX64.test(expected || '')) throw new Error('не задан sha256 в resources/python-manifest.json');
  const actual = sha256(buffer);
  if (actual !== expected.toLowerCase()) {
    throw new Error(`хеш файла не совпал: ожидался ${expected.slice(0, 12)}…, получен ${actual.slice(0, 12)}…`);
  }
  return true;
}

/**
 * Содержимое pythonXYZ._pth для embeddable-сборки. Без строки «import site» pip не работает,
 * а дополнительные пути нужны, чтобы python -m proxy.tg_ws_proxy находил пакет.
 */
function pthContent(version, extraPaths = []) {
  const short = version.split('.').slice(0, 2).join('');
  return [`python${short}.zip`, '.', ...extraPaths, 'Lib\\site-packages', 'import site', ''].join('\r\n');
}

function pipInstallArgs(requirements) {
  return ['-m', 'pip', 'install', '--disable-pip-version-check', '--no-warn-script-location', ...requirements];
}

/** Подсказка установки Python для Linux по ID из /etc/os-release. */
function linuxHint(osId) {
  const map = {
    debian: 'sudo apt install python3 python3-pip',
    ubuntu: 'sudo apt install python3 python3-pip',
    linuxmint: 'sudo apt install python3 python3-pip',
    fedora: 'sudo dnf install python3 python3-pip',
    arch: 'sudo pacman -S python python-pip',
    opensuse: 'sudo zypper install python3 python3-pip',
  };
  const cmd = map[osId] || 'установите Python 3.9+ и pip через менеджер пакетов вашего дистрибутива';
  return `Для Vanta нужен Python 3.9+. Команда: ${cmd}`;
}

/** Ошибки в Linux-части манифеста (переносимый Python из python-build-standalone). */
function validateLinux(m) {
  const errors = [];
  const l = (m && m.linux) || {};
  if (!/^3\.(9|1[0-9])\.\d+$/.test(l.version || '')) errors.push('версия Linux-Python должна быть 3.9–3.19');
  for (const arch of ['x86_64', 'aarch64']) {
    const e = l[arch] || {};
    if (!/^https:\/\//.test(e.url || '')) errors.push(`ссылка для ${arch} должна быть https`);
    if (!HEX64.test(e.sha256 || '')) errors.push(`не задан sha256 для ${arch}`);
  }
  return errors;
}

/** Архив Linux-Python для текущей архитектуры. Бросает ошибку, если архитектура не поддерживается. */
function linuxArchive(m, nodeArch) {
  const map = { x64: 'x86_64', arm64: 'aarch64' };
  const arch = map[nodeArch];
  if (!arch) throw new Error(`архитектура ${nodeArch} не поддерживается для встроенного Python`);
  return { arch, ...m.linux[arch] };
}

/** Путь к интерпретатору внутри распакованной папки. */
function pythonExeIn(dir, platform) {
  const path = require('node:path');
  return platform === 'win32' ? path.join(dir, 'python.exe') : path.join(dir, 'python', 'bin', 'python3');
}

module.exports = { validateManifest, validateLinux, linuxArchive, pythonExeIn, pythonHashMissing, sha256, verifyHash, pthContent, pipInstallArgs, linuxHint, HEX64 };
