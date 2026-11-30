'use strict';
// ===================== LEITURA =====================
const idb = {
  abrir() {
    return (this._p ||= new Promise((ok, err) => {
      const r = indexedDB.open('acordaai', 1);
      r.onupgradeneeded = () => r.result.createObjectStore('arquivos');
      r.onsuccess = () => ok(r.result); r.onerror = () => err(r.error);
    }));
  },
  async op(modo, fn) {
    const d = await this.abrir();
    return new Promise((ok, err) => { const t = d.transaction('arquivos', modo); const r = fn(t.objectStore('arquivos')); t.oncomplete = () => ok(r && r.result); t.onerror = () => err(t.error); });
  },
  put(k, v) { return this.op('readwrite', (s) => s.put(v, k)); },
  get(k) { return this.op('readonly', (s) => s.get(k)); },
  del(k) { return this.op('readwrite', (s) => s.delete(k)); },
};
const scripts = {};
function carregarScript(src) {
  return (scripts[src] ||= new Promise((ok, err) => { const s = document.createElement('script'); s.src = src; s.onload = ok; s.onerror = err; document.head.appendChild(s); }));
}
async function pdfjs() {
  await carregarScript('https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.min.js');
  window.pdfjsLib.GlobalWorkerOptions.workerSrc = 'https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.worker.min.js';
  return window.pdfjsLib;
}

const livros = () => db.get('livros', []);
const salvarLivros = (l) => db.set('livros', l);
const livro = (id) => livros().find((l) => l.id === id);
function atualizarLivro(id, mud) { salvarLivros(livros().map((l) => (l.id === id ? { ...l, ...mud } : l))); }
const sessoes = () => db.get('sessoes', []);
function registrarSessao(id, s, pos) {
  const l = livro(id); if (!l) return;
  const pags = l.tipo === 'pdf' || l.tipo === 'fisico' ? Math.max(0, Math.min(2000, pos - (l.pos || 0))) : 0;
  db.set('sessoes', [...sessoes(), { l: id, t: l.titulo, i: Date.now() - s * 1000, s, p: pags }].slice(-1500));
  atualizarLivro(id, { seg: (l.seg || 0) + s, lido: Date.now(), pos });
}
const diaDe = (ms) => { const d = new Date(ms); return `${d.getFullYear()}-${d.getMonth()}-${d.getDate()}`; };
function ultimos7() {
  const por = {}; sessoes().forEach((x) => { por[diaDe(x.i)] = (por[diaDe(x.i)] || 0) + x.s; });
  const nomes = ['dom', 'seg', 'ter', 'qua', 'qui', 'sex', 'sáb'];
  return [6, 5, 4, 3, 2, 1, 0].map((k) => { const d = new Date(); d.setDate(d.getDate() - k); return [k === 0 ? 'hoje' : nomes[d.getDay()], Math.floor((por[diaDe(d)] || 0) / 60)]; });
}
function sequencia() {
  const dias = new Set(sessoes().filter((x) => x.s >= 60).map((x) => diaDe(x.i)));
  const d = new Date(); if (!dias.has(diaDe(d))) d.setDate(d.getDate() - 1);
  let n = 0; while (dias.has(diaDe(d))) { n++; d.setDate(d.getDate() - 1); }
  return n;
}
const podeAdicionar = () => plus || livros().filter((l) => !l.terminado).length < LIMITE_ESTANTE;

// --- sessão de leitura (por relógio; sobrevive a bloquear a tela) ---
const Foco = {
  get: () => db.get('foco', null),
  iniciar(id) {
    const f = this.get();
    if (f && f.livro === id) return;
    if (f) { const s = Math.floor(this.lido() / 1000); if (s >= 60) registrarSessao(f.livro, s, (livro(f.livro) || {}).pos || 0); }
    db.set('foco', { livro: id, inicio: Date.now(), pausaAcum: 0, pausadoDesde: 0 });
  },
  pausado() { const f = this.get(); return !!(f && f.pausadoDesde); },
  pausar() { const f = this.get(); if (f && !f.pausadoDesde) db.set('foco', { ...f, pausadoDesde: Date.now() }); },
  continuar() { const f = this.get(); if (f && f.pausadoDesde) db.set('foco', { ...f, pausaAcum: f.pausaAcum + (Date.now() - f.pausadoDesde), pausadoDesde: 0 }); },
  pausa() { const f = this.get(); if (!f) return 0; return f.pausaAcum + (f.pausadoDesde ? Date.now() - f.pausadoDesde : 0); },
  pausaAtual() { const f = this.get(); return f && f.pausadoDesde ? Date.now() - f.pausadoDesde : 0; },
  lido() { const f = this.get(); return f ? Math.max(0, Date.now() - f.inicio - this.pausa()) : 0; },
  finalizar() { const s = Math.floor(this.lido() / 1000); db.set('foco', null); return s; },
};

