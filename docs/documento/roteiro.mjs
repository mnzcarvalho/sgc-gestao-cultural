// Roteiro dos prints do Manual do Usuário (ordem dos fluxos de tarefa).
export default async function ({ ir, marcar, foto, entrar, idProjeto, avaliar, rolar, espera }) {
  // Visitante
  await ir('/inicio');
  await marcar([['.topo-publico a[href$="/cadastro"]', 1], ['.topo-publico a[href$="/login"]', 2]]);
  await foto('m01-inicio');
  await ir('/cadastro');
  await marcar([['texto:Nome', 1], ['texto:E-mail', 2], ['texto:Senha', 3], ['button[type=submit]', 4]]);
  await foto('m02-cadastro');
  await ir('/login');
  await marcar([['[name=username]', 1], ['[name=password]', 2], ['button[type=submit]', 3]]);
  await foto('m03-login');

  // Usuária de demonstração
  await entrar('teste1@sgc.com');
  await ir('/');
  await marcar([['.menu nav', 1, 'd'], ['main h2', 2]]);
  await foto('m04-home');

  await ir('/projetos');
  await marcar([['texto:Novo projeto', 1]]);
  await foto('m05-projetos');
  await ir('/projetos/novo');
  await marcar([['texto:Nome', 1], ['[name=descricao]', 2], ['texto:Prazo final', 3], ['main button[type=submit]', 4]]);
  await foto('m06-projeto-novo');

  const id = await idProjeto('Frevo');
  console.log('projeto', id);
  await ir('/projetos/' + id);
  await marcar([['main a[href$="/tarefas"]', 1, 'c'], ['main a[href$="/orcamento"]', 2, 'c'], ['main a[href$="/ficha-tecnica"]', 3, 'c'], ['main a[href$="/editais"]', 4, 'c'], ['main a[href$="/documentos"]', 5, 'c']]);
  await foto('m07-projeto');
  await rolar('[name=email]');
  await marcar([['[name=email]', 1], ['[name=papel]', 2], ['texto:Convidar', 3], ['[name=contatoId]', 4], ['texto:Colocar na equipe', 5]]);
  await foto('m08-equipe');

  const idDoc = await idProjeto('Documentário');
  await ir(`/projetos/${idDoc}/tarefas`);
  await marcar([['texto:+ Nova tarefa', 1], ['.quadro article, .quadro li, .quadro .cartao-tarefa', 2, 'd']]);
  await foto('m09-tarefas');

  await ir(`/projetos/${id}/documentos`);
  await marcar([['[name=donoId]', 1], ['[name=categoriaId]', 2], ['[name=validade]', 3], ['[name=arquivo]', 4], ['main button[type=submit]', 5]]);
  await foto('m10-documentos');

  await ir(`/projetos/${id}/editais`);
  const edital = await avaliar(`(() => { const a = document.querySelector('main a[href^="/editais/"]'); return a ? a.getAttribute('href') : null; })()`);
  await marcar([['texto:Novo edital', 1]]);
  await foto('m11-editais-projeto');
  if (edital) { await ir(edital); await marcar([['[name=status]', 1], ['[name=proximaEtapa]', 2], ['[name=proximaData]', 3]]); await foto('m12-edital'); }

  await ir('/editais-pe');
  await marcar([['[name=q]', 1], ['[name=mecanismo]', 2], ['texto:Filtrar', 3]]);
  await foto('m13-editais-pe');

  await ir(`/projetos/${id}/orcamento`);
  await marcar([['[name=limite]', 1], ['texto:Baixar planilha (CSV)', 2]]);
  await foto('m14-orcamento');

  await ir(`/projetos/${id}/ficha-tecnica`);
  await foto('m15-ficha-tecnica');

  await ir('/pessoas');
  await marcar([['a[href$="/contatos/novo"]', 1, 'c']]);
  await foto('m16-pessoas');

  // Mensagens de exemplo no chat do projeto (contas fictícias de demonstração), só se ainda não houver
  const enviarMsg = texto => avaliar(`(async () => {
    const t = document.querySelector('meta[name=csrf]').content, h = document.querySelector('meta[name=csrf-cabecalho]').content;
    const r = await fetch(location.pathname, { method: 'POST', headers: { [h]: t, 'X-SGC-Script': '1' }, body: new URLSearchParams({ texto: ${JSON.stringify(texto)} }) });
    return r.status; })()`);
  await ir(`/chat/projetos/${id}`);
  const vazio = await avaliar(`!document.querySelector('.msg-chat')`);
  if (vazio) {
    await enviarMsg('Pessoal, a passagem de som do palco do Marco Zero ficou para sexta às 16h.');
    await entrar('teste2@sgc.com');
    await ir(`/chat/projetos/${id}`);
    await enviarMsg('Combinado! Levo a orquestra completa. Precisa de mais alguma coisa?');
    await entrar('teste1@sgc.com');
    await ir(`/chat/projetos/${id}`);
    await enviarMsg('Só a ficha técnica atualizada. Obrigada, Rafael!');
    await ir(`/chat/projetos/${id}`);
  }
  await marcar([['.chat-lista', 1, 'd'], ['.chat-envio textarea', 2], ['.chat-envio button', 3]]);
  await foto('m17-chat');

  await ir('/historico');
  await foto('m18-historico');
  await ir('/conta');
  await foto('m19-conta');
}
