'use strict';
// ===================== mapa (Leaflet + OpenStreetMap), ponto no mapa e favoritos =====================
async function carregarLeaflet() {
  if (window.L) return;
  const css = document.createElement('link'); css.rel = 'stylesheet'; css.href = 'https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/leaflet.min.css'; document.head.appendChild(css);
  await carregarScript('https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/leaflet.min.js');
}
function camadaOSM() {
  return L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', { maxZoom: 19, attribution: '© OpenStreetMap' });
}
const icEu = () => L.divIcon({ className: '', iconSize: [44, 44], iconAnchor: [22, 22], html: '<div class="m-eu"><i></i></div>' });
const icDest = () => L.divIcon({ className: '', iconSize: [30, 40], iconAnchor: [15, 40], html: '<div class="m-dest"></div>' });

// ---------- mapa da viagem ----------
const MV = { mapa: null, eu: null, dest: null, feito: null, reta: null, seguir: true };
async function montarMapaViagem(el) {
  await carregarLeaflet();
  const d = db.get('destino'); if (!d || !el.isConnected) return;
  const m = L.map(el, { zoomControl: false, attributionControl: true }).setView([d.la, d.lo], 12);
  camadaOSM().addTo(m);
  el.classList.toggle('noite', db.get('mapaNoite', true));
  MV.mapa = m; MV.seguir = true;
  MV.dest = L.marker([d.la, d.lo], { icon: icDest() }).addTo(m);
  MV.reta = L.polyline([], { color: '#ff7a59', weight: 3, opacity: 0.7, dashArray: '8 7' }).addTo(m);
  MV.feito = L.polyline([], { color: '#ffb547', weight: 5, lineCap: 'round' }).addTo(m);
  MV.eu = L.marker([d.la, d.lo], { icon: icEu() });
  m.on('dragstart', () => { MV.seguir = false; botoesMapa(); });
  botoesMapa();
  atualizarMapaViagem(true);
}
function botoesMapa() {
  const b = $('#mSeguir'); if (b) { b.classList.toggle('on', MV.seguir); b.textContent = MV.seguir ? '📍 Seguindo você' : '📍 Onde estou'; }
}
function atualizarMapaViagem(enquadrar) {
  const m = MV.mapa; if (!m || !m.getContainer().isConnected) return;
  const d = db.get('destino'); if (!d) return;
  if (V.pos) {
    MV.eu.setLatLng(V.pos); if (!m.hasLayer(MV.eu)) MV.eu.addTo(m);
    MV.reta.setLatLngs([V.pos, [d.la, d.lo]]);
    MV.feito.setLatLngs(V.rota || []);
    if (enquadrar) m.fitBounds(L.latLngBounds([V.pos, [d.la, d.lo]]).pad(0.25));
    else if (MV.seguir) m.panTo(V.pos);
  }
}
function htmlMapaViagem() {
  return `<div class="mapa-caixa"><div id="vmapa" class="mapa"></div>
    <div class="m-bt m-dir"><button id="mCheio" aria-label="Tela cheia">⤢</button><button id="mNoite" aria-label="Mapa escuro ou claro">${db.get('mapaNoite', true) ? '☀' : '☾'}</button></div>
    <div class="m-bt m-baixo"><button id="mSeguir" class="largo on">📍 Seguindo você</button><button id="mTrajeto" class="largo">🗺 Trajeto</button></div></div>`;
}
function ligarMapaViagem() {
  const el = $('#vmapa'); if (!el) return;
  montarMapaViagem(el);
  $('#mSeguir').onclick = () => { MV.seguir = true; botoesMapa(); if (V.pos && MV.mapa) MV.mapa.setView(V.pos, Math.max(MV.mapa.getZoom(), 14)); };
  $('#mTrajeto').onclick = () => { MV.seguir = false; botoesMapa(); atualizarMapaViagem(true); };
  $('#mNoite').onclick = () => { const n = !db.get('mapaNoite', true); db.set('mapaNoite', n); el.classList.toggle('noite', n); $('#mNoite').textContent = n ? '☀' : '☾'; };
  $('#mCheio').onclick = () => { const cx = el.closest('.mapa-caixa'); cx.classList.toggle('cheia'); $('#mCheio').textContent = cx.classList.contains('cheia') ? '✕' : '⤢'; setTimeout(() => MV.mapa && MV.mapa.invalidateSize(), 50); };
}

