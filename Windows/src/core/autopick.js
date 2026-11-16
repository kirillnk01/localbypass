'use strict';

// Список доменов для проверки (разбит по группам, как в Android)
const DOMAINS = {
  YOUTUBE: [
    "youtube.com", "youtu.be", "i.ytimg.com", "yt3.ggpht.com", 
    "googleapis.com", "youtubei.googleapis.com", "googlevideo.com"
  ],
  DISCORD: [
    "discord.com", "discord.gg", "discordapp.com", "discordcdn.com", "discord.media"
  ],
  CLOUDFLARE: [
    "cloudflare.com", "cloudflare.net", "cloudflare-ech.com"
  ],
  OTHER: [
    "instagram.com", "facebook.com", "x.com", "twitter.com", "snapchat.com", "linkedin.com"
  ]
};

const RUNS = 2; // Сколько раз проверять каждый домен
const CANARY_ATTEMPTS = 3; // Сколько раз долбить первый домен перед отсевом
const CHECK_CONCURRENCY = 10; // Сколько доменов проверять параллельно

/**
 * Логика автоподбора.
 * presets: [{ id, name, args }]
 * startOne(preset, port) -> { stop(): Promise } или null
 * probe(host, port, socksPort) -> миллисекунды или null
 */
async function autopick({
  presets,
  port,
  startOne,
  probe,
  groups = ['YOUTUBE', 'DISCORD', 'CLOUDFLARE', 'OTHER'],
  minOkPercent = 70,
  fullScan = false,
  onProgress = () => {},
  isCancelled = () => false,
  onSaveFavorite = () => {} // Коллбэк для сохранения в избранное
}) {
  // 1. Собираем список хостов на основе выбранных групп
  const hosts = [];
  for (const g of groups) {
    if (DOMAINS[g]) hosts.push(...DOMAINS[g]);
  }
  if (hosts.length === 0) {
    return { best: null, results: [], error: 'Выберите хотя бы одну группу доменов.' };
  }

  const totalChecks = hosts.length * RUNS;
  const results = [];
  let best = null;
  let bestScore = 0;
  let sinceImprove = 0;

  for (let i = 0; i < presets.length; i++) {
    if (isCancelled()) break;
    const p = presets[i];
    
    onProgress({ 
      index: i + 1, 
      total: presets.length, 
      title: p.name,
      best: best ? { title: best.name, score: bestScore } : null
    });

    // Запускаем прокси
    const handle = await startOne(p, port);
    if (!handle) {
      results.push({ id: p.id, title: p.name, score: 0, error: 'не запустилась' });
      continue;
    }

    let okCount = 0;
    try {
      // --- КАНАРЕЙКА ---
      let canaryOk = false;
      for (let attempt = 0; attempt < CANARY_ATTEMPTS; attempt++) {
        if (isCancelled()) break;
        const ms = await probe(hosts[0], 443, port);
        if (ms !== null) { canaryOk = true; break; }
      }

      if (canaryOk) {
        okCount = 1; // Первый прошел
        // --- ВОЛНЫ ---
        for (let h = 1; h < hosts.length; h += CHECK_CONCURRENCY) {
          if (isCancelled()) break;
          const chunk = hosts.slice(h, h + CHECK_CONCURRENCY);
          const promises = chunk.map(host => probe(host, 443, port));
          const res = await Promise.all(promises);
          
          for (const ms of res) {
            if (ms !== null) okCount++;
          }

          // Ранний отсев (если провалилось больше половины)
          const checkedSoFar = 1 + (h - 1) + chunk.length;
          if (checkedSoFar >= CHECK_CONCURRENCY * 2 && (okCount * 2 < checkedSoFar)) {
            break;
          }
        }
      }
    } finally {
      await handle.stop();
      await new Promise(r => setTimeout(r, 300)); // Даем порту освободиться
    }

    const percent = (okCount / totalChecks) * 100;
    results.push({ id: p.id, title: p.name, score: okCount, percent });

    if (okCount > bestScore) {
      bestScore = okCount;
      best = p;
      sinceImprove = 0;
    } else {
      sinceImprove++;
    }

    // Логика остановки (как в Android)
    if (!fullScan) {
      // Если нашли идеальный конфиг, дальше не ищем
      if (percent >= 90) break;
      // Если лучший конфиг уже проходит порог, и мы долго не находим лучше — стоп
      if (best && (bestScore / totalChecks) * 100 >= minOkPercent && sinceImprove >= 30) {
        break;
      }
    }
  }

  // Проверяем, прошел ли лучший конфиг порог
  const bestPercent = (bestScore / totalChecks) * 100;
  if (best && bestPercent >= minOkPercent) {
    onSaveFavorite(best.id); // Сохраняем в избранное
    return { 
      best, 
      results, 
      score: bestScore, 
      total: totalChecks, 
      percent: bestPercent,
      error: null 
    };
  } else {
    return { 
      best: null, 
      results, 
      error: best 
        ? `Лучший конфиг (${best.name}) прошел только ${bestScore} из ${totalChecks} (${bestPercent.toFixed(1)}%). Порог: ${minOkPercent}%.` 
        : 'Ни одна конфигурация не открыла сайты.' 
    };
  }
}

module.exports = { autopick, DOMAINS };