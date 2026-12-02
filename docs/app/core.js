'use strict';
// ===================== utilidades =====================
const $ = (s, r = document) => r.querySelector(s);
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const db = {
  get(k, d) { try { const v = localStorage.getItem('aa_' + k); return v == null ? d : JSON.parse(v); } catch (e) { return d; } },
  set(k, v) { try { localStorage.setItem('aa_' + k, JSON.stringify(v)); } catch (e) {} },
};
let toastT = 0;
function toast(m) {
  const t = $('#toast'); t.textContent = m; t.classList.add('on');
  clearTimeout(toastT); toastT = setTimeout(() => t.classList.remove('on'), 3000);
}
const dur = (min) => (min < 60 ? `${min} min` : min % 60 === 0 ? `${Math.floor(min / 60)}h` : `${Math.floor(min / 60)}h${String(min % 60).padStart(2, '0')}`);
function relogio(ms) {
  const s = Math.floor(ms / 1000);
  return [Math.floor(s / 3600), Math.floor((s % 3600) / 60), s % 60].map((n) => String(n).padStart(2, '0')).join(':');
}
const norm = (s) => s.normalize('NFD').replace(/\p{M}+/gu, '').replace(/-/g, ' ').toLowerCase().replace(/\s+/g, ' ').trim();
function km(a, b, c, d) {
  const r = Math.PI / 180, dl = (c - a) * r, dn = (d - b) * r;
  const x = Math.sin(dl / 2) ** 2 + Math.cos(a * r) * Math.cos(c * r) * Math.sin(dn / 2) ** 2;
  return 12742 * Math.asin(Math.sqrt(Math.min(1, x)));
}
function troca(id, rotulo, desc, ligado) {
  return `<div class="troca ${ligado ? 'on' : ''}" id="${id}" role="switch" aria-checked="${ligado}"><div class="cresce"><div>${rotulo}</div>${desc ? `<div class="mini">${desc}</div>` : ''}</div><div class="chave"></div></div>`;
}
const chips = (lista, sel, attr) => `<div class="chips">${lista.map(([v, r]) => `<button class="chip ${v === sel ? 'on' : ''}" data-${attr}="${esc(v)}">${esc(r)}</button>`).join('')}</div>`;

// ===================== navegação =====================
let abaAtual = 'viagem';
const ABAS = {};
const limpezas = [];
function irAba(a) {
  abaAtual = a;
  document.querySelectorAll('#abas button').forEach((b) => b.classList.toggle('on', b.dataset.aba === a));
  $('#tela').scrollTop = 0;
  ABAS[a]();
}
function abrirSobre(html) {
  const s = $('#sobre'); s.innerHTML = html; s.classList.add('on'); s.scrollTop = 0; return s;
}
function fecharSobre() {
  while (limpezas.length) { try { limpezas.pop()(); } catch (e) {} }
  const s = $('#sobre'); s.classList.remove('on'); s.innerHTML = '';
  ABAS[abaAtual]();
}
function modal(html) {
  const f = document.createElement('div');
  f.className = 'modal-fundo';
  f.innerHTML = `<div class="modal">${html}</div>`;
  f.addEventListener('click', (e) => { if (e.target === f) f.remove(); });
  document.body.appendChild(f);
  return f;
}

