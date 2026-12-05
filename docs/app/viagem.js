'use strict';
// ===================== VIAGEM (com a tela ligada) =====================
let cidades = null;
async function carregarCidades() {
  if (cidades) return cidades;
  const t = await (await fetch('municipios.csv')).text();
  cidades = t.trim().split('\n').slice(1).map((l) => { const p = l.split(';'); return { n: p[0], u: p[1], la: +p[2], lo: +p[3], k: norm(p[0] + ' ' + p[1]) }; });
  return cidades;
}
function maisProxima(la, lo) {
  let melhor = null, d = 1e9; const c = Math.cos((la * Math.PI) / 180);
  for (const x of cidades) { const dx = (x.lo - lo) * c, dy = x.la - la, v = dx * dx + dy * dy; if (v < d) { d = v; melhor = x; } }
  return melhor;
}

const V = { ativa: false, watch: null, lock: null, hist: [], dist: null, ini: null, eta: null, vel: null, cidade: null, alarme: false, motivo: '', semSinal: false, ultimo: 0, ultCidade: 0, bip: null };

function desenharIlustracao(cv) {
  const dpr = devicePixelRatio || 1, w = cv.clientWidth * dpr, h = cv.clientHeight * dpr;
  cv.width = w; cv.height = h; const x = cv.getContext('2d');
  const g = x.createLinearGradient(0, 0, 0, h); g.addColorStop(0, mix(ceu.topo, '#ffffff', 0.08)); g.addColorStop(1, ceu.base);
  x.fillStyle = g; x.fillRect(0, 0, w, h);
  if (ceu.estrelas > 0.05) { let s = 7; const r = () => (s = (s * 16807) % 2147483647) / 2147483647; for (let i = 0; i < 26; i++) { x.fillStyle = `rgba(255,255,255,${(0.25 + r() * 0.6) * ceu.estrelas})`; x.beginPath(); x.arc(r() * w, r() * h * 0.55, (1 + r() * 2) * dpr * 0.6, 0, 7); x.fill(); } }
  if (ceu.sol != null) {
    const sx = w * (0.12 + 0.76 * ceu.sol), sy = h * (0.62 - 0.42 * Math.sin(Math.PI * ceu.sol)), q = Math.min(1, Math.abs(ceu.sol - 0.5) * 2);
    const cor = mix('#fff3c4', '#ff9a52', q); x.fillStyle = cor + '30'; x.beginPath(); x.arc(sx, sy, h * 0.2, 0, 7); x.fill(); x.fillStyle = cor; x.beginPath(); x.arc(sx, sy, h * 0.11, 0, 7); x.fill();
  } else { x.fillStyle = '#fff1cc'; x.beginPath(); x.arc(w * 0.82, h * 0.24, h * 0.13, 0, 7); x.fill(); x.fillStyle = ceu.topo; x.beginPath(); x.arc(w * 0.85, h * 0.2, h * 0.12, 0, 7); x.fill(); }
  x.fillStyle = mix(ceu.base, '#0b1026', 0.35); x.beginPath(); x.moveTo(0, h * 0.7); x.bezierCurveTo(w * 0.25, h * 0.48, w * 0.45, h * 0.62, w * 0.65, h * 0.55); x.bezierCurveTo(w * 0.8, h * 0.5, w * 0.92, h * 0.58, w, h * 0.54); x.lineTo(w, h); x.lineTo(0, h); x.fill();
  x.fillStyle = mix(ceu.base, '#0b1026', 0.6); x.beginPath(); x.moveTo(0, h * 0.82); x.bezierCurveTo(w * 0.3, h * 0.68, w * 0.6, h * 0.8, w, h * 0.7); x.lineTo(w, h); x.lineTo(0, h); x.fill();
  x.strokeStyle = '#ffb547'; x.lineWidth = 2.5 * dpr; x.setLineDash([10 * dpr, 12 * dpr]); x.beginPath(); x.moveTo(w * 0.06, h * 0.95); x.bezierCurveTo(w * 0.35, h * 0.7, w * 0.45, h * 0.98, w * 0.72, h * 0.7); x.stroke(); x.setLineDash([]);
  const px = w * 0.72, py = h * 0.7, r = 11 * dpr; x.fillStyle = '#ffb547'; x.beginPath(); x.moveTo(px, py); x.bezierCurveTo(px - r, py - r * 1.4, px - r, py - r * 2.9, px, py - r * 2.9); x.bezierCurveTo(px + r, py - r * 2.9, px + r, py - r * 1.4, px, py); x.fill();
  x.fillStyle = '#0b1026'; x.beginPath(); x.arc(px, py - r * 1.95, r * 0.42, 0, 7); x.fill();
}

