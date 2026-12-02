'use strict';
// ===================== avisar alguém que estou chegando =====================
const normFone = (f) => { let d = String(f || '').replace(/\D/g, '').replace(/^0+/, ''); if (d.length >= 10 && d.length <= 11) d = '55' + d; return d; };
function msgChegada(dest, eta) {
  const nome = db.get('avisoNome', '');
  const oi = nome ? `Oi, ${nome.trim().split(' ')[0]}! ` : 'Oi! ';
  return `${oi}Tô chegando em ${dest.n}.${eta ? ` Faltam uns ${dur(Math.max(1, Math.round(eta)))}.` : ''}\n\n(aviso automático do Acorda Aí ⏰)`;
}
function abrirWhats(dest, eta) {
  const fone = db.get('avisoFone', ''); const t = encodeURIComponent(msgChegada(dest, eta));
  window.open(fone ? `https://wa.me/${fone}?text=${t}` : `https://wa.me/?text=${t}`, '_blank');
}
function botaoWhats() {
  const nome = db.get('avisoNome', '');
  return `<button class="btn sec" id="zap" style="color:var(--verde);border-color:#5ee6a899;margin-bottom:10px">💬 ${nome ? 'Avisar ' + esc(nome.split(' ')[0]) + ' que estou chegando' : 'Avisar alguém no WhatsApp'}</button>`;
}
function cardAvisoHtml() {
  const auto = plus && db.get('avisoAuto', true), min = db.get('avisoMin', 20);
  return `<div class="card" id="cAviso"><h2>Avisar alguém que estou chegando</h2>
    <p class="mini" style="margin:0">Quem vai te buscar recebe uma mensagem no WhatsApp quando você estiver perto.</p>
    <input type="text" id="aNome" placeholder="Nome" value="${esc(db.get('avisoNome', ''))}">
    <input type="tel" id="aFone" placeholder="WhatsApp com DDD" value="${esc(db.get('avisoFone', ''))}">
    ${troca('aAuto', 'Lembrar sozinho na hora certa ✦', plus ? null : 'Do Plus. Sem ele, use o botão durante a viagem', auto)}
    ${auto ? chips([10, 20, 30, 45].map((m) => [String(m), m + ' min']), String(min), 'amin') : ''}</div>`;
}
function ligarCardAviso() {
  const c = $('#cAviso'); if (!c) return;
  $('#aNome', c).onchange = (e) => db.set('avisoNome', e.target.value.trim());
  $('#aFone', c).onchange = (e) => { const f = normFone(e.target.value); db.set('avisoFone', f); e.target.value = f; };
  $('#aAuto', c).onclick = () => { if (!plus) return pedirPlus('O aviso automático é do Plus'); db.set('avisoAuto', !db.get('avisoAuto', true)); telaConfigViagem(); };
  c.querySelectorAll('[data-amin]').forEach((b) => b.onclick = () => { db.set('avisoMin', +b.dataset.amin); telaConfigViagem(); });
}
function checarAvisoAuto(dest, dist) {
  if (V.avisou || !plus || !db.get('avisoAuto', true) || !db.get('avisoFone', '')) return;
  const m = db.get('avisoMin', 20);
  if ((V.eta != null && V.eta <= m) || (V.eta == null && dist <= m * 0.8)) {
    V.avisou = true; plinn();
    const nome = db.get('avisoNome', '') || 'seu contato';
    const f = modal(`<h2>Avisar ${esc(nome)} que você está chegando?</h2><p class="mini">A mensagem abre pronta no WhatsApp.</p>
      <button class="btn" id="mZap">💬 Mandar no WhatsApp</button><button class="btn sec" id="mNao">Agora não</button>`);
    $('#mZap', f).onclick = () => { abrirWhats(dest, V.eta); f.remove(); };
    $('#mNao', f).onclick = () => f.remove();
  }
}