// ===================== céu do horário =====================
const QUADROS = [
  [0, '#151f55', '#070a1e'], [4.5, '#1a2560', '#0a0f2a'], [6, '#3a3f8f', '#9a5a8e'], [7.5, '#1f4fa3', '#12306e'],
  [12, '#2a72c4', '#15417f'], [15.5, '#2d6cb5', '#1b3d78'], [17.3, '#f2894a', '#7a3a6e'], [18.6, '#8a3e6e', '#2a1f55'],
  [20, '#1b2a6b', '#0b1026'], [24, '#151f55', '#070a1e'],
];
const TEMAS = { aurora: ['#0e2a4a', '#050b1c', 1], meteoros: ['#1a1450', '#05060f', 1], praia: ['#ff8e6e', '#24407a', 0], cerrado: ['#15123a', '#5a2c1e', 0.9] };
const mix = (a, b, t) => '#' + [1, 3, 5].map((i) => Math.round(parseInt(a.substr(i, 2), 16) * (1 - t) + parseInt(b.substr(i, 2), 16) * t).toString(16).padStart(2, '0')).join('');
let ceu = { estrelas: 1, sol: null };
function calcCeu() {
  const tema = plus ? db.get('tema', 'auto') : 'auto';
  if (TEMAS[tema]) { const [t, b, e] = TEMAS[tema]; return { topo: t, base: b, estrelas: e, sol: tema === 'praia' ? 0.93 : null, tema }; }
  const d = new Date(); const h = db.get('ceuHora', true) ? d.getHours() + d.getMinutes() / 60 : 22;
  let i = QUADROS.findLastIndex((q) => q[0] <= h); i = Math.min(Math.max(i, 0), QUADROS.length - 2);
  const a = QUADROS[i], b = QUADROS[i + 1], t = Math.min(1, Math.max(0, (h - a[0]) / (b[0] - a[0])));
  const est = h < 5 || h >= 19.5 ? 1 : h < 6.5 ? 1 - (h - 5) / 1.5 : h > 18.3 ? (h - 18.3) / 1.2 : 0;
  return { topo: mix(a[1], b[1], t), base: mix(a[2], b[2], t), estrelas: Math.min(1, Math.max(0, est)), sol: h >= 5.8 && h <= 18.6 ? (h - 5.8) / 12.8 : null, hora: h };
}
function aplicarCeu() {
  ceu = calcCeu();
  document.documentElement.style.setProperty('--topo', ceu.topo);
  document.documentElement.style.setProperty('--base', ceu.base);
}
function animarEstrelas() {
  const c = $('#ceu'), x = c.getContext('2d');
  let s = 11; const r = () => (s = (s * 16807) % 2147483647) / 2147483647;
  const pts = Array.from({ length: 70 }, () => [r(), r() * 0.75, 0.6 + r() * 1.6, r()]);
  function quadro(t) {
    const dpr = devicePixelRatio || 1;
    if (c.width !== innerWidth * dpr) { c.width = innerWidth * dpr; c.height = innerHeight * dpr; }
    x.clearRect(0, 0, c.width, c.height);
    if (ceu.estrelas > 0.02) {
      for (const [px, py, raio, f] of pts) {
        const a = (0.3 + 0.5 * (0.5 + 0.5 * Math.sin(t / 900 + f * 20))) * ceu.estrelas;
        x.fillStyle = `rgba(255,255,255,${a})`; x.beginPath(); x.arc(px * c.width, py * c.height, raio * dpr, 0, 7); x.fill();
      }
    }
    if (ceu.tema === 'aurora') {
      ['#5ee6a8', '#7c8cff', '#3fd0b0'].forEach((cor, k) => {
        const y0 = c.height * (0.12 + k * 0.07);
        const g = x.createLinearGradient(0, y0 - 30 * dpr, 0, y0 + 160 * dpr); g.addColorStop(0, cor + '55'); g.addColorStop(1, cor + '00');
        x.fillStyle = g; x.beginPath(); x.moveTo(0, y0);
        for (let px = 0; px <= c.width; px += 12) x.lineTo(px, y0 + Math.sin((px / c.width) * 6.28 * (1.3 + k * 0.4) + t / 1400 + k) * 30 * dpr);
        x.lineTo(c.width, y0 + 160 * dpr); x.lineTo(0, y0 + 160 * dpr); x.fill();
      });
    }
    if (ceu.tema === 'meteoros') {
      for (let k = 0; k < 3; k++) {
        const f = ((t / 3000) + k * 0.37) % 1;
        if (f < 0.25) {
          const p = f / 0.25, sx = c.width * (0.2 + 0.3 * k), sy = c.height * (0.05 + 0.08 * k);
          const cx = sx + p * c.width * 0.35, cy = sy + p * c.height * 0.2;
          const g = x.createLinearGradient(cx - 70 * dpr, cy - 40 * dpr, cx, cy); g.addColorStop(0, 'rgba(255,255,255,0)'); g.addColorStop(1, `rgba(255,255,255,${0.9 * (1 - p)})`);
          x.strokeStyle = g; x.lineWidth = 2 * dpr; x.beginPath(); x.moveTo(cx - 70 * dpr, cy - 40 * dpr); x.lineTo(cx, cy); x.stroke();
        }
      }
    }
    requestAnimationFrame(quadro);
  }
  requestAnimationFrame(quadro);
}

