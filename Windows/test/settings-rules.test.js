'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { checkSetting } = require('../src/core/settings-rules');

test('допустимые значения принимаются', () => {
  assert.equal(checkSetting('palette', 'mint'), null);
  assert.equal(checkSetting('autoOffMinutes', 60), null);
  assert.equal(checkSetting('vantaPort', 1443), null);
  assert.equal(checkSetting('testHost', 'www.google.com'), null);
});

test('недопустимые значения отклоняются', () => {
  assert.notEqual(checkSetting('palette', 'neon'), null);
  assert.notEqual(checkSetting('autoOffMinutes', 45), null);
  assert.notEqual(checkSetting('vantaPort', 80), null);
  assert.notEqual(checkSetting('showUptime', 'yes'), null);
});

test('служебные ключи нельзя менять из интерфейса', () => {
  assert.notEqual(checkSetting('vantaSecret', 'abc'), null);
  assert.notEqual(checkSetting('customConfigs', []), null);
  assert.notEqual(checkSetting('lastUpdateCheck', 1), null);
});
