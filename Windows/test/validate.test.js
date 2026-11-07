'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const V = require('../src/core/validate');

test('ipv4', () => {
  assert.ok(V.isIpv4('1.1.1.1'));
  assert.ok(V.isIpv4('149.154.167.220'));
  assert.ok(!V.isIpv4('256.1.1.1'));
  assert.ok(!V.isIpv4('1.1.1'));
  assert.ok(!V.isIpv4('abc'));
});

test('порт 1024–65535', () => {
  assert.ok(V.isPort(1443));
  assert.ok(V.isPort('65535'));
  assert.ok(!V.isPort(80));
  assert.ok(!V.isPort(70000));
  assert.ok(!V.isPort('x'));
});

test('hostname', () => {
  assert.ok(V.isHostname('www.google.com'));
  assert.ok(!V.isHostname('ab'));
  assert.ok(!V.isHostname('bad host'));
});

test('parseArgs: пусто, корректно, запрещённые ключи', () => {
  assert.deepEqual(V.parseArgs(''), []);
  assert.deepEqual(V.parseArgs('-d1 -a1'), ['-d1', '-a1']);
  assert.equal(V.parseArgs('-i 1.2.3.4'), null);
  assert.equal(V.parseArgs('--port 80'), null);
  assert.equal(V.parseArgs('d1'), null);
});

test('имя конфигурации', () => {
  assert.ok(V.isConfigName('Моя'));
  assert.ok(!V.isConfigName(''));
  assert.ok(!V.isConfigName('a\tb'));
  assert.ok(!V.isConfigName('x'.repeat(33)));
});
