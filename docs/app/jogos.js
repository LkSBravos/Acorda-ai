'use strict';
// ===================== JOGOS =====================
const JOGOS = [
  ['capivara', 'Capivara Corre', 'Pule os obstáculos', '🦫'],
  ['coruja', 'Coruja Voa', 'Voe entre as árvores', '🦉'],
  ['blackjack', '21', 'Blackjack contra a banca', '🃏'],
  ['dois', '2048', 'Junte os números iguais', '🔢'],
  ['memoria', 'Memória', 'Ache os pares, fase a fase', '🧠'],
  ['cobrinha', 'Cobrinha', 'A clássica do celular', '🐍'],
  ['minado', 'Campo Minado', 'Ache as minas sem explodir', '💣'],
  ['luzes', 'Apague as Luzes', 'Quebra-cabeça de fases', '💡'],
];
const rec = (k) => db.get('rec_' + k, 0);
const salvaRec = (k, v) => { if (v > rec(k)) db.set('rec_' + k, v); };

ABAS.jogos = function () {
  const st = { capivara: `Recorde: ${rec('capivara')} m`, coruja: `Recorde: ${rec('coruja')}`, blackjack: `Fichas: ${db.get('fichas', 1000)}`, dois: `Recorde: ${rec('dois')}`, memoria: `Fase ${db.get('fase_memoria', 1)} de 6`, cobrinha: `Recorde: ${rec('cobrinha')}`, minado: db.get('minado_melhor', 0) ? `Melhor: ${db.get('minado_melhor')}s` : 'Ainda sem recorde', luzes: `Fase ${db.get('fase_luzes', 1)} de 30` };
  $('#tela').innerHTML = `<div class="pilha"><div><h1>Jogos</h1><p class="sub">Passatempos tranquilos pra viagem</p></div>
    <div class="jogos">${JOGOS.map(([id, n, d, e]) => `<div class="jogo-card" data-j="${id}"><div class="mini-ilus">${e}</div><b>${n}</b><div class="mini">${d}</div><div style="color:var(--sol);font-size:12px;font-weight:600;margin-top:6px">${st[id]}</div></div>`).join('')}</div>
    <p class="mini" style="text-align:center">Tudo funciona sem internet.</p></div>`;
  document.querySelectorAll('.jogo-card').forEach((c) => c.onclick = () => abrirJogo(c.dataset.j));
};

function abrirJogo(id) {
  const [, nome] = JOGOS.find((j) => j[0] === id);
  const s = abrirSobre(`<div class="cabec"><button class="voltar" id="volta" aria-label="Voltar">‹</button><h2 style="font-size:22px">${nome}</h2></div><div id="jogo" class="pilha"></div>`);
  $('#volta', s).onclick = fecharSobre;
  ({ capivara: jogoCapivara, coruja: jogoCoruja, blackjack: jogo21, dois: jogo2048, memoria: jogoMemoria, cobrinha: jogoCobrinha, minado: jogoMinado, luzes: jogoLuzes })[id]($('#jogo', s));
}
const placas = (l) => `<div class="linha">${l.map(([r, v, id]) => `<div class="bloquinho"><small>${r}</small><b id="${id || ''}">${v}</b></div>`).join('')}</div>`;

/** Loop de animação com canvas em alta resolução. */
function loopCanvas(area, passo, desenhar) {
  const cv = document.createElement('canvas'); area.appendChild(cv);
  const x = cv.getContext('2d'); let ult = 0, vivo = true;
  const q = (t) => {
    if (!vivo) return;
    const dpr = devicePixelRatio || 1, w = area.clientWidth, h = area.clientHeight;
    if (cv.width !== w * dpr || cv.height !== h * dpr) { cv.width = w * dpr; cv.height = h * dpr; }
    const dt = ult ? Math.min(0.04, (t - ult) / 1000) : 0; ult = t;
    passo(dt, w, h); x.setTransform(dpr, 0, 0, dpr, 0, 0); x.clearRect(0, 0, w, h); desenhar(x, w, h);
    requestAnimationFrame(q);
  };
  requestAnimationFrame(q); limpezas.push(() => { vivo = false; });
}
const rr = (x, px, py, w, h, r) => { x.beginPath(); x.roundRect(px, py, w, h, r); x.fill(); };
const circ = (x, px, py, r) => { x.beginPath(); x.arc(px, py, r, 0, 7); x.fill(); };

