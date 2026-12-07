@capitulo 5 DOCUMENTAÇÃO TÉCNICA

## 5.1 ARQUITETURA DO SISTEMA

O SGC adota uma arquitetura monolítica em camadas, seguindo o padrão MVC (Model-View-Controller) do Spring MVC com renderização das páginas no servidor. Todo o sistema é uma única aplicação Spring Boot, empacotada em um arquivo JAR com servidor Tomcat embutido, que recebe as requisições do navegador, aplica as regras de negócio, acessa o banco PostgreSQL e devolve páginas HTML prontas, montadas com Thymeleaf. A escolha do monólito foi deliberada: para um projeto individual, com um único banco e um público ainda pequeno, ele é mais simples de desenvolver, testar e implantar do que microsserviços, sem impedir uma separação futura, já que o código está dividido em módulos por funcionalidade. O Diagrama de Arquitetura (Figura 9, seção 3.3.4) e o Diagrama de Componentes (Figura 8, seção 3.3.3) representam essa estrutura.

O JavaScript tem papel de melhoria progressiva: todas as ações funcionam com formulários HTML comuns, e o script sgc.js apenas acrescenta arrastar e soltar, filtros instantâneos e a atualização automática do chat. O sistema também se comunica com um serviço externo, a API pública dos Mapas Culturais de Pernambuco, consultada por uma tarefa agendada a cada 6 horas.

### 5.1.1 Segmentação da arquitetura

O código é organizado primeiro por funcionalidade (pacotes projeto, documento, edital, tarefa, orcamento, chat, editalpe etc.) e, dentro de cada pacote, por camada. As responsabilidades estão separadas assim:

- **Apresentação (Controller e templates):** as classes terminadas em Controller recebem as requisições HTTP, leem os parâmetros, chamam o serviço e escolhem a página Thymeleaf ou o redirecionamento. Não contêm regra de negócio. Os templates HTML ficam em resources/templates, com fragmentos reaproveitados (layout.html, publico.html, entrada.html).
- **Aplicação e domínio (Service e entidades):** as classes terminadas em Service concentram as regras de negócio, como quem pode editar um projeto, a conferência de documentos e a validação das mensagens do chat, e controlam as transações com @Transactional. As entidades, como Projeto, Edital e Tarefa, guardam o estado e regras do próprio objeto (por exemplo, Projeto.ehGestor(), Projeto.adicionarPessoa() e SituacaoPrazo.de()).
- **Persistência (Repository):** interfaces que estendem JpaRepository fazem o acesso ao banco. O Spring gera a implementação em tempo de execução.
- **Infraestrutura e configuração:** o pacote config reúne a segurança (SecurityConfig), o tratamento global de erros (TratamentoDeErros), os dados comuns a todas as telas (DadosGlobais) e o relógio do sistema (RelogioConfig). A classe ArmazenamentoDeArquivos isola a gravação dos arquivos em disco, e FonteMapaCultural isola a chamada HTTP à API externa.

A comunicação é sempre de cima para baixo: o Controller chama o Service, que chama o Repository. Um Service pode chamar outro Service (por exemplo, ChatService usa ProjetoService para verificar a participação), mas nunca um Controller.

## 5.2 TECNOLOGIAS UTILIZADAS

### 5.2.1 Frontend

!tabela Tecnologias do frontend
| Tecnologia | Versão | Uso no projeto |
| HTML5 | — | Estrutura das páginas, com formulários e elementos semânticos |
| CSS3 | — | Folha de estilos própria (sgc.css, cerca de 1.400 linhas), com variáveis CSS, layout em grid e flexbox, responsividade e animações; sem framework de CSS |
| JavaScript | ES2020 | Script próprio (sgc.js, cerca de 700 linhas), sem bibliotecas: arrastar e soltar das tarefas e da equipe, filtros, seletor de funções com busca e atualização do chat |
| Thymeleaf | 3.1.2 | Motor de templates que monta as páginas no servidor, com fragmentos e proteção automática contra injeção de HTML |
| Google Fonts | — | Fontes Fraunces (títulos), Geist (texto) e Geist Mono (rótulos) |

### 5.2.2 Backend