// ===================== sons =====================
let ac = null;
function audio() {
  if (!ac) {
    ac = new (window.AudioContext || window.webkitAudioContext)();
    try { if (navigator.audioSession) navigator.audioSession.type = 'playback'; } catch (e) {}
  }
  if (ac.state === 'suspended') ac.resume();
  return ac;
}
/** "plinn" do sininho de máquina de escrever */
function plinn() {
  const a = audio(), t0 = a.currentTime + 0.02;
  const n = a.createBuffer(1, a.sampleRate * 0.015, a.sampleRate), d = n.getChannelData(0);
  for (let i = 0; i < d.length; i++) d[i] = (Math.random() * 2 - 1) * Math.exp(-i / (a.sampleRate * 0.0025)) * 0.5;
  const ns = a.createBufferSource(); ns.buffer = n; ns.connect(a.destination); ns.start(t0);
  [[2093, 0.3, 0.55], [4199, 0.12, 0.28], [5767, 0.08, 0.14], [3136, 0.07, 0.35]].forEach(([f, v, tau]) => {
    const o = a.createOscillator(), g = a.createGain();
    o.frequency.value = f; g.gain.setValueAtTime(0, t0 + 0.045); g.gain.linearRampToValueAtTime(v, t0 + 0.05);
    g.gain.exponentialRampToValueAtTime(0.0001, t0 + 0.05 + tau * 5);
    o.connect(g).connect(a.destination); o.start(t0 + 0.04); o.stop(t0 + 0.05 + tau * 5);
  });
}
const AMBIENTES = [['chuva', '🌧 Chuva'], ['trem', '🚆 Trem'], ['lareira', '🔥 Lareira'], ['cafe', '☕ Café']];
let ambienteFonte = null, ambienteAtual = null;
function gerarAmbiente(tipo) {
  const a = audio(), sr = a.sampleRate, n = sr * 8, s = new Float32Array(n);
  let lp = 0, lp2 = 0, br = 0;
  const rnd = Math.random;
  if (tipo === 'chuva') {
    for (let i = 0; i < n; i++) { const w = rnd() * 2 - 1; lp += 0.35 * (w - lp); lp2 += 0.06 * (w - lp2); s[i] = (lp - lp2) * 0.9 + lp2 * 0.5; }
    for (let k = 0; k < 260; k++) { const p = Math.floor(rnd() * (n - 800)), am = 0.15 + rnd() * 0.35, f = 1500 + rnd() * 2500; for (let j = 0; j < 700; j++) s[p + j] += am * Math.sin((2 * Math.PI * f * j) / sr) * Math.exp(-j / 80); }
  } else if (tipo === 'trem') {
    for (let i = 0; i < n; i++) { br = (br + (rnd() * 2 - 1) * 0.02) * 0.995; s[i] = br * 6 * (0.85 + 0.15 * Math.sin((2 * Math.PI * 0.4 * i) / sr)); }
    for (let t = 0.15; t < 7.8; t += 1) for (const dt of [0, 0.16]) { const p = Math.floor((t + dt) * sr); for (let j = 0; j < 3600 && p + j < n; j++) { lp += 0.2 * ((rnd() * 2 - 1) - lp); s[p + j] += lp * 1.6 * Math.exp(-j / 520) + 0.25 * Math.sin((2 * Math.PI * 95 * j) / sr) * Math.exp(-j / 1000); } }
  } else if (tipo === 'lareira') {
    for (let i = 0; i < n; i++) { br = (br + (rnd() * 2 - 1) * 0.02) * 0.997; s[i] = br * 4; }
    for (let k = 0; k < 420; k++) { const p = Math.floor(rnd() * (n - 600)), am = 0.1 + rnd() * (rnd() < 0.08 ? 0.9 : 0.3), d = 40 + Math.floor(rnd() * 240); for (let j = 0; j < d; j++) s[p + j] += (rnd() * 2 - 1) * am * Math.exp(-j / (d / 4)); }
  } else {
    for (let i = 0; i < n; i++) { const w = rnd() * 2 - 1; lp += 0.08 * (w - lp); lp2 += 0.02 * (lp - lp2); s[i] = (lp - lp2) * 3.5 * (0.6 + 0.4 * Math.sin((2 * Math.PI * 0.7 * i) / sr + Math.sin((2 * Math.PI * 0.13 * i) / sr) * 3)); }
    for (let k = 0; k < 9; k++) { const p = Math.floor(rnd() * (n - 12000)), f = 2400 + rnd() * 1500; for (let j = 0; j < 12000; j++) s[p + j] += 0.18 * Math.sin((2 * Math.PI * f * j) / sr) * Math.exp(-j / 1800); }
  }
  const fade = sr / 2;
  for (let k = 0; k < fade; k++) { const t = k / fade; s[k] = s[k] * t + s[n - fade + k] * (1 - t); }
  let pico = 1e-6; for (let i = 0; i < n - fade; i++) pico = Math.max(pico, Math.abs(s[i]));
  const buf = a.createBuffer(1, n - fade, sr), d = buf.getChannelData(0);
  for (let i = 0; i < n - fade; i++) d[i] = (s[i] / pico) * 0.6;
  return buf;
}
const cacheAmb = {};
function tocarAmbiente(tipo) {
  pararAmbiente(); if (!tipo) return;
  const a = audio(); const src = a.createBufferSource();
  src.buffer = cacheAmb[tipo] ||= gerarAmbiente(tipo); src.loop = true; src.connect(a.destination); src.start();
  ambienteFonte = src; ambienteAtual = tipo;
}
function pararAmbiente() { try { ambienteFonte && ambienteFonte.stop(); } catch (e) {} ambienteFonte = null; ambienteAtual = null; }
function escolherAmbiente(aoMudar) {
  if (!plus) { pedirPlus('Os sons ambiente pra ler são do Plus'); return; }
  const m = modal(`<h2>Som pra ler</h2>${chips(AMBIENTES, ambienteAtual, 'amb')}<p class="mini">Fica ótimo com fone.</p><div class="linha"><button class="btn sec cresce" id="silencio">Silêncio</button><button class="btn cresce" id="pronto">Pronto</button></div>`);
  m.querySelectorAll('[data-amb]').forEach((b) => b.onclick = () => { tocarAmbiente(b.dataset.amb); m.querySelectorAll('[data-amb]').forEach((x) => x.classList.toggle('on', x === b)); aoMudar && aoMudar(); });
  $('#silencio', m).onclick = () => { pararAmbiente(); m.remove(); aoMudar && aoMudar(); };
  $('#pronto', m).onclick = () => m.remove();
}