// ---------- Capivara Corre ----------
function jogoCapivara(el) {
  el.innerHTML = placas([['Metros', 0, 'cm'], ['Recorde', rec('capivara'), 'cr']]) + '<div class="jogo-area" id="area" style="height:calc(100vh - 230px)"><div class="sobreposto" id="msg"><b>Capivara Corre</b><div class="mini">Toque na tela pra pular</div></div></div>';
  const area = $('#area'), msg = $('#msg');
  const J = { y: 0, vy: 0, vel: 300, dist: 0, prox: 0, passo: 0, estado: 0, obs: [], nuv: [] };
  const reiniciar = () => Object.assign(J, { y: 0, vy: 0, vel: 300, dist: 0, prox: area.clientWidth * 0.9, obs: [], estado: 1 });
  area.addEventListener('pointerdown', (e) => { e.preventDefault(); if (J.estado !== 1) { reiniciar(); msg.style.display = 'none'; } else if (J.y <= 0.5) J.vy = 880; });
  loopCanvas(area, (dt, w, h) => {
    if (!J.nuv.length) for (let i = 0; i < 4; i++) J.nuv.push([Math.random() * w, h * (0.08 + Math.random() * 0.3), 0.5 + Math.random()]);
    J.nuv.forEach((n) => { n[0] -= Math.max(60, J.vel) * 0.15 * dt; if (n[0] < -80) n[0] = w + 40; });
    if (J.estado !== 1) return;
    J.vel = Math.min(720, J.vel + 9 * dt); J.dist += J.vel * dt; J.passo += J.vel * dt;
    J.vy -= 2700 * dt; J.y = Math.max(0, J.y + J.vy * dt); if (!J.y) J.vy = 0;
    J.obs.forEach((o) => (o.x -= J.vel * dt)); J.obs = J.obs.filter((o) => o.x + o.w > -20);
    const last = J.obs[J.obs.length - 1];
    if (!last || last.x < J.prox) {
      const tipo = J.dist > 2500 && Math.random() < 0.22 ? 2 : Math.random() < 0.35 ? 1 : 0;
      const [ow, oh] = tipo === 0 ? [18 + Math.floor(Math.random() * 3) * 10, 36 + Math.random() * 22] : tipo === 1 ? [30 + Math.random() * 14, 20 + Math.random() * 10] : [34, 22];
      J.obs.push({ x: w + 20, w: ow, h: oh, tipo, voo: tipo === 2 ? (Math.random() < 0.5 ? 18 : 62) : 0 });
      J.prox = w - (J.vel * (0.75 + Math.random() * 0.85) + 150);
    }
    const cx = w * 0.16, chao = h * 0.78, topo = chao - J.y - 30;
    for (const o of J.obs) {
      const oT = chao - o.voo - o.h, oB = chao - o.voo;
      if (cx + 38 > o.x + 4 && cx + 8 < o.x + o.w - 4 && topo + 6 < oB && chao - J.y - 4 > oT) {
        J.estado = 2; const m = Math.floor(J.dist / 10); salvaRec('capivara', m); $('#cr').textContent = rec('capivara');
        msg.innerHTML = `<b>Ops! ${m} m</b><div class="mini">Toque pra correr de novo</div>`; msg.style.display = '';
      }
    }
    $('#cm').textContent = Math.floor(J.dist / 10);
  }, (x, w, h) => {
    const chao = h * 0.78;
    J.nuv.forEach(([nx, ny, e]) => { x.fillStyle = 'rgba(255,255,255,.18)'; circ(x, nx, ny, 14 * e); circ(x, nx + 16 * e, ny - 4, 18 * e); circ(x, nx + 32 * e, ny, 12 * e); });
    x.fillStyle = 'rgba(42,53,112,.6)'; x.fillRect(0, chao, w, h - chao);
    x.fillStyle = 'rgba(255,255,255,.5)'; x.fillRect(0, chao - 1, w, 2);
    for (let gx = -(J.passo % 40); gx < w; gx += 40) { x.fillStyle = 'rgba(255,255,255,.2)'; circ(x, gx, chao + 12, 1.5); }
    const asa = Math.sin(J.passo / 20);
    for (const o of J.obs) {
      if (o.tipo === 0) { x.fillStyle = '#3faf6e'; rr(x, o.x + o.w * 0.3, chao - o.h, o.w * 0.4, o.h, o.w * 0.2); rr(x, o.x, chao - o.h * 0.72, o.w * 0.3, o.h * 0.36, o.w * 0.15); rr(x, o.x + o.w * 0.7, chao - o.h * 0.85, o.w * 0.3, o.h * 0.4, o.w * 0.15); }
      else if (o.tipo === 1) { x.fillStyle = '#8e96b8'; rr(x, o.x, chao - o.h, o.w, o.h, o.h / 2); }
      else { const y = chao - o.voo - o.h; x.fillStyle = '#ffd447'; x.beginPath(); x.ellipse(o.x + o.w * 0.4, y + o.h * 0.6, o.w * 0.4, o.h * 0.35, 0, 0, 7); x.fill(); x.fillStyle = '#5a4630'; circ(x, o.x + o.w * 0.18, y + o.h * 0.3, o.h * 0.3); x.fillStyle = '#7a5e3a'; x.beginPath(); x.moveTo(o.x + o.w * 0.3, y + o.h * 0.45); x.lineTo(o.x + o.w * 0.65, y + o.h * (asa > 0 ? 0.1 : 0.7)); x.lineTo(o.x + o.w * 0.75, y + o.h * 0.5); x.fill(); }
    }
    const px = w * 0.16, b = chao - J.y, f = J.y > 0 || J.estado !== 1 ? 0 : Math.sin(J.passo / 14);
    x.fillStyle = '#7a5230'; rr(x, px + 8, b - 10, 7, 10 + f * 3, 3); rr(x, px + 32, b - 10, 7, 10 - f * 3, 3);
    x.fillStyle = '#b07a45'; rr(x, px, b - 34, 46, 26, 13); rr(x, px + 30, b - 42, 26, 20, 9);
    x.fillStyle = '#7a5230'; rr(x, px + 48, b - 38, 9, 12, 5); circ(x, px + 36, b - 42, 3.5);
    x.fillStyle = '#1b1840'; circ(x, px + 45, b - 35, 2.2);
  });
}