!tabela Tecnologias do backend
| Tecnologia | Versão | Uso no projeto |
| Java (OpenJDK) | 21 LTS | Linguagem do servidor; uso de records, switch expressions e text blocks |
| Spring Boot | 3.3.5 | Base da aplicação, configuração automática e servidor Tomcat embutido |
| Spring MVC | 6.1 | Controladores, rotas e ligação dos formulários |
| Spring Security | 6.3.4 | Login por formulário, sessão, CSRF e BCrypt |
| Spring Data JPA / Hibernate | 6.5.3 | Mapeamento objeto-relacional e repositórios |
| Jakarta Bean Validation | 3.0 | Validação dos formulários (@NotBlank, @Size, @Email) |
| Jackson | 2.17 | Leitura do JSON devolvido pela API dos Mapas Culturais |
| java.net.http.HttpClient | Java 21 | Chamadas HTTP à API dos Mapas Culturais |
| Maven | 3.9 | Compilação, dependências e execução dos testes |
| JUnit 5 e MockMvc | 5.10 | Testes automatizados das regras e das páginas |

### 5.2.3 Banco de dados

O sistema usa o SGBD PostgreSQL 16 em desenvolvimento e produção, acessado pelo driver JDBC 42.7.4. O mapeamento objeto-relacional é feito pelo Hibernate 6.5 por meio do Spring Data JPA, conforme a seção 3.4. Nos testes automatizados é usado o banco H2 2.2 em memória, o que permite rodar os 406 testes sem instalar o PostgreSQL. Os arquivos enviados não ficam no banco: são gravados em uma pasta do servidor (uploads), com nome aleatório, e o banco guarda apenas o nome original, o tipo, o tamanho e o nome armazenado.

### 5.2.4 Ferramentas de apoio

!tabela Ferramentas de apoio
| Ferramenta | Versão | Uso |
| Git e GitHub | 2.52 | Controle de versão e repositório público do código |
| Visual Studio Code | 1.146 | Editor de código |
| Claude Code (Anthropic) | — | Assistente de programação com inteligência artificial usado no desenvolvimento: geração e revisão de código, testes automatizados e apoio à documentação, sempre sob revisão do autor |
| ChatGPT (OpenAI) | — | Geração das ilustrações culturais usadas nas páginas públicas |
| Figma e FigJam | — | Wireframes, mockups e parte dos diagramas UML |
| Google Chrome (DevTools) | — | Testes das telas, medição de desempenho e captura das telas do manual |
| Node.js | 24 | Scripts de captura de telas e montagem dos diagramas e deste documento |
| pgAdmin / psql | 16 | Consulta e administração do banco PostgreSQL |

O uso de ferramentas de inteligência artificial é declarado aqui por transparência. O Claude Code foi usado como assistente durante o desenvolvimento; as decisões de escopo, a revisão do código produzido e a validação do funcionamento foram feitas pelo autor. O ChatGPT foi usado apenas para gerar as ilustrações das páginas públicas.

### 5.2.5 Padrões adotados

- **MVC (Model-View-Controller):** separa a recepção das requisições (Controller), a página (View, em Thymeleaf) e os dados (Model). Resolve o problema de misturar HTML com regra de negócio.
- **Repository:** cada entidade tem uma interface de repositório (por exemplo, ProjetoRepository) que esconde o SQL do restante do código. O serviço pede “os projetos desta pessoa” sem saber como o banco é consultado.
- **Service Layer:** as regras ficam em serviços reutilizáveis. A mesma regra de permissão de ProjetoService.ehGestor() é usada por tarefas, editais, orçamento e duplicação.
- **Injeção de Dependência:** o Spring cria os objetos e entrega as dependências pelo construtor. ChatService, por exemplo, recebe os repositórios, o ProjetoService e um Clock, sem criar nada com new.
- **Strategy:** a interface FonteEditais define como buscar editais; FonteMapaCultural é uma implementação, instanciada três vezes (Pernambuco, Paulista e Petrolina). Nos testes, uma fonte falsa substitui a real sem tocar no serviço.
- **DTO e Form Object:** formulários como ProjetoForm, EditalForm e CadastroForm, e records como ChatService.Conversa e EditalImportado, transportam dados entre camadas sem expor as entidades.
- **Post/Redirect/Get:** depois de salvar, o sistema redireciona para uma página de leitura, o que evita reenviar o formulário ao atualizar a página.

### 5.2.6 Boas práticas e convenções