const CORES = [['#ffb547', '#ff7a45'], ['#7c8cff', '#3b47a8'], ['#5ee6a8', '#1f8a70'], ['#ef5d7a', '#8a2a4a']];
const corDe = (t) => CORES[[...t].reduce((a, c) => (a * 31 + c.charCodeAt(0)) >>> 0, 7) % CORES.length];
function capaHtml(l) {
  if (l.capa) return `<div class="capa" style="background:#fff url(${l.capa}) center/cover"></div>`;
  const [a, b] = corDe(l.titulo); return `<div class="capa" style="background:linear-gradient(160deg,${a},${b})">${esc(l.titulo.slice(0, 50))}</div>`;
}
function anel(fracao, tam = 118) {
  const r = (tam - 12) / 2, c = 2 * Math.PI * r;
  return `<svg width="${tam}" height="${tam}" style="transform:rotate(-90deg)"><circle cx="${tam / 2}" cy="${tam / 2}" r="${r}" fill="none" stroke="#2c3870" stroke-width="11"/><circle cx="${tam / 2}" cy="${tam / 2}" r="${r}" fill="none" stroke="#ffb547" stroke-width="11" stroke-linecap="round" stroke-dasharray="${c * Math.min(1, fracao)} ${c}"/></svg>`;
}

