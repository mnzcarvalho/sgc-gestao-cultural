# SGC - Sistema de Gestão Cultural

## Quem é o usuário
Eduardo Menezes Carvalho, **iniciante em programação**. Explique em português, com palavras simples, e faça uma coisa pequena por vez. Não faça perguntas técnicas avançadas: escolha o caminho mais simples e diga o que escolheu.

## O projeto
Plataforma web (SaaS) para **artistas independentes e produtores culturais de Pernambuco**. O foco da v1 é **organizar equipes de forma fácil e customizável**, e cadastrar editais (inspiração: prosas.com.br, só a parte de editais).

É um trabalho acadêmico da AESA-CESA (Análise e Desenvolvimento de Sistemas), disciplinas PDSOB/PDSCOB, orientador Prof. Dennys Cavalcanti Carvalho. **Projeto individual, entrega até o fim de 2026.** O código e o relatório técnico (ABNT) são feitos **em paralelo**, um requisito por vez.

## Decisões já tomadas
- **Stack:** Java 21, Spring Boot 3.3, Spring Security, Spring Data JPA, Thymeleaf (telas geradas pelo servidor, sem React), PostgreSQL. Testes com JUnit (H2 só nos testes).
- **Editais:** cadastro **manual** (nome, prazo, lista de documentos exigidos). Sem leitura de PDF por IA e sem busca automática na v1.
- **Login:** todos os colaboradores têm login e senha.
- **Visibilidade (SaaS):** cada pessoa vê **apenas os projetos em que participa**. Isso deve ser garantido em toda consulta e coberto por teste.
- **Alertas** de prazos e documentos a vencer aparecem no painel (e-mail fica para depois).
- **Documentos enviados:** arquivos em pasta no servidor, dados no banco.

## Papéis e permissões (por projeto)
- **Criador:** edita qualquer informação do projeto.
- **Gerente:** adiciona e remove documentos de todos.
- **Colaborador:** envia, edita e exclui apenas os próprios documentos.
- A mesma pessoa pode ter **papéis diferentes no mesmo projeto**, mas não o mesmo papel duas vezes.

## Requisitos (resumo, IDs do DDE)
RF-01 cadastro/login; RF-02 projetos; RF-03 adicionar pessoas já cadastradas; RF-04 vários papéis para a mesma pessoa; RF-05 documentos por pessoa; RF-06 permissões por papel; RF-07 cadastro de editais; RF-08 conferir documentos exigidos; RF-09 alertas; RF-10 duplicar projetos e equipes.
Não funcionais: resposta em menos de 0,5 s (confirmar em quais operações) e testes unitários nas funcionalidades principais.
**Fora da v1:** IA, busca automática de editais, financeiro, app móvel, e-mail/WhatsApp.

## Estado atual (16/11/2026)
**O código da v1 está completo e testado (306 testes passando).** Decidiu-se fazer **todo o código primeiro e a documentação (relatório) depois**, para não reescrever o relatório a cada mudança. O relatório ainda NÃO foi escrito além do rascunho `DDE_SGC_v1.md`.

Funcionalidades prontas (pacotes em `sgc/src/main/java/br/edu/aesa/sgc/`):
- **usuario**: cadastro, login (e-mail + senha BCrypt), Minha conta (trocar nome e senha).
- **projeto**: criar, listar, ver, editar (só Criador); equipe (adicionar pessoa já cadastrada por e-mail com papel Gerente/Colaborador, vários papéis por pessoa, remover papel; só o Criador mexe na equipe); página Pessoas (só quem divide projeto com você).
- **documento**: upload (até 10 MB; pdf, png, jpg, doc(x), odt, xls(x), txt) para a pasta `uploads/`; cada documento pertence a uma pessoa, tem tipo e validade opcional. Criador e Gerente veem/mexem em todos; Colaborador só nos próprios.
- **edital**: cadastro manual por projeto (nome, órgão, prazo, link, documentos exigidos), conferência automática contra os documentos enviados (OK / vence antes do prazo / faltando); só Criador e Gerente cadastram e conferem.
- **alerta**: Home mostra documentos vencidos/a vencer (30 dias), editais e prazos finais de projeto, respeitando quem vê o quê.
- **duplicacao**: duplicar projeto (opções: copiar equipe e editais; documentos nunca são copiados; quem duplica vira Criador, o criador antigo vira Gerente).
- **historico**: registra eventos dos projetos; eventos de documentos são "restritos" (só gestores e o autor veem).
- Layout: menu lateral (Home, Projetos, Pessoas, Histórico, Minha conta) em `templates/fragments/layout.html` e `static/css/sgc.css`.
- Visual "caderno de programa": papel quente, menu escuro, títulos em serifa (Fraunces), texto em Geist, rótulos em Geist Mono (Google Fonts, com fontes do sistema como reserva), um só acento (vermelho-urucum). Login, cadastro e erro usam `templates/fragments/entrada.html` (cartaz à esquerda). Movimento só em CSS, seguindo emilkowalski/skills: entrada curta da página, pressão nos botões, hover só em mouse, e versão reduzida para quem pede menos movimento.

