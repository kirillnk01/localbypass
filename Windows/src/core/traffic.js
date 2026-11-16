'use strict';
/* Сетевой трафик за сеанс. Считается по счётчикам всех адаптеров без loopback.
   Важно: это трафик всего компьютера за время сеанса, а не только приложения (на ПК нет счётчиков по приложению). */
const fs = require('node:fs');
const { execFileSync } = require('node:child_process');

function linuxCounters() {
  const lines = fs.readFileSync('/proc/net/dev', 'utf8').split('\n').slice(2);
  let rx = 0, tx = 0;
  for (const line of lines) {
    const parts = line.trim().split(/[:\s]+/);
    if (!parts[0] || parts[0] === 'lo') continue;
    rx += Number(parts[1]) || 0;
    tx += Number(parts[9]) || 0;
  }
  return { rx, tx };
}

function windowsCounters() {
  const out = execFileSync('powershell', ['-NoProfile', '-Command',
    "Get-NetAdapterStatistics | ForEach-Object { '{0} {1}' -f $_.ReceivedBytes, $_.SentBytes }"],
  { timeout: 4000, encoding: 'utf8', windowsHide: true });
  let rx = 0, tx = 0;
  for (const line of out.split(/\r?\n/)) {
    const [a, b] = line.trim().split(/\s+/).map(Number);
    if (Number.isFinite(a) && Number.isFinite(b)) { rx += a; tx += b; }
  }
  return { rx, tx };
}

/** Текущие счётчики или null, если система не отдала данные. */
function counters() {
  try {
    return process.platform === 'win32' ? windowsCounters() : linuxCounters();
  } catch (e) {
    return null;
  }
}

/** Разница счётчиков: сколько передано за сеанс. */
function delta(from, to) {
  if (!from || !to) return { rx: 0, tx: 0 };
  return { rx: Math.max(0, to.rx - from.rx), tx: Math.max(0, to.tx - from.tx) };
}

module.exports = { counters, delta };
