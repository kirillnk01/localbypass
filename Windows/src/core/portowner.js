'use strict';
// Кто слушает TCP-порт: процесс (PID и имя). Linux — через /proc, Windows — через netstat и tasklist.
const fs = require('node:fs');
const { execFile } = require('node:child_process');

/** Разбор /proc/net/tcp(6): ищем сокеты в состоянии LISTEN (0A) на нужном порту. Возвращает inode. */
function parseProcNetTcp(text, port) {
  const hexPort = port.toString(16).toUpperCase().padStart(4, '0');
  const inodes = [];
  for (const line of String(text).split('\n').slice(1)) {
    const cols = line.trim().split(/\s+/);
    if (cols.length < 10) continue;
    const local = cols[1];
    const state = cols[3];
    if (state !== '0A') continue;
    if (local.split(':')[1] !== hexPort) continue;
    inodes.push(cols[9]);
  }
  return inodes;
}

/** Из строки «socket:[12345]» достаём inode. */
function socketInode(link) {
  const m = /^socket:\[(\d+)\]$/.exec(link || '');
  return m ? m[1] : null;
}

function findLinuxOwner(port, fsImpl = fs) {
  const inodes = new Set();
  for (const f of ['/proc/net/tcp', '/proc/net/tcp6']) {
    try {
      for (const i of parseProcNetTcp(fsImpl.readFileSync(f, 'utf8'), port)) inodes.add(i);
    } catch (_) { /* файла нет */ }
  }
  if (inodes.size === 0) return null;
  let pids;
  try { pids = fsImpl.readdirSync('/proc').filter((d) => /^\d+$/.test(d)); } catch (_) { return null; }
  for (const pid of pids) {
    let fds;
    try { fds = fsImpl.readdirSync(`/proc/${pid}/fd`); } catch (_) { continue; }
    for (const fd of fds) {
      let link;
      try { link = fsImpl.readlinkSync(`/proc/${pid}/fd/${fd}`); } catch (_) { continue; }
      const inode = socketInode(link);
      if (inode && inodes.has(inode)) {
        let name = '';
        try { name = fsImpl.readFileSync(`/proc/${pid}/comm`, 'utf8').trim(); } catch (_) { name = '?'; }
        return { pid: Number(pid), name };
      }
    }
  }
  return null;
}

/** Windows: строка netstat с LISTENING на нужном порту → PID. */
function parseNetstat(text, port) {
  for (const line of String(text).split(/\r?\n/)) {
    if (!/LISTENING/i.test(line)) continue;
    const cols = line.trim().split(/\s+/);
    const local = cols[1] || '';
    if (!local.endsWith(`:${port}`)) continue;
    const pid = Number(cols[cols.length - 1]);
    if (pid > 0) return pid;
  }
  return null;
}

/** tasklist /FO CSV /NH: «"ciadpi.exe","1234",...» → имя. */
function parseTasklist(line) {
  const m = /^"([^"]+)"/.exec(String(line).trim());
  return m ? m[1] : null;
}

function execP(cmd, args) {
  return new Promise((resolve) => {
    execFile(cmd, args, { windowsHide: true, timeout: 5000 }, (err, stdout) => resolve(err ? '' : String(stdout)));
  });
}

/** Владелец порта: { pid, name } или null. */
async function portOwner(port) {
  if (process.platform === 'linux') return findLinuxOwner(port);
  if (process.platform === 'win32') {
    const pid = parseNetstat(await execP('netstat', ['-ano', '-p', 'tcp']), port);
    if (!pid) return null;
    const name = parseTasklist(await execP('tasklist', ['/FI', `PID eq ${pid}`, '/FO', 'CSV', '/NH'])) || '?';
    return { pid, name };
  }
  return null;
}

/** Завершение процесса. Возвращает true, если он завершён. */
async function killOwner(owner) {
  if (!owner || !owner.pid || owner.pid === process.pid) return false;
  if (process.platform === 'win32') {
    await execP('taskkill', ['/PID', String(owner.pid), '/F']);
  } else {
    try { process.kill(owner.pid, 'SIGTERM'); } catch (_) { return false; }
    await new Promise((r) => setTimeout(r, 1000));
    try { process.kill(owner.pid, 0); process.kill(owner.pid, 'SIGKILL'); } catch (_) { /* уже завершён */ }
  }
  await new Promise((r) => setTimeout(r, 300));
  return true;
}

module.exports = { parseProcNetTcp, socketInode, findLinuxOwner, parseNetstat, parseTasklist, portOwner, killOwner };
