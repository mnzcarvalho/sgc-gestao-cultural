// Descrições do dicionário de dados (seção 3.1.2). As colunas, tipos e restrições vêm de esquema.tsv.
export const tabelas = {
  usuarios: { servico: 'usuario (cadastro, login e conta)', definicao: 'Pessoas com login no sistema.', cols: {
    email: 'E-mail usado para entrar, guardado em minúsculas', nome: 'Nome exibido da pessoa', senha_hash: 'Hash BCrypt da senha (a senha nunca é guardada)',
    link_portfolio: 'Link do portfólio profissional', mini_curriculo: 'Mini currículo usado na ficha técnica', foto: 'Nome do arquivo da foto de perfil' } },
  projetos: { servico: 'projeto', definicao: 'Projetos culturais cadastrados pelos usuários.', cols: {
    descricao: 'Descrição do projeto', nome: 'Nome do projeto', prazo_final: 'Data final prevista do projeto', limite_orcamento: 'Teto de orçamento do edital (R$)' } },
  participacoes: { servico: 'projeto (equipe e papéis)', definicao: 'Papel de acesso de um usuário em um projeto. A combinação projeto, usuário e papel é única.', cols: {
    papel: 'Papel no projeto: CRIADOR, GERENTE ou COLABORADOR', projeto_id: 'Projeto ao qual o papel se refere', usuario_id: 'Usuário que recebe o papel' } },
  integrantes: { servico: 'projeto (equipe)', definicao: 'Pessoas que aparecem na equipe de um projeto: um usuário com login ou uma pessoa da agenda.', cols: {
    contato_id: 'Pessoa da agenda (quando não tem login)', projeto_id: 'Projeto da equipe', usuario_id: 'Usuário com login (quando tem conta)', posicao: 'Ordem da pessoa na equipe' } },
  integrante_funcoes: { servico: 'projeto (equipe)', definicao: 'Funções (ex.: músico, produtor) exercidas por cada integrante.', cols: {
    integrante_id: 'Integrante que exerce a função', opcao_id: 'Função escolhida no catálogo' } },
  contatos: { servico: 'contato (agenda particular)', definicao: 'Pessoas sem login cadastradas na agenda de um usuário, visíveis só para ele.', cols: {
    email: 'E-mail da pessoa', nome: 'Nome da pessoa', observacao: 'Anotação livre do produtor', telefone: 'Telefone de contato',
    dono_id: 'Usuário dono da agenda', link_portfolio: 'Link do portfólio', mini_curriculo: 'Mini currículo para a ficha técnica' } },
  opcoes: { servico: 'catalogo', definicao: 'Funções e categorias de documento, padrão do sistema ou criadas pelo usuário.', cols: {
    nome: 'Nome da opção', tipo: 'FUNCAO ou CATEGORIA_DOC', dono_id: 'Usuário que criou a opção (vazio nas opções padrão)' } },
  documentos: { servico: 'documento', definicao: 'Documentos enviados para as pessoas da equipe de um projeto. O arquivo fica no disco do servidor.', cols: {
    content_type: 'Tipo do arquivo (MIME)', enviado_em: 'Data e hora do envio', nome_armazenado: 'Nome aleatório do arquivo no servidor',
    nome_original: 'Nome do arquivo enviado pela pessoa', tamanho: 'Tamanho do arquivo em bytes', validade: 'Data de validade do documento',
    categoria_id: 'Categoria do documento (RG, CPF etc.)', dono_id: 'Integrante dono do documento', projeto_id: 'Projeto ao qual o documento pertence' } },
  editais: { servico: 'edital', definicao: 'Editais em que um projeto concorre, com o acompanhamento da inscrição.', cols: {
    link: 'Link da página oficial do edital', nome: 'Nome do edital', orgao: 'Órgão responsável', prazo_inscricao: 'Último dia de inscrição',
    projeto_id: 'Projeto inscrito', proxima_data: 'Data do próximo marco', proxima_etapa: 'Nome do próximo marco (ex.: resultado preliminar)',
    status: 'Situação: INTERESSE, PREPARANDO, INSCRITO, EM_RECURSO, CONTEMPLADO, SUPLENTE, NAO_CONTEMPLADO, EM_EXECUCAO, PRESTANDO_CONTAS ou CONCLUIDO' } },
  edital_documentos_exigidos: { servico: 'edital', definicao: 'Lista ordenada de documentos exigidos por um edital do projeto.', cols: {
    edital_id: 'Edital que exige o documento', documento: 'Nome do documento exigido', posicao: 'Ordem do documento na lista' } },
  editais_publicos: { servico: 'editalpe (Editais de Pernambuco)', definicao: 'Editais trazidos automaticamente dos Mapas Culturais. A combinação fonte e id_externo é única.', cols: {
    abrangencia: 'Estadual, Municipal ou Outro', areas: 'Áreas culturais do edital', ativo: 'Se o edital ainda aparece na fonte',
    descoberto_em: 'Quando o sistema viu o edital pela primeira vez', descricao: 'Texto de descrição do edital', fluxo_continuo: 'Se as inscrições não têm data final',
    fonte: 'Mapa de origem (MAPA_PE, MAPA_PAULISTA ou MAPA_PETROLINA)', id_externo: 'Identificador do edital no Mapa Cultural', inscricoes_ate: 'Fim das inscrições',
    inscricoes_desde: 'Início das inscrições', link: 'Página do edital no Mapa Cultural', mecanismo: 'PNAB, Funcultura, Lei Paulo Gustavo ou outro, deduzido do texto',
    municipio: 'Município do edital, quando municipal', orgao: 'Órgão responsável', proponentes: 'Tipos de proponente aceitos', tipo: 'Tipo de oportunidade',
    titulo: 'Título do edital', vagas: 'Quantidade de vagas', valor: 'Valor total ou por proposta (R$)', visto_em: 'Última vez que o edital apareceu na fonte' } },
  editais_salvos: { servico: 'editalpe', definicao: 'Editais públicos salvos por um usuário para acompanhar.', cols: {
    salvo_em: 'Quando o edital foi salvo', edital_id: 'Edital público salvo', usuario_id: 'Usuário que salvou' } },
  sincronizacoes_editais: { servico: 'editalpe', definicao: 'Registro de cada busca feita nos Mapas Culturais.', cols: {
    fonte: 'Código da fonte consultada', mensagem: 'Mensagem de erro, se a busca falhou', nome_fonte: 'Nome da fonte para exibição',
    novos: 'Quantidade de editais novos', quando: 'Data e hora da busca', recebidos: 'Quantidade de editais recebidos', sucesso: 'Se a busca deu certo' } },
  tarefas: { servico: 'tarefa', definicao: 'Tarefas do quadro de cada projeto.', cols: {
    concluida_em: 'Quando a tarefa foi para Feito', criada_em: 'Quando a tarefa foi criada', descricao: 'Detalhes da tarefa', posicao: 'Ordem do cartão na coluna',
    prazo: 'Data limite da tarefa', status: 'Coluna: A_FAZER, FAZENDO ou FEITO', titulo: 'Título da tarefa', autor_id: 'Usuário que criou a tarefa',
    projeto_id: 'Projeto da tarefa', responsavel_id: 'Integrante responsável' } },
  itens_orcamento: { servico: 'orcamento', definicao: 'Itens da planilha orçamentária do projeto.', cols: {
    descricao: 'Descrição do item', etapa: 'PRE_PRODUCAO, PRODUCAO, DIVULGACAO, POS_PRODUCAO, ADMINISTRATIVO ou TRIBUTOS', justificativa: 'Justificativa do gasto',
    posicao: 'Ordem do item na etapa', quantidade: 'Quantidade', referencia_preco: 'Fonte do preço de referência', unidade: 'Unidade (diária, cachê, serviço...)',
    valor_unitario: 'Valor unitário (R$)', projeto_id: 'Projeto do orçamento' } },
  eventos: { servico: 'historico', definicao: 'Eventos registrados no histórico dos projetos.', cols: {
    descricao: 'Texto do evento', quando: 'Data e hora do evento', visibilidade: 'Quem vê: TODOS, GESTORES ou AUTOR', autor_id: 'Usuário que fez a ação', projeto_id: 'Projeto do evento' } },
  mensagens: { servico: 'chat', definicao: 'Mensagens do chat. Ou tem projeto (chat do projeto) ou tem destinatário (chat pessoal).', cols: {
    quando: 'Data e hora do envio', texto: 'Texto da mensagem', destinatario_id: 'Destinatário (chat pessoal)', projeto_id: 'Projeto (chat do projeto)', remetente_id: 'Quem enviou' } },
  leituras_chat: { servico: 'chat', definicao: 'Última mensagem lida por usuário em cada conversa, para contar as não lidas. A combinação usuário, projeto e parceiro é única.', cols: {
    parceiro_id: 'Outra pessoa da conversa pessoal', projeto_id: 'Projeto da conversa', ultima_lida: 'Identificador da última mensagem lida', usuario_id: 'Usuário leitor' } },
};
export const ordem = ['usuarios', 'projetos', 'participacoes', 'integrantes', 'integrante_funcoes', 'contatos', 'opcoes', 'documentos', 'editais',
  'edital_documentos_exigidos', 'editais_publicos', 'editais_salvos', 'sincronizacoes_editais', 'tarefas', 'itens_orcamento', 'eventos', 'mensagens', 'leituras_chat'];
