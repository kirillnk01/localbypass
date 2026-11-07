'use strict';
// На Linux файлы из AppImage доступны только для чтения и могут потерять право на выполнение.
// Копируем бинарник в папку данных программы и выставляем 0755.
const fs = require('node:fs');
const path = require('node:path');

/** Возвращает путь, по которому можно запускать бинарник. Если исходника нет, возвращает исходный путь. */
function stageBinary(src, destDir) {
  if (!fs.existsSync(src)) return src;
  fs.mkdirSync(destDir, { recursive: true });
  const dest = path.join(destDir, path.basename(src));
  const same = fs.existsSync(dest) && fs.statSync(dest).size === fs.statSync(src).size;
  if (!same) {
    fs.copyFileSync(src, dest);
  }
  fs.chmodSync(dest, 0o755);
  return dest;
}

module.exports = { stageBinary };
