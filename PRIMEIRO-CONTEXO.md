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

## Estado atual
- `sgc/` tem o esqueleto: `Usuario`, `Projeto`, `Participacao`, `Papel`, repositórios, `SecurityConfig`, página inicial `inicio.html` e `ProjetoTest` (2 testes).
- **Nunca foi compilado.** O primeiro passo da sessão é rodar `mvn test` dentro de `sgc/` e corrigir o que falhar.
- Ainda **não existe tela de cadastro**, então não dá para fazer login. É a próxima fatia (RF-01).
- `DDE_SGC_v1.md` é o rascunho da seção 1 do relatório. Os itens marcados **[CONFIRMAR]** dependem do Eduardo.
- O modelo do relatório está em `Template PDSOB_PDSCOB 2026 - AESA-CESA.docx` (seções: DDE, ERS, DEM, DEI, documentação técnica, manual, referências, apêndice).

## Regras do relatório (ABNT)
Fonte Arial ou Times 12; espaçamento 1,5; margens 3 cm (superior e esquerda) e 2 cm (inferior e direita); recuo de 1,25 cm; texto justificado. Títulos: seção primária em MAIÚSCULAS e negrito, secundária em MAIÚSCULAS sem negrito. Figuras com "Figura X - Título" acima e "Fonte: Autoria própria (2026)" abaixo, tamanho 10, centralizadas.

## Como trabalhar
1. Para cada requisito: especificar no relatório (ERS), modelar se preciso (DEM), implementar com teste, e atualizar o relatório.
2. Não invente dados nem fontes na justificativa: use fontes reais e marque o que precisa ser confirmado.
3. Ao terminar cada fatia, diga em poucas linhas o que mudou e como o Eduardo pode testar.
