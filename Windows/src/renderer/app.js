'use strict';
/* LocalBypass для ПК: интерфейс повторяет Android-приложение. Весь пользовательский текст проходит через esc(). */

const $ = (sel) => document.querySelector(sel);
// Присваивание свойствам элемента, которого нет на текущем экране, просто ничего не делает
const safe = (sel) => $(sel) || new Proxy({}, { set: () => true });
const call = (ch, payload) => window.lb.call(ch, payload);
const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

// Палитры — те же значения, что в Android (Theme.kt)
const PALETTES = {
  lavender: { name: 'Лаванда', primary: '#5B2BB8', primaryContainer: '#C9ABFF', secondary: '#FF8C8C', tertiary: '#FFB3C7', background: '#E9DEFF', surface: '#F7F1FF', surfaceVariant: '#D8C6FF', onSurface: '#2A0A4A', darkPrimary: '#CDB4FF' },
  coral: { name: 'Коралл', primary: '#C7364C', primaryContainer: '#FFB3B3', secondary: '#8E4FE0', tertiary: '#FFD0D0', background: '#FFE6E4', surface: '#FFF5F4', surfaceVariant: '#FFD0CC', onSurface: '#3A0A10', darkPrimary: '#FFB0AB' },
  mint: { name: 'Мята', primary: '#0F7A62', primaryContainer: '#A8F0DA', secondary: '#3F7CE0', tertiary: '#BDF5E4', background: '#E1F8F0', surface: '#F4FCF9', surfaceVariant: '#C6EFE0', onSurface: '#062A22', darkPrimary: '#8FE8CB' },
  ocean: { name: 'Океан', primary: '#1F5FC9', primaryContainer: '#B8D5FF', secondary: '#00A3B5', tertiary: '#C6E2FF', background: '#E0ECFF', surface: '#F5F9FF', surfaceVariant: '#C4D9FF', onSurface: '#0A1F3A', darkPrimary: '#A7C8FF' },
  sunset: { name: 'Закат', primary: '#B3461E', primaryContainer: '#FFCFA8', secondary: '#E0609A', tertiary: '#FFE0C2', background: '#FFEBD9', surface: '#FFF7F0', surfaceVariant: '#FFD9B8', onSurface: '#3A1A08', darkPrimary: '#FFC08C' },
  rose: { name: 'Роза', primary: '#B3265A', primaryContainer: '#FFD9E2', secondary: '#7D5260', tertiary: '#EFB8C8', background: '#FFF0F4', surface: '#FFF8FA', surfaceVariant: '#F2D5DE', onSurface: '#3B0A1C', darkPrimary: '#FFB1C8' },
  forest: { name: 'Лес', primary: '#3B6B35', primaryContainer: '#C2EDB4', secondary: '#52634F', tertiary: '#A8D6A0', background: '#EEF8EA', surface: '#F7FCF4', surfaceVariant: '#D5E8CF', onSurface: '#0E2A0A', darkPrimary: '#A6D894' },
  sand: { name: 'Песок', primary: '#7A5C1E', primaryContainer: '#FFDDB0', secondary: '#6B5E47', tertiary: '#D9C4A0', background: '#FFF6E8', surface: '#FFFBF4', surfaceVariant: '#EEDCC0', onSurface: '#2E1F05', darkPrimary: '#EBC587' },
  aurora: { name: 'Аврора', primary: '#00897B', primaryContainer: '#A7F3E6', secondary: '#5C6BC0', tertiary: '#B39DDB', background: '#E8F6F4', surface: '#F5FCFB', surfaceVariant: '#C9EBE6', onSurface: '#00302A', darkPrimary: '#7FE3D2' },
  graphite: { name: 'Графит', primary: '#4A4F5C', primaryContainer: '#D9DEEA', secondary: '#5E6472', tertiary: '#B9C0CF', background: '#EDEFF4', surface: '#F8F9FC', surfaceVariant: '#D3D8E3', onSurface: '#171A22', darkPrimary: '#C3CAD9' },
  midnight: { name: 'Полночь', primary: '#9C8CFF', primaryContainer: '#33255E', secondary: '#00E5FF', tertiary: '#FF4FD8', background: '#120C24', surface: '#241A45', surfaceVariant: '#33255E', onSurface: '#EDE6FF', darkPrimary: '#9C8CFF' },
};
const SHAPES = {
  cookie: () => wave(9, 0.12), flower: () => wave(6, 0.22), circle: () => wave(1, 0), squircle: () => superEllipse(4),
};
function wave(petals, amp, steps = 180) {
  let d = '';
  for (let i = 0; i <= steps; i++) {
    const t = i / steps * Math.PI * 2;
    const r = 1 - amp * (0.5 + 0.5 * Math.cos(petals * t));
    d += (i ? 'L' : 'M') + (100 + 100 * r * Math.cos(t)).toFixed(2) + ' ' + (100 + 100 * r * Math.sin(t)).toFixed(2);
  }
  return d + 'Z';
}
function superEllipse(p, steps = 200) {
  let d = '';
  for (let i = 0; i <= steps; i++) {
    const t = i / steps * Math.PI * 2;
    const c = Math.cos(t), s = Math.sin(t);
    d += (i ? 'L' : 'M') + (100 + 100 * Math.sign(c) * Math.abs(c) ** (2 / p)).toFixed(2) + ' ' + (100 + 100 * Math.sign(s) * Math.abs(s) ** (2 / p)).toFixed(2);
  }
  return d + 'Z';
}
const shapeD = (id) => (SHAPES[id] || SHAPES.cookie)();
const CORNER = [16, 28, 40];

const ICON = {
  shield: 'M12 1 3 5v6c0 5.55 3.84 10.74 9 12 5.16-1.26 9-6.45 9-12V5l-9-4z',
  send: 'M2.01 21 23 12 2.01 3 2 10l15 2-15 2z',
  gear: 'M19.14 12.94c.04-.3.06-.61.06-.94s-.02-.64-.07-.94l2.03-1.58a.5.5 0 0 0 .12-.61l-1.92-3.32a.5.5 0 0 0-.61-.22l-2.39.96a7 7 0 0 0-1.62-.94l-.36-2.54A.5.5 0 0 0 14 2h-4a.5.5 0 0 0-.49.42l-.36 2.54c-.59.24-1.13.56-1.62.94l-2.39-.96a.5.5 0 0 0-.61.22L2.61 8.48a.5.5 0 0 0 .12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94L2.73 14.1a.5.5 0 0 0-.12.61l1.92 3.32c.13.22.39.31.61.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.25.42.49.42h4c.24 0 .44-.18.49-.42l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.09.48 0 .61-.22l1.92-3.32a.5.5 0 0 0-.12-.61zM12 15.5A3.5 3.5 0 1 1 12 8.5a3.5 3.5 0 0 1 0 7z',
  power: 'M13 3h-2v10h2V3zm4.83 2.17-1.42 1.42A6.92 6.92 0 0 1 19 12c0 3.87-3.13 7-7 7s-7-3.13-7-7c0-2.23 1.04-4.21 2.66-5.5L7.25 5.08A8.94 8.94 0 0 0 3 12c0 4.97 4.03 9 9 9s9-4.03 9-9c0-2.8-1.28-5.3-3.17-6.83z',
  back: 'M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z',
  refresh: 'M17.65 6.35A7.96 7.96 0 0 0 12 4a8 8 0 1 0 7.73 10h-2.08A6 6 0 1 1 12 6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z',
  info: 'M11 7h2v2h-2zm0 4h2v6h-2zm1-9C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm0 18c-4.41 0-8-3.59-8-8s3.59-8 8-8 8 3.59 8 8-3.59 8-8 8z',
  copy: 'M16 1H4a2 2 0 0 0-2 2v14h2V3h12V1zm3 4H8a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h11a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2zm0 16H8V7h11v14z',
  star: 'M12 17.27 18.18 21l-1.64-7.03L22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21z',
  starOff: 'M22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21 12 17.27 18.18 21l-1.63-7.03L22 9.24zM12 15.4l-3.76 2.27 1-4.28-3.32-2.88 4.38-.38L12 6.1l1.71 4.04 4.38.38-3.32 2.88 1 4.28L12 15.4z',
  del: 'M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z',
  qr: 'M3 11h8V3H3v8zm2-6h4v4H5V5zm-2 16h8v-8H3v8zm2-6h4v4H5v-4zM13 3v8h8V3h-8zm6 6h-4V5h4v4zm-6 12h2v-2h-2v2zm2-2h2v-2h-2v2zm0 4h2v-2h-2v2zm2-2h2v-2h-2v2zm2 0h2v-2h-2v2zm0 4h2v-2h-2v2zm-4-4h2v-2h-2v2zm4-4h2v-2h-2v2z',
  tg: 'M9.04 15.3 8.9 19.2c.4 0 .58-.17.8-.38l1.92-1.84 3.98 2.92c.73.4 1.25.2 1.44-.67l2.6-12.2c.27-1.07-.4-1.56-1.11-1.23L3.5 10.1c-1.05.42-1.03 1-.18 1.27l4.35 1.36 10.07-6.35c.47-.3.9-.13.55.18z',
  chart: 'M5 9.2h3V19H5zM10.6 5h2.8v14h-2.8zm5.6 8H19v6h-2.8z',
  apps: 'M4 8h4V4H4v4zm6 12h4v-4h-4v4zm-6 0h4v-4H4v4zm0-6h4v-4H4v4zm6 0h4v-4h-4v4zm6-10v4h4V4h-4zm-6 4h4V4h-4v4zm6 6h4v-4h-4v4zm0 6h4v-4h-4v4z',
};
const svg = (n, cls = 'i') => `<svg class="${cls}" viewBox="0 0 24 24" aria-hidden="true"><path d="${ICON[n]}"/></svg>`;