ABAS.viagem = function () { if (V.ativa) return telaEmViagem(); telaConfigViagem(); };

function telaConfigViagem() {
  const destino = db.get('destino'), modo = db.get('modo', { tempo: true, min: 10, dist: false, km: 5 });
  const h = new Date().getHours(); const saud = h >= 5 && h < 12 ? 'Bom dia' : h < 18 && h >= 12 ? 'Boa tarde' : 'Boa noite';
  const t = $('#tela');
  t.innerHTML = `<div class="pilha">
    <div class="linha"><div class="cresce"><div class="mini">${saud}</div><h1>Acorda Aí</h1></div></div>
    <div class="ilus"><canvas id="ilus"></canvas><p>Durma na viagem.<br>A gente te acorda.</p></div>
    <div class="aviso">📱 <b>No iPhone, o alarme só funciona com a tela ligada e o app aberto.</b> Deixe o celular no carregador, com o brilho baixo. No Android, o app funciona com a tela bloqueada.</div>
    <div class="card"><h2>Pra onde você vai?</h2><div id="dest"></div></div>
    <div class="card"><h2>Quando te acordar</h2>
      ${troca('tTempo', 'Pelo tempo que falta', 'Calculado pela velocidade média real da viagem', modo.tempo)}
      ${modo.tempo ? chips([5, 10, 15, 20, 30].map((m) => [String(m), m + ' min']), String(modo.min), 'min') : ''}
      ${troca('tDist', 'Pela distância', `Quando faltar ${modo.km} km`, modo.dist)}
      ${modo.dist ? `<input type="range" id="rkm" min="1" max="40" value="${modo.km}" style="width:100%;accent-color:#ffb547">` : ''}
      <div class="mini">Segurança extra: sempre toca quando faltar 1 km.</div>
    </div>
    ${cardAvisoHtml()}
    <button class="btn" id="iniciar" ${destino ? '' : 'disabled'}>${destino ? 'Iniciar viagem ➜' : 'Escolha o destino'}</button>
  </div>`;
  desenharIlustracao($('#ilus'));
  ligarCardAviso();
  const salvar = (m) => { db.set('modo', m); telaConfigViagem(); };
  $('#tTempo').onclick = () => salvar({ ...modo, tempo: !modo.tempo });
  $('#tDist').onclick = () => salvar({ ...modo, dist: !modo.dist });
  t.querySelectorAll('[data-min]').forEach((b) => b.onclick = () => salvar({ ...modo, min: +b.dataset.min }));
  const rk = $('#rkm'); if (rk) rk.onchange = () => salvar({ ...modo, km: +rk.value });
  const caixa = $('#dest');
  if (destino) {
    const ponto = destino.n.includes(' · ');
    caixa.innerHTML = `<div class="destino"><div class="cresce"><strong>${esc(destino.n.split(' · ')[0])}</strong><span class="mini">${esc(ponto ? destino.n.split(' · ')[1] + ' - ' + destino.u : destino.u)}</span></div><button class="voltar" id="favEste" aria-label="Salvar nos favoritos">⭐</button><button class="voltar" id="trocar" aria-label="Trocar destino">✕</button></div>`;
    $('#trocar').onclick = () => { db.set('destino', null); telaConfigViagem(); };
    $('#favEste').onclick = () => salvarFavorito(destino);
  } else {
    caixa.innerHTML = `${htmlFavoritos()}<input type="text" id="busca" placeholder="Digite a cidade de destino" autocomplete="off"><div id="res"></div>
      <button class="ponto-mapa" id="pontoMapa"><span>🗺️</span><span class="cresce"><b>Escolher um ponto no mapa</b><small>Bairro, rua, rodoviária, a casa de alguém…</small></span><b style="color:var(--sol)">›</b></button>`;
    const usar = (dd) => { db.set('destino', dd); telaConfigViagem(); };
    ligarFavoritos(usar);
    $('#pontoMapa').onclick = () => escolherNoMapa(usar);
    const busca = $('#busca'), res = $('#res');
    busca.oninput = async () => {
      const q = norm(busca.value); if (q.length < 2) { res.innerHTML = ''; return; }
      await carregarCidades();
      const comeca = cidades.filter((c) => c.k.startsWith(q)).sort((a, b) => a.n.length - b.n.length);
      const contem = cidades.filter((c) => !c.k.startsWith(q) && c.k.includes(q));
      const l = [...comeca, ...contem].slice(0, 8);
      res.innerHTML = l.length ? l.map((c, i) => `<div class="res" data-i="${i}"><span>${esc(c.n)}</span><b>${esc(c.u)}</b></div>`).join('') : '<div class="mini">Nenhuma cidade encontrada.</div>';
      res.querySelectorAll('.res').forEach((el) => el.onclick = () => { const c = l[+el.dataset.i]; db.set('destino', { n: c.n, u: c.u, la: c.la, lo: c.lo }); telaConfigViagem(); });
    };
  }
  $('#iniciar').onclick = iniciarViagem;
}

