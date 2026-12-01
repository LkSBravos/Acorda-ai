'use strict';
// ===================== partida do trem (cena de "Boa viagem") =====================
// desenharPartida(c, W, H, tempoEmSegundos, destino) desenha um quadro.
const TREM = { parado: 0.9, sai: 3.6, total: 4.6 };
function trremEase(u) { return u * u * u; }
/** Quanto o trem andou (px) no tempo t. */
function tremX(t, W) {
  if (t < TREM.parado) return 0;
  const u = Math.min(1, (t - TREM.parado) / (TREM.sai - TREM.parado));
  return trremEase(u) * (W * 1.9);
}
const FUMACA = Array.from({ length: 34 }, (_, i) => ({ nasce: i * 0.11, lado: ((i * 37) % 11) / 11 - 0.5, tam: 0.8 + ((i * 53) % 7) / 10 }));

function desenharPartida(c, WR, HR, t, destino) {
  // a cena é desenhada num "mundo" de 270 px de largura e ampliada pra tela
  const esc = WR / 270, W = 270, H = HR / esc;
  c.save(); c.scale(esc, esc);
  cenaPartida(c, W, H, t);
  c.restore();
  textoPartida(c, WR, HR, t, destino);
}
function cenaPartida(c, W, H, t) {
  const chao = H * 0.52; // topo do trilho
  // céu do entardecer
  let g = c.createLinearGradient(0, 0, 0, chao);
  g.addColorStop(0, '#141a45'); g.addColorStop(0.55, '#3a2f6b'); g.addColorStop(0.85, '#c9715a'); g.addColorStop(1, '#f0a66a');
  c.fillStyle = g; c.fillRect(0, 0, W, chao);
  for (let i = 0; i < 40; i++) { const x = (i * 97) % W, y = (i * 53) % (chao * 0.45); c.globalAlpha = 0.25 + ((i * 13) % 10) / 20; c.fillStyle = '#fff'; c.beginPath(); c.arc(x, y, i % 4 ? 0.8 : 1.3, 0, 7); c.fill(); }
  c.globalAlpha = 1;
  // sol baixo e morros
  g = c.createRadialGradient(W * 0.72, chao - 18, 0, W * 0.72, chao - 18, 90); g.addColorStop(0, 'rgba(255,214,150,.9)'); g.addColorStop(0.25, 'rgba(255,180,110,.35)'); g.addColorStop(1, 'rgba(255,180,110,0)');
  c.fillStyle = g; c.fillRect(0, chao - 120, W, 120);
  c.fillStyle = '#2b2350'; c.beginPath(); c.moveTo(0, chao - 30);
  for (let x = 0; x <= W; x += 10) c.lineTo(x, chao - 30 - Math.sin(x / 70) * 14 - Math.sin(x / 23 + 1) * 5);
  c.lineTo(W, chao); c.lineTo(0, chao); c.fill();
  c.fillStyle = '#211a3f'; c.beginPath(); c.moveTo(0, chao - 12);
  for (let x = 0; x <= W; x += 10) c.lineTo(x, chao - 14 - Math.sin(x / 45 + 2) * 8);
  c.lineTo(W, chao); c.lineTo(0, chao); c.fill();
  // chão
  g = c.createLinearGradient(0, chao, 0, H); g.addColorStop(0, '#1b1633'); g.addColorStop(1, '#0d0b1d'); c.fillStyle = g; c.fillRect(0, chao, W, H - chao);
  // trilhos e dormentes
  const tr = chao + 34;
  for (let x = -10; x < W + 20; x += 16) { c.fillStyle = '#3a2b25'; c.fillRect(x, tr + 2, 11, 6); }
  c.fillStyle = '#8b8fa8'; c.fillRect(0, tr - 1, W, 3); c.fillStyle = 'rgba(255,255,255,.35)'; c.fillRect(0, tr - 1, W, 1);
  c.fillStyle = '#6b6f86'; c.fillRect(0, tr + 6, W, 2);
  // plataforma da estação (frente)
  const pf = tr + 12;
  g = c.createLinearGradient(0, pf, 0, H); g.addColorStop(0, '#4a4560'); g.addColorStop(0.06, '#3a3550'); g.addColorStop(1, '#221e35');
  c.fillStyle = g; c.fillRect(0, pf, W, H - pf);
  c.fillStyle = '#ffd23f'; for (let x = 0; x < W; x += 14) c.fillRect(x, pf + 3, 9, 2.5);
  c.fillStyle = 'rgba(0,0,0,.35)'; c.fillRect(0, pf - 1, W, 2);
  // banco e mala na plataforma
  const by = pf + 64;
  c.fillStyle = 'rgba(0,0,0,.3)'; c.beginPath(); c.ellipse(70, by + 2, 48, 5, 0, 0, 7); c.fill();
  c.fillStyle = '#6b4a33'; for (let k = 0; k < 3; k++) { c.beginPath(); c.roundRect(28, by - 34 + k * 7, 84, 5, 2); c.fill(); }
  c.fillStyle = '#7a5638'; c.beginPath(); c.roundRect(28, by - 16, 84, 6, 2); c.fill();
  c.fillStyle = '#1b1633'; [34, 102].forEach((x) => { c.fillRect(x, by - 12, 4, 13); c.fillRect(x - 1, by - 36, 3, 22); });
  c.fillStyle = 'rgba(0,0,0,.3)'; c.beginPath(); c.ellipse(150, by + 2, 18, 4, 0, 0, 7); c.fill();
  let gm = c.createLinearGradient(136, 0, 166, 0); gm.addColorStop(0, '#a8402f'); gm.addColorStop(0.5, '#d9634a'); gm.addColorStop(1, '#8e3426');
  c.fillStyle = gm; c.beginPath(); c.roundRect(136, by - 24, 30, 25, 4); c.fill();
  c.strokeStyle = '#3a2420'; c.lineWidth = 2.5; c.beginPath(); c.roundRect(145, by - 30, 12, 7, 3); c.stroke();
  c.fillStyle = '#e8b04a'; c.fillRect(141, by - 24, 2.5, 25); c.fillRect(159, by - 24, 2.5, 25);
  c.fillStyle = 'rgba(255,255,255,.12)'; c.fillRect(138, by - 21, 26, 2);

  // estação ao fundo (esquerda): telhado, colunas, placa, poste com luz
  const ex = 8, ew = W * 0.62, eTopo = chao - 118;
  c.fillStyle = '#2a2448'; c.fillRect(ex, eTopo + 22, ew, chao - eTopo - 22 + 30);
  c.fillStyle = 'rgba(255,200,120,.18)'; c.fillRect(ex, eTopo + 22, ew, chao - eTopo + 8);
  for (let i = 0; i < 3; i++) { const wx = ex + 18 + i * (ew - 36) / 3; c.fillStyle = '#ffcf7a'; c.globalAlpha = 0.85; c.beginPath(); c.roundRect(wx, eTopo + 44, 28, 34, [14, 14, 2, 2]); c.fill(); c.globalAlpha = 1; c.strokeStyle = '#3b2f5c'; c.lineWidth = 2; c.beginPath(); c.moveTo(wx + 14, eTopo + 44); c.lineTo(wx + 14, eTopo + 78); c.moveTo(wx, eTopo + 62); c.lineTo(wx + 28, eTopo + 62); c.stroke(); }
  c.fillStyle = '#5a2f3a'; c.beginPath(); c.moveTo(ex - 10, eTopo + 24); c.lineTo(ex + ew / 2, eTopo); c.lineTo(ex + ew + 10, eTopo + 24); c.closePath(); c.fill();
  c.fillStyle = '#6e3a45'; c.fillRect(ex - 10, eTopo + 22, ew + 20, 5);
  // placa com o destino
  c.fillStyle = '#efe6d2'; c.beginPath(); c.roundRect(ex + ew / 2 - 46, eTopo + 6, 92, 16, 3); c.fill();
  c.fillStyle = '#2a2448'; c.font = 'bold 9px Georgia,serif'; c.textAlign = 'center'; c.fillText('ESTAÇÃO', ex + ew / 2, eTopo + 17.5); c.textAlign = 'left';
  // poste
  const px = W * 0.86;
  c.fillStyle = '#1a1630'; c.fillRect(px - 2, pf - 92, 4, 92); c.fillRect(px - 9, pf - 94, 18, 3);
  g = c.createRadialGradient(px, pf - 84, 0, px, pf - 84, 60); g.addColorStop(0, 'rgba(255,214,140,.55)'); g.addColorStop(1, 'rgba(255,214,140,0)'); c.fillStyle = g; c.fillRect(px - 60, pf - 144, 120, 120);
  c.fillStyle = '#ffe2a8'; c.beginPath(); c.arc(px, pf - 85, 4.5, 0, 7); c.fill();

  // trem
  const dx = tremX(t, W);
  const x0 = 98 + dx, base = tr - 2;
  desenharFumaca(c, t, x0, base, W);
  desenharTrem(c, x0, base, t, dx);
  // poste por cima (frente) — só a coluna
  c.fillStyle = '#14112a'; c.fillRect(px - 2.5, pf - 92, 5, 98);

}
function textoPartida(c, W, H, t, destino) {
  const a = Math.min(1, Math.max(0, (t - 1.5) / 0.9)) * (t > TREM.total - 0.6 ? Math.max(0, (TREM.total - t) / 0.6) : 1);
  if (a > 0) {
    c.globalAlpha = a; c.textAlign = 'center';
    c.fillStyle = '#fff4dc'; c.font = '46px "Libre Baskerville",Georgia,serif'; c.fillText('Boa viagem', W / 2, H * 0.8 + (1 - a) * 10);
    c.fillStyle = 'rgba(255,244,220,.75)'; c.font = '16px "Libre Baskerville",Georgia,serif'; c.fillText(destino ? 'até ' + destino : '', W / 2, H * 0.8 + 34 + (1 - a) * 10);
    c.textAlign = 'left'; c.globalAlpha = 1;
  }
  // escurece no fim
  if (t > TREM.total - 0.5) { c.fillStyle = `rgba(13,15,43,${Math.min(1, (t - (TREM.total - 0.5)) / 0.5)})`; c.fillRect(0, 0, W, H); }
}