ABAS.leitura = function () {
  const sem = ultimos7(), hoje = sem[6][1], meta = db.get('meta', 30), seq = sequencia();
  const lista = livros().filter((l) => !l.terminado), terminados = livros().filter((l) => l.terminado);
  const ativo = Foco.get() && livro(Foco.get().livro);
  const max = Math.max(meta, ...sem.map((x) => x[1]), 1);
  const t = $('#tela');
  t.innerHTML = `<div class="pilha">
    <div><h1>Leitura</h1><p class="sub">Leia no caminho e acompanhe seu tempo</p></div>
    <div class="card">
      <div class="linha" style="gap:16px">
        <div style="position:relative;width:118px;height:118px;flex:none">${anel(hoje / meta)}<div style="position:absolute;inset:0;display:grid;place-items:center;text-align:center"><div><b style="font-size:22px">${dur(hoje)}</b><div class="mini">hoje</div></div></div></div>
        <div class="pilha" style="gap:6px">
          <b>${hoje >= meta ? 'Meta do dia batida! ✨' : 'Faltam ' + dur(meta - hoje) + ' pra meta'}</b>
          <span id="meta" style="color:var(--sol);font-size:13px;cursor:pointer">Meta diária: ${dur(meta)} ›</span>
          <span class="mini">${seq ? `🔥 ${seq} ${seq === 1 ? 'dia' : 'dias'} seguidos` : 'Comece sua sequência hoje'}</span>
          <span class="mini">Semana: ${dur(sem.reduce((a, x) => a + x[1], 0))}</span>
        </div>
      </div>
      <div class="semana">${sem.map(([r, m], i) => `<div>${m ? m : ''}<i style="height:${Math.max(4, (m / max) * 72)}%;background:${i === 6 ? '#ffb547' : m >= meta ? '#ff7a45cc' : '#2c3870'}"></i><span style="color:${i === 6 ? '#fff' : ''}">${r}</span></div>`).join('')}</div>
      <button class="btn" id="iniciarLeitura">▶ ${ativo ? 'Continuar: ' + esc(ativo.titulo) : 'Iniciar leitura'}</button>
    </div>
    <h2>Meus livros</h2>
    ${lista.length ? lista.map((l) => `<div class="livro-item" data-id="${l.id}">${capaHtml(l)}<div class="cresce pilha" style="gap:5px">
        <b style="font-size:15.5px">${esc(l.titulo)}</b>
        <span class="mini">${l.tipo === 'fisico' ? 'Livro físico' : l.tipo.toUpperCase()}${(l.tipo === 'pdf' || l.tipo === 'fisico') && l.total ? ` · pág. ${(l.pos || 0) + 1} de ${l.total}` : l.tipo !== 'fisico' && l.total ? ` · ${Math.round(((l.pos || 0) / Math.max(1, l.total - 1)) * 100)}%` : ''}</span>
        <div class="barra"><i style="width:${l.total ? Math.min(100, ((l.pos || 0) / Math.max(1, l.total - 1)) * 100) : 0}%"></i></div>
        <span class="mini">${l.seg ? dur(Math.floor(l.seg / 60)) + ' lidos' : 'Ainda não começou'}</span></div></div>`).join('')
      : '<div class="card" style="text-align:center"><div style="font-size:42px">📚</div><b>Sua estante está vazia</b><span class="mini">Adicione um livro em PDF, EPUB ou TXT do seu celular, ou toque em Iniciar leitura pra cronometrar um livro de papel.</span></div>'}
    <button class="btn sec" id="addLivro">+ Adicionar livro (PDF, EPUB, TXT)</button>
    <input type="file" id="arquivo" accept=".pdf,.epub,.txt,application/pdf,application/epub+zip,text/plain" hidden>
    ${terminados.length ? `<div class="card"><h2>Estante dos terminados</h2>
      <div style="display:flex;align-items:flex-end;gap:5px;min-height:110px;padding:0 6px;border-bottom:10px solid #b07a45;border-radius:3px;overflow-x:auto">
      ${terminados.map((l) => { const [a] = corDe(l.titulo); const h = 80 + ([...l.titulo].length * 7) % 30; return `<div title="${esc(l.titulo)}" style="flex:none;width:24px;height:${h}px;background:${a};border-radius:3px;writing-mode:vertical-rl;transform:rotate(180deg);font:700 9px Georgia,serif;color:#1b1840;padding:6px 0;overflow:hidden;white-space:nowrap">${esc(l.titulo.slice(0, 20))}</div>`; }).join('')}
      </div><span class="mini">${terminados.length} ${terminados.length === 1 ? 'livro terminado' : 'livros terminados'}</span></div>` : ''}
    <p class="mini" style="text-align:center">Segure o dedo num livro pra marcar como terminado ou remover.</p>
  </div>`;
  $('#meta').onclick = () => { const o = [10, 15, 20, 30, 45, 60, 90]; db.set('meta', o[(o.indexOf(meta) + 1) % o.length]); ABAS.leitura(); };
  $('#iniciarLeitura').onclick = () => (ativo ? abrirLivro(ativo.id) : dialogoIniciar());
  $('#addLivro').onclick = () => { if (!podeAdicionar()) return pedirPlus(`Sem o Plus, a estante guarda até ${LIMITE_ESTANTE} livros em andamento`); $('#arquivo').click(); };
  $('#arquivo').onchange = (e) => { const f = e.target.files[0]; if (f) adicionarArquivo(f); };
  t.querySelectorAll('.livro-item').forEach((el) => {
    let tempo = 0, longo = false;
    el.addEventListener('pointerdown', () => { longo = false; tempo = setTimeout(() => { longo = true; menuLivro(el.dataset.id); }, 550); });
    ['pointerup', 'pointerleave', 'pointercancel'].forEach((ev) => el.addEventListener(ev, () => clearTimeout(tempo)));
    el.addEventListener('click', () => { if (!longo) abrirLivro(el.dataset.id); });
    el.addEventListener('contextmenu', (e) => e.preventDefault());
  });
};

