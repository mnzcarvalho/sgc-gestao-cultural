@capitulo 1 DOCUMENTO DE DEFINIÇÃO DE ESCOPO (DDE)

## 1.1 INTRODUÇÃO

O Sistema de Gestão Cultural (SGC) é uma plataforma web desenvolvida para auxiliar artistas independentes, produtores culturais, coletivos, pequenas produtoras, empreendedores e demais profissionais envolvidos no desenvolvimento de projetos culturais e criativos. O sistema tem como finalidade centralizar e simplificar atividades relacionadas à organização e ao acompanhamento de projetos, documentos e prazos, proporcionando uma alternativa mais estruturada ao uso fragmentado de planilhas, pastas, e-mails e aplicativos de mensagens.

A proposta do SGC consiste em reunir, em um único ambiente, recursos para gestão de projetos, gerenciamento de documentos e acompanhamento de informações por meio de um painel com alertas. Dessa forma, o usuário pode cadastrar seus projetos, organizar tarefas, acompanhar responsáveis e prazos, armazenar documentos relacionados às atividades e receber indicações sobre pendências e documentos próximos ou já vencidos.

O sistema busca, portanto, reduzir a complexidade das atividades administrativas que fazem parte da execução de projetos culturais, permitindo que os profissionais tenham maior controle sobre suas responsabilidades e possam dedicar mais tempo às suas atividades de produção cultural. Na versão entregue, além da gestão de projetos, equipes, tarefas e documentos, o SGC acompanha os editais em que cada projeto concorre, consulta automaticamente os editais publicados nos Mapas Culturais de Pernambuco, monta o orçamento e a ficha técnica no formato pedido pelos editais e oferece um chat por projeto e entre pessoas. Recursos como leitura de editais com inteligência artificial e gestão financeira completa ficam para versões futuras.

## 1.2 VISÃO GERAL DO DOCUMENTO

Este documento apresenta o escopo detalhado do Sistema de Gestão Cultural (SGC), uma plataforma web destinada a artistas independentes e produtores culturais de Pernambuco. Ele funciona como um mapa do relatório: reúne as definições de escopo, os objetivos, a justificativa, os entregáveis, as premissas, as restrições, as exclusões, as partes interessadas e os riscos que guiaram o desenvolvimento.

Os capítulos seguintes detalham o que foi definido aqui. O capítulo 2 especifica os requisitos funcionais, não funcionais e as regras de negócio; o capítulo 3 apresenta a modelagem de dados, comportamental e estrutural; o capítulo 4 mostra os wireframes, os mockups e o fluxo de navegação; o capítulo 5 traz a documentação técnica; o capítulo 6 é o manual do usuário; o capítulo 7 lista as referências e o capítulo 8, o apêndice com trechos do código-fonte.

## 1.3 IDENTIFICAÇÃO DO PROJETO

!tabela Identificação do projeto
| Campo | Informação |
| Nome do projeto | SGC – Sistema de Gestão Cultural |
| Autor | Eduardo Menezes Carvalho |
| Orientador | Prof. Dennys Cavalcanti Carvalho |
| Instituição | Autarquia de Ensino Superior de Arcoverde – Centro de Ensino Superior de Arcoverde (AESA-CESA) |
| Curso | Superior em Análise e Desenvolvimento de Sistemas |
| Disciplinas | Projeto de Desenvolvimento de Sistemas Web / Projeto de Desenvolvimento de Sistema Corporativo (PDSOB/PDSCOB) |
| Tipo de sistema | Aplicação web (navegador de computador e de celular) |
| Repositório | https://github.com/mnzcarvalho/sgc-gestao-cultural |
| Local e ano | Arcoverde – PE, 2026 |

## 1.4 OBJETIVOS DO PROJETO

>**Objetivo geral:** desenvolver uma plataforma web que ajude artistas independentes e produtores culturais de Pernambuco a organizar equipes, tarefas, documentos, orçamentos e prazos de seus projetos, inclusive os exigidos pelos editais de fomento à cultura.

>**Objetivos específicos:**

