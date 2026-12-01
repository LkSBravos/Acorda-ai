'use strict';
// ===================== estante decorada (mesmo desenho do app Android) =====================
const ESTILOS_EST = [['Carvalho', '#b07a45', '#7a5230'], ['Nogueira', '#6b4a33', '#3e2a1c'], ['Branca', '#e9e6f2', '#b8b3cc'], ['Noturna', '#2c3870', '#1a2250']];
const FUNDOS_EST = [['madeira', 'Madeira'], ['tijolo', 'Tijolinho'], ['listrado', 'Papel listrado'], ['azulejo', 'Azulejo português'], ['janela', 'Janela à noite'], ['musgo', 'Verde-musgo']];
const PLANTAS_EST = [['suculenta', 'Suculenta'], ['cacto', 'Cacto'], ['costela', 'Costela-de-adão'], ['espada', 'Espada-de-são-jorge'], ['violeta', 'Violeta'], ['orquidea', 'Orquídea'],
  ['girassol', 'Girassol'], ['anturio', 'Antúrio'], ['lavanda', 'Lavanda'], ['tulipas', 'Tulipas'], ['samambaia', 'Samambaia pendurada'], ['hera', 'Hera pendente']];
const OBJETOS_EST = [['cordao', 'Cordão de luz'], ['retrato', 'Porta-retrato'], ['globo', 'Globo'], ['vela', 'Vela'], ['xicara', 'Xícara de café'], ['gato', 'Gatinho'], ['aparador', 'Aparador de livros']];
const GRATIS_EST = new Set(['madeira', 'listrado', 'suculenta', 'cacto', 'violeta', 'xicara', 'aparador']);
const DE_PRAT = ['suculenta', 'cacto', 'violeta', 'girassol', 'costela', 'orquidea', 'espada', 'anturio', 'lavanda', 'tulipas', 'retrato', 'globo', 'vela', 'xicara', 'gato', 'aparador'];
const CORES_LOMB = ['#ff8566', '#7c8cff', '#5ee6a8', '#ffb547', '#b57cff', '#4fc3f7', '#e9e6ff', '#ef5d7a', '#8bc34a'];

const deco = {
  estilo: () => (plus ? db.get('estEstilo', 0) : 0),
  fundo: () => { const f = db.get('estFundo', 'madeira'); return plus || GRATIS_EST.has(f) ? f : 'madeira'; },
  itens: () => new Set(db.get('estItens', ['suculenta', 'violeta', 'xicara']).filter((i) => plus || GRATIS_EST.has(i))),
  luz: () => plus && db.get('estLuz', true),
};

// ---------- utilidades de desenho ----------
const rgba = (hex, a) => { const n = parseInt(hex.slice(1), 16); return `rgba(${n >> 16},${(n >> 8) & 255},${n & 255},${a})`; };
function lin(c, x0, y0, x1, y1, cores) { const g = c.createLinearGradient(x0, y0, x1, y1); cores.forEach((k, i) => Array.isArray(k) ? g.addColorStop(k[0], k[1]) : g.addColorStop(i / Math.max(1, cores.length - 1), k)); return g; }
function rad(c, x, y, r, cores) { const g = c.createRadialGradient(x, y, 0, x, y, r); cores.forEach((k, i) => g.addColorStop(i / Math.max(1, cores.length - 1), k)); return g; }
function oval(c, x, y, w, h, f) { c.beginPath(); c.ellipse(x + w / 2, y + h / 2, Math.abs(w / 2), Math.abs(h / 2), 0, 0, 7); c.fillStyle = f; c.fill(); }
function rrE(c, x, y, w, h, r, f) { c.beginPath(); c.roundRect(x, y, w, h, r); c.fillStyle = f; c.fill(); }
function ret(c, x, y, w, h, f) { c.fillStyle = f; c.fillRect(x, y, w, h); }
function circE(c, x, y, r, f) { c.beginPath(); c.arc(x, y, r, 0, 7); c.fillStyle = f; c.fill(); }
function linha(c, x0, y0, x1, y1, cor, w, cap) { c.beginPath(); c.moveTo(x0, y0); c.lineTo(x1, y1); c.strokeStyle = cor; c.lineWidth = w; c.lineCap = cap || 'butt'; c.stroke(); }
function girar(c, cx, cy, graus, fn) { c.save(); c.translate(cx, cy); c.rotate((graus * Math.PI) / 180); c.translate(-cx, -cy); fn(); c.restore(); }
function semente(s) { s = s * 31 + 7; return () => { s = (s * 16807) % 2147483647; return s / 2147483647; }; }
const hashS = (t) => { let h = 0; for (const ch of t) h = (h * 31 + ch.charCodeAt(0)) | 0; return h & 0x7fffffff; };

