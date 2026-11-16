# SGC - Sistema de Gestão Cultural

Plataforma web para **artistas independentes e produtores culturais de Pernambuco** organizarem projetos, equipes, documentos e editais em um só lugar.

Trabalho acadêmico da AESA-CESA (Análise e Desenvolvimento de Sistemas), disciplinas PDSOB/PDSCOB. Projeto individual de Eduardo Menezes Carvalho, 2026.

## O que faz

- **Projetos** com equipe e papéis de acesso (Criador, Gerente, Colaborador). Cada pessoa vê apenas os projetos de que participa.
- **Agenda particular**: o produtor cadastra pessoas sem login (músico, cinegrafista...) que só ele vê, coloca nos projetos e para quem envia os documentos recebidos por e-mail ou WhatsApp.
- **Funções e categorias de documento** padrão ou criadas e editadas pelo usuário.
- **Documentos** por pessoa, com validade e upload de arquivos.
- **Editais** cadastrados manualmente, com a lista de documentos exigidos e conferência automática.
- **Alertas** de prazos e documentos a vencer, **duplicação** de projetos e equipes e **histórico**.

## Tecnologias

Java 21, Spring Boot 3.3, Spring Security, Spring Data JPA, Thymeleaf, PostgreSQL. Testes com JUnit 5 e MockMvc (H2 em memória).

## Como rodar

Pré-requisitos: JDK 21, Maven e PostgreSQL com um banco chamado `sgc`.

```bash
cd sgc
mvn test            # roda os testes (não precisa do PostgreSQL)
mvn spring-boot:run # sobe o sistema em http://localhost:8080
```

A conexão com o banco usa os valores de desenvolvimento do `application.properties`. Em outro ambiente, defina as variáveis `SGC_DB_URL`, `SGC_DB_USUARIO` e `SGC_DB_SENHA`.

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
sgc/src/main/resources/templates/   telas (Thymeleaf)
sgc/src/test/                       testes automatizados
```

`PRIMEIRO-CONTEXO.md` registra as decisões de projeto e o estado atual.
