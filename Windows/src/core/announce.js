'use strict';
// Объявление: текст из Google-документа (доступ «все, у кого есть ссылка» → читатель).
// Пусто или ошибка → объявления нет.
const DOC_ID = '1OrQoWEDtJKn8kzjxrVfH7_Hv_TjIN-dWZGRX1AXlaTU';
const EXPORT_URL = `https://docs.google.com/document/d/${DOC_ID}/export?format=txt`;
const MAX_LEN = 800;

/** Текст объявления или null. Пустой текст и слишком короткий мусор не показываем. */
function parseAnnouncement(text) {
  if (typeof text !== 'string') return null;
  const t = text.replace(/\r/g, '').trim();
  if (!t) return null;
  return t.length > MAX_LEN ? t.slice(0, MAX_LEN) + '…' : t;
}

/** Загрузка объявления. Любая ошибка → null. */
async function fetchAnnouncement(fetchImpl = fetch) {
  try {
    const r = await fetchImpl(EXPORT_URL, { redirect: 'follow', headers: { 'User-Agent': 'LocalBypass' } });
    if (!r.ok) return null;
    return parseAnnouncement(await r.text());
  } catch (_) {
    return null;
  }
}

const WHATS_NEW_ID = '14MFNqJIzh00csFN5F9tPuYMVXjlFbdIPY9GDwiyn2NE';
const WHATS_NEW_URL = `https://docs.google.com/document/d/${WHATS_NEW_ID}/export?format=txt`;
const WHATS_NEW_FALLBACK = 'Улучшения и исправления.';

/** Текст «Что нового» из документа. При ошибке — общая фраза. */
async function fetchWhatsNew(fetchImpl = fetch) {
  try {
    const r = await fetchImpl(WHATS_NEW_URL, { redirect: 'follow', headers: { 'User-Agent': 'LocalBypass' } });
    if (!r.ok) return WHATS_NEW_FALLBACK;
    const t = (await r.text()).trim();
    return t ? t.slice(0, 1200) : WHATS_NEW_FALLBACK;
  } catch (e) {
    return WHATS_NEW_FALLBACK;
  }
}

module.exports = { parseAnnouncement, fetchAnnouncement, fetchWhatsNew, EXPORT_URL, WHATS_NEW_FALLBACK };
