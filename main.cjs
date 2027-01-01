'use strict';

const { app, BrowserWindow, shell } = require('electron');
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
      sandbox: true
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

app.whenReady().then(openApp).catch(error => {
  console.error('No se pudo iniciar NEAVE TV:', error);
  app.quit();
});

app.on('activate', () => {
  if (BrowserWindow.getAllWindows().length === 0) openApp().catch(console.error);
});

app.on('before-quit', () => {
  if (localServer) localServer.close();
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
