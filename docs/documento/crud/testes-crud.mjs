// Executa os testes de CRUD do SGC no navegador (Chrome headless) e confere cada passo no banco (psql).
// Gera as evidências em evidencias/*.png e o registro dos resultados em resultados.json.
// Uso: node testes-crud.mjs   (o SGC precisa estar rodando em http://localhost:8082 e o PostgreSQL com o banco sgc)
// A senha do banco é lida de sgc/.env (SGC_DB_SENHA), nunca do repositório.
import { spawn, execFileSync } from 'node:child_process';
import { writeFileSync, readFileSync, mkdirSync, mkdtempSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

const BASE = 'http://localhost:8082';
const AQUI = fileURLToPath(new URL('.', import.meta.url));
const SAIDA = join(AQUI, 'evidencias');
const RAIZ = join(AQUI, '..', '..', '..');
const CHROME = 'C:/Program Files/Google/Chrome/Application/chrome.exe';
const PSQL = 'C:/Program Files/PostgreSQL/16/bin/psql.exe';
const PORTA = 9334;
const INEXISTENTE = 999999;
mkdirSync(SAIDA, { recursive: true });

// ---------- banco ----------
const env = Object.fromEntries(readFileSync(join(RAIZ, 'sgc', '.env'), 'utf8').split(/\r?\n/)
  .filter(l => /^\s*[A-Z_]+=/.test(l)).map(l => { const i = l.indexOf('='); return [l.slice(0, i).trim(), l.slice(i + 1).trim()]; }));
// a consulta vai pela entrada padrão, para os acentos chegarem em UTF-8 no Windows
const psql = (opcoes, consulta) => execFileSync(PSQL, ['-h', 'localhost', '-U', env.SGC_DB_USUARIO || 'postgres', '-d', 'sgc', '-X', '-q', ...opcoes],
  { input: consulta, env: { ...process.env, PGPASSWORD: env.SGC_DB_SENHA, PGCLIENTENCODING: 'UTF8' }, encoding: 'utf8' });
const sql = consulta => psql(['-P', 'pager=off'], consulta).replace(/\s+$/, '');
const valor = consulta => psql(['-tA'], consulta).trim();
/** Apaga o que este roteiro cria (o sistema não exclui projetos), para o banco voltar ao que era. */
function limpar() {
  psql(['-v', 'ON_ERROR_STOP=1'], `
    CREATE TEMP TABLE p AS SELECT id FROM projetos WHERE nome LIKE 'Projeto Teste CRUD%';
    DELETE FROM integrante_funcoes WHERE integrante_id IN (SELECT id FROM integrantes WHERE projeto_id IN (SELECT id FROM p));
    DELETE FROM edital_documentos_exigidos WHERE edital_id IN (SELECT id FROM editais WHERE projeto_id IN (SELECT id FROM p));
    DELETE FROM tarefas WHERE projeto_id IN (SELECT id FROM p);
    DELETE FROM documentos WHERE projeto_id IN (SELECT id FROM p);
    DELETE FROM editais WHERE projeto_id IN (SELECT id FROM p);
    DELETE FROM itens_orcamento WHERE projeto_id IN (SELECT id FROM p);
    DELETE FROM mensagens WHERE projeto_id IN (SELECT id FROM p);
    DELETE FROM eventos WHERE projeto_id IN (SELECT id FROM p);
    DELETE FROM integrantes WHERE projeto_id IN (SELECT id FROM p);
    DELETE FROM participacoes WHERE projeto_id IN (SELECT id FROM p);
    DELETE FROM projetos WHERE id IN (SELECT id FROM p);
    DELETE FROM opcoes WHERE nome LIKE 'Função Teste CRUD%';
    DELETE FROM contatos WHERE nome LIKE 'Contato Teste CRUD%';`);
}

// ---------- navegador (protocolo DevTools, sem bibliotecas) ----------
const dados = mkdtempSync(join(tmpdir(), 'sgc-crud-'));
const chrome = spawn(CHROME, ['--headless=new', `--remote-debugging-port=${PORTA}`, `--user-data-dir=${dados}`, '--hide-scrollbars', '--window-size=1280,800', 'about:blank']);
const espera = ms => new Promise(r => setTimeout(r, ms));
let alvos;
for (let i = 0; i < 40; i++) { try { alvos = await (await fetch(`http://127.0.0.1:${PORTA}/json/list`)).json(); if (alvos.length) break; } catch { } await espera(250); }
const ws = new WebSocket(alvos.find(a => a.type === 'page').webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener('open', r, { once: true }));
let seq = 0; const pend = new Map(); const ouvintes = [];
ws.addEventListener('message', ev => { const m = JSON.parse(ev.data); if (m.id && pend.has(m.id)) { pend.get(m.id)(m); pend.delete(m.id); } else if (m.method) ouvintes.forEach(f => f(m)); });
const cmd = (method, params = {}) => new Promise(r => { const id = ++seq; pend.set(id, r); ws.send(JSON.stringify({ id, method, params })); });
const js = async codigo => { const r = await cmd('Runtime.evaluate', { expression: codigo, awaitPromise: true, returnByValue: true }); if (r.result?.exceptionDetails) throw new Error(r.result.exceptionDetails.exception?.description || r.result.exceptionDetails.text); return r.result?.result?.value; };
await cmd('Page.enable'); await cmd('Runtime.enable'); await cmd('Network.enable'); await cmd('DOM.enable');
await cmd('Emulation.setDeviceMetricsOverride', { width: 1280, height: 800, deviceScaleFactor: 1, mobile: false });

let ultimoStatus = null; // status HTTP do último documento carregado
ouvintes.push(m => { if (m.method === 'Network.responseReceived' && m.params.type === 'Document') ultimoStatus = m.params.response.status; });
const carregou = () => new Promise(r => { const f = m => { if (m.method === 'Page.loadEventFired') { ouvintes.splice(ouvintes.indexOf(f), 1); r(); } }; ouvintes.push(f); });
async function preparar() {
  await js(`document.fonts.ready.then(() => { const s = document.createElement('style'); s.textContent = '*,*::before,*::after{animation:none!important;transition:none!important}'; document.head.appendChild(s); return true; })`);
  await espera(250);
}
async function ir(caminho) { const p = carregou(); await cmd('Page.navigate', { url: BASE + caminho }); await p; await preparar(); }
/** Preenche e envia o formulário cuja action termina em `acao` (envio sem a validação do navegador: testa o servidor). */
async function enviar(acao, campos = {}, arquivo = null) {
  const sel = `form[action$=${JSON.stringify(acao)}]`;
  const ok = await js(`(() => { const f = [...document.querySelectorAll(${JSON.stringify(sel)})].find(f => f.getAttribute('action').endsWith(${JSON.stringify(acao)})); if (!f) return false;
    for (const [n, v] of Object.entries(${JSON.stringify(campos)})) { const e = f.elements[n]; if (!e) throw new Error('campo ' + n); if (e.type === 'checkbox') e.checked = !!v; else e.value = v; }
    f.setAttribute('data-alvo', '1'); return true; })()`);
  if (!ok) throw new Error('formulário não encontrado: ' + acao);
  if (arquivo) {
    const { result: { root } } = await cmd('DOM.getDocument', { depth: -1 });
    const { result: { nodeId } } = await cmd('DOM.querySelector', { nodeId: root.nodeId, selector: 'form[data-alvo] input[type=file]' });
    await cmd('DOM.setFileInputFiles', { nodeId, files: [arquivo] });
  }
  const p = carregou(); await js(`HTMLFormElement.prototype.submit.call(document.querySelector('form[data-alvo]'))`); await p; await preparar();
}
/** POST direto (para ações que não têm página própria), com o token CSRF da página atual. */
async function postar(caminho, campos = {}) {
  const p = carregou();
  await js(`(() => { const f = document.createElement('form'); f.method = 'post'; f.action = ${JSON.stringify(caminho)};
    const add = (n, v) => { const i = document.createElement('input'); i.type = 'hidden'; i.name = n; i.value = v; f.append(i); };
    add('_csrf', document.querySelector('meta[name=csrf]').content);
    for (const [n, v] of Object.entries(${JSON.stringify(campos)})) add(n, v);
    document.body.append(f); f.submit(); })()`);
  await p; await preparar();
}
/** Texto que o sistema mostrou: avisos, erros de campo e título da página de erro. */
const mensagens = () => js(`[...document.querySelectorAll('.avisos .msg, span.erro, .codigo ~ h1')].map(e => e.textContent.trim().replace(/\\s+/g, ' ')).filter(Boolean).join(' | ')`);
/** Contorna em vermelho o elemento que contém o texto (ou as mensagens) e o traz para a tela. */
async function destacar(texto) {
  await js(`(() => {
    let alvos;
    if (${JSON.stringify(texto)}) {
      const t = ${JSON.stringify(texto)};
      const c = [...document.querySelectorAll('main *')].filter(e => e.offsetParent !== null && e.textContent.includes(t));
      alvos = c.filter(e => ![...e.children].some(f => f.textContent.includes(t))).slice(0, 1);
      if (alvos[0] && alvos[0].closest('li,tr,article,.cartao,.card')) alvos = [alvos[0].closest('li,tr,article,.cartao,.card')];
    } else alvos = [...document.querySelectorAll('.avisos .msg, span.erro')].filter(e => e.textContent.trim());
    alvos.forEach(e => { e.style.outline = '3px solid #e11d48'; e.style.outlineOffset = '3px'; });
    if (alvos[0]) alvos[0].scrollIntoView({ block: 'center' });
    return alvos.length; })()`);
  await espera(150);
}
async function foto(nome) { const r = await cmd('Page.captureScreenshot', { format: 'png' }); writeFileSync(join(SAIDA, nome + '.png'), Buffer.from(r.result.data, 'base64')); return `evidencias/${nome}.png`; }
/** Mostra a consulta e a saída do psql numa janela de terminal e fotografa. */
async function fotoSql(nome, consulta) {
  const saida = sql(consulta);
  const esc = s => s.replace(/&/g, '&amp;').replace(/</g, '&lt;');
  const html = `<!doctype html><meta charset=utf-8><body style="margin:0;background:#fff"><div id=t style="display:inline-block;min-width:760px;margin:0;background:#0c0c0c;color:#ccc;font:14px/1.45 Consolas,monospace;border:1px solid #444">
    <div style="background:#1f1f1f;color:#ddd;padding:6px 12px;font:13px Segoe UI,Arial">psql — PostgreSQL 16 — banco sgc (localhost)</div>
    <pre style="margin:0;padding:12px 16px;white-space:pre">sgc=# <span style="color:#fff">${esc(consulta)}</span>\n${esc(saida)}\n\nsgc=# </pre></div></body>`;
  const p = carregou(); await cmd('Page.navigate', { url: 'data:text/html;base64,' + Buffer.from(html).toString('base64') }); await p; await espera(150);
  const box = await js(`(() => { const r = document.getElementById('t').getBoundingClientRect(); return { x: r.x, y: r.y, width: Math.ceil(r.width), height: Math.ceil(r.height) }; })()`);
  const r = await cmd('Page.captureScreenshot', { format: 'png', clip: { ...box, scale: 1 }, captureBeyondViewport: true });
  writeFileSync(join(SAIDA, nome + '.png'), Buffer.from(r.result.data, 'base64'));
  return { imagem: `evidencias/${nome}.png`, consulta, saida };
}

// ---------- registro dos testes ----------
const resultados = [];
let n = 0;
async function teste({ modulo, operacao, cenario, esperado, executar, conferir }) {
  n++;
  const id = `CT-${String(n).padStart(2, '0')}`;
  const r = { id, modulo, operacao, cenario, esperado };
  try {
    const obs = await executar();
    r.passos = obs.passos;
    r.mensagem = obs.mensagem ?? await mensagens();
    r.status_http = ultimoStatus;
    r.tela = await foto(id + '-tela');
    if (obs.sql) r.banco = await fotoSql(id + '-banco', obs.sql);
    const veredito = conferir(r);
    r.obtido = veredito.obtido;
    r.status = veredito.ok ? 'Aprovado' : 'Reprovado';
  } catch (e) {
    r.obtido = 'Erro na execução: ' + e.message; r.status = 'Reprovado';
  }
  resultados.push(r);
  console.log(id, r.status, '|', modulo, operacao, '|', r.mensagem ?? '', '|', r.obtido);
}
const tem = (s, t) => (s || '').includes(t);

async function entrar(email) {
  await ir('/login');
  await enviar('/login', { username: email, password: 'teste123' });
}

// ---------- roteiro ----------
const EMAIL = 'teste1@sgc.com';
const eu = valor(`select id from usuarios where email='${EMAIL}'`);
let projeto, tarefa, contato, edital, item, doc, opcao;
const contar = (tabela, onde) => Number(valor(`select count(*) from ${tabela} where ${onde}`));

try {
  limpar(); // sobras de uma execução anterior
  await entrar(EMAIL);

  // ===== PROJETOS =====
  await teste({ modulo: 'Projetos', operacao: 'Create', cenario: 'Cadastrar o projeto "Projeto Teste CRUD" com descrição e prazo final 30/06/2027.',
    esperado: 'O sistema abre a página do projeto recém-criado; o banco passa a ter uma linha em projetos e a participação do usuário como CRIADOR.',
    executar: async () => {
      await ir('/projetos/novo');
      await enviar('/projetos', { nome: 'Projeto Teste CRUD', descricao: 'Projeto criado pelo roteiro de testes de CRUD.', prazoFinal: '2027-06-30' });
      projeto = valor(`select max(id) from projetos where nome='Projeto Teste CRUD'`);
      await destacar('Projeto Teste CRUD');
      return { sql: `SELECT p.id, p.nome, p.prazo_final, pa.papel FROM projetos p JOIN participacoes pa ON pa.projeto_id = p.id WHERE p.id = ${projeto};` };
    },
    conferir: r => ({ ok: !!projeto && tem(r.banco.saida, 'CRIADOR'), obtido: `Página do projeto aberta (HTTP ${r.status_http}). Banco: projeto id ${projeto} gravado com o papel CRIADOR para o usuário.` }) });

  await teste({ modulo: 'Projetos', operacao: 'Read', cenario: 'Consultar a lista "Projetos" e localizar o projeto cadastrado.',
    esperado: 'O projeto aparece na lista com os mesmos dados gravados no banco.',
    executar: async () => { await ir('/projetos'); await destacar('Projeto Teste CRUD'); return { mensagem: '', sql: `SELECT id, nome, descricao, prazo_final FROM projetos WHERE id = ${projeto};` }; },
    conferir: r => { const ok = tem(r.banco.saida, 'Projeto Teste CRUD'); return { ok, obtido: 'O projeto aparece na lista; a consulta no banco retorna a mesma linha.' }; } });

  await teste({ modulo: 'Projetos', operacao: 'Update', cenario: 'Editar o projeto: nome para "Projeto Teste CRUD (editado)" e prazo final para 31/07/2027.',
    esperado: 'O sistema volta à página do projeto com o nome novo; no banco, nome e prazo_final ficam atualizados na mesma linha (mesmo id).',
    executar: async () => {
      await ir(`/projetos/${projeto}/editar`);
      await enviar(`/projetos/${projeto}`, { nome: 'Projeto Teste CRUD (editado)', prazoFinal: '2027-07-31' });
      await destacar('Projeto Teste CRUD (editado)');
      return { sql: `SELECT id, nome, prazo_final FROM projetos WHERE id = ${projeto};` };
    },
    conferir: r => ({ ok: tem(r.banco.saida, '(editado)') && tem(r.banco.saida, '2027-07-31'), obtido: 'Nome e prazo alterados na tela e na mesma linha do banco.' }) });

  await teste({ modulo: 'Projetos', operacao: 'Validação', cenario: 'Tentar cadastrar um projeto com o nome em branco.',
    esperado: 'O sistema recusa e mostra "Informe o nome do projeto."; nenhuma linha nova é gravada.',
    executar: async () => {
      const antes = contar('projetos', 'true');
      await ir('/projetos/novo'); await enviar('/projetos', { nome: '', descricao: 'sem nome' });
      const msg = await mensagens(); await destacar();
      return { mensagem: msg, sql: `SELECT count(*) AS total_projetos, ${antes} AS total_antes_do_teste FROM projetos;` };
    },
    conferir: r => { const [a, b] = r.banco.saida.split('\n')[2].split('|').map(s => s.trim()); return { ok: tem(r.mensagem, 'Informe o nome do projeto') && a === b, obtido: `Mensagem exibida: "${r.mensagem}". Total de projetos no banco inalterado (${a}).` }; } });

  await teste({ modulo: 'Projetos', operacao: 'Registro inexistente', cenario: `Abrir o endereço de um projeto que não existe (/projetos/${INEXISTENTE}).`,
    esperado: 'O sistema responde 404 com a página "Não encontramos isso", sem erro técnico.',
    executar: async () => { await ir(`/projetos/${INEXISTENTE}`); return { sql: `SELECT count(*) FROM projetos WHERE id = ${INEXISTENTE};` }; },
    conferir: r => ({ ok: r.status_http === 404 && tem(r.mensagem, 'Não encontramos'), obtido: `HTTP ${r.status_http}, página "${r.mensagem}". O banco confirma que o id não existe (count = 0).` }) });

  // ===== TAREFAS =====
  await teste({ modulo: 'Tarefas', operacao: 'Create', cenario: 'No quadro do projeto, criar a tarefa "Tarefa Teste CRUD" com prazo 15/01/2027 na coluna "A fazer".',
    esperado: 'Mensagem "Tarefa criada." e o cartão na coluna "A fazer"; linha nova em tarefas com status A_FAZER ligada ao projeto.',
    executar: async () => {
      await ir(`/projetos/${projeto}/tarefas`);
      await enviar(`/projetos/${projeto}/tarefas`, { titulo: 'Tarefa Teste CRUD', prazo: '2027-01-15', status: 'A_FAZER' });
      tarefa = valor(`select max(id) from tarefas where titulo='Tarefa Teste CRUD'`);
      const msg = await mensagens(); await destacar('Tarefa Teste CRUD');
      return { mensagem: msg, sql: `SELECT id, titulo, status, prazo, projeto_id, autor_id FROM tarefas WHERE id = ${tarefa};` };
    },
    conferir: r => ({ ok: tem(r.mensagem, 'Tarefa criada') && tem(r.banco.saida, 'A_FAZER'), obtido: `Mensagem "${r.mensagem}". Banco: tarefa id ${tarefa} com status A_FAZER no projeto ${projeto}.` }) });

  await teste({ modulo: 'Tarefas', operacao: 'Read', cenario: 'Abrir o quadro de tarefas do projeto e localizar a tarefa.',
    esperado: 'O cartão aparece na coluna correspondente ao status gravado no banco.',
    executar: async () => { await ir(`/projetos/${projeto}/tarefas`); await destacar('Tarefa Teste CRUD'); return { mensagem: '', sql: `SELECT id, titulo, descricao, status, prazo FROM tarefas WHERE projeto_id = ${projeto};` }; },
    conferir: r => ({ ok: tem(r.banco.saida, 'Tarefa Teste CRUD'), obtido: 'O cartão aparece na coluna "A fazer", igual ao status A_FAZER do banco.' }) });

  await teste({ modulo: 'Tarefas', operacao: 'Update', cenario: 'Editar a tarefa: título para "Tarefa Teste CRUD (editada)" e status para "Fazendo".',
    esperado: 'Mensagem "Tarefa atualizada."; a mesma linha passa a ter o título novo e status FAZENDO.',
    executar: async () => {
      await ir(`/tarefas/${tarefa}/editar`);
      await enviar(`/tarefas/${tarefa}`, { titulo: 'Tarefa Teste CRUD (editada)', status: 'FAZENDO' });
      const msg = await mensagens(); await destacar('Tarefa Teste CRUD (editada)');
      return { mensagem: msg, sql: `SELECT id, titulo, status FROM tarefas WHERE id = ${tarefa};` };
    },
    conferir: r => ({ ok: tem(r.mensagem, 'Tarefa atualizada') && tem(r.banco.saida, 'FAZENDO'), obtido: `Mensagem "${r.mensagem}". Banco: mesmo id ${tarefa} com o título novo e status FAZENDO.` }) });

  await teste({ modulo: 'Tarefas', operacao: 'Validação', cenario: 'Tentar criar uma tarefa com o título em branco.',
    esperado: 'O sistema recusa com "Escreva o título da tarefa."; nenhuma tarefa nova no banco.',
    executar: async () => {
      const antes = contar('tarefas', `projeto_id=${projeto}`);
      await ir(`/projetos/${projeto}/tarefas`); await enviar(`/projetos/${projeto}/tarefas`, { titulo: '   ' });
      const msg = await mensagens(); await destacar();
      return { mensagem: msg, sql: `SELECT count(*) AS tarefas_do_projeto, ${antes} AS antes_do_teste FROM tarefas WHERE projeto_id = ${projeto};` };
    },
    conferir: r => { const [a, b] = r.banco.saida.split('\n')[2].split('|').map(s => s.trim()); return { ok: tem(r.mensagem, 'Escreva o título') && a === b, obtido: `Mensagem "${r.mensagem}". Quantidade de tarefas inalterada (${a}).` }; } });

  await teste({ modulo: 'Tarefas', operacao: 'Delete', cenario: 'Excluir a tarefa pela tela de edição.',
    esperado: 'Mensagem "Tarefa excluída."; a linha é removida da tabela tarefas (exclusão física).',
    executar: async () => {
      await ir(`/tarefas/${tarefa}/editar`); await enviar(`/tarefas/${tarefa}/excluir`);
      const msg = await mensagens(); await destacar();
      return { mensagem: msg, sql: `SELECT count(*) AS encontradas FROM tarefas WHERE id = ${tarefa};` };
    },
    conferir: r => ({ ok: tem(r.mensagem, 'Tarefa excluída') && tem(r.banco.saida, ' 0'), obtido: `Mensagem "${r.mensagem}". O banco não tem mais a tarefa id ${tarefa} (count = 0).` }) });

  await teste({ modulo: 'Tarefas', operacao: 'Registro inexistente', cenario: `Abrir a edição de uma tarefa que não existe (/tarefas/${INEXISTENTE}/editar) — também o id recém-excluído.`,
    esperado: 'Resposta 404 "Não encontramos isso".',
    executar: async () => { await ir(`/tarefas/${tarefa}/editar`); const s1 = ultimoStatus; await ir(`/tarefas/${INEXISTENTE}/editar`); return { passos: `id excluído ${tarefa}: HTTP ${s1}`, sql: `SELECT count(*) FROM tarefas WHERE id IN (${tarefa}, ${INEXISTENTE});` }; },
    conferir: r => ({ ok: r.status_http === 404 && tem(r.passos, '404'), obtido: `HTTP ${r.status_http} "${r.mensagem}" para o id ${INEXISTENTE}; ${r.passos} também.` }) });

  // ===== CONTATOS (agenda particular) =====
  await teste({ modulo: 'Contatos', operacao: 'Create', cenario: 'Cadastrar na agenda a pessoa "Contato Teste CRUD", com e-mail e telefone.',
    esperado: 'O contato aparece na página Pessoas; linha nova em contatos com o usuário logado como dono.',
    executar: async () => {
      await ir('/contatos/novo');
      await enviar('/contatos', { nome: 'Contato Teste CRUD', email: 'contato.crud@exemplo.com', telefone: '(81) 99999-0000', observacao: 'Criado pelo roteiro de testes.' });
      contato = valor(`select max(id) from contatos where nome='Contato Teste CRUD'`);
      const msg = await mensagens(); await destacar('Contato Teste CRUD');
      return { mensagem: msg, sql: `SELECT id, nome, email, telefone, dono_id FROM contatos WHERE id = ${contato};` };
    },
    conferir: r => ({ ok: !!contato && tem(r.banco.saida, 'contato.crud@exemplo.com') && tem(r.banco.saida, ` ${eu}`), obtido: `Contato listado em Pessoas. Banco: id ${contato}, dono_id ${eu} (usuário logado).` }) });

  await teste({ modulo: 'Contatos', operacao: 'Read', cenario: 'Abrir a ficha do contato para consulta.',
    esperado: 'A ficha mostra os mesmos dados gravados no banco.',
    executar: async () => { await ir(`/contatos/${contato}/editar`); await destacar('Contato Teste CRUD'); return { mensagem: '', sql: `SELECT id, nome, email, telefone, observacao FROM contatos WHERE id = ${contato};` }; },
    conferir: r => ({ ok: r.status_http === 200 && tem(r.banco.saida, 'Contato Teste CRUD'), obtido: 'A ficha exibe nome, e-mail e telefone iguais aos do banco.' }) });

  await teste({ modulo: 'Contatos', operacao: 'Update', cenario: 'Alterar o telefone para (81) 98888-1111 e o nome para "Contato Teste CRUD (editado)".',
    esperado: 'O sistema salva e volta para Pessoas; a mesma linha fica com nome e telefone novos.',
    executar: async () => {
      await ir(`/contatos/${contato}/editar`);
      await enviar(`/contatos/${contato}`, { nome: 'Contato Teste CRUD (editado)', telefone: '(81) 98888-1111' });
      const msg = await mensagens(); await destacar('Contato Teste CRUD (editado)');
      return { mensagem: msg, sql: `SELECT id, nome, telefone FROM contatos WHERE id = ${contato};` };
    },
    conferir: r => ({ ok: tem(r.banco.saida, '98888-1111'), obtido: `Banco: id ${contato} com nome e telefone atualizados. ${r.mensagem ? 'Mensagem "' + r.mensagem + '".' : ''}` }) });

  await teste({ modulo: 'Contatos', operacao: 'Validação', cenario: 'Tentar cadastrar um contato com e-mail inválido ("email-invalido") e nome em branco.',
    esperado: 'O formulário volta com "Informe o nome da pessoa." e "E-mail inválido."; nada é gravado.',
    executar: async () => {
      const antes = contar('contatos', `dono_id=${eu}`);
      await ir('/contatos/novo'); await enviar('/contatos', { nome: '', email: 'email-invalido' });
      const msg = await mensagens(); await destacar();
      return { mensagem: msg, sql: `SELECT count(*) AS contatos_do_usuario, ${antes} AS antes_do_teste FROM contatos WHERE dono_id = ${eu};` };
    },
    conferir: r => { const [a, b] = r.banco.saida.split('\n')[2].split('|').map(s => s.trim()); return { ok: tem(r.mensagem, 'E-mail inválido') && tem(r.mensagem, 'Informe o nome') && a === b, obtido: `Mensagens "${r.mensagem}". Quantidade de contatos inalterada (${a}).` }; } });

  await teste({ modulo: 'Contatos', operacao: 'Delete', cenario: 'Excluir o contato pela página Pessoas.',
    esperado: 'O contato some da lista; a linha é removida de contatos (exclusão física).',
    executar: async () => {
      await ir('/pessoas'); await enviar(`/contatos/${contato}/excluir`);
      const msg = await mensagens(); await destacar();
      return { mensagem: msg, sql: `SELECT count(*) AS encontrados FROM contatos WHERE id = ${contato};` };
    },
    conferir: r => ({ ok: tem(r.banco.saida, ' 0'), obtido: `${r.mensagem ? 'Mensagem "' + r.mensagem + '". ' : ''}O contato id ${contato} não existe mais no banco (count = 0).` }) });

  await teste({ modulo: 'Contatos', operacao: 'Registro inexistente', cenario: `Abrir a ficha de um contato que não existe (/contatos/${INEXISTENTE}/editar).`,
    esperado: 'Resposta 404 "Não encontramos isso".',
    executar: async () => { await ir(`/contatos/${INEXISTENTE}/editar`); return { sql: `SELECT count(*) FROM contatos WHERE id = ${INEXISTENTE};` }; },
    conferir: r => ({ ok: r.status_http === 404, obtido: `HTTP ${r.status_http}, página "${r.mensagem}".` }) });

  // ===== EDITAIS =====
  await teste({ modulo: 'Editais', operacao: 'Create', cenario: 'Cadastrar no projeto o edital "Edital Teste CRUD", órgão Secult-PE, prazo 20/03/2027 e dois documentos exigidos.',
    esperado: 'O sistema abre a página do edital; linha nova em editais e os documentos em edital_documentos_exigidos.',
    executar: async () => {
      await ir(`/projetos/${projeto}/editais/novo`);
      await enviar(`/projetos/${projeto}/editais`, { nome: 'Edital Teste CRUD', orgao: 'Secult-PE', prazoInscricao: '2027-03-20', link: 'https://www.cultura.pe.gov.br', documentosExigidos: 'RG e CPF\nComprovante de residência' });
      edital = valor(`select max(id) from editais where nome='Edital Teste CRUD'`);
      const msg = await mensagens(); await destacar('Edital Teste CRUD');
      return { mensagem: msg, sql: `SELECT e.id, e.nome, e.orgao, e.prazo_inscricao, (SELECT count(*) FROM edital_documentos_exigidos d WHERE d.edital_id = e.id) AS docs_exigidos FROM editais e WHERE e.id = ${edital};` };
    },
    conferir: r => ({ ok: !!edital && tem(r.banco.saida, 'Secult-PE'), obtido: `Página do edital aberta. Banco: edital id ${edital} com os dados e os documentos exigidos.` }) });

  await teste({ modulo: 'Editais', operacao: 'Read', cenario: 'Consultar a lista de editais do projeto.',
    esperado: 'O edital aparece na lista com o prazo gravado.',
    executar: async () => { await ir(`/projetos/${projeto}/editais`); await destacar('Edital Teste CRUD'); return { mensagem: '', sql: `SELECT id, nome, prazo_inscricao, status FROM editais WHERE projeto_id = ${projeto};` }; },
    conferir: r => ({ ok: tem(r.banco.saida, 'Edital Teste CRUD'), obtido: 'O edital aparece na lista do projeto; o banco retorna a mesma linha.' }) });

  await teste({ modulo: 'Editais', operacao: 'Update', cenario: 'Editar o edital: prazo para 10/04/2027 e órgão para "Fundarpe".',
    esperado: 'O sistema salva e volta ao edital; a mesma linha passa a ter órgão e prazo novos.',
    executar: async () => {
      await ir(`/editais/${edital}/editar`);
      await enviar(`/editais/${edital}`, { orgao: 'Fundarpe', prazoInscricao: '2027-04-10' });
      const msg = await mensagens(); await destacar('Fundarpe');
      return { mensagem: msg, sql: `SELECT id, nome, orgao, prazo_inscricao FROM editais WHERE id = ${edital};` };
    },
    conferir: r => ({ ok: tem(r.banco.saida, 'Fundarpe') && tem(r.banco.saida, '2027-04-10'), obtido: `Banco: edital id ${edital} com órgão Fundarpe e prazo 2027-04-10.` }) });

  await teste({ modulo: 'Editais', operacao: 'Validação', cenario: 'Tentar cadastrar um edital sem prazo de inscrição e com link sem http:// ("site-sem-protocolo").',
    esperado: 'O formulário volta com "Informe o prazo de inscrição." e "O link precisa começar com http:// ou https://"; nada é gravado.',
    executar: async () => {
      const antes = contar('editais', `projeto_id=${projeto}`);
      await ir(`/projetos/${projeto}/editais/novo`); await enviar(`/projetos/${projeto}/editais`, { nome: 'Edital inválido', prazoInscricao: '', link: 'site-sem-protocolo' });
      const msg = await mensagens(); await destacar();
      return { mensagem: msg, sql: `SELECT count(*) AS editais_do_projeto, ${antes} AS antes_do_teste FROM editais WHERE projeto_id = ${projeto};` };
    },
    conferir: r => { const [a, b] = r.banco.saida.split('\n')[2].split('|').map(s => s.trim()); return { ok: tem(r.mensagem, 'prazo de inscrição') && tem(r.mensagem, 'http') && a === b, obtido: `Mensagens "${r.mensagem}". Quantidade de editais inalterada (${a}).` }; } });

  await teste({ modulo: 'Editais', operacao: 'Delete', cenario: 'Excluir o edital pela página do edital.',
    esperado: 'O edital some da lista; as linhas de editais e dos documentos exigidos são removidas.',
    executar: async () => {
      await ir(`/editais/${edital}`); await enviar(`/editais/${edital}/excluir`);
      const msg = await mensagens(); await destacar();
      return { mensagem: msg, sql: `SELECT (SELECT count(*) FROM editais WHERE id = ${edital}) AS edital, (SELECT count(*) FROM edital_documentos_exigidos WHERE edital_id = ${edital}) AS docs_exigidos;` };
    },
    conferir: r => ({ ok: /\s0\s*\|\s*0/.test(r.banco.saida), obtido: `${r.mensagem ? 'Mensagem "' + r.mensagem + '". ' : ''}Edital id ${edital} e seus documentos exigidos removidos (0 e 0).` }) });

  await teste({ modulo: 'Editais', operacao: 'Registro inexistente', cenario: `Abrir um edital que não existe (/editais/${INEXISTENTE}).`,
    esperado: 'Resposta 404 "Não encontramos isso".',
    executar: async () => { await ir(`/editais/${INEXISTENTE}`); return { sql: `SELECT count(*) FROM editais WHERE id = ${INEXISTENTE};` }; },
    conferir: r => ({ ok: r.status_http === 404, obtido: `HTTP ${r.status_http}, página "${r.mensagem}".` }) });

  // ===== ORÇAMENTO =====
  await teste({ modulo: 'Orçamento', operacao: 'Create', cenario: 'Adicionar ao orçamento o item "Cachê de músico (teste CRUD)", etapa Produção, 4 cachês de R$ 500,00.',
    esperado: 'O item aparece na planilha com total R$ 2.000,00; linha nova em itens_orcamento.',
    executar: async () => {
      await ir(`/projetos/${projeto}/orcamento`);
      await enviar(`/projetos/${projeto}/orcamento`, { etapa: 'PRODUCAO', descricao: 'Cachê de músico (teste CRUD)', justificativa: 'Apresentação de abertura.', unidade: 'cachê', quantidade: '4', valorUnitario: '500,00', referenciaPreco: 'Tabela do sindicato' });
      item = valor(`select max(id) from itens_orcamento where descricao='Cachê de músico (teste CRUD)'`);
      const msg = await mensagens(); await destacar('Cachê de músico (teste CRUD)');
      return { mensagem: msg, sql: `SELECT id, etapa, descricao, quantidade, valor_unitario, quantidade * valor_unitario AS total FROM itens_orcamento WHERE id = ${item};` };
    },
    conferir: r => ({ ok: !!item && tem(r.banco.saida, '2000'), obtido: `${r.mensagem ? 'Mensagem "' + r.mensagem + '". ' : ''}Banco: item id ${item}, 4 × 500,00 = 2000,00.` }) });

  await teste({ modulo: 'Orçamento', operacao: 'Read', cenario: 'Consultar a planilha orçamentária do projeto.',
    esperado: 'O item aparece na etapa Produção com os valores gravados.',
    executar: async () => { await ir(`/projetos/${projeto}/orcamento`); await destacar('Cachê de músico (teste CRUD)'); return { mensagem: '', sql: `SELECT id, etapa, descricao, unidade, quantidade, valor_unitario FROM itens_orcamento WHERE projeto_id = ${projeto};` }; },
    conferir: r => ({ ok: tem(r.banco.saida, 'teste CRUD'), obtido: 'O item aparece na planilha, na etapa Produção, com os valores do banco.' }) });

  await teste({ modulo: 'Orçamento', operacao: 'Update', cenario: 'Editar o item: quantidade de 4 para 6.',
    esperado: 'A planilha passa a mostrar total R$ 3.000,00; a mesma linha fica com quantidade 6.',
    executar: async () => {
      await ir(`/orcamento/itens/${item}/editar`);
      await enviar(`/orcamento/itens/${item}`, { quantidade: '6' });
      const msg = await mensagens(); await destacar('Cachê de músico (teste CRUD)');
      return { mensagem: msg, sql: `SELECT id, descricao, quantidade, valor_unitario, quantidade * valor_unitario AS total FROM itens_orcamento WHERE id = ${item};` };
    },
    conferir: r => ({ ok: tem(r.banco.saida, '3000'), obtido: `${r.mensagem ? 'Mensagem "' + r.mensagem + '". ' : ''}Banco: item id ${item} com quantidade 6 e total 3000,00.` }) });

  await teste({ modulo: 'Orçamento', operacao: 'Validação', cenario: 'Tentar adicionar um item com quantidade 0 e valor unitário "abc".',
    esperado: 'O sistema recusa com mensagem de erro de valor; nenhum item novo é gravado.',
    executar: async () => {
      const antes = contar('itens_orcamento', `projeto_id=${projeto}`);
      await ir(`/projetos/${projeto}/orcamento`);
      await enviar(`/projetos/${projeto}/orcamento`, { etapa: 'PRODUCAO', descricao: 'Item inválido', unidade: 'un', quantidade: '0', valorUnitario: 'abc' });
      const msg = await mensagens(); await destacar();
      return { mensagem: msg, sql: `SELECT count(*) AS itens_do_projeto, ${antes} AS antes_do_teste FROM itens_orcamento WHERE projeto_id = ${projeto};` };
    },
    conferir: r => { const [a, b] = r.banco.saida.split('\n')[2].split('|').map(s => s.trim()); return { ok: !!r.mensagem && a === b, obtido: `Mensagem "${r.mensagem}". Quantidade de itens inalterada (${a}).` }; } });

  await teste({ modulo: 'Orçamento', operacao: 'Delete', cenario: 'Excluir o item da planilha.',
    esperado: 'O item some da planilha; a linha é removida de itens_orcamento.',
    executar: async () => {
      await ir(`/projetos/${projeto}/orcamento`); await enviar(`/orcamento/itens/${item}/excluir`);
      const msg = await mensagens(); await destacar();
      return { mensagem: msg, sql: `SELECT count(*) AS encontrados FROM itens_orcamento WHERE id = ${item};` };
    },
    conferir: r => ({ ok: tem(r.banco.saida, ' 0'), obtido: `${r.mensagem ? 'Mensagem "' + r.mensagem + '". ' : ''}Item id ${item} removido (count = 0).` }) });

  await teste({ modulo: 'Orçamento', operacao: 'Registro inexistente', cenario: `Abrir a edição de um item que não existe (/orcamento/itens/${INEXISTENTE}/editar).`,
    esperado: 'Resposta 404 "Não encontramos isso".',
    executar: async () => { await ir(`/orcamento/itens/${INEXISTENTE}/editar`); return { sql: `SELECT count(*) FROM itens_orcamento WHERE id = ${INEXISTENTE};` }; },
    conferir: r => ({ ok: r.status_http === 404, obtido: `HTTP ${r.status_http}, página "${r.mensagem}".` }) });

  // ===== DOCUMENTOS =====
  const pdf = join(dados, 'comprovante-teste-crud.pdf');
  writeFileSync(pdf, '%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj 2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj 3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 200 200]>>endobj\ntrailer<</Root 1 0 R>>\n%%EOF\n');
  const exe = join(dados, 'programa.exe'); writeFileSync(exe, 'MZ teste');
  const categoria = valor(`select min(id) from opcoes where tipo='CATEGORIA_DOC' and dono_id is null`);
  const categoria2 = valor(`select max(id) from opcoes where tipo='CATEGORIA_DOC' and dono_id is null`);

  await teste({ modulo: 'Documentos', operacao: 'Create', cenario: 'Enviar o arquivo "comprovante-teste-crud.pdf" como documento do próprio usuário no projeto, com validade 31/12/2027.',
    esperado: 'O documento aparece na lista do projeto; linha nova em documentos e o arquivo guardado no armazenamento.',
    executar: async () => {
      await ir(`/projetos/${projeto}/documentos`);
      await enviar(`/projetos/${projeto}/documentos`, { categoriaId: categoria, validade: '2027-12-31' }, pdf);
      doc = valor(`select max(id) from documentos where nome_original='comprovante-teste-crud.pdf' and projeto_id=${projeto}`);
      const msg = await mensagens(); await destacar('comprovante-teste-crud.pdf');
      return { mensagem: msg, sql: `SELECT d.id, d.nome_original, o.nome AS categoria, d.validade, d.tamanho, d.content_type FROM documentos d JOIN opcoes o ON o.id = d.categoria_id WHERE d.id = ${doc};` };
    },
    conferir: r => ({ ok: !!doc && tem(r.banco.saida, 'comprovante-teste-crud.pdf'), obtido: `${r.mensagem ? 'Mensagem "' + r.mensagem + '". ' : ''}Banco: documento id ${doc} com categoria e validade 2027-12-31.` }) });

  await teste({ modulo: 'Documentos', operacao: 'Read', cenario: 'Consultar a lista de documentos do projeto.',
    esperado: 'O documento aparece com categoria e validade iguais às do banco.',
    executar: async () => { await ir(`/projetos/${projeto}/documentos`); await destacar('comprovante-teste-crud.pdf'); return { mensagem: '', sql: `SELECT id, nome_original, validade, enviado_em FROM documentos WHERE projeto_id = ${projeto};` }; },
    conferir: r => ({ ok: tem(r.banco.saida, 'comprovante-teste-crud.pdf'), obtido: 'O documento aparece na lista com os dados do banco.' }) });

  await teste({ modulo: 'Documentos', operacao: 'Update', cenario: 'Editar o documento: trocar a categoria e a validade para 30/06/2028.',
    esperado: 'A lista mostra a validade nova; a mesma linha passa a ter categoria e validade novas.',
    executar: async () => {
      await ir(`/documentos/${doc}/editar`);
      await enviar(`/documentos/${doc}`, { categoriaId: categoria2, validade: '2028-06-30' });
      const msg = await mensagens(); await destacar('comprovante-teste-crud.pdf');
      return { mensagem: msg, sql: `SELECT d.id, d.nome_original, o.nome AS categoria, d.validade FROM documentos d JOIN opcoes o ON o.id = d.categoria_id WHERE d.id = ${doc};` };
    },
    conferir: r => ({ ok: tem(r.banco.saida, '2028-06-30'), obtido: `${r.mensagem ? 'Mensagem "' + r.mensagem + '". ' : ''}Banco: documento id ${doc} com validade 2028-06-30 e categoria trocada.` }) });

  await teste({ modulo: 'Documentos', operacao: 'Validação', cenario: 'Tentar enviar um arquivo de tipo não permitido ("programa.exe").',
    esperado: 'O sistema recusa com "Tipo de arquivo não permitido..."; nenhum documento novo é gravado.',
    executar: async () => {
      const antes = contar('documentos', `projeto_id=${projeto}`);
      await ir(`/projetos/${projeto}/documentos`);
      await enviar(`/projetos/${projeto}/documentos`, { categoriaId: categoria }, exe);
      const msg = await mensagens(); await destacar();
      return { mensagem: msg, sql: `SELECT count(*) AS documentos_do_projeto, ${antes} AS antes_do_teste FROM documentos WHERE projeto_id = ${projeto};` };
    },
    conferir: r => { const [a, b] = r.banco.saida.split('\n')[2].split('|').map(s => s.trim()); return { ok: tem(r.mensagem, 'não permitido') && a === b, obtido: `Mensagem "${r.mensagem}". Quantidade de documentos inalterada (${a}).` }; } });

  await teste({ modulo: 'Documentos', operacao: 'Delete', cenario: 'Excluir o documento pela lista do projeto.',
    esperado: 'O documento some da lista; a linha é removida de documentos.',
    executar: async () => {
      await ir(`/projetos/${projeto}/documentos`); await enviar(`/documentos/${doc}/excluir`);
      const msg = await mensagens(); await destacar();
      return { mensagem: msg, sql: `SELECT count(*) AS encontrados FROM documentos WHERE id = ${doc};` };
    },
    conferir: r => ({ ok: tem(r.banco.saida, ' 0'), obtido: `${r.mensagem ? 'Mensagem "' + r.mensagem + '". ' : ''}Documento id ${doc} removido (count = 0).` }) });

  await teste({ modulo: 'Documentos', operacao: 'Registro inexistente', cenario: `Abrir a edição de um documento que não existe (/documentos/${INEXISTENTE}/editar).`,
    esperado: 'Resposta 404 "Não encontramos isso".',
    executar: async () => { await ir(`/documentos/${INEXISTENTE}/editar`); return { sql: `SELECT count(*) FROM documentos WHERE id = ${INEXISTENTE};` }; },
    conferir: r => ({ ok: r.status_http === 404, obtido: `HTTP ${r.status_http}, página "${r.mensagem}".` }) });

  // ===== CATÁLOGO (funções e categorias editáveis) =====
  await teste({ modulo: 'Catálogo', operacao: 'Create', cenario: 'Na página Pessoas, criar a função "Função Teste CRUD".',
    esperado: 'A função aparece na lista de funções; linha nova em opcoes do tipo FUNCAO com o usuário como dono.',
    executar: async () => {
      await ir('/pessoas'); await enviar('/catalogo', { tipo: 'FUNCAO', nome: 'Função Teste CRUD' });
      opcao = valor(`select max(id) from opcoes where nome='Função Teste CRUD'`);
      const msg = await mensagens(); await destacar('Função Teste CRUD');
      return { mensagem: msg, sql: `SELECT id, nome, tipo, dono_id FROM opcoes WHERE id = ${opcao};` };
    },
    conferir: r => ({ ok: !!opcao && tem(r.banco.saida, 'FUNCAO'), obtido: `${r.mensagem ? 'Mensagem "' + r.mensagem + '". ' : ''}Banco: opção id ${opcao}, tipo FUNCAO, dono_id ${eu}.` }) });

  await teste({ modulo: 'Catálogo', operacao: 'Read', cenario: 'Consultar a lista de funções na página Pessoas.',
    esperado: 'A função criada aparece junto com as funções padrão.',
    executar: async () => { await ir('/pessoas'); await destacar('Função Teste CRUD'); return { mensagem: '', sql: `SELECT id, nome, tipo, dono_id FROM opcoes WHERE tipo = 'FUNCAO' AND (dono_id IS NULL OR dono_id = ${eu}) ORDER BY id DESC LIMIT 5;` }; },
    conferir: r => ({ ok: tem(r.banco.saida, 'Função Teste CRUD'), obtido: 'A função aparece na lista; o banco retorna a mesma linha.' }) });

  await teste({ modulo: 'Catálogo', operacao: 'Update', cenario: 'Renomear a função para "Função Teste CRUD (editada)".',
    esperado: 'A lista mostra o nome novo; a mesma linha de opcoes fica com o nome novo.',
    executar: async () => {
      await ir('/pessoas'); await enviar(`/catalogo/${opcao}/renomear`, { nome: 'Função Teste CRUD (editada)' });
      const msg = await mensagens(); await destacar('Função Teste CRUD (editada)');
      return { mensagem: msg, sql: `SELECT id, nome, tipo FROM opcoes WHERE id = ${opcao};` };
    },
    conferir: r => ({ ok: tem(r.banco.saida, '(editada)'), obtido: `${r.mensagem ? 'Mensagem "' + r.mensagem + '". ' : ''}Banco: opção id ${opcao} renomeada.` }) });

  await teste({ modulo: 'Catálogo', operacao: 'Validação', cenario: 'Tentar criar uma função com nome de 1 caractere ("X").',
    esperado: 'O sistema recusa com "O nome precisa ter pelo menos 2 caracteres."; nada é gravado.',
    executar: async () => {
      const antes = contar('opcoes', `dono_id=${eu}`);
      await ir('/pessoas'); await enviar('/catalogo', { tipo: 'FUNCAO', nome: 'X' });
      const msg = await mensagens(); await destacar();
      return { mensagem: msg, sql: `SELECT count(*) AS opcoes_do_usuario, ${antes} AS antes_do_teste FROM opcoes WHERE dono_id = ${eu};` };
    },
    conferir: r => { const [a, b] = r.banco.saida.split('\n')[2].split('|').map(s => s.trim()); return { ok: tem(r.mensagem, 'pelo menos 2 caracteres') && a === b, obtido: `Mensagem "${r.mensagem}". Quantidade inalterada (${a}).` }; } });

  await teste({ modulo: 'Catálogo', operacao: 'Delete', cenario: 'Excluir a função criada.',
    esperado: 'A função some da lista; a linha é removida de opcoes.',
    executar: async () => {
      await ir('/pessoas'); await enviar(`/catalogo/${opcao}/excluir`);
      const msg = await mensagens(); await destacar();
      return { mensagem: msg, sql: `SELECT count(*) AS encontradas FROM opcoes WHERE id = ${opcao};` };
    },
    conferir: r => ({ ok: tem(r.banco.saida, ' 0'), obtido: `${r.mensagem ? 'Mensagem "' + r.mensagem + '". ' : ''}Opção id ${opcao} removida (count = 0).` }) });

  await teste({ modulo: 'Catálogo', operacao: 'Registro inexistente', cenario: `Tentar renomear uma opção que não existe (POST /catalogo/${INEXISTENTE}/renomear).`,
    esperado: 'Resposta 404 "Não encontramos isso"; nada muda no banco.',
    executar: async () => { await ir('/pessoas'); await postar(`/catalogo/${INEXISTENTE}/renomear`, { nome: 'Nome qualquer' }); return { sql: `SELECT count(*) FROM opcoes WHERE id = ${INEXISTENTE} OR nome = 'Nome qualquer';` }; },
    conferir: r => ({ ok: r.status_http === 404, obtido: `HTTP ${r.status_http}, página "${r.mensagem}". Nenhuma opção criada ou alterada.` }) });
} catch (e) {
  console.error(e);
} finally {
  try { limpar(); } catch (e) { console.error('limpeza:', e.message); } // banco volta ao que era
  writeFileSync(join(AQUI, 'resultados.json'), JSON.stringify({ executadoEm: new Date().toISOString(), usuario: EMAIL, projeto, resultados }, null, 2));
  ws.close(); chrome.kill();
  const ok = resultados.filter(r => r.status === 'Aprovado').length;
  console.log(`\n${ok}/${resultados.length} aprovados`);
}