// ===================== Plus =====================
const CHAVE_PUBLICA = 'MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAES7L3Xwdy43klwO6OwFj/1y1ZzHNaJXAt/FbApHYlwIBwVWykdW01xzab/v3+tLO0CJz9BUJaZWh6+06GCScZcg==';
const LIMITE_ESTANTE = 3;
let plus = false;
const b64d = (s) => { s = s.replace(/-/g, '+').replace(/_/g, '/'); s += '==='.slice((s.length + 3) % 4); return Uint8Array.from(atob(s), (c) => c.charCodeAt(0)); };
async function verificarCodigo(codigo) {
  try {
    const [p, sg] = codigo.replace(/^ACORDA-/, '').split('.');
    const chave = await crypto.subtle.importKey('spki', b64d(CHAVE_PUBLICA), { name: 'ECDSA', namedCurve: 'P-256' }, false, ['verify']);
    const dados = b64d(p);
    const ok = await crypto.subtle.verify({ name: 'ECDSA', hash: 'SHA-256' }, chave, b64d(sg), dados);
    return ok ? JSON.parse(new TextDecoder().decode(dados)).n || 'Plus' : null;
  } catch (e) { return null; }
}
// número da compra (id do pagamento) guardado dentro do código; serve pra restaurar junto com o e-mail
function numeroCompra() {
  try { const c = db.get('plus_codigo'); if (!c) return ''; const p = c.replace(/^ACORDA-/, '').split('.')[0]; return String(JSON.parse(new TextDecoder().decode(b64d(p))).i || ''); } catch (e) { return ''; }
}
const LINKS_LEGAIS = `<p class="mini" style="text-align:center;margin:0">Arrependeu? Devolvemos o valor em até 7 dias.<br>
  <a href="../termos.html" target="_blank" style="color:var(--sol)">Termos</a> · <a href="../termos.html#reembolso" target="_blank" style="color:var(--sol)">Reembolso</a> · <a href="../privacidade.html" target="_blank" style="color:var(--sol)">Privacidade</a> · <a href="mailto:lucas.braun53@gmail.com" style="color:var(--sol)">Contato</a></p>`;
