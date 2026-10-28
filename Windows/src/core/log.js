'use strict';
const fs = require('node:fs');
const path = require('node:path');

const MAX_BYTES = 300 * 1024;
const MAX_MEMORY = 500;

/** Журнал: строки в памяти для интерфейса и файл с ротацией. */
class Log {
  constructor(file) {
    this.file = file;
    this.memory = [];
  }

  write(level, tag, msg) {
    const time = new Date().toTimeString().slice(0, 8);
    const line = `${time} ${level}/${tag}: ${msg}`;
    this.memory.push(line);
    if (this.memory.length > MAX_MEMORY) this.memory.shift();
    try {
      fs.mkdirSync(path.dirname(this.file), { recursive: true });
      if (fs.existsSync(this.file) && fs.statSync(this.file).size > MAX_BYTES) {
        fs.renameSync(this.file, `${this.file}.1`);
      }
      fs.appendFileSync(this.file, line + '\n', 'utf8');
    } catch (_) {
      // Журнал не должен ломать работу программы
    }
    return line;
  }

  info(tag, msg) { return this.write('I', tag, msg); }
  error(tag, msg) { return this.write('E', tag, msg); }

  lines(max = 400) {
    return this.memory.slice(-max);
  }

  clear() {
    this.memory = [];
    try { fs.unlinkSync(this.file); } catch (_) { /* файла нет */ }
  }
}

module.exports = { Log };