// ---------- Coruja Voa ----------
function jogoCoruja(el) {
  el.innerHTML = placas([['Pontos', 0, 'op'], ['Recorde', rec('coruja'), 'or']]) + '<div class="jogo-area" id="area" style="height:calc(100vh - 230px);background:linear-gradient(#1b2a6b,#0b1026)"><div class="sobreposto" id="msg"><b>Coruja Voa</b><div class="mini">Toque pra bater as asas</div></div></div>';
  const area = $('#area'), msg = $('#msg');
  const J = { y: 300, vy: 0, estado: 0, pts: 0, asa: 0, canos: [] };
  area.addEventListener('pointerdown', (e) => { e.preventDefault(); if (J.estado !== 1) { Object.assign(J, { y: area.clientHeight * 0.45, vy: 0, canos: [], pts: 0, estado: 1 }); msg.style.display = 'none'; } else J.vy = -470; });
  loopCanvas(area, (dt, w, h) => {
    J.asa += dt * 12; if (J.estado === 0) J.y = h * 0.45; if (J.estado !== 1) return;
    J.vy += 1500 * dt; J.y += J.vy * dt;
    J.canos.forEach((c) => (c.x -= 165 * dt)); J.canos = J.canos.filter((c) => c.x > -80);
    if (!J.canos.length || J.canos[J.canos.length - 1].x < w - 230) J.canos.push({ x: w + 30, c: h * (0.28 + Math.random() * 0.44), ok: false });
    const cx = w * 0.28;
    for (const c of J.canos) {
      if (!c.ok && c.x + 62 < cx) { c.ok = true; J.pts++; $('#op').textContent = J.pts; }
      if (cx + 15 > c.x && cx - 15 < c.x + 62 && (J.y - 15 < c.c - 84 || J.y + 15 > c.c + 84)) J.estado = 2;
    }
    if (J.y > h - 15 || J.y < 15) J.estado = 2;
    if (J.estado === 2) { salvaRec('coruja', J.pts); $('#or').textContent = rec('coruja'); msg.innerHTML = `<b>Fim de voo: ${J.pts}</b><div class="mini">Toque pra voar de novo</div>`; msg.style.display = ''; }
  }, (x, w, h) => {
    x.fillStyle = '#fff1cc'; circ(x, w * 0.8, h * 0.14, 26);
    let s = 5; const r = () => (s = (s * 16807) % 2147483647) / 2147483647;
    for (let i = 0; i < 30; i++) { x.fillStyle = `rgba(255,255,255,${0.3 + r() * 0.5})`; circ(x, r() * w, r() * h, 0.8 + r() * 1.4); }
    for (const c of J.canos) {
      x.fillStyle = '#6b4a33'; rr(x, c.x, -20, 62, c.c - 84 + 20, 10); rr(x, c.x, c.c + 84, 62, h, 10);
      x.fillStyle = '#3faf6e'; rr(x, c.x - 6, c.c - 102, 74, 18, 9); rr(x, c.x - 6, c.c + 84, 74, 18, 9);
    }
    const cx = w * 0.28, cy = J.y, a = Math.sin(J.asa) * 6;
    x.fillStyle = '#9a7b5c'; x.beginPath(); x.ellipse(cx - 15, cy + 3 + a, 7, 9, 0, 0, 7); x.fill();
    x.fillStyle = '#b08d69'; circ(x, cx, cy, 16); x.fillStyle = '#e9dcc6'; circ(x, cx + 4, cy + 4, 10);
    x.fillStyle = '#fff'; circ(x, cx - 1, cy - 5, 6); circ(x, cx + 10, cy - 5, 6);
    x.fillStyle = '#0b1026'; circ(x, cx, cy - 5, 3); circ(x, cx + 11, cy - 5, 3);
    x.fillStyle = '#ffb547'; x.beginPath(); x.moveTo(cx + 3, cy); x.lineTo(cx + 8, cy); x.lineTo(cx + 5.5, cy + 5); x.fill();
  });
}

