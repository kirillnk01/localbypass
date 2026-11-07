'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { stageBinary } = require('../src/core/binstage');

test('копирует бинарник и выставляет право на выполнение', { skip: process.platform === 'win32' }, () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'lb-bin-'));
  const src = path.join(dir, 'ciadpi');
  fs.writeFileSync(src, '#!/bin/sh\necho ok\n');
  fs.chmodSync(src, 0o644);
  const dest = stageBinary(src, path.join(dir, 'staged'));
  assert.ok(dest.startsWith(path.join(dir, 'staged')));
  assert.equal((fs.statSync(dest).mode & 0o777), 0o755);
});

test('нет исходника — возвращается исходный путь (ошибка будет понятной)', () => {
  assert.equal(stageBinary('/nonexistent/ciadpi', '/tmp/x'), '/nonexistent/ciadpi');
});
