'use strict';
// Обновления: только GitLab.
const fs = require('node:fs');
const path = require('node:path');
const { pickRelease, parseRelease, fromGitlab } = require('./releases');
const { isNewer, looksLikeVersion } = require('./version');

/** Список источников: один — GitLab. */
const SOURCES = [
  { type: 'gitlab', project: 'kirillnk/localbypass' },
];

function listUrl(src) {
  if (src.type === 'github') return `https://api.github.com/repos/${src.repo}/releases?per_page=30`;
  return `https://gitlab.com/api/v4/projects/${encodeURIComponent(src.project)}/releases?per_page=20`;
}

async function fetchReleases(src, fetchImpl) {
  const r = await fetchImpl(listUrl(src), {
    headers: { Accept: 'application/json', 'User-Agent': 'LocalBypass' },
  });
  if (r.status === 403 && src.type === 'github') throw new Error('лимит запросов GitHub');
  if (!r.ok) throw new Error(`${src.type} ответил ${r.status}`);
  const json = await r.json();
  if (!Array.isArray(json)) throw new Error(`${src.type}: неожиданный ответ`);
  return src.type === 'gitlab' ? json.map(fromGitlab) : json;
}

/**
 * Проверка обновления. Перебирает источники по порядку, первый ответивший решает.
 * Возвращает { status: 'available'|'latest'|'none'|'error', release?, source?, message }.
 */
async function checkRelease({ sources = SOURCES, beta, currentVersion, platform, fetchImpl = fetch }) {
  const errors = [];
  for (const src of sources) {
    let list;
    try {
      list = await fetchReleases(src, fetchImpl);
    } catch (e) {
      errors.push(`${src.type}: ${e.message}`);
      continue;
    }
    const picked = pickRelease(list, beta, platform);
    if (!picked) {
      return { status: 'none', source: src.type, message: `На ${src.type} нет релиза с установщиком для этой системы. Установлена ${currentVersion}.` };
    }
    const release = { ...parseRelease(picked, platform), source: src.type };
    if (!release.versionOk || !looksLikeVersion(release.version)) {
      return { status: 'error', source: src.type, message: `Тег релиза «${release.tag}» не похож на номер версии. Назовите тег vX.Y.Z.` };
    }
    if (!isNewer(release.version, currentVersion)) {
      return { status: 'latest', release, source: src.type, message: `Установлена последняя версия (${currentVersion}). На ${src.type}: ${release.tag}.` };
    }
    return { status: 'available', release, source: src.type, message: `Доступна версия ${release.version} (${src.type}).` };
  }
  return { status: 'error', message: `Ни один источник не ответил: ${errors.join('; ')}` };
}

/** Потоковая загрузка с прогрессом. onProgress({ received, total, percent }). */
async function streamDownload(url, dest, onProgress, fetchImpl) {
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  const r = await fetchImpl(url, { redirect: 'follow', headers: { 'User-Agent': 'LocalBypass' } });
  if (!r.ok) throw new Error(`скачивание не удалось: ${r.status}`);
  const total = Number(r.headers.get('content-length') || 0);
  const fh = await fs.promises.open(dest, 'w');
  let received = 0;
  try {
    for await (const chunk of r.body) {
      await fh.write(chunk);
      received += chunk.length;
      if (onProgress) onProgress({ received, total, percent: total ? Math.round(received / total * 100) : -1 });
    }
  } finally {
    await fh.close();
  }
  if (received < 1024) throw new Error('файл слишком маленький, похоже на ошибку');
  return dest;
}

/** Ищет тот же файл (то же имя) в другом источнике по тегу. */
async function findAlternate(release, sources, fetchImpl) {
  for (const src of sources) {
    if (src.type === release.source) continue;
    try {
      const list = await fetchReleases(src, fetchImpl);
      const hit = list.find((r) => r.tag_name === release.tag);
      const asset = hit && (hit.assets || []).find((a) => a.name === release.assetName);
      if (asset) return asset.browser_download_url;
    } catch (_) { /* пробуем следующий */ }
  }
  return null;
}

/** Загрузка файла релиза: сначала его источник, при ошибке — другой источник с тем же файлом. */
async function downloadRelease({ release, dir, sources = SOURCES, onProgress, fetchImpl = fetch }) {
  const dest = path.join(dir, path.basename(release.assetName));
  try {
    return await streamDownload(release.assetUrl, dest, onProgress, fetchImpl);
  } catch (primaryError) {
    const alt = await findAlternate(release, sources, fetchImpl);
    if (!alt) throw new Error(`${primaryError.message}; запасной источник недоступен`);
    return await streamDownload(alt, dest, onProgress, fetchImpl);
  }
}

module.exports = { SOURCES, checkRelease, downloadRelease, streamDownload, listUrl };