// ---------- escolher um ponto no mapa ----------
async function escolherNoMapa(aoEscolher) {
  const s = abrirSobre(`<div class="seletor">
    <div id="smapa" class="mapa noite-nao"></div>
    <div class="s-topo"><button class="voltar" id="sFechar" aria-label="Fechar">✕</button><input type="text" id="sBusca" placeholder="Buscar endereço ou lugar" enterkeyhint="search"></div>
    <div class="s-dica">Arraste o mapa até o 📍 ficar onde você vai descer</div>
    <div class="s-mira">📍</div>
    <div class="s-baixo"><button class="btn sec" id="sEu" style="width:auto;padding:0 16px">📍 Onde estou</button><button class="btn" id="sUsar">Usar este ponto</button></div>
  </div>`);
  s.style.padding = '0';
  await carregarLeaflet(); await carregarCidades();
  const d = db.get('destino');
  const m = L.map($('#smapa', s), { zoomControl: false }).setView(d ? [d.la, d.lo] : [-15.79, -47.88], d ? 15 : 5);
  camadaOSM().addTo(m);
  limpezas.push(() => m.remove());
  const irPraMim = () => navigator.geolocation && navigator.geolocation.getCurrentPosition((p) => m.setView([p.coords.latitude, p.coords.longitude], 16), () => toast('Não consegui sua localização'), { enableHighAccuracy: true, timeout: 10000 });
  if (!d) irPraMim();
  $('#sFechar', s).onclick = () => { s.style.padding = ''; fecharSobre(); };
  $('#sEu', s).onclick = irPraMim;
  $('#sBusca', s).onkeydown = async (e) => {
    if (e.key !== 'Enter') return; const q = e.target.value.trim(); if (!q) return;
    try {
      const c = m.getCenter();
      const r = await (await fetch(`https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=br&accept-language=pt-BR&viewbox=${c.lng - 1.5},${c.lat + 1.5},${c.lng + 1.5},${c.lat - 1.5}&q=${encodeURIComponent(q)}`)).json();
      if (r[0]) m.setView([+r[0].lat, +r[0].lon], 16); else toast('Não achei esse endereço. Tente com o nome da cidade junto.');
    } catch (er) { toast('Sem internet pra buscar agora'); }
  };
  $('#sUsar', s).onclick = async () => {
    const c = m.getCenter(); const b = $('#sUsar', s); b.disabled = true; b.textContent = 'Um segundo…';
    const perto = maisProxima(c.lat, c.lng);
    let nome = null;
    try {
      const r = await (await fetch(`https://nominatim.openstreetmap.org/reverse?format=json&zoom=17&accept-language=pt-BR&lat=${c.lat}&lon=${c.lng}`)).json();
      const a = r.address || {};
      const lugar = [r.name && r.name !== a.road ? r.name : null, a.road, a.suburb || a.neighbourhood].filter(Boolean).slice(0, 2).join(', ');
      const cidade = a.city || a.town || a.village || (perto && perto.n);
      nome = lugar ? `${lugar} · ${cidade}` : cidade;
    } catch (er) {}
    const dest = { n: (nome || `Ponto no mapa · ${perto ? perto.n : ''}`).slice(0, 48), u: perto ? perto.u : '', la: c.lat, lo: c.lng };
    s.style.padding = ''; fecharSobre(); aoEscolher(dest);
  };
}

// ---------- favoritos ----------
const ICONES_FAV = [['🏠', 'Casa'], ['💼', 'Trabalho'], ['🎓', 'Faculdade'], ['❤️', 'Amor'], ['👪', 'Família'], ['🏖️', 'Praia'], ['⭐', 'Outro']];
const favoritos = () => db.get('favoritos', []);
function htmlFavoritos() {
  const l = favoritos(); if (!l.length) return '';
  return `<div class="chips" style="margin-bottom:10px">${l.map((f, i) => `<button class="chip fav" data-fav="${i}"><b>${f.i} ${esc(f.nome)}</b><small>${esc(f.d.n.split(' · ')[0].slice(0, 22))}</small></button>`).join('')}</div>`;
}
function ligarFavoritos(aoEscolher) {
  document.querySelectorAll('[data-fav]').forEach((b) => {
    let t = 0;
    b.onpointerdown = () => { t = setTimeout(() => { t = -1; const f = favoritos()[+b.dataset.fav]; const mo = modal(`<h2>Tirar ${esc(f.i + ' ' + f.nome)} dos favoritos?</h2><button class="btn" id="fSim">Tirar</button><button class="btn sec" id="fNao">Cancelar</button>`);
      $('#fSim', mo).onclick = () => { db.set('favoritos', favoritos().filter((_, i) => i !== +b.dataset.fav)); mo.remove(); telaConfigViagem(); }; $('#fNao', mo).onclick = () => mo.remove(); }, 600); };
    b.onpointerup = b.onpointerleave = () => { if (t > 0) clearTimeout(t); };
    b.onclick = () => { if (t === -1) return; aoEscolher(favoritos()[+b.dataset.fav].d); };
  });
}
function salvarFavorito(dest) {
  let ic = ICONES_FAV[0];
  const mo = modal(`<h2>Salvar nos favoritos</h2><p class="mini">${esc(dest.n)} - ${esc(dest.u)}</p>
    <div class="chips">${ICONES_FAV.map(([e, n], i) => `<button class="chip ${i ? '' : 'on'}" data-ic="${i}">${e} ${n}</button>`).join('')}</div>
    <input type="text" id="fNome" maxlength="16" value="Casa"><button class="btn" id="fOk">Salvar</button>`);
  mo.querySelectorAll('[data-ic]').forEach((b) => b.onclick = () => {
    const nome = $('#fNome', mo); if (nome.value === ic[1] || !nome.value) nome.value = ICONES_FAV[+b.dataset.ic][1];
    ic = ICONES_FAV[+b.dataset.ic]; mo.querySelectorAll('[data-ic]').forEach((x) => x.classList.toggle('on', x === b));
  });
  $('#fOk', mo).onclick = () => { const nome = $('#fNome', mo).value.trim(); if (!nome) return;
    db.set('favoritos', [...favoritos().filter((f) => f.nome !== nome), { i: ic[0], nome, d: dest }].slice(-6)); mo.remove(); toast(`${ic[0]} ${nome} salvo nos favoritos`); telaConfigViagem(); };
}
