'use strict';
// Перед сборкой: завершаем запущенные процессы программы и удаляем dist.
// Если файлы заняты, Windows не даёт их удалить (ошибка «Access is denied»).
const fs = require('node:fs');
const path = require('node:path');
const { spawnSync } = require('node:child_process');

if (process.platform === 'win32') {
  for (const name of ['LocalBypass.exe', 'ciadpi.exe']) {
    spawnSync('taskkill', ['/F', '/IM', name, '/T'], { stdio: 'ignore' });
  }
}

const dist = path.join(__dirname, '..', 'dist');
try {
  fs.rmSync(dist, { recursive: true, force: true, maxRetries: 10, retryDelay: 500 });
  console.log('dist очищена');
} catch (e) {
  console.error('Не удалось удалить dist. Закройте LocalBypass (включая трей), проверьте в Диспетчере задач ciadpi.exe и повторите сборку.');
  console.error(e.message);
  process.exit(1);
}
