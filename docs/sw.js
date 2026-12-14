// Service worker: offline support and a daily job check (Chrome on Android, installed app).
const CACHE = "gift-jobs-v1";
const FEED_URL = "https://raw.githubusercontent.com/companydhaval/gift-jobs-app/main/feed/jobs.json";
const SHELL = ["./", "index.html", "manifest.webmanifest", "icon-192.png", "icon-512.png", "privacy-policy.html"];

self.addEventListener("install", e => {
  e.waitUntil(caches.open(CACHE).then(c => c.addAll(SHELL)).then(() => self.skipWaiting()));
});
self.addEventListener("activate", e => {
  e.waitUntil(caches.keys().then(keys => Promise.all(keys.filter(k => k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim()));
});

// App pages: network first, fall back to cache when offline.
self.addEventListener("fetch", e => {
  const url = new URL(e.request.url);
  if (e.request.method !== "GET" || url.origin !== location.origin) return;
  e.respondWith(
    fetch(e.request).then(r => { const copy = r.clone(); caches.open(CACHE).then(c => c.put(e.request, copy)); return r; })
      .catch(() => caches.match(e.request).then(r => r || caches.match("index.html")))
  );
});

// Daily background check → notification about new jobs.
self.addEventListener("periodicsync", e => {
  if (e.tag === "check-jobs") e.waitUntil(checkJobs());
});

async function checkJobs() {
  const r = await fetch(FEED_URL + "?t=" + Date.now(), { cache: "no-store" });
  if (!r.ok) return;
  const data = await r.json();
  const ids = (data.jobs || []).map(j => j.id);
  const cache = await caches.open(CACHE);
  const prev = await cache.match("/__seen");
  await cache.put("/__seen", new Response(JSON.stringify(ids)));
  if (!prev) return;
  const seen = new Set(await prev.json());
  const fresh = (data.jobs || []).filter(j => !seen.has(j.id));
  if (!fresh.length) return;
  const title = fresh.length === 1 ? "New job: " + fresh[0].title : fresh.length + " new jobs added today";
  await self.registration.showNotification(title, {
    body: fresh.slice(0, 3).map(j => j.title).join(" • "),
    icon: "icon-192.png", badge: "icon-192.png", tag: "new-jobs",
  });
}

self.addEventListener("notificationclick", e => {
  e.notification.close();
  e.waitUntil(self.clients.matchAll({ type: "window" }).then(list => list[0] ? list[0].focus() : self.clients.openWindow("./")));
});
