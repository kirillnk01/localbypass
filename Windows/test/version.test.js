'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { looksLikeVersion, isNewer } = require('../src/core/version');

test('looksLikeVersion', () => {
  assert.ok(looksLikeVersion('1.10.1'));
  assert.ok(looksLikeVersion('v2.0.0'));
  assert.ok(looksLikeVersion('1.9.0-beta.1'));
  assert.ok(!looksLikeVersion('релиз'));
  assert.ok(!looksLikeVersion(''));
});

test('isNewer: по числам', () => {
  assert.ok(isNewer('1.10.1', '1.9.0'));
  assert.ok(!isNewer('1.9.0', '1.10.1'));
  assert.ok(!isNewer('1.10.1', '1.10.1'));
  assert.ok(isNewer('2.0', '1.99.99'));
});

test('isNewer: релиз новее своей беты', () => {
  assert.ok(isNewer('1.10.1', '1.10.1-beta.2'));
  assert.ok(!isNewer('1.10.1-beta.2', '1.10.1'));
});