function veios(c, x, y, w, h, horiz, sem) {
  const r = semente(sem); const n = horiz ? Math.max(2, Math.floor(h / 3.2)) : Math.max(3, Math.floor(w / 7));
  for (let i = 0; i < n; i++) {
    const amp = 0.6 + r() * 1.6, fr = 0.004 + r() * 0.01, fa = r() * 6.28;
    c.beginPath();
    if (horiz) { const yy = y + ((i + 0.5) * h) / n; c.moveTo(x, yy); for (let xx = x; xx <= x + w; xx += 6) c.lineTo(xx, yy + Math.sin(xx * fr + fa) * amp); }
    else { const x0 = x + ((i + 0.5) * w) / n; c.moveTo(x0, y); for (let yy = y; yy <= y + h; yy += 6) c.lineTo(x0 + Math.sin(yy * fr + fa) * amp * 1.6, yy); }
    c.strokeStyle = `rgba(0,0,0,${0.06 + r() * 0.06})`; c.lineWidth = 0.7; c.stroke();
  }
}
function tabua(c, x, y, w, mad, som, sem) {
  ret(c, x, y - 12, w, 12, lin(c, 0, y - 12, 0, y, ['rgba(0,0,0,0)', 'rgba(0,0,0,.28)']));
  ret(c, x, y, w, 3, mix(mad, '#ffffff', 0.22));
  ret(c, x, y + 3, w, 10, lin(c, 0, y + 3, 0, y + 13, [mad, mix(mad, '#000000', 0.25)]));
  veios(c, x, y + 3, w, 10, true, sem);
  linha(c, x, y + 3, x + w, y + 3, 'rgba(255,255,255,.25)', 0.8);
  ret(c, x + 2, y + 13, w - 4, 17, lin(c, 0, y + 13, 0, y + 30, ['rgba(0,0,0,.45)', 'rgba(0,0,0,0)']));
}
function lombada(c, titulo, x, base, lw, marcador) {
  const h = hashS(titulo); const cor = CORES_LOMB[h % CORES_LOMB.length];
  const alt = 88 + (Math.floor(h / 7) % 34), larg = lw * (0.72 + (Math.floor(h / 3) % 20) / 100);
  const incl = Math.floor(h / 11) % 9 === 0, est = Math.floor(h / 13) % 4;
  const esc_ = mix(cor, '#000000', 0.42), cla = mix(cor, '#ffffff', 0.28);
  const n = parseInt(cor.slice(1), 16); const lum = (((n >> 16) * 0.3 + ((n >> 8) & 255) * 0.59 + (n & 255) * 0.11) / 255);
  const des = () => {
    oval(c, x - 2, base - 2.5, larg + 7, 5, 'rgba(0,0,0,.32)');
    rrE(c, x, base - alt, larg, alt, 2.5, lin(c, x, 0, x + larg, 0, [[0, esc_], [0.16, cor], [0.42, cla], [0.7, cor], [1, esc_]]));
    if (est === 1) ret(c, x, base - alt, larg, alt * 0.2, 'rgba(0,0,0,.22)');
    if (est === 2) ret(c, x, base - alt * 0.24, larg, alt * 0.24, 'rgba(0,0,0,.18)');
    for (let yy = base - alt + 3; yy < base - 3; yy += 3) linha(c, x + 1, yy, x + larg - 1, yy, 'rgba(0,0,0,.04)', 0.5);
    const ouro = lin(c, x, 0, x + larg, 0, ['#8a6a2a', '#f5d98a', '#c8922e']);
    [base - alt + 8, base - alt + 12, base - 13, base - 9].forEach((yy) => ret(c, x + larg * 0.1, yy, larg * 0.8, 1.5, ouro));
    if (est === 3) rrE(c, x + larg * 0.18, base - alt * 0.72, larg * 0.64, alt * 0.44, 2, 'rgba(243,234,211,.92)');
    linha(c, x + larg * 0.38, base - alt + 3, x + larg * 0.38, base - 3, 'rgba(255,255,255,.22)', 1.2);
    c.save(); c.translate(x + larg / 2 + 3.5, base - 20); c.rotate(-Math.PI / 2);
    c.font = 'bold 9.5px Georgia,serif'; c.fillStyle = est === 3 ? 'rgba(40,30,20,.9)' : lum < 0.55 ? 'rgba(255,236,190,.92)' : 'rgba(28,22,48,.86)';
    c.fillText(titulo.slice(0, 16), 0, 0); c.restore();
    if (marcador) { // fitinha de marcador de página nos livros em andamento
      const fx = x + larg * 0.7, fw = 5, topo = base - alt - 7, fim = base - alt + 17;
      c.beginPath(); c.moveTo(fx, topo); c.lineTo(fx + fw, topo); c.lineTo(fx + fw, fim); c.lineTo(fx + fw / 2, fim - 3.5); c.lineTo(fx, fim); c.closePath();
      c.strokeStyle = 'rgba(0,0,0,.3)'; c.lineWidth = 1.6; c.stroke(); c.fillStyle = lin(c, fx, 0, fx + fw, 0, ['#a81e2e', '#e0455a', '#a81e2e']); c.fill();
      c.fillStyle = 'rgba(255,255,255,.25)'; c.fillRect(fx + fw * 0.3, topo, 0.8, fim - topo - 4);
    }
  };
  incl ? girar(c, x, base, -8, des) : des();
}

// ---------- fundos ----------
function fundoEst(c, est, x, y, w, h) {
  c.save(); c.beginPath(); c.rect(x, y, w, h); c.clip();
  if (est === 'tijolo') {
    ret(c, x, y, w, h, '#4a2a22'); const r = semente(17);
    for (let yy = y, l = 0; yy < y + h; yy += 11, l++) for (let xx = x - (l % 2 ? 15 : 0); xx < x + w; xx += 30) {
      const k = mix('#8a4a36', '#6e3a2c', r());
      rrE(c, xx + 1.2, yy + 1.2, 27.6, 8.6, 1.5, lin(c, 0, yy, 0, yy + 11, [mix(k, '#ffffff', 0.1), mix(k, '#000000', 0.15)]));
    }
    ret(c, x, y, w, h, 'rgba(0,0,0,.35)');
  } else if (est === 'listrado') {
    ret(c, x, y, w, h, '#2a3558');
    for (let xx = x, k = 0; xx < x + w; xx += 14, k++) { if (!(k % 2)) ret(c, xx, y, 14, h, '#34416b'); linha(c, xx, y, xx, y + h, 'rgba(200,164,90,.35)', 0.7); }
    ret(c, x, y, w, h, 'rgba(0,0,0,.25)');
  } else if (est === 'azulejo') {
    ret(c, x, y, w, h, '#dde5f2'); const t = 26, az = '#2f5ea8';
    for (let yy = y; yy < y + h; yy += t) for (let xx = x; xx < x + w; xx += t) {
      const cx = xx + t / 2, cy = yy + t / 2;
      c.strokeStyle = az; c.lineWidth = 0.6; c.strokeRect(xx, yy, t, t);
      c.beginPath(); c.moveTo(cx, yy + 3); c.lineTo(xx + t - 3, cy); c.lineTo(cx, yy + t - 3); c.lineTo(xx + 3, cy); c.closePath(); c.lineWidth = 1.4; c.stroke();
      circE(c, cx, cy, 3, az);
      [[xx, yy], [xx + t, yy], [xx, yy + t], [xx + t, yy + t]].forEach(([a, b]) => { c.beginPath(); c.arc(a, b, 4, 0, 7); c.lineWidth = 1.1; c.stroke(); });
    }
    ret(c, x, y, w, h, 'rgba(11,16,38,.45)');
  } else if (est === 'janela') {
    ret(c, x, y, w, h, lin(c, 0, y, 0, y + h, ['#0e1a48', '#2a2060', '#4a2a5a'])); const r = semente(5);
    for (let i = 0; i < Math.min(220, Math.max(30, (w * h) / 900)); i++) circE(c, x + r() * w, y + r() * h, 0.6 + r() * 1.3, `rgba(255,255,255,${0.3 + r() * 0.6})`);
    circE(c, x + w * 0.78, y + 40, 22, '#fff1cc'); circE(c, x + w * 0.78 + 9, y + 35, 20, '#15204f');
    ret(c, x + w / 2 - 3, y, 6, h, '#3a2a22'); for (let yy = y + 120; yy < y + h; yy += 150) ret(c, x, yy, w, 4, '#3a2a22');
  } else if (est === 'musgo') {
    ret(c, x, y, w, h, '#26331f');
    for (let yy = y, l = 0; yy < y + h; yy += 24, l++) for (let xx = x + (l % 2 ? 14 : 0); xx < x + w; xx += 28)
      for (let k = 0; k < 4; k++) girar(c, xx, yy, k * 90, () => oval(c, xx - 2.5, yy - 9, 5, 8, '#3a4a2e'));
    ret(c, x, y, w, h, 'rgba(0,0,0,.2)');
  }
  c.restore();
}