function desenharFumaca(c, t, x0, base, W) {
  // a fumaça sai da chaminé e fica no ar onde nasceu (o trem anda, ela não)
  const chamine = (tt) => 98 + tremX(tt, W) + 150;
  for (const f of FUMACA) {
    const idade = t - f.nasce; if (idade < 0 || idade > 2.6) continue;
    const ox = chamine(f.nasce), oy = base - 74;
    const u = idade / 2.6;
    const x = ox - idade * 14 + f.lado * 20 * u, y = oy - idade * 46 - u * u * 30;
    const r = (7 + idade * 16) * f.tam;
    const g = c.createRadialGradient(x - r * 0.3, y - r * 0.3, 0, x, y, r);
    const al = 0.55 * (1 - u) * Math.min(1, idade * 6);
    g.addColorStop(0, `rgba(245,240,250,${al})`); g.addColorStop(0.6, `rgba(210,205,225,${al * 0.7})`); g.addColorStop(1, 'rgba(200,195,220,0)');
    c.fillStyle = g; c.beginPath(); c.arc(x, y, r, 0, 7); c.fill();
  }
  // vapor do apito
  if (t > 0.25 && t < 1.5) {
    const u = (t - 0.25) / 1.25;
    for (let k = 0; k < 5; k++) { const x = x0 + 122 - k * 5 - u * 18, y = base - 66 - k * 7 - u * 14, r = 4 + k * 3 + u * 8;
      c.fillStyle = `rgba(255,255,255,${0.35 * (1 - u)})`; c.beginPath(); c.arc(x, y, r, 0, 7); c.fill(); }
  }
}

