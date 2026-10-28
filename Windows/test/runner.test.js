'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const R = require('../src/core/runner');

test('одинаковое зерно — одинаковая игра', () => {
  const a = R.createGame(42), b = R.createGame(42);
  for (let i = 0; i < 300; i++) { R.step(a); R.step(b); }
  assert.equal(a.coins, b.coins);
  assert.equal(a.obstacles.length, b.obstacles.length);
  assert.equal(a.over, b.over);
});

test('полосы ограничены: нельзя уйти за края', () => {
  const s = R.createGame(1);
  R.moveLane(s, -1); R.moveLane(s, -1); R.moveLane(s, -1);
  assert.equal(s.lane, 0);
  R.moveLane(s, 1); R.moveLane(s, 1); R.moveLane(s, 1);
  assert.equal(s.lane, R.LANES - 1);
});

test('прыжок поднимает и возвращает на землю', () => {
  const s = R.createGame(1);
  R.jump(s);
  let peak = 0;
  for (let i = 0; i < 40; i++) { R.step(s); peak = Math.max(peak, s.y); }
  assert.ok(peak > 20 && peak < 60, `высота прыжка ${peak}`);
  assert.equal(s.y, 0);
});

test('поезд сбивает на своей полосе', () => {
  const s = R.createGame(1);
  s.obstacles.push({ lane: 1, z: 6, type: 'train' }); // за шаг сдвигается на 6 и попадает в зону
  s.nextSpawn = 9999;
  R.step(s);
  assert.equal(s.over, true);
});

test('барьер перепрыгивается', () => {
  const s = R.createGame(1);
  s.obstacles.push({ lane: 1, z: 6, type: 'barrier' });
  s.nextSpawn = 9999;
  R.jump(s);
  for (let i = 0; i < 60 && !s.over; i++) R.step(s);
  assert.equal(s.over, false);
});

test('монета на полосе подбирается и добавляет очки', () => {
  const s = R.createGame(1);
  s.pickups.push({ lane: 1, z: 6 });
  s.nextSpawn = 9999;
  R.step(s);
  assert.equal(s.coins, 1);
  assert.equal(R.score(s) >= 5, true);
});

test('после окончания игры состояние не меняется', () => {
  const s = R.createGame(1);
  s.over = true;
  const t = s.t;
  R.step(s);
  assert.equal(s.t, t);
});

test('всегда есть хотя бы одна свободная полоса', () => {
  for (let seed = 1; seed < 50; seed++) {
    const s = R.createGame(seed);
    s.nextSpawn = 0;
    s.obstacles = []; s.pickups = [];
    R.step(s);
    const lanes = new Set(s.obstacles.map((o) => o.lane));
    assert.ok(lanes.size < R.LANES, `seed ${seed}: все полосы заблокированы`);
  }
});

test('скорость растёт со временем и ограничена', () => {
  const s = R.createGame(1);
  s.t = 0;
  for (let i = 0; i < 2000; i++) R.step(s);
  assert.ok(s.speed > 6);
  assert.ok(s.speed <= 16);
});