// ---------- enfeites ----------
function vaso(c, x, base, w, h, c1, c2) {
  oval(c, x - 1, base - 2.5, w + 2, 5, 'rgba(0,0,0,.3)');
  c.beginPath(); c.moveTo(x + w * 0.06, base - h); c.lineTo(x + w * 0.94, base - h); c.lineTo(x + w * 0.82, base); c.lineTo(x + w * 0.18, base); c.closePath();
  c.fillStyle = lin(c, x, 0, x + w, 0, [mix(c1, '#000000', 0.25), c1, c2, mix(c1, '#000000', 0.2)]); c.fill();
  rrE(c, x - 1, base - h - 3, w + 2, 4, 1.5, lin(c, x, 0, x + w, 0, [c1, c2, c1]));
  oval(c, x + 1, base - h - 3, w - 2, 2.5, '#3e2a1c');
}
function folha(c, cx, cy, ang, comp, larg, c1, c2) {
  girar(c, cx, cy, ang, () => { oval(c, cx - larg / 2, cy - comp, larg, comp, lin(c, cx - larg / 2, 0, cx + larg / 2, 0, [c1, c2])); linha(c, cx, cy - comp * 0.95, cx, cy - 1, 'rgba(0,0,0,.18)', 0.7); });
}
const V1 = '#7ef0be', V2 = '#2f9e67', V3 = '#1f7a50';
function enfeite(c, tipo, x, base, w, t) {
  const cx = x + w / 2;
  switch (tipo) {
    case 'suculenta': { vaso(c, cx - 11, base, 22, 14, '#e9e6f2', '#ffffff'); for (let k = 0; k < 9; k++) folha(c, cx, base - 16, -80 + k * 20, 12 + (k % 3) * 3, 6, '#a8d8c0', '#5e9e86'); circE(c, cx, base - 16, 3, '#cff0df'); break; }
    case 'cacto': {
      vaso(c, cx - 10, base, 20, 16, '#e07a5f', '#f09a80'); const b = base - 18; const g = lin(c, cx - 7, 0, cx + 7, 0, [V3, V2, V1, V2]);
      rrE(c, cx - 7, b - 50, 14, 52, 7, g); rrE(c, cx - 17, b - 34, 9, 18, 4.5, g); ret(c, cx - 13, b - 20, 8, 6, g); rrE(c, cx + 8, b - 42, 8, 20, 4, g); ret(c, cx + 5, b - 26, 7, 6, g);
      for (let k = 0; k < 10; k++) circE(c, cx - 4 + (k % 3) * 4, b - 46 + k * 4.5, 0.7, 'rgba(255,255,255,.7)');
      circE(c, cx, b - 51, 3.5, '#ff7eb3'); circE(c, cx, b - 51, 1.5, '#ffc2da'); break;
    }
    case 'violeta': {
      vaso(c, cx - 11, base, 22, 13, '#f2b5d4', '#ffd6ea'); for (let k = 0; k < 7; k++) folha(c, cx, base - 15, -75 + k * 25, 11, 9, '#2f7a50', '#4faf7e');
      [[-6, -20], [0, -24], [6, -20], [-3, -16], [4, -15]].forEach(([dx, dy]) => { const fx = cx + dx, fy = base + dy; for (let p = 0; p < 5; p++) { const a = (p * 72 * Math.PI) / 180; circE(c, fx + Math.cos(a) * 2.2, fy + Math.sin(a) * 2.2, 2.3, '#9b5de5'); } circE(c, fx, fy, 1.1, '#ffd23f'); });
      break;
    }
    case 'orquidea': {
      vaso(c, cx - 10, base, 20, 15, '#e9e6f2', '#ffffff'); const b = base - 16;
      folha(c, cx - 2, b, -62, 18, 8, '#2f7a50', '#5ec98a'); folha(c, cx + 2, b, 58, 16, 8, '#2f7a50', '#5ec98a');
      c.beginPath(); c.moveTo(cx, b); c.bezierCurveTo(cx - 2, b - 40, cx + 6, b - 62, cx + 18, b - 60); c.strokeStyle = '#6b8a3a'; c.lineWidth = 1.4; c.stroke();
      [[cx + 1, b - 40], [cx + 7, b - 54], [cx + 17, b - 58]].forEach(([fx, fy], i) => { const r = 7.5 - i;
        for (let p = 0; p < 5; p++) girar(c, fx, fy, p * 72 + 18, () => oval(c, fx - r * 0.38, fy - r, r * 0.76, r, lin(c, 0, fy - r, 0, fy, ['#ffb3d9', '#e05fa8'])));
        circE(c, fx, fy, r * 0.32, '#8e2c6b'); circE(c, fx, fy, r * 0.14, '#ffe08a'); });
      break;
    }
    case 'girassol': {
      vaso(c, cx - 11, base, 22, 16, '#2f6fd6', '#6aa6ff'); const b = base - 18;
      linha(c, cx, b, cx + 1, b - 58, '#3f8f4a', 2.4); folha(c, cx, b - 18, -55, 15, 9, '#2f7a50', '#5ec98a'); folha(c, cx, b - 30, 55, 13, 8, '#2f7a50', '#5ec98a');
      const fx = cx + 1, fy = b - 62; for (let p = 0; p < 14; p++) girar(c, fx, fy, (p * 360) / 14, () => oval(c, fx - 2.6, fy - 15, 5.2, 10, lin(c, 0, fy - 15, 0, fy, ['#ffe066', '#f5a623'])));
      circE(c, fx, fy, 6.5, rad(c, fx, fy, 7, ['#8a5a2b', '#4a2a12'])); for (let k = 0; k < 8; k++) circE(c, fx + Math.cos(k * 0.8) * 3.5, fy + Math.sin(k * 0.8) * 3.5, 0.6, '#2a1608');
      break;
    }
    case 'costela': {
      vaso(c, cx - 14, base, 28, 20, '#3a4a6e', '#5a6e9e'); const ox = cx, oy = base - 22;
      [[-48, 46], [-18, 56], [14, 52], [44, 42], [0, 34]].forEach(([a, comp], i) => girar(c, ox, oy, a, () => {
        c.beginPath(); c.moveTo(ox, oy); c.bezierCurveTo(ox - 22, oy - comp * 0.4, ox - 18, oy - comp, ox, oy - comp); c.bezierCurveTo(ox + 18, oy - comp, ox + 22, oy - comp * 0.4, ox, oy); c.closePath();
        c.fillStyle = lin(c, ox - 20, 0, ox + 20, 0, [i % 2 ? V3 : V2, V1, V2]); c.fill();
        for (let k = 1; k <= 3; k++) { const yy = oy - comp * (0.3 + k * 0.17); linha(c, ox - 4, yy, ox - 16, yy - 5, '#1a1530', 1.6, 'round'); linha(c, ox + 4, yy, ox + 16, yy - 5, '#1a1530', 1.6, 'round'); }
      }));
      break;
    }
    case 'espada': {
      vaso(c, cx - 10, base, 20, 15, '#ddd5c0', '#f5efe0'); const b = base - 16;
      [[-12, 66], [-4, 78], [5, 72], [13, 58]].forEach(([a, comp]) => girar(c, cx, b, a, () => {
        c.beginPath(); c.moveTo(cx - 4, b); c.quadraticCurveTo(cx - 5, b - comp * 0.6, cx, b - comp); c.quadraticCurveTo(cx + 5, b - comp * 0.6, cx + 4, b); c.closePath();
        c.fillStyle = lin(c, cx - 5, 0, cx + 5, 0, ['#e8d36a', V3, V2, V3, '#e8d36a']); c.fill();
        for (let k = 1; k <= 5; k++) linha(c, cx - 2.5, b - (k * comp) / 7, cx + 2.5, b - (k * comp) / 7 - 2, 'rgba(158,216,168,.5)', 0.8);
      }));
      break;
    }
    case 'anturio': {
      vaso(c, cx - 11, base, 22, 15, '#1f1f2a', '#4a4a5e'); const b = base - 17;
      [[-30, 30], [20, 34], [-5, 40]].forEach(([a, comp]) => girar(c, cx, b, a, () => linha(c, cx, b, cx, b - comp, '#3f8f4a', 1.3)));
      [[cx - 13, b - 28], [cx + 12, b - 32], [cx - 2, b - 42]].forEach(([fx, fy], i) => { const r = 10 - i; const verde = i === 1;
        c.beginPath(); c.moveTo(fx, fy + r); c.bezierCurveTo(fx - r * 1.3, fy, fx - r, fy - r, fx, fy - r * 0.5); c.bezierCurveTo(fx + r, fy - r, fx + r * 1.3, fy, fx, fy + r); c.closePath();
        c.fillStyle = lin(c, fx - r, fy - r, fx + r, fy + r, verde ? ['#7ef0be', '#2f9e67'] : ['#ff7b85', '#e63946']); c.fill();
        if (!verde) linha(c, fx, fy, fx + 3, fy - 7, '#ffe08a', 2.2, 'round'); });
      break;
    }
    case 'lavanda': {
      vaso(c, cx - 10, base, 20, 15, '#d9c9a0', '#f2e6c4'); const b = base - 16;
      for (let k = 0; k < 7; k++) girar(c, cx, b, -24 + k * 8, () => { const h = 44 + ((k * 7) % 14); linha(c, cx, b, cx, b - h, '#6b8a5a', 1); for (let j = 0; j < 7; j++) oval(c, cx - 2.2, b - h + j * 2.8, 4.4, 3.4, j % 2 ? '#b9a3f0' : '#9b7fe0'); });
      break;
    }
    case 'tulipas': {
      vaso(c, cx - 9, base, 18, 22, '#7cc4f0', '#cff0ff'); const b = base - 22;
      [[-8, 42, '#ff5e78'], [0, 50, '#ffc93c'], [8, 44, '#ff8c42']].forEach(([a, h, cor]) => girar(c, cx, b, a, () => {
        linha(c, cx, b + 18, cx, b - h + 6, '#3f8f4a', 1.6); const top = b - h;
        c.beginPath(); c.moveTo(cx - 5, top); c.lineTo(cx - 2.5, top + 3); c.lineTo(cx, top - 1); c.lineTo(cx + 2.5, top + 3); c.lineTo(cx + 5, top); c.quadraticCurveTo(cx + 6, top + 10, cx, top + 11); c.quadraticCurveTo(cx - 6, top + 10, cx - 5, top); c.closePath();
        c.fillStyle = lin(c, cx - 6, 0, cx + 6, 0, [mix(cor, '#000000', 0.2), cor, mix(cor, '#ffffff', 0.3)]); c.fill();
      }));
      folha(c, cx - 3, b + 2, -20, 18, 5, '#2f7a50', '#5ec98a'); break;
    }
    case 'retrato': {
      oval(c, cx - 13, base - 2.5, 26, 5, 'rgba(0,0,0,.3)');
      girar(c, cx, base, -4, () => {
        rrE(c, cx - 13, base - 38, 26, 36, 2, lin(c, cx - 13, base - 38, cx + 13, base - 2, ['#e9c46a', '#9c6f22']));
        ret(c, cx - 9, base - 34, 18, 28, lin(c, 0, base - 34, 0, base - 6, ['#7cc4f0', '#ffd27a']));
        c.beginPath(); c.moveTo(cx - 9, base - 12); c.quadraticCurveTo(cx - 2, base - 24, cx + 9, base - 14); c.lineTo(cx + 9, base - 6); c.lineTo(cx - 9, base - 6); c.closePath(); c.fillStyle = '#3faf6e'; c.fill();
        circE(c, cx + 4, base - 27, 3, '#fff3c4');
      });
      break;
    }
    case 'globo': {
      oval(c, cx - 11, base - 2.5, 22, 5, 'rgba(0,0,0,.3)'); rrE(c, cx - 9, base - 4, 18, 4, 2, '#6b4a33'); ret(c, cx - 1.2, base - 10, 2.4, 7, '#b08d69');
      const gy = base - 26, r = 13; circE(c, cx, gy, r, rad(c, cx - 4, gy - 4, r * 1.4, ['#7cc4f0', '#2f5ea8', '#16336a']));
      oval(c, cx - 9, gy - 8, 8, 6, '#5ec98a'); oval(c, cx - 4, gy - 2, 5, 9, '#5ec98a'); oval(c, cx + 2, gy - 9, 7, 5, '#5ec98a'); oval(c, cx + 4, gy, 6, 5, '#5ec98a');
      c.beginPath(); c.arc(cx, gy, r + 3, (100 * Math.PI) / 180, (320 * Math.PI) / 180); c.strokeStyle = '#c8922e'; c.lineWidth = 1.6; c.stroke(); break;
    }
    case 'vela': {
      oval(c, cx - 10, base - 2.5, 20, 5, 'rgba(0,0,0,.3)'); rrE(c, cx - 10, base - 4, 20, 4, 2, '#b08d69');
      ret(c, cx - 6, base - 30, 12, 26, lin(c, cx - 6, 0, cx + 6, 0, ['#d9cdb0', '#fff8e8', '#d9cdb0'])); linha(c, cx, base - 30, cx, base - 33, '#3a2a22', 1);
      const tr = Math.sin(t * 18) * 1.2; circE(c, cx, base - 38, 22, `rgba(255,210,122,${0.18 + 0.05 * Math.sin(t * 11)})`);
      c.beginPath(); c.moveTo(cx, base - 33); c.bezierCurveTo(cx - 4, base - 37, cx - 2 + tr, base - 42, cx + tr, base - 46); c.bezierCurveTo(cx + 2 + tr, base - 42, cx + 4, base - 37, cx, base - 33);
      c.fillStyle = lin(c, 0, base - 46, 0, base - 33, ['#fff3c4', '#ffb547', '#ff7a45']); c.fill(); break;
    }
    case 'xicara': {
      oval(c, cx - 13, base - 2.5, 26, 5, 'rgba(0,0,0,.3)'); oval(c, cx - 13, base - 4, 26, 4, '#e9e6f2');
      rrE(c, cx - 9, base - 20, 18, 17, 3, lin(c, cx - 9, 0, cx + 9, 0, ['#c94f4f', '#f07a6a', '#b04040']));
      c.beginPath(); c.arc(cx + 9.5, base - 12.5, 4.5, -Math.PI / 2, Math.PI / 2); c.strokeStyle = '#c94f4f'; c.lineWidth = 2.2; c.stroke();
      oval(c, cx - 8, base - 21.5, 16, 3, '#4a2a1c');
      for (let k = 0; k < 2; k++) { const f = (t * 0.6 + k * 0.5) % 1, x0 = cx - 3 + k * 6; c.beginPath(); c.moveTo(x0, base - 24); c.bezierCurveTo(x0 - 4, base - 30, x0 + 4, base - 34, x0, base - 40); c.strokeStyle = `rgba(255,255,255,${0.35 * (1 - f)})`; c.lineWidth = 1.4; c.lineCap = 'round'; c.stroke(); }
      break;
    }
    case 'gato': { gatoReal(c, x, base, w, t, plus ? db.get('gatoPel', 'laranja') : 'laranja', plus ? db.get('gatoRoupa', 'nada') : 'nada'); break; }
    case 'aparador': {
      oval(c, cx - 9, base - 2.5, 18, 5, 'rgba(0,0,0,.3)'); const m = lin(c, cx - 8, 0, cx + 8, 0, ['#5a5f70', '#d0d4e0', '#6a7080']);
      rrE(c, cx - 8, base - 4, 16, 4, 1, m); rrE(c, cx - 8, base - 60, 4, 58, 1.5, m); circE(c, cx - 6, base - 54, 3.5, '#c8922e'); break;
    }
  }
}
function samambaia(c, cx, teto, t) {
  const vy = teto + 34; [-11, 0, 11].forEach((dx) => linha(c, cx, teto, cx + dx, vy, '#d9c9a0', 1)); circE(c, cx, teto + 2, 2.5, '#c8922e');
  c.beginPath(); c.moveTo(cx - 13, vy); c.lineTo(cx + 13, vy); c.quadraticCurveTo(cx + 12, vy + 16, cx, vy + 17); c.quadraticCurveTo(cx - 12, vy + 16, cx - 13, vy); c.closePath();
  c.fillStyle = lin(c, cx - 13, 0, cx + 13, 0, ['#b85c44', '#f09a80', '#a8503a']); c.fill();
  const bal = Math.sin(t * 1.3) * 2.5;
  for (let k = 0; k < 9; k++) {
    const ang = -70 + k * 17.5 + bal, comp = 38 + ((k * 13) % 22), dx = Math.sin((ang * Math.PI) / 180);
    const ox = cx + dx * 9, oy = vy + 1, fx = ox + dx * comp * 0.9, fy = oy - 8 + comp * 0.95 * (0.55 + 0.45 * Math.abs(dx)), qx = ox + dx * comp * 0.7, qy = oy - comp * 0.45;
    c.beginPath(); c.moveTo(ox, oy); c.quadraticCurveTo(qx, qy, fx, fy); c.strokeStyle = '#2f9e67'; c.lineWidth = 1.2; c.stroke();
    for (let j = 1; j <= 9; j++) { const u = j / 10, px = (1 - u) ** 2 * ox + 2 * (1 - u) * u * qx + u * u * fx, py = (1 - u) ** 2 * oy + 2 * (1 - u) * u * qy + u * u * fy, tam = 6.5 - u * 4, cor = j % 2 ? '#3faf6e' : '#5ee6a8';
      oval(c, px - tam, py - tam * 0.35, tam, tam * 0.7, cor); oval(c, px, py - tam * 0.35, tam, tam * 0.7, cor); }
  }
}
function hera(c, x, base, t) {
  for (let k = 0; k < 3; k++) {
    const x0 = x + k * 9, comp = 46 + k * 18, bal = Math.sin(t * 1.1 + k) * 3;
    c.beginPath(); c.moveTo(x0, base + 4); c.bezierCurveTo(x0 + 6, base + comp * 0.3, x0 - 6 + bal, base + comp * 0.7, x0 + bal, base + comp); c.strokeStyle = '#2f7a50'; c.lineWidth = 1.2; c.stroke();
    for (let j = 1; j <= 7; j++) { const u = j / 8, py = base + 4 + comp * u, px = x0 + Math.sin(u * 6.28) * 5 + bal * u;
      girar(c, px, py, j % 2 ? -35 : 35, () => { c.beginPath(); c.moveTo(px, py + 5); c.bezierCurveTo(px - 6, py, px - 3, py - 5, px, py - 2); c.bezierCurveTo(px + 3, py - 5, px + 6, py, px, py + 5); c.fillStyle = j % 2 ? '#3faf6e' : '#5ee6a8'; c.fill(); }); }
  }
}
function cordao(c, x, w, y, t) {
  const n = Math.max(4, Math.floor(w / 26)); const pts = [];
  for (let i = 0; i <= n; i++) { const u = i / n; pts.push([x + w * u, y + Math.sin(u * Math.PI * 3) * 6 + 10 * Math.sin(u * Math.PI)]); }
  c.beginPath(); c.moveTo(...pts[0]); for (let i = 1; i < pts.length; i++) { const [ax, ay] = pts[i - 1], [bx, by] = pts[i]; c.quadraticCurveTo((ax + bx) / 2, Math.max(ay, by) + 5, bx, by); } c.strokeStyle = '#2a2a2a'; c.lineWidth = 1; c.stroke();
  pts.forEach(([px, py], i) => { const br = 0.6 + 0.4 * Math.sin(t * 2.2 + i * 1.7), cor = ['#ffd27a', '#ffb547', '#ffe9b0'][i % 3];
    circE(c, px, py + 5, 11, rgba(cor, 0.22 * br)); rrE(c, px - 2.5, py + 1.5, 5, 7, 2.5, rgba(cor, 0.6 + 0.4 * br)); ret(c, px - 1.5, py, 3, 2, '#3a3a3a'); });
}

