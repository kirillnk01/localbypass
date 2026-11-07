'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const P = require('../src/core/portowner');

const procNet = `  sl  local_address rem_address   st tx_queue rx_queue tr tm->when retrnsmt   uid  timeout inode
   0: 0100007F:0438 00000000:0000 0A 00000000:00000000 00:00000000 00000000     0        0 12345 1 0000000000000000 100 0 0 10 0
   1: 0100007F:0440 0100007F:9C40 01 00000000:00000000 00:00000000 00000000  1000        0 22222 1 0000000000000000 100 0 0 10 0
`;

test('/proc/net/tcp: слушающий сокет на порту 1080 (0x0438) даёт inode', () => {
  assert.deepEqual(P.parseProcNetTcp(procNet, 1080), ['12345']);
  assert.deepEqual(P.parseProcNetTcp(procNet, 1088), []);
});

test('socket:[inode] разбирается', () => {
  assert.equal(P.socketInode('socket:[12345]'), '12345');
  assert.equal(P.socketInode('/dev/null'), null);
});

test('netstat: строка LISTENING на нужном порту даёт PID', () => {
  const out = `  TCP    127.0.0.1:1080         0.0.0.0:0              LISTENING       4321
  TCP    127.0.0.1:1443         0.0.0.0:0              LISTENING       999
  TCP    127.0.0.1:1080         127.0.0.1:50000        ESTABLISHED     4321`;
  assert.equal(P.parseNetstat(out, 1080), 4321);
  assert.equal(P.parseNetstat(out, 2000), null);
});

test('tasklist CSV: имя процесса', () => {
  assert.equal(P.parseTasklist('"ciadpi.exe","4321","Console","1","2,048 K"'), 'ciadpi.exe');
  assert.equal(P.parseTasklist('INFO: No tasks are running'), null);
});