async function pedirTelaLigada() {
  try { if ('wakeLock' in navigator) V.lock = await navigator.wakeLock.request('screen'); } catch (e) {}
}
async function iniciarViagem() {
  if (!navigator.geolocation) return toast('Seu navegador não tem GPS');
  audio(); // libera o som (precisa ser dentro do toque)
  await carregarCidades();
  Object.assign(V, { ativa: true, hist: [], dist: null, ini: null, eta: null, vel: null, cidade: null, alarme: false, semSinal: false, ultimo: Date.now(), ultCidade: 0, avisou: false, pos: null, rota: [], dMin: null, longe: 0, desvioEm: 0, desvio: false });
  await pedirTelaLigada();
  V.watch = navigator.geolocation.watchPosition(posicao, (e) => { if (e.code === 1) { toast('Permita a localização pro Acorda Aí'); encerrarViagem(); } }, { enableHighAccuracy: true, maximumAge: 5000, timeout: 30000 });
  V.relogio = setInterval(() => { V.semSinal = Date.now() - V.ultimo > 120000; if (abaAtual === 'viagem') atualizarViagem(); }, 5000);
  irAba('viagem');
  const dd = db.get('destino'); if (dd) partidaTrem(dd.n.includes(' · ') ? dd.n.split(' · ')[0] : `${dd.n} - ${dd.u}`);
}
function encerrarViagem() {
  if (V.watch != null) navigator.geolocation.clearWatch(V.watch);
  clearInterval(V.relogio); pararAlarme();
  try { V.lock && V.lock.release(); } catch (e) {}
  V.ativa = false; V.watch = null; V.lock = null;
  if (abaAtual === 'viagem') ABAS.viagem();
}
document.addEventListener('visibilitychange', () => {
  if (!V.ativa) return;
  if (document.visibilityState === 'visible') { pedirTelaLigada(); toast('Mantenha a tela ligada pro alarme funcionar'); }
});

