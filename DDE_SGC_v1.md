# 1 DOCUMENTO DE DEFINIÇÃO DE ESCOPO (DDE)

> Rascunho v1.0. Itens marcados com **[CONFIRMAR]** precisam da sua revisão ou de dado a verificar antes de entrar no relatório final.

## 1.1 INTRODUÇÃO

(O texto da sua introdução atual já está bom e pode ser mantido. Ajuste apenas esta frase final, para refletir a decisão de incluir editais na versão 1:)

> Em sua versão inicial, o projeto concentra-se na gestão de projetos, equipes, documentos e prazos, incluindo o cadastro manual de editais com a lista de documentos exigidos. Recursos como leitura automática de editais por inteligência artificial, busca automática de oportunidades e gestão financeira ficam para versões futuras.

## 1.2 VISÃO GERAL DO DOCUMENTO

Este documento define o escopo do Sistema de Gestão Cultural (SGC), uma plataforma web voltada a artistas independentes e produtores culturais de Pernambuco. Ele reúne os objetivos, a justificativa, os requisitos, os entregáveis, as premissas, as restrições, as exclusões, os stakeholders e os riscos iniciais, e serve de base para os documentos seguintes: Especificação de Requisitos (ERS), Modelagem (DEM), Interfaces (DEI) e Documentação Técnica.

## 1.3 IDENTIFICAÇÃO DO PROJETO

| Campo | Informação |
|---|---|
| Nome do projeto | Sistema de Gestão Cultural (SGC) |
| Autor | Eduardo Menezes Carvalho |
| Orientador | Prof. Dennys Cavalcanti Carvalho |
| Instituição | Autarquia de Ensino Superior de Arcoverde (AESA-CESA) |
| Curso | Análise e Desenvolvimento de Sistemas |
| Disciplinas | Projeto de Desenvolvimento de Sistemas Web / Sistema Corporativo |
| Ano | 2026 |

## 1.4 OBJETIVOS DO PROJETO

**Objetivo geral:** desenvolver uma plataforma web que ajude artistas independentes e produtores culturais de Pernambuco a organizar equipes, documentos e prazos de seus projetos, inclusive os exigidos por editais de fomento.

**Objetivos específicos:**

- levantar os requisitos funcionais e não funcionais junto ao público-alvo **[CONFIRMAR: houve conversa com algum produtor cultural? Se sim, registre quem e quando]**;
- modelar o sistema com UML, diagrama entidade-relacionamento e BPMN;
- implementar o controle de acesso por papéis (criador, gerente e colaborador) em cada projeto;
- implementar o cadastro de pessoas, projetos e documentos, com duplicação de projetos e equipes;
- implementar o cadastro de editais com a lista de documentos exigidos e a conferência dessa lista com os documentos de cada pessoa;
- implementar alertas de prazos e de documentos a vencer;
- validar as principais funcionalidades com testes unitários e medir o tempo de resposta.

## 1.5 JUSTIFICATIVA

A produção cultural independente depende de um volume grande de documentos, prazos e pessoas, e boa parte desse trabalho ainda é feita com planilhas, pastas e mensageiros. O setor cultural brasileiro tem mais trabalhadores por conta própria (42,1%) do que a economia em geral (26,1%) e uma informalidade um pouco maior (43,2% contra 40,9%), segundo dados do IBGE divulgados pela imprensa (ISTOÉ DINHEIRO, [s.d.]). **[CONFIRMAR: localizar o estudo original do IBGE (Sistema de Informações e Indicadores Culturais) e citá-lo no lugar da matéria, com ano e página.]**

Esse público também enfrenta uma oferta crescente de editais. A Política Nacional Aldir Blanc de Fomento à Cultura (PNAB) lançou, em Pernambuco, editais do Ciclo 2 que somam R$ 21,5 milhões (PORTAL DE PREFEITURA, 2026). Cada edital traz exigências próprias, como comprovar atuação cultural no Estado por pelo menos um ano em alguns casos (DIÁRIO DE PERNAMBUCO, 2021). A Fundação Getulio Vargas também mantém material de formação sobre as dificuldades e os obstáculos de projetos culturais inscritos na Lei Paulo Gustavo (FGV PROJETOS, [s.d.]).

Um sistema que guarda os documentos de cada pessoa, mostra o que falta para cada edital e avisa sobre prazos reduz o risco de perder uma oportunidade por falha administrativa. Esse é o ponto em que o SGC se diferencia de plataformas de divulgação de editais, como o Prosas, que têm foco em reunir oportunidades e não na organização interna da equipe.

**[CONFIRMAR: acrescentar 1 ou 2 fontes acadêmicas sobre gestão de projetos culturais ou editais e conferir com o orientador o formato das citações ABNT.]**

## 1.6 IDENTIFICAÇÃO DOS REQUISITOS

Os requisitos são identificados por RF-xx (funcionais), RNF-xx (não funcionais) e RN-xx (regras de negócio) e detalhados na seção 2.

### 1.6.1 Prioridades dos Requisitos

Escala: **Essencial** (sem isso o sistema não cumpre o objetivo), **Importante** (muito desejável) e **Desejável** (pode ficar para depois).

