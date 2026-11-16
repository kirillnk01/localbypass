'use strict';
const os = require('node:os');

/** Текст для поддержки. Секрет Vanta и ссылки туда не попадают. */
function buildDiagnostics({ version, platform, aether, vanta, preset, logLines, store }) {
  return [
    `LocalBypass ${version} (desktop)`,
    `Система: ${platform} ${os.release()} ${os.arch()}`,
    `Aether: ${aether.status}${aether.error ? ` (${aether.error})` : ''}`,
    `Конфигурация: ${preset.title}`,
    `Аргументы ByeDPI: ${preset.args}`,
    `Системный прокси: ${store.get('systemProxy') ? 'да' : 'нет'}`,
    `Vanta: ${vanta.status}${vanta.error ? ` (${vanta.error})` : ''}, порт ${store.get('vantaPort')}`,
    '--- последние строки журнала ---',
    ...logLines,
  ].join('\n');
}

module.exports = { buildDiagnostics };
