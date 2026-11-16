'use strict';
/* Обои и фото-элементы в резервной копии. Формат совпадает с Android: images, wallpaper, elements. */
const path = require('path');

const DATA_RE = /^data:([^;]+);base64,(.*)$/;
const extFor = (mime) => (mime && mime.includes('png') ? 'png' : mime && mime.includes('webp') ? 'webp' : 'jpg');
const mimeFor = (name) => (name.endsWith('.png') ? 'image/png' : name.endsWith('.webp') ? 'image/webp' : 'image/jpeg');

/** Из данных интерфейса (data-URL) → поля копии в формате Android */
function toAndroidMedia(extra) {
  if (!extra || typeof extra !== 'object') return {};
  const images = {};
  let wallpaper = '';
  const wm = typeof extra.wallpaper === 'string' ? DATA_RE.exec(extra.wallpaper) : null;
  if (wm) { wallpaper = `wallpaper.${extFor(wm[1])}`; images[wallpaper] = wm[2]; }
  const elements = [];
  for (const el of Array.isArray(extra.elements) ? extra.elements : []) {
    const item = {
      id: String(el.id), kind: el.kind === 'text' ? 'text' : 'photo',
      x: Number(el.x) || 0, y: Number(el.y) || 0, size: Math.round(Number(el.size) || 150),
      shape: el.shape === 'circle' ? 'circle' : 'cookie', text: el.text || '', alpha: Number(el.alpha) || 1, path: '',
    };
    if (item.kind === 'photo') {
      const m = typeof el.src === 'string' ? DATA_RE.exec(el.src) : null;
      if (!m) continue;
      item.path = `elem_${item.id}.${extFor(m[1])}`;
      images[item.path] = m[2];
    }
    elements.push(item);
  }
  return { images, wallpaper, elements };
}

/** Из копии (формат Android) → данные интерфейса (data-URL). null, если медиа нет. */
function fromAndroidMedia(obj) {
  if (!obj || typeof obj !== 'object') return null;
  if (!obj.images && !obj.elements && !obj.wallpaper) return null;
  const images = obj.images || {};
  const dataUrl = (name) => (images[name] ? `data:${mimeFor(name)};base64,${images[name]}` : null);
  const wallpaper = obj.wallpaper ? dataUrl(obj.wallpaper) : null;
  const elements = [];
  for (const e of Array.isArray(obj.elements) ? obj.elements : []) {
    if (e.kind === 'text') {
      elements.push({ id: String(e.id), kind: 'text', x: e.x, y: e.y, size: e.size, text: e.text || '', alpha: e.alpha || 1 });
      continue;
    }
    const src = e.path ? dataUrl(path.basename(e.path)) : null;
    if (!src) continue;
    elements.push({
      id: String(e.id), kind: 'photo', x: e.x, y: e.y, size: e.size,
      shape: e.shape === 'circle' ? 'circle' : 'cookie', alpha: e.alpha || 1,
      crop: { x: 0.5, y: 0.5, z: 1 }, src,
    });
  }
  return { wallpaper, elements };
}

module.exports = { toAndroidMedia, fromAndroidMedia };
