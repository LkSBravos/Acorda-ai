// Guarda o app pra funcionar sem internet
const VERSAO = 'acordaai-web-10';
const ARQUIVOS = ['./', 'index.html', 'app.css', 'core.js', 'viagem.js', 'leitura.js', 'estante.js', 'gato.js', 'trem.js', 'mapa.js', 'libre_baskerville.ttf', 'novidades.js', 'jogos.js', 'municipios.csv', 'icone-180.png', 'icone-192.png', 'manifest.json'];
self.addEventListener('install', (e) => { e.waitUntil(caches.open(VERSAO).then((c) => c.addAll(ARQUIVOS))); self.skipWaiting(); });
self.addEventListener('activate', (e) => { e.waitUntil(caches.keys().then((ks) => Promise.all(ks.filter((k) => k !== VERSAO).map((k) => caches.delete(k))))); self.clients.claim(); });
self.addEventListener('fetch', (e) => {
  const url = new URL(e.request.url);
  if (e.request.method !== 'GET' || url.pathname.endsWith('config.json') || url.hostname.endsWith('workers.dev')) return;
  // primeiro a rede (pra pegar atualizações), e o cache se estiver sem internet
  e.respondWith(fetch(e.request).then((r) => {
    if (r.ok && (url.origin === location.origin || url.hostname.includes('cdnjs') || url.hostname.includes('gstatic') || url.hostname.includes('googleapis'))) {
      const c = r.clone(); caches.open(VERSAO).then((cc) => cc.put(e.request, c));
    }
    return r;
  }).catch(() => caches.match(e.request)));
});