// ===================== indique e ganhe =====================
async function aparelho() {
  let a = db.get('aparelho'); if (!a) { a = [...crypto.getRandomValues(new Uint8Array(12))].map((b) => b.toString(16).padStart(2, '0')).join(''); db.set('aparelho', a); }
  return a;
}
async function meuCodigo() {
  const h = new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode('acordaai:' + (await aparelho()))));
  const al = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789'; return [...h.slice(0, 6)].map((b) => al[b % al.length]).join('');
}
async function verificarConvite(c) {
  try {
    const [p, sg] = c.replace(/^CONVITE-/, '').split('.');
    const chave = await crypto.subtle.importKey('spki', b64d(CHAVE_PUBLICA), { name: 'ECDSA', namedCurve: 'P-256' }, false, ['verify']);
    const dados = b64d(p);
    if (!(await crypto.subtle.verify({ name: 'ECDSA', hash: 'SHA-256' }, chave, b64d(sg), dados))) return 0;
    const o = JSON.parse(new TextDecoder().decode(dados)); return o.tipo === 'convite' ? o.ate : 0;
  } catch (e) { return 0; }
}
// o Plus também vale enquanto durar o presente do convite
const _carregarPlus = carregarPlus;
carregarPlus = async function () { await _carregarPlus(); if (!plus) { const c = db.get('plus_convite'); if (c && (await verificarConvite(c)) > Date.now()) plus = true; } };
let convEstado = null;
async function atualizarConvite() {
  const b = await api(); if (!b) return;
  try {
    const r = await (await fetch(`${b}/indicacoes?r=${await meuCodigo()}&d=${await aparelho()}`)).json();
    if (r.erro) return; convEstado = r;
    if (r.codigo && (await verificarConvite(r.codigo)) > Date.now()) { db.set('plus_convite', r.codigo); if (!plus) { plus = true; aplicarCeu(); } }
  } catch (e) {}
}
async function usarConvite(bruto) {
  const r = String(bruto || '').toUpperCase().replace(/[^A-Z0-9]/g, '');
  if (r.length !== 6) return 'Código inválido';
  if (r === (await meuCodigo())) return 'Esse é o seu próprio código 😅';
  if (db.get('indicadoPor')) return 'Você já usou um convite';
  const b = await api(); if (!b) return 'Sem internet agora';
  try {
    const res = await (await fetch(`${b}/indicar`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ r, d: await aparelho() }) })).json();
    if (res.ok) { db.set('indicadoPor', r); return 'Convite ativado! Seu amigo agradece 🎉'; }
    if (res.motivo === 'ja') { db.set('indicadoPor', r); return 'Este aparelho já ativou um convite antes'; }
    if (res.motivo === 'limite') return 'Muitos convites ativados nessa internet hoje. Tenta amanhã.';
    return 'Não achei esse código';
  } catch (e) { return 'Sem internet agora'; }
}
async function telaConvite() {
  const cod = await meuCodigo(); const n = convEstado ? convEstado.n : 0; const ciclo = n % 3;
  const ate = convEstado && convEstado.ate > Date.now() ? Math.ceil((convEstado.ate - Date.now()) / 864e5) : 0;
  const s = abrirSobre(`
    <div class="cabec"><button class="voltar" id="volta" aria-label="Voltar">‹</button><h1 style="margin:0">Indique e ganhe</h1></div>
    <div class="pilha" style="text-align:center">
      <div style="font-size:64px">🎁</div>
      <p>Chame 3 amigos e ganhe 7 dias de Plus. Chamou mais 3? Mais uma semana, e assim vai.</p>
      <div class="card" style="align-items:center">
        <div style="display:flex;gap:14px;justify-content:center">${[0, 1, 2].map((i) => `<div style="width:46px;height:46px;border-radius:50%;display:grid;place-items:center;font-weight:800;border:1px solid #ffb54788;${i < ciclo ? 'background:var(--sol);color:#0d0f2b' : 'background:#ffffff14;color:var(--soft)'}">${i < ciclo ? '✓' : i + 1}</div>`).join('')}</div>
        <span class="mini">${convEstado ? `${n} ${n === 1 ? 'amigo entrou' : 'amigos entraram'} pelo seu convite` : 'Conferindo seus convites…'}</span>
        ${ate ? `<b style="color:var(--sol)">✦ Plus de presente ativo por mais ${ate} ${ate === 1 ? 'dia' : 'dias'}</b>` : ''}
      </div>
      <span class="mini">Seu código</span>
      <div style="font:900 34px Archivo,sans-serif;color:var(--sol);letter-spacing:6px">${cod}</div>
      <button class="btn" id="cConv">Convidar amigos</button>
      <p class="mini">Conta quando o amigo instala o app e ativa o seu convite. Cada aparelho só conta uma vez.</p>
      ${db.get('indicadoPor') ? '' : `<div class="card" style="text-align:left"><b>Um amigo te convidou?</b>
        <div class="linha"><input type="text" id="cAmigo" maxlength="6" placeholder="Código do amigo" style="text-transform:uppercase" class="cresce"><button class="btn" id="cUsar" style="width:auto;padding:0 18px">Usar</button></div></div>`}
    </div>`);
  $('#volta', s).onclick = fecharSobre;
  $('#cConv', s).onclick = async () => {
    const site = location.origin + location.pathname.replace(/app\/.*$/, '');
    const texto = `Baixa o Acorda Aí! É um despertador por GPS: toca antes de chegar no destino, aí dá pra dormir tranquilo na viagem 😴🚌\n\n${site}\n\nDepois de instalar, abre este link pra ativar meu convite:\n${site}c.html#${cod}\n(ou digita o código ${cod} em Ajustes › Indique e ganhe)`;
    try { await navigator.share({ text: texto }); } catch (e) { try { await navigator.clipboard.writeText(texto); toast('Convite copiado! Cole no WhatsApp'); } catch (e2) {} }
  };
  const u = $('#cUsar', s); if (u) u.onclick = async () => { toast(await usarConvite($('#cAmigo', s).value)); telaConvite(); };
  if (!convEstado) { await atualizarConvite(); if (convEstado && $('#sobre').classList.contains('on')) telaConvite(); }
}

