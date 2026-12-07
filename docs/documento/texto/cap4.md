@capitulo 4 DOCUMENTO DE ESPECIFICAÇÃO DE INTERFACES (DEI)

Este capítulo apresenta as interfaces do SGC em dois níveis de fidelidade. Os wireframes mostram apenas a estrutura de cada tela, em tons de cinza, sem cores nem imagens, para discutir a organização do conteúdo. Os mockups mostram as mesmas telas com a identidade visual final: fundo claro em tom de papel, menu lateral escuro, um único tom de destaque em laranja-avermelhado, títulos na fonte Fraunces, textos na fonte Geist e rótulos na fonte Geist Mono. As telas foram desenhadas no Figma (arquivo disponível em https://www.figma.com/design/bn6auB7c5M4o8Exs7eXcPH) e exportadas a partir de páginas HTML que usam a folha de estilos real do sistema, com dados fictícios. Foram escolhidas as oito telas mais usadas: Início, Entrar, Home, Projetos, Projeto, Tarefas, Editais PE e Chat.

## 4.1 WIREFRAMES

A tela Início (Figura 11) é a página pública de apresentação, vista por quem ainda não tem conta. Ela explica o que o sistema faz, mostra as áreas culturais atendidas e leva para Criar conta ou Entrar.

!figura telas/wf-01-inicio.png | Wireframe da tela Início | 11

!figura telas/wf-02-entrar.png | Wireframe da tela Entrar | 15

A Home (Figura 13) reúne, em ordem de urgência, os alertas de prazos e documentos e a lista de projetos da pessoa. O menu lateral, presente em todas as telas internas, dá acesso a Home, Projetos, Editais PE, Pessoas, Histórico e Chat.

!figura telas/wf-03-home.png | Wireframe da tela Home | 15

!figura telas/wf-04-projetos.png | Wireframe da tela Projetos | 15

A tela do Projeto (Figura 15) concentra as ações do projeto em botões no topo (Tarefas, Orçamento, Ficha técnica, Editais, Documentos, Duplicar e Editar), seguidos da descrição, da barra de progresso e da equipe.

!figura telas/wf-05-projeto.png | Wireframe da tela Projeto | 15

!figura telas/wf-06-tarefas.png | Wireframe do quadro de tarefas | 15

!figura telas/wf-07-editais-pe.png | Wireframe da tela Editais PE | 15

!figura telas/wf-08-chat.png | Wireframe da tela Chat | 15

## 4.2 MOCKUPS

Os mockups a seguir aplicam a identidade visual definitiva às mesmas telas. O contraste entre o menu escuro e a área de conteúdo clara separa a navegação do trabalho; os selos coloridos (verde para em dia, amarelo para vence em breve e vermelho para vencido) seguem a mesma regra em todas as telas.

!figura telas/mk-01-inicio.png | Mockup da tela Início | 11

!figura telas/mk-02-entrar.png | Mockup da tela Entrar | 15

!figura telas/mk-03-home.png | Mockup da tela Home | 15

!figura telas/mk-04-projetos.png | Mockup da tela Projetos | 15

!figura telas/mk-05-projeto.png | Mockup da tela Projeto | 15

!figura telas/mk-06-tarefas.png | Mockup do quadro de tarefas | 15

!figura telas/mk-07-editais-pe.png | Mockup da tela Editais PE | 15

!figura telas/mk-08-chat.png | Mockup da tela Chat | 15

## 4.3 FLUXO DE NAVEGAÇÃO

O fluxo de navegação (Figura 27) mostra como a pessoa se desloca entre as telas. O visitante chega à página Início e pode ir para Sobre, Entrar ou Criar conta; depois de entrar, cai na Home, de onde o menu lateral leva às seis áreas principais. A tela do Projeto se abre em suas seções (Equipe, Tarefas, Documentos, Editais do projeto, Orçamento, Ficha técnica e Duplicar). Um edital encontrado em Editais PE pode ser levado para um projeto, aparecendo então na seção Editais desse projeto. Sair encerra a sessão e volta para a tela Entrar.

!figura telas/fluxo-navegacao.png | Fluxo de navegação do SGC | 16
