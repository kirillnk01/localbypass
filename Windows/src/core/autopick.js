'use strict';
// Автоподбор рабочей конфигурации. Каждую конфигурацию запускаем на отдельном порту, проверяем сайт
// через SOCKS5 и останавливаем. Побеждает самая быстрая из тех, через которые сайт открылся.
// Запуск процесса и проверку сайта передаём снаружи — так логику можно тестировать без сети.

/**
 * presets: [{ id, name, args }]
 * startOne(preset, port) -> { stop(): Promise } или null, если процесс не поднялся
 * probe(host, targetPort, socksPort) -> миллисекунды или null
 * isCancelled() -> boolean, проверяется между конфигурациями
 */
async function autopick({ presets, testHost, port, startOne, probe, onProgress = () => {}, isCancelled = () => false }) {
  const results = [];
  for (let i = 0; i < presets.length; i++) {
    if (isCancelled()) break;
    const p = presets[i];
    onProgress({ index: i + 1, total: presets.length, id: p.id, title: p.name });
    const handle = await startOne(p, port);
    if (!handle) {
      results.push({ id: p.id, title: p.name, ms: null, error: 'не запустилась' });
      continue;
    }
    let ms = null;
    try {
      ms = await probe(testHost, 443, port);
    } finally {
      await handle.stop();
    }
    results.push({ id: p.id, title: p.name, ms, error: ms === null ? 'сайт не открылся' : null });
  }
  const working = results.filter((r) => r.ms !== null).sort((a, b) => a.ms - b.ms);
  return { best: working[0] || null, results, cancelled: isCancelled() };
}

module.exports = { autopick };