- levantar os requisitos funcionais e não funcionais a partir das exigências dos editais de fomento (PNAB, Lei Paulo Gustavo e Funcultura) e da rotina de produção cultural;
- modelar o sistema com diagramas UML, diagrama entidade-relacionamento e BPMN;
- implementar o controle de acesso por papéis (Criador, Gerente e Colaborador) em cada projeto, de modo que cada pessoa veja apenas os projetos de que participa;
- implementar o cadastro de projetos, equipe, agenda particular de pessoas e documentos com data de validade;
- implementar o cadastro de editais com a lista de documentos exigidos, a conferência automática dessa lista e o acompanhamento das etapas da inscrição até a prestação de contas;
- integrar o sistema aos Mapas Culturais de Pernambuco para listar automaticamente os editais públicos abertos;
- implementar alertas de prazos e documentos a vencer, quadro de tarefas, orçamento por etapa, ficha técnica, histórico e chat;
- validar as funcionalidades com testes automatizados e publicar o código-fonte em repositório aberto.

## 1.5 JUSTIFICATIVA

O setor cultural ocupa parcela expressiva da força de trabalho brasileira e apresenta características que dificultam sua organização administrativa. Segundo o Sistema de Informações e Indicadores Culturais do IBGE, em 2022 o setor reunia 5,4 milhões de pessoas ocupadas, das quais 43,2% em ocupações informais, percentual superior ao observado no conjunto da economia (40,9%); além disso, o trabalhador por conta própria constituía a principal categoria de ocupação no setor, com 42,1% dos ocupados (IBGE, 2023). Os dados de 2024, divulgados pelo mesmo sistema, indicam 5,9 milhões de ocupados, informalidade de 44,6% e 43% de trabalhadores por conta própria (CAMPOS, 2025). Esse perfil revela que grande parte dos artistas, produtores e coletivos atua de forma individual ou em pequenos grupos, frequentemente sem estrutura administrativa dedicada à gestão de seus projetos.

Ao mesmo tempo, o volume de recursos públicos destinados à cultura por meio de editais cresceu de forma significativa nos últimos anos. A Política Nacional Aldir Blanc de Fomento à Cultura (PNAB), instituída pela Lei nº 14.399/2022, prevê repasses de R$ 3 bilhões por ano entre 2023 e 2027 a estados, Distrito Federal e municípios, executados por meio de editais e chamadas públicas (AGÊNCIA GOV, 2023). A Lei Paulo Gustavo, por sua vez, resultou no investimento de R$ 3,9 bilhões no setor cultural, com execução de 95% dos recursos recebidos pelos entes federativos (AGÊNCIA GOV, 2025). Em Pernambuco, foram lançados 12 editais estaduais da Lei Paulo Gustavo, somando R$ 100,1 milhões (LEI PAULO GUSTAVO..., 2023), e sete editais estaduais da PNAB com mais de R$ 74 milhões, dos quais o edital de fomento previa a seleção de 900 propostas (GOVERNO DE PERNAMBUCO..., 2024). Somam-se a esses os editais do Funcultura, que em 2026 totalizaram R$ 39 milhões, com inscrições realizadas exclusivamente pelo Mapa Cultural de Pernambuco (GOVERNO DE PERNAMBUCO..., 2026).

O acesso a esses recursos, entretanto, envolve um ciclo administrativo exigente: cadastro em plataformas, inscrição, habilitação documental, execução, cumprimento de prazos e prestação de contas. A própria Lei nº 14.399/2022 reconhece esse problema ao estabelecer como princípios a desburocratização e a simplificação dos procedimentos de repasse e de prestação de contas (BRASIL, 2022). Estudos acadêmicos confirmam que essas exigências têm efeito concreto sobre quem consegue acessar o fomento. Ao analisar 9.871 projetos inscritos em editais da Lei Aldir Blanc em Minas Gerais, Fainblat (2024) concluiu que os ônus administrativos atuam como barreiras de acesso para pessoas físicas e microempreendedores individuais, e que proponentes de baixa escolaridade tiveram até 50% menos chances de sucesso. Barreto et al. ([2025]), por sua vez, apontam carência de padronização e fragilidade das capacidades institucionais nos processos de prestação de contas de projetos financiados pela PNAB.

Nesse contexto, a gestão cotidiana dos projetos culturais costuma ocorrer de forma fragmentada, com informações distribuídas entre planilhas, pastas de arquivos, mensagens de e-mail e aplicativos de conversa. Essa dispersão dificulta o acompanhamento de prazos de editais, o controle da validade de certidões e demais documentos de habilitação, a organização do orçamento e a reunião das evidências necessárias à prestação de contas, aumentando o risco de inabilitação ou de pendências junto ao órgão financiador.