function roda(c, x, y, r, ang, cor) {
  c.fillStyle = '#18142a'; c.beginPath(); c.arc(x, y, r, 0, 7); c.fill();
  c.strokeStyle = cor; c.lineWidth = 2; c.beginPath(); c.arc(x, y, r - 1.5, 0, 7); c.stroke();
  c.lineWidth = 1.2; for (let k = 0; k < 8; k++) { const a = ang + (k * Math.PI) / 4; c.beginPath(); c.moveTo(x, y); c.lineTo(x + Math.cos(a) * (r - 2), y + Math.sin(a) * (r - 2)); c.stroke(); }
  c.fillStyle = cor; c.beginPath(); c.arc(x, y, r * 0.22, 0, 7); c.fill();
}

function vagao(c, x, base, w, corA, corB, numJan) {
  const h = 40, y = base - 12 - h;
  let g = c.createLinearGradient(0, y, 0, y + h); g.addColorStop(0, corB); g.addColorStop(0.15, corA); g.addColorStop(1, mixHex(corA, '#000000', 0.35));
  c.fillStyle = g; c.beginPath(); c.roundRect(x, y, w, h, 4); c.fill();
  c.fillStyle = '#2a1f2a'; c.beginPath(); c.roundRect(x - 2, y - 6, w + 4, 8, [6, 6, 1, 1]); c.fill();
  c.fillStyle = '#e8b04a'; c.fillRect(x, y + h - 10, w, 2);
  for (let i = 0; i < numJan; i++) {
    const jx = x + 8 + i * (w - 16) / numJan, jw = (w - 16) / numJan - 6;
    g = c.createLinearGradient(0, y + 8, 0, y + 24); g.addColorStop(0, '#ffe7a8'); g.addColorStop(1, '#f2b660');
    c.fillStyle = g; c.beginPath(); c.roundRect(jx, y + 8, jw, 16, 2); c.fill();
  }
  c.fillStyle = '#18142a'; c.fillRect(x + 4, base - 12, w - 8, 4);
}
function mixHex(a, b, t) { return '#' + [1, 3, 5].map((i) => Math.round(parseInt(a.substr(i, 2), 16) * (1 - t) + parseInt(b.substr(i, 2), 16) * t).toString(16).padStart(2, '0')).join(''); }