// ---------- Cobrinha ----------
function jogoCobrinha(el) {
  const n = 15;
  el.innerHTML = placas([['Pontos', 0, 'sp'], ['Recorde', rec('cobrinha'), 'sr']]) + '<p class="mini" style="margin:0">Arraste o dedo pra virar a cobrinha.</p><div class="jogo-area" id="area" style="aspect-ratio:1;background:#18224a"><div class="sobreposto" id="msg" style="top:40%"><b>Cobrinha</b><div class="mini">Toque pra começar</div></div></div>';
  const area = $('#area'), msg = $('#msg');
  const J = { cobra: [], dir: 1, prox: 1, comida: 0, estado: 0, pts: 0, acum: 0 };
  const iniciar = () => { Object.assign(J, { cobra: [7 * n + 5, 7 * n + 4, 7 * n + 3], dir: 1, prox: 1, comida: 7 * n + 10, estado: 1, pts: 0, acum: 0 }); msg.style.display = 'none'; $('#sp').textContent = 0; };
  let ini = null;
  area.addEventListener('pointerdown', (e) => { e.preventDefault(); ini = [e.clientX, e.clientY]; if (J.estado !== 1) iniciar(); });
  area.addEventListener('pointermove', (e) => {
    if (!ini) return; const dx = e.clientX - ini[0], dy = e.clientY - ini[1];
    if (Math.abs(dx) > 24 || Math.abs(dy) > 24) { const nd = Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? 1 : 3) : (dy > 0 ? 2 : 0); if ((nd + 2) % 4 !== J.dir) J.prox = nd; ini = [e.clientX, e.clientY]; }
  });
  area.addEventListener('pointerup', () => { ini = null; });
  loopCanvas(area, (dt) => {
    if (J.estado !== 1) return;
    J.acum += dt * 1000; const vel = Math.max(70, 165 - J.pts * 3); if (J.acum < vel) return; J.acum = 0;
    J.dir = J.prox; const c = J.cobra[0], l = Math.floor(c / n), co = c % n;
    const [nl, nc] = [[l - 1, co], [l, co + 1], [l + 1, co], [l, co - 1]][J.dir]; const novo = nl * n + nc;
    if (nl < 0 || nl >= n || nc < 0 || nc >= n || (J.cobra.includes(novo) && novo !== J.cobra[J.cobra.length - 1])) {
      J.estado = 2; salvaRec('cobrinha', J.pts); $('#sr').textContent = rec('cobrinha'); msg.innerHTML = `<b>Fim de jogo: ${J.pts}</b><div class="mini">Toque pra jogar de novo</div>`; msg.style.display = ''; return;
    }
    J.cobra.unshift(novo);
    if (novo === J.comida) { J.pts++; $('#sp').textContent = J.pts; const livres = [...Array(n * n).keys()].filter((i) => !J.cobra.includes(i)); J.comida = livres[Math.floor(Math.random() * livres.length)]; } else J.cobra.pop();
  }, (x, w) => {
    const c = (w - 16) / n; x.translate(8, 8);
    for (let i = 0; i < n * n; i++) if (((i / n | 0) + (i % n)) % 2 === 0) { x.fillStyle = 'rgba(255,255,255,.025)'; x.fillRect((i % n) * c, (i / n | 0) * c, c, c); }
    x.fillStyle = '#ff7a45'; circ(x, (J.comida % n + 0.5) * c, ((J.comida / n | 0) + 0.5) * c, c * 0.36);
    J.cobra.forEach((p, k) => { x.fillStyle = mix('#5ee6a8', '#1f8a70', k / Math.max(1, J.cobra.length)); rr(x, (p % n) * c + c * 0.08, (p / n | 0) * c + c * 0.08, c * 0.84, c * 0.84, c * 0.3); });
  });
}

