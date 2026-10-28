'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { Store, DEFAULTS } = require('../src/core/store');

function tmpFile(name) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'lb-'));
  return path.join(dir, name);
}

test('без файла берутся значения по умолчанию', () => {
  const s = new Store(tmpFile('settings.json')).load();
  assert.equal(s.get('palette'), 'lavender');
  assert.equal(s.get('vantaPort'), 1443);
});

test('сохранение и повторная загрузка', () => {
  const f = tmpFile('settings.json');
  const a = new Store(f).load();
  a.set('palette', 'ocean');
  const b = new Store(f).load();
  assert.equal(b.get('palette'), 'ocean');
});

test('set отклоняет неизвестные ключи', () => {
  const s = new Store(tmpFile('settings.json')).load();
  assert.throws(() => s.set('hack', 1));
});

test('экспорт без секрета Vanta', () => {
  const s = new Store(tmpFile('settings.json')).load();
  s.set('vantaSecret', 'deadbeef');
  assert.equal(s.exportable().vantaSecret, undefined);
});

test('импорт применяет только известные ключи нужного типа', () => {
  const s = new Store(tmpFile('settings.json')).load();
  const n = s.importObject({ palette: 'coral', showUptime: 'nope', unknown: 1, vantaSecret: 'x' });
  assert.equal(n, 1);
  assert.equal(s.get('palette'), 'coral');
  assert.equal(s.get('showUptime'), DEFAULTS.showUptime);
  assert.equal(s.get('vantaSecret'), '');
});

test('сброс сохраняет секрет и свои конфигурации', () => {
  const s = new Store(tmpFile('settings.json')).load();
  s.set('vantaSecret', 'abc123');
  s.set('customConfigs', [{ name: 'Моя', args: '-d1' }]);
  s.set('palette', 'mint');
  s.reset();
  assert.equal(s.get('palette'), 'lavender');
  assert.equal(s.get('vantaSecret'), 'abc123');
  assert.equal(s.get('customConfigs').length, 1);
});
