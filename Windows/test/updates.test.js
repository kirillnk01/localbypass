'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { checkRelease, downloadRelease, listUrl } = require('../src/core/updates');
const { fromGitlab } = require('../src/core/releases');

const gh = (tag, prerelease = false) => ({
  tag_name: tag, prerelease, draft: false, body: 'notes', published_at: 'd', html_url: 'u',
  assets: [{ name: 'LocalBypass-Windows-Setup.exe', browser_download_url: `https://github.com/x/${tag}.exe`, size: 99 }],
});
const gl = (tag) => ({
  tag_name: tag, description: 'notes', released_at: 'd', _links: { self: 'u' },
  assets: { links: [{ name: 'LocalBypass-Windows-Setup.exe', direct_asset_url: `https://gitlab.com/x/${tag}.exe`, url: 'x' }] },
});
const json = (body, status = 200) => ({ ok: status === 200, status, json: async () => body });
const githubOk = (list) => async (url) => (url.includes('api.github.com') ? json(list) : json(null, 500));
const gitlabOk = (list) => async (url) => (url.includes('gitlab.com') ? json(list) : json(null, 500));

test('listUrl: GitLab-адрес кодирует путь проекта', () => {
  assert.match(listUrl({ type: 'gitlab', project: 'kirillnk/localbypass' }), /projects\/kirillnk%2Flocalbypass\/releases/);
});

test('GitLab доступен: берётся он', async () => {
  const r = await checkRelease({ beta: false, currentVersion: '1.0.0', platform: 'win32',
    fetchImpl: async () => json([gl('v9.9.9')]) });
  assert.equal(r.status, 'available');
  assert.equal(r.source, 'gitlab');
});


test('оба источника недоступны: понятная ошибка', async () => {
  const r = await checkRelease({ beta: false, currentVersion: '1.0.0', platform: 'win32',
    fetchImpl: async () => { throw new Error('ENOTFOUND'); } });
  assert.equal(r.status, 'error');
  assert.match(r.message, /Ни один источник не ответил/);
});

test('установлена последняя версия', async () => {
  const r = await checkRelease({ beta: false, currentVersion: '1.11.2', platform: 'win32', fetchImpl: async () => json([gl('v1.11.2')]) });
  assert.equal(r.status, 'latest');
});

test('GitLab: pre-release определяется по тегу с дефисом', () => {
  assert.equal(fromGitlab(gl('v1.2.0-beta.1')).prerelease, true);
  assert.equal(fromGitlab(gl('v1.2.0')).prerelease, false);
});

test('загрузка: при ошибке основного источника берётся файл из другого', async () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'lb-dl-'));
  const release = { tag: 'v1.11.2', assetName: 'LocalBypass-Windows-Setup.exe', assetUrl: 'https://github.com/x/fail.exe', source: 'github' };
  const body = Buffer.alloc(4096, 1);
  const fetchImpl = async (url) => {
    if (url.includes('github.com/x/fail')) return json(null, 500);
    if (url.includes('api.github.com')) return json([]);
    if (url.includes('gitlab.com/api')) return json([gl('v1.11.2')]);
    return { ok: true, status: 200, headers: { get: () => String(body.length) },
      body: (async function* () { yield body; })() };
  };
  const seen = [];
  const file = await downloadRelease({ release, dir, fetchImpl, onProgress: (p) => seen.push(p.percent) });
  assert.equal(fs.statSync(file).size, body.length);
  assert.ok(seen.includes(100));
});