// ---------- montagem ----------
const chaveDe = (it) => (it.l ? 'l:' + it.l.id : 'e:' + it.tipo);
function arrumar(livros, itens, por, salvas = {}) {
  const chao = DE_PRAT.filter((i) => itens.has(i)); const fila = []; let di = 0;
  livros.forEach((l, i) => { fila.push({ tipo: 'livro', l, s: 1 }); if ((i + 1) % 5 === 0 && di < chao.length) { const tp = chao[di++]; fila.push({ tipo: tp, s: tp === 'costela' || tp === 'gato' ? 2 : 1 }); } });
  while (di < chao.length) { const tp = chao[di++]; fila.push({ tipo: tp, s: tp === 'costela' || tp === 'gato' ? 2 : 1 }); }
  const ocup = new Set(); const livre = (p, s, n) => s >= 0 && p >= 0 && s + n <= por && [...Array(n).keys()].every((k) => !ocup.has(p + ':' + (s + k)));
  const ocupar = (p, s, n) => { for (let k = 0; k < n; k++) ocup.add(p + ':' + (s + k)); };
  const res = [], resto = [];
  for (const it of fila) { const sv = salvas[chaveDe(it)]; if (sv && livre(sv[0], sv[1], it.s)) { ocupar(sv[0], sv[1], it.s); res.push({ p: sv[0], s: sv[1], it }); } else resto.push(it); }
  let p = 0, s = 0;
  for (const it of resto) { while (!livre(p, s, it.s)) { s++; if (s + it.s > por) { p++; s = 0; } } ocupar(p, s, it.s); res.push({ p, s, it }); s += it.s; }
  return res;
}
let estEditando = false;
/** Desenha a estante num canvas que ocupa a largura do elemento pai. Devolve uma função pra parar a animação. */
function montarEstante(cv, livros, minPrat = 2, editavel = false) {
  const W = cv.parentElement.clientWidth; const por = Math.max(5, Math.floor((W - 40) / 38));
  const itens = deco.itens(), fundo = deco.fundo(), [, mad, som] = ESTILOS_EST[deco.estilo()], luz = deco.luz();
  const arr = arrumar(livros, itens, por, db.get('estPos', {}));
  const editar = editavel && estEditando;
  const prats = Math.max(minPrat, Math.max(0, ...arr.map((a) => a.p)) + 1) + (editar ? 1 : 0);
  const teto = itens.has('samambaia') || itens.has('cordao') ? 70 : 0; const H = teto + 16 + prats * 150; const largCont = 40 + por * 38;
  const dpr = devicePixelRatio || 1; cv.width = W * dpr; cv.height = H * dpr; cv.style.width = W + 'px'; cv.style.height = H + 'px';
  const c = cv.getContext('2d'); const ox = (W - largCont) / 2; let vivo = true; const t0 = performance.now();
  const baseDe = (p) => teto + 8 + (p + 1) * 150 - 18;
  const desenhar = (it, x, base, t) => (it.l ? lombada(c, it.l.titulo, x, base, 38, !it.l.terminado) : enfeite(c, it.tipo, x, base, it.s * 38, t));
  const mao = { a: null, gx: 0, gy: 0, x: 0, y: 0 };
  const alvoDe = (m) => ({ s: Math.max(0, Math.min(por - m.a.it.s, Math.round((m.x - m.gx - 20) / 38))), p: Math.max(0, Math.min(prats - 1, Math.round((m.y - m.gy - teto - 8 + 18) / 150 - 1))) });
  if (editar) {
    cv.style.touchAction = 'none';
    const ponto = (e) => { const r = cv.getBoundingClientRect(); return [e.clientX - r.left - ox, e.clientY - r.top]; };
    cv.onpointerdown = (e) => {
      const [x, y] = ponto(e);
      const a = arr.find((q) => { const x0 = 20 + q.s * 38, b = baseDe(q.p); return x >= x0 && x <= x0 + q.it.s * 38 && y >= b - 125 && y <= b + 6; });
      if (!a) return; cv.setPointerCapture(e.pointerId);
      Object.assign(mao, { a, gx: x - (20 + a.s * 38), gy: y - baseDe(a.p), x, y });
    };
    cv.onpointermove = (e) => { if (!mao.a) return; const [x, y] = ponto(e); mao.x = x; mao.y = y; };
    cv.onpointerup = cv.onpointercancel = () => {
      const a = mao.a; if (!a) return; mao.a = null;
      let { p, s } = alvoDe({ ...mao, a });
      if (p === a.p && s === a.s) return;
      const atual = {}; arr.forEach((q) => { atual[chaveDe(q.it)] = [q.p, q.s]; });
      const ocup = arr.filter((q) => q !== a && q.p === p && q.s < s + a.it.s && q.s + q.it.s > s);
      if (ocup.length && ocup.every((q) => q.s >= s && q.s + q.it.s <= s + a.it.s)) {
        ocup.forEach((q) => { atual[chaveDe(q.it)] = [a.p, a.s + (q.s - s)]; });
      } else if (ocup.length) {
        // não dá pra trocar: vai pro espaço livre mais perto nessa prateleira
        const n = a.it.s, livreEm = (ss) => ss >= 0 && ss + n <= por && !arr.some((q) => q !== a && q.p === p && q.s < ss + n && q.s + q.it.s > ss);
        let achou = -1; for (let dd = 1; dd < por && achou < 0; dd++) { if (livreEm(s - dd)) achou = s - dd; else if (livreEm(s + dd)) achou = s + dd; }
        if (achou < 0) { toast('Essa prateleira está cheia'); return; }
        s = achou;
      }
      atual[chaveDe(a.it)] = [p, s];
      db.set('estPos', atual); telaEstanteManter();
    };
  }
  const quadro = () => {
    if (!vivo || !cv.isConnected) return; const t = (performance.now() - t0) / 1000;
    c.setTransform(dpr, 0, 0, dpr, 0, 0); c.clearRect(0, 0, W, H); c.translate(ox, 0);
    const fm = mix(som, '#000000', 0.45); rrE(c, 0, 0, largCont, H, 14, lin(c, 0, 0, 0, H, [mix(fm, '#000000', 0.3), fm]));
    if (fundo === 'madeira') veios(c, 0, 0, largCont, H, false, 3); else fundoEst(c, fundo, 10, 8, largCont - 20, H - 8);
    ret(c, 10, 0, 30, H, lin(c, 10, 0, 40, 0, ['rgba(0,0,0,.35)', 'rgba(0,0,0,0)'])); ret(c, largCont - 40, 0, 30, H, lin(c, largCont - 40, 0, largCont - 10, 0, ['rgba(0,0,0,0)', 'rgba(0,0,0,.35)']));
    ret(c, 0, 8, largCont, 22, lin(c, 0, 8, 0, 30, ['rgba(0,0,0,.4)', 'rgba(0,0,0,0)']));
    [0, largCont - 10].forEach((lx) => { ret(c, lx, 0, 10, H, lin(c, lx, 0, lx + 10, 0, [mix(mad, '#ffffff', 0.15), mad, mix(mad, '#000000', 0.3)])); veios(c, lx, 0, 10, H, false, lx | 0); });
    ret(c, 0, 0, largCont, 8, lin(c, 0, 0, 0, 8, [mix(mad, '#ffffff', 0.18), mad]));
    if (itens.has('cordao')) cordao(c, 16, largCont - 32, 10, t);
    for (let p = 0; p < prats; p++) {
      const base = teto + 8 + (p + 1) * 150 - 18;
      if (luz) { oval(c, 0, base - 140, largCont, 160, rad(c, largCont / 2, base - 70, largCont * 0.5, ['rgba(255,210,122,.22)', 'rgba(255,210,122,0)'])); }
      tabua(c, 8, base, largCont - 16, mad, som, p + 1);
      if (editar) for (let sl = 0; sl < por; sl++) rrE(c, 20 + sl * 38 + 2, base - 4, 34, 3, 1.5, 'rgba(255,255,255,.07)');
      arr.filter((a) => a.p === p && a !== mao.a).forEach((a) => desenhar(a.it, 20 + a.s * 38, base, t));
    }
    if (mao.a) {
      const alvo = alvoDe(mao); const b = baseDe(alvo.p);
      rrE(c, 20 + alvo.s * 38, b - 120, mao.a.it.s * 38, 120, 8, 'rgba(255,181,71,.18)');
      c.strokeStyle = 'rgba(255,181,71,.85)'; c.lineWidth = 1.5; c.beginPath(); c.roundRect(20 + alvo.s * 38, b - 120, mao.a.it.s * 38, 120, 8); c.stroke();
      c.save(); c.translate(mao.x, mao.y); c.scale(1.08, 1.08); c.translate(-mao.x, -mao.y); desenhar(mao.a.it, mao.x - mao.gx, mao.y - mao.gy, t); c.restore();
    }
    if (itens.has('hera')) { const b0 = teto + 8 + 150 - 18; hera(c, largCont - 70, b0 + 8, t); if (prats > 1) hera(c, 30, b0 + 158, t + 2); }
    if (itens.has('samambaia')) { samambaia(c, largCont * 0.18, 8, t); samambaia(c, largCont * 0.82, 8, t + 1.5); }
    requestAnimationFrame(quadro);
  };
  requestAnimationFrame(quadro);
  return () => { vivo = false; };
}

