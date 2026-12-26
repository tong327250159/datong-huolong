/* 大同攉龙 PWA Service Worker —— 离线缓存 */
const CACHE_NAME = 'huolon-v4';
const CORE_ASSETS = [
  './',
  './index.html',
  './style.css',
  './engine.js',
  './ai.js',
  './render.js',
  './audio.js',
  './app.js',
  './net.js',
  './manifest.json',
  './assets/icon.jpg'
];

self.addEventListener('install', (e) => {
  e.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(CORE_ASSETS))
  );
  self.skipWaiting();
});

self.addEventListener('activate', (e) => {
  e.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))
    )
  );
  self.clients.claim();
});

self.addEventListener('fetch', (e) => {
  // 联机请求不走缓存
  if (e.request.url.includes('peerjs') || e.request.url.includes('unpkg.com')) return;
  e.respondWith(
    caches.match(e.request).then((cached) => {
      return cached || fetch(e.request).then((resp) => {
        // 缓存新请求
        if (resp.status === 200 && e.request.method === 'GET') {
          const clone = resp.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(e.request, clone));
        }
        return resp;
      });
    })
  );
});