const S = { snap: null, page: 'aether', overlay: null, sheet: null, sheetQ: '', sheetTags: new Set(), sheetFav: false,
  vTaps: 0, pTaps: 0, statsOpens: 0, pyBusy: false, pyProgress: '', links: null, stats: null, statsDays: 7, history: [], logs: [], logsOnlyErr: false, probe: '', qr: null, update: '', toastTimer: null, tapCount: 0, pressTimer: null };

/** Уведомление внизу: само исчезает через 3,5 с, закрывается кликом. Элемент удаляется из DOM. */
function toast(msg) {
  const box = document.getElementById('toasts');
  if (!box) return;
  while (box.children.length >= 3) box.firstChild.remove();
  const el = document.createElement('div');
  el.className = 'toast';
  el.textContent = msg;
  const remove = () => {
    el.classList.remove('show');
    setTimeout(() => el.remove(), 250);
  };
  el.onclick = remove;
  box.appendChild(el);
  requestAnimationFrame(() => el.classList.add('show'));
  setTimeout(remove, 3500);
}
async function act(fn, ok) {
  try {
    const r = await fn();
    if (ok) toast(ok);
    return r;
  } catch (e) {
    toast(e.message || String(e));
    return null;
  }
}

// ---------- Тема ----------
function resolveTheme(st) {
  if (st.theme === 'dark' || st.theme === 'amoled') return { dark: true, amoled: st.theme === 'amoled' };
  if (st.theme === 'light') return { dark: false, amoled: false };
  if (st.theme === 'schedule') { const h = new Date().getHours(); return { dark: h >= 21 || h < 7, amoled: false }; }
  return { dark: window.matchMedia('(prefers-color-scheme: dark)').matches, amoled: false };
}
function applyTheme() {
  const st = S.snap.settings;
  const { dark, amoled } = resolveTheme(st);
  const p = PALETTES[st.palette] || PALETTES.lavender;
  const r = document.documentElement.style;
  const set = (k, v) => r.setProperty(k, v);
  if (dark) {
    set('--primary', p.darkPrimary); set('--on-primary', '#2A0A4A');
    set('--pc', hexA(p.darkPrimary, 0.26)); set('--on-pc', '#F2E9FF');
    set('--secondary', p.secondary); set('--tertiary', p.tertiary); set('--tc', '#4A2A36'); set('--on-tc', '#FFD8E4');
    set('--bg', amoled ? '#000000' : '#120C1C'); set('--surface', amoled ? '#0B0B0B' : '#1E1530');
    set('--sc', amoled ? '#121212' : '#211A36'); set('--sch', amoled ? '#161616' : '#2C2146'); set('--schh', amoled ? '#1D1D1D' : '#36295A');
    set('--scx', amoled ? '#262626' : '#42366A'); set('--on', '#EDE6FF'); set('--on-var', '#B9AFD6');
    set('--outline', '#938F99'); set('--outline-var', '#3B3556');
    set('--error', '#FFB4AB'); set('--error-c', '#93000A'); set('--on-error-c', '#FFDAD6');
  } else {
    set('--primary', p.primary); set('--on-primary', '#FFFFFF');
    set('--pc', p.primaryContainer); set('--on-pc', p.onSurface);
    set('--secondary', p.secondary); set('--tertiary', p.tertiary); set('--tc', '#FFD8E4'); set('--on-tc', '#31111D');
    set('--bg', p.background); set('--surface', p.surface);
    set('--sc', p.surface); set('--sch', p.surfaceVariant); set('--schh', p.surfaceVariant); set('--scx', p.surfaceVariant);
    set('--on', p.onSurface); set('--on-var', hexA(p.onSurface, 0.72));
    set('--outline', '#79747E'); set('--outline-var', '#CAC4D0');
    set('--error', '#B3261E'); set('--error-c', '#F9DEDC'); set('--on-error-c', '#410E0B');
  }
  set('--scale', String(st.textScale));
  document.body.classList.toggle('reduce', !!st.reduceMotion);
  if (window.applySeason) window.applySeason(st);
  const narrow = window.innerWidth < 640;
  const compact = st.compact === 'always' || (st.compact === 'auto' && narrow);
  document.body.classList.toggle('compact', compact);
  document.documentElement.style.setProperty('--r', CORNER[st.cornerStyle] + 'px');
}
function hexA(hex, a) {
  const n = parseInt(hex.slice(1), 16);
  return `rgba(${(n >> 16) & 255},${(n >> 8) & 255},${n & 255},${a})`;
}

// ---------- Общие блоки ----------
function power(status, busy) {
  const on = status === 'ON';
  const fill = on ? 'var(--primary)' : 'var(--pc)';
  return `<button class="power ${on ? 'on' : ''} ${busy ? 'busy' : ''}" id="power" ${status === 'STOPPING' ? 'disabled' : ''} aria-label="${on ? 'Выключить' : 'Включить'}">
    <span class="halo"></span>
    <span class="body"><svg viewBox="0 0 200 200" aria-hidden="true"><path d="${shapeD(S.snap.settings.powerShape)}" style="fill:${fill}"></path></svg></span>
    ${svg('power', 'i ico').replace('class="i ico"', `class="i ico" style="fill:${on ? 'var(--on-primary)' : 'var(--on-pc)'}"`)}
  </button>`;
}
function statusText(status, error, onText, offText) {
  if (status === 'ON') return `<div class="statusline on">${esc(onText)}</div>`;
  if (status === 'STARTING') return `<div class="statusline busy">Подключаю…</div>`;
  if (status === 'STOPPING') return `<div class="statusline busy">Останавливаю…</div>`;
  if (status === 'ERROR') return `<div class="statusline err">Не удалось запустить</div>${error ? `<p class="center err">${esc(error)}</p>` : ''}`;
  return `<div class="statusline">${esc(offText)}</div>`;
}
const uptime = (since) => since ? `<div class="uptime" id="uptime" data-since="${since}"></div>` : '';
function tickUptime() {
  const el = $('#uptime');
  if (!el) return;
  const sec = Math.max(0, Math.floor((Date.now() - Number(el.dataset.since)) / 1000));
  const pad = (n) => String(n).padStart(2, '0');
  el.textContent = `В работе ${pad(Math.floor(sec / 3600))}:${pad(Math.floor(sec % 3600 / 60))}:${pad(sec % 60)}`;
}
const switchEl = (id, on, disabled) => `<label class="switch"><input type="checkbox" id="${id}" ${on ? 'checked' : ''} ${disabled ? 'disabled' : ''}><span></span></label>`;
const setRow = (title, sub, control) => `<div class="setting"><div class="txt"><div>${esc(title)}</div>${sub ? `<div class="muted">${esc(sub)}</div>` : ''}</div>${control}</div>`;
function chipGroup(key, options, current) {
  return `<div class="chips" data-key="${key}">${options.map(([v, l]) =>
    `<button class="chip" data-val="${esc(v)}" aria-pressed="${String(v) === String(current)}">${esc(l)}</button>`).join('')}</div>`;
}

// ---------- Вкладка Aether ----------
function pageAether() {
  const { aether, settings, preset, binFound } = S.snap;
  const busy = aether.status === 'STARTING' || aether.status === 'STOPPING';
  const left = S.snap.autoOffAt ? new Date(S.snap.autoOffAt).toTimeString().slice(0, 5) : '';
  return `
  <div class="wrap">
    <div class="header"><h1>Aether</h1><p>Обход блокировок через системный прокси</p></div>
    ${todayCard()}
    ${binFound ? '' : `<div class="warn" style="margin-top:14px">Не найден ciadpi. Положите его в папку bin: см. bin/README.md</div>`}
    <div class="stage" style="margin-top:16px">
      ${power(aether.status, busy)}
      ${statusText(aether.status, aether.error, 'Защищённое соединение активно', 'Нажмите, чтобы включить')}
      ${aether.status === 'ON' ? uptime(aether.since) : ''}
      ${left ? `<p class="muted center">Выключится в ${left}</p>` : ''}
    </div>
    <div class="card hi" style="margin-top:16px">
      <div class="row spread">
        <div class="grow"><div class="muted">Конфигурация</div><div class="title" style="margin:0">${esc(preset.title)}</div></div>
        <div class="row">
          <button class="btn tonal sm" id="nextCfg" ${busy ? 'disabled' : ''}>${svg('refresh')} Следующая</button>
          <button class="btn sm" id="pickCfg" ${busy ? 'disabled' : ''}>Выбрать</button>
        </div>
      </div>
    </div>
    <div class="row spread" style="margin-top:4px">
      <button class="btn text" id="probeBtn" ${aether.status !== 'ON' ? 'disabled' : ''}>Проверить соединение</button>
      <span class="muted" id="probeOut">${esc(S.probe)}</span>
    </div>
  </div>`;
}

