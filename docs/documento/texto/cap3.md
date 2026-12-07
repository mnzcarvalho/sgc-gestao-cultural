@capitulo 3 DOCUMENTO DE ESPECIFICAÇÃO DE MODELAGEM (DEM)

Este capítulo apresenta a modelagem do SGC em três visões: a de dados, que descreve o que é guardado no banco; a comportamental, que mostra como o sistema reage às ações das pessoas ao longo do tempo; e a estrutural, que mostra como as partes do software se organizam. Todos os diagramas foram feitos a partir do código-fonte da versão entregue.

## 3.1 MODELAGEM DE DADOS

### 3.1.1 Entidade-relacionamento

O banco de dados do SGC tem 18 tabelas. A entidade central é projetos, ligada às pessoas por duas tabelas diferentes: participacoes, que registra quem tem acesso ao sistema e com qual papel (Criador, Gerente ou Colaborador), e integrantes, que registra quem aparece na equipe, seja um usuário com login, seja uma pessoa da agenda (contatos). Essa separação permite que um músico sem conta no sistema faça parte da equipe e tenha documentos guardados sem receber acesso ao projeto. Documentos, editais, tarefas, itens de orçamento, eventos do histórico e mensagens pertencem sempre a um projeto. As tabelas editais_publicos, editais_salvos e sincronizacoes_editais guardam o catálogo de editais trazido dos Mapas Culturais de Pernambuco, independente dos projetos. A Figura 1 mostra o diagrama.

!figura figuras/er.png | Diagrama de Entidade-Relacionamento do SGC | 16

### 3.1.2 Dicionário de dados

O dicionário de dados a seguir foi extraído do próprio banco PostgreSQL, consultando o catálogo information_schema, e descreve cada tabela com suas colunas. Na coluna Restrições, PK indica chave primária, FK indica chave estrangeira (com a tabela referenciada), UNIQUE indica valor único e NOT NULL indica preenchimento obrigatório. As chaves primárias id são geradas automaticamente pelo banco. Nenhuma coluna tem valor padrão definido no banco: os valores iniciais são atribuídos pela aplicação.

!dicionario

## 3.2 MODELAGEM COMPORTAMENTAL

### 3.2.1 Diagrama de sequência

O diagrama de sequência mostra a troca de mensagens entre os objetos ao longo do tempo para realizar um caso de uso. A Figura 2 representa a entrada no sistema: o navegador envia o formulário com o token CSRF, o filtro do Spring Security usa o UserDetailsService definido em SecurityConfig para buscar o usuário pelo e-mail, o BCryptPasswordEncoder compara a senha digitada com o hash guardado e, em caso de sucesso, a sessão é criada e a pessoa é levada para a Home; em caso de falha, volta para /login?error com o aviso de dados incorretos.

!figura figuras/seq-login.png | Diagrama de sequência da entrada no sistema | 15

A Figura 3 representa o envio de uma mensagem no chat do projeto. O ChatController recebe o texto, o ChatService confere se a pessoa participa do projeto e valida o tamanho da mensagem, o MensagemRepository grava a mensagem e o navegador é redirecionado de volta à conversa. Enquanto a conversa está aberta, o script da página pergunta ao servidor a cada 4 segundos se há mensagens com identificador maior que o último exibido e acrescenta apenas as novas, marcando-as como lidas.

!figura figuras/seq-chat.png | Diagrama de sequência do envio de mensagem no chat | 15

### 3.2.2 Diagrama de estados

O diagrama de estados mostra as situações pelas quais um objeto passa durante sua vida e os eventos que causam as mudanças. A Figura 4 mostra os estados de uma tarefa no quadro: ela nasce em A fazer e pode ser levada para qualquer outra coluna, pelos botões ou arrastando o cartão. Ao chegar em Feito, a data de conclusão é registrada e o progresso do projeto é recalculado; ao ser reaberta, essa data é apagada. A tarefa pode ser excluída em qualquer coluna.

!figura figuras/estados-tarefa.png | Diagrama de estados da tarefa | 12

A Figura 5 mostra os estados do acompanhamento de um edital, que seguem as fases dos editais de fomento previstas no Decreto nº 11.453/2023: interesse, preparação, inscrição, resultado (com os desvios em recurso, suplente e não contemplado), execução, prestação de contas e conclusão.

!figura figuras/estados-edital.png | Diagrama de estados do acompanhamento do edital | 15

## 3.3 MODELAGEM ESTRUTURAL

### 3.3.1 Diagrama de caso de uso

