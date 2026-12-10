# SGC - Sistema de Gestão Cultural

Plataforma web para **artistas independentes e produtores culturais de Pernambuco** organizarem projetos, equipes, documentos e editais em um só lugar.

Trabalho acadêmico da AESA-CESA (Análise e Desenvolvimento de Sistemas), disciplinas PDSOB/PDSCOB. Projeto individual de Eduardo Menezes Carvalho, 2026.

![Demonstração do SGC: página inicial, Home, projeto, tarefas, orçamento, editais de PE e chat](docs/demo/sgc-demo.gif)

## O que faz

- **Projetos** com equipe e papéis de acesso (Criador, Gerente, Colaborador). Cada pessoa vê apenas os projetos de que participa.
- **Agenda particular**: o produtor cadastra pessoas sem login (músico, cinegrafista...) que só ele vê, coloca nos projetos e para quem envia os documentos recebidos por e-mail ou WhatsApp.
- **Funções e categorias de documento** padrão ou criadas e editadas pelo usuário.
- **Documentos** por pessoa, com validade e upload de arquivos.
- **Editais** cadastrados manualmente, com a lista de documentos exigidos e conferência automática.
- **Alertas** de prazos e documentos a vencer, **duplicação** de projetos e equipes e **histórico**.
- **Tarefas** em quadro (A fazer, Fazendo, Feito) com arrastar e soltar, responsável e prazo; o progresso do projeto sai daí.
- **Equipe** com ordem arrastável e funções escolhidas numa lista com busca.
- **Editais de Pernambuco** atualizados sozinhos do Mapa Cultural de PE (e mapas de Paulista e Petrolina), com filtros por situação, área, mecanismo (PNAB, Funcultura, LPG), município, proponente e valor; dá para salvar e levar para um projeto.
- **Acompanhamento do edital** (interesse → inscrito → contemplado → execução → prestação de contas), próximo marco com alerta e **kits de habilitação** por tipo de proponente.
- **Orçamento** por etapa no formato dos editais, com teto, exportação CSV e impressão.
- **Ficha técnica** com mini currículo e portfólio, pronta para copiar no formulário do edital.

## Tecnologias

Java 21, Spring Boot 3.3, Spring Security, Spring Data JPA, Thymeleaf, PostgreSQL. Testes com JUnit 5 e MockMvc (H2 em memória).

## Como rodar

Pré-requisitos: JDK 21, Maven e PostgreSQL com um banco chamado `sgc`.

```bash
cd sgc
mvn test            # roda os testes (não precisa do PostgreSQL)
mvn spring-boot:run # sobe o sistema em http://localhost:8080
```

A senha do banco não fica no repositório. Antes de subir o sistema, copie `sgc/.env.exemplo` para `sgc/.env` e preencha `SGC_DB_SENHA` com a senha do seu PostgreSQL (o `.env` é ignorado pelo Git). Endereço e usuário têm valores padrão para desenvolvimento; em outro ambiente, defina também `SGC_DB_URL` e `SGC_DB_USUARIO`.

A estrutura do banco (18 tabelas) está em `sgc/banco/esquema.sql`: `psql -U postgres -d sgc -f banco/esquema.sql`.

## Estrutura

```
sgc/src/main/java/br/edu/aesa/sgc/
  usuario/   cadastro, login e conta
  projeto/   projetos, equipe, integrantes e página Pessoas
  contato/   agenda particular
  catalogo/  funções e categorias de documento
  documento/ documentos e armazenamento de arquivos
  edital/    editais e conferência
  alerta/    alertas da Home
  duplicacao/ duplicar projetos
  historico/ histórico de eventos
  tarefa/    quadro de tarefas
  orcamento/ planilha orçamentária
  editalpe/  catálogo de editais públicos de PE (busca automática)
sgc/src/main/resources/templates/   telas (Thymeleaf)
sgc/src/main/resources/static/      sgc.css (visual) e sgc.js (arrastar, filtros; tudo funciona sem ele)
sgc/src/test/                       testes automatizados
```

`PRIMEIRO-CONTEXO.md` registra as decisões de projeto e o estado atual.
