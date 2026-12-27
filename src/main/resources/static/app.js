'use strict';

const $ = (s) => document.querySelector(s);
const tela = $('#tela');
const modal = $('#modal');
const dinheiro = (v) => Number(v).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
const dataHora = (v) => new Date(v).toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' });
const STATUS = { PENDENTE: 'Pendente', PAGO: 'Pago', ENVIADO: 'Enviado', ENTREGUE: 'Entregue', CANCELADO: 'Cancelado' };
const ACAO = { PENDENTE: 'Pagar', PAGO: 'Enviar', ENVIADO: 'Entregar' };
const FRETE = { ECONOMICO: 'Econômico', EXPRESSO: 'Expresso', RETIRADA_LOJA: 'Retirada na loja' };

/* Todo texto vindo do servidor entra como nó de texto, nunca como HTML (evita XSS). */
function h(tag, attrs = {}, ...filhos) {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs)) {
    if (k.startsWith('on')) el.addEventListener(k.slice(2), v);
    else if (v !== false && v != null) el.setAttribute(k, v === true ? '' : v);
  }
  el.append(...filhos.flat(Infinity).filter((f) => f != null && f !== false));
  return el;
}

/* O token fica em sessionStorage: some quando a aba é fechada. */
let sessao = null;
try { sessao = JSON.parse(sessionStorage.getItem('sessao')); } catch { /* armazenamento bloqueado */ }
const ehAdmin = () => sessao?.papel === 'ADMIN';

function guardarSessao(nova) {
  sessao = nova;
  try {
    if (nova) sessionStorage.setItem('sessao', JSON.stringify(nova));
    else sessionStorage.removeItem('sessao');
  } catch { /* armazenamento bloqueado */ }
}

function chamar(caminho, metodo = 'GET', corpo) {
  const headers = {};
  if (corpo) headers['Content-Type'] = 'application/json';
  if (sessao) headers.Authorization = 'Bearer ' + sessao.token;
  return fetch('/api' + caminho, { method: metodo, headers, body: corpo ? JSON.stringify(corpo) : undefined });
}

async function api(caminho, metodo, corpo) {
  const r = await chamar(caminho, metodo, corpo);
  if (r.status === 401 && sessao) {
    sair();
    throw new Error('Sua sessão expirou. Entre novamente.');
  }
  const dados = await r.json().catch(() => null);
  if (!r.ok) throw new Error(dados?.detail || (r.status === 403 ? 'Seu perfil não permite essa ação' : `Erro ${r.status}`));
  return dados;
}

function sair() {
  guardarSessao(null);
  carrinho.clear();
  falas.splice(1);
  Object.assign(rascunho, { clienteId: '', cupom: '', observacoes: '' });
  modal.close();
  desenhar();
}

function telaLogin() {
  const form = h('form', { class: 'cartao login', onsubmit: async (e) => {
    e.preventDefault();
    const dados = Object.fromEntries(new FormData(form));
    if (await tentar(async () => guardarSessao(await api('/auth/login', 'POST', dados)))) desenhar();
  } },
    h('h1', {}, 'Entrar'),
    h('p', { class: 'sub' }, 'Use seu usuário da Central de Pedidos'),
    h('label', {}, 'Usuário', h('input', { name: 'login', required: true, autocomplete: 'username' })),
    h('label', {}, 'Senha', h('input', { name: 'senha', type: 'password', required: true, autocomplete: 'current-password' })),
    h('button', {}, 'Entrar'));
  return form;
}

