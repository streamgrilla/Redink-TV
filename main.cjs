'use strict';

const { app, BrowserWindow, shell, ipcMain } = require('electron');
const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.ico': 'image/x-icon',
  '.mp4': 'video/mp4',
  '.m4v': 'video/mp4',
  '.webm': 'video/webm',
  '.ogv': 'video/ogg',
  '.ogg': 'video/ogg'
};

app.setName('Redink TV - Redink Rewind 2026');

const APP_TITLE = 'Redink TV - Redink Rewind 2026';
const DISCORD_CONFIG_NAME = 'discord-rpc.json';
const DEFAULT_DISCORD_CLIENT_ID = '1588686221134274763';
const DISCORD_CLIENT_ID_PATTERN = /^\d{17,20}$/;
let DiscordRPC;
try {
  DiscordRPC = require('discord-rpc');
} catch (error) {
  console.warn('[Discord RPC] No se pudo cargar discord-rpc:', error.message);
}

let discordClient = null;
let discordReady = false;
let discordConnecting = false;
let discordRetryTimer = null;
let discordLastPresence = null;
let appIsQuitting = false;

function getDiscordConfigPath() {
  return path.join(app.getPath('userData'), DISCORD_CONFIG_NAME);
}

function ensureDiscordConfig() {
  const configPath = getDiscordConfigPath();
  try {
    fs.mkdirSync(path.dirname(configPath), { recursive: true });
    if (!fs.existsSync(configPath)) {
      fs.writeFileSync(configPath, JSON.stringify({
        clientId: DEFAULT_DISCORD_CLIENT_ID,
        note: 'Application ID configurado para Redink TV.'
      }, null, 2) + '\n', 'utf8');
    }
  } catch (error) {
    console.warn('[Discord RPC] No se pudo preparar la configuración:', error.message);
  }
  return configPath;
}

function getDiscordClientId() {
  const fromEnvironment = process.env.REDINK_DISCORD_CLIENT_ID;
  if (fromEnvironment && DISCORD_CLIENT_ID_PATTERN.test(fromEnvironment.trim())) {
    return fromEnvironment.trim();
  }

  try {
    const config = JSON.parse(fs.readFileSync(getDiscordConfigPath(), 'utf8'));
    const clientId = String(config.clientId || '').trim();
    return DISCORD_CLIENT_ID_PATTERN.test(clientId) ? clientId : DEFAULT_DISCORD_CLIENT_ID;
  } catch {
    return DEFAULT_DISCORD_CLIENT_ID;
  }
}

