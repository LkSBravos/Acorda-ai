'use strict';
// ===================== gatinho da estante: pelagens e roupinhas =====================
const PELAGENS = [
  ['laranja', 'Laranjinha', { b: '#f2a057', e: '#c46a2a', c: '#ffd7a6', listras: true }],
  ['cinza', 'Cinza rajado', { b: '#9aa3ae', e: '#5b636e', c: '#d3d9e0', listras: true }],
  ['preto', 'Pretinho', { b: '#33323b', e: '#18171d', c: '#55545f', listras: false }],
  ['branco', 'Branquinho', { b: '#f3efe8', e: '#cdc4b8', c: '#ffffff', listras: false }],
  ['frajola', 'Frajola', { b: '#2e2d35', e: '#16151a', c: '#4d4c56', listras: false, peito: '#f6f3ee' }],
  ['siames', 'Siamês', { b: '#eadbc4', e: '#c9b394', c: '#fbf3e6', listras: false, pontas: '#5a4033' }],
  ['tricolor', 'Tricolor', { b: '#f6f2ea', e: '#d3c9bb', c: '#ffffff', listras: false, manchas: ['#e08a3c', '#2f2b30'] }],
];
const ROUPAS = [
  ['nada', 'Sem roupa'], ['lacinho', 'Lacinho'], ['gravata', 'Gravatinha'], ['cachecol', 'Cachecol'], ['bandana', 'Bandana'],
  ['natal', 'Gorro de Natal'], ['festa', 'Chapéu de festa'], ['coroa', 'Coroa'], ['bruxa', 'Chapéu de bruxa'], ['oculos', 'Óculos escuros'], ['torcedor', 'Camisa canarinho'],
];
const GATO_GRATIS = new Set(['laranja', 'nada']);

