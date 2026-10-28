'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const B = require('../src/core/pybootstrap');
const manifest = require('../resources/python-manifest.json');

test('манифест из репозитория проходит проверку (кроме хеша Python, его добавляет пользователь)', () => {
  assert.deepEqual(B.validateManifest(manifest), []);
  assert.equal(B.pythonHashMissing(manifest), true);
});

test('испорченный манифест отклоняется понятными ошибками', () => {
  const bad = { python: { version: '2.7.18', url: 'http://x', sha256: '' }, pip: { url: 'https://x', sha256: 'zz' }, requirements: [] };
  const errs = B.validateManifest(bad);
  assert.ok(errs.some((e) => e.includes('версия Python')));
  assert.ok(errs.some((e) => e.includes('https')));
  assert.ok(errs.some((e) => e.includes('sha256 для pip')));
  assert.ok(errs.some((e) => e.includes('зависимостей')));
});

test('проверка хеша: совпадение и расхождение', () => {
  const data = Buffer.from('hello world');
  const good = B.sha256(data);
  assert.equal(B.verifyHash(data, good), true);
  assert.equal(B.verifyHash(data, good.toUpperCase()), true);
  assert.throws(() => B.verifyHash(data, '0'.repeat(64)), /хеш файла не совпал/);
  assert.throws(() => B.verifyHash(data, ''), /не задан sha256/);
});

test('файл ._pth включает site и дополнительные пути', () => {
  const text = B.pthContent('3.12.7', ['C:\\app\\tg-ws-proxy']);
  assert.match(text, /^python312\.zip/);
  assert.ok(text.includes('import site'));
  assert.ok(text.includes('C:\\app\\tg-ws-proxy'));
  assert.ok(text.includes('Lib\\site-packages'));
});

test('аргументы pip для установки зависимостей', () => {
  const args = B.pipInstallArgs(['httpx[http2]==0.28.1', 'certifi==2026.10.23']);
  assert.deepEqual(args.slice(0, 2), ['-m', 'pip']);
  assert.ok(args.includes('install'));
  assert.equal(args[args.length - 1], 'certifi==2026.10.23');
});

test('подсказка для Linux по дистрибутиву', () => {
  assert.match(B.linuxHint('ubuntu'), /apt install python3/);
  assert.match(B.linuxHint('fedora'), /dnf install/);
  assert.match(B.linuxHint('unknown-distro'), /менеджер пакетов/);
});

test('Linux-часть манифеста: оба адреса https и хеши совпадают с официальными SHA256SUMS', () => {
  assert.deepEqual(B.validateLinux(manifest), []);
  assert.equal(manifest.linux.x86_64.sha256, '5ff9f0602ce964a529ed1e8555d3abab6341926d724402ba9a15e9e877191124');
  assert.equal(manifest.linux.aarch64.sha256, 'f53cca8fcd20805bddaa8bff1ef722a6918f8225d37561bd36ad901d13d580af');
});

test('архив Linux выбирается по архитектуре процессора', () => {
  assert.equal(B.linuxArchive(manifest, 'x64').arch, 'x86_64');
  assert.equal(B.linuxArchive(manifest, 'arm64').arch, 'aarch64');
  assert.throws(() => B.linuxArchive(manifest, 'ia32'), /не поддерживается/);
});

test('путь к интерпретатору зависит от системы', () => {
  assert.match(B.pythonExeIn('/d', 'linux').replace(/\\/g, '/'), /\/d\/python\/bin\/python3$/);
  assert.match(B.pythonExeIn('C:\\d', 'win32'), /python\.exe$/);
});

test('.desktop-файл автозапуска ссылается на AppImage', () => {
  const { desktopEntry } = require('../src/core/autostart');
  const text = desktopEntry('/home/user/LocalBypass-Linux.AppImage');
  assert.match(text, /^\[Desktop Entry\]/m);
  assert.match(text, /^Exec="\/home\/user\/LocalBypass-Linux\.AppImage"$/m);
});