O diagrama de casos de uso apresenta o que cada ator pode fazer no sistema. O Visitante conhece o SGC pelas páginas públicas e cria sua conta. O Usuário autenticado tem acesso aos casos de uso comuns (UC03 a UC12). O Criador ou Gerente de um projeto é uma especialização do usuário autenticado e tem, além desses, os casos de uso de gestão (UC13 a UC18). O caso UC19, de sincronização dos editais públicos, é disparado pelo agendador do sistema e consulta o Mapa Cultural de Pernambuco, ator externo. A Figura 6 apresenta o diagrama.

!figura figuras/casos-uso.png | Diagrama de casos de uso do SGC | 16

### 3.3.2 Diagrama de classes

O diagrama de classes da Figura 7 mostra as principais entidades do domínio, seus atributos, os tipos enumerados e as associações com suas multiplicidades. As classes correspondem às entidades JPA do pacote br.edu.aesa.sgc e espelham as tabelas do diagrama entidade-relacionamento.

!figura figuras/classes.png | Diagrama de classes do domínio | 16

### 3.3.3 Diagrama de componentes

O diagrama de componentes da Figura 8 mostra os módulos do sistema e as dependências entre eles. Cada módulo corresponde a um pacote Java organizado por funcionalidade (projeto, documento, edital, tarefa, orçamento, chat, editais de PE e outros), com seus controladores, serviços e repositórios. O módulo de configuração reúne a segurança, o tratamento de erros e os dados globais das telas.

!figura figuras/componentes.png | Diagrama de componentes | 16

### 3.3.4 Diagrama de arquitetura

A Figura 9 mostra a arquitetura de implantação: o navegador da pessoa acessa o servidor Spring Boot por HTTP; o servidor monta as páginas com Thymeleaf, guarda os dados no PostgreSQL por meio do Hibernate, grava os arquivos enviados em uma pasta do servidor e consulta periodicamente a API pública dos Mapas Culturais de Pernambuco, Paulista e Petrolina.

!figura figuras/arquitetura.png | Diagrama de arquitetura | 16

## 3.4 MAPEAMENTO OBJETO-RELACIONAL (ORM)

O mapeamento entre as classes Java e as tabelas é feito com a especificação JPA (Jakarta Persistence) implementada pelo Hibernate, por meio do Spring Data JPA. Cada entidade é uma classe anotada com @Entity e @Table, cujo identificador usa @Id com @GeneratedValue(strategy = GenerationType.IDENTITY), deixando a geração da chave para o banco. Os relacionamentos usam @ManyToOne e @OneToMany; quando uma tela precisa dos dados relacionados, as consultas usam join fetch para trazê-los em uma única ida ao banco, evitando o problema de várias consultas em sequência (N+1). Listas simples, como os documentos exigidos por um edital, usam @ElementCollection com @OrderColumn, gerando a tabela edital_documentos_exigidos com a coluna posicao. As funções de um integrante usam @ManyToMany, gerando a tabela integrante_funcoes. Os tipos enumerados (papel, situação da tarefa, etapa do orçamento, situação do edital) são gravados como texto com @Enumerated(EnumType.STRING), o que mantém o banco legível e evita erros se a ordem do enum mudar.

As restrições de unicidade compostas são declaradas na própria entidade com @UniqueConstraint: uma pessoa não recebe duas vezes o mesmo papel no mesmo projeto (participacoes), um edital público não é salvo duas vezes pela mesma pessoa (editais_salvos) e cada pessoa tem um único registro de leitura por conversa (leituras_chat). O acesso aos dados é feito por interfaces que estendem JpaRepository, nas quais o Spring gera as consultas a partir do nome do método (por exemplo, findByEmail) ou de consultas JPQL declaradas com @Query. Na versão atual o esquema do banco é criado e ajustado pelo próprio Hibernate (spring.jpa.hibernate.ddl-auto=update); para produção com muitos usuários, recomenda-se adotar uma ferramenta de migração como o Flyway.

## 3.5 BPMN (BUSINESS PROCESS MODEL AND NOTATION)

A Figura 10 modela, em BPMN, o processo principal que o SGC apoia: a preparação de um projeto para um edital. O processo tem três raias. O Produtor encontra o edital (no catálogo de editais de PE ou cadastrando manualmente), leva-o para o projeto, monta a equipe, distribui as tarefas e o orçamento. A Equipe envia seus documentos e executa as tarefas. O SGC confere automaticamente os documentos exigidos, gera os alertas de vencimento e prazo e, quando tudo está completo, o produtor faz a inscrição no órgão e atualiza o acompanhamento até o resultado, a execução e a prestação de contas.

!figura figuras/bpmn.png | Processo de preparação de um projeto para um edital (BPMN) | 16
