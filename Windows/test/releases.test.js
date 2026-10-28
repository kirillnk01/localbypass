'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const R = require('../src/core/releases');

const assets = [
  { name: 'LocalBypass-Setup-1.10.1.exe', size: 100, browser_download_url: 'https://x/a.exe' },
  { name: 'LocalBypass-1.10.1.AppImage', size: 200, browser_download_url: 'https://x/a.AppImage' },
  { name: 'app-final.apk', size: 300, browser_download_url: 'https://x/a.apk' },
];

test('pickAsset выбирает файл под платформу', () => {
  assert.equal(R.pickAsset(assets, 'win32').name, 'LocalBypass-Setup-1.10.1.exe');
  assert.equal(R.pickAsset(assets, 'linux').name, 'LocalBypass-1.10.1.AppImage');
  assert.equal(R.pickAsset(assets, 'darwin'), null);
  assert.equal(R.pickAsset([{ name: 'app.apk' }], 'win32'), null);
});

test('pickRelease: стабильный канал пропускает pre-release', () => {
  const list = [
    { tag_name: 'v2.0.0-beta.1', prerelease: true, assets },
    { tag_name: 'v1.10.1', prerelease: false, assets },
  ];
  assert.equal(R.pickRelease(list, false, 'win32').tag_name, 'v1.10.1');
  assert.equal(R.pickRelease(list, true, 'win32').tag_name, 'v2.0.0-beta.1');
});

test('pickRelease: черновики и релизы без файлов пропускаются', () => {
  const list = [
    { tag_name: 'v3.0.0', draft: true, assets },
    { tag_name: 'v2.0.0', assets: [{ name: 'readme.txt' }] },
    { tag_name: 'v1.10.1', assets },
  ];
  assert.equal(R.pickRelease(list, false, 'win32').tag_name, 'v1.10.1');
  assert.equal(R.pickRelease([], false, 'win32'), null);
});

test('parseRelease: собирает поля для интерфейса', () => {
  const p = R.parseRelease({ tag_name: 'v1.10.1', assets, body: 'Notes', html_url: 'u', published_at: 'd' }, 'win32');
  assert.equal(p.version, '1.10.1');
  assert.equal(p.assetName, 'LocalBypass-Setup-1.10.1.exe');
  assert.equal(p.versionOk, true);
  assert.equal(R.parseRelease({ tag_name: 'релиз', assets }, 'win32').versionOk, false);
});

test('Windows: находит .exe, а при его отсутствии .msi', () => {
  const msiOnly = [{ name: 'LocalBypass-1.10.1.msi', size: 5 }, { name: 'app-final.apk', size: 6 }];
  assert.equal(R.pickAsset(msiOnly, 'win32').name, 'LocalBypass-1.10.1.msi');
  assert.equal(R.pickAsset(assets, 'win32').name, 'LocalBypass-Setup-1.10.1.exe');
});

test('APK не выбирается ни для одной платформы настольной версии', () => {
  const apkOnly = [{ name: 'app-final.apk', size: 6 }];
  assert.equal(R.pickAsset(apkOnly, 'win32'), null);
  assert.equal(R.pickAsset(apkOnly, 'linux'), null);
});