/** Tela "Minha estante" com as opções de decoração. */
function telaEstante() {
  const todos = db.get('livros', []) || [];
  const livros = [...todos.filter((l) => l.terminado).sort((a, b) => a.terminado - b.terminado), ...todos.filter((l) => !l.terminado && (l.pos > 0 || l.seg > 0)).sort((a, b) => (a.add || 0) - (b.add || 0))];
  const nTerm = livros.filter((l) => l.terminado).length, nLendo = livros.length - nTerm;
  const marca = (id, n) => (plus || GRATIS_EST.has(id) ? n : n + ' ✦');
  const it = deco.itens(), fu = deco.fundo(), es = deco.estilo();
  const s = abrirSobre(`
    <div class="cabec"><button class="voltar" id="volta" aria-label="Voltar">‹</button><div class="cresce"><h1 style="margin:0">Minha estante</h1><span class="mini">${nTerm} ${nTerm === 1 ? 'terminado' : 'terminados'}${nLendo ? ` · ${nLendo} com marcador` : ''}</span></div>
      ${estEditando ? '' : '<button class="chip" id="estShare" aria-label="Compartilhar estante">📤</button>'}
      <button class="chip ${estEditando ? 'on' : ''}" id="estArrumar">${estEditando ? '✓ Pronto' : '✋ Arrumar'}</button></div>
    <div class="pilha">
      ${estEditando ? '<p class="mini" style="color:var(--sol);margin:0">Arraste livros, plantas, enfeites e o gatinho pra onde quiser.</p>' : ''}
      <div style="border-radius:24px;overflow:hidden;${estEditando ? 'outline:2px solid #ffb547b3' : ''}"><canvas id="estCv"></canvas></div>
      ${estEditando ? '<button class="chip" id="estAuto">↺ Arrumar tudo sozinho</button>' : ''}
      ${livros.length ? '' : '<p class="mini">Quando terminar um livro, ele vem morar aqui.</p>'}
      <h2>Decorar a estante</h2>
      ${plus ? '' : '<div class="plus" id="estPlus"><b style="color:var(--sol)">✦</b><span class="cresce">Algumas decorações já são suas. As marcadas com ✦ vêm com o Plus</span></div>'}
      <span class="mini">Madeira</span>${chips(ESTILOS_EST.map(([n], i) => [String(i), i ? n + (plus ? '' : ' ✦') : n]), String(es), 'est')}
      <span class="mini">Fundo</span>${chips(FUNDOS_EST.map(([id, n]) => [id, marca(id, n)]), fu, 'fundo')}
      <span class="mini">Plantas (pode escolher várias)</span><div class="chips">${PLANTAS_EST.map(([id, n]) => `<button class="chip ${it.has(id) ? 'on' : ''}" data-item="${id}">${esc(marca(id, n))}</button>`).join('')}</div>
      <span class="mini">Enfeites</span><div class="chips">${OBJETOS_EST.map(([id, n]) => `<button class="chip ${it.has(id) ? 'on' : ''}" data-item="${id}">${esc(marca(id, n))}</button>`).join('')}</div>
      ${it.has('gato') ? `<span class="mini">Pelagem do gatinho</span>${chips(PELAGENS.map(([id, n]) => [id, plus || GATO_GRATIS.has(id) ? n : n + ' ✦']), db.get('gatoPel', 'laranja'), 'pel')}
      <span class="mini">Roupinha</span>${chips(ROUPAS.map(([id, n]) => [id, plus || GATO_GRATIS.has(id) ? n : n + ' ✦']), db.get('gatoRoupa', 'nada'), 'roupa')}` : ''}
      ${troca('estLuz', 'Luz quente ✦', null, deco.luz())}
    </div>`);
  montarEstante($('#estCv', s), livros, 3, true);
  $('#estArrumar', s).onclick = () => { estEditando = !estEditando; telaEstanteManter(); };
  const bs = $('#estShare', s); if (bs) bs.onclick = () => compartilharEstante(nTerm);
  const auto = $('#estAuto', s); if (auto) auto.onclick = () => { db.set('estPos', {}); telaEstanteManter(); };
  $('#volta', s).onclick = () => { estEditando = false; fecharSobre(); };
  const pl = $('#estPlus', s); if (pl) pl.onclick = telaPlus;
  s.querySelectorAll('[data-est]').forEach((b) => b.onclick = () => { if (+b.dataset.est && !plus) return pedirPlus('As madeiras são do Plus'); db.set('estEstilo', +b.dataset.est); telaEstante(); });
  s.querySelectorAll('[data-fundo]').forEach((b) => b.onclick = () => { const id = b.dataset.fundo; if (!plus && !GRATIS_EST.has(id)) return pedirPlus('Esse fundo é do Plus'); db.set('estFundo', id); telaEstante(); });
  s.querySelectorAll('[data-item]').forEach((b) => b.onclick = () => {
    const id = b.dataset.item; if (!plus && !GRATIS_EST.has(id)) return pedirPlus('Essa decoração é do Plus');
    const atual = new Set(db.get('estItens', ['suculenta', 'violeta', 'xicara'])); atual.has(id) ? atual.delete(id) : atual.add(id);
    db.set('estItens', [...atual]); const y = s.scrollTop; telaEstante(); $('#sobre').scrollTop = y;
  });
  s.querySelectorAll('[data-pel]').forEach((b) => b.onclick = () => { if (!plus) return pedirPlus('As pelagens são do Plus'); db.set('gatoPel', b.dataset.pel); const y = s.scrollTop; telaEstante(); $('#sobre').scrollTop = y; });
  s.querySelectorAll('[data-roupa]').forEach((b) => b.onclick = () => { if (!plus) return pedirPlus('As roupinhas são do Plus'); db.set('gatoRoupa', b.dataset.roupa); const y = s.scrollTop; telaEstante(); $('#sobre').scrollTop = y; });
  $('#estLuz', s).onclick = () => { if (!plus) return pedirPlus('A luz quente é do Plus'); db.set('estLuz', !db.get('estLuz', true)); const y = s.scrollTop; telaEstante(); $('#sobre').scrollTop = y; };
}

