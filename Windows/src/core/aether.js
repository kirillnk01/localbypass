'use strict';
const fs = require('node:fs');
const { EventEmitter } = require('node:events');
const { run, portOpen } = require('./proc');
const { portOwner } = require('./portowner');
const traffic = require('./traffic');

/**
 * Aether на десктопе: ByeDPI как SOCKS5-прокси на 127.0.0.1:port и (опционально) системный прокси.
 * Статусы те же, что в Android: OFF, STARTING, ON, STOPPING, ERROR.
 */
class Aether extends EventEmitter {
  constructor({ bin, port = 1080, log, sessions, sysproxy, store, notify }) {
    super();
    this.bin = bin;
    this.port = port;
    this.log = log;
    this.sessions = sessions;
    this.sysproxy = sysproxy;
    this.store = store;
    this.notify = notify || (() => {});
    this.status = 'OFF';
    this.since = 0;
    this.error = null;
    this.child = null;
    this.userStopped = false;
    this.retries = 0;
    this.retryTimer = null;
    this.lastArgs = '';
    this.portBusy = null; // { port, owner: { pid, name } | null }, если порт занят
  }

  snapshot() {
    return { status: this.status, since: this.since, error: this.error, portBusy: this.portBusy };
  }

  clearPortBusy() {
    this.portBusy = null;
    this.emit('change', this.snapshot());
  }

  setStatus(status, error = null) {
    this.status = status;
    this.error = error;
    this.emit('change', this.snapshot());
  }

  async start(args) {
    if (this.status === 'ON' || this.status === 'STARTING') return;
    this.userStopped = false;
    this.lastArgs = args;
    clearTimeout(this.retryTimer);
    
    if (!fs.existsSync(this.bin)) {
      return this.fail('Не найден ciadpi. Положите его в папку bin (см. bin/README.md).', false);
    }
    
    // Если порт уже слушает старый процесс или другая программа, новый ByeDPI не запустится (код 255),
    // а проверка «порт открыт» ошибочно сочла бы Aether запущенным. Поэтому сначала проверяем порт.
    if (await portOpen(this.port)) {
      const owner = await portOwner(this.port);
      this.portBusy = { port: this.port, owner };
      const who = owner ? `процессом «${owner.name}» (PID ${owner.pid})` : 'другой программой';
      return this.fail(`Порт ${this.port} занят ${who}.`, false);
    }
    
    this.setStatus('STARTING');
    this.log.info('Aether', `запуск ByeDPI: ${args}`);
    
    // --- ФИКС: Фильтруем флаги, которые удалили в новых версиях ciadpi ---
    // Новые версии ByeDPI не знают опций -S и -Y и завершаются с ошибкой "unknown option"
    const UNSUPPORTED_FLAGS = ['-S', '--drop-sack', '-Y'];
    const cleanArgs = args.split(/\s+/).filter(arg => arg && !UNSUPPORTED_FLAGS.includes(arg));
    
    const argv = ['--ip', '127.0.0.1', '--port', String(this.port), ...cleanArgs];
    
    const recent = [];
    let exitCode = null;
    this.child = run(this.bin, argv, {
      onLine: (line) => {
        recent.push(line);
        if (recent.length > 5) recent.shift();
        this.log.info('ByeDPI', line);
      },
      onExit: (code) => {
        exitCode = code;
        this.onChildExit(code);
      },
    });
    
    // Ждём либо открытия порта нашим процессом, либо его завершения
    const deadline = Date.now() + 5000;
    while (Date.now() < deadline && exitCode === null) {
      if (await portOpen(this.port)) break;
      await new Promise((r) => setTimeout(r, 150));
    }
    if (exitCode === null) await new Promise((r) => setTimeout(r, 300));
    
    const last = recent.filter(Boolean).slice(-1)[0] || 'без вывода';
    if (exitCode !== null) {
      return this.fail(`ByeDPI завершился с кодом ${exitCode}: ${last}`, false);
    }
    if (!(await portOpen(this.port))) {
      this.killChild();
      return this.fail(`ByeDPI не открыл порт ${this.port}. Последняя строка: ${last}`, false);
    }
    
    if (this.store.get('systemProxy')) {
      try {
        await this.sysproxy.enableSocks(this.port);
      } catch (e) {
        this.log.error('Proxy', `системный прокси не настроен: ${e.message}`);
      }
    }
    this.since = Date.now();
    this.trafficFrom = traffic.counters();
    this.retries = 0;
    this.log.info('Aether', 'работает');
    this.setStatus('ON');
  }

  async stop() {
    clearTimeout(this.retryTimer);
    this.userStopped = true;
    if (this.status === 'OFF') return;
    this.setStatus('STOPPING');
    await this.sysproxy.disable();
    this.killChild();
    this.recordSession();
    this.since = 0;
    this.log.info('Aether', 'остановлен');
    this.setStatus('OFF');
  }

  onChildExit(code) {
    if (this.userStopped) return;
    if (this.status === 'STARTING') return; // завершение при запуске обрабатывает start()
    if (this.status !== 'ON' && this.status !== 'STARTING') return;
    this.recordSession();
    this.since = 0;
    this.child = null;
    const msg = `ByeDPI завершился неожиданно (код ${code}).`;
    this.log.error('Aether', msg);
    this.fail(msg, true);
  }

  fail(message, retryable) {
    this.log.error('Aether', message);
    this.killChild();
    this.setStatus('ERROR', message);
    if (this.store.get('notifyErrors')) this.notify('Aether не работает', message);
    if (retryable && this.store.get('autoReconnect') && this.retries < 3 && !this.userStopped) {
      this.retries += 1;
      this.log.info('Reconnect', `попытка ${this.retries} из 3 через ${3 * this.retries} с`);
      this.retryTimer = setTimeout(() => {
        if (!this.userStopped) this.start(this.lastArgs);
      }, 3000 * this.retries);
    }
    return false;
  }

  killChild() {
    if (this.child) {
      try { this.child.kill(); } catch (_) { /* уже завершён */ }
      this.child = null;
    }
  }

  recordSession() {
    if (!this.since) return;
    this.sessions.append({ kind: 'aether', start: this.since, end: Date.now(), ...traffic.delta(this.trafficFrom, traffic.counters()) });
    this.trafficFrom = null;
  }
}

module.exports = { Aether };