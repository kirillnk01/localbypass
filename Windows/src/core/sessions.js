'use strict';
const fs = require('node:fs');
const path = require('node:path');

/** История сеансов в файле .jsonl: по одной записи на строку. */
class Sessions {
  constructor(file) {
    this.file = file;
  }

  append(session) {
    fs.mkdirSync(path.dirname(this.file), { recursive: true });
    fs.appendFileSync(this.file, JSON.stringify(session) + '\n', 'utf8');
  }

  all() {
    try {
      return fs.readFileSync(this.file, 'utf8')
        .split('\n')
        .filter(Boolean)
        .map((line) => {
          try { return JSON.parse(line); } catch (_) { return null; }
        })
        .filter((s) => s && typeof s.start === 'number' && typeof s.end === 'number' && s.kind);
    } catch (_) {
      return [];
    }
  }

  clear() {
    try { fs.unlinkSync(this.file); } catch (_) { /* файла нет */ }
  }
}

module.exports = { Sessions };