**Atualização (16/11/2026, 2ª rodada) — o Eduardo pediu pessoas sem cadastro, funções e categorias editáveis:**
- **Agenda particular** (`contato/`): pessoas SEM login e SEM acesso, cadastradas por um produtor, que só ele vê (página Pessoas). Ele as coloca nos projetos (`Integrante` com `contato`) e envia os documentos em nome delas (recebidos por e-mail/WhatsApp). Documentos e eventos de histórico dessas pessoas são visíveis só para quem as cadastrou (`Visibilidade.AUTOR`); gerentes e colaboradores do projeto não os veem. Para colaborar de verdade, a pessoa se cadastra e o Criador a convida pelo e-mail.
- **`Integrante`** (projeto): toda pessoa na equipe (com login = ligada a `Usuario` e a `Participacao`; sem login = ligada a `Contato`). Documentos pertencem ao `Integrante`. Funções (Cinegrafista, Direção geral, Músico...) ficam no integrante, por projeto.
- **Catálogo** (`catalogo/`, `Opcao`): funções e categorias de documento; as padrão (dono nulo) são criadas por `CatalogoInicial` e ninguém altera; cada pessoa cria/renomeia/apaga as suas (nome único sem diferenciar acento/maiúscula; opção em uso não apaga). O gerente também escolhe as opções criadas pelo criador do projeto. `Documento.tipo` virou `categoria` (FK); `getTipo()` devolve o nome e a conferência de editais continua comparando pelo nome.
- Prazos passados são recusados ao criar projeto/edital (ao editar vale a data já gravada). Correções de robustez: limites de coluna iguais aos do formulário, login sem diferenciar maiúsculas, tratamento global de erros (`TratamentoDeErros`: arquivo grande, parâmetro inválido), arquivo só apagado após o commit, tipo do arquivo pela extensão, cookie de sessão seguro, alertas de vencidos só até 90 dias.
- Dentro dos testes: `TestesApoio` tem atalhos; tests web usam `projetos.flush()` (não `saveAndFlush`, que faz merge e deixa objetos sem id).
- **Pendências conhecidas** (não feitas): limite de tentativas de login; mensagem genérica na equipe (hoje revela se o e-mail existe); migrações de banco (Flyway) e perfil de produção; funcionalidades sugeridas: arquivar projeto, status do projeto/edital, busca e filtros, recuperar senha, tarefas/cronograma, exportar equipe/checklist.
- Se o banco de dev estiver antigo: as tabelas `documentos` e `eventos` mudaram de formato (apague-as; o Hibernate recria) e é preciso criar linhas em `integrantes` para as participações já existentes.

Regra de ouro (SaaS): quem não participa de um projeto recebe 404 em tudo que é dele (ver, editar, documentos, editais, equipe, duplicar). Há testes para isso em cada módulo.

**Como rodar** (Windows): JDK 21 em `C:\Program Files\Eclipse Adoptium\jdk-21.0.13.9-hotspot` (`JAVA_HOME`), Maven do IntelliJ (`...\IntelliJ IDEA 2026.1.1\plugins\maven\lib\maven3\bin` no PATH). PostgreSQL 16 local (serviço `postgresql-x64-16`, banco `sgc`, usuário/senha de desenvolvimento no `application.properties`, sobrescritos por `SGC_DB_URL`, `SGC_DB_USUARIO`, `SGC_DB_SENHA`).
- Testes: `cd sgc` e `mvn test` (usam H2 em memória, não precisam do PostgreSQL).
- Sistema: `cd sgc` e `mvn spring-boot:run`, depois abrir http://localhost:8080.