O SGC justifica-se como resposta a esse cenário, ao reunir em uma única plataforma web as principais rotinas de gestão de um projeto cultural: cadastro da equipe, distribuição de tarefas, armazenamento de documentos com controle de validade, acompanhamento de editais (como PNAB, Lei Paulo Gustavo e Funcultura) e de seus marcos, controle orçamentário e comunicação da equipe por chat. A proposta é oferecer a artistas independentes, produtores e coletivos, em especial aos que atuam informalmente ou como MEI, uma ferramenta acessível que reduza o esforço administrativo e centralize as informações exigidas ao longo do ciclo do edital. Não se pretende, com isso, eliminar as exigências legais do fomento, mas apoiar o agente cultural no seu cumprimento; a avaliação do impacto efetivo do sistema sobre a taxa de aprovação ou sobre o tempo dedicado à gestão depende de estudos com usuários reais, que extrapolam o escopo deste trabalho.

## 1.6 IDENTIFICAÇÃO DOS REQUISITOS

Por convenção, os requisitos são referenciados pelo nome da subseção onde estão descritos, seguido do seu identificador. Os requisitos funcionais recebem o prefixo RF, os não funcionais o prefixo NF e as regras de negócio o prefixo RN. Assim, o requisito [Cadastro de Usuários.RF-01] está na subseção 2.1 Requisitos Funcionais, no bloco identificado como [RF-01], e o requisito [Segurança.NF-02] está na subseção 2.2 Requisitos Não Funcionais, no bloco [NF-02].

### 1.6.1 Prioridades dos requisitos

Os requisitos do sistema são classificados em três níveis de prioridade:

- **Essencial:** indispensável para o funcionamento do sistema. Sem ele, o sistema não opera. Deve ser obrigatoriamente implementado.
- **Importante:** afeta a qualidade do funcionamento. O sistema pode ser utilizado sem esse requisito, mas de forma insatisfatória. Sua implementação é recomendada.
- **Desejável:** não interfere nas funcionalidades básicas. O sistema funciona bem sem ele. Pode ser incluído em versões futuras, caso não haja tempo para implementá-lo na versão atual.

## 1.7 ESCOPO DO PRODUTO E ENTREGÁVEIS

### 1.7.1 Funcionalidades previstas

- páginas públicas de apresentação (Início e Sobre), cadastro, entrada e saída do sistema;
- painel inicial (Home) com alertas de prazos, documentos vencidos ou a vencer e pendências dos editais;
- cadastro de projetos com descrição, prazo final e teto de orçamento, e duplicação de projetos com a equipe;
- equipe por projeto com papéis de acesso (Criador, Gerente e Colaborador), funções e ordem arrastável;
- agenda particular de pessoas sem login (músicos, técnicos, cinegrafistas), visível apenas para quem as cadastrou;
- documentos por pessoa, com categoria, validade e envio de arquivo;
- quadro de tarefas (A fazer, Fazendo, Feito) com responsável e prazo, que define o progresso do projeto;
- cadastro de editais com lista de documentos exigidos, conferência automática e acompanhamento das etapas (interesse, inscrição, resultado, execução e prestação de contas), além de kits de habilitação por tipo de proponente;
- catálogo de editais públicos de Pernambuco atualizado automaticamente a partir dos Mapas Culturais, com filtros e opção de salvar e levar o edital para um projeto;
- orçamento por etapa no formato dos editais, com teto, exportação em CSV e versão para impressão;
- ficha técnica da equipe com mini currículo e portfólio;
- histórico de eventos de cada projeto;
- chat por projeto e chat pessoal entre pessoas que dividem projetos;
- página da conta, com dados pessoais, foto, perfil profissional e troca de senha.

### 1.7.2 Entregáveis

- sistema web funcionando, com código-fonte em repositório público no GitHub;
- relatório técnico (DDE, ERS, DEM, DEI, documentação técnica e manual do usuário), no qual se inclui este documento;
- conjunto de testes automatizados (406 testes, executados com o comando mvn test);
- carga de demonstração com cinco contas e dez projetos, para avaliação;
- diagramas, wireframes e mockups produzidos no Figma e em SVG.

## 1.8 PREMISSAS E RESTRIÇÕES

### 1.8.1 Premissas