function desenharTrem(c, x0, base, t, dx) {
  const ang = dx / 9;
  // vagões atrás (à esquerda)
  vagao(c, x0 - 94, base, 86, '#b5453a', '#d9695a', 3);
  [x0 - 82, x0 - 24].forEach((rx) => roda(c, rx, base - 7, 7, ang * 1.6, '#8b8fa8'));
  // engate
  c.fillStyle = '#18142a'; c.fillRect(x0 - 10, base - 18, 12, 3);
  // locomotiva
  const lx = x0;
  // cabine
  let g = c.createLinearGradient(0, base - 70, 0, base - 12); g.addColorStop(0, '#2a3870'); g.addColorStop(1, '#141b40');
  c.fillStyle = g; c.beginPath(); c.roundRect(lx, base - 66, 46, 54, 3); c.fill();
  c.fillStyle = '#2a1f2a'; c.beginPath(); c.roundRect(lx - 4, base - 72, 54, 8, [6, 6, 1, 1]); c.fill();
  g = c.createLinearGradient(0, base - 58, 0, base - 38); g.addColorStop(0, '#ffe7a8'); g.addColorStop(1, '#f2b660');
  c.fillStyle = g; c.beginPath(); c.roundRect(lx + 10, base - 58, 24, 20, 3); c.fill();
  c.strokeStyle = '#141b40'; c.lineWidth = 2; c.beginPath(); c.moveTo(lx + 22, base - 58); c.lineTo(lx + 22, base - 38); c.stroke();
  // caldeira
  g = c.createLinearGradient(0, base - 54, 0, base - 18); g.addColorStop(0, '#5b6bb8'); g.addColorStop(0.3, '#2f3c7e'); g.addColorStop(1, '#141b40');
  c.fillStyle = g; c.beginPath(); c.roundRect(lx + 44, base - 52, 86, 36, [3, 16, 16, 3]); c.fill();
  c.fillStyle = '#e8b04a'; [lx + 60, lx + 88, lx + 114].forEach((bx) => c.fillRect(bx, base - 52, 3, 36));
  c.fillStyle = 'rgba(255,255,255,.18)'; c.fillRect(lx + 46, base - 47, 80, 3);
  // frente: farol e limpa-trilhos
  c.fillStyle = '#1b1633'; c.beginPath(); c.arc(lx + 130, base - 34, 15, -Math.PI / 2, Math.PI / 2); c.fill();
  g = c.createRadialGradient(lx + 136, base - 44, 0, lx + 136, base - 44, 40); g.addColorStop(0, 'rgba(255,230,160,.6)'); g.addColorStop(1, 'rgba(255,230,160,0)'); c.fillStyle = g; c.beginPath(); c.moveTo(lx + 136, base - 44); c.lineTo(lx + 230, base - 64); c.lineTo(lx + 230, base - 24); c.closePath(); c.fill();
  c.fillStyle = '#ffe9b0'; c.beginPath(); c.arc(lx + 137, base - 44, 4, 0, 7); c.fill();
  c.fillStyle = '#3a3550'; c.beginPath(); c.moveTo(lx + 128, base - 16); c.lineTo(lx + 148, base - 4); c.lineTo(lx + 128, base - 4); c.closePath(); c.fill();
  // chaminé, domo e apito
  g = c.createLinearGradient(lx + 142, 0, lx + 158, 0); g.addColorStop(0, '#141b40'); g.addColorStop(0.5, '#3a4a8e'); g.addColorStop(1, '#141b40');
  c.fillStyle = g; c.beginPath(); c.moveTo(lx + 143, base - 52); c.lineTo(lx + 139, base - 74); c.lineTo(lx + 161, base - 74); c.lineTo(lx + 157, base - 52); c.closePath(); c.fill();
  c.fillStyle = '#e8b04a'; c.fillRect(lx + 137, base - 77, 26, 4);
  c.beginPath(); c.ellipse(lx + 96, base - 54, 10, 7, 0, Math.PI, 0); c.fill();
  c.fillStyle = '#c8922e'; c.fillRect(lx + 120, base - 62, 4, 10);
  // chassi e rodas
  c.fillStyle = '#18142a'; c.fillRect(lx - 2, base - 16, 134, 5);
  roda(c, lx + 20, base - 8, 8, ang * 1.4, '#8b8fa8');
  roda(c, lx + 62, base - 13, 13, ang, '#c8922e'); roda(c, lx + 96, base - 13, 13, ang, '#c8922e');
  roda(c, lx + 124, base - 7, 7, ang * 1.8, '#8b8fa8');
  // biela ligando as rodas grandes
  const bx1 = lx + 62 + Math.cos(ang) * 7, by1 = base - 13 + Math.sin(ang) * 7, bx2 = lx + 96 + Math.cos(ang) * 7, by2 = base - 13 + Math.sin(ang) * 7;
  c.strokeStyle = '#d9dbe6'; c.lineWidth = 3; c.lineCap = 'round'; c.beginPath(); c.moveTo(bx1, by1); c.lineTo(bx2, by2); c.stroke();
  c.beginPath(); c.moveTo(bx2, by2); c.lineTo(lx + 128, base - 22); c.stroke();
}