**Decisões tomadas pelo Claude (podem ser mudadas):** editais pertencem a um projeto (não há catálogo global); só Criador/Gerente cuidam de editais e documentos de todos; só o Criador mexe na equipe; a conferência usa o prazo do edital como data de referência da validade do documento; histórico guarda os 100 mais recentes na tela. Telas em HTML + CSS próprio; um script pequeno (static/js/sgc.js, sem bibliotecas) melhora arrastar, filtros e cópia, mas tudo funciona sem ele.

**Falta / ideias para depois da v1:** relatório técnico completo (DDE, ERS, DEM, DEI, documentação técnica, manual, referências, apêndice), wireframes/mockups, migrações de banco (hoje `ddl-auto=update`), medir o requisito de resposta < 0,5 s, e-mail de alertas.

- `DDE_SGC_v1.md` é o rascunho da seção 1 do relatório. Os itens marcados **[CONFIRMAR]** dependem do Eduardo.
- O modelo do relatório está em `Template PDSOB_PDSCOB 2026 - AESA-CESA.docx` (seções: DDE, ERS, DEM, DEI, documentação técnica, manual, referências, apêndice).

## Regras do relatório (ABNT)
Fonte Arial ou Times 12; espaçamento 1,5; margens 3 cm (superior e esquerda) e 2 cm (inferior e direita); recuo de 1,25 cm; texto justificado. Títulos: seção primária em MAIÚSCULAS e negrito, secundária em MAIÚSCULAS sem negrito. Figuras com "Figura X - Título" acima e "Fonte: Autoria própria (2026)" abaixo, tamanho 10, centralizadas.

## Como trabalhar
1. Para cada requisito: especificar no relatório (ERS), modelar se preciso (DEM), implementar com teste, e atualizar o relatório.
2. Não invente dados nem fontes na justificativa: use fontes reais e marque o que precisa ser confirmado.
3. Ao terminar cada fatia, diga em poucas linhas o que mudou e como o Eduardo pode testar.


## Novembro de 2026: features novas (branch features-projeto-editais)

- **Tarefas** (`tarefa/`): quadro por projeto, posição gravada ao arrastar (`POST /tarefas/{id}/mover` com cabeçalho `X-SGC-Script` responde 204). Toda a equipe com login move; editar/excluir só autor ou gestor. Responsável pode ser contato da agenda (só o dono vê o nome).
- **Ordem da equipe**: `Integrante.posicao`; gestores reordenam; contatos de agendas alheias ficam no lugar.
- **Editais de PE** (`editalpe/`): busca na API pública do Mapas Culturais (`/api/opportunity/find`) a cada 6 h (`sgc.editais-pe.intervalo-horas`) e 20 s após subir; `sgc.editais-pe.ativo=false` desliga (os testes fazem isso). Prosas não é consultado: o robots.txt proíbe robôs. Mecanismo/abrangência/município são deduzidos do texto (`Classificacao`). `hasEndDate=false` ou fim em 2100+ = fluxo contínuo.
- **Acompanhamento do edital**: `Edital.status`, `proximaEtapa`, `proximaData`; prazo de inscrição para de alertar depois de inscrito. Kits de habilitação em `KitsHabilitacao` usam os nomes das categorias padrão (o `CatalogoInicial` agora cria as que faltam por nome).
- **Orçamento** (`orcamento/`): itens por etapa, valores em BigDecimal lidos no formato brasileiro, teto no `Projeto.limiteOrcamento`, CSV com BOM e `;`. Duplicar copia.
- **Ficha técnica**: mini currículo e portfólio em `Usuario` e `Contato`.
- Pesquisa de referência (Prosas, Mapas Culturais, modelos PNAB): próximas features sugeridas são plano de trabalho/metas, relatório de objeto com evidências, execução financeira (despesas x orçado) e modelos de declarações.
