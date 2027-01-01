'use strict';

const { contextBridge, ipcRenderer } = require('electron');

function normalizePresence(value) {
  if (!value || typeof value !== 'object') return null;
  const videoTitle = String(value.videoTitle || '').trim().slice(0, 240);
  if (!videoTitle) return null;

  const currentTime = Number(value.currentTime);
  const duration = Number(value.duration);
  return {
    videoTitle,
    currentTime: Number.isFinite(currentTime) && currentTime >= 0 ? currentTime : 0,
    duration: Number.isFinite(duration) && duration > 0 ? duration : 0,
    paused: Boolean(value.paused)
  };
}

contextBridge.exposeInMainWorld('redinkDiscord', {
  update(value) {
    const payload = normalizePresence(value);
    if (payload) ipcRenderer.send('redink:discord-presence', payload);
    else ipcRenderer.send('redink:discord-clear');
  },
  clear() {
    ipcRenderer.send('redink:discord-clear');
  }
});
