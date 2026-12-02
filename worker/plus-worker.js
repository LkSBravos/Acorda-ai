// Acorda Aí Plus — Cloudflare Worker
// Cria a cobrança Pix no Mercado Pago, confere o pagamento e devolve o código do Plus assinado.
//
// Variáveis secretas (Settings → Variables and Secrets do Worker):
//   MP_ACCESS_TOKEN   → Access Token de produção do Mercado Pago (o mesmo do outro jogo serve)
//   PLUS_PRIVATE_JWK  → chave privada do Plus (conteúdo do arquivo que o Claude mandou)
//
// "Indique e ganhe" precisa de um KV ligado ao Worker com o nome INDIC
// (Bindings → Add → KV namespace). Sem ele, o resto continua funcionando.

// Plano B: se o painel não deixar criar os Secrets, cole os valores aqui entre as aspas.
// (O código do Worker no Cloudflare é privado da sua conta, mas NÃO publique esta versão preenchida em lugar nenhum.)
const TOKEN_MP_AQUI = '';
const CHAVE_PLUS_AQUI = '';

const PRECO = 14.49;
const DESCRICAO = 'Acorda Aí Plus (vitalício)';

const POR_PREMIO = 3;
const DIAS_PREMIO = 7;
const DIA = 86400000;

const CORS = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
  'Access-Control-Allow-Headers': 'Content-Type',
};

const json = (dados, status = 200) =>
  new Response(JSON.stringify(dados), { status, headers: { 'Content-Type': 'application/json', ...CORS } });

