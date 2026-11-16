'use strict';
const { looksLikeVersion } = require('./version');

/** Файл установки под платформу: Windows — .exe или .msi, Linux — AppImage или .deb. APK здесь не ищем. */
function pickAsset(assets, platform) {
  const list = (assets || []).filter((a) => a && typeof a.name === 'string');
  const rules = platform === 'win32'
    ? [/\.exe$/i, /\.msi$/i]
    : platform === 'linux'
      ? [/\.AppImage$/i, /\.deb$/i]
      : [];
  for (const rule of rules) {
    const hit = list.find((a) => rule.test(a.name));
    if (hit) return hit;
  }
  return null;
}

/** Выбор релиза для канала: стабильный — не pre-release, бета — самый новый, включая pre-release. */
function pickRelease(list, beta, platform) {
  const releases = (list || []).filter((r) => r && !r.draft && pickAsset(r.assets, platform));
  if (beta) return releases[0] || null;
  return releases.find((r) => !r.prerelease) || null;
}

/** Ответ GitLab приводим к той же форме, что и GitHub, чтобы дальше работала одна логика. */
function fromGitlab(r) {
  const links = (r && r.assets && r.assets.links) || [];
  return {
    tag_name: r.tag_name,
    draft: false,
    prerelease: /-/.test(String(r.tag_name || '').replace(/^v/i, '')),
    body: r.description || '',
    published_at: r.released_at || null,
    html_url: (r._links && r._links.self) || null,
    assets: links.map((l) => ({ name: l.name, browser_download_url: l.direct_asset_url || l.url, size: 0 })),
  };
}

function parseRelease(r, platform) {
  const asset = pickAsset(r.assets, platform);
  if (!asset) return null;
  return {
    tag: r.tag_name || '',
    version: String(r.tag_name || '').replace(/^v/i, ''),
    prerelease: !!r.prerelease,
    publishedAt: r.published_at || r.created_at || null,
    notes: String(r.body || ''),
    htmlUrl: r.html_url || null,
    assetName: asset.name,
    assetUrl: asset.browser_download_url,
    assetSize: asset.size || 0,
    versionOk: looksLikeVersion(String(r.tag_name || '')),
  };
}

module.exports = { pickAsset, pickRelease, parseRelease, fromGitlab };
