'use strict';
const { spawn } = require('node:child_process');
const net = require('node:net');

/** Запуск внешнего процесса без оболочки: аргументы передаются массивом, без инъекций. */
/** Окружение для внутренних процессов: прямое соединение, без системного SOCKS. */
function directEnv() {
  return { ...process.env, NO_PROXY: '*', no_proxy: '*' };
}

function run(cmd, args, { cwd, onLine, onExit, env } = {}) {
  const child = spawn(cmd, args, { cwd, windowsHide: true, shell: false, env: env || process.env });
  const pipe = (stream) => {
    let buf = '';
    stream.on('data', (chunk) => {
      buf += chunk.toString('utf8');
      let i;
      while ((i = buf.indexOf('\n')) >= 0) {
        const line = buf.slice(0, i).replace(/\r$/, '');
        buf = buf.slice(i + 1);
        if (line && onLine) onLine(line);
      }
    });
  };
  if (child.stdout) pipe(child.stdout);
  if (child.stderr) pipe(child.stderr);
  child.on('exit', (code, signal) => onExit && onExit(code, signal));
  child.on('error', (err) => onLine && onLine(`ошибка запуска: ${err.message}`));
  return child;
}

/** Ждём, пока порт начнёт принимать подключения. */
function waitPort(port, timeoutMs = 5000, host = '127.0.0.1') {
  const deadline = Date.now() + timeoutMs;
  return new Promise((resolve) => {
    const attempt = () => {
      const sock = net.connect({ port, host, timeout: 300 });
      sock.once('connect', () => { sock.destroy(); resolve(true); });
      const retry = () => {
        sock.destroy();
        if (Date.now() > deadline) resolve(false);
        else setTimeout(attempt, 150);
      };
      sock.once('error', retry);
      sock.once('timeout', retry);
    };
    attempt();
  });
}

/** Есть ли кто-то, кто слушает порт, прямо сейчас (одна попытка). */
function portOpen(port, host = '127.0.0.1', timeoutMs = 300) {
  return new Promise((resolve) => {
    const sock = net.connect({ port, host, timeout: timeoutMs });
    sock.once('connect', () => { sock.destroy(); resolve(true); });
    sock.once('error', () => { sock.destroy(); resolve(false); });
    sock.once('timeout', () => { sock.destroy(); resolve(false); });
  });
}

module.exports = { run, waitPort, portOpen, directEnv };