const b64u = (buf) =>
  btoa(String.fromCharCode(...new Uint8Array(buf))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');

async function assinar(env, nome, id) {
  const jwk = JSON.parse(env.PLUS_PRIVATE_JWK || CHAVE_PLUS_AQUI);
  const chave = await crypto.subtle.importKey('jwk', jwk, { name: 'ECDSA', namedCurve: 'P-256' }, false, ['sign']);
  const dados = new TextEncoder().encode(JSON.stringify({ n: nome, i: String(id), t: Date.now() }));
  const sig = await crypto.subtle.sign({ name: 'ECDSA', hash: 'SHA-256' }, chave, dados);
  return 'ACORDA-' + b64u(dados) + '.' + b64u(sig);
}

async function assinarConvite(env, r, ate) {
  const jwk = JSON.parse(env.PLUS_PRIVATE_JWK || CHAVE_PLUS_AQUI);
  const chave = await crypto.subtle.importKey('jwk', jwk, { name: 'ECDSA', namedCurve: 'P-256' }, false, ['sign']);
  const dados = new TextEncoder().encode(JSON.stringify({ n: 'Convite', tipo: 'convite', r, ate }));
  const sig = await crypto.subtle.sign({ name: 'ECDSA', hash: 'SHA-256' }, chave, dados);
  return 'CONVITE-' + b64u(dados) + '.' + b64u(sig);
}

const codigoOk = (r) => /^[A-HJ-NP-Z2-9]{6}$/.test(r || '');
const aparelhoOk = (d) => /^[A-Za-z0-9]{8,64}$/.test(d || '');

async function mp(env, caminho, opcoes = {}) {
  const r = await fetch('https://api.mercadopago.com' + caminho, {
    ...opcoes,
    headers: { Authorization: `Bearer ${env.MP_ACCESS_TOKEN || TOKEN_MP_AQUI}`, 'Content-Type': 'application/json', ...(opcoes.headers || {}) },
  });
  return r.json();
}

const pago = (p) =>
  p && p.status === 'approved' && Number(p.transaction_amount) >= PRECO - 0.01 && String(p.external_reference || '').startsWith('plus:');

const nomeDe = (p) => (p.metadata && p.metadata.nome) || (p.payer && p.payer.first_name) || 'Apoiador';

export default {
  async fetch(req, env) {
    if (req.method === 'OPTIONS') return new Response(null, { headers: CORS });
    const url = new URL(req.url);

    try {
      // 1) cria a cobrança Pix
      if (url.pathname === '/criar' && req.method === 'POST') {
        const { email, nome } = await req.json();
        const mail = String(email || '').trim().toLowerCase();
        if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(mail)) return json({ erro: 'E-mail inválido' }, 400);
        const expira = new Date(Date.now() + 30 * 60 * 1000).toISOString().replace('Z', '+00:00');
        const p = await mp(env, '/v1/payments', {
          method: 'POST',
          headers: { 'X-Idempotency-Key': crypto.randomUUID() },
          body: JSON.stringify({
            transaction_amount: PRECO,
            description: DESCRICAO,
            payment_method_id: 'pix',
            date_of_expiration: expira,
            external_reference: 'plus:' + mail,
            metadata: { nome: String(nome || '').slice(0, 40) },
            payer: { email: mail, first_name: String(nome || 'Cliente').slice(0, 40) },
          }),
        });
        const td = p.point_of_interaction && p.point_of_interaction.transaction_data;
        if (!td) return json({ erro: 'Não consegui criar o Pix', detalhe: p.message || null }, 502);
        return json({ id: p.id, valor: PRECO, copiaecola: td.qr_code, qr: td.qr_code_base64 });
      }

      // 2) confere se foi pago; se sim, devolve o código
      if (url.pathname === '/status') {
        const id = url.searchParams.get('id');
        if (!id || !/^\d+$/.test(id)) return json({ erro: 'id inválido' }, 400);
        const p = await mp(env, '/v1/payments/' + id);
        if (pago(p)) return json({ status: 'approved', codigo: await assinar(env, nomeDe(p), p.id) });
        return json({ status: p.status || 'desconhecido' });
      }

      // 3) restaurar compra (ex.: depois de reinstalar o app)
      // Precisa do e-mail E do número da compra: só o e-mail não basta, senão qualquer
      // pessoa que soubesse o e-mail de um comprador pegaria o Plus (e o nome) dele.
      if (url.pathname === '/restaurar') {
        const mail = String(url.searchParams.get('email') || '').trim().toLowerCase();
        const id = String(url.searchParams.get('id') || '').replace(/\D/g, '');
        if (!mail) return json({ erro: 'Informe o e-mail' }, 400);
        if (!id) return json({ status: 'precisa_numero' }, 400);
        // freio contra quem tenta adivinhar: no máximo 10 tentativas por hora vindas da mesma internet
        if (env.INDIC) {
          const ip = req.headers.get('CF-Connecting-IP') || 'x';
          const n = Number((await env.INDIC.get('rest:' + ip)) || 0);
          if (n >= 10) return json({ status: 'limite' }, 429);
          await env.INDIC.put('rest:' + ip, String(n + 1), { expirationTtl: 3600 });
        }
        const p = await mp(env, '/v1/payments/' + id);
        if (!pago(p) || String(p.external_reference || '').toLowerCase() !== 'plus:' + mail) return json({ status: 'nao_encontrado' });
        return json({ status: 'approved', codigo: await assinar(env, nomeDe(p), p.id) });
      }

      // 4) indique e ganhe: o amigo ativa o convite (cada celular conta uma vez só)
      if (url.pathname === '/indicar' && req.method === 'POST') {
        if (!env.INDIC) return json({ ok: false, motivo: 'indisponivel' }, 503);
        const { r, d } = await req.json();
        if (!codigoOk(r) || !aparelhoOk(d)) return json({ ok: false, motivo: 'codigo' }, 400);
        if (await env.INDIC.get('d:' + d)) return json({ ok: false, motivo: 'ja' });
        // freio contra abuso: no máximo 3 ativações por dia vindas da mesma internet
        const ip = req.headers.get('CF-Connecting-IP') || 'x';
        const usos = Number((await env.INDIC.get('ip:' + ip)) || 0);
        if (usos >= 3) return json({ ok: false, motivo: 'limite' }, 429);
        await env.INDIC.put('ip:' + ip, String(usos + 1), { expirationTtl: 86400 });
        const dono = await env.INDIC.get('dono:' + r);
        if (dono === d) return json({ ok: false, motivo: 'codigo' });
        await env.INDIC.put('d:' + d, r);
        const atual = JSON.parse((await env.INDIC.get('r:' + r)) || '{"n":0,"ate":0}');
        atual.n += 1;
        if (atual.n % POR_PREMIO === 0) atual.ate = Math.max(Date.now(), atual.ate) + DIAS_PREMIO * DIA;
        await env.INDIC.put('r:' + r, JSON.stringify(atual));
        return json({ ok: true });
      }

      // 5) quem convidou consulta quantos amigos entraram e recebe o Plus de presente
      if (url.pathname === '/indicacoes') {
        if (!env.INDIC) return json({ erro: 'indisponivel' }, 503);
        const r = url.searchParams.get('r'); const d = url.searchParams.get('d');
        if (!codigoOk(r)) return json({ erro: 'codigo' }, 400);
        if (aparelhoOk(d) && !(await env.INDIC.get('dono:' + r))) await env.INDIC.put('dono:' + r, d);
        const atual = JSON.parse((await env.INDIC.get('r:' + r)) || '{"n":0,"ate":0}');
        const codigo = atual.ate > Date.now() ? await assinarConvite(env, r, atual.ate) : '';
        return json({ n: atual.n, ate: atual.ate, codigo });
      }

      return json({ ok: true, app: 'Acorda Aí Plus' });
    } catch (e) {
      return json({ erro: 'Falha no servidor' }, 500);
    }
  },
};
