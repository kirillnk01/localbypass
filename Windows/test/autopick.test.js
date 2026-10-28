'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { autopick } = require('../src/core/autopick');

const presets = [
  { id: 'a', name: 'A', args: '--a' },
  { id: 'b', name: 'B', args: '--b' },
  { id: 'c', name: 'C', args: '--c' },
];

function fakeStart(failIds = []) {
  const stopped = [];
  const fn = async (p) => {
    if (failIds.includes(p.id)) return null;
    return { stop: async () => { stopped.push(p.id); } };
  };
  fn.stopped = stopped;
  return fn;
}

test('выбирает быстрейшую из рабочих', async () => {
  const speed = { a: null, b: 900, c: 300 };
  let call = 0;
  const probe = async () => speed[['a', 'b', 'c'][call++]];
  const startOne = fakeStart();
  const r = await autopick({ presets, testHost: 'x', port: 1100, startOne, probe });
  assert.equal(r.best.id, 'c');
  assert.equal(r.best.ms, 300);
  assert.equal(startOne.stopped.length, 3, 'каждая конфигурация остановлена');
});

test('ни одна не сработала — best = null, все остановлены', async () => {
  const startOne = fakeStart();
  const r = await autopick({ presets, testHost: 'x', port: 1100, startOne, probe: async () => null });
  assert.equal(r.best, null);
  assert.equal(r.results.every((x) => x.ms === null), true);
  assert.equal(startOne.stopped.length, 3);
});

test('конфигурация, которая не запустилась, пропускается', async () => {
  const r = await autopick({ presets, testHost: 'x', port: 1100, startOne: fakeStart(['b']), probe: async () => 500 });
  const b = r.results.find((x) => x.id === 'b');
  assert.equal(b.error, 'не запустилась');
  assert.equal(r.best.ms, 500);
});

test('отмена останавливает подбор между конфигурациями', async () => {
  let n = 0;
  const r = await autopick({
    presets, testHost: 'x', port: 1100, startOne: fakeStart(), probe: async () => null,
    isCancelled: () => n++ >= 1,
  });
  assert.equal(r.results.length, 1);
  assert.equal(r.cancelled, true);
});

test('прогресс сообщается по каждой конфигурации', async () => {
  const seen = [];
  await autopick({ presets, testHost: 'x', port: 1100, startOne: fakeStart(), probe: async () => null,
    onProgress: (p) => seen.push(`${p.index}/${p.total}`) });
  assert.deepEqual(seen, ['1/3', '2/3', '3/3']);
});
