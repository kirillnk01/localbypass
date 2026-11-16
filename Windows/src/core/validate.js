'use strict';

const FORBIDDEN = new Set(['-i', '-p', '-h', '-v', '--ip', '--port', '--help', '--version', '--daemon']);

function isIpv4(value) {
  const m = /^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/.exec(String(value).trim());
  return !!m && m.slice(1).every((p) => Number(p) <= 255);
}

function isPort(value) {
  const n = Number(value);
  return Number.isInteger(n) && n >= 1024 && n <= 65535;
}

function isHostname(value) {
  return /^[A-Za-z0-9.-]{3,253}$/.test(String(value).trim());
}

/**
 * Разбор пользовательских параметров ByeDPI.
 * Возвращает массив аргументов (пустой — если строка пуста) или null, если строка некорректна.
 */
function parseArgs(text) {
  const tokens = String(text || '').trim().split(/\s+/).filter(Boolean);
  if (tokens.length === 0) return [];
  const bad = tokens.some((t) => !t.startsWith('-') || FORBIDDEN.has(t) || t.startsWith('--ip') || t.startsWith('--port'));
  return bad ? null : tokens;
}

/** Имя для своей конфигурации: 1–32 символа, без табов и переводов строки. */
function isConfigName(value) {
  const n = String(value).trim();
  return n.length >= 1 && n.length <= 32 && !/[\t\n\r]/.test(n);
}

module.exports = { isIpv4, isPort, isHostname, parseArgs, isConfigName };