- os usuários terão acesso à internet e a um navegador atualizado, no computador ou no celular;
- haverá interesse de artistas e produtores culturais em organizar seus projetos e documentos em uma plataforma;
- os documentos enviados serão arquivos comuns (PDF, imagens, textos e planilhas) de até 10 MB;
- os Mapas Culturais de Pernambuco continuarão oferecendo a consulta pública de oportunidades que o sistema utiliza;
- os editais de cada projeto serão cadastrados pelos próprios usuários, que conferem as exigências no edital oficial.

### 1.8.2 Restrições

- o projeto é individual e deve ser concluído dentro do prazo da disciplina, em 2026;
- o sistema é apenas web, sem aplicativo nativo para celular;
- as tecnologias são Java 21 com Spring Boot no servidor, Thymeleaf, HTML, CSS e JavaScript nas telas e PostgreSQL como banco de dados;
- o sistema não substitui a análise oficial do edital nem envia inscrições ao órgão: apenas apoia a organização.

## 1.9 CRITÉRIOS DE ACEITAÇÃO DO PROJETO

- todos os requisitos classificados como essenciais funcionam de ponta a ponta;
- uma pessoa não consegue ver nem alterar projetos de que não participa, o que é verificado por testes automatizados de acesso cruzado;
- as regras de permissão por papel são cobertas por testes automatizados e todos os testes passam no comando mvn test;
- as páginas principais respondem em menos de 3 segundos em rede banda larga;
- as telas funcionam em computador e em celular (layout responsivo);
- o relatório técnico segue as normas da ABNT e é aprovado pelo orientador.

## 1.10 EXCLUSÕES DO ESCOPO

Não fazem parte desta versão:

- leitura automática de PDFs de editais com inteligência artificial;
- envio da inscrição diretamente ao órgão do edital ou ao Mapa Cultural;
- gestão financeira completa, com contas a pagar, notas fiscais e conciliação bancária;
- aplicativo móvel nativo;
- envio de avisos por e-mail, SMS ou WhatsApp;
- recuperação de senha por e-mail;
- assinatura digital de documentos;
- chamadas de voz ou vídeo e envio de arquivos pelo chat.

## 1.11 STAKEHOLDERS ENVOLVIDOS

!tabela Partes interessadas
| Parte interessada | Quem é | Interesse |
| Organizadores | Artistas independentes e produtores culturais que criam projetos (papel Criador) | Organizar equipe, documentos, tarefas, orçamento e editais em um só lugar |
| Participantes | Gerentes e colaboradores convidados para os projetos | Enviar os próprios documentos, acompanhar tarefas e conversar com a equipe |
| Pessoas da agenda | Músicos, técnicos e outros profissionais sem login, cadastrados pelo produtor | Ter seus documentos e currículo guardados para as inscrições |
| Administrador do sistema | Eduardo Menezes Carvalho | Manter o servidor, o banco de dados e as atualizações |
| Desenvolvedor | Eduardo Menezes Carvalho | Analisar, projetar, implementar e documentar o sistema |
| Professor orientador | Prof. Dennys Cavalcanti Carvalho | Acompanhar e avaliar o projeto e o relatório |
| Testers | Não houve testes com pessoas externas nesta versão | A validação foi feita com testes automatizados e com a carga de demonstração |
| Terceiros | Secretaria de Cultura de Pernambuco (Mapa Cultural de PE) e prefeituras de Paulista e Petrolina | Fontes públicas dos editais consultados pelo sistema |

## 1.12 RISCOS INICIAIS

!tabela Riscos iniciais
| Risco | Probabilidade | Impacto | Resposta planejada |
| Prazo curto para um único desenvolvedor | Alta | Alto | Entregar em pequenas partes, priorizando os requisitos essenciais |
| Crescimento do escopo (IA, financeiro) | Média | Alto | Manter as exclusões da seção 1.10 |
| Falta de familiaridade com Spring Security e JPA | Média | Médio | Estudar a documentação oficial e cobrir cada regra com testes |
| Vazamento de documentos pessoais (LGPD) | Média | Alto | Controle de acesso por papel, senhas com BCrypt, arquivos baixados só por quem tem permissão |
| Mudança ou indisponibilidade da consulta dos Mapas Culturais | Média | Médio | Guardar a última lista recebida e mostrar a data da última atualização |
| Falta de usuários reais para validar | Alta | Médio | Carga de demonstração e testes automatizados; testes com usuários ficam para a próxima etapa |
| Perda de dados | Baixa | Alto | Backup do banco e da pasta de arquivos enviados |