function posicao(p) {
  const d = db.get('destino'); if (!d) return;
  const { latitude: la, longitude: lo, accuracy: acc, speed } = p.coords;
  const agora = Date.now(); V.ultimo = agora; V.semSinal = false;
  if (acc < 150) { V.hist.push([agora, la, lo]); while (V.hist.length > 2 && agora - V.hist[0][0] > 15 * 60000) V.hist.shift(); }
  V.pos = [la, lo];
  const ult = V.rota[V.rota.length - 1]; if (!ult || km(ult[0], ult[1], la, lo) > 0.08) V.rota.push([la, lo]);
  const dist = km(la, lo, d.la, d.lo); if (V.ini == null) V.ini = dist; V.dist = dist;
  const estrada = dist < 2 ? dist : dist * 1.25;
  let vel = null;
  if (V.hist.length >= 3) {
    let s = 0; for (let i = 1; i < V.hist.length; i++) s += km(V.hist[i - 1][1], V.hist[i - 1][2], V.hist[i][1], V.hist[i][2]);
    const horas = (V.hist[V.hist.length - 1][0] - V.hist[0][0]) / 3600000; if (horas > 2 / 60) vel = s / horas;
  }
  if (vel == null && speed > 2) vel = speed * 3.6;
  V.vel = vel; V.eta = vel ? (estrada / Math.max(vel, 15)) * 60 : null;
  if (agora - V.ultCidade > 30000) { V.ultCidade = agora; const c = maisProxima(la, lo); if (c) V.cidade = `${c.n} - ${c.u}`; }
  checarAvisoAuto(d, dist);
  if (acc < 150) checarDesvio(d, dist, agora);
  const m = db.get('modo', { tempo: true, min: 10, dist: false, km: 5 });
  if (!V.alarme) {
    if (m.tempo && V.eta != null && V.eta <= m.min) dispararAlarme(`Faltam cerca de ${Math.max(1, Math.round(V.eta))} min para ${d.n}`);
    else if (m.dist && dist <= m.km) dispararAlarme(`Você está a ${dist.toFixed(1)} km de ${d.n}`);
    else if (dist <= 1) dispararAlarme(`Você chegou em ${d.n}!`);
  }
  if (abaAtual === 'viagem') atualizarViagem();
}

/** Se afastando do destino por várias leituras seguidas = possível rota errada. Avisa e vibra. */
function checarDesvio(d, dist, agora) {
  if (V.desvio && dist < V.dAlerta - 2) V.desvio = false; // voltou a se aproximar de verdade
  if (V.dMin == null || dist < V.dMin) { V.dMin = dist; V.longe = 0; return; }
  const limite = Math.min(15, Math.max(3, V.dMin * 0.12)), exc = dist - V.dMin;
  if (exc > limite) V.longe++; else V.longe = 0;
  if (V.longe >= 3 && !V.alarme && db.get('avisoDesvio', true) && agora - V.desvioEm > 20 * 60000) {
    V.desvioEm = agora; V.desvio = true; V.dAlerta = dist; V.dMin = dist; V.longe = 0;
    try { navigator.vibrate && navigator.vibrate([400, 200, 400, 200, 700]); } catch (e) {}
    try { const a = audio(); const o = a.createOscillator(), g = a.createGain(); o.frequency.value = 660; g.gain.setValueAtTime(0.0001, a.currentTime); g.gain.exponentialRampToValueAtTime(0.25, a.currentTime + 0.05); g.gain.exponentialRampToValueAtTime(0.0001, a.currentTime + 0.6); o.connect(g).connect(a.destination); o.start(); o.stop(a.currentTime + 0.65); } catch (e) {}
    try { if ('Notification' in window && Notification.permission === 'granted') new Notification('⚠️ Rota diferente do esperado', { body: `Você está se afastando de ${d.n}. Confira se está no caminho certo.` }); } catch (e) {}
    toast('⚠️ Você está se afastando do destino');
  }
}

