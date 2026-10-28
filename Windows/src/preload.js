'use strict';
const { contextBridge, ipcRenderer } = require('electron');

// Разрешённые каналы. Всё остальное отклоняется.
const CHANNELS = new Set([
  'state:get', 'aether:toggle', 'aether:next', 'config:set', 'config:save', 'config:delete',
  'config:favorite', 'vanta:toggle', 'vanta:link', 'vanta:regenerate', 'vanta:telegram',
  'setting:set', 'stats:get', 'today:get', 'stats:csv', 'history:get', 'history:clear', 'logs:get', 'logs:clear',
  'diag:get', 'whatsnew:get', 'lang:set', 'backup:export', 'backup:import', 'settings:reset', 'update:check', 'update:install',
  'probe:run', 'app:about', 'shell:open', 'py:status', 'py:install', 'links:get', 'port:resolve', 'update:download', 'autopick:run', 'autopick:cancel',
]);

contextBridge.exposeInMainWorld('lb', {
  call(channel, payload) {
    if (!CHANNELS.has(channel)) return Promise.reject(new Error(`Канал закрыт: ${channel}`));
    return ipcRenderer.invoke(channel, payload);
  },
  onAutopickProgress(fn) {
    const listener = (_e, p) => fn(p);
    ipcRenderer.on('autopick:progress', listener);
    return () => ipcRenderer.removeListener('autopick:progress', listener);
  },
  onUpdateProgress(fn) {
    const listener = (_e, p) => fn(p);
    ipcRenderer.on('update:progress', listener);
    return () => ipcRenderer.removeListener('update:progress', listener);
  },
  onPyProgress(fn) {
    const listener = (_e, text) => fn(text);
    ipcRenderer.on('py:progress', listener);
    return () => ipcRenderer.removeListener('py:progress', listener);
  },
  onState(fn) {
    const listener = (_e, state) => fn(state);
    ipcRenderer.on('state:changed', listener);
    return () => ipcRenderer.removeListener('state:changed', listener);
  },
});