**SOLID.** O Princípio da Responsabilidade Única (SRP) aparece na divisão por camadas: TratamentoDeErros só traduz exceções em mensagens, ArmazenamentoDeArquivos só grava e lê arquivos, e LeitorMapaCultural só converte o JSON da API em objetos. O Princípio da Inversão de Dependência (DIP) aparece na integração com os Mapas Culturais: EditaisPeService depende da interface FonteEditais, e não da classe concreta que faz a chamada HTTP, de modo que a regra de sincronização não depende do serviço externo e pode ser testada com uma fonte falsa. Os repositórios seguem a mesma ideia: os serviços dependem de interfaces JpaRepository, e não de uma implementação de banco. O Apêndice traz esses trechos.

**Clean Code.** Os nomes estão em português e descrevem a intenção: podeEditar, ehGestor, sincronizarTodas, totalNaoLidas, SituacaoPrazo.de(data, hoje). Os métodos são pequenos e com uma responsabilidade; os comentários explicam o porquê de uma decisão (por exemplo, por que o e-mail é convertido para minúsculas no login), e não o que a linha faz.

**DTOs e mapeamento de objetos.** As entidades nunca são preenchidas diretamente a partir da requisição: os dados chegam em classes de formulário (ProjetoForm, EditalForm, ContatoForm), são validados com Bean Validation e copiados para a entidade pelo serviço, de forma manual, o que impede que alguém altere campos não previstos (como o dono de um registro) enviando parâmetros extras. Para as telas, o sistema usa records de leitura (por exemplo, ChatService.Painel e ChatService.Tela), que juntam apenas o que a página precisa.

**Tratamento de erros e exceções.** As regras violadas lançam exceções próprias: RegraDeNegocioException, SemPermissaoException e ProjetoNaoEncontradoException. A classe TratamentoDeErros, anotada com @ControllerAdvice, captura essas exceções em um único lugar e devolve a pessoa para a página de origem com uma mensagem amigável, por exemplo “O arquivo é grande demais. O limite é 10 MB.”. Erros inesperados mostram a página error.html, sem detalhes técnicos. Por segurança, o retorno à página de origem só aceita endereços do próprio sistema.

**Versionamento.** O código está versionado no Git, com 32 commits de mensagens descritivas em português que citam os requisitos atendidos (por exemplo, “Documentos por pessoa com upload e permissões por papel (RF-05/06)”). A versão entregue corresponde à 1.0.0; a criação da tag v1.0.0 no repositório marca essa entrega.

**Padrão de resposta.** Como o sistema devolve páginas HTML, e não uma API JSON, o padrão adotado é a mensagem de retorno: toda ação bem-sucedida mostra um aviso verde (atributo msg) e toda recusa, um aviso vermelho (atributo erro), no topo da página. As poucas chamadas feitas por script (chat e arrastar tarefas) enviam o cabeçalho X-SGC-Script e recebem códigos HTTP simples: 204 quando deu certo e 422 com o texto do erro quando a regra foi violada.

**Injeção de dependência.** É feita pelo Spring, sempre por construtor e com campos final, sem @Autowired em atributos. Isso deixa claro do que cada classe depende e facilita os testes. O relógio do sistema também é injetado (Clock), o que permite aos testes simular datas para conferir os alertas de vencimento.

**Segurança básica.** As senhas são guardadas com hash BCrypt; todo formulário tem token CSRF; o cookie de sessão é HttpOnly, SameSite=Lax e expira em 2 horas; o Thymeleaf escapa todo texto exibido, evitando injeção de scripts; os arquivos enviados recebem nome aleatório e só são baixados por quem participa do projeto. Os dados do banco vêm das variáveis de ambiente SGC_DB_URL, SGC_DB_USUARIO e SGC_DB_SENHA; os valores do arquivo application.properties servem apenas para o computador de desenvolvimento.

### 5.2.7 Requisitos de infraestrutura

Para usar o sistema, basta um navegador atualizado (Chrome, Edge, Firefox ou Safari) em computador ou celular, com conexão à internet.

Para executar o servidor, recomenda-se: sistema operacional Windows 10/11, Linux ou macOS; processador de 2 núcleos; 2 GB de memória RAM livres (a aplicação usa cerca de 512 MB); 1 GB de disco mais o espaço dos arquivos enviados; Java 21 e PostgreSQL 16 com um banco chamado sgc.

Para desenvolver, são necessários ainda o Maven 3.9 e o Git; um editor como o Visual Studio Code ou o IntelliJ IDEA é recomendado. Os testes (mvn test) não precisam do PostgreSQL.

### 5.2.8 APIs e integrações

