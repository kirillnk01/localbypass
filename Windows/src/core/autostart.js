'use strict';
// Автозапуск на Linux: файл ~/.config/autostart/localbypass.desktop (стандарт XDG).
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');

const FILE = path.join(os.homedir(), '.config', 'autostart', 'localbypass.desktop');

/** Текст .desktop-файла. execPath — путь к AppImage (или к программе). */
function desktopEntry(execPath) {
  const escaped = String(execPath).replace(/"/g, '\\"');
  return ['[Desktop Entry]', 'Type=Application', 'Name=LocalBypass', 'Comment=Обход блокировок и прокси для Telegram',
    `Exec="${escaped}"`, 'Icon=localbypass', 'Terminal=false', 'X-GNOME-Autostart-enabled=true', ''].join('\n');
}

function setAutostart(on, execPath) {
  if (on) {
    fs.mkdirSync(path.dirname(FILE), { recursive: true });
    fs.writeFileSync(FILE, desktopEntry(execPath));
  } else {
    try { fs.unlinkSync(FILE); } catch (_) { /* файла не было */ }
  }
}

module.exports = { setAutostart, desktopEntry, FILE };
