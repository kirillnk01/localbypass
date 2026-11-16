'use strict';
const net = require('node:net');

/**
 * Проверка сайта через SOCKS5 на 127.0.0.1:port (SOCKS5 CONNECT).
 * Возвращает миллисекунды или null, если сайт не открылся.
 */
function probeSocks(host, targetPort = 443, socksPort = 1080, timeoutMs = 8000) {
  return new Promise((resolve) => {
    const started = Date.now();
    const sock = net.connect({ port: socksPort, host: '127.0.0.1', timeout: timeoutMs });
    let stage = 0;
    let buf = Buffer.alloc(0);
    const done = (ok) => {
      sock.destroy();
      resolve(ok ? Date.now() - started : null);
    };
    sock.on('timeout', () => done(false));
    sock.on('error', () => done(false));
    sock.on('connect', () => sock.write(Buffer.from([0x05, 0x01, 0x00])));
    sock.on('data', (chunk) => {
      buf = Buffer.concat([buf, chunk]);
      if (stage === 0 && buf.length >= 2) {
        if (buf[0] !== 0x05 || buf[1] !== 0x00) return done(false);
        buf = buf.subarray(2);
        const hb = Buffer.from(host, 'ascii');
        const req = Buffer.concat([
          Buffer.from([0x05, 0x01, 0x00, 0x03, hb.length]), hb,
          Buffer.from([(targetPort >> 8) & 0xff, targetPort & 0xff]),
        ]);
        sock.write(req);
        stage = 1;
      }
      if (stage === 1 && buf.length >= 4) {
        done(buf[1] === 0x00);
      }
    });
  });
}

module.exports = { probeSocks };