O SGC consome a API pública da plataforma Mapas Culturais, usada pelo Governo de Pernambuco (https://www.mapacultural.pe.gov.br) e pelas prefeituras de Paulista e Petrolina para publicar seus editais. A cada 6 horas (e 20 segundos depois que o servidor inicia), a classe EditaisPeConfig dispara EditaisPeService.sincronizarTodas(), que chama, para cada mapa, o endereço /api/opportunity/find com os campos desejados (nome, descrição, datas de inscrição, áreas, órgão, valor, vagas e link). A resposta em JSON, paginada pelo cabeçalho api-metadata, é convertida por LeitorMapaCultural em objetos EditalImportado, que são gravados ou atualizados na tabela editais_publicos. Cada busca é registrada em sincronizacoes_editais com a quantidade recebida, a quantidade de novos e a mensagem de erro, se houver. Se a API estiver fora do ar, a lista anterior é mantida e a tela informa a data da última atualização bem-sucedida. A classificação por mecanismo (PNAB, Funcultura, Lei Paulo Gustavo) e por tipo de proponente é feita pelo próprio sistema, lendo o título e a descrição do edital.

O sistema não consome outros serviços externos: não há gateway de pagamento nem serviço de e-mail. As fontes de texto são carregadas do Google Fonts pelo navegador.

### 5.2.9 Caracterização da API

O SGC não oferece uma API pública. A comunicação entre o navegador e o servidor segue o estilo web tradicional: requisições HTTP GET para abrir páginas e POST para enviar formulários (codificados como application/x-www-form-urlencoded ou multipart/form-data, no caso de arquivos), com respostas em HTML. As rotas seguem o padrão de recursos, por exemplo /projetos, /projetos/{id}, /projetos/{id}/tarefas e /chat/projetos/{id}. Algumas rotas devolvem apenas um pedaço de HTML (fragmento Thymeleaf) para o script da página, como /chat/projetos/{id}/novas?depois={id}, que devolve as mensagens mais novas que a última exibida, e a exportação do orçamento devolve um arquivo CSV.

## 5.3 REPOSITÓRIO E CÓDIGO-FONTE

O código-fonte está publicado em https://github.com/mnzcarvalho/sgc-gestao-cultural. A estrutura de pastas é a seguinte:

```
sgc-gestao-cultural/
├── README.md                    apresentação e instruções de execução
├── docs/documento/              diagramas, telas e prints deste relatório
└── sgc/                         aplicação Spring Boot
    ├── pom.xml                  dependências e versão do Java (Maven)
    └── src/
        ├── main/
        │   ├── java/br/edu/aesa/sgc/
        │   │   ├── SgcApplication.java   ponto de entrada
        │   │   ├── config/      segurança, erros, dados globais, relógio
        │   │   ├── usuario/     cadastro, login, conta e foto
        │   │   ├── projeto/     projetos, equipe, papéis, Home, Pessoas
        │   │   ├── contato/     agenda particular
        │   │   ├── catalogo/    funções e categorias de documento
        │   │   ├── documento/   documentos e armazenamento de arquivos
        │   │   ├── edital/      editais do projeto, conferência, kits
        │   │   ├── editalpe/    editais públicos dos Mapas Culturais
        │   │   ├── tarefa/      quadro de tarefas
        │   │   ├── orcamento/   planilha orçamentária
        │   │   ├── alerta/      alertas da Home
        │   │   ├── duplicacao/  duplicar projetos
        │   │   ├── historico/   histórico de eventos
        │   │   ├── chat/        chat do projeto e pessoal
        │   │   ├── comum/       utilitários (prazos, telefone, texto)
        │   │   └── demo/        carga de demonstração
        │   └── resources/
        │       ├── application.properties
        │       ├── templates/   páginas Thymeleaf e fragments/
        │       └── static/      css/sgc.css, js/sgc.js, img/
        └── test/java/br/edu/aesa/sgc/   406 testes automatizados
```

A lógica de negócio está nas classes Service de cada pacote em sgc/src/main/java; as regras de acesso, em ProjetoService e nos serviços de cada módulo; a configuração, no pacote config e no arquivo application.properties; e os testes, em sgc/src/test, organizados pelos mesmos pacotes, mais as pastas acesso (acesso cruzado entre projetos) e robustez (limites, segurança e falhas). Para executar: dentro da pasta sgc, mvn test roda os testes e mvn spring-boot:run inicia o sistema em http://localhost:8080.