function formatPresenceTime(value) {
  if (!Number.isFinite(value) || value < 0) return '0:00';
  const total = Math.floor(value);
  const hours = Math.floor(total / 3600);
  const minutes = Math.floor((total % 3600) / 60);
  const seconds = total % 60;
  return hours > 0
    ? `${hours}:${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
    : `${minutes}:${String(seconds).padStart(2, '0')}`;
}

function scheduleDiscordReconnect() {
  if (appIsQuitting || discordRetryTimer) return;
  discordRetryTimer = setTimeout(() => {
    discordRetryTimer = null;
    connectDiscordRpc();
  }, 30000);
  discordRetryTimer.unref?.();
}

function connectDiscordRpc() {
  if (appIsQuitting || !DiscordRPC || discordConnecting || discordReady) return;
  const clientId = getDiscordClientId();
  if (!clientId) return;

  discordConnecting = true;
  const client = new DiscordRPC.Client({ transport: 'ipc' });
  discordClient = client;

  client.on('ready', () => {
    if (discordClient !== client || appIsQuitting) return;
    discordReady = true;
    discordConnecting = false;
    console.info('[Discord RPC] Conectado.');
    if (discordLastPresence) applyDiscordPresence(discordLastPresence);
  });

  client.on('disconnected', () => {
    if (discordClient !== client) return;
    console.info('[Discord RPC] Discord se desconectó; se intentará reconectar.');
    discordClient = null;
    discordReady = false;
    discordConnecting = false;
    scheduleDiscordReconnect();
  });

  client.on('error', error => {
    console.warn('[Discord RPC] Error:', error.message || error);
  });

  client.login({ clientId }).then(() => {
    if (discordClient === client && !discordReady) {
      discordReady = true;
      discordConnecting = false;
      if (discordLastPresence) applyDiscordPresence(discordLastPresence);
    }
  }).catch(error => {
    console.info('[Discord RPC] Discord no está disponible; se reintentará:', error.message);
    if (discordClient === client) discordClient = null;
    discordReady = false;
    discordConnecting = false;
    try { client.destroy(); } catch {}
    scheduleDiscordReconnect();
  });
}

async function applyDiscordPresence(presence) {
  if (!discordClient || !discordReady || appIsQuitting) return;

  const videoTitle = String(presence.videoTitle || 'Video').trim().slice(0, 110) || 'Video';
  const duration = Number.isFinite(presence.duration) && presence.duration > 0
    ? presence.duration : 0;
  const rawCurrentTime = Number.isFinite(presence.currentTime)
    ? Math.max(0, presence.currentTime) : 0;
  const currentTime = duration > 0 ? Math.min(rawCurrentTime, duration) : rawCurrentTime;
  const paused = Boolean(presence.paused);
  const currentText = formatPresenceTime(currentTime);
  const durationText = duration > 0 ? formatPresenceTime(duration) : '';

  // Discord displays details and state on separate lines. Its native
  // start/end timestamps then render a live elapsed/total playback clock,
  // without flooding the RPC connection with one update per second.
  const activity = {
    details: `Video: ${videoTitle}`.slice(0, 128),
    instance: false
  };

  if (duration > 0 && paused) {
    // While paused, timestamps would keep advancing. Freeze the progress
    // explicitly in the state line until playback resumes.
    activity.state = `${currentText} / ${durationText}`.slice(0, 128);
  } else if (duration > 0 && currentTime < duration) {
    // Set only the start timestamp: Discord counts up from the actual
    // playback position. The total duration remains visible on the state line.
    activity.state = `Total: ${durationText}`.slice(0, 128);
    activity.startTimestamp = new Date(Date.now() - currentTime * 1000);
  } else if (duration > 0) {
    activity.state = `${durationText} / ${durationText}`.slice(0, 128);
  } else if (paused && currentTime > 0) {
    // Metadata may not be ready yet. Show only the known position rather
    // than publishing a misleading "unknown duration" message.
    activity.state = currentText;
  }

  try {
    await discordClient.setActivity(activity);
  } catch (error) {
    console.warn('[Discord RPC] No se pudo actualizar la presencia:', error.message || error);
  }
}

function updateDiscordPresence(payload) {
  if (!payload || typeof payload !== 'object') {
    discordLastPresence = null;
    if (discordReady && discordClient) {
      discordClient.clearActivity().catch(error => {
        console.warn('[Discord RPC] No se pudo limpiar la presencia:', error.message || error);
      });
    }
    return;
  }
  const videoTitle = String(payload.videoTitle || '').trim().slice(0, 240);
  if (!videoTitle) {
    discordLastPresence = null;
    if (discordReady && discordClient) {
      discordClient.clearActivity().catch(error => {
        console.warn('[Discord RPC] No se pudo limpiar la presencia:', error.message || error);
      });
    }
    return;
  }

  discordLastPresence = {
    videoTitle,
    currentTime: Number(payload.currentTime),
    duration: Number(payload.duration),
    paused: Boolean(payload.paused)
  };

  if (!discordClient && !discordConnecting) connectDiscordRpc();
  if (discordReady) applyDiscordPresence(discordLastPresence);
}

let localServer;
let mainWindow;

function isInside(base, candidate) {
  const relative = path.relative(base, candidate);
  return relative === '' || (!relative.startsWith('..') && !path.isAbsolute(relative));
}

function createStaticServer() {
  const appRoot = app.getAppPath();
  const videoRoot = app.isPackaged
    ? path.join(process.resourcesPath, 'videos')
    : path.join(__dirname, 'videos');

  return http.createServer((request, response) => {
    if (request.method !== 'GET' && request.method !== 'HEAD') {
      response.writeHead(405, { Allow: 'GET, HEAD' });
      response.end();
      return;
    }

    let pathname;
    try {
      pathname = decodeURIComponent(new URL(request.url, 'http://127.0.0.1').pathname);
    } catch {
      response.writeHead(400);
      response.end('Bad request');
      return;
    }

    if (pathname === '/') pathname = '/index.html';

    let base = appRoot;
    let relative = pathname.startsWith('/') ? pathname.slice(1) : pathname;
    if (pathname === '/videos' || pathname.startsWith('/videos/')) {
      base = videoRoot;
      relative = pathname === '/videos' ? '' : pathname.slice('/videos/'.length);
    }

    const filePath = path.resolve(base, relative);
    if (!isInside(base, filePath)) {
      response.writeHead(403);
      response.end('Forbidden');
      return;
    }

    fs.stat(filePath, (statError, stat) => {
      if (statError || !stat.isFile()) {
        response.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
        response.end('Not found');
        return;
      }

      const size = stat.size;
      let start = 0;
      let end = Math.max(0, size - 1);
      let status = 200;

      const range = request.headers.range;
      if (range) {
        const match = /^bytes=(\d*)-(\d*)$/.exec(range.trim());
        if (!match || size === 0) {
          response.writeHead(416, {
            'Content-Range': `bytes */${size}`,
            'Accept-Ranges': 'bytes',
            'Content-Length': '0'
          });
          response.end();
          return;
        }

        const first = match[1];
        const last = match[2];
        if (!first) {
          const suffix = Number(last || 0);
          if (!Number.isSafeInteger(suffix) || suffix <= 0) {
            response.writeHead(416, { 'Content-Range': `bytes */${size}` });
            response.end();
            return;
          }
          start = Math.max(0, size - suffix);
          end = size - 1;
        } else {
          start = Number(first);
          end = last ? Number(last) : size - 1;
          if (!Number.isSafeInteger(start) || !Number.isSafeInteger(end) ||
              start >= size || end < start) {
            response.writeHead(416, { 'Content-Range': `bytes */${size}` });
            response.end();
            return;
          }
          end = Math.min(end, size - 1);
        }
        status = 206;
      }

      const length = size === 0 ? 0 : end - start + 1;
      const headers = {
        'Content-Type': MIME[path.extname(filePath).toLowerCase()] || 'application/octet-stream',
        'Content-Length': String(length),
        'Accept-Ranges': 'bytes',
        'Cache-Control': 'no-store',
        'X-Content-Type-Options': 'nosniff'
      };
      if (status === 206) headers['Content-Range'] = `bytes ${start}-${end}/${size}`;

      response.writeHead(status, headers);
      if (request.method === 'HEAD' || length === 0) {
        response.end();
        return;
      }

      const stream = fs.createReadStream(filePath, { start, end });
      stream.on('error', () => {
        if (!response.headersSent) response.writeHead(500);
        response.destroy();
      });
      response.on('close', () => stream.destroy());
      stream.pipe(response);
    });
  });
}

async function openApp() {
  localServer = createStaticServer();
  await new Promise((resolve, reject) => {
    localServer.once('error', reject);
    localServer.listen(0, '127.0.0.1', resolve);
  });

  const address = localServer.address();
  const appUrl = `http://127.0.0.1:${address.port}/`;

  mainWindow = new BrowserWindow({
    width: 1280,
    height: 820,
    minWidth: 480,
    minHeight: 360,
    backgroundColor: '#000000',
    title: 'Redink TV - Redink Rewind 2026',
    icon: path.join(__dirname, 'redink-icon.ico'),
    autoHideMenuBar: true,
    show: false,
    webPreferences: {
      nodeIntegration: false,
      contextIsolation: true,
      sandbox: true,
      preload: path.join(__dirname, 'preload.cjs')
    }
  });

  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    if (url.startsWith('https://')) shell.openExternal(url);
    return { action: 'deny' };
  });

  mainWindow.once('ready-to-show', () => mainWindow.show());
  mainWindow.on('closed', () => { mainWindow = null; });
  await mainWindow.loadURL(appUrl);
}

