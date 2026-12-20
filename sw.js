// Service worker: simpan apps & bunyi dalam telefon supaya boleh dibuka tanpa internet.
const CACHE = "waktu-solat-v8";
const ASSETS = [
  "./",
  "./index.html",
  "./manifest.webmanifest",
  "./icons/icon-192.png",
  "./icons/icon-512.png",
  "./icons/icon-maskable-512.png",
  "./icons/apple-touch-icon.png",
  "./sounds/notifikasi.mp3",
  "./sounds/azan.mp3",
  "./sounds/azan_subuh.mp3"
];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE).then((cache) =>
      Promise.all(ASSETS.map((url) => cache.add(url).catch(() => null)))
    ).then(() => self.skipWaiting())
  );
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k !== CACHE).map((k) => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener("fetch", (event) => {
  const req = event.request;
  if (req.method !== "GET") return;
  const url = new URL(req.url);
  // Jadual waktu solat & fon: ambil dari internet, apps sendiri simpan salinan jadual.
  if (url.origin !== self.location.origin) return;

  // Halaman lain (contoh halaman muat turun /pasang/): terus dari internet, jangan simpan sebagai apps.
  const scopePath = new URL(self.registration.scope).pathname;
  if (req.mode === "navigate" && url.pathname !== scopePath && url.pathname !== scopePath + "index.html") return;

  // Halaman utama: cuba versi terbaru dahulu, guna simpanan jika tiada internet.
  if (req.mode === "navigate") {
    event.respondWith(
      fetch(req).then((res) => {
        const copy = res.clone();
        caches.open(CACHE).then((c) => c.put("./index.html", copy));
        return res;
      }).catch(() => caches.match("./index.html"))
    );
    return;
  }

  // Ikon & bunyi: guna simpanan dahulu.
  event.respondWith(
    caches.match(req).then((hit) => hit || fetch(req).then((res) => {
      if (res.ok && !req.headers.has("range")) {
        const copy = res.clone();
        caches.open(CACHE).then((c) => c.put(req, copy));
      }
      return res;
    }))
  );
});
