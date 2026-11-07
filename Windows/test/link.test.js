'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const L = require('../src/core/link');

test('секрет: 32 hex-символа и уникальность', () => {
  const a = L.randomSecret();
  const b = L.randomSecret();
  assert.match(a, /^[0-9a-f]{32}$/);
  assert.notEqual(a, b);
});

test('ссылка tg://proxy с префиксом dd', () => {
  assert.equal(L.tgLink(1443, 'abc'), 'tg://proxy?server=127.0.0.1&port=1443&secret=ddabc');
});