async function carregarPlus() { const c = db.get('plus_codigo'); plus = c ? !!(await verificarCodigo(c)) : false; }
async function ativarPlus(c) {
  c = String(c || '').replace(/\s+/g, '');
  if (await verificarCodigo(c)) { db.set('plus_codigo', c); plus = true; plinn(); toast('Plus ativado! ✦'); aplicarCeu(); return true; }
  return false;
}
let apiBase;
async function api() {
  if (apiBase !== undefined) return apiBase;
  try { apiBase = ((await (await fetch('../config.json', { cache: 'no-store' })).json()).plus_api || '').replace(/\/$/, '') || null; } catch (e) { apiBase = null; }
  return apiBase;
}
function pedirPlus(motivo) { if (motivo) toast(motivo); telaPlus(); }
function telaPlus() {
  const itens = [
    ['📚', 'Estante sem limite', 'Quantos livros quiser na sua estante'],
    ['🌧️', 'Sons pra ler', 'Chuva, trem nos trilhos, lareira e café'],
    ['🌌', 'Céus exclusivos', 'Aurora, chuva de meteoros, praia e cerrado'],
    ['🎮', 'Jogos extras', 'Fases extras da Memória e de Apague as Luzes'],
    ['🤖', 'Vale no Android também', 'No app Android, o mesmo e-mail libera passaporte de viagens, estatísticas e muito mais'],
  ];
  const s = abrirSobre(`
    <div class="cabec"><button class="voltar" id="volta" aria-label="Voltar">‹</button></div>
    <div class="pilha">
      <div class="card" style="background:linear-gradient(135deg,#3a2368,#ff7a45d9,#ffb547);border:0">
        <div style="font-size:30px">✦</div><h1>Acorda Aí Plus</h1>
        <p style="margin:0;opacity:.92">${plus ? 'Ativo. Obrigado por apoiar o app! 💛' : 'Leitura e jogos ainda mais gostosos. Pagamento único, vale pra sempre.'}</p>
      </div>
      ${itens.map(([e, t, d]) => `<div class="card" style="flex-direction:row;align-items:center;padding:14px"><span style="font-size:26px;width:40px">${e}</span><div><b>${t}</b><div class="mini">${d}</div></div></div>`).join('')}
      ${plus && numeroCompra() ? `<div class="card" style="padding:14px"><b>Número da compra: ${esc(numeroCompra())}</b><div class="mini">Guarde junto com o e-mail da compra: os dois recuperam o Plus em outro aparelho.</div></div>` : ''}
      ${plus ? LINKS_LEGAIS : `
      <div class="card" id="compra">
        <h2 style="text-align:center">R$ 14,49 · pagamento único</h2>
        <p class="mini" style="text-align:center;margin:0">Pague pelo Pix aqui mesmo. O Plus libera na hora, sozinho.</p>
        <p class="mini" style="text-align:center;margin:0">O Pix aparece no nome de <b>Lucas V. Braun</b>, o desenvolvedor do Acorda Aí 🙂</p>
        <input type="text" id="pnome" placeholder="Seu nome" maxlength="40" value="${esc(db.get('nome', ''))}">
        <input type="email" id="pemail" placeholder="Seu e-mail" value="${esc(db.get('email', ''))}">
        <p class="mini" style="margin:0">O e-mail serve pra recuperar o Plus em outro celular.</p>
        <div id="paviso" class="mini" style="color:var(--pausa)"></div>
        <button class="btn" id="pagar">Pagar com Pix</button>
        <p class="mini" style="text-align:center;margin:0">Ao pagar, você concorda com os Termos de uso do Acorda Aí.</p>
        <details><summary class="mini" style="color:var(--sol);text-align:center">Já comprei: restaurar compra</summary>
          <p class="mini">Digite acima o e-mail usado na compra e aqui o número da compra (aparece na tela do Plus de quem já comprou). Perdeu o número? Escreva pra lucas.braun53@gmail.com.</p>
          <input type="text" inputmode="numeric" id="pnum" placeholder="Número da compra" maxlength="20">
          <button class="btn sec" id="restaurar">Restaurar</button>
        </details>
      </div>
      <details class="card"><summary class="mini">Tenho um código de ativação</summary>
        <textarea id="pcod" rows="3" placeholder="ACORDA-…"></textarea>
        <button class="btn sec" id="pativar">Ativar</button></details>
      ${LINKS_LEGAIS}`}
    </div>`);
  $('#volta', s).onclick = fecharSobre;
  if (plus) return;
  const aviso = (m) => { $('#paviso', s).textContent = m || ''; };
  $('#pativar', s).onclick = async () => { if (await ativarPlus($('#pcod', s).value)) telaPlus(); else toast('Código inválido'); };
  $('#restaurar', s).onclick = async () => {
    const email = $('#pemail', s).value.trim(); if (!email.includes('@')) return aviso('Digite o e-mail usado na compra');
    const num = $('#pnum', s).value.replace(/\D/g, ''); if (num.length < 6) return aviso('Digite o número da compra');
    const b = await api(); if (!b) return aviso('Compra indisponível no momento');
    try { const r = await (await fetch(`${b}/restaurar?email=${encodeURIComponent(email)}&id=${num}`)).json(); if (r.status === 'approved' && (await ativarPlus(r.codigo))) telaPlus(); else aviso(r.status === 'limite' ? 'Muitas tentativas. Espere uma hora.' : 'Não achei compra aprovada com esse e-mail e esse número.'); } catch (e) { aviso('Sem conexão. Tente de novo.'); }
  };
  $('#pagar', s).onclick = async () => {
    const nome = $('#pnome', s).value.trim(), email = $('#pemail', s).value.trim();
    if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email)) return aviso('Digite um e-mail válido');
    db.set('nome', nome); db.set('email', email);
    const b = await api(); if (!b) return aviso('Compra indisponível no momento');
    $('#pagar', s).disabled = true; $('#pagar', s).textContent = 'Gerando Pix…';
    try {
      const r = await (await fetch(`${b}/criar`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email, nome }) })).json();
      if (r.erro) throw new Error(r.erro);
      db.set('pix', { id: String(r.id), copia: r.copiaecola, qr: r.qr, em: Date.now() });
      mostrarPix();
    } catch (e) { aviso(e.message || 'Não consegui gerar o Pix'); $('#pagar', s).disabled = false; $('#pagar', s).textContent = 'Pagar com Pix'; }
  };
  const pend = db.get('pix'); if (pend && Date.now() - pend.em < 3600e3) mostrarPix();
}
function mostrarPix() {
  const p = db.get('pix'); const box = $('#compra'); if (!p || !box) return;
  box.innerHTML = `<h2 style="text-align:center">Pague R$ 14,49 pelo Pix</h2>
    <p class="mini" style="text-align:center;margin:0">Copie o código e cole no app do seu banco (Pix copia e cola).</p>
    <p class="mini" style="text-align:center;margin:0">O Pix aparece no nome de <b>Lucas V. Braun</b>, o desenvolvedor do Acorda Aí 🙂</p>
    ${p.qr ? `<img alt="QR do Pix" src="data:image/png;base64,${p.qr}" style="width:210px;height:210px;margin:0 auto;background:#fff;border-radius:16px;padding:10px">` : ''}
    <button class="btn" id="copiar">Copiar código Pix</button>
    <p style="text-align:center;margin:0">⏳ Esperando o pagamento… o Plus libera sozinho.</p>
    <button class="btn sec" id="cancelar">Cancelar</button>`;
  $('#copiar').onclick = async () => { try { await navigator.clipboard.writeText(p.copia); toast('Código Pix copiado!'); } catch (e) { modal(`<h2>Código Pix</h2><textarea rows="5">${esc(p.copia)}</textarea>`); } };
  $('#cancelar').onclick = () => { db.set('pix', null); telaPlus(); };
  conferirPix(true);
}
let conferindo = 0;
async function conferirPix(repetir) {
  const p = db.get('pix'); if (!p || plus) return;
  const b = await api(); if (!b) return;
  try {
    const r = await (await fetch(`${b}/status?id=${p.id}`)).json();
    if (r.status === 'approved' && (await ativarPlus(r.codigo))) { db.set('pix', null); toast('Pagamento confirmado! Plus ativado ✦'); if ($('#sobre').classList.contains('on')) telaPlus(); return; }
    if (['cancelled', 'rejected', 'expired'].includes(r.status)) { db.set('pix', null); return; }
  } catch (e) {}
  if (repetir && $('#compra')) { clearTimeout(conferindo); conferindo = setTimeout(() => conferirPix(true), 4000); }
}