// ---------- 2048 ----------
function jogo2048(el) {
  const novaPeca = (g) => { const v = g.map((x, i) => (x ? -1 : i)).filter((i) => i >= 0); if (v.length) g[v[Math.floor(Math.random() * v.length)]] = Math.random() < 0.9 ? 2 : 4; return g; };
  let g = novaPeca(novaPeca(Array(16).fill(0))), pts = 0, avisou = false;
  const mover = (g, d) => {
    const n = Array(16).fill(0); let p = 0, mudou = false;
    for (let k = 0; k < 4; k++) {
      const idx = [0, 1, 2, 3].map((q) => [k * 4 + q, k * 4 + 3 - q, q * 4 + k, (3 - q) * 4 + k][d]);
      const v = idx.map((i) => g[i]).filter(Boolean), l = [];
      for (let i = 0; i < v.length; i++) { if (v[i] === v[i + 1]) { l.push(v[i] * 2); p += v[i] * 2; i++; } else l.push(v[i]); }
      idx.forEach((i, q) => { n[i] = l[q] || 0; if (g[i] !== n[i]) mudou = true; });
    }
    return mudou ? [n, p] : null;
  };
  const cor = (v) => ({ 0: '#1f2756', 2: '#e9e6ff', 4: '#d9d2ff', 8: '#ffd27a', 16: '#ffb547', 32: '#ff9a52', 64: '#ff7a45', 128: '#7cd9b0', 256: '#5ee6a8', 512: '#6fa8ff', 1024: '#7c8cff' })[v] || '#b57cff';
  el.innerHTML = placas([['Pontos', 0, 'dp'], ['Recorde', rec('dois'), 'dr']]) + '<div class="linha"><span class="mini cresce">Arraste o dedo pra juntar números iguais.</span><button class="btn peq sec" id="novo">Novo jogo</button></div><div id="grade" style="display:grid;grid-template-columns:repeat(4,1fr);gap:8px;background:var(--cartao);padding:8px;border-radius:22px;aspect-ratio:1;touch-action:none"></div>';
  const desenhar = () => { $('#grade').innerHTML = g.map((v) => `<div style="background:${cor(v)};border-radius:12px;display:grid;place-items:center;font-weight:800;font-size:${v < 100 ? 28 : v < 1000 ? 22 : 18}px;color:#1a1033;transition:background .15s">${v || ''}</div>`).join(''); $('#dp').textContent = pts; $('#dr').textContent = rec('dois'); };
  const jogar = (d) => {
    const r = mover(g, d); if (!r) return; g = novaPeca(r[0]); pts += r[1]; salvaRec('dois', pts); desenhar();
    if (!avisou && g.some((v) => v >= 2048)) { avisou = true; toast('Você fez 2048! 🎉 Continue pra bater seu recorde.'); }
    if ([0, 1, 2, 3].every((d2) => !mover(g, d2))) { const m = modal(`<h2>Fim de jogo</h2><p>Você fez ${pts} pontos.</p><button class="btn" id="dn">Jogar de novo</button>`); $('#dn', m).onclick = () => { m.remove(); reiniciar(); }; }
  };
  const reiniciar = () => { g = novaPeca(novaPeca(Array(16).fill(0))); pts = 0; avisou = false; desenhar(); };
  $('#novo').onclick = reiniciar;
  let ini = null; const gr = $('#grade');
  gr.addEventListener('pointerdown', (e) => { ini = [e.clientX, e.clientY]; });
  gr.addEventListener('pointerup', (e) => { if (!ini) return; const dx = e.clientX - ini[0], dy = e.clientY - ini[1]; ini = null; if (Math.max(Math.abs(dx), Math.abs(dy)) > 30) jogar(Math.abs(dx) > Math.abs(dy) ? (dx < 0 ? 0 : 1) : (dy < 0 ? 2 : 3)); });
  desenhar();
}

// ---------- Memória ----------
const NIVEIS = [[2, 3], [3, 4], [4, 4], [4, 5], [5, 6], [6, 6]];
const SIMB = ['🌙', '⭐', '🎈', '🍉', '🐢', '🚀', '🌻', '🎧', '📚', '🍩', '🐱', '🌵', '⚽', '🎲', '🍕', '🐙', '🌈', '🍀'];
function jogoMemoria(el, faseIni) {
  let fase = faseIni || Math.min(db.get('fase_memoria', 1), plus ? 6 : 3);
  const [L, C] = NIVEIS[fase - 1];
  const cartas = SIMB.slice().sort(() => Math.random() - 0.5).slice(0, (L * C) / 2).flatMap((s) => [s, s]).sort(() => Math.random() - 0.5);
  let viradas = [], achadas = new Set(), jogadas = 0, trava = false;
  el.innerHTML = placas([['Fase', `${fase}/6`], ['Jogadas', 0, 'mj']]) + `<div id="mg" style="display:grid;grid-template-columns:repeat(${C},1fr);gap:8px;max-width:${C * 70}px;margin:0 auto;width:100%"></div>`;
  const desenhar = () => { $('#mg').innerHTML = cartas.map((s, i) => { const ab = viradas.includes(i) || achadas.has(i); return `<button data-i="${i}" style="aspect-ratio:.87;border-radius:14px;border:1px solid ${ab ? 'transparent' : '#2c3870'};background:${achadas.has(i) ? '#ffb54759' : ab ? '#f4f1ff' : '#18224a'};font-size:${Math.min(34, 200 / C)}px;cursor:pointer;color:#ffb54799;transition:background .2s">${ab ? s : '☾'}</button>`; }).join(''); $('#mj').textContent = jogadas; document.querySelectorAll('#mg button').forEach((b) => b.onclick = () => tocar(+b.dataset.i)); };
  const tocar = (i) => {
    if (trava || viradas.includes(i) || achadas.has(i)) return;
    viradas.push(i); desenhar();
    if (viradas.length === 2) {
      jogadas++; trava = true; const [a, b] = viradas;
      setTimeout(() => {
        if (cartas[a] === cartas[b]) { achadas.add(a); achadas.add(b); } viradas = []; trava = false; desenhar();
        if (achadas.size === cartas.length) {
          const ultima = fase === 6, travada = !plus && fase >= 3 && !ultima;
          if (!ultima) db.set('fase_memoria', Math.max(fase + 1, db.get('fase_memoria', 1)));
          const m = modal(`<h2>${ultima ? 'Você zerou a Memória! 🏆' : `Fase ${fase} concluída! 🎉`}</h2><p>Você achou todos os pares em ${jogadas} jogadas.${travada ? '<br>As fases 4 a 6 são do Plus ✦' : ''}</p><button class="btn" id="px">${ultima ? 'Jogar de novo' : travada ? 'Ver o Plus' : 'Próxima fase'}</button>`);
          $('#px', m).onclick = () => { m.remove(); if (travada) telaPlus(); else jogoMemoria(el, ultima ? fase : fase + 1); };
        }
      }, cartas[a] === cartas[b] ? 250 : 750);
    }
  };
  desenhar();
}

