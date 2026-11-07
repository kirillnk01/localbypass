'use strict';
const crypto = require('node:crypto');

/** Случайный секрет MTProto-прокси: 32 hex-символа. */
function randomSecret() {
  return crypto.randomBytes(16).toString('hex');
}

/** Ссылка для Telegram. Префикс dd нужен для обычного (не FakeTLS) секрета. */
function tgLink(port, secret) {
  return `tg://proxy?server=127.0.0.1&port=${port}&secret=dd${secret}`;
}

module.exports = { randomSecret, tgLink };
