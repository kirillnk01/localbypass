'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const S = require('../src/core/stats');

const H = 3600 * 1000;
const now = new Date(2026, 9, 22, 12, 0, 0).getTime();

test('aggregate: счётчики и время', () => {
  const sessions = [
    { kind: 'aether', start: now - H, end: now - H + 600 * 1000 },
    { kind: 'aether', start: now - 2 * H, end: now - 2 * H + 1200 * 1000 },
    { kind: 'vanta', start: now - 3 * H, end: now - 3 * H + 60 * 1000 },
  ];
  const a = S.aggregate(sessions, 7, now);
  assert.equal(a.aetherCount, 2);
  assert.equal(a.vantaCount, 1);
  assert.equal(a.totalSec, 1800);
  assert.equal(a.avgSec, 900);
  assert.equal(a.perDay.length, 7);
  assert.equal(a.perDay[6].count, 2);
});

test('aggregate: сеансы старше периода не учитываются в дневном графике', () => {
  const old = [{ kind: 'aether', start: now - 40 * 86400000, end: now - 40 * 86400000 + 1000 }];
  const a = S.aggregate(old, 30, now);
  assert.equal(a.perDay.reduce((s, d) => s + d.count, 0), 0);
  assert.equal(a.aetherCount, 1);
});

test('toCsv: заголовок и строки с разделителем «;»', () => {
  const csv = S.toCsv([{ kind: 'aether', start: 0, end: 90000 }]);
  const lines = csv.trim().split('\n');
  assert.equal(lines[0], 'вид;начало;конец;длительность_с');
  assert.equal(lines[1].split(';').length, 4);
  assert.equal(lines[1].split(';')[3], '90');
});