function menuLivro(id) {
  const l = livro(id); if (!l) return;
  const m = modal(`<h2>${esc(l.titulo)}</h2><button class="btn" id="mt">Terminei! 🎉</button><button class="btn verm" id="mr">Remover</button><button class="btn sec" id="mc">Cancelar</button>`);
  $('#mt', m).onclick = () => { atualizarLivro(id, { terminado: Date.now() }); plinn(); toast('Livro na estante! 🎉'); m.remove(); ABAS.leitura(); };
  $('#mr', m).onclick = async () => { salvarLivros(livros().filter((x) => x.id !== id)); try { await idb.del(id); await idb.del('txt_' + id); } catch (e) {} m.remove(); ABAS.leitura(); };
  $('#mc', m).onclick = () => m.remove();
}

function dialogoIniciar() {
  const fisicos = livros().filter((l) => l.tipo === 'fisico' && !l.terminado);
  const m = modal(`<h2>O que você vai ler?</h2>
    <p class="mini" style="margin:0">Pra livro de papel, o app só conta o tempo. Pra PDF ou EPUB, toque no livro na lista.</p>
    ${fisicos.slice(0, 4).map((l) => `<button class="btn sec" data-id="${l.id}">${esc(l.titulo)}</button>`).join('')}
    <input type="text" id="tit" placeholder="Nome do livro (opcional)" maxlength="60">
    <div class="linha"><button class="btn sec cresce" id="cancel">Cancelar</button><button class="btn cresce" id="comecar">Começar</button></div>`);
  m.querySelectorAll('[data-id]').forEach((b) => b.onclick = () => { m.remove(); abrirLivro(b.dataset.id); });
  $('#cancel', m).onclick = () => m.remove();
  $('#comecar', m).onclick = () => {
    const nome = $('#tit', m).value.trim() || 'Livro físico';
    let l = livros().find((x) => x.tipo === 'fisico' && x.titulo.toLowerCase() === nome.toLowerCase());
    if (!l) {
      if (!podeAdicionar()) { m.remove(); return pedirPlus(`Sem o Plus, a estante guarda até ${LIMITE_ESTANTE} livros em andamento`); }
      l = { id: Math.random().toString(36).slice(2, 12), titulo: nome, tipo: 'fisico', pos: 0, total: 0, seg: 0, add: Date.now() };
      salvarLivros([l, ...livros()]);
    }
    m.remove(); abrirLivro(l.id);
  };
}

async function textoEpub(buf) {
  await carregarScript('https://cdnjs.cloudflare.com/ajax/libs/jszip/3.10.1/jszip.min.js');
  const z = await JSZip.loadAsync(buf);
  const cont = await z.file('META-INF/container.xml').async('string');
  const opfPath = /full-path="([^"]+)"/.exec(cont)[1];
  const opf = await z.file(opfPath).async('string');
  const base = opfPath.includes('/') ? opfPath.slice(0, opfPath.lastIndexOf('/') + 1) : '';
  const doc = new DOMParser().parseFromString(opf, 'application/xml');
  const titulo = doc.getElementsByTagName('dc:title')[0]?.textContent?.trim();
  const man = {}; [...doc.getElementsByTagName('item')].forEach((i) => { man[i.getAttribute('id')] = i.getAttribute('href'); });
  const pars = [];
  for (const ir of doc.getElementsByTagName('itemref')) {
    const href = man[ir.getAttribute('idref')]; if (!href) continue;
    const f = z.file(decodeURIComponent(base + href.split('#')[0])); if (!f) continue;
    const html = new DOMParser().parseFromString(await f.async('string'), 'text/html');
    html.querySelectorAll('script,style').forEach((e) => e.remove());
    const blocos = html.body ? html.body.querySelectorAll('p,h1,h2,h3,h4,li,blockquote') : [];
    if (blocos.length) blocos.forEach((b) => { const s = b.textContent.trim(); if (s) pars.push(s); });
    else (html.body?.textContent || '').split(/\n\s*\n/).map((s) => s.trim()).filter(Boolean).forEach((s) => pars.push(s));
  }
  return { titulo, pars };
}