// ===================== backup =====================
function salvarBackup() {
  const dados = {}; for (let i = 0; i < localStorage.length; i++) { const k = localStorage.key(i); if (k.startsWith('aa_')) dados[k] = localStorage.getItem(k); }
  const a = document.createElement('a');
  a.href = URL.createObjectURL(new Blob([JSON.stringify({ app: 'acordaai', v: 1, dados })], { type: 'application/json' }));
  a.download = 'acorda-ai-backup.json'; a.click(); toast('Backup salvo! Guarde esse arquivo');
}
function restaurarBackup(arquivo) {
  const r = new FileReader();
  r.onload = () => {
    try {
      const o = JSON.parse(r.result); if (o.app !== 'acordaai') throw 0;
      const f = modal(`<h2>Restaurar backup?</h2><p class="mini">Os dados atuais serão trocados pelos do backup.</p><button class="btn" id="bOk">Restaurar</button><button class="btn sec" id="bNao">Cancelar</button>`);
      $('#bNao', f).onclick = () => f.remove();
      $('#bOk', f).onclick = () => { Object.entries(o.dados).forEach(([k, v]) => localStorage.setItem(k, v)); location.reload(); };
    } catch (e) { toast('Esse arquivo não é um backup do Acorda Aí'); }
  };
  r.readAsText(arquivo);
}

// ===================== ajustes: novos cartões =====================
const _ajustes = ABAS.ajustes;
ABAS.ajustes = function () {
  _ajustes();
  const pilha = $('#tela .pilha'); const sobre = [...pilha.children].pop();
  sobre.insertAdjacentHTML('beforebegin', `
    <div class="plus" id="abreConvite" style="background:linear-gradient(90deg,#5ee6a82e,#ffb5471f)"><span style="font-size:22px">🎁</span><span class="cresce"><b>Indique e ganhe</b><div class="mini">A cada 3 amigos, 7 dias de Plus grátis</div></span><b style="color:var(--sol)">›</b></div>
    <div class="card"><h2>Backup</h2><p class="mini" style="margin:0">Vai trocar de celular? Salve um arquivo com sua estante, estatísticas e ajustes, e abra ele no celular novo.</p>
      <div class="linha"><button class="btn" id="bSalvar">Salvar backup</button><button class="btn sec" id="bAbrir">Restaurar</button></div>
      <input type="file" id="bArq" accept="application/json,.json" hidden>
      <p class="mini" style="margin:0">Os arquivos dos livros (PDF/EPUB) não vão no backup.</p></div>`);
  $('#abreConvite').onclick = telaConvite;
  sobre.insertAdjacentHTML('beforebegin', `<div class="card"><h2>Viagem</h2>${troca('tTrem', 'Trem partindo ao iniciar', 'Animação de "Boa viagem" com apito suave', db.get('partidaTrem', true))}${troca('tDesvio', 'Avisar se a rota desviar', 'Vibra e avisa se você estiver se afastando do destino', db.get('avisoDesvio', true))}</div>`);
  $('#tTrem').onclick = () => { db.set('partidaTrem', !db.get('partidaTrem', true)); ABAS.ajustes(); };
  $('#tDesvio').onclick = () => { db.set('avisoDesvio', !db.get('avisoDesvio', true)); ABAS.ajustes(); };
  $('#bSalvar').onclick = salvarBackup;
  $('#bAbrir').onclick = () => $('#bArq').click();
  $('#bArq').onchange = (e) => e.target.files[0] && restaurarBackup(e.target.files[0]);
};
// confere o presente do convite de vez em quando
setTimeout(() => { if (Date.now() - db.get('convConsulta', 0) > 6 * 3600e3) { db.set('convConsulta', Date.now()); atualizarConvite(); } }, 3000);

