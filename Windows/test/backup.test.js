'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { Store } = require('../src/core/store');

function tmpStore() {
  const f = path.join(fs.mkdtempSync(path.join(os.tmpdir(), 'lb-bk-')), 'settings.json');
  return new Store(f).load();
}

test('экспорт в общем формате содержит нужные поля и не содержит секрет', () => {
  const s = tmpStore();
  s.data.vantaSecret = 'секрет';
  const b = s.exportBackup();
  assert.equal(b.format, 'localbypass-backup');
  assert.equal(b.platform, 'desktop');
  assert.ok('palette' in b.settings);
  assert.equal(JSON.stringify(b).includes('секрет'), false);
});

test('круговой обмен: экспорт, затем импорт в другое хранилище', () => {
  const a = tmpStore();
  a.data.palette = 'mint';
  a.data.customConfigs = [{ name: 'Моя', args: '-d1 -a1' }];
  const b = tmpStore();
  const n = b.importBackup(JSON.parse(JSON.stringify(a.exportBackup())));
  assert.ok(n > 0);
  assert.equal(b.data.palette, 'mint');
  assert.equal(b.data.customConfigs[0].name, 'Моя');
});

test('старый формат ПК тоже импортируется', () => {
  const s = tmpStore();
  const n = s.importBackup({ palette: 'ocean', theme: 'dark' });
  assert.equal(n, 2);
  assert.equal(s.data.palette, 'ocean');
});

test('неверные значения не применяются', () => {
  const s = tmpStore();
  s.importBackup({ format: 'localbypass-backup', version: 1, settings: { palette: 42, theme: 'dark' } });
  assert.equal(s.data.palette, 'lavender');
  assert.equal(s.data.theme, 'dark');
});