async function adicionarArquivo(f) {
  toast('Adicionando livro…');
  const ext = f.name.split('.').pop().toLowerCase();
  const tipo = ext === 'pdf' ? 'pdf' : ext === 'epub' ? 'epub' : 'txt';
  const id = Math.random().toString(36).slice(2, 12);
  const l = { id, titulo: f.name.replace(/\.[^.]+$/, '').replace(/_/g, ' '), tipo, pos: 0, total: 0, seg: 0, add: Date.now() };
  try {
    if (tipo === 'pdf') {
      await idb.put(id, f);
      const lib = await pdfjs(); const doc = await lib.getDocument({ data: await f.arrayBuffer() }).promise;
      l.total = doc.numPages;
      const pg = await doc.getPage(1); const vp = pg.getViewport({ scale: 1 }); const esc2 = 160 / vp.width;
      const cv = document.createElement('canvas'); const v2 = pg.getViewport({ scale: esc2 }); cv.width = v2.width; cv.height = v2.height;
      await pg.render({ canvasContext: cv.getContext('2d'), viewport: v2 }).promise; l.capa = cv.toDataURL('image/jpeg', 0.6);
    } else {
      let pars;
      if (tipo === 'epub') { const r = await textoEpub(await f.arrayBuffer()); pars = r.pars; if (r.titulo) l.titulo = r.titulo; }
      else { const s = (await f.text()).replace(/\r\n/g, '\n'); pars = s.split(/\n\s*\n/).map((x) => x.trim()).filter(Boolean); if (pars.length < 3) pars = s.split('\n').map((x) => x.trim()).filter(Boolean); }
      if (!pars.length) throw new Error('vazio');
      await idb.put('txt_' + id, pars); l.total = pars.length;
    }
    salvarLivros([l, ...livros()]); toast('Livro adicionado!'); ABAS.leitura();
  } catch (e) { toast('Não consegui abrir esse arquivo. Use PDF, EPUB ou TXT.'); }
}

// ---------- animações do livro ----------
function livro3d(titulo, aberto) {
  return `<div class="livro3d ${aberto ? 'aberto' : ''}" id="l3d"><div class="pag"></div><div class="tampa"><div class="fr">${esc(titulo.slice(0, 60))}</div><div class="ve"></div></div><div class="fita" id="fita"></div></div>`;
}
const espera = (ms) => new Promise((r) => setTimeout(r, ms));
async function animAbrir(titulo) {
  const a = document.createElement('div'); a.className = 'anim'; a.innerHTML = livro3d(titulo, false); document.body.appendChild(a);
  const l = $('#l3d', a);
  await espera(120); l.classList.add('aberto'); l.style.transition = 'transform .9s cubic-bezier(.4,0,.2,1)'; l.style.transform = 'translateX(75px)';
  await espera(950); l.style.transition = 'transform .8s cubic-bezier(.55,0,.75,.2)'; l.style.transform = 'translateX(40px) scale(9)';
  await espera(380); a.style.opacity = '0';
  await espera(460); a.remove();
}
async function animFechar(titulo, s) {
  const a = document.createElement('div'); a.className = 'anim';
  a.innerHTML = `<div id="atxt" style="position:absolute;top:18%;width:100%;text-align:center"><b style="font-size:20px" id="asal">Salvando progresso…</b><div id="amin" style="color:var(--sol);opacity:0;transition:opacity .3s;margin-top:6px">${s >= 60 ? '+' + dur(Math.floor(s / 60)) + ' de leitura' : s >= 10 ? '+' + s + ' s de leitura' : 'Página marcada'}</div></div>
    <div class="estante" id="est">${['#7c8cff', '#5ee6a8', '#e9e6ff', 'gap', '#7c8cff', '#ffb547', '#b57cff'].map((c, i) => c === 'gap' ? '<i style="width:20px;height:1px"></i>' : `<i style="background:${c};height:${[56, 70, 62, 0, 74, 58, 66][i]}px"></i>`).join('')}</div>
    ${livro3d(titulo, true)}`;
  document.body.appendChild(a);
  const l = $('#l3d', a); l.style.transform = 'translateX(75px)';
  await espera(60); $('#est', a).style.opacity = '1';
  l.style.transition = 'transform .85s cubic-bezier(.4,0,.2,1)'; l.classList.remove('aberto'); l.style.transform = 'translateX(0)';
  await espera(900); $('#fita', a).style.height = '46px';
  await espera(520);
  const alvoX = -14, alvoY = innerHeight * 0.12 + 84 - (212 * 0.36) / 2;
  l.style.transition = 'transform 1s cubic-bezier(.4,0,.2,1)'; l.style.transform = `translate(${alvoX}px, ${alvoY}px) scale(${20 / 150}, 0.36)`;
  await espera(1000); if (s >= 10) plinn();
  $('#asal', a).textContent = 'Progresso salvo'; $('#amin', a).style.opacity = '1';
  await espera(1300); a.style.opacity = '0'; await espera(460); a.remove();
}

