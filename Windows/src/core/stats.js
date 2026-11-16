'use strict';

function dayKey(ms) {
  const d = new Date(ms);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

/**
 * Сводка по сеансам за последние days дней.
 * sessions: [{ kind: 'aether'|'vanta', start, end }] (время в мс).
 */
function aggregate(sessions, days, now = Date.now()) {
  const aether = sessions.filter((s) => s.kind === 'aether');
  const vanta = sessions.filter((s) => s.kind === 'vanta');
  const totalSec = aether.reduce((a, s) => a + Math.max(0, (s.end - s.start) / 1000), 0);
  const perDay = [];
  for (let i = days - 1; i >= 0; i--) {
    const key = dayKey(now - i * 86400000);
    perDay.push({ date: key, count: aether.filter((s) => dayKey(s.start) === key).length });
  }
  return {
    aetherCount: aether.length,
    vantaCount: vanta.length,
    totalSec: Math.round(totalSec),
    avgSec: aether.length ? Math.round(totalSec / aether.length) : 0,
    perDay,
  };
}

/** CSV с разделителем «;». Трафик на десктопе не измеряется, поэтому колонок с байтами нет. */
function toCsv(sessions) {
  const head = 'вид;начало;конец;длительность_с';
  const rows = [...sessions]
    .sort((a, b) => a.start - b.start)
    .map((s) => `${s.kind};${new Date(s.start).toISOString()};${new Date(s.end).toISOString()};${Math.max(0, Math.round((s.end - s.start) / 1000))}`);
  return [head, ...rows].join('\n') + '\n';
}

module.exports = { aggregate, toCsv, dayKey };
