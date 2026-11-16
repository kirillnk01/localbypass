/* Проверка интерфейса ПК без Electron: загрузка страницы в jsdom, переходы по вкладкам, перевод на английский.
   Запуск: в папке tools выполнить: npm i jsdom@24 && node smoke-renderer.js */
const { JSDOM, VirtualConsole } = require('jsdom');
const fs = require('fs');
const path = require('path');
const dir = require('path').join(__dirname, '..', 'src', 'renderer');
let html = fs.readFileSync(path.join(dir, 'index.html'), 'utf8');
html = html.replace(/<script src="([^"]+)"><\/script>/g, (m, src) => '<script>' + fs.readFileSync(path.join(dir, src), 'utf8') + '</script>');
const errors = [];
const vc = new VirtualConsole();
vc.on('jsdomError', (e) => errors.push('jsdom: ' + (e.message || e)));
vc.on('error', (e) => errors.push('console.error: ' + e));
let DEFAULTS = {};
try { DEFAULTS = require(require('path').join(__dirname, '..', 'src', 'core', 'store.js')).DEFAULTS || {}; } catch (e) { errors.push('не загрузились настройки: ' + e.message); }
const snap = {
  version: '1.11.2', platform: 'win32',
  aether: { status: 'OFF', since: null, error: null }, vanta: { status: 'OFF', since: null, error: null },
  autoOffAt: null, settings: { ...DEFAULTS }, builtins: [{ id: 'b1', name: 'Split and disorder', description: 'Classic', args: '-d1' }],
  tags: [], preset: { id: 'b1', name: 'Split and disorder', args: '-d1' }, binFound: false, tgwsFound: false,
  update: null, maxCustom: 10, python: { status: 'ready', message: 'ok' }, announcement: '',
};
const replies = {
  'state:get': snap, 'today:get': { count: 2, last: Date.now(), totalSec: 3600 },
  'whatsnew:get': 'test', 'lang:set': null, 'stats:get': { aetherCount: 0, vantaCount: 0, totalSec: 0, avgSec: 0, perDay: [], usage: {} },
  'history:get': [], 'logs:get': [], 'diag:get': 'diag', 'configs:get': [],
};
const dom = new JSDOM(html, {
  url: 'http://localhost/', runScripts: 'dangerously', pretendToBeVisual: true, virtualConsole: vc,
  beforeParse(window) {
    window.localStorage.clear();
    const base = { call: (ch) => { window.__calls = (window.__calls || []).concat([ch]); return Promise.resolve(replies[ch] !== undefined ? replies[ch] : null); } };
    window.lb = new Proxy(base, { get: (t, k) => (k in t ? t[k] : () => {}) });
    window.addEventListener('unhandledrejection', (e) => errors.push('promise: ' + (e.reason && e.reason.message ? e.reason.message : e.reason)));
    window.requestAnimationFrame = (cb) => setTimeout(() => cb(Date.now()), 16);
    window.cancelAnimationFrame = (id) => clearTimeout(id);
    window.HTMLCanvasElement.prototype.getContext = () => new Proxy({}, { get: (t, k) => (typeof k === 'string' && k.startsWith('create') ? () => ({ addColorStop() {} }) : () => {}), set: () => true });
    Object.defineProperty(window.navigator, 'clipboard', { value: { writeText: async () => {}, readText: async () => '' }, configurable: true });
    window.matchMedia = (q) => ({ matches: false, media: q, addEventListener() {}, removeEventListener() {}, addListener() {}, removeListener() {} });
    window.alert = () => {}; window.confirm = () => true; window.prompt = () => null;
  },
});
process.on('uncaughtException', (e) => { errors.push('uncaught: ' + e.message); });
dom.window.addEventListener('error', (e) => errors.push('window.error: ' + (e.error && e.error.stack ? e.error.stack.split('\n').slice(0,2).join(' | ') : e.message)));
setTimeout(async () => {
  const d = dom.window.document;
  console.log('страница загружена, элементов:', d.querySelectorAll('*').length);
  const tabs = [...d.querySelectorAll('nav button, nav a, .nav button, [data-nav], [data-page]')];
  console.log('render():', dom.window.eval("try { render(); 'ok' } catch (e) { 'ОШИБКА: ' + (e.stack || e).toString().split('\\n').slice(0,4).join(' | ') }"));
  console.log('вкладок найдено:', tabs.length, 'вызовов моста:', (dom.window.__calls||[]).length, (dom.window.__calls||[]).slice(0,5).join(','), 'main длина:', (d.getElementById('main')||{innerHTML:''}).innerHTML.length, 'скриптов:', d.querySelectorAll('script').length);
  for (const t of tabs.slice(0, 8)) { try { t.click(); } catch (e) { errors.push('клик: ' + e.message); } await new Promise((r) => setTimeout(r, 250)); }
  const cyr = () => { const w = d.createTreeWalker(d.body, dom.window.NodeFilter.SHOW_TEXT); let out = []; while (w.nextNode()) { const t = w.currentNode.nodeValue.trim(); if (t && /[А-Яа-яЁё]/.test(t) && !w.currentNode.parentElement.closest('script,style')) out.push(t); } return [...new Set(out)]; };
  dom.window.localStorage.setItem('lbLang', 'en');
  dom.window.applyLang && dom.window.applyLang();
  await new Promise((r) => setTimeout(r, 200));
  for (const t of [...d.querySelectorAll('#nav button, #nav a, nav button')]) {
    t.click(); await new Promise((r) => setTimeout(r, 300));
    const l = cyr();
    console.log('вкладка', (t.textContent||'').trim().slice(0,12), '— русских фраз:', l.length, l.slice(0,5).map((x)=>x.slice(0,50)).join(' | '));
  }
  try { dom.window.openPersonalize(); await new Promise((r) => setTimeout(r, 200)); console.log('персонализация открылась, русских фраз:', cyr().length, cyr().slice(0,5).map((x)=>x.slice(0,40)).join(' | ')); } catch (e) { errors.push('персонализация: ' + e.message); }
  const left = cyr();
  console.log('на английском осталось русских фраз:', left.length);
  left.slice(0, 40).forEach((t) => console.log('   •', t.slice(0, 110)));
  for (const b of [...d.querySelectorAll('button')].slice(0, 60)) {
    try { b.click(); } catch (e) { errors.push('кнопка: ' + e.message); }
    await new Promise((r) => setTimeout(r, 30));
  }
  console.log('ошибок:', errors.length);
  errors.slice(0, 15).forEach((e) => console.log(' -', e.slice(0, 260)));
  process.exit(0);
}, 1500);