// ---------- Apague as Luzes ----------
function jogoLuzes(el, faseIni) {
  let fase = faseIni || Math.min(db.get('fase_luzes', 1), plus ? 30 : 10);
  let s = fase * 7919 + 13; const r = () => (s = (s * 16807) % 2147483647) / 2147483647;
  const alternar = (g, i) => { const l = i / 5 | 0, c = i % 5; g[i] ^= 1; if (l > 0) g[i - 5] ^= 1; if (l < 4) g[i + 5] ^= 1; if (c > 0) g[i - 1] ^= 1; if (c < 4) g[i + 1] ^= 1; };
  const g = Array(25).fill(0); const ord = [...Array(25).keys()].sort(() => r() - 0.5); ord.slice(0, Math.min(14, 3 + (fase >> 1))).forEach((i) => alternar(g, i)); if (!g.some(Boolean)) alternar(g, 12);
  const inicial = g.slice(); let toques = 0;
  el.innerHTML = placas([['Fase', `${fase}/30`], ['Toques', 0, 'lt']]) + '<div class="linha"><span class="mini cresce">Tocar numa luz troca ela e as vizinhas. Apague todas!</span><button class="btn peq sec" id="rc">Recomeçar</button></div><div id="lg" style="display:grid;grid-template-columns:repeat(5,1fr);gap:10px;background:var(--cartao);padding:10px;border-radius:22px;aspect-ratio:1"></div>';
  const desenhar = () => { $('#lg').innerHTML = g.map((v, i) => `<button data-i="${i}" style="border-radius:50%;border:0;background:${v ? 'radial-gradient(#ffd27a,#ffb547)' : '#232c60'};box-shadow:${v ? '0 0 18px #ffb54780' : 'none'};cursor:pointer;transition:.18s"></button>`).join(''); $('#lt').textContent = toques; document.querySelectorAll('#lg button').forEach((b) => b.onclick = () => tocar(+b.dataset.i)); };
  const tocar = (i) => {
    alternar(g, i); toques++; desenhar();
    if (!g.some(Boolean)) {
      const travada = !plus && fase >= 10 && fase < 30;
      if (fase < 30) db.set('fase_luzes', Math.max(fase + 1, db.get('fase_luzes', 1)));
      const m = modal(`<h2>${fase === 30 ? 'Todas as fases concluídas! 🏆' : `Fase ${fase} concluída! 💡`}</h2><p>Você apagou tudo com ${toques} toques.${travada ? '<br>As fases 11 a 30 são do Plus ✦' : ''}</p><button class="btn" id="px">${fase === 30 ? 'Jogar de novo' : travada ? 'Ver o Plus' : 'Próxima fase'}</button>`);
      $('#px', m).onclick = () => { m.remove(); if (travada) telaPlus(); else jogoLuzes(el, fase === 30 ? 30 : fase + 1); };
    }
  };
  $('#rc').onclick = () => { inicial.forEach((v, i) => (g[i] = v)); toques = 0; desenhar(); };
  desenhar();
}