function telaEstanteManter() { const y = $('#sobre').scrollTop; telaEstante(); $('#sobre').scrollTop = y; }

/** Gera uma imagem vertical da estante (formato Stories) e abre o compartilhar do celular. */
async function compartilharEstante(nTerm) {
  const src = $('#estCv'); if (!src) return;
  const W = 1080, H = 1920, cv = document.createElement('canvas'); cv.width = W; cv.height = H;
  const c = cv.getContext('2d');
  c.fillStyle = lin(c, 0, 0, 0, H, ['#1e2a6e', '#141a4a', '#0b0f2e']); c.fillRect(0, 0, W, H);
  for (let i = 0; i < 110; i++) { c.globalAlpha = (50 + (i * 37) % 140) / 255; circE(c, (i * 397) % W, (i * 211) % H, i % 4 ? 1.4 : 2.6, '#fff'); }
  c.globalAlpha = 1;
  try { await document.fonts.load('bold 92px "Libre Baskerville"'); } catch (e) {}
  const esc = Math.min(960 / src.width, 1380 / src.height), ew = src.width * esc, eh = src.height * esc;
  const topo = (H - eh) / 2 - 40, tY = Math.max(150, topo - 70);
  c.textAlign = 'center'; c.fillStyle = '#fff'; c.font = 'bold 92px "Libre Baskerville", Georgia, serif';
  c.fillText('Minha estante', W / 2, tY - 60);
  c.fillStyle = '#ffb547'; c.font = '44px "Libre Baskerville", Georgia, serif';
  c.fillText(nTerm === 1 ? '1 livro terminado 📚' : `${nTerm} livros terminados 📚`, W / 2, tY + 6);
  const x0 = (W - ew) / 2, y0 = Math.max(topo, tY + 60);
  c.save(); c.shadowColor = '#0009'; c.shadowBlur = 60; c.shadowOffsetY = 24; rrE(c, x0, y0, ew, eh, 44, '#000'); c.restore();
  c.save(); c.beginPath(); c.roundRect(x0, y0, ew, eh, 44); c.clip(); c.drawImage(src, x0, y0, ew, eh); c.restore();
  c.beginPath(); c.roundRect(x0, y0, ew, eh, 44); c.strokeStyle = '#ffb54766'; c.lineWidth = 4; c.stroke();
  const yM = Math.min(H - 150, y0 + eh + 120);
  rrE(c, W / 2 - 300, yM - 58, 600, 124, 62, '#ffffff26');
  c.fillStyle = '#fff'; c.font = 'bold 38px Inter, system-ui, sans-serif'; c.fillText('📍 Feito no Acorda Aí', W / 2, yM - 4);
  c.fillStyle = '#fff4dccc'; c.font = '30px Inter, system-ui, sans-serif'; c.fillText('lksbravos.github.io/Acorda-ai', W / 2, yM + 42);
  const blob = await new Promise(r => cv.toBlob(r, 'image/png'));
  const arq = new File([blob], 'minha-estante.png', { type: 'image/png' });
  try {
    if (navigator.canShare && navigator.canShare({ files: [arq] })) { await navigator.share({ files: [arq], text: 'Olha minha estante no Acorda Aí 📚🐈 https://lksbravos.github.io/Acorda-ai/' }); return; }
  } catch (e) { if (e && e.name === 'AbortError') return; }
  const a = document.createElement('a'); a.href = URL.createObjectURL(blob); a.download = 'minha-estante.png'; a.click();
  toast('Imagem salva! Agora é só postar 📚');
}
