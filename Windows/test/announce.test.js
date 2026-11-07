'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const A = require('../src/core/announce');

test('пустой текст — объявления нет', () => {
  assert.equal(A.parseAnnouncement(''), null);
  assert.equal(A.parseAnnouncement('   \n\r\n  '), null);
  assert.equal(A.parseAnnouncement(undefined), null);
});

test('текст обрезается и очищается', () => {
  assert.equal(A.parseAnnouncement('  Важно: обновление \r\n'), 'Важно: обновление');
  assert.equal(A.parseAnnouncement('x'.repeat(900)).length, 801);
});

test('ошибка сети — объявления нет', async () => {
  const r = await A.fetchAnnouncement(async () => { throw new Error('offline'); });
  assert.equal(r, null);
});

test('ответ не 200 — объявления нет', async () => {
  const r = await A.fetchAnnouncement(async () => ({ ok: false, status: 401, text: async () => 'login' }));
  assert.equal(r, null);
});

test('успешный ответ — текст документа', async () => {
  const r = await A.fetchAnnouncement(async () => ({ ok: true, status: 200, text: async () => 'Новое объявление\n' }));
  assert.equal(r, 'Новое объявление');
});