// ---------- Campo Minado ----------
function jogoMinado(el) {
  const C = 9, L = 12, M = 16;
  let bombas = new Set(), abertas = new Set(), band = new Set(), estado = 0, inicio = 0, modoBand = false, iv = 0;
  const viz = (i) => { const l = i / C | 0, c = i % C, r2 = []; for (let a = -1; a <= 1; a++) for (let b = -1; b <= 1; b++) if (a || b) { const nl = l + a, nc = c + b; if (nl >= 0 && nl < L && nc >= 0 && nc < C) r2.push(nl * C + nc); } return r2; };
  const conta = (i) => viz(i).filter((v) => bombas.has(v)).length;
  el.innerHTML = placas([['Minas', M, 'mm'], ['Tempo', '0s', 'mt']]) + `<div class="linha"><span class="mini cresce">${db.get('minado_melhor', 0) ? `Melhor tempo: ${db.get('minado_melhor')}s` : 'Toque pra cavar, segure pra bandeira'}</span><button class="chip" id="modo">⛏ Cavar</button></div><div id="mg" style="display:grid;grid-template-columns:repeat(${C},1fr);gap:4px;max-width:420px;margin:0 auto;width:100%"></div>`;
  limpezas.push(() => clearInterval(iv));
  const desenhar = () => {
    $('#mg').innerHTML = [...Array(C * L).keys()].map((i) => {
      const ab = abertas.has(i), k = ab && !bombas.has(i) ? conta(i) : 0;
      const cores = ['#7c8cff', '#5ee6a8', '#ffb547', '#ff7a45', '#ff6b6b', '#b57cff', '#fff', '#fff'];
      return `<button data-i="${i}" style="aspect-ratio:1;border:0;border-radius:7px;font-weight:800;font-size:15px;background:${ab && bombas.has(i) ? '#ff6b6bcc' : ab ? '#10163a' : '#2c3870'};color:${k ? cores[k - 1] : '#fff'}">${ab && bombas.has(i) ? '✹' : k || (band.has(i) && !ab ? '🚩' : '')}</button>`;
    }).join('');
    $('#mm').textContent = M - band.size;
    document.querySelectorAll('#mg button').forEach((b) => {
      let t = 0, longo = false; const i = +b.dataset.i;
      b.addEventListener('pointerdown', () => { longo = false; t = setTimeout(() => { longo = true; marcar(i); }, 450); });
      ['pointerup', 'pointerleave'].forEach((ev) => b.addEventListener(ev, () => clearTimeout(t)));
      b.addEventListener('click', () => { if (!longo) (modoBand ? marcar(i) : abrir(i)); });
      b.addEventListener('contextmenu', (e) => e.preventDefault());
    });
  };
  const marcar = (i) => { if (estado >= 2 || abertas.has(i)) return; band.has(i) ? band.delete(i) : band.add(i); desenhar(); };
  const abrir = (i) => {
    if (estado >= 2 || band.has(i) || abertas.has(i)) return;
    if (!estado) { const proib = new Set([i, ...viz(i)]); [...Array(C * L).keys()].filter((x) => !proib.has(x)).sort(() => Math.random() - 0.5).slice(0, M).forEach((x) => bombas.add(x)); estado = 1; inicio = Date.now(); iv = setInterval(() => { $('#mt').textContent = Math.floor((Date.now() - inicio) / 1000) + 's'; }, 500); }
    if (bombas.has(i)) { estado = 2; bombas.forEach((b) => abertas.add(b)); clearInterval(iv); desenhar(); const m = modal('<h2>Boom! 💥</h2><p>Você achou uma mina. Bora de novo?</p><button class="btn" id="nj">Novo jogo</button>'); $('#nj', m).onclick = () => { m.remove(); jogoMinado(el); }; return; }
    const fila = [i];
    while (fila.length) { const x = fila.shift(); if (abertas.has(x) || band.has(x)) continue; abertas.add(x); if (!conta(x)) viz(x).forEach((v) => { if (!abertas.has(v)) fila.push(v); }); }
    desenhar();
    if (abertas.size === C * L - M) {
      estado = 3; clearInterval(iv); const t2 = Math.floor((Date.now() - inicio) / 1000);
      if (!db.get('minado_melhor', 0) || t2 < db.get('minado_melhor')) db.set('minado_melhor', t2);
      const m = modal(`<h2>Campo limpo! 🎉</h2><p>Você terminou em ${t2}s.</p><button class="btn" id="nj">Novo jogo</button>`); $('#nj', m).onclick = () => { m.remove(); jogoMinado(el); };
    }
  };
  $('#modo').onclick = () => { modoBand = !modoBand; $('#modo').textContent = modoBand ? '🚩 Bandeira' : '⛏ Cavar'; $('#modo').classList.toggle('on', modoBand); };
  desenhar();
}

