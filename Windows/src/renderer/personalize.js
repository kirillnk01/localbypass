/* Персонализация на ПК — как на Android: полноэкранный экран.
   Сверху заголовок и «+», в центре карточка-предпросмотр с кнопкой включения и элементами,
   снизу панель «Настройки» (разворачивается). Элементы: перетаскивание, щипок, колесо, обрезка, удержание. */
(function () {
  const KEY = 'lbElements', WKEY = 'lbWallpaper', MAX_FILE = 1.5 * 1024 * 1024;
  let els = [];
  let selected = null, cropId = null, expanded = false, menuOpen = false;
  try { els = JSON.parse(localStorage.getItem(KEY) || '[]'); } catch (e) { els = []; }

  const css = document.createElement('style');
  css.textContent = `
    #personalizePanel { position:fixed; inset:0; z-index:1000; display:none; overflow:auto; background:var(--bg,#120d1f); color:var(--on,#eee); }
    #personalizePanel .pz-wrap { max-width:960px; margin:0 auto; padding:22px 24px 28px; box-sizing:border-box; }
    #personalizePanel .pz-head { display:flex; align-items:center; gap:12px; }
    #personalizePanel .pz-head .pz-title { flex:1; }
    #personalizePanel .pz-title h2 { margin:0; font-size:26px; font-weight:700; }
    #personalizePanel .pz-title p { margin:4px 0 0; opacity:.75; }
    #personalizePanel .pz-stage { position:relative; height:46vh; min-height:280px; margin-top:18px; border-radius:28px; overflow:hidden; background:var(--sch,#2a2040) center/cover no-repeat; }
    #personalizePanel .pz-cookie { position:absolute; left:50%; top:50%; transform:translate(-50%,-50%); pointer-events:none; z-index:1; }
    #personalizePanel .pz-cookie .power { cursor:default; }
    #personalizePanel .pz-caption { opacity:.75; font-size:13px; margin:10px 4px 0; }
    #personalizePanel .pz-sheet { margin-top:16px; border-radius:28px; background:var(--sc,#1f1830); padding:16px 20px; }
    #personalizePanel .pz-sheet-row { display:flex; align-items:center; gap:12px; }
    #personalizePanel .pz-sheet-row .pz-sheet-title { flex:1; font-size:16px; font-weight:600; }
    #personalizePanel button:not(.chip):not(.btn):not(.power) { background:rgba(255,255,255,.08); color:#eee; border:1px solid rgba(255,255,255,.28); border-radius:999px; padding:6px 14px; font:inherit; cursor:pointer; }
    #personalizePanel button:not(.chip):not(.btn):not(.power):hover { background:rgba(255,255,255,.16); }
    #personalizePanel .pz-plus { width:46px; height:46px; border-radius:50% !important; border:0 !important; background:var(--primary,#9b8cff) !important; color:#fff !important; font-size:26px; line-height:1; padding:0 !important; }
    #personalizePanel hr { border:0; border-top:1px solid rgba(255,255,255,.15); }
    #personalizePanel .pz-section { margin:18px 0 8px; font-size:13px; letter-spacing:.04em; text-transform:uppercase; opacity:.7; }
    #personalizePanel .pz-label { margin:10px 0 6px; font-size:13px; opacity:.75; }
    #personalizePanel .pz-tools { display:flex; flex-wrap:wrap; gap:8px; margin:6px 0; }
    #personalizePanel .pz-editor { background:rgba(255,255,255,.05); border-radius:18px; padding:12px 14px; margin:8px 0; }
    #personalizePanel .pz-editor-title { font-weight:600; margin-bottom:6px; }
    #personalizePanel .pz-list { display:flex; flex-direction:column; gap:6px; }
    #personalizePanel .pz-row { display:flex; align-items:center; gap:12px; width:100%; text-align:left; background:rgba(255,255,255,.04) !important; border:1px solid transparent !important; border-radius:16px !important; padding:6px 10px !important; }
    #personalizePanel .pz-row.on { border-color:var(--primary,#9b8cff) !important; background:rgba(155,140,255,.14) !important; }
    #personalizePanel .pz-thumb { width:40px; height:40px; border-radius:10px; object-fit:cover; flex:none; display:inline-flex; align-items:center; justify-content:center; }
    #personalizePanel .pz-txt { background:rgba(255,255,255,.1); font-weight:700; }
    #personalizePanel .pz-name { flex:1; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
    #personalizePanel .pz-meta { opacity:.6; font-size:12px; }
    #personalizePanel .pz-swatch { width:30px; height:30px; border-radius:50% !important; border:2px solid rgba(255,255,255,.4) !important; padding:0 !important; cursor:pointer; }
    #personalizePanel .chip.pressed { background:var(--primary,#9b8cff); color:#fff; }
    #personalizePanel .pz-hint { opacity:.7; font-size:14px; }
  `;
  document.head.appendChild(css);

  const panel = document.createElement('div');
  panel.id = 'personalizePanel';
  panel.innerHTML = `
    <div class="pz-wrap">
      <div class="pz-head">
        <div class="pz-title"><h2>Персонализация</h2><p>Настройте главный экран</p></div>
        <div id="pzActions" style="display:flex;align-items:center;gap:10px"></div>
      </div>
      <div class="pz-stage" id="pzStage"></div>
      <div class="pz-caption">Так будет выглядеть главный экран. Нажмите элемент, чтобы выбрать.</div>
      <div class="pz-sheet" id="pzSheet"></div>
      <input type="file" accept="image/*" id="pFile" style="display:none">
      <input type="file" accept="image/*" id="wFile" style="display:none">
    </div>`;
  document.body.appendChild(panel);
  const stage = panel.querySelector('#pzStage');
  const actions = panel.querySelector('#pzActions');
  const sheet = panel.querySelector('#pzSheet');

  /* Слой элементов: в обычном режиме — на весь экран за интерфейсом, в персонализации — внутри карточки-предпросмотра */
  const layer = document.createElement('div');
  layer.id = 'elementsLayer';
  document.body.prepend(layer);

  const editing = () => document.body.classList.contains('personalizing');
  const save = () => { try { localStorage.setItem(KEY, JSON.stringify(els)); } catch (e) { alert('Не хватает места для картинок. Выберите картинку поменьше.'); } };
  const uid = () => String(Date.now()) + Math.random().toString(36).slice(2, 6);
  const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const clamp = (v, a, b) => Math.min(b, Math.max(a, v));
  const cropOf = (el) => el.crop || { x: 0.5, y: 0.5, z: 1 };
  const area = () => ({ w: layer.clientWidth || innerWidth, h: layer.clientHeight || innerHeight });

  /* Многоугольник печенья для обрезки фото (та же форма, что у кнопки включения) */
  function cookiePolygon(bumps) {
    const pts = [];
    for (let i = 0; i < 120; i++) {
      const t = (i / 120) * Math.PI * 2;
      const r = 0.44 + 0.05 * Math.cos(bumps * t);
      pts.push(`${(50 + 100 * r * Math.cos(t)).toFixed(2)}% ${(50 + 100 * r * Math.sin(t)).toFixed(2)}%`);
    }
    return `polygon(${pts.join(',')})`;
  }

  function applyWallpaper() {
    const w = localStorage.getItem(WKEY);
    document.body.style.backgroundImage = w ? `url("${w}")` : '';
    document.body.style.backgroundSize = w ? 'cover' : '';
    document.body.style.backgroundPosition = w ? 'center' : '';
    stage.style.backgroundImage = w ? `url("${w}")` : '';
  }

  function renderLayer() {
    const on = editing();
    layer.style.cssText = on
      ? 'position:absolute;inset:0;z-index:2;pointer-events:auto;overflow:hidden'
      : 'position:fixed;inset:0;z-index:-1;pointer-events:none;overflow:hidden';
    layer.innerHTML = '';
    let defs = '';
    const a = area();
    for (const el of els) {
      const d = document.createElement('div');
      d.dataset.id = el.id;
      const sel = selected === el.id, crop = cropId === el.id;
      d.style.cssText = `position:absolute;left:${el.x * 100}%;top:${el.y * 100}%;opacity:${el.alpha || 1};cursor:${crop ? 'grab' : 'move'};user-select:none;touch-action:none;` +
        (el.kind !== 'photo' && (sel || crop) ? `outline:2px ${crop ? 'dashed' : 'solid'} var(--primary,#9b8cff);outline-offset:4px;` : '');
      if (el.kind === 'photo') {
        const c = cropOf(el);
        d.style.width = el.size + 'px';
        d.style.height = el.size + 'px';
        // Свечение, как у кнопки включения; форма — та же векторная фигура, что у кнопки
        d.style.filter = `drop-shadow(0 0 ${sel ? 8 : 12}px color-mix(in srgb, var(--primary,#9b8cff) ${sel ? 75 : 45}%, transparent))`;
        const sid = 'pzc-' + el.id;
        const shapePath = typeof shapeD === 'function' ? shapeD(el.shape || 'cookie') : '';
        defs += `<clipPath id="${sid}" clipPathUnits="objectBoundingBox"><path transform="scale(0.005)" d="${shapePath}"/></clipPath>`;
        d.innerHTML = `<div style="position:absolute;inset:0;overflow:hidden;clip-path:url(#${sid})"><img src="${el.src}" draggable="false" style="width:100%;height:100%;object-fit:cover;object-position:${c.x * 100}% ${c.y * 100}%;transform:scale(${c.z});transform-origin:center;pointer-events:none"></div>`;
      } else {
        d.style.fontSize = Math.round(el.size / 3) + 'px';
        d.style.fontWeight = '700';
        d.style.color = el.color || 'var(--primary,#9b8cff)';
        d.style.whiteSpace = 'nowrap';
        d.textContent = el.text;
      }
      bindElement(d, el);
      layer.appendChild(d);
    }
    layer.insertAdjacentHTML('afterbegin', `<svg width="0" height="0" style="position:absolute">${defs}</svg>`);
    return a;
  }

  /* Касания: все активные указатели. Два пальца на элементе — щипок меняет размер. */
  const pointers = new Map();
  let pinch = null;
  const pointerDist = () => { const v = [...pointers.values()]; return v.length < 2 ? 0 : Math.hypot(v[0].x - v[1].x, v[0].y - v[1].y); };
  function applySizeLive(node, el) {
    node.style.width = el.size + 'px';
    node.style.height = el.size + 'px';
    if (el.kind !== 'photo') node.style.fontSize = Math.round(el.size / 3) + 'px';
  }

  function bindElement(node, el) {
    let timer = null, moved = false, start = null;
    node.addEventListener('dblclick', (e) => {
      if (!editing() || el.kind !== 'photo') return;
      e.stopPropagation();
      cropId = cropId === el.id ? null : el.id;
      selected = el.id;
      refresh();
    });
    node.addEventListener('pointerdown', (e) => {
      if (!editing()) return;
      pointers.set(e.pointerId, { x: e.clientX, y: e.clientY });
      node.setPointerCapture(e.pointerId);
      if (pointers.size === 2 && !pinch) {
        clearTimeout(timer);
        start = null;
        pinch = { id: el.id, startDist: pointerDist() || 1, startSize: el.size };
        selected = el.id;
        return;
      }
      if (pointers.size > 1) return;
      if (cropId && cropId !== el.id) cropId = null;
      selected = el.id; moved = false;
      const c = cropOf(el);
      start = { x: e.clientX, y: e.clientY, ex: el.x, ey: el.y, cx: c.x, cy: c.y, crop: cropId === el.id };
      if (!start.crop) timer = setTimeout(() => { if (!moved && !pinch) { els = els.filter((x) => x.id !== el.id); save(); selected = null; cropId = null; refresh(); } }, 650);
    });
    node.addEventListener('pointermove', (e) => {
      if (pointers.has(e.pointerId)) pointers.set(e.pointerId, { x: e.clientX, y: e.clientY });
      if (pinch && pinch.id === el.id && pointers.size >= 2) {
        el.size = Math.min(400, Math.max(40, Math.round(pinch.startSize * (pointerDist() / pinch.startDist))));
        applySizeLive(node, el);
        return;
      }
      if (!start || pinch) return;
      const dx = e.clientX - start.x, dy = e.clientY - start.y;
      if (start.crop) {
        const c = cropOf(el), span = el.size * c.z;
        el.crop = { ...c, x: clamp(start.cx - dx / span, 0, 1), y: clamp(start.cy - dy / span, 0, 1) };
        renderLayer();
        return;
      }
      if (Math.abs(dx) + Math.abs(dy) > 4) { moved = true; clearTimeout(timer); }
      if (!moved) return;
      const a = area();
      el.x = clamp(start.ex + dx / a.w, 0, 0.95);
      el.y = clamp(start.ey + dy / a.h, 0, 0.95);
      node.style.left = el.x * 100 + '%';
      node.style.top = el.y * 100 + '%';
    });
    const endPointer = (e) => {
      pointers.delete(e.pointerId);
      clearTimeout(timer);
      if (pinch) {
        if (pointers.size < 2) { pinch = null; save(); refresh(); }
        return;
      }
      if (start && start.crop) save();
      else if (start && moved) save();
      else if (start && !moved) { selected = selected === el.id ? null : el.id; refresh(); }
      start = null;
    };
    node.addEventListener('pointerup', endPointer);
    node.addEventListener('pointercancel', endPointer);
    node.addEventListener('wheel', (e) => {
      if (!editing()) return;
      e.preventDefault();
      const f = e.deltaY < 0 ? 1.08 : 0.92;
      if (cropId === el.id) {
        const c = cropOf(el);
        el.crop = { ...c, z: clamp(c.z * f, 1, 3) };
      } else {
        el.size = Math.min(400, Math.max(40, Math.round(el.size * f)));
      }
      save();
      refresh();
    }, { passive: false });
  }

  function addElement(item) { els.push(item); save(); selected = item.id; refresh(); }
  function readImage(file, cb) {
    if (!file) return;
    if (file.size > MAX_FILE) { alert('Картинка больше 1.5 МБ. Выберите поменьше.'); return; }
    const r = new FileReader();
    r.onload = () => cb(r.result);
    r.readAsDataURL(file);
  }

  /* Привязка кнопок: шапка, панель, редактор, список */
  function bindButtons(root) {
    root.querySelectorAll('[data-act]').forEach((b) => b.onclick = () => act(b.dataset.act, b.dataset.id, b.dataset.val));
  }

  /* Правая часть шапки: «+», «Готово» */
  function renderActions() {
    actions.innerHTML = `
      <button class="pz-plus" data-act="toggleMenu" title="Добавить">+</button>
      <button data-act="close">Готово</button>
      ${menuOpen ? '<div style="display:flex;gap:8px;margin-left:8px"><button data-act="addPhoto">Фото</button><button data-act="addText">Текст</button></div>' : ''}`;
    bindButtons(actions);
  }

  const SHAPES = [['cookie', 'Печенье'], ['circle', 'Круг'], ['squircle', 'Квадрат'], ['flower', 'Цветок']];
  const COLORS = ['#9b8cff', '#ff8fb1', '#7fd8a8', '#ffd166', '#ffffff'];

  /* Нижняя панель «Настройки»: список элементов, редактор выбранного, внешний вид */
  function renderSheet() {
    const sel = els.find((x) => x.id === selected);
    const row = (el) => `<button class="pz-row ${selected === el.id ? 'on' : ''}" data-act="select" data-id="${el.id}">
        ${el.kind === 'photo' ? `<img src="${el.src}" class="pz-thumb" draggable="false">` : '<span class="pz-thumb pz-txt">Aa</span>'}
        <span class="pz-name">${el.kind === 'photo' ? 'Фото' : esc(el.text)}</span>
        <span class="pz-meta">${Math.round(el.size)} px</span></button>`;
    const editor = sel ? `
      <div class="pz-editor">
        <div class="pz-editor-title">Выбрано: ${sel.kind === 'photo' ? 'фото' : 'текст'}</div>
        <div class="pz-tools">
          <button data-act="smaller" data-id="${sel.id}">−</button>
          <button data-act="bigger" data-id="${sel.id}">+</button>
          <button data-act="opacity" data-id="${sel.id}">Прозрачность ${Math.round((sel.alpha || 1) * 100)}%</button>
          <button data-act="front" data-id="${sel.id}">Наверх</button>
          <button data-act="copy" data-id="${sel.id}">Копия</button>
          <button data-act="del" data-id="${sel.id}">Удалить</button>
        </div>
        ${sel.kind === 'photo' ? `
          <div class="pz-label">Форма</div>
          <div class="pz-tools">${SHAPES.map(([v, l]) => `<button class="chip${(sel.shape || 'cookie') === v ? ' pressed' : ''}" data-act="shape" data-id="${sel.id}" data-val="${v}">${l}</button>`).join('')}</div>
          <div class="pz-tools"><button data-act="resetCrop" data-id="${sel.id}">Сбросить обрезку</button></div>` : `
          <div class="pz-label">Цвет текста</div>
          <div class="pz-tools">${COLORS.map((c) => `<button class="pz-swatch" style="background:${c}" data-act="color" data-id="${sel.id}" data-val="${c}" aria-label="${c}"></button>`).join('')}</div>
          <div class="pz-tools"><button data-act="editText" data-id="${sel.id}">Изменить текст</button></div>`}
      </div>` : '<p class="pz-hint">Нажмите элемент в списке или на карточке, чтобы его настроить.</p>';
    sheet.innerHTML = `
      <div class="pz-sheet-row">
        <div class="pz-sheet-title">Настройки</div>
        <button data-act="toggleSettings">${expanded ? 'Свернуть все настройки' : 'Развернуть все настройки'}</button>
      </div>
      ${expanded ? `
        <div class="pz-section">Внешний вид</div>
        <div>${window.appearanceHtml ? window.appearanceHtml() : ''}</div>
        <div class="pz-section">Элементы на экране</div>
        ${editor}
        <div class="pz-list">${els.map(row).join('') || '<p class="pz-hint">Пока пусто. Нажмите «+» вверху, чтобы добавить фото или текст.</p>'}</div>
        <div class="pz-section">Обои и сброс</div>
        <div class="pz-tools"><button data-act="wallpaper">Обои</button><button data-act="noWallpaper">Убрать обои</button><button data-act="reset">Сбросить элементы и обои</button></div>` : ''}`;
    bindButtons(sheet);
    if (window.bindAppearance) window.bindAppearance(sheet);
  }

  /* Кнопка включения в центре карточки: та же, что на странице Aether, без действия и без id */
  function placeCookie() {
    if (stage.querySelector('.pz-cookie')) return;
    const wrap = document.createElement('div');
    wrap.className = 'pz-cookie';
    wrap.innerHTML = window.power ? window.power('OFF', false).replace(' id="power"', '') : '';
    stage.prepend(wrap);
  }

  function act(name, id, val) {
    if (name === 'close') { closePersonalize(); return; }
    if (name === 'toggleMenu') { menuOpen = !menuOpen; renderActions(); return; }
    if (name === 'toggleSettings') { expanded = !expanded; renderSheet(); return; }
    if (name === 'select') { selected = selected === id ? null : id; refresh(); return; }
    if (name === 'addPhoto') { menuOpen = false; return panel.querySelector('#pFile').click(); }
    if (name === 'addText') { menuOpen = false; const t = prompt('Текст на экране (до 60 символов):'); if (t && t.trim()) addElement({ id: uid(), kind: 'text', x: 0.2, y: 0.4, size: 150, text: t.trim().slice(0, 60), alpha: 1, color: COLORS[0] }); return; }
    if (name === 'wallpaper') return panel.querySelector('#wFile').click();
    if (name === 'noWallpaper') { localStorage.removeItem(WKEY); applyWallpaper(); refresh(); return; }
    if (name === 'reset') { if (confirm('Удалить все элементы и обои?')) { els = []; localStorage.removeItem(WKEY); selected = null; cropId = null; save(); applyWallpaper(); refresh(); } return; }
    const el = els.find((x) => x.id === id);
    if (!el) return;
    if (name === 'bigger') el.size = Math.min(400, el.size + 20);
    else if (name === 'smaller') el.size = Math.max(40, el.size - 20);
    else if (name === 'opacity') el.alpha = el.alpha > 0.7 ? 0.6 : el.alpha > 0.4 ? 0.3 : 1;
    else if (name === 'copy') els.push({ ...el, id: uid(), x: Math.min(0.9, el.x + 0.05), y: Math.min(0.9, el.y + 0.05) });
    else if (name === 'del') { els = els.filter((x) => x.id !== id); selected = null; cropId = null; }
    else if (name === 'front') { els = els.filter((x) => x.id !== id).concat([el]); }
    else if (name === 'shape') el.shape = val;
    else if (name === 'color') el.color = val;
    else if (name === 'resetCrop') el.crop = { x: 0.5, y: 0.5, z: 1 };
    else if (name === 'editText') { const t = prompt('Текст на экране (до 60 символов):', el.text); if (t && t.trim()) el.text = t.trim().slice(0, 60); }
    save(); refresh();
  }

  function refresh() { renderLayer(); if (panel.style.display !== 'none') { renderActions(); renderSheet(); } }

  function openPersonalize() {
    document.body.classList.add('personalizing');
    panel.style.display = 'block';
    placeCookie();
    stage.prepend(layer);
    applyWallpaper();
    refresh();
    const fi = panel.querySelector('#pFile'), wi = panel.querySelector('#wFile');
    fi.onchange = (e) => readImage(e.target.files[0], (src) => addElement({ id: uid(), kind: 'photo', x: 0.3, y: 0.3, size: 150, shape: 'cookie', alpha: 1, crop: { x: 0.5, y: 0.5, z: 1 }, src }));
    wi.onchange = (e) => readImage(e.target.files[0], (src) => {
      try { localStorage.setItem(WKEY, src); applyWallpaper(); refresh(); } catch (err) { alert('Обои слишком большие для хранения. Выберите картинку поменьше.'); }
    });
  }

  function closePersonalize() {
    document.body.classList.remove('personalizing');
    panel.style.display = 'none';
    selected = null; cropId = null; menuOpen = false;
    document.body.prepend(layer);
    renderLayer();
  }

  window.openPersonalize = openPersonalize;
  window.refreshPersonalizePanel = () => { if (panel.style.display !== 'none') { renderActions(); renderSheet(); } };
  window.addEventListener('keydown', (e) => {
    if (!editing()) return;
    if (e.key === 'Escape') { if (cropId) { cropId = null; refresh(); } else closePersonalize(); return; }
    if (e.key === 'Enter' && cropId) { cropId = null; refresh(); return; }
    if ((e.key === 'Delete' || e.key === 'Backspace') && selected && !cropId) { els = els.filter((x) => x.id !== selected); selected = null; save(); refresh(); }
  });
  window.addEventListener('resize', () => { if (editing()) renderLayer(); });

  /* Элементы и обои входят в резервную копию вместе с настройками */
  window.lbBackupExtra = () => ({ elements: els, wallpaper: localStorage.getItem(WKEY), language: localStorage.getItem('lbLang') || 'auto' });
  window.lbApplyBackupExtra = (ex) => {
    if (Array.isArray(ex.elements)) { els = ex.elements; save(); }
    if (typeof ex.wallpaper === 'string' && ex.wallpaper) {
      try { localStorage.setItem(WKEY, ex.wallpaper); } catch (e) { alert('Обои из копии слишком большие для хранения.'); }
    }
    applyWallpaper();
    if (ex.language && ['auto', 'ru', 'en'].includes(ex.language)) {
      localStorage.setItem('lbLang', ex.language);
      if (window.applyLang) window.applyLang();
      if (window.sendLang) window.sendLang();
    }
    refresh();
    if (typeof render === 'function') render();
  };

  

  applyWallpaper();
  renderLayer();
})();
