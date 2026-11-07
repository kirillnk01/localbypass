'use strict';
const fs = require('node:fs');
const { EventEmitter } = require('node:events');
const { run, waitPort, directEnv } = require('./proc');
const { tgLink } = require('./link');

/**
 * Vanta на десктопе: прокси tg-ws-proxy (Flowseal), запускается как python -m proxy.tg_ws_proxy.
 * Telegram Desktop на этом же компьютере подключается по ссылке tg://proxy.
 */
class Vanta extends EventEmitter {
  constructor({ tgwsDir, log, sessions, store, notify, getPython }) {
    super();
    this.tgwsDir = tgwsDir;
    this.log = log;
    this.sessions = sessions;
    this.store = store;
    this.notify = notify || (() => {});
    this.getPython = getPython || null;
    this.status = 'OFF';
    this.since = 0;
    this.error = null;
    this.child = null;
    this.userStopped = false;
  }

  snapshot() {
    return { status: this.status, since: this.since, error: this.error };
  }

  setStatus(status, error = null) {
    this.status = status;
    this.error = error;
    this.emit('change', this.snapshot());
  }

  link() {
    return tgLink(this.store.get('vantaPort'), this.store.get('vantaSecret'));
  }

  async start({ port, secret, dcIp = '149.154.167.220' }) {
    if (this.status === 'ON' || this.status === 'STARTING') return;
    this.userStopped = false;
    if (!fs.existsSync(`${this.tgwsDir}/proxy`)) {
      return this.fail('Не найдена папка tg-ws-proxy (см. resources/tg-ws-proxy/README.md).');
    }
    const py = (this.getPython ? this.getPython() : this.store.get('pythonPath')) || 'python3';
    const pyArgs = py === 'py' ? ['-3'] : [];
    const args = [...pyArgs, '-m', 'proxy.tg_ws_proxy', '--host', '127.0.0.1', '--port', String(port),
      '--secret', secret, '--dc-ip', `2:${dcIp}`, '--dc-ip', `4:${dcIp}`];
    this.setStatus('STARTING');
    this.log.info('Vanta', `запуск прокси на порту ${port}`);
    this.child = run(py, args, {
      cwd: this.tgwsDir,
      env: directEnv(),
      onLine: (line) => this.log.info('tg-ws', line),
      onExit: (code) => this.onChildExit(code),
    });
    const ok = await waitPort(port, 6000);
    if (!ok) {
      this.killChild();
      return this.fail('Прокси не запустился. Проверьте Python и зависимости (см. resources/tg-ws-proxy/README.md), либо порт занят.');
    }
    this.since = Date.now();
    this.log.info('Vanta', 'работает');
    this.setStatus('ON');
  }

  async stop() {
    this.userStopped = true;
    if (this.status === 'OFF') return;
    this.setStatus('STOPPING');
    this.killChild();
    if (this.since) this.sessions.append({ kind: 'vanta', start: this.since, end: Date.now() });
    this.since = 0;
    this.log.info('Vanta', 'остановлен');
    this.setStatus('OFF');
  }

  onChildExit(code) {
    if (this.userStopped) return;
    if (this.status !== 'ON' && this.status !== 'STARTING') return;
    this.fail(`Прокси завершился неожиданно (код ${code}).`);
  }

  fail(message) {
    this.log.error('Vanta', message);
    this.killChild();
    if (this.since) this.sessions.append({ kind: 'vanta', start: this.since, end: Date.now() });
    this.since = 0;
    this.setStatus('ERROR', message);
    if (this.store.get('notifyErrors')) this.notify('Vanta не работает', message);
    return false;
  }

  killChild() {
    if (this.child) {
      try { this.child.kill(); } catch (_) { /* уже завершён */ }
      this.child = null;
    }
  }
}

module.exports = { Vanta };
