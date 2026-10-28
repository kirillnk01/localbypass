'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const P = require('../src/core/presets');

test('для Windows и Linux разные списки, общие конфигурации есть в обоих', () => {
  const win = P.listFor('win32').map((b) => b.id);
  const lin = P.listFor('linux').map((b) => b.id);
  assert.ok(win.includes('w1') && !win.includes('l1'));
  assert.ok(lin.includes('l1') && !lin.includes('w1'));
  assert.ok(win.includes('a1') && lin.includes('a1'));
});

test('id уникальны', () => {
  const ids = P.BUILTIN.map((b) => b.id);
  assert.equal(new Set(ids).size, ids.length);
});

test('по умолчанию своя конфигурация для системы', () => {
  assert.equal(P.defaultIdFor('win32'), 'w1');
  assert.equal(P.defaultIdFor('linux'), 'l1');
});

test('resolve: встроенная и своя конфигурация', () => {
  assert.equal(P.resolve('w2', [], 'win32').title, 'Windows: disorder и fake 7');
  const r = P.resolve('custom:Моя', [{ name: 'Моя', args: '-d1 -a1' }], 'linux');
  assert.equal(r.args, '-d1 -a1');
});

test('resolve: конфигурация другой системы заменяется по умолчанию', () => {
  assert.equal(P.resolve('w1', [], 'linux').id, 'l1');
  assert.equal(P.resolve('nope', [], 'win32').id, 'w1');
});

test('nextBuiltinId идёт по кругу внутри списка системы', () => {
  assert.equal(P.nextBuiltinId('w1', 'win32'), 'w2');
  assert.equal(P.nextBuiltinId('w3', 'win32'), 'a1');
  assert.equal(P.nextBuiltinId('a2', 'win32'), 'c1');
  assert.equal(P.nextBuiltinId('c7', 'win32'), 'w1');
});

test('tagsOf находит приёмы по флагам', () => {
  assert.deepEqual([...P.tagsOf('--split 1+s --disorder 3+s')].sort(), ['disorder', 'split']);
  assert.ok(P.tagsOf('--fake -1 --ttl 8').has('ttl'));
});