// ---------- abrir livro ----------
async function abrirLivro(id) {
  const l = livro(id); if (!l) return;
  const novo = !Foco.get() || Foco.get().livro !== id;
  Foco.iniciar(id);
  if (novo) animAbrir(l.titulo);
  if (l.tipo === 'fisico') telaFoco(l); else await telaLeitor(l);
}

function telaFoco(l) {
  const s = abrirSobre(`<div class="cabec"><button class="voltar" id="volta" aria-label="Voltar">‹</button><span class="cresce"></span><span class="mini">Livro físico</span></div>
    <div style="display:flex;flex-direction:column;align-items:center;text-align:center;gap:6px;min-height:calc(100vh - 140px);justify-content:center">
      <div style="font-size:30px">📖</div><h2 style="font-size:20px">${esc(l.titulo)}</h2>
      <div id="fRel" class="relogio" style="font-size:54px;margin-top:30px">00:00:00</div>
      <div id="fEst" class="mini" style="letter-spacing:1px">lendo</div>
      <button class="chip" id="fAmb" style="margin-top:4px">♫</button>
      <div id="fPausa" style="margin-top:16px;color:var(--pausa)"></div>
      <div class="mini" id="fMeta" style="margin-top:auto"></div>
      <div class="linha" style="gap:18px;margin:16px 0 8px">
        <button id="fPlay" style="width:76px;height:76px;border-radius:50%;border:1.5px solid #ffffff80;background:#ffffff1f;color:#fff;font-size:22px;cursor:pointer">❚❚</button>
        <button class="btn" id="fFim" style="width:auto;padding:0 28px;border-radius:40px">Finalizar</button>
      </div>
      <div class="mini">Pode bloquear a tela: o tempo continua contando.</div>
    </div>`);
  const hoje = ultimos7()[6][1], meta = db.get('meta', 30);
  const tic = () => {
    const p = Foco.pausado();
    $('#fRel', s).textContent = relogio(Foco.lido()); $('#fRel', s).style.opacity = p ? 0.45 : 1;
    $('#fEst', s).textContent = p ? 'leitura pausada' : 'lendo';
    const tp = p ? Foco.pausaAtual() : Foco.pausa();
    $('#fPausa', s).innerHTML = tp > 0 ? `<div class="relogio" style="font-size:32px;opacity:${p ? 1 : 0.55}">${relogio(tp)}</div><div style="font-size:13px">${p ? 'em pausa' : 'pausas no total'}</div>` : '';
    $('#fPlay', s).textContent = p ? '▶' : '❚❚'; $('#fPlay', s).style.background = p ? '#ffb547' : '#ffffff1f'; $('#fPlay', s).style.color = p ? '#0b1026' : '#fff';
    const mh = hoje + Math.floor(Foco.lido() / 60000); $('#fMeta', s).textContent = mh >= meta ? 'Meta de hoje batida ✨' : `Hoje: ${dur(mh)} de ${dur(meta)}`;
    $('#fAmb', s).textContent = ambienteAtual ? '♫ ' + AMBIENTES.find((x) => x[0] === ambienteAtual)[1].slice(2) : '♫ Som pra ler';
  };
  tic(); const iv = setInterval(tic, 250); limpezas.push(() => clearInterval(iv), pararAmbiente);
  $('#volta', s).onclick = fecharSobre;
  $('#fPlay', s).onclick = () => { Foco.pausado() ? Foco.continuar() : Foco.pausar(); tic(); };
  $('#fAmb', s).onclick = () => escolherAmbiente(tic);
  $('#fFim', s).onclick = () => {
    const m = modal(`<h2>Finalizar leitura</h2><p class="mini" style="margin:0">Você leu ${relogio(Foco.lido())}. Quer marcar a página onde parou?</p>
      <input type="number" id="pg" placeholder="Página (opcional)" inputmode="numeric">
      ${l.total ? '' : '<input type="number" id="tot" placeholder="Total de páginas (opcional)" inputmode="numeric">'}
      ${troca('term', 'Terminei o livro! 🎉', 'Ele vai pra sua estante', false)}
      <div class="linha"><button class="btn sec cresce" id="cont">Continuar lendo</button><button class="btn cresce" id="salv">Salvar</button></div>`);
    let terminou = false; $('#term', m).onclick = () => { terminou = !terminou; $('#term', m).classList.toggle('on', terminou); };
    $('#cont', m).onclick = () => m.remove();
    $('#salv', m).onclick = async () => {
      const pg = parseInt($('#pg', m).value) || 0, tot = parseInt(($('#tot', m) || {}).value) || 0;
      m.remove(); pararAmbiente();
      const seg = Foco.finalizar();
      if (tot) atualizarLivro(l.id, { total: tot });
      const pos = pg ? pg - 1 : (livro(l.id).pos || 0);
      if (seg >= 10) registrarSessao(l.id, seg, pos); else atualizarLivro(l.id, { pos });
      if (terminou) atualizarLivro(l.id, { terminado: Date.now() });
      await animFechar(l.titulo, seg); fecharSobre();
    };
  };
}