async function exportar() {
  const r = await chamar('/relatorios/pedidos.csv');
  if (!r.ok) throw new Error('Não foi possível exportar');
  const url = URL.createObjectURL(await r.blob());
  h('a', { href: url, download: 'pedidos.csv' }).click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

let relogio;
function avisar(texto, erro = false) {
  const a = $('#aviso');
  a.textContent = texto;
  a.className = erro ? 'ver erro' : 'ver';
  clearTimeout(relogio);
  relogio = setTimeout(() => (a.className = ''), 3500);
}

/* Executa uma ação, mostrando o erro da API se houver. */
async function tentar(acao, sucesso) {
  try {
    await acao();
    if (sucesso) avisar(sucesso);
    return true;
  } catch (e) {
    avisar(e.message, true);
    return false;
  }
}

const topo = (titulo, sub, ...acoes) => h('header', { class: 'topo' },
  h('div', {}, h('h1', {}, titulo), h('p', { class: 'sub' }, sub)), h('div', { class: 'linha' }, acoes));
const selo = (s) => h('span', { class: 'selo ' + s }, STATUS[s]);
const cartao = (titulo, ...conteudo) => h('section', { class: 'cartao' }, titulo && h('h2', {}, titulo), conteudo);
const vazio = (texto) => h('p', { class: 'vazio' }, texto);

function tabela(colunas, linhas) {
  if (!linhas.length) return vazio('Nada por aqui ainda.');
  return h('div', { class: 'rolagem' }, h('table', {},
    h('thead', {}, h('tr', {}, colunas.map((c) => h('th', {}, c)))),
    h('tbody', {}, linhas.map((l) => h('tr', {}, l.map((v) => h('td', {}, v || v === 0 ? v : '')))))));
}

/* Formulário em modal. campos: [nome, rótulo, atributos, opções?] */
function formulario(titulo, campos, salvar) {
  const form = h('form', {
    onsubmit: async (e) => {
      e.preventDefault();
      const envio = new FormData(form);
      const dados = Object.fromEntries(envio);
      campos.filter(([, , attrs]) => attrs?.type === 'checkboxes')
        .forEach(([nome]) => (dados[nome] = envio.getAll(nome)));
      if (await tentar(() => salvar(dados), 'Salvo')) { modal.close(); desenhar(); }
    },
  },
    h('h2', {}, titulo),
    campos.map(([nome, rotulo, attrs = {}, opcoes]) => attrs.type === 'checkboxes'
      ? h('fieldset', {}, h('legend', {}, rotulo), opcoes.map((v) => h('label', { class: 'opcao' },
          h('input', { type: 'checkbox', name: nome, value: v, checked: attrs.value.includes(v) }), v)))
      : h('label', {}, rotulo,
      opcoes
        ? h('select', { name: nome }, opcoes.map(([v, t]) => h('option', { value: v, selected: v === attrs.value }, t)))
        : h('input', { name: nome, ...attrs }))),
    h('div', { class: 'linha' },
      h('button', {}, 'Salvar'),
      h('button', { type: 'button', class: 'sec', onclick: () => modal.close() }, 'Cancelar')));
  modal.replaceChildren(form);
  modal.showModal();
}

/* ---------- Telas ---------- */

async function painel() {
  const d = await api('/dashboard');
  const maior = Math.max(1, ...d.ultimosDias.map((x) => x.receita));
  const barra = (rotulo, valor, total, classe = '') => h('div', { class: 'barra ' + classe },
    h('div', {}, h('span', {}, rotulo), h('b', {}, String(valor))),
    h('i', { style: `width:${total ? (valor / total) * 100 : 0}%` }));
  const kpi = (t, v) => h('section', { class: 'cartao kpi' }, h('small', {}, t), h('strong', {}, v));
  return [
    topo('Painel', 'Visão geral das vendas', h('a', { class: 'botao', href: '#novo' }, 'Novo pedido')),
    h('div', { class: 'grade' },
      kpi('Receita confirmada', dinheiro(d.receita)), kpi('Pedidos', String(d.totalPedidos)),
      kpi('Ticket médio', dinheiro(d.ticketMedio)), kpi('Aguardando pagamento', String(d.aguardandoPagamento))),
    h('div', { class: 'grade larga' },
      cartao('Receita nos últimos 7 dias', h('div', { class: 'colunas' }, d.ultimosDias.map((x) =>
        h('div', { title: `${dinheiro(x.receita)} em ${x.pedidos} pedido(s)` },
          h('i', { style: `height:${(x.receita / maior) * 85}%` }),
          x.data.slice(8) + '/' + x.data.slice(5, 7))))),
      cartao('Pedidos por status', Object.entries(d.porStatus).map(([s, n]) => barra(STATUS[s], n, d.totalPedidos, s))),
      cartao('Mais vendidos', d.maisVendidos.length
        ? d.maisVendidos.map((m) => barra(m.nome, m.unidades, d.maisVendidos[0].unidades))
        : vazio('Sem vendas confirmadas.')),
      cartao('Estoque baixo', d.estoqueBaixo.length
        ? tabela(['Produto', 'Restam'], d.estoqueBaixo.map((p) => [p.nome, String(p.estoque)]))
        : vazio('Tudo abastecido.'))),
  ];
}

let filtro = '';
let busca = '';
let pagina = 0;

async function pedidos() {
  const area = h('div');
  const contagem = h('p', { class: 'sub' });
  let pedido = 0;
  let espera;

  async function carregar() {
    const minha = ++pedido;
    const q = new URLSearchParams({ pagina, tamanho: 10 });
    if (filtro) q.set('status', filtro);
    if (busca.trim()) q.set('busca', busca.trim());
    const r = await api('/pedidos?' + q);
    if (minha !== pedido) return;
    contagem.textContent = `${r.total} pedido(s)`;
    const ir = (n) => { pagina = n; tentar(carregar); };
    area.replaceChildren(tabela(['Pedido', 'Cliente', 'Data', 'Status', 'Total', ''], r.itens.map((p) => [
      h('b', {}, '#' + p.id), p.clienteNome, dataHora(p.dataCriacao), selo(p.status), dinheiro(p.valorTotal),
      h('button', { class: 'sec', onclick: () => tentar(() => detalhes(p.id)) }, 'Detalhes'),
    ])), h('div', { class: 'linha paginas' },
      h('button', { class: 'sec', disabled: r.pagina === 0, onclick: () => ir(r.pagina - 1) }, 'Anterior'),
      h('span', {}, `Página ${r.pagina + 1} de ${Math.max(1, r.totalPaginas)}`),
      h('button', { class: 'sec', disabled: r.pagina + 1 >= r.totalPaginas, onclick: () => ir(r.pagina + 1) }, 'Próxima')));
  }

  await carregar();
  return [
    h('header', { class: 'topo' }, h('div', {}, h('h1', {}, 'Pedidos'), contagem),
      h('div', { class: 'linha' },
        h('button', { class: 'sec', onclick: () => tentar(exportar) }, 'Exportar CSV'),
        h('a', { class: 'botao', href: '#novo' }, 'Novo pedido'))),
    cartao(null,
      h('div', { class: 'grade' },
        h('input', { placeholder: 'Buscar por cliente ou número', 'aria-label': 'Buscar', value: busca,
          oninput: (e) => {
            busca = e.target.value;
            pagina = 0;
            clearTimeout(espera);
            espera = setTimeout(() => tentar(carregar), 250);
          } }),
        h('select', { 'aria-label': 'Status', onchange: (e) => { filtro = e.target.value; pagina = 0; tentar(carregar); } },
          h('option', { value: '' }, 'Todos os status'),
          Object.entries(STATUS).map(([v, t]) => h('option', { value: v, selected: v === filtro }, t)))),
      area),
  ];
}

async function detalhes(id) {
  const [p, historico] = await Promise.all([api(`/pedidos/${id}`), api(`/pedidos/${id}/historico`)]);
  const agir = async (rota, msg) => {
    if (await tentar(() => api(`/pedidos/${id}/${rota}`, 'PUT'), msg)) {
      await desenhar();
      await tentar(() => detalhes(id));
    }
  };
  const linha = (rotulo, v, classe = '') => h('div', { class: 'total ' + classe }, h('span', {}, rotulo), h('span', {}, v));
  modal.replaceChildren(
    h('div', { class: 'linha' }, h('h2', {}, `Pedido #${p.id}`), selo(p.status)),
    h('p', { class: 'sub' }, `${p.clienteNome} · ${FRETE[p.tipoFrete]}`),
    tabela(['Item', 'Qtd', 'Subtotal'], p.itens.map((i) => [i.nomeProduto, String(i.quantidade), dinheiro(i.subtotal)])),
    linha('Subtotal', dinheiro(p.subtotal)),
    p.desconto > 0 && linha(`Desconto (${p.cupom})`, '− ' + dinheiro(p.desconto)),
    linha('Frete', dinheiro(p.valorFrete)),
    linha('Total', dinheiro(p.valorTotal), 'final'),
    p.observacoes && h('p', {}, p.observacoes),
    h('ul', { class: 'tempo' }, historico.filter((e) => !e.canal).map((e) =>
      h('li', {}, e.mensagem, h('small', {}, dataHora(e.quando))))),
    h('div', { class: 'linha' },
      ACAO[p.status] && h('button', { onclick: () => agir('proximo-estado', 'Status atualizado') }, ACAO[p.status]),
      ['PENDENTE', 'PAGO'].includes(p.status) && h('button', { class: 'perigo',
        onclick: () => confirm(`Cancelar o pedido #${p.id}?`) && agir('cancelar', 'Pedido cancelado') }, 'Cancelar pedido'),
      h('button', { class: 'sec', onclick: () => modal.close() }, 'Fechar')));
  if (!modal.open) modal.showModal();
}

const carrinho = new Map();
const rascunho = { clienteId: '', tipoFrete: 'ECONOMICO', cupom: '', observacoes: '' };

async function novo() {
  const [produtos, clientes] = await Promise.all([api('/produtos'), api('/clientes')]);
  const ativos = produtos.filter((p) => p.ativo);
  rascunho.clienteId ||= String(clientes[0]?.id ?? '');
  const resumo = h('div');
  let versao = 0;

  const corpo = () => ({
    cliente: { id: Number(rascunho.clienteId) }, tipoFrete: rascunho.tipoFrete,
    cupom: rascunho.cupom, observacoes: rascunho.observacoes,
    itens: [...carrinho].map(([produtoId, quantidade]) => ({ produtoId, quantidade })),
  });

  async function atualizar() {
    const minha = ++versao;
    const itens = [...carrinho].map(([id, q]) => {
      const p = ativos.find((x) => x.id === id);
      return h('div', { class: 'total' }, h('span', {}, p.nome),
        h('span', { class: 'linha' },
          h('button', { class: 'sec', 'aria-label': `Menos ${p.nome}`, onclick: () => mudar(id, q - 1) }, '−'),
          String(q),
          h('button', { class: 'sec', 'aria-label': `Mais ${p.nome}`, disabled: q >= p.estoque,
            onclick: () => mudar(id, q + 1) }, '+')));
    });
    if (!itens.length) return resumo.replaceChildren(vazio('Adicione produtos ao carrinho.'));
    let precos;
    try {
      const o = await api('/pedidos/simular', 'POST', corpo());
      const linha = (r, v, c = '') => h('div', { class: 'total ' + c }, h('span', {}, r), h('span', {}, v));
      precos = [linha('Subtotal', dinheiro(o.subtotal)), o.desconto > 0 && linha('Desconto', '− ' + dinheiro(o.desconto)),
        linha('Frete', dinheiro(o.valorFrete)), linha('Total', dinheiro(o.valorTotal), 'final'),
        h('p', { class: 'sub' }, o.prazo)];
    } catch (e) {
      precos = [h('p', { class: 'selo CANCELADO' }, e.message)];
    }
    // Ignora respostas antigas que chegarem fora de ordem
    if (minha !== versao) return;
    resumo.replaceChildren(...[...itens, ...precos].filter(Boolean),
      h('button', { onclick: confirmar }, 'Criar pedido'));
  }

  function mudar(id, q) {
    if (q > 0) carrinho.set(id, q); else carrinho.delete(id);
    atualizar();
  }

  async function confirmar(e) {
    e.target.disabled = true;
    const ok = await tentar(async () => {
      await api('/pedidos', 'POST', corpo());
      carrinho.clear();
      Object.assign(rascunho, { cupom: '', observacoes: '' });
    }, 'Pedido criado');
    if (ok) location.hash = '#pedidos'; else e.target.disabled = false;
  }

  const campo = (chave) => ({ value: rascunho[chave], onchange: (e) => { rascunho[chave] = e.target.value; atualizar(); } });
  const escolha = (chave, opcoes) => {
    const s = h('select', campo(chave), opcoes.map(([v, t]) => h('option', { value: v }, t)));
    s.value = rascunho[chave];
    return s;
  };
  atualizar();
  return [
    topo('Novo pedido', 'O preço é calculado pelo servidor enquanto você monta o carrinho'),
    h('div', { class: 'grade larga' },
      cartao('Produtos', h('div', { class: 'produtos' }, ativos.map((p) => h('div', { class: 'cartao produto' },
        h('b', {}, p.nome), h('small', {}, `${p.categoria} · ${p.estoque} em estoque`),
        h('div', { class: 'total' }, h('span', {}, dinheiro(p.preco)),
          h('button', { disabled: p.estoque < 1, 'aria-label': `Adicionar ${p.nome}`,
            onclick: () => mudar(p.id, Math.min((carrinho.get(p.id) || 0) + 1, p.estoque)) }, '+'))))) ),
      cartao('Resumo',
        h('label', {}, 'Cliente', escolha('clienteId',
          clientes.map((c) => [String(c.id), `${c.nome} (${dinheiro(c.credito)})`]))),
        h('label', {}, 'Frete', escolha('tipoFrete', Object.entries(FRETE))),
        h('label', {}, 'Cupom', h('input', { placeholder: 'Ex.: BEMVINDO10', ...campo('cupom') })),
        h('label', {}, 'Observações', h('input', { maxlength: 500, ...campo('observacoes') })),
        resumo)),
  ];
}

async function produtos() {
  const lista = await api('/produtos');
  const editar = (p) => formulario(p ? 'Editar produto' : 'Novo produto', [
    ['nome', 'Nome', { required: true, maxlength: 120, value: p?.nome }],
    ['categoria', 'Categoria', { value: p?.categoria }],
    ['preco', 'Preço (R$)', { type: 'number', step: '0.01', min: '0.01', required: true, value: p?.preco }],
    ['estoque', 'Estoque', { type: 'number', min: '0', required: true, value: p?.estoque }],
    ['ativo', 'Situação', { value: String(p?.ativo ?? true) }, [['true', 'Ativo'], ['false', 'Inativo']]],
  ], (d) => api(p ? `/produtos/${p.id}` : '/produtos', p ? 'PUT' : 'POST',
    { ...d, preco: Number(d.preco), estoque: Number(d.estoque), ativo: d.ativo === 'true', versao: p?.versao }));
  const repor = (p) => formulario(`Repor ${p.nome}`,
    [['quantidade', 'Quantidade', { type: 'number', min: '1', required: true }]],
    (d) => api(`/produtos/${p.id}/repor`, 'POST', { quantidade: Number(d.quantidade) }));
  return [
    topo('Produtos', 'Catálogo e estoque', ehAdmin() && h('button', { onclick: () => editar() }, 'Novo produto')),
    cartao(null, tabela(['Produto', 'Categoria', 'Preço', 'Estoque', 'Situação', ''], lista.map((p) => [
      p.nome, p.categoria, dinheiro(p.preco), String(p.estoque), p.ativo ? 'Ativo' : 'Inativo',
      ehAdmin() && h('div', { class: 'linha' },
        h('button', { class: 'sec', onclick: () => editar(p) }, 'Editar'),
        h('button', { class: 'sec', onclick: () => repor(p) }, 'Repor')),
    ]))),
  ];
}

async function clientes() {
  const lista = await api('/clientes');
  const editar = (c) => formulario(c ? 'Editar cliente' : 'Novo cliente', [
    ['nome', 'Nome', { required: true, maxlength: 120, value: c?.nome }],
    ['email', 'E-mail', { type: 'email', required: true, value: c?.email }],
    ['telefone', 'Telefone', { value: c?.telefone }],
    ...(c ? [] : [['credito', 'Crédito inicial (R$)', { type: 'number', step: '0.01', min: '0', value: '0' }]]),
    ['canais', 'Notificar por', { type: 'checkboxes', value: c?.preferenciasNotificacao ?? ['EMAIL'] },
      ['EMAIL', 'SMS', 'PUSH']],
  ], ({ canais, credito, ...d }) => api(c ? `/clientes/${c.id}` : '/clientes', c ? 'PUT' : 'POST',
    { ...d, credito: Number(credito || 0), preferenciasNotificacao: canais }));
  const recarregar = (c) => formulario(`Recarga para ${c.nome}`,
    [['valor', 'Valor (R$)', { type: 'number', step: '0.01', min: '0.01', required: true }]],
    (d) => api(`/clientes/${c.id}/credito`, 'POST', { valor: Number(d.valor) }));
  return [
    topo('Clientes', 'Cadastro e crédito', ehAdmin() && h('button', { onclick: () => editar() }, 'Novo cliente')),
    cartao(null, tabela(['Nome', 'E-mail', 'Crédito', 'Notificações', ''], lista.map((c) => [
      c.nome, c.email, dinheiro(c.credito), c.preferenciasNotificacao.join(', ') || '—',
      ehAdmin() && h('div', { class: 'linha' },
        h('button', { class: 'sec', onclick: () => editar(c) }, 'Editar'),
        h('button', { class: 'sec', onclick: () => recarregar(c) }, 'Recarregar')),
    ]))),
  ];
}

async function cupons() {
  const lista = await api('/cupons');
  const tipos = { PERCENTUAL: 'Percentual', VALOR_FIXO: 'Valor fixo', FRETE_GRATIS: 'Frete grátis' };
  const criar = () => formulario('Novo cupom', [
    ['codigo', 'Código', { required: true, pattern: '[A-Za-z0-9]{3,20}' }],
    ['tipo', 'Tipo', {}, Object.entries(tipos)],
    ['valor', 'Valor (% ou R$; ignorado em frete grátis)', { type: 'number', step: '0.01', min: '0' }],
  ], (d) => api('/cupons', 'POST', { ...d, valor: Number(d.valor || 0) }));
  return [
    topo('Cupons', 'Descontos aplicados no carrinho', ehAdmin() && h('button', { onclick: criar }, 'Novo cupom')),
    cartao(null, tabela(['Código', 'Tipo', 'Desconto'], lista.map((c) => [h('b', {}, c.codigo), tipos[c.tipo],
      c.tipo === 'PERCENTUAL' ? `${c.valor}%` : c.tipo === 'VALOR_FIXO' ? dinheiro(c.valor) : 'Frete zerado']))),
  ];
}

async function notificacoes() {
  const lista = await api('/notificacoes');
  return [
    topo('Notificações', 'Envios simulados: nada sai de verdade'),
    cartao(null, tabela(['Quando', 'Canal', 'Destino', 'Pedido', 'Mensagem'], lista.map((n) =>
      [dataHora(n.quando), n.canal, n.destino || '—', '#' + n.pedidoId, n.mensagem]))),
  ];
}

const falas = [{ eu: false, texto: 'Olá! Pergunte sobre pedidos, saldo ou estoque.' }];
let clienteConversa = '';

async function assistente() {
  const clientes = await api('/clientes');
  const conversa = h('div', { class: 'conversa' });
  const pintar = () => {
    conversa.replaceChildren(...falas.map((f) => h('div', { class: f.eu ? 'fala eu' : 'fala' }, f.texto)));
    conversa.scrollTop = conversa.scrollHeight;
  };
  const entrada = h('input', { placeholder: 'Ex.: status do pedido 2', 'aria-label': 'Mensagem', maxlength: 300 });
  async function enviar(texto) {
    if (!texto.trim()) return;
    falas.push({ eu: true, texto });
    entrada.value = '';
    const espera = { eu: false, texto: 'Pensando…' };
    falas.push(espera);
    pintar();
    try {
      const r = await api('/assistente', 'POST', { texto, clienteId: Number(clienteConversa) || null });
      espera.texto = r.mensagem;
    } catch (e) {
      espera.texto = e.message;
    }
    pintar();
  }
  const Voz = window.SpeechRecognition || window.webkitSpeechRecognition;
  const microfone = Voz && h('button', { type: 'button', class: 'sec', onclick: () => {
    const r = new Voz();
    r.lang = 'pt-BR';
    r.onresult = (e) => enviar(e.results[0][0].transcript);
    r.onerror = () => avisar('Não consegui ouvir. Verifique o microfone.', true);
    r.start();
    avisar('Ouvindo…');
  } }, 'Falar');
  const seletor = h('select', { onchange: (e) => (clienteConversa = e.target.value) },
    h('option', { value: '' }, 'Todos'), clientes.map((c) => h('option', { value: c.id }, c.nome)));
  seletor.value = clienteConversa;
  setTimeout(pintar);
  return [
    topo('Assistente', Voz ? 'Digite ou fale (a voz usa o reconhecimento do navegador)' : 'Digite sua pergunta'),
    cartao(null,
      h('label', {}, 'Cliente', seletor),
      conversa,
      h('form', { class: 'linha', onsubmit: (e) => { e.preventDefault(); enviar(entrada.value); } },
        h('div', { style: 'flex:1;min-width:180px' }, entrada), h('button', {}, 'Enviar'), microfone)),
  ];
}

async function usuarios() {
  const lista = await api('/usuarios');
  const perfis = { OPERADOR: 'Operador', ADMIN: 'Administrador' };
  const alternar = async (u) => {
    if (u.ativo && !confirm(`Desativar ${u.login}? O acesso é cortado na hora.`)) return;
    const mudou = await tentar(() => api(`/usuarios/${u.id}/ativo`, 'PUT', { ativo: !u.ativo }),
      u.ativo ? 'Usuário desativado' : 'Usuário reativado');
    if (mudou) desenhar();
  };
  const criar = () => formulario('Novo usuário', [
    ['login', 'Login', { required: true, pattern: '[A-Za-z0-9._\\-]{3,40}', autocomplete: 'off' }],
    ['senha', 'Senha (mínimo 8)', { type: 'password', required: true, minlength: 8, autocomplete: 'new-password' }],
    ['papel', 'Perfil', {}, Object.entries(perfis)],
  ], (d) => api('/usuarios', 'POST', d));
  const redefinir = (u) => formulario(`Nova senha para ${u.login}`, [
    ['novaSenha', 'Senha (mínimo 8)', { type: 'password', required: true, minlength: 8, autocomplete: 'new-password' }],
  ], (d) => api(`/usuarios/${u.id}/senha`, 'PUT', d));
  return [
    topo('Usuários', 'Operadores cuidam dos pedidos; administradores também mudam cadastros',
      h('button', { onclick: criar }, 'Novo usuário')),
    cartao(null, tabela(['Login', 'Perfil', 'Situação', ''], lista.map((u) => [
      u.login, perfis[u.papel], u.ativo ? 'Ativo' : 'Desativado',
      u.login !== sessao.login && h('div', { class: 'linha' },
        h('button', { class: 'sec', onclick: () => redefinir(u) }, 'Redefinir senha'),
        h('button', { class: u.ativo ? 'perigo' : 'sec', onclick: () => alternar(u) },
          u.ativo ? 'Desativar' : 'Reativar')),
    ]))),
  ];
}

async function auditoria() {
  const lista = await api('/auditoria');
  return [
    topo('Auditoria', 'As 100 ações mais recentes sobre pedidos, crédito e usuários'),
    cartao(null, tabela(['Quando', 'Quem', 'Ação', 'Sobre'], lista.map((a) =>
      [dataHora(a.quando), a.quem, a.acao, a.alvo]))),
  ];
}

/* ---------- Navegação e tema ---------- */

const TELAS = { painel, pedidos, novo, produtos, clientes, cupons, notificacoes, assistente, usuarios, auditoria };
let navegacao = 0;

async function desenhar() {
  const minha = ++navegacao;
  document.body.classList.toggle('deslogado', !sessao);
  if (!sessao) return tela.replaceChildren(telaLogin());
  $('#quem').textContent = `${sessao.login} · ${ehAdmin() ? 'administrador' : 'operador'}`;
  document.querySelectorAll('nav a[href="#usuarios"], nav a[href="#auditoria"]').forEach((a) => (a.hidden = !ehAdmin()));
  let rota = location.hash.slice(1) in TELAS ? location.hash.slice(1) : 'painel';
  if (['usuarios', 'auditoria'].includes(rota) && !ehAdmin()) rota = 'painel';
  document.querySelectorAll('nav a').forEach((a) =>
    a.toggleAttribute('aria-current', a.hash === '#' + rota));
  try {
    const conteudo = await TELAS[rota]();
    if (minha === navegacao) tela.replaceChildren(...conteudo);
  } catch (e) {
    if (minha === navegacao) tela.replaceChildren(vazio('Não foi possível carregar: ' + e.message));
  }
}

function tema(valor) {
  document.documentElement.dataset.tema = valor;
  try { localStorage.setItem('tema', valor); } catch { /* armazenamento bloqueado */ }
}
let salvo;
try { salvo = localStorage.getItem('tema'); } catch { /* armazenamento bloqueado */ }
tema(salvo || (matchMedia('(prefers-color-scheme: dark)').matches ? 'escuro' : 'claro'));
$('#tema').onclick = () => tema(document.documentElement.dataset.tema === 'escuro' ? 'claro' : 'escuro');
$('#senha').onclick = () => formulario('Trocar senha', [
  ['senhaAtual', 'Senha atual', { type: 'password', required: true, autocomplete: 'current-password' }],
  ['novaSenha', 'Nova senha (mínimo 8)', { type: 'password', required: true, minlength: 8, autocomplete: 'new-password' }],
  ['confirmacao', 'Repita a nova senha', { type: 'password', required: true, autocomplete: 'new-password' }],
], async ({ confirmacao, ...d }) => {
  if (confirmacao !== d.novaSenha) throw new Error('As senhas novas não são iguais');
  guardarSessao(await api('/auth/senha', 'PUT', d));
});
$('#sair').onclick = async () => {
  // Invalida o token no servidor; se não der para falar com ele, sai só deste navegador
  const r = await chamar('/auth/logout', 'POST').catch(() => null);
  sair();
  if (!r || (!r.ok && r.status !== 401)) avisar('Saiu deste navegador, mas o servidor não confirmou.', true);
};
addEventListener('hashchange', () => { modal.close(); desenhar(); });
desenhar();

// Em produção a documentação fica desligada: esconde o link
fetch('/swagger-ui.html', { method: 'HEAD' })
  .then((r) => { if (!r.ok) $('a[href="/swagger-ui.html"]').remove(); })
  .catch(() => {});