/** Gato dormindo enroladinho. x/base = canto esquerdo e chão da prateleira, w = largura (≈76). */
function gatoReal(c, x, base, w, t, pelId, roupa) {
  const P = (PELAGENS.find((p) => p[0] === pelId) || PELAGENS[0])[2];
  const resp = 1 + 0.035 * Math.sin(t * 2.6);
  const bx = x + 6, bw = w - 24, topo = base - 27 * resp;           // corpo
  const hx = x + w - 17, hy = base - 13;                             // cabeça
  const corPonta = P.pontas || P.e;
  // sombra
  c.beginPath(); c.ellipse(x + w / 2, base - 1, w / 2 - 2, 4, 0, 0, 7); c.fillStyle = 'rgba(0,0,0,.32)'; c.fill();
  // cauda passando por trás e enrolando na frente
  c.save(); c.lineCap = 'round';
  c.beginPath(); c.moveTo(bx + 4, base - 8); c.bezierCurveTo(bx - 6, base - 4, bx - 2, base + 1, bx + 14, base - 1.5); c.bezierCurveTo(bx + 30, base - 3, bx + 40, base - 2, hx - 12, base - 3);
  c.strokeStyle = P.e; c.lineWidth = 7.5; c.stroke(); c.strokeStyle = P.b; c.lineWidth = 5.5; c.stroke();
  if (P.listras) for (let k = 0; k < 4; k++) { const u = 0.25 + k * 0.17; c.beginPath(); c.arc(bx + 6 + u * 44, base - 2.5, 3, 0.6, 2.5); c.strokeStyle = P.e; c.lineWidth = 1.3; c.stroke(); }
  c.beginPath(); c.arc(hx - 12, base - 3, 2.8, 0, 7); c.fillStyle = corPonta; c.fill();
  c.restore();
  // corpo (feijão)
  corpoGato(c, bx, bw, topo, base);
  const g = c.createLinearGradient(0, topo, 0, base); g.addColorStop(0, P.c); g.addColorStop(0.35, P.b); g.addColorStop(1, P.e);
  c.fillStyle = g; c.fill();
  c.save(); c.clip();
  // manchas / listras / pelos
  if (P.manchas) { c.fillStyle = P.manchas[0]; c.beginPath(); c.ellipse(bx + bw * 0.3, topo + 7, 11, 8, -0.3, 0, 7); c.fill(); c.fillStyle = P.manchas[1]; c.beginPath(); c.ellipse(bx + bw * 0.68, topo + 5, 9, 7, 0.4, 0, 7); c.fill(); }
  if (P.listras) for (let k = 0; k < 6; k++) { const xx = bx + 6 + k * (bw - 8) / 6; c.beginPath(); c.moveTo(xx - 2, topo - 1); c.quadraticCurveTo(xx + 3, topo + 9, xx - 1, topo + 16); c.strokeStyle = P.e; c.globalAlpha = 0.55; c.lineWidth = 2.2; c.lineCap = 'round'; c.stroke(); c.globalAlpha = 1; }
  for (let k = 0; k < 26; k++) { const xx = bx + 2 + ((k * 37) % 100) / 100 * bw, yy = topo + 3 + ((k * 53) % 100) / 100 * 20; c.beginPath(); c.moveTo(xx, yy); c.lineTo(xx + 1.5, yy + 2.5); c.strokeStyle = k % 2 ? 'rgba(255,255,255,.16)' : 'rgba(0,0,0,.1)'; c.lineWidth = 0.6; c.stroke(); }
  // coxa traseira
  c.beginPath(); c.ellipse(bx + 9, base - 9, 9, 8, -0.2, 0, 7); c.fillStyle = 'rgba(0,0,0,.08)'; c.fill();
  c.beginPath(); c.ellipse(bx + 8, base - 10, 8, 7, -0.2, Math.PI * 1.1, Math.PI * 1.9); c.strokeStyle = 'rgba(0,0,0,.18)'; c.lineWidth = 1; c.stroke();
  c.restore();
  if (P.peito) { c.beginPath(); c.ellipse(hx - 9, base - 6, 7, 6, 0, 0, 7); c.fillStyle = P.peito; c.fill(); }
  // patinhas da frente
  const pata = P.pontas || P.peito || P.c;
  [[hx - 15, base - 3.2], [hx - 8, base - 2.8]].forEach(([px, py]) => { c.beginPath(); c.ellipse(px, py, 4.4, 2.9, 0, 0, 7); c.fillStyle = pata; c.fill(); c.strokeStyle = 'rgba(0,0,0,.2)'; c.lineWidth = 0.6; c.stroke(); });
  // roupa do corpo (por baixo da cabeça)
  roupaCorpo(c, roupa, hx, hy, bx, bw, topo, base);
  // orelhas
  const orelha = (sx) => {
    c.beginPath(); c.moveTo(hx + sx * 3, hy - 8); c.quadraticCurveTo(hx + sx * 8, hy - 19, hx + sx * 10.5, hy - 17); c.quadraticCurveTo(hx + sx * 12, hy - 9, hx + sx * 11, hy - 4); c.closePath();
    c.fillStyle = P.pontas || P.b; c.fill(); c.strokeStyle = 'rgba(0,0,0,.18)'; c.lineWidth = 0.6; c.stroke();
    c.beginPath(); c.moveTo(hx + sx * 5, hy - 8); c.quadraticCurveTo(hx + sx * 8.5, hy - 15.5, hx + sx * 9.8, hy - 14); c.lineTo(hx + sx * 9.8, hy - 7); c.closePath(); c.fillStyle = '#f2a7b0'; c.fill();
  };
  orelha(-1); orelha(1);
  // cabeça
  c.beginPath(); c.ellipse(hx, hy, 12.5, 10.5, 0, 0, 7);
  const gh = c.createRadialGradient(hx - 3, hy - 5, 1, hx, hy, 14); gh.addColorStop(0, P.c); gh.addColorStop(0.55, P.b); gh.addColorStop(1, P.e);
  c.fillStyle = gh; c.fill();
  // bochechas fofas
  [[-1, 1], [1, 1]].forEach(([sx]) => { c.beginPath(); c.moveTo(hx + sx * 9, hy + 1); c.lineTo(hx + sx * 13.5, hy + 4); c.lineTo(hx + sx * 9.5, hy + 5.5); c.fillStyle = P.b; c.fill(); });
  if (P.manchas) { c.save(); c.beginPath(); c.ellipse(hx, hy, 12.5, 10.5, 0, 0, 7); c.clip(); c.fillStyle = P.manchas[0]; c.beginPath(); c.ellipse(hx - 7, hy - 6, 7, 6, 0, 0, 7); c.fill(); c.fillStyle = P.manchas[1]; c.beginPath(); c.ellipse(hx + 8, hy - 7, 6, 5, 0, 0, 7); c.fill(); c.restore(); }
  if (P.pontas) { c.beginPath(); c.ellipse(hx, hy + 2.5, 7.5, 6.5, 0, 0, 7); c.fillStyle = rgbaHex(P.pontas, 0.75); c.fill(); }
  if (P.peito) { c.beginPath(); c.ellipse(hx, hy + 4, 6, 4.8, 0, 0, 7); c.fillStyle = P.peito; c.fill(); }
  if (P.listras) { c.strokeStyle = P.e; c.lineWidth = 1.2; c.lineCap = 'round'; [[-3, -9.5, -2, -5], [0, -10.3, 0, -5.5], [3, -9.5, 2, -5]].forEach(([a, b2, cc, dd]) => { c.beginPath(); c.moveTo(hx + a, hy + b2); c.lineTo(hx + cc, hy + dd); c.stroke(); }); }
  // olhos fechados
  const escuro = P.b === '#33323b' || P.b === '#2e2d35';
  c.strokeStyle = escuro ? '#c9c2d8' : '#3a2a22'; c.lineWidth = 1.2; c.lineCap = 'round';
  [-5, 5].forEach((ex) => { c.beginPath(); c.arc(hx + ex, hy - 0.5, 2.6, 0.25, Math.PI - 0.25); c.stroke(); c.beginPath(); c.moveTo(hx + ex + (ex > 0 ? 2.4 : -2.4), hy + 0.6); c.lineTo(hx + ex + (ex > 0 ? 3.6 : -3.6), hy + 0.2); c.stroke(); });
  // nariz e boquinha
  c.beginPath(); c.moveTo(hx - 1.6, hy + 3); c.lineTo(hx + 1.6, hy + 3); c.lineTo(hx, hy + 4.6); c.closePath(); c.fillStyle = '#e9849a'; c.fill();
  c.beginPath(); c.arc(hx - 1.2, hy + 5, 1.2, 0, Math.PI); c.arc(hx + 1.2, hy + 5, 1.2, 0, Math.PI); c.strokeStyle = escuro ? '#c9c2d8' : '#3a2a22'; c.lineWidth = 0.7; c.stroke();
  // bigodes
  c.strokeStyle = 'rgba(255,255,255,.75)'; c.lineWidth = 0.55;
  [-1, 1].forEach((sx) => [[-0.6, 0], [0, 1.6], [0.6, 3]].forEach(([inc, dy]) => { c.beginPath(); c.moveTo(hx + sx * 4.5, hy + 4 + dy * 0.5); c.quadraticCurveTo(hx + sx * 11, hy + 3 + dy + inc, hx + sx * 16, hy + 3 + dy * 1.4 + inc * 2); c.stroke(); }));
  roupaPescoco(c, roupa, hx, hy);
  roupaCabeca(c, roupa, hx, hy);
  // zzz
  const z = (t * 0.5) % 1; c.font = `bold ${7 + z * 4}px sans-serif`; c.fillStyle = `rgba(255,255,255,${0.75 * (1 - z)})`; c.fillText('z', hx + 10 + z * 6, hy - 14 - z * 10);
}
function rgbaHex(h, a) { const n = parseInt(h.slice(1), 16); return `rgba(${n >> 16},${(n >> 8) & 255},${n & 255},${a})`; }