// ===================== partida do trem =====================
function apitoTrem() {
  const a = audio(); if (!a) return; const t0 = a.currentTime + 0.05;
  const saida = a.createGain(); saida.gain.value = 0.18; saida.connect(a.destination);
  [[0.25, 0.42], [0.82, 0.85]].forEach(([ini, dur]) => {
    const g = a.createGain(); g.gain.setValueAtTime(0, t0 + ini); g.gain.linearRampToValueAtTime(1, t0 + ini + 0.16); g.gain.setValueAtTime(1, t0 + ini + dur); g.gain.exponentialRampToValueAtTime(0.001, t0 + ini + dur + 0.35); g.connect(saida);
    [440, 523.25, 659.25].forEach((f, k) => { const o = a.createOscillator(); o.frequency.value = f; const v = a.createGain(); v.gain.value = 0.3 - k * 0.04; o.connect(v); v.connect(g);
      const lfo = a.createOscillator(); lfo.frequency.value = 5.2; const lg = a.createGain(); lg.gain.value = f * 0.004; lfo.connect(lg); lg.connect(o.frequency);
      o.start(t0 + ini); o.stop(t0 + ini + dur + 0.4); lfo.start(t0 + ini); lfo.stop(t0 + ini + dur + 0.4); });
  });
  // tchuc tchuc
  const ruido = a.createBuffer(1, a.sampleRate * 0.12, a.sampleRate); const dd = ruido.getChannelData(0); for (let i = 0; i < dd.length; i++) dd[i] = (Math.random() * 2 - 1) * Math.exp(-i / (a.sampleRate * 0.035));
  let t = 1.0, iv = 0.46, vol = 0.5;
  while (t < 3.5) { const s = a.createBufferSource(); s.buffer = ruido; const f = a.createBiquadFilter(); f.type = 'lowpass'; f.frequency.value = 900; const g = a.createGain(); g.gain.value = vol; s.connect(f); f.connect(g); g.connect(saida); s.start(t0 + t); t += iv; iv = Math.max(0.14, iv * 0.84); vol *= t > 2.6 ? 0.8 : 0.97; }
}
function partidaTrem(destino) {
  if (!db.get('partidaTrem', true)) return;
  const cv = document.createElement('canvas'); cv.style.cssText = 'position:fixed;inset:0;width:100%;height:100%;z-index:50;background:#0d0f2b';
  document.body.appendChild(cv); apitoTrem();
  const W = innerWidth, H = innerHeight, dpr = devicePixelRatio || 1; cv.width = W * dpr; cv.height = H * dpr;
  const c = cv.getContext('2d'); const t0 = performance.now(); let fim = false;
  const sair = () => { fim = true; cv.remove(); };
  cv.onclick = sair;
  const q = (ts) => { if (fim) return; const t = (ts - t0) / 1000; if (t >= TREM.total) return sair();
    c.setTransform(dpr, 0, 0, dpr, 0, 0); desenharPartida(c, W, H, t, destino); requestAnimationFrame(q); };
  requestAnimationFrame(q);
}
