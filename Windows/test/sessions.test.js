'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { Sessions } = require('../src/core/sessions');

test('запись и чтение сеансов, битые строки пропускаются', () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'lb-s-'));
  const file = path.join(dir, 'sessions.jsonl');
  const s = new Sessions(file);
  s.append({ kind: 'aether', start: 1000, end: 5000 });
  fs.appendFileSync(file, 'не json\n');
  s.append({ kind: 'vanta', start: 2000, end: 3000 });
  const all = s.all();
  assert.equal(all.length, 2);
  assert.equal(all[0].kind, 'aether');
  s.clear();
  assert.equal(s.all().length, 0);
});