function telaEmViagem() {
  const d = db.get('destino');
  $('#tela').innerHTML = `<div class="pilha">
    <div><h1 id="vtit">Viagem em andamento</h1><p class="sub">Indo para ${esc(d.n)} - ${esc(d.u)}</p></div>
    <div class="card" style="align-items:center;text-align:center">
      <svg viewBox="0 0 300 120" style="width:100%;height:120px"><path d="M20 95 C90 10 170 130 280 40" fill="none" stroke="#ffffff22" stroke-width="8" stroke-linecap="round"/><path id="feito" d="M20 95 C90 10 170 130 280 40" fill="none" stroke="#ffb547" stroke-width="8" stroke-linecap="round"/><circle id="eu" r="8" fill="#fff" stroke="#ffb547" stroke-width="4"/><path d="M280 40c-8-9-12-14-12-19a12 12 0 0 1 24 0c0 5-4 10-12 19z" transform="translate(0,-2)" fill="#ffb547"/></svg>
      <div id="vdist" class="relogio" style="font-size:52px;color:var(--sol)">--</div>
      <div id="veta">Procurando sinal de GPS…</div>
    </div>
    <div id="vdesvio" class="card" style="display:none;flex-direction:row;gap:10px;align-items:center;background:#ff6b6b29;border:1px solid #ff6b6b80"><span style="font-size:22px">⚠️</span><div><b>Rota diferente do esperado</b><div class="mini">Você está se afastando do destino. Confira no mapa se está no caminho certo.</div></div></div>
    <div class="grade"><div class="bloquinho"><small>Cidade atual</small><b id="vcid">…</b></div><div class="bloquinho"><small>Média</small><b id="vvel">--</b></div><div class="bloquinho"><small>GPS</small><b id="vgps">buscando</b></div></div>
    ${htmlMapaViagem()}
    <div id="vacao"></div>
  </div>`;
  ligarMapaViagem();
  atualizarViagem();
}
function atualizarViagem() {
  if (!$('#vdist')) return;
  const caminho = $('#feito'); const total = caminho.getTotalLength();
  const prog = V.ini ? Math.min(1, Math.max(0, 1 - V.dist / V.ini)) : 0;
  caminho.style.strokeDasharray = `${total * prog} ${total}`;
  const p = caminho.getPointAtLength(total * prog); $('#eu').setAttribute('cx', p.x); $('#eu').setAttribute('cy', p.y);
  $('#vdist').textContent = V.dist == null ? '--' : V.dist < 10 ? V.dist.toFixed(1) + ' km' : Math.round(V.dist) + ' km';
  $('#veta').textContent = V.dist == null ? 'Procurando sinal de GPS…' : V.eta ? `chegada em ~${dur(Math.max(1, Math.round(V.eta)))}` : 'calculando o tempo…';
  $('#vdesvio').style.display = V.desvio ? 'flex' : 'none';
  $('#vcid').textContent = V.cidade || '…';
  $('#vvel').textContent = V.vel ? Math.round(V.vel) + ' km/h' : '--';
  $('#vgps').textContent = V.semSinal ? 'sem sinal' : V.dist == null ? 'buscando' : 'ok';
  $('#vgps').style.color = V.semSinal ? 'var(--verm)' : V.dist == null ? 'var(--sol)' : 'var(--verde)';
  atualizarMapaViagem(false);
  const acao = $('#vacao');
  const quer = V.alarme ? 'alarme' : 'normal';
  if (acao.dataset.m !== quer) {
    acao.dataset.m = quer;
    acao.innerHTML = V.alarme
      ? `<p style="text-align:center;color:var(--sol)">${esc(V.motivo)}</p><button class="btn" id="acordei" style="min-height:70px;font-size:22px">ACORDEI!</button>`
      : `<p class="mini" style="text-align:center">Deixe a tela ligada. O alarme toca sozinho na hora certa.</p><button class="btn verm" id="encerrar">Encerrar viagem</button>`;
    acao.insertAdjacentHTML('afterbegin', botaoWhats());
    $('#zap').onclick = () => abrirWhats(db.get('destino'), V.eta);
    const b = $('#acordei') || $('#encerrar'); b.onclick = encerrarViagem;
  }
}

function dispararAlarme(motivo) {
  V.alarme = true; V.motivo = motivo;
  const a = audio();
  const bip = () => {
    const t0 = a.currentTime;
    for (let k = 0; k < 4; k++) {
      const o = a.createOscillator(), g = a.createGain();
      o.type = 'square'; o.frequency.value = k % 2 ? 1320 : 880;
      g.gain.setValueAtTime(0.0001, t0 + k * 0.22); g.gain.linearRampToValueAtTime(0.5, t0 + k * 0.22 + 0.01); g.gain.setValueAtTime(0.5, t0 + k * 0.22 + 0.14); g.gain.linearRampToValueAtTime(0.0001, t0 + k * 0.22 + 0.16);
      o.connect(g).connect(a.destination); o.start(t0 + k * 0.22); o.stop(t0 + k * 0.22 + 0.17);
    }
  };
  bip(); V.bip = setInterval(bip, 1400);
  try { navigator.vibrate && navigator.vibrate([800, 400, 800, 400, 800]); } catch (e) {}
  irAba('viagem');
}
function pararAlarme() { clearInterval(V.bip); V.bip = null; }