// ===================== ajustes =====================
ABAS.ajustes = function () {
  const tema = plus ? db.get('tema', 'auto') : 'auto';
  const t = $('#tela');
  t.innerHTML = `<div class="pilha">
    <div><h1>Ajustes</h1><p class="sub">Aparência, Plus e sobre o app</p></div>
    ${plus ? '<div class="plus" id="abrePlus"><b style="color:var(--sol)">✦</b><span class="cresce"><b>Acorda Aí Plus ativo</b></span></div>'
      : '<div class="plus" id="abrePlus"><b style="color:var(--sol)">✦</b><span class="cresce">Conheça o Acorda Aí Plus: estante sem limite, sons pra ler, céus exclusivos</span><b style="color:var(--sol)">Ver</b></div>'}
    <div class="card"><h2>Aparência</h2>
      ${troca('tHora', 'Cores conforme o horário', 'Madrugada estrelada, manhã azul, laranja do entardecer', db.get('ceuHora', true))}
      <div class="linha"><span class="mini">Céu do app</span><span class="selo">✦ Plus</span></div>
      ${chips([['auto', 'Automático'], ['aurora', 'Aurora'], ['meteoros', 'Meteoros'], ['praia', 'Praia'], ['cerrado', 'Cerrado']], tema, 'tema')}
    </div>
    <div class="card"><h2>Sobre</h2>
      <p class="mini" style="margin:0">Esta é a versão web do Acorda Aí, feita pra iPhone. Leitura e jogos funcionam normalmente, até sem internet. O alarme de viagem só funciona com a tela ligada; no Android ele funciona com a tela bloqueada.</p>
      <p class="mini" style="margin:0">Pra instalar: no Safari, toque em Compartilhar e depois em "Adicionar à Tela de Início".</p>
    </div></div>`;
  $('#abrePlus').onclick = telaPlus;
  $('#tHora').onclick = () => { db.set('ceuHora', !db.get('ceuHora', true)); aplicarCeu(); ABAS.ajustes(); };
  t.querySelectorAll('[data-tema]').forEach((b) => b.onclick = () => {
    if (b.dataset.tema !== 'auto' && !plus) return pedirPlus('Os céus exclusivos são do Plus');
    db.set('tema', b.dataset.tema); aplicarCeu(); ABAS.ajustes();
  });
};

// ===================== início =====================
function iniciarApp() {
  document.querySelectorAll('#abas button').forEach((b) => b.onclick = () => irAba(b.dataset.aba));
  document.addEventListener('pointerdown', () => audio(), { once: true });
  aplicarCeu(); setInterval(aplicarCeu, 60000); animarEstrelas();
  carregarPlus().then(() => { aplicarCeu(); irAba(db.get('viagemAtiva') ? 'viagem' : 'viagem'); conferirPix(false); });
  if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => {});
}