// ---------- 21 (Blackjack) ----------
function jogo21(el) {
  let fichas = db.get('fichas', 1000), aposta = 50, rodada = 0, fase = 0, msg = '';
  let baralho = [], jog = [], banca = [];
  const comprar = () => { if (baralho.length < 15) baralho = [0, 1, 2, 3].flatMap(() => [0, 1, 2, 3].flatMap((n) => [...Array(13)].map((_, v) => [v + 1, n]))).sort(() => Math.random() - 0.5); return baralho.pop(); };
  const pts = (m) => { let t = m.reduce((a, [v]) => a + Math.min(v, 10), 0); if (m.some(([v]) => v === 1) && t + 10 <= 21) t += 10; return t; };
  const carta = ([v, n], esconder) => esconder ? '<div class="carta verso"></div>' : `<div class="carta ${n === 1 || n === 2 ? 'verm' : ''}">${['', 'A', '2', '3', '4', '5', '6', '7', '8', '9', '10', 'J', 'Q', 'K'][v]}${'♠♥♦♣'[n]}<span class="grande">${'♠♥♦♣'[n]}</span></div>`;
  const mao = (m, esc2) => `<div style="display:flex">${m.map((c, i) => `<div style="margin-left:${i ? -20 : 0}px">${carta(c, esc2 && i === 1)}</div>`).join('')}</div>`;
  const fim = (m, ganho) => { fichas += ganho; msg = m; fase = 2; if (fichas <= 0) { fichas = 500; msg += '<br>Você ganhou 500 fichas pra continuar.'; } db.set('fichas', fichas); desenhar(); };
  const vezBanca = () => { while (pts(banca) < 17) banca.push(comprar()); const p = pts(jog), b = pts(banca); if (b > 21) fim(`A banca estourou! +${rodada}`, rodada * 2); else if (p > b) fim(`Você ganhou! +${rodada}`, rodada * 2); else if (p === b) fim('Empate. Aposta devolvida.', rodada); else fim(`A banca ganhou. −${rodada}`, 0); };
  const dar = () => {
    if (aposta > fichas) aposta = fichas; rodada = aposta; fichas -= aposta; jog = [comprar(), comprar()]; banca = [comprar(), comprar()]; fase = 1; msg = '';
    const bj = pts(jog) === 21, bb = pts(banca) === 21;
    if (bj && bb) fim('Os dois fizeram 21! Empate.', rodada); else if (bj) fim(`Blackjack! +${Math.floor(rodada * 1.5)}`, rodada + Math.floor(rodada * 1.5)); else if (bb) fim(`A banca fez Blackjack. −${rodada}`, 0); else desenhar();
  };
  const desenhar = () => {
    el.innerHTML = placas([['Fichas', fichas], ...(fase ? [['Aposta', rodada]] : [])]) +
      `<div style="background:linear-gradient(#1f6b4e,#144434);border:3px solid #6b4a33;border-radius:26px;padding:16px;min-height:330px;display:flex;flex-direction:column;justify-content:space-between;gap:12px">
        <div><div class="mini" style="color:#fffc">Banca${fase === 2 && banca.length ? ': ' + pts(banca) : ''}</div>${mao(banca, fase === 1)}</div>
        <div style="text-align:center;font-weight:700;font-size:18px">${fase === 2 ? msg : fase === 0 ? 'Faça sua aposta' : ''}</div>
        <div>${mao(jog)}<div style="font-weight:600;margin-top:6px">Você${jog.length ? ': ' + pts(jog) : ''}</div></div>
      </div>
      ${fase === 1 ? `<div class="linha"><button class="btn cresce" id="pedir">Pedir carta</button><button class="btn sec cresce" id="parar">Parar</button>${jog.length === 2 && fichas >= rodada ? '<button class="btn sec cresce" id="dobrar">Dobrar</button>' : ''}</div>`
        : `<div class="linha">${[10, 50, 100, 250].map((v) => `<button data-v="${v}" style="width:50px;height:50px;border-radius:50%;border:2px solid ${aposta === v ? '#fff' : '#2c3870'};background:${aposta === v ? '#ffb547' : '#18224a'};color:${aposta === v ? '#0b1026' : '#fff'};font-weight:700">${v}</button>`).join('')}<button class="btn cresce" id="dist">${fase === 2 ? 'Nova mão' : 'Distribuir'}</button></div>`}`;
    el.querySelectorAll('[data-v]').forEach((b) => b.onclick = () => { if (+b.dataset.v <= fichas) { aposta = +b.dataset.v; desenhar(); } });
    const q = (id, f) => { const b = el.querySelector('#' + id); if (b) b.onclick = f; };
    q('dist', dar);
    q('pedir', () => { jog.push(comprar()); if (pts(jog) > 21) fim(`Estourou! −${rodada}`, 0); else if (pts(jog) === 21) vezBanca(); else desenhar(); });
    q('parar', vezBanca);
    q('dobrar', () => { fichas -= rodada; rodada *= 2; jog.push(comprar()); if (pts(jog) > 21) fim(`Estourou! −${rodada}`, 0); else vezBanca(); });
  };
  desenhar();
}