ipcMain.on('redink:discord-presence', (event, payload) => {
  if (!mainWindow || event.sender !== mainWindow.webContents) return;
  updateDiscordPresence(payload);
});

ipcMain.on('redink:discord-clear', event => {
  if (!mainWindow || event.sender !== mainWindow.webContents) return;
  updateDiscordPresence(null);
});

app.whenReady().then(() => {
  const configPath = ensureDiscordConfig();
  const clientId = getDiscordClientId();
  if (clientId) {
    connectDiscordRpc();
  } else {
    console.info('[Discord RPC] Configurá el Application ID en:', configPath);
  }
  return openApp();
}).catch(error => {
  console.error('No se pudo iniciar NEAVE TV:', error);
  app.quit();
});

app.on('activate', () => {
  if (BrowserWindow.getAllWindows().length === 0) openApp().catch(console.error);
});

app.on('before-quit', () => {
  appIsQuitting = true;
  if (discordRetryTimer) {
    clearTimeout(discordRetryTimer);
    discordRetryTimer = null;
  }
  if (localServer) localServer.close();

  const client = discordClient;
  discordClient = null;
  discordReady = false;
  if (client) {
    Promise.resolve(client.clearActivity())
      .catch(() => {})
      .finally(() => {
        try { client.destroy(); } catch {}
      });
  }
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