| ID | Requisito | Prioridade |
|---|---|---|
| RF-01 | Cadastro e login de usuários | Essencial |
| RF-02 | Cadastro de projetos | Essencial |
| RF-03 | Adicionar pessoas já cadastradas a um projeto | Essencial |
| RF-04 | Mesma pessoa com papéis diferentes no mesmo projeto | Essencial |
| RF-05 | Envio, edição e exclusão de documentos por pessoa | Essencial |
| RF-06 | Controle de permissões por papel | Essencial |
| RF-07 | Cadastro manual de editais e dos documentos exigidos | Essencial |
| RF-08 | Conferência de documentos exigidos pelo edital | Importante |
| RF-09 | Alertas de prazos e documentos a vencer | Importante |
| RF-10 | Duplicar projetos e equipes | Importante |
| RNF-01 | Tempo de resposta menor que 0,5 s **[CONFIRMAR: em quais operações?]** | Importante |
| RNF-02 | Testes unitários nas funcionalidades principais | Importante |
| RNF-03 | Cada pessoa vê apenas os projetos em que participa | Essencial |

## 1.7 ESCOPO DO PRODUTO E ENTREGÁVEIS

### 1.7.1 Funcionalidades Previstas

- autenticação (cadastro, login, logout);
- gestão de projetos e de participantes, com papéis;
- gestão de documentos por pessoa, com data de validade;
- cadastro de editais, com prazo de inscrição e lista de documentos exigidos;
- conferência do que falta para cada edital;
- painel com alertas de prazos, documentos vencidos ou a vencer e pendências;
- duplicação de projetos e de equipes.

### 1.7.2 Entregáveis

- sistema web funcionando, com código-fonte no repositório;
- relatório técnico (DDE, ERS, DEM, DEI, documentação técnica e manual do usuário);
- testes unitários automatizados;
- manual do usuário.

## 1.8 PREMISSAS E RESTRIÇÕES

### 1.8.1 Premissas

- os usuários têm acesso à internet e a um navegador atual;
- os editais serão cadastrados manualmente pelos próprios usuários;
- os documentos enviados são arquivos comuns (PDF e imagens).

### 1.8.2 Restrições

- projeto individual, com entrega até o fim de 2026;
- tecnologias: Java com Spring Boot, PostgreSQL e Thymeleaf;
- o sistema não substitui a análise oficial do edital, apenas apoia a organização.

## 1.9 CRITÉRIOS DE ACEITAÇÃO DO PROJETO

- todos os requisitos essenciais funcionam de ponta a ponta;
- as regras de permissão por papel são validadas por testes automatizados;
- uma pessoa não consegue ver nem alterar projetos de que não participa;
- os testes unitários das funcionalidades principais passam;
- o relatório técnico segue as normas da ABNT e foi aprovado pelo orientador.

## 1.10 EXCLUSÕES DO ESCOPO

Não fazem parte da versão 1:

- leitura automática de PDFs de editais com inteligência artificial;
- busca e importação automática de editais de outros sites;
- gestão financeira de projetos;
- aplicativo móvel nativo;
- envio de avisos por e-mail ou WhatsApp **[CONFIRMAR]**;
- assinatura digital de documentos.

## 1.11 STAKEHOLDERS ENVOLVIDOS

| Stakeholder | Interesse |
|---|---|
| Artistas independentes e produtores culturais | Usuários principais; querem organizar equipes e documentos |
| Gerentes de projetos culturais | Controlam documentos e participantes |
| Colaboradores (artistas, técnicos, apoio) | Enviam os próprios documentos |
| Orientador (Prof. Dennys Cavalcanti Carvalho) | Avalia o projeto e o relatório |
| Autor (Eduardo Menezes Carvalho) | Analisa, projeta e desenvolve o sistema |

## 1.12 RISCOS INICIAIS

| Risco | Probabilidade | Impacto | Resposta |
|---|---|---|---|
| Prazo curto para um desenvolvedor iniciante | Alta | Alto | Entregar por fatias pequenas; deixar o que é Desejável por último |
| Escopo crescer (IA, financeiro) | Média | Alto | Manter as exclusões da seção 1.10 |
| Segurança dos documentos pessoais (LGPD) | Média | Alto | Controle de acesso por papel, senhas com hash, só quem tem permissão baixa arquivos |
| Falta de usuários reais para validar | Média | Médio | Marcar ao menos 2 ou 3 conversas com produtores culturais |
| Perda de dados | Baixa | Alto | Backup do banco e dos arquivos |

---

**Fontes citadas (formato ABNT a conferir com o orientador):**

- DIÁRIO DE PERNAMBUCO. Pernambuco lança oito editais para a cultura na segunda fase da Lei Aldir Blanc. Recife, 27 set. 2021. Disponível em: https://www.diariodepernambuco.com.br/noticia/viver/2021/09/pernambuco-lanca-oito-editais-para-a-cultura-na-segunda-fase-da-lei-al.html.
- FGV PROJETOS. Projetos culturais aplicados na Lei Paulo Gustavo: dificuldades e obstáculos. [S.l.]: FGV, [s.d.]. Disponível em: https://fgvprojetos.fgv.br/sites/fgvprojetos.fgv.br/files/arquivos/profissionais_-_formacao_1_-_projetos_culturais_aplicados_na_lei_paulo_gustavo_-_dificuldades_e_obstaculos.pdf.
- ISTOÉ DINHEIRO. Setor cultural tem mais emprego informal. [S.l.], [s.d.]. Disponível em: https://istoedinheiro.com.br/setor-cultural-tem-mais-emprego-informal.
- PORTAL DE PREFEITURA. Raquel Lyra lança editais da Lei Aldir Blanc na abertura da 4ª TEIA Estadual dos Pontos de Cultura. Pernambuco, 2026. Disponível em: https://portaldeprefeitura.com.br/regiao-metropolitana/outras-cidades/raquel-lyra-comanda-abertura-estadual-dos-pontos-de-cultura/610560/.