async function telaLeitor(l) {
  const s = abrirSobre(`<div class="leitor-topo">
      <button class="voltar" id="volta" aria-label="Voltar">‹</button>
      <div class="cresce"><div style="font-size:14px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(l.titulo)}</div><div class="mini" id="lEst">Lendo…</div></div>
      <button id="lRel" style="background:none;border:0;color:#fff;text-align:right;cursor:pointer"><div class="relogio" id="lTempo" style="font-size:17px">00:00:00</div><div class="relogio" id="lPausa" style="font-size:13px;color:var(--pausa)"></div></button>
      <button class="btn peq" id="lFim">Finalizar</button>
    </div>
    <div id="lConteudo"><p class="mini" style="text-align:center;margin-top:40px">Abrindo o livro…</p></div>
    <div class="linha" style="position:sticky;bottom:calc(-20px - env(safe-area-inset-bottom));background:var(--noite);margin:0 -18px;padding:8px 14px calc(8px + env(safe-area-inset-bottom))">
      <span class="mini cresce" id="lPag"></span><button class="chip" id="lAmb">♫</button></div>`);
  let porSair = false;
  const tic = () => {
    const p = Foco.pausado();
    $('#lTempo', s).textContent = (p ? '▶ ' : '❚❚ ') + relogio(Foco.lido()); $('#lTempo', s).style.opacity = p ? 0.5 : 1;
    $('#lPausa', s).textContent = p ? relogio(Foco.pausaAtual()) : '';
    $('#lEst', s).textContent = p ? (porSair ? 'Pausado: você saiu do app' : 'Pausado') : 'Lendo…'; $('#lEst', s).style.color = p ? 'var(--pausa)' : '';
    $('#lAmb', s).textContent = ambienteAtual ? '♫ ' + AMBIENTES.find((x) => x[0] === ambienteAtual)[1].slice(2) : '♫';
  };
  const iv = setInterval(tic, 250); tic();
  const vis = () => { if (document.visibilityState === 'hidden' && !Foco.pausado()) { Foco.pausar(); porSair = true; } };
  document.addEventListener('visibilitychange', vis);
  let lock = null; try { lock = await navigator.wakeLock?.request('screen'); } catch (e) {}
  limpezas.push(() => clearInterval(iv), () => document.removeEventListener('visibilitychange', vis), () => { try { lock && lock.release(); } catch (e) {} }, pararAmbiente);
  $('#lRel', s).onclick = () => { Foco.pausado() ? (Foco.continuar(), porSair = false) : Foco.pausar(); tic(); };
  $('#lAmb', s).onclick = () => escolherAmbiente(tic);

  let posAtual = l.pos || 0;
  const finalizar = async () => {
    const seg = Foco.finalizar(); pararAmbiente();
    if (seg >= 10) registrarSessao(l.id, seg, posAtual); else atualizarLivro(l.id, { pos: posAtual });
    if (l.total > 3 && posAtual >= l.total - 2) atualizarLivro(l.id, { terminado: Date.now() });
    await animFechar(l.titulo, seg); fecharSobre();
  };
  $('#lFim', s).onclick = finalizar;
  $('#volta', s).onclick = () => {
    atualizarLivro(l.id, { pos: posAtual });
    if (Foco.lido() < 30000) { Foco.finalizar(); return fecharSobre(); }
    const m = modal(`<h2>Finalizar a leitura?</h2><p class="mini" style="margin:0">Você leu ${relogio(Foco.lido())}. Dá pra salvar agora ou continuar depois de onde parou.</p>
      <button class="btn" id="fs">Finalizar e salvar</button><button class="btn sec" id="cd">Continuar depois</button>`);
    $('#fs', m).onclick = () => { m.remove(); finalizar(); };
    $('#cd', m).onclick = () => { m.remove(); Foco.pausar(); fecharSobre(); };
  };

  const area = $('#lConteudo', s);
  const marcarPos = (i) => { if (i !== posAtual) { posAtual = i; atualizarLivro(l.id, { pos: i }); } $('#lPag', s).textContent = l.tipo === 'pdf' ? `Página ${i + 1} de ${l.total}` : `${Math.round(((i + 1) / Math.max(1, l.total)) * 100)}%`; };
  try {
    if (l.tipo === 'pdf') {
      const f = await idb.get(l.id); const lib = await pdfjs();
      const doc = await lib.getDocument({ data: await f.arrayBuffer() }).promise;
      const p1 = await doc.getPage(1); const vp = p1.getViewport({ scale: 1 }); const prop = vp.height / vp.width;
      const largura = area.clientWidth || innerWidth - 36;
      area.innerHTML = Array.from({ length: doc.numPages }, (_, i) => `<canvas class="pagina-pdf" data-i="${i}" style="height:${largura * prop}px"></canvas>`).join('');
      const feitos = new Set();
      const obs = new IntersectionObserver((ents) => ents.forEach(async (e) => {
        if (!e.isIntersecting) return; const cv = e.target, i = +cv.dataset.i; if (feitos.has(i)) return; feitos.add(i);
        const pg = await doc.getPage(i + 1); const dpr = Math.min(2, devicePixelRatio || 1); const v = pg.getViewport({ scale: (largura * dpr) / pg.getViewport({ scale: 1 }).width });
        cv.width = v.width; cv.height = v.height; cv.style.height = 'auto';
        await pg.render({ canvasContext: cv.getContext('2d'), viewport: v }).promise;
      }), { root: s, rootMargin: '1200px 0px' });
      area.querySelectorAll('canvas').forEach((c) => obs.observe(c));
      limpezas.push(() => obs.disconnect());
      const pags = [...area.querySelectorAll('canvas')];
      requestAnimationFrame(() => { const alvo = pags[Math.min(posAtual, pags.length - 1)]; if (alvo) s.scrollTop = alvo.offsetTop - 70; marcarPos(posAtual); });
      s.onscroll = () => { const y = s.scrollTop + 120; let i = 0; while (i < pags.length - 1 && pags[i + 1].offsetTop < y) i++; marcarPos(i); };
    } else {
      const pars = await idb.get('txt_' + l.id);
      area.innerHTML = `<div class="texto-livro">${pars.map((p) => `<p>${esc(p)}</p>`).join('')}</div>`;
      const ps = [...area.querySelectorAll('p')];
      requestAnimationFrame(() => { const alvo = ps[Math.min(posAtual, ps.length - 1)]; if (alvo) s.scrollTop = alvo.offsetTop - 70; marcarPos(posAtual); });
      let lo = 0; s.onscroll = () => { const y = s.scrollTop + 90; let a = 0, b = ps.length - 1; while (a < b) { const m = (a + b + 1) >> 1; if (ps[m].offsetTop <= y) a = m; else b = m - 1; } if (a !== lo) { lo = a; marcarPos(a); } };
    }
    limpezas.push(() => { s.onscroll = null; });
  } catch (e) {
    area.innerHTML = '<p class="mini" style="text-align:center;margin-top:40px">Não consegui abrir esse livro aqui. Remova da estante e adicione de novo.</p>';
  }
}
