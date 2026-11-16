'use strict';
// Встроенный Python для Vanta. Windows: embeddable-архив с python.org (+ pip из колеса PyPI).
// Linux: переносимый CPython из python-build-standalone (pip уже внутри, root не нужен).
const fs = require('node:fs');
const path = require('node:path');
const { run, directEnv } = require('./proc');
const B = require('./pybootstrap');

const MARK = 'installed.json';

function pythonExe(dir, platform = process.platform) {
  return B.pythonExeIn(dir, platform);
}

/** missing — нет интерпретатора; broken — нет отметки или версии не совпадают; ready — всё на месте. */
function status(dir, manifest, platform = process.platform) {
  if (!fs.existsSync(pythonExe(dir, platform))) return 'missing';
  let mark;
  try { mark = JSON.parse(fs.readFileSync(path.join(dir, MARK), 'utf8')); } catch (_) { return 'broken'; }
  if (!manifest) return 'broken';
  if (platform === 'win32') {
    return mark.python === manifest.python.version && mark.pip === manifest.pip.version ? 'ready' : 'broken';
  }
  return mark.python === manifest.linux.version && mark.platform === 'linux' ? 'ready' : 'broken';
}

function exec(cmd, args, log, cwd) {
  return new Promise((resolve) => {
    run(cmd, args, { cwd, env: directEnv(), onLine: (l) => log.info('Python', l), onExit: (code) => resolve(code) });
  });
}

async function download(url, fetchImpl) {
  const r = await fetchImpl(url, { redirect: 'follow', headers: { 'User-Agent': 'LocalBypass' } });
  if (!r.ok) throw new Error(`скачивание не удалось: ${r.status}`);
  const buf = Buffer.from(await r.arrayBuffer());
  if (buf.length < 1024) throw new Error('файл слишком маленький, похоже на ошибку сервера');
  return buf;
}

/** Скачивание с кэшем: файл из кэша используется, только если его хеш совпал. */
async function fetchVerified(url, file, sha, fetchImpl) {
  if (fs.existsSync(file)) {
    const buf = fs.readFileSync(file);
    try { B.verifyHash(buf, sha); return buf; } catch (_) { fs.unlinkSync(file); }
  }
  const buf = await download(url, fetchImpl);
  B.verifyHash(buf, sha);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, buf);
  return buf;
}

async function installWindows({ dir, manifest, tgwsDir, log, progress, fetchImpl }) {
  const errs = B.validateManifest(manifest);
  if (errs.length) throw new Error('Манифест Python: ' + errs.join('; '));
  if (B.pythonHashMissing(manifest)) {
    throw new Error('Не указан sha256 архива Python в resources/python-manifest.json. Возьмите его на странице релиза python.org и вставьте в поле sha256.');
  }
  const dl = path.join(dir, 'download');
  fs.mkdirSync(dl, { recursive: true });

  progress('Загрузка Python…');
  const pyZip = path.join(dl, `python-${manifest.python.version}-embed-amd64.zip`);
  const pyBuf = await fetchVerified(manifest.python.url, pyZip, manifest.python.sha256, fetchImpl);
  log.info('Python', `архив проверен (sha256 совпал), ${Math.round(pyBuf.length / 1048576)} МБ`);

  progress('Распаковка Python…');
  if (await exec('tar', ['-xf', pyZip, '-C', dir], log) !== 0) throw new Error('не удалось распаковать Python (tar)');
  fs.writeFileSync(path.join(dir, `python${manifest.python.version.split('.').slice(0, 2).join('')}._pth`),
    B.pthContent(manifest.python.version, [tgwsDir]));

  progress('Установка pip…');
  const pipWhl = path.join(dl, `pip-${manifest.pip.version}.whl`);
  await fetchVerified(manifest.pip.url, pipWhl, manifest.pip.sha256, fetchImpl);
  const site = path.join(dir, 'Lib', 'site-packages');
  fs.mkdirSync(site, { recursive: true });
  if (await exec('tar', ['-xf', pipWhl, '-C', site], log) !== 0) throw new Error('не удалось распаковать pip');

  progress('Установка зависимостей…');
  if (await exec(pythonExe(dir, 'win32'), B.pipInstallArgs(manifest.requirements), log, dir) !== 0) {
    throw new Error('pip не смог установить зависимости. Подробности в журнале.');
  }
  fs.writeFileSync(path.join(dir, MARK), JSON.stringify({
    python: manifest.python.version, pip: manifest.pip.version, installedAt: new Date().toISOString(),
  }, null, 2));
}

async function installLinux({ dir, manifest, log, progress, fetchImpl }) {
  const errs = B.validateLinux(manifest);
  if (errs.length) throw new Error('Манифест Python (Linux): ' + errs.join('; '));
  const a = B.linuxArchive(manifest, process.arch);
  const dl = path.join(dir, 'download');
  fs.mkdirSync(dl, { recursive: true });

  progress('Загрузка Python…');
  const archive = path.join(dl, `python-${manifest.linux.version}-${a.arch}.tar.gz`);
  const buf = await fetchVerified(a.url, archive, a.sha256, fetchImpl);
  log.info('Python', `архив проверен (sha256 совпал), ${Math.round(buf.length / 1048576)} МБ`);

  progress('Распаковка Python…');
  if (await exec('tar', ['-xzf', archive, '-C', dir], log) !== 0) throw new Error('не удалось распаковать Python (tar)');
  if (!fs.existsSync(pythonExe(dir, 'linux'))) throw new Error('в архиве нет python/bin/python3');

  progress('Установка зависимостей…');
  if (await exec(pythonExe(dir, 'linux'), B.pipInstallArgs(manifest.requirements), log, dir) !== 0) {
    throw new Error('pip не смог установить зависимости. Подробности в журнале.');
  }
  fs.writeFileSync(path.join(dir, MARK), JSON.stringify({
    python: manifest.linux.version, platform: 'linux', installedAt: new Date().toISOString(),
  }, null, 2));
}

/** Полная установка для текущей системы. progress(text) сообщает этап для интерфейса. */
async function install({ dir, manifest, tgwsDir, log, progress, fetchImpl = fetch, platform = process.platform }) {
  fs.mkdirSync(dir, { recursive: true });
  if (platform === 'win32') await installWindows({ dir, manifest, tgwsDir, log, progress, fetchImpl });
  else if (platform === 'linux') await installLinux({ dir, manifest, log, progress, fetchImpl });
  else throw new Error('встроенный Python поддерживается только для Windows и Linux');
  progress('Готово');
  log.info('Python', 'установлен');
  return status(dir, manifest, platform);
}

module.exports = { status, install, pythonExe };
