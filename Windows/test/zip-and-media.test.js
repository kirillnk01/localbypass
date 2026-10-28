'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { execFileSync } = require('node:child_process');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { buildZip, readZipEntry, crc32 } = require('../src/core/zip');
const { toAndroidMedia, fromAndroidMedia } = require('../src/core/backup-media');

test('crc32 совпадает с эталоном', () => {
  assert.equal(crc32(Buffer.from('123456789')), 0xcbf43926);
});

test('ZIP: запись и чтение файла в обе стороны', () => {
  const zip = buildZip([{ name: 'backup.json', data: '{"a":1}' }, { name: 'img/w.jpg', data: Buffer.from([1, 2, 3]) }]);
  assert.equal(readZipEntry(zip, 'backup.json').toString('utf8'), '{"a":1}');
  assert.deepEqual([...readZipEntry(zip, 'img/w.jpg')], [1, 2, 3]);
  assert.equal(readZipEntry(zip, 'нет.txt'), null);
});

test('ZIP открывается системным unzip (проверка совместимости)', () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'lbzip-'));
  const file = path.join(dir, 'b.zip');
  fs.writeFileSync(file, buildZip([{ name: 'backup.json', data: '{"ok":true}' }]));
  try {
    const out = execFileSync('unzip', ['-p', file, 'backup.json']).toString('utf8');
    assert.equal(out, '{"ok":true}');
  } catch (e) {
    if (e.code === 'ENOENT') return; // unzip не установлен в этой среде
    throw e;
  }
});

test('Обои и фото-стикеры переживают круговой перенос (ПК → копия → ПК)', () => {
  const png = Buffer.from('fake-image-bytes').toString('base64');
  const extra = {
    wallpaper: `data:image/jpeg;base64,${png}`,
    elements: [
      { id: '1', kind: 'photo', x: 0.3, y: 0.4, size: 150, shape: 'circle', alpha: 0.6, src: `data:image/png;base64,${png}` },
      { id: '2', kind: 'text', x: 0.2, y: 0.1, size: 120, text: 'Привет', alpha: 1 },
    ],
  };
  const copy = { ...toAndroidMedia(extra) };
  const back = fromAndroidMedia(JSON.parse(JSON.stringify(copy)));
  assert.equal(back.wallpaper, extra.wallpaper);
  assert.equal(back.elements[0].src, extra.elements[0].src);
  assert.equal(back.elements[0].shape, 'circle');
  assert.equal(back.elements[0].alpha, 0.6);
  assert.equal(back.elements[1].text, 'Привет');
});