// ---------- Вкладка Vanta ----------
/** Карточка установки Python: нужна, пока встроенный Python не установлен (Windows и Linux). */
function pythonCard() {
  const py = S.snap.python;
  if (!py || py.status === 'ready') return '';
  return `<div class="card hi" style="margin-top:12px">
    <div class="title">Нужен Python для Vanta</div>
    <p class="muted">${esc(py.message)}. Установка скачивает Python и зависимости (около 30 МБ), проверяет их хеш и ставит в папку программы. Root не нужен.</p>
    <div class="row" style="margin-top:8px">
      <button class="btn filled sm" id="pyInstall" ${S.pyBusy ? 'disabled' : ''}>Установить Python</button>
      ${S.pyProgress ? `<span class="muted">${esc(S.pyProgress)}</span>` : ''}
    </div></div>`;
}

function pageVanta() {
  const { vanta, settings, tgwsFound } = S.snap;
  const busy = vanta.status === 'STARTING' || vanta.status === 'STOPPING';
  const on = vanta.status === 'ON';
  return `
  <div class="wrap">
    <div class="header"><h1 id="vTitle">Vanta</h1><p>Прокси для Telegram без VPN</p></div>
    ${pythonCard()}
    ${tgwsFound ? '' : `<div class="warn" style="margin-top:14px">Не найдена папка tg-ws-proxy. См. resources/tg-ws-proxy/README.md</div>`}
    <div class="stage" style="margin-top:16px">
      ${power(vanta.status, busy)}
      ${statusText(vanta.status, vanta.error, 'Прокси работает', 'Нажмите, чтобы запустить')}
      ${on ? uptime(vanta.since) : ''}
    </div>
    <div class="stage" style="margin-top:14px">
      <button class="btn filled" id="tgBtn" style="width:100%;max-width:420px" ${on ? '' : 'disabled'}>${svg('tg')} Применить в Telegram</button>
      <div class="row" style="margin-top:8px;justify-content:center">
        <button class="btn text" id="copyLink" ${on ? '' : 'disabled'}>Скопировать ссылку</button>
        <button class="btn text" id="qrBtn">${svg('qr')} QR-код</button>
      </div>
      <p class="muted center">Адрес: 127.0.0.1:${settings.vantaPort}</p>
    </div>
  </div>`;
}

// ---------- Настройки (порядок как в Android) ----------
/** Плашка: LocalBypass есть и на Android. Ссылка всегда ведёт на самую новую версию. */
function androidCard() {
  if (!S.links) return '';
  return `<div class="card hi" style="margin-top:14px">
    <div class="title">LocalBypass есть и на Android</div>
    <p class="muted">Установите APK на телефон. Ссылка всегда открывает самую новую версию.</p>
    <div class="row" style="margin-top:8px">
      <button class="btn filled sm" id="androidCopy">Копировать ссылку</button>
      <button class="btn tonal sm" id="androidQr">QR-код</button>
    </div></div>`;
}

function pageSettings() {
  const st = S.snap.settings;
  const u = S.update;
  const off = S.snap.vanta.status === 'OFF' || S.snap.vanta.status === 'ERROR';
  const unlocked = st.easter.includes('tap');
  const pal = Object.entries(PALETTES).filter(([id]) => id !== 'midnight' || unlocked);
  const pending = S.snap.update;
  return `
  <div class="wrap">
    <div class="header"><h1>Настройки</h1></div>
    ${androidCard()}
    <div class="card hi" style="margin-top:14px">
      <div class="row spread">
        <div class="grow"><div class="title">Telegram-канал LocalBypass</div><p class="muted">Новые версии, объявления и помощь</p></div>
        <button class="btn filled sm" data-open="https://t.me/localbypassfuckrkn">Открыть</button>
      </div>
    </div>

    <div class="section">Кастомизация</div>
    <div class="card">
      ${appearanceHtml()}
<div style="margin-top:14px"><div class="muted">Язык</div>${chipGroup('language', [['auto', 'Авто'], ['ru', 'Русский'], ['en', 'English']], localStorage.getItem('lbLang') || 'auto')}</div>
      <div style="margin-top:10px">
        ${setRow('Запоминать вкладку', 'Открывать программу на той вкладке, где вы остановились', switchEl('sRemember', st.rememberTab))}
      </div>
      </div>
    </div>

    <div class="section">Aether</div>
    <div class="card">
      ${setRow('Системный прокси', 'Включать SOCKS5 на время работы (Windows и GNOME)', switchEl('sSysProxy', st.systemProxy))}
      ${setRow('Переподключение', 'До 3 попыток, если ByeDPI неожиданно завершился', switchEl('sReconnect', st.autoReconnect))}
      ${setRow('Подтверждать выключение', '', switchEl('sConfirm', st.confirmStop))}
      ${setRow('Проверка через 5 секунд', 'Замер задержки сразу после включения', switchEl('sProbe', st.probeAfterStart))}
      ${setRow('Уведомления об ошибках', '', switchEl('sNotify', st.notifyErrors))}
      ${setRow('Порт Aether', 'По умолчанию 1080. Меняется при выключенном Aether', `<div style="width:120px"><input type="number" id="sAport" value="${st.aetherPort}" min="1024" max="65535" ${S.snap.aether.status === 'OFF' || S.snap.aether.status === 'ERROR' ? '' : 'disabled'}></div>`)}
      ${setRow('Адрес для проверки', '', `<div style="width:200px"><input type="text" id="sTest" value="${esc(st.testHost)}"></div>`)}
      ${setRow('Запускать с системой', '', switchEl('sAutostart', st.autostart, !['win32', 'linux'].includes(S.snap.platform)))}
      <div class="muted" style="margin-top:12px">Автоотключение</div>${chipGroup('autoOffMinutes', [[0, 'Выкл'], [30, '30 мин'], [60, '1 ч'], [120, '2 ч']], st.autoOffMinutes)}
    </div>

    <div class="section">Vanta</div>
    <div class="card">
      ${setRow('Запускать вместе с приложением', '', switchEl('sVantaLaunch', st.vantaOnLaunch))}
      ${setRow('Порт', 'От 1024 до 65535. Меняется при выключенном прокси', `<div style="width:130px"><input type="number" id="sPort" value="${st.vantaPort}" min="1024" max="65535" ${off ? '' : 'disabled'}></div>`)}
      ${setRow('Новый ключ', 'Старая ссылка перестанет работать', `<button class="btn sm" id="regen" ${off ? '' : 'disabled'}>Создать</button>`)}
      ${setRow('Путь к Python', 'Для tg-ws-proxy. Windows: py, Linux: python3', `<div style="width:160px"><input type="text" id="sPy" value="${esc(st.pythonPath)}"></div>`)}
    </div>

    <div class="section">Обновления</div>
    <div class="card">
      <div class="muted">Установлена версия ${esc(S.snap.version)}</div>
      ${setRow('Автообновление', 'Скачивает стабильный релиз сам, проверка не чаще раза в 12 часов', switchEl('sAuto', st.autoUpdate))}
      ${setRow('Бета-версии', 'Показывать бета-релизы. Ставятся только по кнопке', switchEl('sBeta', st.betaUpdates))}
      <div class="row" style="margin-top:10px"><button class="btn filled sm" id="checkUpd">Проверить сейчас</button>
        ${pending && pending.file ? `<button class="btn tonal sm" id="installUpd">Установить ${esc(pending.version)}</button>` : ''}</div>
      ${u ? `<p class="muted" style="margin-top:10px">${esc(u)}</p>` : ''}
    </div>

    <div class="section">Журнал и история</div>
    <div class="card">
      ${setRow('Статистика использования', '', `<button class="btn sm" id="openStats">Открыть</button>`)}
      ${setRow('Журнал', 'События с временем: запуски, остановки, ошибки', `<button class="btn sm" id="openLogs">Открыть</button>`)}
      ${setRow('Диагностика', 'Текст для поддержки без секрета Vanta', `<button class="btn sm" id="copyDiag">Копировать</button>`)}
      ${setRow('Очистить журнал', '', `<button class="btn danger sm" id="clearLogs">Очистить</button>`)}
    </div>

    <div class="section">Резервная копия</div>
    <div class="card">
      <p class="muted">Копия содержит настройки и свои конфигурации. Секрет Vanta в неё не входит.</p>
      <div class="row" style="margin-top:8px">
        <button class="btn tonal sm" id="expBtn">Сохранить копию</button>
        <button class="btn sm" id="impBtn">Загрузить копию</button>
        <button class="btn danger sm" id="resetBtn">Сбросить настройки</button>
      </div>
    </div>

    <div class="section">О приложении</div>
    <div class="card">
      <div class="row spread">
        <div class="grow"><div class="title" id="verTap">LocalBypass ${esc(S.snap.version)}</div><p class="muted">Open source, GPL-3.0</p></div>
      </div>
      <div class="row" style="margin-top:10px">
        <button class="btn sm" id="openAbout">Лицензии и исходный код</button>
        <button class="btn sm" id="replayOnb">Пройти первоначальную настройку снова</button>
      </div>
    </div>
    <div style="height:40px"></div>
  </div>`;
}

