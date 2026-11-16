'use strict';

/** Номер версии вида 1.2.3 или 1.2.3-beta.1 (допускается префикс v). */
function looksLikeVersion(v) {
  return /^\d+(\.\d+)*(-[0-9A-Za-z.]+)?$/.test(String(v).replace(/^v/i, ''));
}

function split(v) {
  const clean = String(v).replace(/^v/i, '').trim();
  const i = clean.indexOf('-');
  return i < 0 ? [clean, null] : [clean.slice(0, i), clean.slice(i + 1)];
}

/** remote новее local? Релиз новее своей беты. */
function isNewer(remote, local) {
  const [rBase, rPre] = split(remote);
  const [lBase, lPre] = split(local);
  const r = rBase.split('.').map((x) => parseInt(x, 10) || 0);
  const l = lBase.split('.').map((x) => parseInt(x, 10) || 0);
  for (let i = 0; i < Math.max(r.length, l.length); i++) {
    const a = r[i] || 0;
    const b = l[i] || 0;
    if (a !== b) return a > b;
  }
  return rPre === null && lPre !== null;
}

module.exports = { looksLikeVersion, isNewer };
