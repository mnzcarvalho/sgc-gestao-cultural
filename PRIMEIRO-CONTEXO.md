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
**O código da v1 está completo e testado (82 testes passando).** Decidiu-se fazer **todo o código primeiro e a documentação (relatório) depois**, para não reescrever o relatório a cada mudança. O relatório ainda NÃO foi escrito além do rascunho `DDE_SGC_v1.md`.

Funcionalidades prontas (pacotes em `sgc/src/main/java/br/edu/aesa/sgc/`):
- **usuario**: cadastro, login (e-mail + senha BCrypt), Minha conta (trocar nome e senha).
- **projeto**: criar, listar, ver, editar (só Criador); equipe (adicionar pessoa já cadastrada por e-mail com papel Gerente/Colaborador, vários papéis por pessoa, remover papel; só o Criador mexe na equipe); página Pessoas (só quem divide projeto com você).
- **documento**: upload (até 10 MB; pdf, png, jpg, doc(x), odt, xls(x), txt) para a pasta `uploads/`; cada documento pertence a uma pessoa, tem tipo e validade opcional. Criador e Gerente veem/mexem em todos; Colaborador só nos próprios.
- **edital**: cadastro manual por projeto (nome, órgão, prazo, link, documentos exigidos), conferência automática contra os documentos enviados (OK / vence antes do prazo / faltando); só Criador e Gerente cadastram e conferem.
- **alerta**: Home mostra documentos vencidos/a vencer (30 dias), editais e prazos finais de projeto, respeitando quem vê o quê.
- **duplicacao**: duplicar projeto (opções: copiar equipe e editais; documentos nunca são copiados; quem duplica vira Criador, o criador antigo vira Gerente).
- **historico**: registra eventos dos projetos; eventos de documentos são "restritos" (só gestores e o autor veem).
- Layout: menu lateral (Home, Projetos, Pessoas, Histórico, Minha conta) em `templates/fragments/layout.html` e `static/css/sgc.css`.

Regra de ouro (SaaS): quem não participa de um projeto recebe 404 em tudo que é dele (ver, editar, documentos, editais, equipe, duplicar). Há testes para isso em cada módulo.

**Como rodar** (Windows): JDK 21 em `C:\Program Files\Eclipse Adoptium\jdk-21.0.13.9-hotspot` (`JAVA_HOME`), Maven do IntelliJ (`...\IntelliJ IDEA 2026.1.1\plugins\maven\lib\maven3\bin` no PATH). PostgreSQL 16 local (serviço `postgresql-x64-16`, banco `sgc`, usuário/senha de desenvolvimento no `application.properties`, sobrescritos por `SGC_DB_URL`, `SGC_DB_USUARIO`, `SGC_DB_SENHA`).
- Testes: `cd sgc` e `mvn test` (usam H2 em memória, não precisam do PostgreSQL).
- Sistema: `cd sgc` e `mvn spring-boot:run`, depois abrir http://localhost:8080.

**Decisões tomadas pelo Claude (podem ser mudadas):** editais pertencem a um projeto (não há catálogo global); só Criador/Gerente cuidam de editais e documentos de todos; só o Criador mexe na equipe; a conferência usa o prazo do edital como data de referência da validade do documento; histórico guarda os 100 mais recentes na tela. Telas simples (HTML + CSS próprio, sem JavaScript).

**Falta / ideias para depois da v1:** relatório técnico completo (DDE, ERS, DEM, DEI, documentação técnica, manual, referências, apêndice), wireframes/mockups, migrações de banco (hoje `ddl-auto=update`), medir o requisito de resposta < 0,5 s, e-mail de alertas.

- `DDE_SGC_v1.md` é o rascunho da seção 1 do relatório. Os itens marcados **[CONFIRMAR]** dependem do Eduardo.
- O modelo do relatório está em `Template PDSOB_PDSCOB 2026 - AESA-CESA.docx` (seções: DDE, ERS, DEM, DEI, documentação técnica, manual, referências, apêndice).

## Regras do relatório (ABNT)
Fonte Arial ou Times 12; espaçamento 1,5; margens 3 cm (superior e esquerda) e 2 cm (inferior e direita); recuo de 1,25 cm; texto justificado. Títulos: seção primária em MAIÚSCULAS e negrito, secundária em MAIÚSCULAS sem negrito. Figuras com "Figura X - Título" acima e "Fonte: Autoria própria (2026)" abaixo, tamanho 10, centralizadas.

## Como trabalhar
1. Para cada requisito: especificar no relatório (ERS), modelar se preciso (DEM), implementar com teste, e atualizar o relatório.
2. Não invente dados nem fontes na justificativa: use fontes reais e marque o que precisa ser confirmado.
3. Ao terminar cada fatia, diga em poucas linhas o que mudou e como o Eduardo pode testar.