function corpoGato(c, bx, bw, topo, base) {
  c.beginPath(); c.moveTo(bx, base - 4);
  c.bezierCurveTo(bx - 3, topo + 8, bx + bw * 0.18, topo - 2, bx + bw * 0.5, topo);
  c.bezierCurveTo(bx + bw * 0.85, topo + 1, bx + bw + 4, topo + 10, bx + bw + 2, base - 4);
  c.closePath();
}
function roupaCorpo(c, r, hx, hy, bx, bw, topo, base) {
  if (r !== 'torcedor') return;
  c.save(); corpoGato(c, bx, bw, topo, base); c.clip();
  const g = c.createLinearGradient(0, topo, 0, base); g.addColorStop(0, '#ffe066'); g.addColorStop(1, '#e8b400');
  c.fillStyle = g; c.fillRect(bx + bw * 0.12, topo - 5, bw, 40);
  c.fillStyle = '#1f9e55'; c.fillRect(bx + bw * 0.12, topo - 5, 3.5, 40); c.fillRect(bx + bw - 4, topo - 5, 6, 40);
  c.restore();
  c.font = 'bold 9px sans-serif'; c.fillStyle = '#1f5fbf'; c.fillText('10', bx + bw * 0.45, base - 10);
}
function roupaPescoco(c, r, hx, hy) {
  const nx = hx - 2, ny = hy + 10; // logo abaixo do queixo
  if (r === 'gravata') {
    c.fillStyle = '#d7263d';
    c.beginPath(); c.moveTo(nx, ny); c.lineTo(nx - 6.5, ny - 4); c.lineTo(nx - 6.5, ny + 4); c.closePath(); c.fill();
    c.beginPath(); c.moveTo(nx, ny); c.lineTo(nx + 6.5, ny - 4); c.lineTo(nx + 6.5, ny + 4); c.closePath(); c.fill();
    c.beginPath(); c.arc(nx, ny, 2, 0, 7); c.fillStyle = '#a3172b'; c.fill();
  } else if (r === 'cachecol') {
    c.beginPath(); c.roundRect(hx - 12, hy + 6.5, 22, 6, 3);
    c.save(); c.clip(); for (let k = 0; k < 8; k++) { c.fillStyle = k % 2 ? '#2f6fd6' : '#ffd23f'; c.fillRect(hx - 12 + k * 3, hy + 6, 3, 8); } c.restore();
    c.save(); c.translate(hx - 9, hy + 10); c.rotate(0.35);
    for (let k = 0; k < 4; k++) { c.fillStyle = k % 2 ? '#2f6fd6' : '#ffd23f'; c.fillRect(-2.6, k * 3, 5.2, 3); }
    c.restore();
  } else if (r === 'bandana') {
    c.beginPath(); c.moveTo(hx - 10, hy + 6); c.quadraticCurveTo(hx, hy + 9, hx + 8, hy + 6); c.lineTo(hx - 2, hy + 15); c.closePath(); c.fillStyle = '#2f6fd6'; c.fill();
    c.fillStyle = '#fff'; [[hx - 4, hy + 8.5], [hx + 2, hy + 8.5], [hx - 1, hy + 11.5]].forEach(([a, b]) => { c.beginPath(); c.arc(a, b, 0.9, 0, 7); c.fill(); });
  }
}
function roupaCabeca(c, r, hx, hy) {
  if (r === 'lacinho') {
    const lx = hx - 8, ly = hy - 12; c.fillStyle = '#ff6fa8';
    c.beginPath(); c.moveTo(lx, ly); c.lineTo(lx - 6, ly - 4); c.lineTo(lx - 5, ly + 4); c.closePath(); c.fill();
    c.beginPath(); c.moveTo(lx, ly); c.lineTo(lx + 6, ly - 4); c.lineTo(lx + 5, ly + 4); c.closePath(); c.fill();
    c.beginPath(); c.arc(lx, ly, 1.8, 0, 7); c.fillStyle = '#e0457f'; c.fill();
  } else if (r === 'natal') {
    c.beginPath(); c.moveTo(hx - 11, hy - 8); c.quadraticCurveTo(hx - 2, hy - 30, hx + 14, hy - 22); c.lineTo(hx + 11, hy - 8); c.closePath(); c.fillStyle = '#d7263d'; c.fill();
    c.beginPath(); c.roundRect(hx - 13, hy - 11, 26, 5, 2.5); c.fillStyle = '#fff'; c.fill();
    c.beginPath(); c.arc(hx + 14, hy - 22, 3.2, 0, 7); c.fill();
  } else if (r === 'festa') {
    c.save(); c.translate(hx + 2, hy - 9); c.rotate(0.25);
    c.beginPath(); c.moveTo(-7, 0); c.lineTo(7, 0); c.lineTo(0, -20); c.closePath(); c.fillStyle = '#7c8cff'; c.fill();
    c.save(); c.clip(); ['#ffd23f', '#ff6fa8'].forEach((cor, i) => { c.fillStyle = cor; c.fillRect(-8, -6 - i * 7, 16, 3); }); c.restore();
    c.beginPath(); c.arc(0, -20, 2.6, 0, 7); c.fillStyle = '#ffd23f'; c.fill(); c.restore();
  } else if (r === 'coroa') {
    const y0 = hy - 10; c.beginPath(); c.moveTo(hx - 8, y0); c.lineTo(hx - 9, y0 - 9); c.lineTo(hx - 4, y0 - 4); c.lineTo(hx, y0 - 11); c.lineTo(hx + 4, y0 - 4); c.lineTo(hx + 9, y0 - 9); c.lineTo(hx + 8, y0); c.closePath();
    const g = c.createLinearGradient(hx - 9, 0, hx + 9, 0); g.addColorStop(0, '#c8922e'); g.addColorStop(0.5, '#ffe08a'); g.addColorStop(1, '#c8922e'); c.fillStyle = g; c.fill();
    [[hx - 9, y0 - 9, '#ef5d7a'], [hx, y0 - 11, '#5ee6a8'], [hx + 9, y0 - 9, '#7c8cff']].forEach(([a, b, cor]) => { c.beginPath(); c.arc(a, b, 1.5, 0, 7); c.fillStyle = cor; c.fill(); });
  } else if (r === 'bruxa') {
    c.beginPath(); c.ellipse(hx, hy - 9, 15, 3.2, 0, 0, 7); c.fillStyle = '#2a1f3d'; c.fill();
    c.beginPath(); c.moveTo(hx - 8, hy - 10); c.quadraticCurveTo(hx - 2, hy - 22, hx + 6, hy - 30); c.quadraticCurveTo(hx + 4, hy - 20, hx + 8, hy - 10); c.closePath(); c.fillStyle = '#3b2a57'; c.fill();
    c.fillStyle = '#ff8c42'; c.fillRect(hx - 7.5, hy - 13, 15, 2.6);
  } else if (r === 'oculos') {
    c.fillStyle = 'rgba(20,20,30,.92)'; [-5, 5].forEach((ex) => { c.beginPath(); c.ellipse(hx + ex, hy - 0.5, 4.2, 3.4, 0, 0, 7); c.fill(); });
    c.strokeStyle = '#111'; c.lineWidth = 1; c.beginPath(); c.moveTo(hx - 1, hy - 1); c.lineTo(hx + 1, hy - 1); c.stroke();
    c.fillStyle = 'rgba(255,255,255,.5)'; [-6, 4].forEach((ex) => { c.beginPath(); c.arc(hx + ex, hy - 2, 1, 0, 7); c.fill(); });
  }
}
