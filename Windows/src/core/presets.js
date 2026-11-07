'use strict';
// Конфигурации ByeDPI для ПК. Взяты из README ByeDPI: рекомендации для Windows и Linux и примеры с --auto.
// Стратегии Android (proxytest_strategies.list) на ПК не используются.

const BUILTIN = [
  // Рекомендации из README ByeDPI для Windows
  { id: 'w1', platforms: ['win32'], name: 'Windows: split и disorder',
    description: 'Рекомендация ByeDPI для Windows. Попробуйте первой.',
    args: '--split 1+s --disorder 3+s' },
  { id: 'w2', platforms: ['win32'], name: 'Windows: disorder и fake 7',
    description: 'Рекомендация ByeDPI для Windows: фейковый пакет перезаписывается при повторной отправке.',
    args: '--disorder 1 --fake 7' },
  { id: 'w3', platforms: ['win32'], name: 'Windows: disorder и fake -1',
    description: 'Рекомендация ByeDPI для Windows. Может потребовать запуска от имени администратора.',
    args: '--disorder 1 --fake -1' },
  // Рекомендации из README ByeDPI для Linux
  { id: 'l1', platforms: ['linux'], name: 'Linux: disorder',
    description: 'Рекомендация ByeDPI для Linux. Попробуйте первой.',
    args: '--disorder 1' },
  { id: 'l2', platforms: ['linux'], name: 'Linux: fake и md5sig',
    description: 'Рекомендация ByeDPI для Linux. md5sig работает не во всех сборках.',
    args: '--fake -1 --md5sig' },
  // Примеры из начала README ByeDPI
  { id: 'a1', platforms: ['win32', 'linux'], name: 'Авто: disorder при блокировке',
    description: 'Пример из README ByeDPI: приём включается, только если обнаружена блокировка.',
    args: '--disorder 1 --auto=torst --tlsrec 1+s' },
  { id: 'a2', platforms: ['win32', 'linux'], name: 'Авто: fake с TTL 8',
    description: 'Пример из README ByeDPI: подделка пакета с малым TTL.',
    args: '--fake -1 --ttl 8' },
  // Примеры из README ByeDPI (раздел с описанием приёмов)
  { id: 'c1', platforms: ['win32', 'linux'], name: 'OOB и disorder',
    description: 'Пример из README: часть пакета уходит как OOB, остальное не по порядку.',
    args: '--disoob 3 --disorder 7' },
  { id: 'c2', platforms: ['win32', 'linux'], name: 'Разбиение в позициях 7 и 23',
    description: 'Пример из README: разбиение в двух позициях, вторая часть отправляется первой.',
    args: '--split 7 --disorder 23' },
  { id: 'c3', platforms: ['win32', 'linux'], name: 'Fake на 7 байте',
    description: 'Пример из README: поддельный пакет перед первым куском запроса.',
    args: '--fake 7' },
  { id: 'c4', platforms: ['win32', 'linux'], name: 'TLS-записи с авто-режимом',
    description: 'Пример из README: разбиение TLS-записей включается при обнаружении блокировки.',
    args: '--tlsrec 3+s --auto=torst --timeout 3' },
  { id: 'c5', platforms: ['win32', 'linux'], name: 'Fake с TTL 10, авто по SSL',
    description: 'Пример из README: подделка с TTL и переключение по ошибке SSL.',
    args: '--fake -1 --ttl 10 --auto=ssl_err' },
  { id: 'c6', platforms: ['win32', 'linux'], name: 'OOB в SNI',
    description: 'Пример из README: внеполосный байт ставится внутрь имени сервера (SNI).',
    args: '--oob 3+s' },
  { id: 'c7', platforms: ['win32', 'linux'], name: 'Disorder для HTTP и TLS',
    description: 'Пример из README: применяется к HTTP и TLS, без авто-режима.',
    args: '--proto=http,tls --disorder 3 --auto=none' },
];

const CUSTOM_PREFIX = 'custom:';
const MAX_CUSTOM = 10;
const TAGS = ['split', 'disorder', 'oob', 'fake', 'ttl', 'tlsrec'];

/** Какие приёмы используются в строке параметров. */
function tagsOf(args) {
  const tags = new Set();
  for (const t of String(args).split(/\s+/)) {
    if (t === '--split' || t.startsWith('-s')) tags.add('split');
    else if (t === '--disorder' || t.startsWith('-d')) tags.add('disorder');
    else if (t.startsWith('-o')) tags.add('oob');
    else if (t === '--fake' || t.startsWith('-f')) tags.add('fake');
    else if (t === '--ttl' || t.startsWith('-t')) tags.add('ttl');
    else if (t.startsWith('-r')) tags.add('tlsrec');
  }
  return tags;
}

/** Итог выбора: идентификатор, название и аргументы для ByeDPI. */
function listFor(platform = process.platform) {
  return BUILTIN.filter((b) => b.platforms.includes(platform));
}

/** Первая конфигурация, которую стоит пробовать на этой системе. */
function defaultIdFor(platform = process.platform) {
  return platform === 'win32' ? 'w1' : 'l1';
}

function resolve(id, customs = [], platform = process.platform) {
  if (String(id).startsWith(CUSTOM_PREFIX)) {
    const name = String(id).slice(CUSTOM_PREFIX.length);
    const found = customs.find((c) => c.name === name);
    if (found) return { id, title: found.name, args: found.args };
  }
  const list = listFor(platform);
  const b = list.find((x) => x.id === id) || list.find((x) => x.id === defaultIdFor(platform));
  return { id: b.id, title: b.name, args: b.args };
}

function nextBuiltinId(current, platform = process.platform) {
  const list = listFor(platform);
  const i = list.findIndex((x) => x.id === current);
  return list[(i + 1 + list.length) % list.length].id;
}

module.exports = { BUILTIN, CUSTOM_PREFIX, MAX_CUSTOM, TAGS, tagsOf, resolve, nextBuiltinId, listFor, defaultIdFor };
