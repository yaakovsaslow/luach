// Keeps a copy on the phone so the calendar opens without internet. Online, the newest version is used.
const C = 'luach-19', FILES = ['./', 'zips.js', 'manifest.webmanifest', 'luach-180.png', 'luach-192.png'];
self.addEventListener('install', e => { self.skipWaiting(); e.waitUntil(caches.open(C).then(c => c.addAll(FILES))); });
self.addEventListener('activate', e => e.waitUntil(self.clients.claim()));
self.addEventListener('fetch', e => {
  if (e.request.method !== 'GET') return;
  e.respondWith((async () => {
    const c = await caches.open(C), page = e.request.mode === 'navigate', key = page ? './' : e.request;
    // always ask the site whether the page changed, so an update shows the first time
    const net = fetch(page ? new Request('./', { cache: 'no-cache' }) : e.request).then(r => { if (r.ok || r.type === 'opaque') c.put(key, r.clone()); return r; });
    const old = await c.match(key);
    if (!old) return net;
    net.catch(() => {});
    return Promise.race([net.catch(() => old), new Promise(ok => setTimeout(() => ok(old), 2500))]);
  })());
});