// ---------- Полноэкранные окна ----------
function overlayHtml(title, body) {
  return `<div class="bar"><button class="iconbtn" id="ovBack" aria-label="Назад">${svg('back')}</button><h2>${esc(title)}</h2></div>${body}`;
}
function openOverlay(name) {
  S.overlay = name;
  renderOverlay();
  const ov = $('#overlay');
  ov.hidden = false;
  ov.focus?.();
}
function closeOverlay() {
  S.overlay = null;
  $('#overlay').hidden = true;
}
function renderOverlay() {
  if (!S.overlay) return;
  const ov = $('#overlay');
  if (S.overlay === 'stats') ov.innerHTML = overlayHtml('Статистика использования', statsBody());
  if (S.overlay === 'logs') ov.innerHTML = overlayHtml('Журнал', logsBody());
  if (S.overlay === 'about') ov.innerHTML = overlayHtml('Лицензии и исходный код', aboutBody());
  if (S.overlay === 'onboarding') ov.innerHTML = onboardingBody();
  bindOverlay();
}
function statsBody() {
  const st = S.stats || { aetherCount: 0, vantaCount: 0, totalSec: 0, avgSec: 0, perDay: [], usage: {} };
  const max = Math.max(1, ...st.perDay.map((d) => d.count));
  const names = Object.fromEntries(S.snap.builtins.map((b) => [b.id, b.name]));
  const usage = Object.entries(st.usage || {}).sort((a, b) => b[1] - a[1]);
  const top = Math.max(1, ...usage.map((u) => u[1]));
  const hist = S.history.length ? S.history.map((s) => `<tr><td>${esc(s.kind === 'aether' ? 'Aether' : 'Vanta')}</td><td>${esc(new Date(s.start).toLocaleString('ru-RU'))}</td><td>${Math.round((s.end - s.start) / 60000)} мин</td></tr>`).join('')
    : '<tr><td colspan="3">Пока нет записей</td></tr>';
  return `
  <div class="chips" style="margin-bottom:12px">
    <button class="chip" data-days="7" aria-pressed="${S.statsDays === 7}">7 дней</button>
    <button class="chip" data-days="30" aria-pressed="${S.statsDays === 30}">30 дней</button>
  </div>
  <div class="row" style="gap:10px">
    <div class="tile grow"><b>${st.aetherCount}</b><span>сеансов Aether</span></div>
    <div class="tile grow"><b>${fmtDur(st.totalSec)}</b><span>время работы</span></div>
    <div class="tile grow"><b>${fmtDur(st.avgSec)}</b><span>средний сеанс</span></div>
  </div>
  <div class="card" style="margin-top:12px"><div class="title">Сеансы по дням</div>
    <div class="bars">${st.perDay.map((d) => `<div class="bar" title="${esc(d.date)}: ${d.count}"><i style="height:${Math.round(d.count / max * 110) + 4}px"></i><span>${esc(d.date.slice(8))}</span></div>`).join('')}</div>
  </div>
  <div class="card"><div class="title">Конфигурации</div>
    ${usage.length ? usage.map(([id, n]) => `<div class="row spread"><span>${esc(names[id] || id)}</span><span class="muted">${n}</span></div>
      <div class="ubar"><i style="width:${Math.round(n / top * 100)}%"></i></div>`).join('') : '<p class="muted">Конфигурации ещё не запускались.</p>'}
  </div>
  <div class="card"><div class="title">Последние сеансы</div><table><tr><th>Что</th><th>Начало</th><th>Длительность</th></tr>${hist}</table></div>
  <p class="muted center">Трафик на компьютере не измеряется. Все данные хранятся только на этом устройстве.</p>
  <div class="row" style="justify-content:center;margin-top:10px">
    <button class="btn tonal sm" id="csvBtn">Экспорт в CSV</button>
    <button class="btn danger sm" id="clearHist">Очистить историю</button>
  </div>`;
}
function fmtDur(sec) {
  sec = Math.round(sec || 0);
  const h = Math.floor(sec / 3600), m = Math.floor(sec % 3600 / 60);
  return h > 0 ? `${h} ч ${m} мин` : `${m} мин`;
}
function logsBody() {
  const lines = S.logsOnlyErr ? S.logs.filter((l) => / E\//.test(l)) : S.logs;
  return `<div class="row" style="margin-bottom:10px"><button class="chip" id="onlyErr" aria-pressed="${S.logsOnlyErr}">Только ошибки</button></div>
    <pre>${esc(lines.join('\n') || 'Журнал пуст')}</pre>
    <div class="row"><button class="btn tonal sm" id="shareLogs">Скопировать</button></div>`;
}
function aboutBody() {
  return `<div class="card"><div class="title">LocalBypass ${esc(S.snap.version)}</div><p class="muted">Открытый исходный код, лицензия GPL-3.0.</p></div>
    ${[
      ['ByeDPI', 'MIT', 'https://github.com/hufrea/byedpi'],
      ['ByeByeDPI (обвязка)', 'GPL-3.0', 'https://github.com/romanvht/ByeByeDPI'],
      ['tg-ws-proxy (Flowseal)', 'MIT', 'https://github.com/Flowseal/tg-ws-proxy'],
      ['tg-ws-proxy (android)', 'GPL-3.0', 'https://github.com/amurcanov/tg-ws-proxy-android'],
      ['hev-socks5-tunnel', 'MIT', 'https://github.com/heiher/hev-socks5-tunnel'],
    ].map(([n, l, u]) => `<div class="card"><div class="title">${esc(n)}</div><p class="muted">Лицензия: ${esc(l)}</p>
      <button class="btn sm" data-open="${esc(u)}">Открыть репозиторий</button></div>`).join('')}
    <div class="card"><div class="title">Исходный код LocalBypass</div><button class="btn sm" data-open="https://gitlab.com/kirillnk/localbypass">GitLab</button></div>`;
}
function onboardingBody() {
  const pages = [
    ['LocalBypass', 'Доступ к Telegram и сайтам без лишних настроек. Знакомство займёт минуту.'],
    ['Aether', 'Обход блокировок. Нажмите кнопку, и программа запустит ByeDPI и системный прокси.'],
    ['Vanta', 'Прокси для Telegram без VPN. Нажмите «Применить в Telegram», и Telegram Desktop подключится.'],
    ['Готово', 'Вкладки внизу: Aether, Vanta и Настройки. Здесь же можно выбрать палитру и форму кнопки.'],
  ];
  const i = S.onbStep || 0;
  const [title, text] = pages[i];
  return `<div class="row spread"><span class="muted">${i + 1} из ${pages.length}</span><button class="btn text" id="onbSkip">Пропустить</button></div>
    <div class="stage" style="margin-top:36px;min-height:60vh;justify-content:center">
      <div class="header center"><h1>${esc(title)}</h1><p style="margin-top:12px;font-size:16px">${esc(text)}</p></div>
      ${i === 3 ? `<div class="card" style="width:100%;max-width:560px;margin-top:24px"><div class="muted">Палитра</div>${chipGroup('palette', Object.entries(PALETTES).filter(([id]) => id !== 'midnight').map(([id, p]) => [id, p.name]), S.snap.settings.palette)}</div>` : ''}
    </div>
    <div class="row" style="justify-content:center;margin-top:20px">
      ${i > 0 ? `<button class="btn" id="onbBack">Назад</button>` : ''}
      <button class="btn filled" id="onbNext">${i === pages.length - 1 ? 'Начать' : 'Далее'}</button>
    </div>`;
}

// ---------- Окна поверх ----------
function openSheet(html) {
  safe('#sheet').innerHTML = html;
  $('#sheet').hidden = false;
  $('#scrim').hidden = false;
}
function closeSheet() {
  $('#sheet').hidden = true;
  $('#scrim').hidden = true;
  S.sheet = null;
}
function configRows() {
  const { settings, builtins, tags } = S.snap;
  const favs = new Set(settings.favorites);
  const all = [
    ...builtins.map((b) => ({ id: b.id, name: b.name, desc: b.description, args: b.args, custom: false })),
    ...settings.customConfigs.map((c) => ({ id: 'custom:' + c.name, name: c.name, desc: 'Своя конфигурация', args: c.args, custom: true })),
  ];
  return { all, favs, tags };
}
function tagsOfArgs(args) {
  const t = new Set();
  for (const x of String(args).split(/\s+/)) {
    if (x === '--split' || x.startsWith('-s')) t.add('split');
    else if (x === '--disorder' || x.startsWith('-d')) t.add('disorder');
    else if (x.startsWith('-o')) t.add('oob');
    else if (x === '--fake' || x.startsWith('-f')) t.add('fake');
    else if (x === '--ttl' || x.startsWith('-t')) t.add('ttl');
    else if (x.startsWith('-r')) t.add('tlsrec');
  }
  return t;
}
function renderConfigSheet() {
  const { all, favs, tags } = configRows();
  const q = S.sheetQ.toLowerCase();
  const list = all
    .filter((r) => !q || r.name.toLowerCase().includes(q))
    .filter((r) => !S.sheetFav || favs.has(r.id))
    .filter((r) => [...S.sheetTags].every((t) => tagsOfArgs(r.args).has(t)))
    .sort((a, b) => Number(favs.has(b.id)) - Number(favs.has(a.id)));
  const sel = S.snap.preset.id;
  openSheet(`
    <h2>Конфигурации</h2>
    <p class="muted">Выбор применяется сразу: если Aether работает, он перезапустится.</p>
    <input type="text" id="cfgQ" placeholder="Поиск" value="${esc(S.sheetQ)}" style="margin:12px 0">
    <div class="chips" style="margin-bottom:10px">
      <button class="chip" id="favOnly" aria-pressed="${S.sheetFav}">Избранные</button>
      ${tags.map((t) => `<button class="chip" data-tag="${t}" aria-pressed="${S.sheetTags.has(t)}">${t}</button>`).join('')}
    </div>
    <div style="max-height:52vh;overflow:auto">
    ${list.map((r) => `<div class="cfg ${sel === r.id ? 'sel' : ''}" data-id="${esc(r.id)}">
        <span class="radio"></span>
        <div class="grow"><div>${esc(r.name)}</div><div class="muted">${esc(r.desc)}</div></div>
        <button class="iconbtn ${favs.has(r.id) ? 'on' : ''}" data-fav="${esc(r.id)}" aria-label="В избранное">${svg(favs.has(r.id) ? 'star' : 'starOff')}</button>
        ${r.custom ? `<button class="iconbtn" data-del="${esc(r.name)}" aria-label="Удалить">${svg('del')}</button>`
          : `<button class="iconbtn" data-copy="${esc(r.id)}" aria-label="Копировать как свою">${svg('copy')}</button>`}
      </div>`).join('') || '<p class="muted">Ничего не найдено</p>'}
    </div>
    <div class="row spread" style="margin-top:14px">
      <button class="btn tonal sm" id="newCfg" ${S.snap.settings.customConfigs.length >= S.snap.maxCustom ? 'disabled' : ''}>Своя конфигурация</button>
      <button class="btn tonal sm" id="autoPick">Подобрать рабочую</button>
      <span class="muted" id="apStatus"></span>
      <button class="btn sm" id="closeSheet">Закрыть</button>
    </div>`);
  bindSheet();
}
function bindSheet() {
  safe('#closeSheet').onclick = closeSheet;
  const ap = document.getElementById('autoPick');
  if (ap) ap.onclick = async () => {
    ap.disabled = true;
    const r = await act(() => call('autopick:run'));
    ap.disabled = false;
    if (r) toast(r.best ? `Рабочая: ${r.best.title} (${r.best.ms} мс)` : 'Ни одна конфигурация не открыла сайт');
    renderConfigSheet();
  };
  const q = $('#cfgQ');
  q.oninput = () => { S.sheetQ = q.value; renderConfigSheet(); const n = $('#cfgQ'); n.focus(); n.setSelectionRange(n.value.length, n.value.length); };
  safe('#favOnly').onclick = () => { S.sheetFav = !S.sheetFav; renderConfigSheet(); };
  document.querySelectorAll('[data-tag]').forEach((b) => b.onclick = () => {
    const t = b.dataset.tag;
    S.sheetTags.has(t) ? S.sheetTags.delete(t) : S.sheetTags.add(t);
    renderConfigSheet();
  });
  document.querySelectorAll('.cfg').forEach((row) => row.onclick = async (e) => {
    if (e.target.closest('.iconbtn')) return;
    closeSheet();
    await act(() => call('config:set', row.dataset.id));
  });
  document.querySelectorAll('[data-fav]').forEach((b) => b.onclick = async (e) => {
    e.stopPropagation();
    await act(() => call('config:favorite', b.dataset.fav));
    renderConfigSheet();
  });
  document.querySelectorAll('[data-copy]').forEach((b) => b.onclick = async (e) => {
    e.stopPropagation();
    const base = S.snap.builtins.find((x) => x.id === b.dataset.copy);
    await act(() => call('config:save', { name: `${base.name} (копия)`, args: base.args }), 'Копия сохранена');
    renderConfigSheet();
  });
  document.querySelectorAll('[data-del]').forEach((b) => b.onclick = async (e) => {
    e.stopPropagation();
    await act(() => call('config:delete', b.dataset.del), 'Конфигурация удалена');
    renderConfigSheet();
  });
  safe('#newCfg').onclick = () => openSaveSheet(S.snap.preset.args);
}
function openSaveSheet(args) {
  openSheet(`
    <h2>Своя конфигурация</h2>
    <p class="muted">Название до 32 символов. Параметры ByeDPI, без -i, -p, --ip и --port.</p>
    <input type="text" id="cName" placeholder="Название" maxlength="32" style="margin:12px 0">
    <input type="text" id="cArgs" value="${esc(args)}">
    <div class="err" id="cErr"></div>
    <div class="row spread" style="margin-top:14px"><button class="btn sm" id="cBack">Назад</button><button class="btn filled sm" id="cSave">Сохранить</button></div>`);
  safe('#cBack').onclick = () => { closeSheet(); renderConfigSheet(); };
  safe('#cSave').onclick = async () => {
    try {
      const name = $('#cName').value.trim();
      await call('config:save', { name, args: $('#cArgs').value });
      await call('config:set', 'custom:' + name);
      closeSheet();
      toast('Конфигурация сохранена');
    } catch (e) {
      safe('#cErr').textContent = e.message;
    }
  };
}
function openQr(r) {
  openSheet(`<h2>Ссылка для Telegram</h2>
    <img class="qr" src="${r.qr}" alt="QR-код" width="240" height="240">
    <p class="muted center" style="word-break:break-all">${esc(r.link)}</p>
    <div class="row" style="justify-content:flex-end"><button class="btn sm" id="closeSheet">Закрыть</button></div>`);
  safe('#closeSheet').onclick = closeSheet;
}

// ---------- Привязка обработчиков ----------
function bindPage() {
  const on = (sel, fn) => { const el = $(sel); if (el) el.onclick = fn; };
  on('#vTitle', () => { S.vTaps++; if (S.vTaps === 5) easter('vanta5', 'Vanta видит вас. Telegram на связи.'); });
  const power = $('#power');
  if (power) {
    // Короткое нажатие — переключение. Долгое нажатие при выключенном сервисе — пасхалка.
    power.onpointerdown = () => {
      if (S.page === 'aether' && S.snap.aether.status === 'OFF') {
        S.pressTimer = setTimeout(() => easter('hold', 'Печенька говорит: держись!'), 800);
      }
    };
    power.onpointerup = power.onpointerleave = () => clearTimeout(S.pressTimer);
    power.onclick = () => {
      S.pTaps++;
      if (S.pTaps === 15) easter('power15', 'Печенька устала. Отдохните минутку.');
      act(() => call(S.page === 'vanta' ? 'vanta:toggle' : 'aether:toggle'));
    };
  }
  on('#nextCfg', () => act(() => call('aether:next')));
  on('#pickCfg', () => { S.sheetQ = ''; S.sheetTags = new Set(); S.sheetFav = false; renderConfigSheet(); });
  on('#probeBtn', async () => {
    S.probe = 'Проверяю…';
    render();
    const r = await act(() => call('probe:run'));
    S.probe = r && r.ms !== null ? `Открылся за ${r.ms} мс` : 'Не открылся через обход. Попробуйте другую конфигурацию.';
    render();
  });
  on('#tgBtn', () => act(() => call('vanta:telegram')));
  on('#androidCopy', () => {
    if (!S.links) return;
    navigator.clipboard.writeText(S.links.androidLink).then(() => toast('Ссылка скопирована'), () => toast(S.links.androidLink));
  });
  on('#androidQr', () => { if (S.links) openQr({ qr: S.links.androidQr, link: S.links.androidLink }); });
  on('#pyInstall', async () => {
    S.pyBusy = true;
    S.pyProgress = 'Начинаю…';
    render();
    await act(() => call('py:install'), 'Python установлен');
    S.pyBusy = false;
    S.pyProgress = '';
    render();
  });
  on('#copyLink', async () => {
    const r = await act(() => call('vanta:link'));
    if (r) navigator.clipboard.writeText(r.link).then(() => toast('Ссылка скопирована'), () => toast(r.link));
  });
  on('#qrBtn', async () => { const r = await act(() => call('vanta:link')); if (r) openQr(r); });
  // Настройки: переключатели
  const bool = (id, key) => { const el = $(id); if (el) el.onchange = () => act(() => call('setting:set', { key, value: el.checked })); };
  bool('#sBgAnim', 'bgAnimate'); bool('#sLabels', 'showLabels'); bool('#sUptime', 'showUptime'); bool('#sReduce', 'reduceMotion'); bool('#sBattery', 'batterySaver');
  bool('#sRemember', 'rememberTab'); bool('#sSysProxy', 'systemProxy'); bool('#sReconnect', 'autoReconnect');
  bool('#sConfirm', 'confirmStop'); bool('#sProbe', 'probeAfterStart'); bool('#sNotify', 'notifyErrors');
  bool('#sAutostart', 'autostart'); bool('#sVantaLaunch', 'vantaOnLaunch'); bool('#sAuto', 'autoUpdate'); bool('#sBeta', 'betaUpdates');
  const aport = $('#sAport');
  if (aport) aport.onchange = () => act(() => call('setting:set', { key: 'aetherPort', value: Number(aport.value) }), 'Порт сохранён');
  const test = $('#sTest');
  if (test) test.onchange = () => act(() => call('setting:set', { key: 'testHost', value: test.value.trim() }), 'Адрес сохранён');
  const port = $('#sPort');
  if (port) port.onchange = () => act(() => call('setting:set', { key: 'vantaPort', value: Number(port.value) }), 'Порт сохранён');
  const py = $('#sPy');
  if (py) py.onchange = () => act(() => call('setting:set', { key: 'pythonPath', value: py.value.trim() }), 'Путь сохранён');
  on('#regen', () => act(() => call('vanta:regenerate'), 'Новый ключ создан'));
  document.querySelectorAll('.chips[data-key]:not([data-key="language"])').forEach((group) => group.querySelectorAll('.chip').forEach((chip) => chip.onclick = () => {
    const key = group.dataset.key;
    let v = chip.dataset.val;
    if (['cornerStyle', 'textScale', 'autoOffMinutes', 'bgOpacity'].includes(key)) v = Number(v);
    act(() => call('setting:set', { key, value: v }));
  }));
  on('#checkUpd', () => openUpdateSheet());
  on('#installUpd', async () => {
    const r = await act(() => call('update:install'));
    if (typeof r === 'string') toast(r);
    else if (r) toast('Установщик открыт');
  });
  on('#openStats', () => {
    S.statsOpens++;
    if (S.statsOpens === 3) easter('stats3', 'Вы любите цифры. Статистика ждёт.');
    loadStats().then(() => openOverlay('stats'));
  });
  on('#openLogs', () => loadLogs().then(() => openOverlay('logs')));
  on('#copyDiag', async () => {
    const text = await act(() => call('diag:get'));
    if (text) navigator.clipboard.writeText(text).then(() => toast('Диагностика скопирована'), () => toast('Не удалось скопировать'));
  });
  on('#clearLogs', async () => { await act(() => call('logs:clear'), 'Журнал очищен'); render(); });
  on('#expBtn', () => act(() => call('backup:export', window.lbBackupExtra ? window.lbBackupExtra() : null), 'Копия сохранена'));
  on('#impBtn', async () => { const res = await act(() => call('backup:import')); if (res && typeof res.applied === 'number') { if (res.extra && window.lbApplyBackupExtra) window.lbApplyBackupExtra(res.extra); toast(`Применено настроек: ${res.applied}`); } });
  on('#resetBtn', async () => {
    if (!confirm('Сбросить настройки к значениям по умолчанию? Свои конфигурации и ключ Vanta сохранятся.')) return;
    await act(() => call('settings:reset'), 'Настройки сброшены');
  });
  on('#openAbout', () => openOverlay('about'));
  on('#replayOnb', () => { S.onbStep = 0; openOverlay('onboarding'); });
  on('#verTap', () => {
    S.tapCount++;
    if (S.tapCount === 7) easter('tap', 'Палитра «Полночь» открыта в настройках');
  });
  document.querySelectorAll('[data-open]').forEach((b) => b.onclick = () => act(() => call('shell:open', b.dataset.open)));
}
function bindOverlay() {
  safe('#ovBack').onclick = () => {
    if (S.overlay === 'onboarding' && (S.onbStep || 0) > 0) { S.onbStep--; renderOverlay(); return; }
    closeOverlay();
  };
  document.querySelectorAll('[data-days]').forEach((b) => b.onclick = async () => {
    S.statsDays = Number(b.dataset.days);
    await loadStats();
    renderOverlay();
  });
  const csv = $('#csvBtn'); if (csv) csv.onclick = () => act(() => call('stats:csv'), 'Файл сохранён');
  const clr = $('#clearHist'); if (clr) clr.onclick = async () => { await act(() => call('history:clear'), 'История очищена'); await loadStats(); renderOverlay(); };
  const only = $('#onlyErr'); if (only) only.onclick = () => { S.logsOnlyErr = !S.logsOnlyErr; renderOverlay(); };
  const share = $('#shareLogs'); if (share) share.onclick = () => navigator.clipboard.writeText(S.logs.join('\n')).then(() => toast('Журнал скопирован'));
  const skip = $('#onbSkip'); if (skip) skip.onclick = finishOnboarding;
  const next = $('#onbNext'); if (next) next.onclick = () => { if ((S.onbStep || 0) >= 3) finishOnboarding(); else { S.onbStep = (S.onbStep || 0) + 1; renderOverlay(); } };
  const back = $('#onbBack'); if (back) back.onclick = () => { S.onbStep--; renderOverlay(); };
  document.querySelectorAll('.overlay .chip[data-val]').forEach((c) => c.onclick = () => act(() => call('setting:set', { key: 'palette', value: c.dataset.val })).then(render));
  document.querySelectorAll('.chips[data-key="season"] .chip, .chips[data-key="effects"] .chip').forEach((c) => c.onclick = () => act(() => call('setting:set', { key: c.parentElement.dataset.key, value: c.dataset.val })).then(render));
  document.querySelectorAll('[data-action="personalize"]').forEach((b) => b.onclick = () => window.openPersonalize && window.openPersonalize());
  document.querySelectorAll('.chips[data-key="language"] .chip').forEach((c) => c.onclick = () => { localStorage.setItem('lbLang', c.dataset.val); if (window.applyLang) window.applyLang(); if (window.sendLang) window.sendLang(); render(); });
  document.querySelectorAll('[data-open]').forEach((b) => b.onclick = () => act(() => call('shell:open', b.dataset.open)));
}
async function finishOnboarding() {
  await act(() => call('setting:set', { key: 'onboarded', value: true }));
  closeOverlay();
  render();
}

// ---------- Пасхалки ----------
async function easter(id, text) {
  const st = S.snap.settings;
  if (st.easter.includes(id)) return;
  await act(() => call('setting:set', { key: 'easter', value: [...st.easter, id] }), null);
  toast(text);
}
function checkCountEaster() {
  const total = Object.values(S.snap.settings.usage || {}).reduce((a, b) => a + b, 0);
  if (total >= 10) easter('ten', 'Десять запусков. Вы почти профи!');
}

// ---------- Данные ----------
async function loadStats() {
  S.stats = await call('stats:get', { days: S.statsDays });
  S.history = await call('history:get');
}
async function loadLogs() {
  S.logs = await call('logs:get');
}

// ---------- Оболочка ----------
function renderNav() {
  const showLabels = S.snap.settings.showLabels;
  const items = [['aether', 'Aether', 'shield'], ['vanta', 'Vanta', 'send'], ['settings', 'Настройки', 'gear']];
  safe('#nav').innerHTML = items.map(([id, label, icon]) => `
    <button class="navitem ${S.page === id ? 'active' : ''} ${showLabels ? '' : 'hidelbl'}" data-page="${id}" aria-current="${S.page === id}">
      <span class="pill">${svg(icon)}</span><span class="lbl">${esc(label)}</span>
    </button>`).join('');
  $('#nav').querySelectorAll('[data-page]').forEach((b) => b.onclick = () => {
    S.page = b.dataset.page;
    if (S.snap.settings.rememberTab) call('setting:set', { key: 'lastTab', value: S.page }).catch(() => {});
    render();
  });
}
let bgKey = '';
/** Фигуры на фоне, как в Android: две крупные фигуры выбранной формы поверх фона. */
function renderBg() {
  const st = S.snap.settings;
  const el = $('#bgshapes');
  const key = [st.bgShape, st.bgOpacity, st.bgAnimate, st.reduceMotion].join('|');
  if (key === bgKey) return; // та же фигура: не пересоздаём, анимация продолжается
  bgKey = key;
  if (st.bgShape === 'none') { el.innerHTML = ''; return; }
  const alpha = [0.16, 0.34, 0.6][st.bgOpacity] ?? 0.34;
  const d = (SHAPES[st.bgShape] || SHAPES.cookie)();
  const anim = st.bgAnimate && !st.reduceMotion ? ' anim' : '';
  el.innerHTML = `
    <svg class="b1${anim}" viewBox="0 0 200 200" style="width:320px;height:320px;top:-80px;right:-120px;transform:rotate(18deg)"><path d="${d}" style="fill:var(--tertiary);opacity:${alpha}"></path></svg>
    <svg class="b2${anim}" viewBox="0 0 200 200" style="width:280px;height:280px;bottom:-70px;left:-110px;transform:rotate(-12deg)"><path d="${d}" style="fill:var(--pc);opacity:${alpha}"></path></svg>`;
}
/** Экран обновления: проверка, полоса прогресса скачивания, установка. */
S.dl = null;
function updateSheetHtml(r) {
  const u = r && r.update;
  const d = S.dl;
  const pct = d && d.percent >= 0 ? d.percent : 0;
  const bar = d && d.state === 'downloading'
    ? `<div class="pbar"><i style="width:${pct}%"></i></div><p class="muted">Скачивание ${d.version}: ${d.percent >= 0 ? pct + '%' : 'идёт…'}</p>`
    : '';
  return `
    <h2>Обновление</h2>
    <p class="muted">Установлена версия ${esc(S.snap.version)}</p><p class="muted">Источник: GitLab</p>
    <p>${esc(r ? r.message : 'Нажмите «Проверить».')}</p>
    ${u && u.notes ? `<pre>${esc(u.notes)}</pre>` : ''}
    ${bar}
    <div class="row" style="margin-top:12px">
      <button class="btn filled sm" id="updCheck">Проверить</button>
      ${u && !u.file ? `<button class="btn tonal sm" id="updDownload">Скачать ${esc(u.version)}</button>` : ''}
      ${u && u.file ? `<button class="btn tonal sm" id="updInstall">Установить ${esc(u.version)}</button>` : ''}
      <button class="btn sm" id="updClose">Закрыть</button>
    </div>`;
}
let updateResult = null;
function openUpdateSheet() {
  S.sheet = 'update';
  openSheet(updateSheetHtml(updateResult));
  bindUpdateSheet();
}
function bindUpdateSheet() {
  const reopen = () => { if (S.sheet === 'update') openSheet(updateSheetHtml(updateResult)), bindUpdateSheet(); };
  on2('#updCheck', async () => {
    S.dl = null;
    updateResult = await act(() => call('update:check', { beta: S.snap.settings.betaUpdates }));
    reopen();
  });
  on2('#updDownload', async () => {
    S.dl = { state: 'downloading', percent: 0, version: updateResult && updateResult.update ? updateResult.update.version : '' };
    reopen();
    const r = await act(() => call('update:download'));
    S.dl = null;
    if (r) updateResult = { ...updateResult, update: r.update, message: r.update && r.update.file ? 'Скачано. Можно установить.' : (updateResult && updateResult.message) };
    reopen();
  });
  on2('#updInstall', () => act(() => call('update:install'), 'Установщик открыт'));
  on2('#updClose', () => closeSheet());
}
function on2(sel, fn) { const el = document.querySelector(sel); if (el) el.onclick = fn; }

window.lb && window.lb.onUpdateProgress && window.lb.onUpdateProgress((p) => {
  S.dl = { state: 'downloading', percent: p.percent, version: p.version };
  if (S.sheet === 'update') { openSheet(updateSheetHtml(updateResult)); bindUpdateSheet(); }
});


// ---------- Пасхалки с клавиатуры и игра «Убеги от РКН» ----------
const keyBuf = [];
const KONAMI = ['ArrowUp', 'ArrowUp', 'ArrowDown', 'ArrowDown', 'ArrowLeft', 'ArrowRight', 'ArrowLeft', 'ArrowRight', 'b', 'a'];
let runner = null; // { g, ov, canvas, last, raf }

document.addEventListener('keydown', (e) => {
  if (runner) { runnerKey(e); return; }
  const t = e.target;
  if (t && (t.tagName === 'INPUT' || t.tagName === 'TEXTAREA' || t.isContentEditable)) return;
  const k = e.key.length === 1 ? e.key.toLowerCase() : e.key;
  keyBuf.push(k);
  if (keyBuf.length > 12) keyBuf.shift();
  if (keyBuf.join('').endsWith('rkn')) { keyBuf.length = 0; openRunner(); return; }
  if (keyBuf.slice(-KONAMI.length).join(',') === KONAMI.join(',')) {
    keyBuf.length = 0;
    easter('konami', 'Код найден. Вы настоящий инженер.');
  }
});

function openRunner() {
  const g = window.Runner.createGame(Math.floor(Math.random() * 1000000) + 1);
  const ov = document.createElement('div');
  ov.className = 'runner';
  ov.innerHTML = `
    <div class="runner-head">
      <b>Убеги от РКН</b>
      <span id="rScore">0</span>
      <span class="muted">рекорд ${S.runnerBest || 0}</span>
      <button class="btn sm" id="rClose">Закрыть</button>
    </div>
    <canvas id="rCanvas" width="360" height="520"></canvas>
    <p class="muted" id="rHint">← → полосы · ↑ или пробел прыжок · Esc выход</p>`;
  document.body.appendChild(ov);
  runner = { g, ov, canvas: ov.querySelector('#rCanvas'), last: performance.now(), raf: 0 };
  ov.querySelector('#rClose').onclick = closeRunner;
  runner.raf = requestAnimationFrame(runnerLoop);
  easter('rkn', 'Игра «Убеги от РКН» открыта.');
}

function closeRunner() {
  if (!runner) return;
  cancelAnimationFrame(runner.raf);
  S.runnerBest = Math.max(S.runnerBest || 0, window.Runner.score(runner.g));
  runner.ov.remove();
  runner = null;
}

function runnerKey(e) {
  const r = runner;
  if (e.key === 'Escape') { closeRunner(); return; }
  if (r.g.over && (e.key === 'r' || e.key === 'R' || e.key === 'Enter')) {
    r.g = window.Runner.createGame(Math.floor(Math.random() * 1000000) + 1);
    r.last = performance.now();
    r.raf = requestAnimationFrame(runnerLoop);
    e.preventDefault();
    return;
  }
  if (e.key === 'ArrowLeft' || e.key === 'a') window.Runner.moveLane(r.g, -1);
  else if (e.key === 'ArrowRight' || e.key === 'd') window.Runner.moveLane(r.g, 1);
  else if (e.key === 'ArrowUp' || e.key === 'w' || e.key === ' ') window.Runner.jump(r.g);
  else return;
  e.preventDefault();
}

function runnerLoop(now) {
  if (!runner) return;
  const dt = Math.min(3, (now - runner.last) / 16.67);
  runner.last = now;
  window.Runner.step(runner.g, dt);
  drawRunner();
  document.getElementById('rScore').textContent = window.Runner.score(runner.g);
  if (runner.g.over) {
    document.getElementById('rHint').textContent = `Вас поймали. Очки: ${window.Runner.score(runner.g)}. R или Enter — ещё раз.`;
    drawRunner(true);
    return;
  }
  runner.raf = requestAnimationFrame(runnerLoop);
}

function drawRunner(over) {
  const c = runner.canvas.getContext('2d');
  const g = runner.g;
  const W = runner.canvas.width, H = runner.canvas.height;
  const laneW = 110, x0 = (W - laneW * 3) / 2, floorY = H - 80;
  c.fillStyle = '#120c1c'; c.fillRect(0, 0, W, H);
  c.fillStyle = '#211a36';
  for (let i = 0; i < 3; i++) c.fillRect(x0 + i * laneW + 4, 0, laneW - 8, H);
  // Разметка полос, движется со скоростью игры
  c.fillStyle = '#42366a';
  for (let y = (g.t * g.speed) % 40; y < H; y += 40) {
    c.fillRect(x0 + laneW - 2, y, 4, 20);
    c.fillRect(x0 + 2 * laneW - 2, y, 4, 20);
  }
  // Препятствия: z — расстояние до игрока
  const zToY = (z) => floorY - z * 12;
  for (const o of g.obstacles) {
    const y = zToY(o.z);
    const x = x0 + o.lane * laneW + 12;
    if (o.type === 'train') { c.fillStyle = '#7a7a86'; c.fillRect(x, y - 70, laneW - 24, 70); }
    else { c.fillStyle = '#d52b1e'; c.fillRect(x, y - 16, laneW - 24, 16); }
  }
  for (const p of g.pickups) {
    c.fillStyle = '#ffd700';
    c.beginPath();
    c.arc(x0 + p.lane * laneW + laneW / 2, zToY(p.z) - 20, 9, 0, Math.PI * 2);
    c.fill();
  }
  // Игрок
  const px = x0 + g.lane * laneW + 16;
  const py = floorY - 56 - g.y * 2;
  c.fillStyle = over ? '#f2b8b5' : '#d0bcff';
  c.fillRect(px, py, laneW - 32, 56);
  // «РКН» позади: погоня, блок у нижнего края
  c.fillStyle = '#b0140b';
  c.fillRect(0, H - 60, W, 60);
  c.fillStyle = '#ffd8e4';
  c.font = 'bold 22px sans-serif';
  c.fillText('РКН', 12, H - 22);
}

function runnerStyle() {
  const st = document.createElement('style');
  st.textContent = '.runner{position:fixed;inset:0;background:#000b;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:10px;z-index:70}.runner-head{display:flex;gap:14px;align-items:center;color:#e6e0e9}.runner canvas{background:#120c1c;border-radius:16px;max-width:90vw;max-height:70vh}';
  document.head.appendChild(st);
}
runnerStyle();

/** Порт занят: окно с выбором. */
function openPortDialog(busy) {
  S.sheet = 'port';
  const who = busy.owner ? `«${esc(busy.owner.name)}» (PID ${busy.owner.pid})` : 'неизвестная программа';
  openSheet(`
    <h2>Порт ${busy.port} занят</h2>
    <p class="muted">Порт занимает ${who}. Выберите, что сделать.</p>
    <div class="row" style="margin-top:14px;flex-direction:column;align-items:stretch">
      ${busy.owner ? `<button class="btn filled" data-port="kill">Завершить ${esc(busy.owner.name)} и включить Aether</button>` : ''}
      <button class="btn tonal" data-port="switch">Сменить порт и включить Aether</button>
      <button class="btn" data-port="cancel">Отмена</button>
    </div>
    <p class="muted" style="margin-top:12px">Смена порта сохраняется в настройках. Завершайте только те процессы, которые вы знаете.</p>`);
  document.querySelectorAll('[data-port]').forEach((b) => b.onclick = async () => {
    const action = b.dataset.port;
    closeSheet();
    if (action === 'cancel') { await act(() => call('port:resolve', { action })); return; }
    const r = await act(() => call('port:resolve', { action }), 'Aether запускается');
    if (r) render();
  });
}

function render() {
  maybeWhatsNew();
  if (!S.snap) return;
  applyTheme();
  renderBg();
  if (S.snap.aether.portBusy && S.sheet !== 'port') openPortDialog(S.snap.aether.portBusy);
  renderNav();
  const main = $('#main');
  const y = main.scrollTop;
  const announce = S.snap.announcement && localStorage.getItem('annHidden') !== S.snap.announcement
    ? `<div class="announce" role="status"><span class="ann-icon">📢</span><span class="ann-text">${esc(pickLang(S.snap.announcement)).replace(/\n/g, '<br>')}</span><button class="ann-hide" data-hide="1">Скрыть</button></div>`
    : '';
  main.innerHTML = announce + (S.page === 'aether' ? pageAether() : S.page === 'vanta' ? pageVanta() : pageSettings());
  const hideBtn = main.querySelector('[data-hide]');
  if (hideBtn) hideBtn.onclick = () => { localStorage.setItem('annHidden', S.snap.announcement); render(); };
  main.scrollTop = y;
  bindPage();
  tickUptime();
  if (S.page === 'vanta') loadQrPreview();
  if (S.overlay) renderOverlay();
}
async function loadQrPreview() {
  // QR создаётся только по запросу, здесь ничего не делаем
}

async function boot() {
  S.snap = await call('state:get');
  S.links = await call('links:get').catch(() => null);
  window.lb.onState((snap) => {
    S.snap = snap;
    checkCountEaster();
    render();
    if (window.refreshPersonalizePanel) window.refreshPersonalizePanel();
  });
  window.matchMedia('(prefers-color-scheme: dark)').addEventListener('change', render);
  window.addEventListener('resize', render);
  setInterval(tickUptime, 1000);
  window.lb.onAutopickProgress((p) => {
    const st = document.getElementById('apStatus');
    if (st) st.textContent = `${p.index}/${p.total}: ${p.title}`;
  });
  window.lb.onPyProgress((text) => { S.pyProgress = text; render(); });
  if (S.snap.settings.rememberTab && S.snap.settings.lastTab) S.page = S.snap.settings.lastTab;
  render();
  if (!S.snap.settings.onboarded) {
    S.onbStep = 0;
    openOverlay('onboarding');
  }
}

boot().catch((e) => {
  document.body.innerHTML = `<div style="padding:30px;color:#f2b8b5"><h2>Не удалось запустить интерфейс</h2><pre>${esc(e.message)}</pre></div>`;
});

let whatsNewChecked = false;
/** Показывает «Что нового» один раз после смены версии. На первом запуске ничего не показывает. */
async function maybeWhatsNew() {
  if (whatsNewChecked || !S.snap || !S.snap.version) return;
  whatsNewChecked = true;
  const ver = S.snap.version;
  const seen = localStorage.getItem('lastSeenWhatsNew');
  if (seen === ver) return;
  localStorage.setItem('lastSeenWhatsNew', ver);
  if (!seen) return;
  const text = (await call('whatsnew:get')) || 'Улучшения и исправления.';
  const box = document.createElement('div');
  box.style.cssText = 'position:fixed;inset:0;background:rgba(0,0,0,.5);display:flex;align-items:center;justify-content:center;z-index:999';
  box.innerHTML = `<div class="card" style="max-width:480px;padding:20px"><div class="title">Что нового в ${esc(ver)}</div><p style="white-space:pre-line">${esc(text)}</p><button class="btn tonal sm" id="wnOk">Понятно</button></div>`;
  document.body.appendChild(box);
  box.querySelector('#wnOk').onclick = () => box.remove();
}

/* Сегодняшняя статистика Aether, как на Android: сеансы, последний и суммарное время */
function todayCard() {
  const t = S.today;
  if (!t) return '';
  const last = t.last ? new Date(t.last).toTimeString().slice(0, 5) : '';
  const title = t.count ? `Сегодня · последний в ${last}` : 'Сегодня';
  const mins = Math.floor(t.totalSec / 60), h = Math.floor(mins / 60), m = mins % 60;
  const total = t.totalSec ? (h ? `Всего ${h} ч ${m} мин` : `Всего ${m} мин`) : '';
  const traffic = `↓ ${fmtBytes(t.rx || 0)} ↑ ${fmtBytes(t.tx || 0)}`;
  return `<div class="today-card"><div><div class="muted">${title}</div><b>${t.count} сеансов</b></div><div class="muted" style="text-align:right">${traffic}<br>${total}</div></div>`;
}

/** Байты в читаемый вид */
function fmtBytes(n) {
  const u = ['B', 'KB', 'MB', 'GB'];
  let i = 0, v = n;
  while (v >= 1024 && i < u.length - 1) { v /= 1024; i++; }
  return `${v.toFixed(i ? 1 : 0)} ${u[i]}`;
}
let todayKey = '';
async function refreshToday() {
  try {
    const t = await call('today:get');
    const k = JSON.stringify(t);
    if (k !== todayKey) { todayKey = k; S.today = t; if (S.page === 'aether') render(); }
  } catch (e) { /* ничего: попробуем в следующий раз */ }
}
setInterval(refreshToday, 15000);
refreshToday();

/* Настройки внешнего вида: на ПК живут в панели персонализации (как на Android) */
function appearanceHtml() {
  const st = S.snap.settings;
  const unlocked = st.easter.includes('tap');
  const pal = Object.entries(PALETTES).filter(([id]) => id !== 'midnight' || unlocked);
  return `
      <div class="muted">Палитра</div>${chipGroup('palette', pal.map(([id, p]) => [id, p.name]), st.palette)}
      <div class="muted" style="margin-top:12px">Форма кнопки питания</div>${chipGroup('powerShape', [['cookie', 'Печенье'], ['circle', 'Круг'], ['squircle', 'Квадрат'], ['flower', 'Цветок']], st.powerShape)}
      <div class="muted" style="margin-top:12px">Скругление</div>${chipGroup('cornerStyle', [[0, 'Мягкое'], [1, 'Выразительное'], [2, 'Максимум']], st.cornerStyle)}
      <div class="muted" style="margin-top:12px">Размер текста</div>${chipGroup('textScale', [[0.9, 'Компактный'], [1, 'Обычный'], [1.15, 'Крупный']], st.textScale)}
      <div class="muted" style="margin-top:12px">Тема</div>${chipGroup('theme', [['system', 'Системная'], ['light', 'Светлая'], ['dark', 'Тёмная'], ['amoled', 'Чёрная'], ['schedule', 'По времени']], st.theme)}
      <div class="muted" style="margin-top:12px">Компактный интерфейс</div>${chipGroup('compact', [['auto', 'Авто'], ['always', 'Всегда'], ['never', 'Никогда']], st.compact)}
      <div class="muted" style="margin-top:12px">Фигуры на фоне</div>${chipGroup('bgShape', [['cookie', 'Печенье'], ['flower', 'Цветок'], ['squircle', 'Квадрат'], ['circle', 'Круг'], ['none', 'Нет']], st.bgShape)}
      <div class="muted" style="margin-top:12px">Яркость фигур</div>${chipGroup('bgOpacity', [[0, 'Слабая'], [1, 'Средняя'], [2, 'Сильная']], st.bgOpacity)}
      <div style="margin-top:10px">
        ${setRow('Двигать фигуры на фоне', 'Медленное вращение', switchEl('sBgAnim', st.bgAnimate))}
        ${setRow('Подписи вкладок', '', switchEl('sLabels', st.showLabels))}
        ${setRow('Таймер на экране', 'Время работы Aether и Vanta', switchEl('sUptime', st.showUptime))}
        <div class="muted">Тема по сезону</div>${chipGroup('season', [['auto', 'Авто'], ['autumn', 'Осень'], ['winter', 'Зима'], ['default', 'Обычная']], st.season)}
${setRow('Дождь и снег', 'Эффекты сезона', chipGroup('effects', [['off', 'Выкл'], ['low', 'Слабо'], ['mid', 'Средне'], ['high', 'Сильно']], st.effects))}
${setRow('Экономия батареи', 'Выключает дождь и снег при заряде ниже 20%', switchEl('sBattery', st.batterySaver))}
${setRow('Меньше анимаций', 'Отключает вращение кнопки', switchEl('sReduce', st.reduceMotion))}`;
}

/* Подключает элементы внешнего вида внутри переданного корня (панель персонализации) */
window.bindAppearance = function (root) {
  root = root || document;
  root.querySelectorAll('.chips[data-key]:not([data-key="language"])').forEach((group) => group.querySelectorAll('.chip').forEach((chip) => chip.onclick = () => {
    const key = group.dataset.key;
    let v = chip.dataset.val;
    if (['cornerStyle', 'textScale', 'autoOffMinutes', 'bgOpacity'].includes(key)) v = Number(v);
    call('setting:set', { key, value: v }).then(() => render());
  }));
  const sw = (id, key) => {
    const el = root.querySelector(id);
    if (el) el.onchange = () => call('setting:set', { key, value: el.checked }).then(() => render());
  };
  sw('#sBgAnim', 'bgAnimate'); sw('#sLabels', 'showLabels'); sw('#sUptime', 'showUptime');
  sw('#sReduce', 'reduceMotion'); sw('#sBattery', 'batterySaver');
};
